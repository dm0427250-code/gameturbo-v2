package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.RecordingAudioSource
import com.example.data.model.RecordingFileItem
import com.example.data.model.RecordingResolution
import com.example.data.model.RecordingSettings
import com.example.data.model.RecordingStatus
import com.example.data.model.VoicePreset
import com.example.data.repository.TurboPreferencesRepository
import com.example.data.system.HardwareCapabilityDetector
import com.example.data.system.VoiceDspProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.min

object ScreenRecordState {
    private val _status = MutableStateFlow(RecordingStatus())
    val status: StateFlow<RecordingStatus> = _status.asStateFlow()

    internal fun update(transform: (RecordingStatus) -> RecordingStatus) {
        _status.value = transform(_status.value)
    }

    suspend fun loadSavedRecordings(context: Context): List<RecordingFileItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<RecordingFileItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("GameTurbo_%")
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val durationMs = cursor.getLong(durCol)
                    result.add(
                        RecordingFileItem(
                            id = id,
                            displayName = cursor.getString(nameCol) ?: "Recording.mp4",
                            uriString = uri.toString(),
                            sizeMb = (sizeBytes / (1024f * 1024f)),
                            durationSec = (durationMs / 1000L).toInt(),
                            dateAddedSec = cursor.getLong(dateCol)
                        )
                    )
                }
            }
        }
        result
    }

    suspend fun deleteRecording(context: Context, uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.delete(Uri.parse(uriString), null, null) > 0
        }.getOrDefault(false)
    }
}

