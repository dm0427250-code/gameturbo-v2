package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.os.PowerManager
import android.view.Display
import com.example.data.model.HardwareRecordingProfile
import com.example.data.model.RecordingResolution
import kotlin.math.roundToInt

class HardwareCapabilityDetector(private val context: Context) {

    fun detectRecordingProfile(): HardwareRecordingProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)

        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val displayRefresh = display?.refreshRate?.roundToInt() ?: 60

        val avcCapabilities = findAvcEncoderCapabilities()
        val codecSupports1080 = avcCapabilities?.isSizeSupported(1920, 1080) ?: (totalRamGb >= 5.5)
        val codecSupports60Fps = avcCapabilities?.let {
            runCatching { it.areSizeAndRateSupported(1280, 720, 60.0) }.getOrDefault(false)
        } ?: (totalRamGb >= 5.5 && displayRefresh >= 60)

        val thermalSevere = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        } else {
            false
        }

        val cores = Runtime.getRuntime().availableProcessors()

        return when {
            totalRamGb >= 5.8 && cores >= 6 && codecSupports1080 && !thermalSevere -> {
                val maxFps = if (codecSupports60Fps) 60 else 30
                HardwareRecordingProfile(
                    recommendedResolution = RecordingResolution.HD_720P,
                    maxSafeResolution = RecordingResolution.FHD_1080P,
                    recommendedFps = maxFps,
                    maxSafeFps = maxFps,
                    recommendedBitrateMbps = if (maxFps == 60) 10 else 6,
                    deviceTierLabel = "High-Stability Tier (${String.format("%.1f", totalRamGb)} GB RAM)",
                    reason = "Hardware H.264 encoder supports lag-free 720p/1080p up to $maxFps FPS."
                )
            }
            totalRamGb >= 3.5 && cores >= 4 -> {
                val maxRes = if (codecSupports1080 && !thermalSevere) {
                    RecordingResolution.FHD_1080P
                } else {
                    RecordingResolution.HD_720P
                }
                HardwareRecordingProfile(
                    recommendedResolution = RecordingResolution.HD_720P,
                    maxSafeResolution = maxRes,
                    recommendedFps = 30,
                    maxSafeFps = if (codecSupports60Fps && !thermalSevere) 45 else 30,
                    recommendedBitrateMbps = 6,
                    deviceTierLabel = "Balanced Tier (${String.format("%.1f", totalRamGb)} GB RAM)",
                    reason = "720p @ 30 FPS selected as zero-lag stable baseline for your SoC & RAM."
                )
            }
            else -> {
                HardwareRecordingProfile(
                    recommendedResolution = RecordingResolution.SD_480P,
                    maxSafeResolution = RecordingResolution.HD_720P,
                    recommendedFps = 30,
                    maxSafeFps = 30,
                    recommendedBitrateMbps = 3,
                    deviceTierLabel = "Lightweight Tier (${String.format("%.1f", totalRamGb)} GB RAM)",
                    reason = "480p @ 30 FPS enforced to prevent frame drops or thermal lag."
                )
            }
        }
    }

    private fun findAvcEncoderCapabilities(): MediaCodecInfo.VideoCapabilities? {
        return runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.firstOrNull { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
            }?.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)?.videoCapabilities
        }.getOrNull()
    }
}
