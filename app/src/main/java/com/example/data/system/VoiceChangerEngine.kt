package com.example.data.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.AudioTrack
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.model.VoicePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

data class VoiceEngineState(
    val isMonitorActive: Boolean = false,
    val isRecordingClip: Boolean = false,
    val activePreset: VoicePreset = VoicePreset.ORIGINAL,
    val inputLevel: Float = 0f,
    val micSilencedByCall: Boolean = false,
    val lastSavedClipName: String? = null,
    val lastSavedClipUri: String? = null,
    val errorMessage: String? = null
)

/**
 * Sample-rate-aware real-time voice DSP processor shared by both Live Monitor and
 * ScreenRecordService mic mixing so recorded game audio reflects the selected VoicePreset.
 */
class VoiceDspProcessor(private val sampleRate: Int = 22050) {
    private val ringSize = 8192
    private val ringMask = ringSize - 1
    private val pitchWindowSamples = (sampleRate * 0.032).roundToInt().coerceIn(512, 1600)
    private val pitchRing = FloatArray(ringSize)

    private val combSize = ((sampleRate * 0.0043).roundToInt()).coerceIn(64, 240)
    private val combRing = FloatArray(combSize)

    private var writePos = 0
    private var phasor = 0.0
    private var combPos = 0
    private var ringPhase = 0.0
    private var elderVibratoPhase = 0.0
    private var lpState = 0f
    private var hpState = 0f
    private var prevIn = 0f
    private var gateGain = 1f

    fun processSamples(
        input: ShortArray,
        output: ShortArray,
        count: Int,
        preset: VoicePreset,
        noiseGateThreshold: Int = 180
    ): Float {
        if (count <= 0) return 0f

        var peakIn = 0
        for (i in 0 until count) {
            val a = abs(input[i].toInt())
            if (a > peakIn) peakIn = a
        }

        val targetGate = if (preset == VoicePreset.ORIGINAL || peakIn >= noiseGateThreshold) 1f else 0.08f
        var peakOut = 0

        for (i in 0 until count) {
            gateGain += 0.08f * (targetGate - gateGain)
            val rawSample = input[i].toFloat()
            pitchRing[writePos] = rawSample

            val processed: Float = when (preset) {
                VoicePreset.ORIGINAL -> rawSample

                VoicePreset.CHILD -> {
                    val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                    phasor = advancePhasor(phasor, 1.44f)
                    hpState = 0.90f * (hpState + shifted - prevIn)
                    prevIn = shifted
                    (shifted * 0.72f + hpState * 0.40f) * 1.15f * gateGain
                }

                VoicePreset.LITTLE_GIRL -> {
                    val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                    phasor = advancePhasor(phasor, 1.62f)
                    hpState = 0.93f * (hpState + shifted - prevIn)
                    prevIn = shifted
                    (shifted * 0.64f + hpState * 0.46f) * 1.18f * gateGain
                }

                VoicePreset.FEMALE -> {
                    val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                    phasor = advancePhasor(phasor, 1.26f)
                    hpState = 0.88f * (hpState + shifted - prevIn)
                    prevIn = shifted
                    (shifted * 0.76f + hpState * 0.32f) * 1.12f * gateGain
                }

                VoicePreset.MALE -> {
                    val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                    phasor = advancePhasor(phasor, 0.76f)
                    lpState += 0.42f * (shifted - lpState)
                    (lpState * 0.84f + shifted * 0.24f) * 1.16f * gateGain
                }

                VoicePreset.ELDER -> {
                    elderVibratoPhase += (2.0 * PI * 5.6) / sampleRate
                    if (elderVibratoPhase > 2.0 * PI) elderVibratoPhase -= 2.0 * PI
                    val vibratoMod = sin(elderVibratoPhase).toFloat()
                    val ratio = 0.90f + 0.032f * vibratoMod
                    val shifted = shiftPitchContinuous(pitchRing, writePos, phasor)
                    phasor = advancePhasor(phasor, ratio)

                    hpState = 0.86f * (hpState + shifted - prevIn)
                    prevIn = shifted
                    lpState += 0.36f * (hpState - lpState)
                    lpState * (1.0f + 0.12f * vibratoMod) * 1.18f * gateGain
                }

                VoicePreset.ROBOT -> {
                    ringPhase += (2.0 * PI * 68.0) / sampleRate
                    if (ringPhase > 2.0 * PI) ringPhase -= 2.0 * PI
                    val carrier = sin(ringPhase).toFloat()
                    val delayed = combRing[combPos]
                    val metallic = rawSample * 0.65f + delayed * 0.48f
                    combRing[combPos] = metallic.coerceIn(-32000f, 32000f)
                    combPos = (combPos + 1) % combSize
                    val modulated = metallic * (0.55f + 0.45f * carrier)
                    ((modulated / 900f).roundToInt() * 900f) * gateGain
                }
            }

            writePos = (writePos + 1) and ringMask
            val outShort = processed.roundToInt().coerceIn(-32767, 32767).toShort()
            output[i] = outShort
            val absOut = abs(outShort.toInt())
            if (absOut > peakOut) peakOut = absOut
        }
        return (peakOut / 32767f).coerceIn(0f, 1f)
    }

