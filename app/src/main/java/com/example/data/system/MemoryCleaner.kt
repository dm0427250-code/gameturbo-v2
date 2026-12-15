package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.model.CleanMemoryResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MemoryCleaner(private val context: Context) {

    suspend fun cleanMemoryAndCache(protectedPackages: Set<String> = emptySet()): CleanMemoryResult =
        withContext(Dispatchers.IO) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val beforeInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(beforeInfo)

            var clearedBytes = 0L
            context.cacheDir?.let { clearedBytes += deleteChildren(it, preserveProtected = true) }
            context.externalCacheDir?.let { clearedBytes += deleteChildren(it, preserveProtected = true) }

            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val launchables = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            var trimmedCount = 0
            val skipped = protectedPackages + setOf(
                context.packageName,
                "com.android.systemui",
                "com.android.launcher",
                "com.google.android.apps.nexuslauncher"
            )

            launchables.mapNotNull { it.activityInfo?.packageName }
                .distinct()
                .filter { it !in skipped }
                .forEach { pkg ->
                    runCatching {
                        am.killBackgroundProcesses(pkg)
                        trimmedCount++
                    }
                }

            System.gc()

            val afterInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(afterInfo)
            val freedMb = ((afterInfo.availMem - beforeInfo.availMem) / (1024L * 1024L)).coerceAtLeast(0L)

            CleanMemoryResult(
                freedRamMb = freedMb,
                clearedCacheKb = (clearedBytes / 1024L).coerceAtLeast(0L),
                trimmedPackagesCount = trimmedCount,
                timestampMillis = System.currentTimeMillis()
            )
        }

    private fun isProtectedCacheEntry(file: File): Boolean {
        val name = file.name.lowercase()
        return name == "webview" ||
            name == "org.chromium.android_webview" ||
            name == "code_cache" ||
            name == "datastore" ||
            (name.startsWith("game_turbo_") && name.endsWith(".wav"))
    }

    private fun deleteChildren(dir: File, preserveProtected: Boolean = false): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var bytes = 0L
        dir.listFiles()?.forEach { child ->
            if (!preserveProtected || !isProtectedCacheEntry(child)) {
                bytes += deleteRecursive(child)
            }
        }
        return bytes
    }

    private fun deleteRecursive(file: File): Long {
        if (!file.exists()) return 0L
        var bytes = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                bytes += deleteRecursive(child)
            }
        } else {
            bytes += file.length()
        }
        runCatching { file.delete() }
        return bytes
    }
}