class ScreenRecordService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null

    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var mediaMuxer: MediaMuxer? = null

    private val muxerLock = Any()
    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false
    private var expectAudioTrack = false

    private val isCapturing = AtomicBoolean(false)
    private val isPausedFlag = AtomicBoolean(false)
    private val isMicMutedFlag = AtomicBoolean(false)

    private var pauseStartNs = 0L
    private var totalPausedDurationNs = 0L

    private var videoDrainJob: Job? = null
    private var audioCaptureJob: Job? = null
    private var timerJob: Job? = null
    private var autoCollapseJob: Job? = null
    private var settingsObserveJob: Job? = null

    private var outputPfd: ParcelFileDescriptor? = null
    private var outputUri: Uri? = null
    private var outputFileName: String? = null

    private var rainbowEdgeGlowOverlay: RainbowEdgeGlowOverlay? = null

    @Volatile
    private var activeVoicePreset: VoicePreset = VoicePreset.ORIGINAL

    @Volatile
    private var applyVoiceChangerToMic: Boolean = true

    // Dim floating recording control pill
    private var floatingPillRoot: LinearLayout? = null
    private var floatingPillParams: WindowManager.LayoutParams? = null
    private var tvPillTimer: TextView? = null
    private var pillDotView: View? = null
    private var pillActionsContainer: LinearLayout? = null
    private var ivPillPauseResume: ImageView? = null
    private var ivPillMic: ImageView? = null
    private var pillExpanded = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        rainbowEdgeGlowOverlay = RainbowEdgeGlowOverlay(this, windowManager)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RECORD -> {
                stopAndFinalizeRecording()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                togglePauseResume()
                return START_STICKY
            }
            ACTION_TOGGLE_MIC -> {
                toggleMicMute()
                return START_STICKY
            }
            ACTION_START_RECORD -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode == Int.MIN_VALUE || resultData == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundWithType("Preparing zero-lag capture...")
                scope.launch {
                    beginCapture(resultCode, resultData)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopAndFinalizeRecording()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun beginCapture(resultCode: Int, resultData: Intent) {
        val prefsRepo = TurboPreferencesRepository(this)
        val savedSettings = prefsRepo.recordingSettingsFlow.first()
        val initialGlobal = prefsRepo.globalSettingsFlow.first()
        activeVoicePreset = initialGlobal.voicePreset
        applyVoiceChangerToMic = initialGlobal.voiceChangerInRecordingEnabled
        val hwProfile = HardwareCapabilityDetector(this).detectRecordingProfile()
        val effectiveSettings = resolveSafeSettings(savedSettings, hwProfile)
        val (videoWidth, videoHeight, densityDpi) = computeAlignedDimensions(effectiveSettings.resolution)

        val fileName = "GameTurbo_${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/GameTurbo")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val uri = contentResolver.insert(collection, values)
        val pfd = uri?.let { runCatching { contentResolver.openFileDescriptor(it, "rw") }.getOrNull() }
        if (uri == null || pfd == null) {
            ScreenRecordState.update {
                it.copy(isRecording = false, lastSavedMessage = "Failed to open video file")
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        outputUri = uri
        outputPfd = pfd
        outputFileName = fileName

        val hasMicPerm = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        val requestedAudio = effectiveSettings.audioSource
        val canCaptureInternal = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (requestedAudio == RecordingAudioSource.INTERNAL || requestedAudio == RecordingAudioSource.INTERNAL_AND_MIC)
        val canCaptureMic = hasMicPerm &&
            (requestedAudio == RecordingAudioSource.MIC || requestedAudio == RecordingAudioSource.INTERNAL_AND_MIC)

        expectAudioTrack = canCaptureInternal || canCaptureMic
        isMicMutedFlag.set(!canCaptureMic)

        val started = runCatching {
            val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpManager.getMediaProjection(resultCode, resultData)
                ?: error("MediaProjection unavailable")
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopAndFinalizeRecording()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }, null)
            mediaProjection = projection

            val vFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                videoWidth,
                videoHeight
            ).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, effectiveSettings.bitrateMbps * 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, effectiveSettings.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val vCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            vCodec.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = vCodec.createInputSurface()
            vCodec.start()
            videoEncoder = vCodec
            inputSurface = surface

            if (expectAudioTrack) {
                val aFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    AUDIO_SAMPLE_RATE,
                    1
                ).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }
                val aCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                aCodec.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                aCodec.start()
                audioEncoder = aCodec
            }

            mediaMuxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            videoTrackIndex = -1
            audioTrackIndex = -1
            muxerStarted = false
            totalPausedDurationNs = 0L
            pauseStartNs = 0L
            isPausedFlag.set(false)
            isCapturing.set(true)

            virtualDisplay = projection.createVirtualDisplay(
                "GameTurboCapture",
                videoWidth,
                videoHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
            )

            startVideoDrainLoop(vCodec)
            if (expectAudioTrack) {
                startAudioCaptureAndDrainLoop(projection, canCaptureInternal, canCaptureMic)
            }
            true
        }.getOrDefault(false)

        if (!started) {
            cleanupCodecsAndFiles(deleteFile = true)
            ScreenRecordState.update {
                it.copy(isRecording = false, lastSavedMessage = "Encoder setup failed")
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val actualAudioMode = when {
            canCaptureInternal && canCaptureMic -> RecordingAudioSource.INTERNAL_AND_MIC
            canCaptureInternal -> RecordingAudioSource.INTERNAL
            canCaptureMic -> RecordingAudioSource.MIC
            else -> RecordingAudioSource.NONE
        }

        startForegroundWithType("Recording ${effectiveSettings.resolution.label} @ ${effectiveSettings.fps} FPS")
        ScreenRecordState.update {
            RecordingStatus(
                isRecording = true,
                isPaused = false,
                isMicMuted = isMicMutedFlag.get(),
                elapsedSeconds = 0,
                activeResolutionLabel = effectiveSettings.resolution.label,
                activeFps = effectiveSettings.fps,
                activeAudioSource = actualAudioMode,
                lastSavedMessage = null
            )
        }

        if (effectiveSettings.rainbowEdgeGlowEnabled) {
            rainbowEdgeGlowOverlay?.show(effectiveSettings.edgeGlowBrightness)
        }
        startLiveSettingsObserver(prefsRepo)
        showFloatingTimerPill()
        startTimerLoop()
    }

    private fun startLiveSettingsObserver(prefsRepo: TurboPreferencesRepository) {
        settingsObserveJob?.cancel()
        settingsObserveJob = scope.launch {
            launch {
                prefsRepo.recordingSettingsFlow.collect { rec ->
                    if (isCapturing.get()) {
                        if (rec.rainbowEdgeGlowEnabled) {
                            rainbowEdgeGlowOverlay?.show(rec.edgeGlowBrightness)
                        } else {
                            rainbowEdgeGlowOverlay?.hide()
                        }
                    }
                }
            }
            launch {
                prefsRepo.globalSettingsFlow.collect { global ->
                    activeVoicePreset = global.voicePreset
                    applyVoiceChangerToMic = global.voiceChangerInRecordingEnabled
                }
            }
        }
    }

    private fun startVideoDrainLoop(vCodec: MediaCodec) {
        videoDrainJob = scope.launch(Dispatchers.IO) {
            val bufferInfo = MediaCodec.BufferInfo()
            var lastVideoPtsUs = -1L

            while (isCapturing.get()) {
                val outIdx = runCatching { vCodec.dequeueOutputBuffer(bufferInfo, 10_000L) }.getOrDefault(-1)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        synchronized(muxerLock) {
                            val muxer = mediaMuxer ?: return@synchronized
                            if (videoTrackIndex == -1) {
                                videoTrackIndex = muxer.addTrack(vCodec.outputFormat)
                                maybeStartMuxerLocked()
                            }
                        }
                    }
                    outIdx >= 0 -> {
                        val encoded = vCodec.getOutputBuffer(outIdx)
                        if (encoded != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            !isPausedFlag.get()
                        ) {
                            synchronized(muxerLock) {
                                if (muxerStarted && videoTrackIndex >= 0) {
                                    val adjustedPtsUs = ((SystemClock.elapsedRealtimeNanos() - totalPausedDurationNs) / 1000L)
                                        .coerceAtLeast(lastVideoPtsUs + 1L)
                                    lastVideoPtsUs = adjustedPtsUs
                                    bufferInfo.presentationTimeUs = adjustedPtsUs
                                    encoded.position(bufferInfo.offset)
                                    encoded.limit(bufferInfo.offset + bufferInfo.size)
                                    runCatching { mediaMuxer?.writeSampleData(videoTrackIndex, encoded, bufferInfo) }
                                }
                            }
                        }
                        runCatching { vCodec.releaseOutputBuffer(outIdx, false) }
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioCaptureAndDrainLoop(
        projection: MediaProjection,
        useInternal: Boolean,
        useMic: Boolean
    ) {
        audioCaptureJob = scope.launch(Dispatchers.IO) {
            val aCodec = audioEncoder ?: return@launch
            val minBuf = AudioRecord.getMinBufferSize(
                AUDIO_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val internalRecord: AudioRecord? = if (useInternal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                        .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                        .addMatchingUsage(AudioAttributes.USAGE_GAME)
                        .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                        .build()
                    AudioRecord.Builder()
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(AUDIO_SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minBuf * 2)
                        .setAudioPlaybackCaptureConfig(config)
                        .build()
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            } else {
                null
            }

            val micRecord: AudioRecord? = if (useMic) {
                runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        AUDIO_SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            } else {
                null
            }

            if (internalRecord == null && micRecord == null) {
                synchronized(muxerLock) {
                    expectAudioTrack = false
                    maybeStartMuxerLocked()
                }
                return@launch
            }

            runCatching { internalRecord?.startRecording() }
            runCatching { micRecord?.startRecording() }

            val samplesPerChunk = 1024
            val internalBuf = ShortArray(samplesPerChunk)
            val micBuf = ShortArray(samplesPerChunk)
            val processedMicBuf = ShortArray(samplesPerChunk)
            val micDsp = VoiceDspProcessor(AUDIO_SAMPLE_RATE)
            val mixedBytes = ByteArray(samplesPerChunk * 2)
            val bufferInfo = MediaCodec.BufferInfo()
            var totalSamplesEncoded = 0L

            try {
                while (isCapturing.get()) {
                    val intRead = if (internalRecord != null) {
                        internalRecord.read(internalBuf, 0, samplesPerChunk)
                    } else 0
                    val micRead = if (micRecord != null) {
                        micRecord.read(micBuf, 0, samplesPerChunk)
                    } else 0

                    val readCount = maxOf(intRead, micRead).coerceAtLeast(0)
                    if (isPausedFlag.get() || readCount == 0) {
                        drainAudioEncoderLocked(aCodec, bufferInfo)
                        if (isPausedFlag.get()) delay(20L)
                        continue
                    }

                    val micMuted = isMicMutedFlag.get()
                    val preset = activeVoicePreset
                    val transformMic = !micMuted && applyVoiceChangerToMic && preset != VoicePreset.ORIGINAL && micRead > 0
                    if (transformMic) {
                        micDsp.processSamples(micBuf, processedMicBuf, micRead, preset)
                    }

                    val shortOut = ByteBuffer.wrap(mixedBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    for (i in 0 until readCount) {
                        val intSample = if (i < intRead) internalBuf[i].toInt() else 0
                        val micSample = when {
                            micMuted || i >= micRead -> 0
                            transformMic -> processedMicBuf[i].toInt()
                            else -> micBuf[i].toInt()
                        }
                        val mixed = (intSample + micSample).coerceIn(-32767, 32767).toShort()
                        shortOut.put(i, mixed)
                    }

                    val inIdx = runCatching { aCodec.dequeueInputBuffer(5_000L) }.getOrDefault(-1)
                    if (inIdx >= 0) {
                        val inBuf = aCodec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val byteCount = readCount * 2
                            inBuf.put(mixedBytes, 0, min(byteCount, inBuf.remaining()))
                            val ptsUs = (totalSamplesEncoded * 1_000_000L) / AUDIO_SAMPLE_RATE
                            totalSamplesEncoded += readCount
                            aCodec.queueInputBuffer(inIdx, 0, byteCount, ptsUs, 0)
                        }
                    }
                    drainAudioEncoderLocked(aCodec, bufferInfo)
                }
            } finally {
                runCatching { internalRecord?.stop() }
                runCatching { internalRecord?.release() }
                runCatching { micRecord?.stop() }
                runCatching { micRecord?.release() }
            }
        }
    }

    private fun drainAudioEncoderLocked(aCodec: MediaCodec, bufferInfo: MediaCodec.BufferInfo) {
        while (true) {
            val outIdx = runCatching { aCodec.dequeueOutputBuffer(bufferInfo, 0L) }.getOrDefault(-1)
            when {
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        val muxer = mediaMuxer ?: return@synchronized
                        if (audioTrackIndex == -1) {
                            audioTrackIndex = muxer.addTrack(aCodec.outputFormat)
                            maybeStartMuxerLocked()
                        }
                    }
                }
                outIdx >= 0 -> {
                    val encoded = aCodec.getOutputBuffer(outIdx)
                    if (encoded != null && bufferInfo.size > 0 &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                        !isPausedFlag.get()
                    ) {
                        synchronized(muxerLock) {
                            if (muxerStarted && audioTrackIndex >= 0) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                runCatching { mediaMuxer?.writeSampleData(audioTrackIndex, encoded, bufferInfo) }
                            }
                        }
                    }
                    runCatching { aCodec.releaseOutputBuffer(outIdx, false) }
                }
                else -> break
            }
        }
    }

    private fun maybeStartMuxerLocked() {
        if (muxerStarted) return
        val videoReady = videoTrackIndex >= 0
        val audioReady = !expectAudioTrack || audioTrackIndex >= 0
        if (videoReady && audioReady) {
            runCatching {
                mediaMuxer?.start()
                muxerStarted = true
            }
        }
    }

    private fun togglePauseResume() {
        if (!isCapturing.get()) return
        val nowPaused = !isPausedFlag.get()
        if (nowPaused) {
            pauseStartNs = SystemClock.elapsedRealtimeNanos()
            isPausedFlag.set(true)
        } else {
            if (pauseStartNs > 0L) {
                totalPausedDurationNs += (SystemClock.elapsedRealtimeNanos() - pauseStartNs)
                pauseStartNs = 0L
            }
            isPausedFlag.set(false)
        }
        ScreenRecordState.update { it.copy(isPaused = nowPaused) }
        refreshFloatingPillUi()
        startForegroundWithType(if (nowPaused) "Recording Paused" else "Recording Active")
    }

    private fun toggleMicMute() {
        val nextMuted = !isMicMutedFlag.get()
        isMicMutedFlag.set(nextMuted)
        ScreenRecordState.update { it.copy(isMicMuted = nextMuted) }
        refreshFloatingPillUi()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && isCapturing.get()) {
                delay(1000L)
                if (!isPausedFlag.get()) {
                    ScreenRecordState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                    refreshFloatingPillUi()
                }
            }
        }
    }

    /**
     * Separate dim floating circular/capsule timer pill shown while recording.
     * Shows elapsed time (freezes at exact time on pause), and clicking expands
     * Pause/Resume, Stop & Save, and Mic On/Off icon controls.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingTimerPill() {
        if (floatingPillRoot != null || !Settings.canDrawOverlays(this)) return
        val density = resources.displayMetrics.density

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#B80B0E14"))
                setStroke((1.2f * density).toInt(), Color.parseColor("#88FF3D57"))
                cornerRadius = 24 * density
            }
            setPadding((10 * density).toInt(), (7 * density).toInt(), (10 * density).toInt(), (7 * density).toInt())
            alpha = 0.65f
        }

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF3D57"))
            }
        }.also { pillDotView = it }
        root.addView(dot, LinearLayout.LayoutParams((8 * density).toInt(), (8 * density).toInt()))

        val timerTv = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.parseColor("#F2F6FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setPadding((6 * density).toInt(), 0, (4 * density).toInt(), 0)
        }.also { tvPillTimer = it }
        root.addView(timerTv)

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }.also { pillActionsContainer = it }

        val pauseBtn = pillIconButton(R.drawable.ic_turbo_pause, "#FFB300", density) {
            togglePauseResume()
            schedulePillAutoCollapse()
        }.also { ivPillPauseResume = it }

        val micBtn = pillIconButton(R.drawable.ic_turbo_mic_on, "#00E5FF", density) {
            toggleMicMute()
            schedulePillAutoCollapse()
        }.also { ivPillMic = it }

        val stopBtn = pillIconButton(R.drawable.ic_turbo_stop, "#FF3D57", density) {
            stopAndFinalizeRecording()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        actionsRow.addView(pauseBtn, pillBtnLp(density))
        actionsRow.addView(micBtn, pillBtnLp(density))
        actionsRow.addView(stopBtn, pillBtnLp(density))
        root.addView(actionsRow)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (16 * density).toInt()
            y = (110 * density).toInt()
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = params.x
        var startY = params.y
        var moved = false

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > 10 * density || abs(dy) > 10 * density) {
                        moved = true
                        params.x = (startX - dx.toInt()).coerceAtLeast(8)
                        params.y = (startY + dy.toInt()).coerceAtLeast(40)
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        pillExpanded = !pillExpanded
                        actionsRow.visibility = if (pillExpanded) View.VISIBLE else View.GONE
                        root.animate().alpha(if (pillExpanded) 0.96f else 0.65f).setDuration(150L).start()
                        if (pillExpanded) schedulePillAutoCollapse() else autoCollapseJob?.cancel()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(root, params)
            floatingPillRoot = root
            floatingPillParams = params
            refreshFloatingPillUi()
        }
    }

    private fun schedulePillAutoCollapse() {
        autoCollapseJob?.cancel()
        autoCollapseJob = scope.launch {
            delay(4500L)
            pillExpanded = false
            pillActionsContainer?.visibility = View.GONE
            floatingPillRoot?.animate()?.alpha(0.65f)?.setDuration(220L)?.start()
        }
    }

    private fun pillIconButton(resId: Int, tintHex: String, density: Float, onClick: () -> Unit): ImageView {
        return ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(Color.parseColor(tintHex))
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#243044"))
                cornerRadius = 14 * density
            }
            setOnClickListener { onClick() }
        }
    }

    private fun pillBtnLp(density: Float): LinearLayout.LayoutParams {
        val size = (30 * density).toInt()
        return LinearLayout.LayoutParams(size, size).apply {
            marginStart = (6 * density).toInt()
        }
    }

    private fun refreshFloatingPillUi() {
        val status = ScreenRecordState.status.value
        val mins = status.elapsedSeconds / 60
        val secs = status.elapsedSeconds % 60
        tvPillTimer?.text = String.format(Locale.US, "%02d:%02d", mins, secs)

        val dotDrawable = pillDotView?.background as? GradientDrawable
        dotDrawable?.setColor(Color.parseColor(if (status.isPaused) "#FFB300" else "#FF3D57"))

        ivPillPauseResume?.setImageResource(
            if (status.isPaused) R.drawable.ic_turbo_play else R.drawable.ic_turbo_pause
        )
        ivPillPauseResume?.setColorFilter(
            Color.parseColor(if (status.isPaused) "#00E676" else "#FFB300")
        )

        val supportsMic = status.activeAudioSource == RecordingAudioSource.MIC ||
            status.activeAudioSource == RecordingAudioSource.INTERNAL_AND_MIC
        ivPillMic?.visibility = if (supportsMic) View.VISIBLE else View.GONE
        ivPillMic?.setImageResource(
            if (status.isMicMuted) R.drawable.ic_turbo_mic_off else R.drawable.ic_turbo_mic_on
        )
        ivPillMic?.setColorFilter(
            Color.parseColor(if (status.isMicMuted) "#94A3B8" else "#00E5FF")
        )
    }

    private fun removeFloatingTimerPill() {
        autoCollapseJob?.cancel()
        floatingPillRoot?.let { runCatching { windowManager.removeView(it) } }
        floatingPillRoot = null
        floatingPillParams = null
        pillActionsContainer = null
        pillExpanded = false
    }

    private fun stopAndFinalizeRecording() {
        rainbowEdgeGlowOverlay?.hide()
        settingsObserveJob?.cancel()
        if (!isCapturing.getAndSet(false)) {
            removeFloatingTimerPill()
            return
        }

        timerJob?.cancel()
        videoDrainJob?.cancel()
        audioCaptureJob?.cancel()
        removeFloatingTimerPill()

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { videoEncoder?.signalEndOfInputStream() }
        cleanupCodecsAndFiles(deleteFile = false)

        val savedName = outputFileName
        outputFileName = null

        ScreenRecordState.update {
            RecordingStatus(
                isRecording = false,
                isPaused = false,
                isMicMuted = false,
                elapsedSeconds = 0,
                lastSavedMessage = savedName?.let { "Saved $it to Movies/GameTurbo" }
            )
        }
    }

    private fun cleanupCodecsAndFiles(deleteFile: Boolean) {
        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        synchronized(muxerLock) {
            if (muxerStarted) {
                runCatching { mediaMuxer?.stop() }
            }
            runCatching { mediaMuxer?.release() }
            mediaMuxer = null
            muxerStarted = false
            videoTrackIndex = -1
            audioTrackIndex = -1
        }

        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        runCatching { outputPfd?.close() }
        outputPfd = null

        val uri = outputUri
        outputUri = null
        if (uri != null) {
            if (deleteFile) {
                runCatching { contentResolver.delete(uri, null, null) }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                runCatching { contentResolver.update(uri, doneValues, null, null) }
            }
        }
    }

    private fun resolveSafeSettings(
        saved: RecordingSettings,
        hw: com.example.data.model.HardwareRecordingProfile
    ): RecordingSettings {
        if (saved.autoDetectStable) {
            return saved.copy(
                resolution = hw.recommendedResolution,
                fps = hw.recommendedFps,
                bitrateMbps = hw.recommendedBitrateMbps
            )
        }
        val clampedRes = if (saved.resolution.shortSidePx > hw.maxSafeResolution.shortSidePx) {
            hw.maxSafeResolution
        } else {
            saved.resolution
        }
        val clampedFps = min(saved.fps, hw.maxSafeFps).coerceAtLeast(24)
        val clampedBitrate = saved.bitrateMbps.coerceIn(2, 12)
        return saved.copy(
            resolution = clampedRes,
            fps = clampedFps,
            bitrateMbps = clampedBitrate
        )
    }

    private fun computeAlignedDimensions(target: RecordingResolution): Triple<Int, Int, Int> {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = resources.displayMetrics
        val rawW = display?.mode?.physicalWidth ?: metrics.widthPixels
        val rawH = display?.mode?.physicalHeight ?: metrics.heightPixels
        val isPortrait = rawH >= rawW
        val shortSide = min(rawW, rawH).coerceAtLeast(480)
        val longSide = maxOf(rawW, rawH).coerceAtLeast(640)

        val targetShort = min(target.shortSidePx, shortSide)
        val scale = targetShort.toFloat() / shortSide.toFloat()
        val targetLong = (longSide * scale).toInt()

        val width = ((if (isPortrait) targetShort else targetLong) / 16) * 16
        val height = ((if (isPortrait) targetLong else targetShort) / 16) * 16
        return Triple(width.coerceAtLeast(320), height.coerceAtLeast(320), metrics.densityDpi)
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Game Turbo Recorder",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active screen recording status"
        }
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundWithType(statusText: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).apply { action = ACTION_STOP_RECORD },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Game Turbo Screen Recorder")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val CHANNEL_ID = "game_turbo_recorder_channel"
        private const val NOTIFICATION_ID = 4092

        private const val ACTION_START_RECORD = "com.example.action.START_RECORD"
        private const val ACTION_STOP_RECORD = "com.example.action.STOP_RECORD"
        private const val ACTION_TOGGLE_PAUSE = "com.example.action.TOGGLE_PAUSE_RECORD"
        private const val ACTION_TOGGLE_MIC = "com.example.action.TOGGLE_MIC_RECORD"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"

        fun startRecording(context: Context, resultCode: Int, resultData: Intent) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_START_RECORD
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
            }
            context.startForegroundService(intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_STOP_RECORD
            }
            context.startService(intent)
        }

        fun togglePause(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
            context.startService(intent)
        }

        fun toggleMic(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_TOGGLE_MIC
            }
            context.startService(intent)
        }
    }
}