    private fun advancePhasor(current: Double, pitchRatio: Float): Double {
        var next = current + (1.0 - pitchRatio) / pitchWindowSamples.toDouble()
        while (next < 0.0) next += 1.0
        while (next >= 1.0) next -= 1.0
        return next
    }

    private fun shiftPitchContinuous(ring: FloatArray, wp: Int, phasorA: Double): Float {
        val phasorB = (phasorA + 0.5) % 1.0
        val delayA = phasorA * pitchWindowSamples
        val delayB = phasorB * pitchWindowSamples

        val sampleA = readInterpolated(ring, wp, delayA)
        val sampleB = readInterpolated(ring, wp, delayB)

        val winA = (0.5 * (1.0 - cos(2.0 * PI * phasorA))).toFloat()
        val winB = 1.0f - winA
        return sampleA * winA + sampleB * winB
    }

    private fun readInterpolated(ring: FloatArray, wp: Int, delaySamples: Double): Float {
        val idxF = wp - delaySamples
        val idx0 = floor(idxF).toInt()
        val frac = (idxF - idx0).toFloat()
        val p0 = idx0 and ringMask
        val p1 = (idx0 + 1) and ringMask
        return ring[p0] * (1f - frac) + ring[p1] * frac
    }
}

object VoiceChangerEngine {
    private const val SAMPLE_RATE = 22050

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(VoiceEngineState())
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var workerJob: Job? = null
    private var clipStream: ByteArrayOutputStream? = null

    fun setPreset(preset: VoicePreset) {
        _state.value = _state.value.copy(activePreset = preset, errorMessage = null)
    }

    fun hasRecordPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun startVoiceMonitor(context: Context, recordClip: Boolean = false) {
        if (!hasRecordPermission(context)) {
            _state.value = _state.value.copy(errorMessage = "Microphone permission required")
            return
        }
        if (workerJob?.isActive == true) {
            if (recordClip && clipStream == null) {
                clipStream = ByteArrayOutputStream()
                _state.value = _state.value.copy(isRecordingClip = true)
            }
            return
        }

        if (recordClip) {
            clipStream = ByteArrayOutputStream()
        }

        workerJob = scope.launch {
            val minRecBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val minTrackBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val audioRecord = buildLowLatencyMicRecord(minRecBuf * 2)
            if (audioRecord == null || audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord?.release()
                _state.value = _state.value.copy(
                    isMonitorActive = false,
                    isRecordingClip = false,
                    errorMessage = "Unable to initialize microphone"
                )
                return@launch
            }

            val trackBuilder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minTrackBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            val audioTrack = runCatching { trackBuilder.build() }.getOrNull()
            if (audioTrack == null || audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                audioRecord.release()
                audioTrack?.release()
                _state.value = _state.value.copy(
                    isMonitorActive = false,
                    isRecordingClip = false,
                    errorMessage = "Unable to initialize audio output"
                )
                return@launch
            }

            val recordingCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                object : AudioManager.AudioRecordingCallback() {
                    override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
                        val sessionId = audioRecord.audioSessionId
                        val mine = configs?.firstOrNull { it.clientAudioSessionId == sessionId }
                        val silenced = mine?.isClientSilenced == true
                        _state.value = _state.value.copy(micSilencedByCall = silenced)
                    }
                }.also { cb ->
                    runCatching {
                        audioRecord.registerAudioRecordingCallback(context.mainExecutor, cb)
                    }
                }
            } else null

