package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.view.Display
import com.example.data.model.DeviceTelemetry
import com.example.data.model.InstalledAppInfo
import com.example.data.model.PingProbeState
import com.example.data.model.ThermalSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

class SystemTelemetryMonitor(private val context: Context) {

    suspend fun loadLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seenPackages = HashSet<String>()
        resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seenPackages.add(pkg)) return@mapNotNull null

            val appInfo = info.activityInfo.applicationInfo
            val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME ||
                    @Suppress("DEPRECATION")
                    (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            } else {
                @Suppress("DEPRECATION")
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }

            val label = runCatching { info.loadLabel(pm).toString() }.getOrElse { pkg }
            val icon = runCatching { info.loadIcon(pm) }.getOrNull()

            InstalledAppInfo(
                packageName = pkg,
                label = label,
                isGameCategory = isGame,
                icon = icon
            )
        }.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isGameCategory }
                .thenBy { it.label.lowercase() }
        )
    }

    fun readSnapshot(): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val chargingSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val batteryHealth = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }

        val (thermalLabel, thermalSeverity) = readThermalStatus()

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageBytes = statFs.totalBytes.toDouble()
        val availStorageBytes = statFs.availableBytes.toDouble()
        val gbDivisor = 1024.0 * 1024.0 * 1024.0
        val storageTotalGb = (totalStorageBytes / gbDivisor).toFloat()
        val storageUsedGb = ((totalStorageBytes - availStorageBytes).coerceAtLeast(0.0) / gbDivisor).toFloat()

        val (networkType, downMbps, upMbps) = readNetworkCapabilities()
        val (refreshHz, supportedHz) = readDisplayMetrics()

        return DeviceTelemetry(
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramAvailableMb = availMb,
            isLowMemory = memInfo.lowMemory,
            batteryPercent = batteryPct,
            batteryTempCelsius = tempC,
            batteryVoltageMv = voltageMv,
            chargingSource = chargingSource,
            batteryHealth = batteryHealth,
            thermalStatusLabel = thermalLabel,
            thermalSeverity = thermalSeverity,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            networkType = networkType,
            downstreamMbps = downMbps,
            upstreamMbps = upMbps,
            displayRefreshHz = refreshHz,
            supportedRefreshRates = supportedHz
        )
    }

    private fun readThermalStatus(): Pair<String, ThermalSeverity> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return "Android 10+ Required" to ThermalSeverity.UNAVAILABLE
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return when (pm.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Nominal" to ThermalSeverity.NOMINAL
            PowerManager.THERMAL_STATUS_LIGHT -> "Light Warmth" to ThermalSeverity.ELEVATED
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Load" to ThermalSeverity.ELEVATED
            PowerManager.THERMAL_STATUS_SEVERE -> "High Thermal" to ThermalSeverity.HIGH
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical" to ThermalSeverity.CRITICAL
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency" to ThermalSeverity.CRITICAL
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown Risk" to ThermalSeverity.CRITICAL
            else -> "Nominal" to ThermalSeverity.NOMINAL
        }
    }

    private fun readNetworkCapabilities(): Triple<String, Int, Int> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork ?: return Triple("Offline", 0, 0)
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return Triple("Offline", 0, 0)

        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val downMbps = (caps.linkDownstreamBandwidthKbps / 1000).coerceAtLeast(0)
        val upMbps = (caps.linkUpstreamBandwidthKbps / 1000).coerceAtLeast(0)
        return Triple(transport, downMbps, upMbps)
    }

    private fun readDisplayMetrics(): Pair<Int, List<Int>> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return 60 to listOf(60)
        val currentHz = display.refreshRate.roundToInt().coerceAtLeast(30)
        val supported = display.supportedModes
            .map { it.refreshRate.roundToInt() }
            .distinct()
            .sorted()
            .ifEmpty { listOf(currentHz) }
        return currentHz to supported
    }

    suspend fun measureTcpPing(): PingProbeState = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if (cm.activeNetwork == null) {
            return@withContext PingProbeState.Unavailable("Device is offline")
        }

        val endpoints = listOf(
            "Cloudflare DNS (1.1.1.1)" to InetSocketAddress("1.1.1.1", 443),
            "Google DNS (8.8.8.8)" to InetSocketAddress("8.8.8.8", 53)
        )

        for ((label, address) in endpoints) {
            val result = runCatching {
                Socket().use { socket ->
                    val startNs = SystemClock.elapsedRealtimeNanos()
                    socket.connect(address, 2500)
                    val elapsedMs = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L).toInt()
                    PingProbeState.Success(
                        targetLabel = label,
                        rttMs = elapsedMs.coerceAtLeast(1),
                        timestampMillis = System.currentTimeMillis()
                    )
                }
            }.getOrNull()
            if (result != null) return@withContext result
        }

        PingProbeState.Unavailable("Network probe timed out")
    }
}
