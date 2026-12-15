package com.example.data.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Synthesizes and caches stereo high-impact supercar / superbike launch control roar
 * and futuristic hydraulic sidebar swoosh sound effects.
 */
object TurboSoundEngine {
    private const val SAMPLE_RATE = 44100
    private const val REV_WAV_NAME = "game_turbo_rev_v4_soft.wav"
    private const val WHOOSH_WAV_NAME = "game_turbo_whoosh_v2_soft.wav"
    private const val COOLDOWN_MS = 1600L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var revJob: Job? = null
    private var whooshJob: Job? = null

    @Volatile
    private var lastRevMs: Long = 0L

    @Volatile
    private var cachedRevPcm: ShortArray? = null

    @Volatile
    private var cachedWhooshPcm: ShortArray? = null

    fun playTurboRev(context: Context, forceTest: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!forceTest && (now - lastRevMs) < COOLDOWN_MS) return
        lastRevMs = now

        val appCtx = context.applicationContext
        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null && audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 && !forceTest) {
            return
        }

        revJob?.cancel()
        revJob = scope.launch {
            purgeLegacyCaches(appCtx)
            val wavFile = ensureWavFile(appCtx, REV_WAV_NAME) {
                cachedRevPcm ?: buildSmoothSportV10Roar().also { cachedRevPcm = it }
            }
            val played = wavFile != null && playStereoViaMediaPlayer(wavFile, 1650L, 0.72f)
            if (!played) {
                val pcm = cachedRevPcm ?: buildSmoothSportV10Roar().also { cachedRevPcm = it }
                playStereoViaAudioTrack(pcm)
            }
        }
    }

    fun playSidebarWhoosh(context: Context) {
        val appCtx = context.applicationContext
        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null && audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            return
        }
        whooshJob?.cancel()
        whooshJob = scope.launch {
            purgeLegacyCaches(appCtx)
            val wavFile = ensureWavFile(appCtx, WHOOSH_WAV_NAME) {
                cachedWhooshPcm ?: buildCyberWhoosh().also { cachedWhooshPcm = it }
            }
            val played = wavFile != null && playStereoViaMediaPlayer(wavFile, 380L, 0.65f)
            if (!played) {
                val pcm = cachedWhooshPcm ?: buildCyberWhoosh().also { cachedWhooshPcm = it }
                playStereoViaAudioTrack(pcm)
            }
        }
    }

    private fun purgeLegacyCaches(context: Context) {
        listOf(
            "game_turbo_rev_v3_stereo.wav",
            "game_turbo_rev_v2_stereo.wav",
            "game_turbo_whoosh_v1_stereo.wav"
        ).forEach { oldName ->
            runCatching { File(context.cacheDir, oldName).delete() }
        }
    }

    private suspend fun playStereoViaMediaPlayer(file: File, maxWaitMs: Long, gain: Float): Boolean {
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(file.absolutePath)
                setVolume(gain, gain)
                prepare()
            }
            player.setOnCompletionListener { mp -> runCatching { mp.release() } }
            player.setOnErrorListener { mp, _, _ ->
                runCatching { mp.release() }
                true
            }
            player.start()
            delay(maxWaitMs)
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
            true
        }.getOrDefault(false)
    }

    private fun playStereoViaAudioTrack(samples: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return
        }

        runCatching {
            track.play()
            var offset = 0
            val chunkSize = 4096
            while (offset < samples.size) {
                val count = minOf(chunkSize, samples.size - offset)
                track.write(samples, offset, count)
                offset += count
            }
            track.stop()
        }
        runCatching { track.release() }
    }

    private fun ensureWavFile(context: Context, name: String, generator: () -> ShortArray): File? {
        val outFile = File(context.cacheDir, name)
        if (outFile.exists() && outFile.length() > 44L) return outFile
        val samples = generator()
        return runCatching {
            val pcmBytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
                samples.forEach { putShort(it) }
            }.array()
            FileOutputStream(outFile).use { fos ->
                fos.write(buildWavHeader(pcmBytes.size, SAMPLE_RATE, 2, 16))
                fos.write(pcmBytes)
            }
            outFile
        }.getOrNull()
    }

    /**
     * Smooth, warm Twin-Turbo V10 / Sportbike Launch Control Rev (Stereo 1.45s):
     * Tuned with a warm low-mid body, gentle harmonic drive, smooth turbo spool,
     * and clean soft-limiting ceiling (-4.5 dBFS) so phone speakers never clip or crackle.
     */
    private fun buildSmoothSportV10Roar(): ShortArray {
        val durationSec = 1.45
        val frames = (SAMPLE_RATE * durationSec).toInt()
        val stereo = ShortArray(frames * 2)

        var phMainL = 0.0
        var phMainR = 0.22
        var phSub = 0.0
        var phTurbo = 0.0
        var lpNoise = 0.0
        var lpFinalL = 0.0
        var lpFinalR = 0.0
        var seed = 918273645L

        for (i in 0 until frames) {
            val t = i.toDouble() / frames

            val rpm = when {
                t < 0.16 -> {
                    val u = t / 0.16
                    0.20 + 0.36 * sin(u * PI * 0.5)
                }
                t < 0.26 -> {
                    val u = (t - 0.16) / 0.10
                    0.56 - 0.20 * u
                }
                t < 0.68 -> {
                    val u = (t - 0.26) / 0.42
                    0.36 + 0.56 * (u * u * (2.5 - 1.5 * u))
                }
                else -> {
                    val u = (t - 0.68) / 0.32
                    (0.92 * exp(-u * 1.45)).coerceAtLeast(0.18)
                }
            }

            // Warm V10 rev frequency: 54 Hz idle growl -> 218 Hz smooth sporty scream
            val baseFreq = 54.0 + 164.0 * rpm
            phMainL += (2.0 * PI * baseFreq) / SAMPLE_RATE
            phMainR += (2.0 * PI * (baseFreq * 1.004)) / SAMPLE_RATE
            phSub += (2.0 * PI * (baseFreq * 0.5)) / SAMPLE_RATE

            // Silky turbo spool whistle (kept below harsh phone-speaker resonance peaks)
            val turboFreq = 1150.0 + 1650.0 * rpm
            phTurbo += (2.0 * PI * turboFreq) / SAMPLE_RATE

            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val white = (seed.toDouble() / 0x7fffffffL.toDouble()) * 2.0 - 1.0
            lpNoise += 0.10 * (white - lpNoise)

            // Balanced cylinder harmonics (no harsh square clipping)
            val cylL = sin(phMainL) * 0.62 +
                0.38 * sin(phMainL * 2.0 + 0.25) +
                0.20 * sin(phMainL * 3.0) +
                0.09 * sin(phMainL * 4.0)

            val cylR = sin(phMainR) * 0.62 +
                0.38 * sin(phMainR * 2.0 - 0.20) +
                0.20 * sin(phMainR * 3.0) +
                0.09 * sin(phMainR * 4.0)

            val sub = 0.48 * sin(phSub)

            val blowOffEnv = when {
                t < 0.66 -> (t / 0.66) * 0.12
                else -> {
                    val dt = t - 0.66
                    0.22 * exp(-dt * 7.5) * (0.65 + 0.35 * sin(dt * 52.0))
                }
            }
            val turboLayer = sin(phTurbo) * blowOffEnv

            val drive = 1.05 + 0.25 * rpm
            val rawL = tanh((cylL + sub + lpNoise * (0.14 + 0.12 * rpm)) * drive)
            val rawR = tanh((cylR + sub + lpNoise * (0.14 + 0.12 * rpm)) * drive)

            // Gentle smoothing low-pass to prevent harsh high-frequency grit
            lpFinalL += 0.32 * ((rawL * 0.78 + turboLayer * 0.22) - lpFinalL)
            lpFinalR += 0.32 * ((rawR * 0.78 + turboLayer * 0.24) - lpFinalR)

            val masterEnv = when {
                t < 0.04 -> t / 0.04
                t < 0.72 -> 1.0
                else -> (1.0 - (t - 0.72) / 0.28).coerceIn(0.0, 1.0)
            }

            val limitedL = tanh(lpFinalL * masterEnv * 0.92)
            val limitedR = tanh(lpFinalR * masterEnv * 0.92)

            stereo[i * 2] = (limitedL * 18500.0).roundToInt().coerceIn(-32767, 32767).toShort()
            stereo[i * 2 + 1] = (limitedR * 18500.0).roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return stereo
    }

    /**
     * Soft 220ms Cyber Whoosh when sliding open the sidebar.
     */
    private fun buildCyberWhoosh(): ShortArray {
        val durationSec = 0.22
        val frames = (SAMPLE_RATE * durationSec).toInt()
        val stereo = ShortArray(frames * 2)

        var phTone = 0.0
        var lp = 0.0
        var seed = 55443322L

        for (i in 0 until frames) {
            val t = i.toDouble() / frames
            val sweepFreq = 240.0 + 1150.0 * (1.0 - exp(-t * 5.0))
            phTone += (2.0 * PI * sweepFreq) / SAMPLE_RATE

            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val white = (seed.toDouble() / 0x7fffffffL.toDouble()) * 2.0 - 1.0
            lp += (0.06 + 0.20 * t) * (white - lp)

            val env = sin(t * PI) * exp(-t * 1.9)
            val panL = 0.78 + 0.22 * (1.0 - t)
            val panR = 0.78 + 0.22 * t

            val core = tanh((sin(phTone) * 0.42 + lp * 0.55) * 1.05) * env
            stereo[i * 2] = (core * panL * 15000.0).roundToInt().coerceIn(-32767, 32767).toShort()
            stereo[i * 2 + 1] = (core * panR * 15000.0).roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return stereo
    }

    private fun buildWavHeader(pcmBytes: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val totalDataLen = pcmBytes + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmBytes)
        }.array()
    }
}
