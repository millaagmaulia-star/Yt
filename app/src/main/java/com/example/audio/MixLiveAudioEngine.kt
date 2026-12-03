package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import com.example.model.CaptureStatus
import com.example.model.ChannelState
import com.example.model.ChannelType
import com.example.model.MasterState
import com.example.model.MeterState
import com.example.model.UsbAudioStatus
import com.example.model.VirtualCableState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

class MixLiveAudioEngine(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val sampleRate: Int = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
        ?.toIntOrNull()?.takeIf { it == 44100 || it == 48000 } ?: 48000
    private val nativeBurstFrames: Int = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
        ?.toIntOrNull()?.coerceIn(48, 512) ?: 192
    private val maxFramesPerBlock = 256

    private val wavRecorder = WavRecorder(context, sampleRate)
    private val backingTrackDecoder = BackingTrackDecoder(context, sampleRate)

    private val _usbStatus = MutableStateFlow(UsbAudioStatus())
    val usbStatus: StateFlow<UsbAudioStatus> = _usbStatus.asStateFlow()

    private val _meterState = MutableStateFlow(MeterState())
    val meterState: StateFlow<MeterState> = _meterState.asStateFlow()

    private val _captureStatus = MutableStateFlow(CaptureStatus())
    val captureStatus: StateFlow<CaptureStatus> = _captureStatus.asStateFlow()

    @Volatile
    private var ch1State = ChannelState(1, ChannelType.VOCAL_1, "CH 1", "CH 1: KARAOKE", "MIC 1 USB-L")

    @Volatile
    private var ch2State = ChannelState(2, ChannelType.VOCAL_2, "CH 2", "CH 2: NGOBROL", "MIC 2 USB-R")

    @Volatile
    private var ch3State = ChannelState(3, ChannelType.YOUTUBE_CAPTURE, "CH 3", "CH 3: YOUTUBE", "SYS AUDIO")

    @Volatile
    private var ch4State = ChannelState(4, ChannelType.SUB_MIX_BUS, "CH 4", "CH 4: SUB-MIX", "BUS 1+2+3")

    @Volatile
    private var masterState = MasterState(directMonitorEnabled = true)

    @Volatile
    private var virtualCableState = VirtualCableState()

    @Volatile
    private var isEngineRunning = false

    @Volatile
    private var hasMicPermission = false

    @Volatile
    private var deviceRoutingVersion = 0

    @Volatile
    private var preferredInputDevice: AudioDeviceInfo? = null

    @Volatile
    private var preferredOutputDevice: AudioDeviceInfo? = null

    private val sysCaptureLock = Any()
    private var engineThread: Thread? = null
    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null

    @Volatile
    private var systemCaptureRecord: AudioRecord? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioDevices()
        }
    }

    init {
        try {
            audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        } catch (_: Exception) {
        }
        refreshAudioDevices()
    }

    private fun isUsbDevice(device: AudioDeviceInfo): Boolean {
        return device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
    }

    fun refreshAudioDevices() {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        // Prefer dedicated USB OTG interface/soundcard over headset/built-in mic
        val usbInput = inputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE }
            ?: inputs.firstOrNull { isUsbDevice(it) }
        val headsetInput = inputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        preferredInputDevice = usbInput ?: headsetInput

        // Auto-detect USB DAC / USB OTG Soundcard outputs, preferring TYPE_USB_DEVICE (Hi-Fi DAC / OTG Soundcard)
        val usbOutput = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE }
            ?: outputs.firstOrNull { isUsbDevice(it) }
        val wiredHeadphones = outputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                device.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                device.type == AudioDeviceInfo.TYPE_AUX_LINE
        }
        preferredOutputDevice = usbOutput ?: wiredHeadphones

        val inName = usbInput?.productName?.toString()?.trim()?.uppercase()?.take(16)
            ?: if (headsetInput != null) "HEADSET MIC" else "INTERNAL MIC"
        val outName = usbOutput?.productName?.toString()?.trim()?.uppercase()?.take(16)
            ?: wiredHeadphones?.productName?.toString()?.trim()?.uppercase()?.take(16)
            ?: "SPEAKER"

        val outTypeLabel = when {
            usbOutput != null && usbInput != null -> "USB OTG"
            usbOutput != null -> "USB DAC"
            wiredHeadphones != null -> "HEADSET"
            else -> "SPEAKER"
        }

        val outSampleRate = (usbOutput?.sampleRates?.maxOrNull()
            ?: wiredHeadphones?.sampleRates?.maxOrNull()
            ?: sampleRate).coerceAtLeast(44100)

        // Empty channelCounts on Android AudioDeviceInfo means arbitrary channel counts supported
        val maxInputChannels = usbInput?.channelCounts?.let { counts ->
            if (counts.isEmpty()) 2 else counts.maxOrNull() ?: 1
        } ?: 1

        _usbStatus.value = UsbAudioStatus(
            isUsbConnected = (usbInput != null || usbOutput != null),
            isUsbInputConnected = usbInput != null,
            isOutputUsbConnected = usbOutput != null,
            isWiredHeadsetConnected = (wiredHeadphones != null || headsetInput != null),
            deviceName = inName.ifEmpty { "USB OTG" },
            outputDeviceName = outName.ifEmpty { outTypeLabel },
            outputTypeLabel = outTypeLabel,
            inputChannelCount = maxInputChannels.coerceAtLeast(1),
            outputSampleRateHz = outSampleRate
        )
        deviceRoutingVersion++
    }

    fun updateParameters(
        ch1: ChannelState,
        ch2: ChannelState,
        ch3: ChannelState,
        ch4: ChannelState,
        master: MasterState,
        virtualCable: VirtualCableState = virtualCableState
    ) {
        val prevVc = this.virtualCableState
        this.ch1State = ch1
        this.ch2State = ch2
        this.ch3State = ch3
        this.ch4State = ch4
        this.masterState = master
        this.virtualCableState = virtualCable
        if (prevVc.asioBufferFrames != virtualCable.asioBufferFrames ||
            prevVc.antiFeedbackAec != virtualCable.antiFeedbackAec
        ) {
            deviceRoutingVersion++
        }
    }

    fun startAudioEngine(micPermissionGranted: Boolean) {
        hasMicPermission = micPermissionGranted
        refreshAudioDevices()
        if (isEngineRunning) return
        isEngineRunning = true

        engineThread = thread(start = true, name = "MixLiveDspEngine", isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            runDspLoop()
        }
    }

    fun stopAudioEngine() {
        isEngineRunning = false
        engineThread?.interrupt()
        engineThread = null
        stopSystemAudioCapture()
        backingTrackDecoder.stop()
        if (wavRecorder.isRecording) {
            wavRecorder.stopRecording()
        }
    }

    fun startRecording(): Boolean = wavRecorder.startRecording()

    fun stopRecording(): Pair<String?, Uri?> = wavRecorder.stopRecording()

    @SuppressLint("MissingPermission")
    fun startSystemAudioCapture(projection: MediaProjection): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        // Preserve MediaCaptureForegroundService when starting/replacing projection
        stopSystemAudioCapture(stopService = false)
        backingTrackDecoder.stop()

        return synchronized(sysCaptureLock) {
            try {
                val callback = object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopSystemAudioCapture(stopService = true)
                    }
                }
                projection.registerCallback(callback, mainHandler)
                projectionCallback = callback
                mediaProjection = projection

                // CRITICAL ANTI-FEEDBACK FIX: excludeUid(Process.myUid()) prevents capturing mixLIVE's own monitor AudioTrack!
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .excludeUid(Process.myUid())
                    .build()

                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(sampleRate / 10 * 4) // ~100ms stereo capture buffer prevents burst drops

                val record = AudioRecord.Builder()
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setAudioPlaybackCaptureConfig(config)
                    .build()

                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    record.release()
                    throw IllegalStateException("AudioPlaybackCapture record uninitialized")
                }

                record.startRecording()
                systemCaptureRecord = record
                _captureStatus.value = CaptureStatus(
                    isSystemAudioCapturing = true,
                    isBackingTrackLoaded = false,
                    sourceLabel = "YOUTUBE / SYS LIVE"
                )
                true
            } catch (_: Exception) {
                stopSystemAudioCaptureLocked(stopService = true)
                false
            }
        }
    }

    fun stopSystemAudioCapture(stopService: Boolean = true) {
        synchronized(sysCaptureLock) {
            stopSystemAudioCaptureLocked(stopService = stopService)
        }
    }

    private fun stopSystemAudioCaptureLocked(stopService: Boolean) {
        try {
            systemCaptureRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            systemCaptureRecord?.release()
        } catch (_: Exception) {
        }
        systemCaptureRecord = null

        val proj = mediaProjection
        val cb = projectionCallback
        mediaProjection = null
        projectionCallback = null
        if (proj != null) {
            if (cb != null) {
                try {
                    proj.unregisterCallback(cb)
                } catch (_: Exception) {
                }
            }
            try {
                proj.stop()
            } catch (_: Exception) {
            }
        }
        if (stopService) {
            try {
                context.stopService(Intent(context, MediaCaptureForegroundService::class.java))
            } catch (_: Exception) {
            }
        }
        if (_captureStatus.value.isSystemAudioCapturing) {
            _captureStatus.value = CaptureStatus()
        }
    }

    fun loadBackingTrack(uri: Uri, displayName: String) {
        stopSystemAudioCapture()
        _captureStatus.value = CaptureStatus(
            isSystemAudioCapturing = false,
            isBackingTrackLoaded = true,
            sourceLabel = displayName.uppercase().take(18)
        )
        backingTrackDecoder.startFromUri(uri) {
            _captureStatus.value = CaptureStatus()
        }
    }

    fun stopBackingTrack() {
        backingTrackDecoder.stop()
        _captureStatus.value = CaptureStatus()
    }

    @SuppressLint("MissingPermission")
    private fun tryOpenMicRecord(
        channelMask: Int,
        sources: List<Int>,
        bufferSizeBytes: Int,
        targetDevice: AudioDeviceInfo?
    ): AudioRecord? {
        val drainScratch = ShortArray(512)
        for (source in sources) {
            try {
                val rec = AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelMask)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSizeBytes)
                    .build()
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    continue
                }
                if (targetDevice != null) {
                    val accepted = rec.setPreferredDevice(targetDevice)
                    if (!accepted) {
                        rec.setPreferredDevice(null)
                    }
                }
                rec.startRecording()
                if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    rec.release()
                    continue
                }
                // Discard any startup pre-roll backlog immediately so latency stays near zero
                repeat(4) {
                    if (rec.read(drainScratch, 0, drainScratch.size, AudioRecord.READ_NON_BLOCKING) <= 0) {
                        return rec
                    }
                }
                return rec
            } catch (_: Exception) {
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun createMicAudioRecord(blockFrames: Int): Pair<AudioRecord?, Boolean> {
        if (!hasMicPermission) return Pair(null, false)
        val usb = _usbStatus.value
        val targetIn = preferredInputDevice

        // Avoid AudioSource.UNPROCESSED -20dB silent capsule trap and VOICE_COMMUNICATION VoIP sidetone.
        // USB OTG soundcards use standard MIC source cleanly with full hardware preamp level.
        val candidateSources = if (usb.isUsbInputConnected) {
            listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_RECOGNITION)
        } else {
            listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        }

        // Only open stereo input when a multi-channel USB OTG soundcard input is connected
        if (usb.isUsbInputConnected && usb.inputChannelCount >= 2) {
            val stereoMin = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (stereoMin > 0) {
                val bufBytes = max(stereoMin, blockFrames * 4 * 2)
                val stereoRec = tryOpenMicRecord(AudioFormat.CHANNEL_IN_STEREO, candidateSources, bufBytes, targetIn)
                    ?: if (targetIn != null) tryOpenMicRecord(AudioFormat.CHANNEL_IN_STEREO, candidateSources, bufBytes, null) else null
                if (stereoRec != null) {
                    return Pair(stereoRec, true)
                }
            }
        }

        val monoMin = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (monoMin > 0) {
            val bufBytes = max(monoMin, blockFrames * 2 * 2)
            val monoRec = tryOpenMicRecord(AudioFormat.CHANNEL_IN_MONO, candidateSources, bufBytes, targetIn)
                ?: if (targetIn != null) tryOpenMicRecord(AudioFormat.CHANNEL_IN_MONO, candidateSources, bufBytes, null) else null
            if (monoRec != null) {
                return Pair(monoRec, false)
            }
        }
        return Pair(null, false)
    }

    private fun createMonitorAudioTrack(blockFrames: Int): AudioTrack? {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(blockFrames * 4)

            val attrBuilder = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Prevent system AudioPlaybackCapture from looping monitor output back
                attrBuilder.setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)
            }

            val builder = AudioTrack.Builder()
                .setAudioAttributes(attrBuilder.build())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            val track = builder.build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                return null
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                // Clamp effective ring buffer to 2x hardware burst (~4-8ms) so latency never builds up
                // while remaining >= hardware period so USB OTG & headset DMA never stalls
                val minSafeFrames = max(nativeBurstFrames * 2, blockFrames * 2)
                val desiredFrames = max(blockFrames * 3, minSafeFrames)
                    .coerceAtMost(track.bufferCapacityInFrames)
                try {
                    track.bufferSizeInFrames = desiredFrames
                } catch (_: Exception) {
                }
            }
            val targetOut = preferredOutputDevice
            if (targetOut != null) {
                val accepted = track.setPreferredDevice(targetOut)
                if (!accepted) {
                    track.setPreferredDevice(null)
                }
            }
            track
        } catch (_: Exception) {
            null
        }
    }

    private fun runDspLoop() {
        var activeVc = virtualCableState
        var activeBlockFrames = activeVc.asioBufferFrames.coerceIn(64, maxFramesPerBlock)
        var (micRecord, isMicStereo) = createMicAudioRecord(activeBlockFrames)
        var monitorTrack = createMonitorAudioTrack(activeBlockFrames)

        val micShortBuf = ShortArray(maxFramesPerBlock * 2)
        val sysDrainChunkFrames = 512
        val sysShortBuf = ShortArray(sysDrainChunkFrames * 2)
        val sysRingCapacityFrames = 4096
        val sysRingBuf = ShortArray(sysRingCapacityFrames * 2)
        var sysRingReadFrame = 0
        var sysRingWriteFrame = 0
        var sysRingFrames = 0
        val outShortBuf = ShortArray(maxFramesPerBlock * 2)
        val monitorShortBuf = ShortArray(maxFramesPerBlock * 2)

        // Channel 1 DSP chain (7-Band EQ + broadcast vocal clarity sculpting)
        val ch1Hpf = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(80f, 0.707f) }
        val ch1Gate = NoiseGate(sampleRate.toFloat())
        val ch1Sculpt = VocalClaritySculpt(sampleRate.toFloat())
        val ch1Eq = SevenBandEq(sampleRate.toFloat())
        val ch1DeEsser = DynamicDeEsser(sampleRate.toFloat())
        val ch1Comp = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 5f, releaseMs = 80f)

        // Channel 2 DSP chain (7-Band EQ + broadcast vocal clarity sculpting)
        val ch2Hpf = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(80f, 0.707f) }
        val ch2Gate = NoiseGate(sampleRate.toFloat())
        val ch2Sculpt = VocalClaritySculpt(sampleRate.toFloat())
        val ch2Eq = SevenBandEq(sampleRate.toFloat())
        val ch2DeEsser = DynamicDeEsser(sampleRate.toFloat())
        val ch2Comp = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 5f, releaseMs = 80f)

        // Channel 3 DSP chain (Stereo 7-Band EQ)
        val ch3EqL = SevenBandEq(sampleRate.toFloat())
        val ch3EqR = SevenBandEq(sampleRate.toFloat())

        // Channel 4 Sub-Mix Bus DSP chain (300Hz -3dB boxiness cut + Stereo 7-Band EQ + Bus Comp)
        val ch4BoxCutL = BiquadFilter(sampleRate.toFloat()).apply { setPeaking(300f, -3f, 1.5f) }
        val ch4BoxCutR = BiquadFilter(sampleRate.toFloat()).apply { setPeaking(300f, -3f, 1.5f) }
        val ch4EqL = SevenBandEq(sampleRate.toFloat())
        val ch4EqR = SevenBandEq(sampleRate.toFloat())
        val ch4Comp = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 8f, releaseMs = 110f)

        // True-Stereo Wide FX Bus + Master Warmth + Studio Subwoofer + Stereo-Linked Master Limiter
        val fxBus = StudioFxBus(sampleRate)
        val warmth = AnalogTubeWarmth(sampleRate.toFloat())
        val subwoofer = StudioSubwooferProcessor(sampleRate.toFloat())
        val masterLimiter = StudioCompressor(sampleRate.toFloat(), ratio = 20f, attackMs = 1f, releaseMs = 50f)

        // Dedicated Monitor Bus DSP mirror (for Mix-Minus / HW Bypass / MP3 playback)
        val ch4BoxCutMonL = BiquadFilter(sampleRate.toFloat()).apply { setPeaking(300f, -3f, 1.5f) }
        val ch4BoxCutMonR = BiquadFilter(sampleRate.toFloat()).apply { setPeaking(300f, -3f, 1.5f) }
        val ch4EqMonL = SevenBandEq(sampleRate.toFloat())
        val ch4EqMonR = SevenBandEq(sampleRate.toFloat())
        val ch4CompMon = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 8f, releaseMs = 110f)
        val warmthMon = AnalogTubeWarmth(sampleRate.toFloat())
        val subwooferMon = StudioSubwooferProcessor(sampleRate.toFloat())
        val masterLimiterMon = StudioCompressor(sampleRate.toFloat(), ratio = 20f, attackMs = 1f, releaseMs = 50f)

        // Sidechain envelope follower
        var vocalSidechainEnv = 0f
        val scAttack = exp(-1f / (0.004f * sampleRate))
        val scRelease = exp(-1f / (0.180f * sampleRate))

        // Meter smoothing
        var meterCh1 = 0f
        var meterCh2 = 0f
        var meterCh3 = 0f
        var meterCh4 = 0f
        var meterMasterL = 0f
        var meterMasterR = 0f
        var lastMeterEmitMs = 0L
        var lastMicRetryMs = System.currentTimeMillis()
        var lastPermissionCheck = hasMicPermission
        var lastDeviceVersion = deviceRoutingVersion
        var wasMonitorActive = false
        var consecutiveZeroWrites = 0

        while (isEngineRunning) {
            try {
                // Reopen mic & recreate FastMixer monitor track whenever permission, ASIO buffer, or USB/Headset routing changes
                val loopNowMs = System.currentTimeMillis()
                val currentDeviceVersion = deviceRoutingVersion
                val latestVc = virtualCableState
                val deviceChanged = (currentDeviceVersion != lastDeviceVersion)
                val shouldRetryMic = micRecord == null && (loopNowMs - lastMicRetryMs >= 1500L)
                if ((hasMicPermission && (!lastPermissionCheck || shouldRetryMic)) ||
                    deviceChanged ||
                    (latestVc.asioBufferFrames != activeBlockFrames)
                ) {
                    val bufferSizeChanged = latestVc.asioBufferFrames != activeBlockFrames
                    activeVc = latestVc
                    activeBlockFrames = latestVc.asioBufferFrames.coerceIn(64, maxFramesPerBlock)
                    try {
                        micRecord?.stop()
                    } catch (_: Exception) {
                    }
                    try {
                        micRecord?.release()
                    } catch (_: Exception) {
                    }
                    val pair = createMicAudioRecord(activeBlockFrames)
                    micRecord = pair.first
                    isMicStereo = pair.second
                    lastMicRetryMs = loopNowMs

                    if (monitorTrack == null || bufferSizeChanged || deviceChanged) {
                        try {
                            monitorTrack?.stop()
                        } catch (_: Exception) {
                        }
                        try {
                            monitorTrack?.release()
                        } catch (_: Exception) {
                        }
                        monitorTrack = createMonitorAudioTrack(activeBlockFrames)
                        wasMonitorActive = false
                        consecutiveZeroWrites = 0
                    }
                    lastPermissionCheck = hasMicPermission
                    lastDeviceVersion = currentDeviceVersion
                }

                val c1 = ch1State
                val c2 = ch2State
                val c3 = ch3State
                val c4 = ch4State
                val m = masterState
                val vc = virtualCableState
                val isTrackPlaying = backingTrackDecoder.isPlaying
                val shouldOutputAudio = m.directMonitorEnabled || isTrackPlaying

                if (monitorTrack == null && shouldOutputAudio) {
                    monitorTrack = createMonitorAudioTrack(activeBlockFrames)
                    wasMonitorActive = false
                }

                // Cleanly play/pause/flush monitorTrack when Direct Monitor or Backing Track changes
                val currentMonitor = monitorTrack
                if (currentMonitor != null) {
                    if (shouldOutputAudio && !wasMonitorActive) {
                        try {
                            currentMonitor.flush()
                            currentMonitor.play()
                            wasMonitorActive = true
                        } catch (_: Exception) {
                            try {
                                currentMonitor.release()
                            } catch (_: Exception) {
                            }
                            monitorTrack = null
                            wasMonitorActive = false
                        }
                    } else if (!shouldOutputAudio && wasMonitorActive) {
                        try {
                            currentMonitor.pause()
                            currentMonitor.flush()
                        } catch (_: Exception) {
                        }
                        wasMonitorActive = false
                    }
                }

                ch1Eq.update(c1.eqBands)
                ch2Eq.update(c2.eqBands)
                ch3EqL.update(c3.eqBands)
                ch3EqR.update(c3.eqBands)
                ch4EqL.update(c4.eqBands)
                ch4EqR.update(c4.eqBands)
                ch4EqMonL.update(c4.eqBands)
                ch4EqMonR.update(c4.eqBands)

                // Input solo applies to input channels (CH 1, 2, 3); soloing CH 4 Sub-Mix preserves 1+2+3 inputs
                val anyInputSolo = c1.solo || c2.solo || c3.solo
                val ch1Audible = !c1.mute && (!anyInputSolo || c1.solo)
                val ch2Audible = !c2.mute && (!anyInputSolo || c2.solo)
                val ch3Audible = !c3.mute && (!anyInputSolo || c3.solo)
                val ch4Audible = !c4.mute

                val gain1 = gainKnobToLinear(c1.gain)
                val gain2 = gainKnobToLinear(c2.gain)
                val gain3 = gainKnobToLinear(c3.gain)
                val gain4 = gainKnobToLinear(c4.gain)

                val fader1 = faderToLinear(c1.fader)
                val fader2 = faderToLinear(c2.fader)
                val fader3 = faderToLinear(c3.fader)
                val fader4 = faderToLinear(c4.fader)
                val faderMaster = faderToLinear(m.masterFader)

                val pan1Angle = ((c1.pan + 1f) * 0.25f * Math.PI).toFloat()
                val pan1L = cos(pan1Angle)
                val pan1R = sin(pan1Angle)

                val pan2Angle = ((c2.pan + 1f) * 0.25f * Math.PI).toFloat()
                val pan2L = cos(pan2Angle)
                val pan2R = sin(pan2Angle)

                val micSamplesRead = if (micRecord != null) {
                    val needed = if (isMicStereo) activeBlockFrames * 2 else activeBlockFrames
                    try {
                        val readCount = micRecord.read(micShortBuf, 0, needed)
                        if (readCount < 0) {
                            try {
                                micRecord.stop()
                            } catch (_: Exception) {
                            }
                            try {
                                micRecord.release()
                            } catch (_: Exception) {
                            }
                            micRecord = null
                            0
                        } else {
                            readCount
                        }
                    } catch (_: Exception) {
                        try {
                            micRecord?.release()
                        } catch (_: Exception) {
                        }
                        micRecord = null
                        0
                    }
                } else {
                    0
                }

                var hasSysAudio = false
                var sysCaptureFailed = false
                synchronized(sysCaptureLock) {
                    val sysRec = systemCaptureRecord
                    if (sysRec != null) {
                        hasSysAudio = true
                        try {
                            // Drain bursts into jitter ring buffer so YouTube audio enters Channel 3 gaplessly
                            var reads = 0
                            while (reads < 4 && sysRingFrames < sysRingCapacityFrames - sysDrainChunkFrames) {
                                val readShorts = sysRec.read(sysShortBuf, 0, sysDrainChunkFrames * 2, AudioRecord.READ_NON_BLOCKING)
                                if (readShorts < 0) {
                                    sysCaptureFailed = true
                                    break
                                } else if (readShorts == 0) {
                                    break
                                } else {
                                    val framesRead = readShorts / 2
                                    for (f in 0 until framesRead) {
                                        val wIdx = sysRingWriteFrame * 2
                                        sysRingBuf[wIdx] = sysShortBuf[f * 2]
                                        sysRingBuf[wIdx + 1] = sysShortBuf[f * 2 + 1]
                                        sysRingWriteFrame = (sysRingWriteFrame + 1) % sysRingCapacityFrames
                                        sysRingFrames++
                                    }
                                }
                                reads++
                            }
                            // Trim excess backlog if capture clock runs slightly faster than mic clock
                            if (sysRingFrames > 2048) {
                                val skip = sysRingFrames - 512
                                sysRingReadFrame = (sysRingReadFrame + skip) % sysRingCapacityFrames
                                sysRingFrames -= skip
                            }
                        } catch (_: Exception) {
                            sysCaptureFailed = true
                        }
                    } else {
                        sysRingReadFrame = 0
                        sysRingWriteFrame = 0
                        sysRingFrames = 0
                    }
                }
                if (sysCaptureFailed) {
                    stopSystemAudioCapture()
                    hasSysAudio = false
                    sysRingReadFrame = 0
                    sysRingWriteFrame = 0
                    sysRingFrames = 0
                }

                var blockPeak1 = 0f
                var blockPeak2 = 0f
                var blockPeak3 = 0f
                var blockPeak4 = 0f
                var blockPeakML = 0f
                var blockPeakMR = 0f
                var blockDuckDb = 0f
                var ch1ScActiveBlock = false
                var subActiveBlock = false

                // Anti-Pantul Speaker Protection:
                // When only phone speaker is active (no headset, no USB DAC/OTG), block dry mic->speaker loopback
                // whenever antiFeedbackAec is ON so speaker audio never bounces back into the phone mic!
                val usbSnapshot = _usbStatus.value
                val hasIsolatedOutput = usbSnapshot.isOutputUsbConnected || usbSnapshot.isWiredHeadsetConnected
                val speakerFeedbackBlocked = vc.antiFeedbackAec && !hasIsolatedOutput

                val monDryVocalWeight = if (
                    m.directMonitorEnabled &&
                    vc.monitorVocalsCh1Ch2 &&
                    !vc.hardwareDirectBypass &&
                    !speakerFeedbackBlocked
                ) 1f else 0f
                val monSysWeight = when {
                    isTrackPlaying && !hasSysAudio -> 1f
                    m.directMonitorEnabled && hasSysAudio && vc.monitorSystemCh3 -> 1f
                    else -> 0f
                }
                val monFxWeight = if (m.directMonitorEnabled && vc.monitorFxReturn && !speakerFeedbackBlocked) 1f else 0f
                val monMatchesMaster = (monDryVocalWeight == 1f && monSysWeight == 1f && monFxWeight == 1f)

                for (i in 0 until activeBlockFrames) {
                    val rawL: Float
                    val rawR: Float
                    if (micSamplesRead > 0) {
                        if (isMicStereo && (i * 2 + 1) < micSamplesRead) {
                            rawL = micShortBuf[i * 2] / 32768f
                            rawR = micShortBuf[i * 2 + 1] / 32768f
                        } else if (!isMicStereo && i < micSamplesRead) {
                            rawL = micShortBuf[i] / 32768f
                            // Keep Ch 2 silent for mono internal/headset mics to avoid doubling the vocal
                            rawR = 0f
                        } else {
                            rawL = 0f
                            rawR = 0f
                        }
                    } else {
                        rawL = 0f
                        rawR = 0f
                    }

                    // Channel 1: Karaoke Vocal (clear centered presence + 7-band EQ)
                    var s1 = rawL * gain1
                    if (c1.hpfEnabled) s1 = ch1Hpf.process(s1)
                    s1 = ch1Gate.process(s1, c1.noiseGateEnabled)
                    s1 = ch1Sculpt.process(s1)
                    s1 = ch1Eq.process(s1)
                    s1 = ch1DeEsser.process(s1, c1.deEsserAmount)
                    s1 = ch1Comp.process(s1, c1.compAmount)
                    val post1 = if (ch1Audible) s1 * fader1 else 0f
                    blockPeak1 = max(blockPeak1, abs(post1))

                    // Channel 2: Ngobrol Vocal (clear centered presence + 7-band EQ)
                    var s2 = rawR * gain2
                    if (c2.hpfEnabled) s2 = ch2Hpf.process(s2)
                    s2 = ch2Gate.process(s2, c2.noiseGateEnabled)
                    s2 = ch2Sculpt.process(s2)
                    s2 = ch2Eq.process(s2)
                    s2 = ch2DeEsser.process(s2, c2.deEsserAmount)
                    s2 = ch2Comp.process(s2, c2.compAmount)
                    val post2 = if (ch2Audible) s2 * fader2 else 0f
                    blockPeak2 = max(blockPeak2, abs(post2))

                    // Sidechain vocal key detector (driven by Ch 1 Sidechain Key Send + Ch 2)
                    val ch1Key = if (c1.sidechainEnabled) {
                        abs(post1) * (0.4f + c1.sidechainAmount * 1.2f)
                    } else {
                        0f
                    }
                    if (ch1Key > 0.03f) {
                        ch1ScActiveBlock = true
                    }
                    val vocalKey = max(ch1Key, abs(post2))
                    vocalSidechainEnv = if (vocalKey > vocalSidechainEnv) {
                        scAttack * vocalSidechainEnv + (1f - scAttack) * vocalKey
                    } else {
                        scRelease * vocalSidechainEnv + (1f - scRelease) * vocalKey
                    }

                    // Channel 3: YouTube / Backing Track (7-band EQ + Ch 3/Ch 4 Sidechain Ducking)
                    var s3L = 0f
                    var s3R = 0f
                    if (hasSysAudio && sysRingFrames > 0) {
                        val rIdx = sysRingReadFrame * 2
                        s3L = sysRingBuf[rIdx] / 32768f
                        s3R = sysRingBuf[rIdx + 1] / 32768f
                        sysRingReadFrame = (sysRingReadFrame + 1) % sysRingCapacityFrames
                        sysRingFrames--
                    } else if (isTrackPlaying && backingTrackDecoder.readStereoFrame()) {
                        s3L = backingTrackDecoder.outLeft
                        s3R = backingTrackDecoder.outRight
                    }
                    s3L = ch3EqL.process(s3L * gain3)
                    s3R = ch3EqR.process(s3R * gain3)

                    val effectiveScAmount = (c3.sidechainAmount * (0.55f + c4.sidechainAmount * 0.75f)).coerceIn(0f, 1f)
                    val duckActive = c3.sidechainEnabled && c4.sidechainEnabled && effectiveScAmount > 0.02f
                    val duckGain = if (duckActive) {
                        val threshold = 0.04f
                        val over = max(0f, vocalSidechainEnv - threshold)
                        val reduction = (over * 4.5f * effectiveScAmount).coerceIn(0f, 0.82f)
                        val g = 1f - reduction
                        if (g < 0.99f) {
                            blockDuckDb = max(blockDuckDb, -20f * (ln(max(g, 0.05f)) / ln(10f)))
                        }
                        g
                    } else {
                        1f
                    }

                    val post3L = if (ch3Audible) s3L * fader3 * duckGain else 0f
                    val post3R = if (ch3Audible) s3R * fader3 * duckGain else 0f
                    blockPeak3 = max(blockPeak3, max(abs(post3L), abs(post3R)))

                    // Channel 4: Sub-Mix Bus (sums Ch 1 + Ch 2 + Ch 3; centered dry vocals + stereo music)
                    var busL = (post1 * pan1L + post2 * pan2L + post3L) * gain4
                    var busR = (post1 * pan1R + post2 * pan2R + post3R) * gain4
                    busL = ch4BoxCutL.process(busL)
                    busR = ch4BoxCutR.process(busR)
                    busL = ch4EqL.process(busL)
                    busR = ch4EqR.process(busR)

                    val busCompGain = ch4Comp.computeStereoGain(busL, busR, c4.compAmount)
                    busL *= busCompGain
                    busR *= busCompGain

                    val post4L = if (ch4Audible) busL * fader4 else 0f
                    val post4R = if (ch4Audible) busR * fader4 else 0f
                    blockPeak4 = max(blockPeak4, max(abs(post4L), abs(post4R)))

                    // True-Stereo Wide Reverb & Ping-Pong Echo FX (sits on L/R sides leaving center vocal clear)
                    val fxGate = if (ch4Audible) 1f else 0f
                    val revSend = (post1 * c1.reverbSend + post2 * c2.reverbSend) * fxGate
                    val echoSend = (post1 * c1.echoSend + post2 * c2.echoSend) * fxGate
                    fxBus.process(revSend, echoSend)

                    var masterL = warmth.processLeft(post4L + fxBus.outLeft, m.warmthEnabled)
                    var masterR = warmth.processRight(post4R + fxBus.outRight, m.warmthEnabled)

                    // Studio Subwoofer crossover enhancement before brickwall limiter
                    subwoofer.process(
                        left = masterL,
                        right = masterR,
                        enabled = m.subwooferEnabled,
                        level = m.subwooferLevel,
                        cutoffHz = m.subwooferFreqHz
                    )
                    masterL = subwoofer.outLeft
                    masterR = subwoofer.outRight
                    if (subwoofer.isSubActive) {
                        subActiveBlock = true
                    }

                    // Stereo-linked master limiter preserves phantom vocal center during limiting
                    val limiterGain = masterLimiter.computeStereoGain(
                        masterL,
                        masterR,
                        1f,
                        thresholdOverrideDb = m.limiterThresholdDb
                    )
                    masterL *= limiterGain
                    masterR *= limiterGain

                    masterL = (masterL * faderMaster).coerceIn(-0.999f, 0.999f)
                    masterR = (masterR * faderMaster).coerceIn(-0.999f, 0.999f)

                    blockPeakML = max(blockPeakML, abs(masterL))
                    blockPeakMR = max(blockPeakMR, abs(masterR))

                    val pcmL = (masterL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    val pcmR = (masterR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    outShortBuf[i * 2] = pcmL
                    outShortBuf[i * 2 + 1] = pcmR

                    if (monMatchesMaster) {
                        monitorShortBuf[i * 2] = pcmL
                        monitorShortBuf[i * 2 + 1] = pcmR
                    } else if (shouldOutputAudio) {
                        // Separate Virtual Cable Monitor Bus with full CH4 EQ/Comp, Warmth, Subwoofer, and Limiter
                        var monBusL = ((post1 * pan1L + post2 * pan2L) * monDryVocalWeight + post3L * monSysWeight) * gain4
                        var monBusR = ((post1 * pan1R + post2 * pan2R) * monDryVocalWeight + post3R * monSysWeight) * gain4
                        monBusL = ch4EqMonL.process(ch4BoxCutMonL.process(monBusL))
                        monBusR = ch4EqMonR.process(ch4BoxCutMonR.process(monBusR))
                        val monCompGain = ch4CompMon.computeStereoGain(monBusL, monBusR, c4.compAmount)
                        monBusL = (if (ch4Audible) monBusL * monCompGain * fader4 else 0f) + fxBus.outLeft * monFxWeight
                        monBusR = (if (ch4Audible) monBusR * monCompGain * fader4 else 0f) + fxBus.outRight * monFxWeight

                        var monL = warmthMon.processLeft(monBusL, m.warmthEnabled)
                        var monR = warmthMon.processRight(monBusR, m.warmthEnabled)
                        subwooferMon.process(
                            left = monL,
                            right = monR,
                            enabled = m.subwooferEnabled,
                            level = m.subwooferLevel,
                            cutoffHz = m.subwooferFreqHz
                        )
                        monL = subwooferMon.outLeft
                        monR = subwooferMon.outRight
                        val monLimGain = masterLimiterMon.computeStereoGain(
                            monL,
                            monR,
                            1f,
                            thresholdOverrideDb = m.limiterThresholdDb
                        )
                        monL = (monL * monLimGain * faderMaster).coerceIn(-0.999f, 0.999f)
                        monR = (monR * monLimGain * faderMaster).coerceIn(-0.999f, 0.999f)
                        monitorShortBuf[i * 2] = (monL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                        monitorShortBuf[i * 2 + 1] = (monR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    }
                }

                if (wavRecorder.isRecording) {
                    wavRecorder.writeStereoSamples(outShortBuf, activeBlockFrames * 2)
                }

                val activeTrack = monitorTrack
                if (shouldOutputAudio && activeTrack != null) {
                    try {
                        val writeMode = if (micRecord == null) AudioTrack.WRITE_BLOCKING else AudioTrack.WRITE_NON_BLOCKING
                        val written = activeTrack.write(monitorShortBuf, 0, activeBlockFrames * 2, writeMode)
                        if (written < 0) {
                            try {
                                activeTrack.stop()
                            } catch (_: Exception) {
                            }
                            try {
                                activeTrack.release()
                            } catch (_: Exception) {
                            }
                            monitorTrack = null
                            wasMonitorActive = false
                            consecutiveZeroWrites = 0
                        } else if (written == 0 && micRecord != null) {
                            consecutiveZeroWrites++
                            if (consecutiveZeroWrites >= 6) {
                                activeTrack.flush()
                                consecutiveZeroWrites = 0
                            }
                        } else {
                            consecutiveZeroWrites = 0
                        }
                    } catch (_: Exception) {
                        try {
                            activeTrack.release()
                        } catch (_: Exception) {
                        }
                        monitorTrack = null
                        wasMonitorActive = false
                        consecutiveZeroWrites = 0
                    }
                }

                val target1 = linearToMeterNorm(blockPeak1)
                val target2 = linearToMeterNorm(blockPeak2)
                val target3 = linearToMeterNorm(blockPeak3)
                val target4 = linearToMeterNorm(blockPeak4)
                val targetML = linearToMeterNorm(blockPeakML)
                val targetMR = linearToMeterNorm(blockPeakMR)

                meterCh1 = if (target1 > meterCh1) target1 else meterCh1 * 0.86f
                meterCh2 = if (target2 > meterCh2) target2 else meterCh2 * 0.86f
                meterCh3 = if (target3 > meterCh3) target3 else meterCh3 * 0.86f
                meterCh4 = if (target4 > meterCh4) target4 else meterCh4 * 0.86f
                meterMasterL = if (targetML > meterMasterL) targetML else meterMasterL * 0.86f
                meterMasterR = if (targetMR > meterMasterR) targetMR else meterMasterR * 0.86f

                val now = System.currentTimeMillis()
                if (now - lastMeterEmitMs >= 16L) {
                    lastMeterEmitMs = now
                    _meterState.value = MeterState(
                        ch1Level = meterCh1,
                        ch2Level = meterCh2,
                        ch3Level = meterCh3,
                        ch4Level = meterCh4,
                        ch1Gr = ch1Comp.lastGainReductionNorm,
                        ch2Gr = ch2Comp.lastGainReductionNorm,
                        ch4Gr = ch4Comp.lastGainReductionNorm,
                        ch1SidechainActive = ch1ScActiveBlock,
                        masterLeftLevel = meterMasterL,
                        masterRightLevel = meterMasterR,
                        limiterActive = masterLimiter.isCompressing,
                        subwooferActive = subActiveBlock,
                        sidechainDuckingDb = blockDuckDb
                    )
                }

                if (micRecord == null && !(shouldOutputAudio && monitorTrack != null)) {
                    try {
                        // ~1.3ms..5.3ms block interval matching active ASIO buffer frames
                        val sleepNs = (activeBlockFrames * 1_000_000_000L) / sampleRate
                        val ms = (sleepNs / 1_000_000L).coerceAtLeast(1L)
                        val ns = (sleepNs % 1_000_000L).toInt().coerceIn(0, 999_999)
                        Thread.sleep(ms, ns)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {
                try {
                    Thread.sleep(10)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }

        try {
            micRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            micRecord?.release()
        } catch (_: Exception) {
        }
        try {
            monitorTrack?.stop()
        } catch (_: Exception) {
        }
        try {
            monitorTrack?.release()
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
        }
        stopAudioEngine()
    }
}