            _state.value = _state.value.copy(
                isMonitorActive = true,
                isRecordingClip = recordClip,
                micSilencedByCall = false,
                errorMessage = null
            )

            val frameSize = 256
            val inputBuf = ShortArray(frameSize)
            val outputBuf = ShortArray(frameSize)
            val byteOut = ByteArray(frameSize * 2)
            val dsp = VoiceDspProcessor(SAMPLE_RATE)

            try {
                audioRecord.startRecording()
                audioTrack.play()

                while (isActive) {
                    val read = audioRecord.read(inputBuf, 0, frameSize)
                    if (read <= 0) continue

                    val preset = _state.value.activePreset
                    val level = dsp.processSamples(inputBuf, outputBuf, read, preset)

                    _state.value = _state.value.copy(inputLevel = level)

                    ByteBuffer.wrap(byteOut).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        .put(outputBuf, 0, read)

                    if (_state.value.isMonitorActive) {
                        audioTrack.write(byteOut, 0, read * 2)
                    }
                    if (_state.value.isRecordingClip) {
                        clipStream?.write(byteOut, 0, read * 2)
                    }
                }
            } finally {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && recordingCallback != null) {
                    runCatching { audioRecord.unregisterAudioRecordingCallback(recordingCallback) }
                }
                runCatching { audioRecord.stop() }
                runCatching { audioRecord.release() }
                runCatching { audioTrack.stop() }
                runCatching { audioTrack.release() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun buildLowLatencyMicRecord(bufferSize: Int): AudioRecord? {
        return runCatching {
            val builder = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setPrivacySensitive(false)
            }
            builder.build()
        }.getOrNull()
    }

    fun stopAndSaveIfRecording(context: Context) {
        val wasRecording = _state.value.isRecordingClip
        val pcmBytes = clipStream?.toByteArray()
        clipStream = null
        workerJob?.cancel()
        workerJob = null
        _state.value = _state.value.copy(
            isMonitorActive = false,
            isRecordingClip = false,
            micSilencedByCall = false,
            inputLevel = 0f
        )

        if (wasRecording && pcmBytes != null && pcmBytes.isNotEmpty()) {
            scope.launch {
                val saved = saveWavToMediaStore(context, pcmBytes, _state.value.activePreset)
                if (saved != null) {
                    _state.value = _state.value.copy(
                        lastSavedClipName = saved.first,
                        lastSavedClipUri = saved.second.toString()
                    )
                }
            }
        }
    }

    fun shareLastSavedClip(context: Context): Boolean {
        val uriStr = _state.value.lastSavedClipUri ?: return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Send Altered Voice Clip").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun saveWavToMediaStore(
        context: Context,
        pcmData: ByteArray,
        preset: VoicePreset
    ): Pair<String, Uri>? {
        val fileName = "GameTurbo_Voice_${preset.name}_${System.currentTimeMillis()}.wav"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/GameTurbo")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null

        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(buildWavHeader(pcmData.size, SAMPLE_RATE, 1, 16))
                out.write(pcmData)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            fileName to uri
        }.getOrNull()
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
