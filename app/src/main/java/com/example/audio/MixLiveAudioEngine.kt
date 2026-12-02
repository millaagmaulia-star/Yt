package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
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
import android.os.Process
import com.example.model.CaptureStatus
import com.example.model.ChannelState
import com.example.model.ChannelType
import com.example.model.MasterState
import com.example.model.MeterState
import com.example.model.UsbAudioStatus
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
    private val sampleRate = 48000
    // 128 frames (~2.67 ms at 48kHz) minimizes direct-monitor latency to eliminate slapback echo
    private val framesPerBlock = 128

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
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
    private var masterState = MasterState(directMonitorEnabled = false)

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

    private var engineThread: Thread? = null
    private var mediaProjection: MediaProjection? = null

    @Volatile
    private var systemCaptureRecord: AudioRecord? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioDevices()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        refreshAudioDevices()
    }

    fun refreshAudioDevices() {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val usbInput = inputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        val headsetInput = inputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        preferredInputDevice = usbInput ?: headsetInput

        val usbOutput = outputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        val wiredHeadphones = outputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        preferredOutputDevice = usbOutput ?: wiredHeadphones

        if (usbInput != null) {
            val maxChannels = usbInput.channelCounts.maxOrNull() ?: 2
            _usbStatus.value = UsbAudioStatus(
                isUsbConnected = true,
                deviceName = usbInput.productName?.toString()?.uppercase()?.take(20) ?: "USB OTG INTERFACE",
                inputChannelCount = maxChannels.coerceAtLeast(1)
            )
        } else {
            _usbStatus.value = UsbAudioStatus(
                isUsbConnected = false,
                deviceName = if (headsetInput != null) "HEADSET MIC" else "INTERNAL MIC",
                inputChannelCount = 1
            )
        }
        deviceRoutingVersion++
    }

    fun updateParameters(
        ch1: ChannelState,
        ch2: ChannelState,
        ch3: ChannelState,
        ch4: ChannelState,
        master: MasterState
    ) {
        this.ch1State = ch1
        this.ch2State = ch2
        this.ch3State = ch3
        this.ch4State = ch4
        this.masterState = master
    }

    fun startAudioEngine(micPermissionGranted: Boolean) {
        hasMicPermission = micPermissionGranted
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
        stopSystemAudioCapture()
        backingTrackDecoder.stop()

        return try {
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
            ).coerceAtLeast(framesPerBlock * 4 * 2)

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

            record.startRecording()
            systemCaptureRecord = record
            _captureStatus.value = CaptureStatus(
                isSystemAudioCapturing = true,
                isBackingTrackLoaded = false,
                sourceLabel = "YOUTUBE / SYS LIVE"
            )
            true
        } catch (_: Exception) {
            stopSystemAudioCapture()
            false
        }
    }

    fun stopSystemAudioCapture() {
        try {
            systemCaptureRecord?.stop()
            systemCaptureRecord?.release()
        } catch (_: Exception) {
        }
        systemCaptureRecord = null
        try {
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null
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
    private fun createMicAudioRecord(): Pair<AudioRecord?, Boolean> {
        if (!hasMicPermission) return null to false
        val preferredSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            MediaRecorder.AudioSource.UNPROCESSED
        } else {
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        }

        // Only open stereo input when a multi-channel USB OTG soundcard is connected,
        // preventing single-mic phone/TRRS headsets from duplicating mono mic into Ch 1 + Ch 2
        val usb = _usbStatus.value
        if (usb.isUsbConnected && usb.inputChannelCount >= 2) {
            val stereoMin = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (stereoMin > 0) {
                try {
                    val rec = AudioRecord(
                        preferredSource,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_STEREO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        max(stereoMin, framesPerBlock * 8)
                    )
                    if (rec.state == AudioRecord.STATE_INITIALIZED) {
                        preferredInputDevice?.let { rec.setPreferredDevice(it) }
                        rec.startRecording()
                        return rec to true
                    }
                    rec.release()
                } catch (_: Exception) {
                }
            }
        }

        val monoMin = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (monoMin > 0) {
            try {
                val rec = AudioRecord(
                    preferredSource,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    max(monoMin, framesPerBlock * 4)
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    preferredInputDevice?.let { rec.setPreferredDevice(it) }
                    rec.startRecording()
                    return rec to false
                }
                rec.release()
            } catch (_: Exception) {
            }
        }
        return null to false
    }

    private fun createMonitorAudioTrack(): AudioTrack? {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(framesPerBlock * 4)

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
            preferredOutputDevice?.let { track.setPreferredDevice(it) }
            track
        } catch (_: Exception) {
            null
        }
    }

    private fun runDspLoop() {
        var (micRecord, isMicStereo) = createMicAudioRecord()
        val monitorTrack = createMonitorAudioTrack()

        val micShortBuf = ShortArray(framesPerBlock * 2)
        val sysShortBuf = ShortArray(framesPerBlock * 2)
        val outShortBuf = ShortArray(framesPerBlock * 2)

        // Channel 1 DSP chain
        val ch1Hpf = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(80f, 0.707f) }
        val ch1Gate = NoiseGate(sampleRate.toFloat())
        val ch1Eq = ThreeBandEq(sampleRate.toFloat())
        val ch1DeEsser = DynamicDeEsser(sampleRate.toFloat())
        val ch1Comp = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 5f, releaseMs = 80f)

        // Channel 2 DSP chain
        val ch2Hpf = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(80f, 0.707f) }
        val ch2Gate = NoiseGate(sampleRate.toFloat())
        val ch2Eq = ThreeBandEq(sampleRate.toFloat())
        val ch2DeEsser = DynamicDeEsser(sampleRate.toFloat())
        val ch2Comp = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 5f, releaseMs = 80f)

        // Channel 3 DSP chain (Stereo EQ)
        val ch3EqL = ThreeBandEq(sampleRate.toFloat())
        val ch3EqR = ThreeBandEq(sampleRate.toFloat())

        // Channel 4 Sub-Mix Bus DSP chain (300Hz -3dB boxiness cut + 3-band EQ + Bus Comp)
        val ch4BoxCutL = BiquadFilter(sampleRate.toFloat()).apply { setPeaking(300f, -3f, 1.5f) }
        val ch4BoxCutR = BiquadFilter(sampleRate.toFloat()).apply { setPeaking(300f, -3f, 1.5f) }
        val ch4EqL = ThreeBandEq(sampleRate.toFloat())
        val ch4EqR = ThreeBandEq(sampleRate.toFloat())
        val ch4Comp = StudioCompressor(sampleRate.toFloat(), ratio = 4f, attackMs = 8f, releaseMs = 110f)

        // FX Bus & Master Warmth + Master Brickwall Limiter
        val fxBus = StudioFxBus(sampleRate)
        val warmth = AnalogTubeWarmth(sampleRate.toFloat())
        val masterLimiterL = StudioCompressor(sampleRate.toFloat(), ratio = 20f, attackMs = 1f, releaseMs = 50f)
        val masterLimiterR = StudioCompressor(sampleRate.toFloat(), ratio = 20f, attackMs = 1f, releaseMs = 50f)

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
        var lastPermissionCheck = hasMicPermission
        var lastDeviceVersion = deviceRoutingVersion
        var wasMonitorActive = false

        while (isEngineRunning) {
            // Reopen mic / reroute output if permission changed or USB OTG / headset was plugged/unplugged
            val currentDeviceVersion = deviceRoutingVersion
            if ((hasMicPermission && (!lastPermissionCheck || micRecord == null)) ||
                (currentDeviceVersion != lastDeviceVersion)
            ) {
                try {
                    micRecord?.stop()
                    micRecord?.release()
                } catch (_: Exception) {
                }
                val pair = createMicAudioRecord()
                micRecord = pair.first
                isMicStereo = pair.second
                monitorTrack?.setPreferredDevice(preferredOutputDevice)
                lastPermissionCheck = hasMicPermission
                lastDeviceVersion = currentDeviceVersion
            }

            val c1 = ch1State
            val c2 = ch2State
            val c3 = ch3State
            val c4 = ch4State
            val m = masterState

            // Cleanly pause/flush monitorTrack when D.MONITOR is toggled so stale audio never echoes back
            if (monitorTrack != null) {
                if (m.directMonitorEnabled && !wasMonitorActive) {
                    try {
                        monitorTrack.flush()
                        monitorTrack.play()
                    } catch (_: Exception) {
                    }
                    wasMonitorActive = true
                } else if (!m.directMonitorEnabled && wasMonitorActive) {
                    try {
                        monitorTrack.pause()
                        monitorTrack.flush()
                    } catch (_: Exception) {
                    }
                    wasMonitorActive = false
                }
            }

            ch1Eq.update(c1.eqLow, c1.eqMid, c1.eqHigh)
            ch2Eq.update(c2.eqLow, c2.eqMid, c2.eqHigh)
            ch3EqL.update(c3.eqLow, c3.eqMid, c3.eqHigh)
            ch3EqR.update(c3.eqLow, c3.eqMid, c3.eqHigh)
            ch4EqL.update(c4.eqLow, c4.eqMid, c4.eqHigh)
            ch4EqR.update(c4.eqLow, c4.eqMid, c4.eqHigh)

            val anySolo = c1.solo || c2.solo || c3.solo || c4.solo
            val ch1Audible = !c1.mute && (!anySolo || c1.solo)
            val ch2Audible = !c2.mute && (!anySolo || c2.solo)
            val ch3Audible = !c3.mute && (!anySolo || c3.solo)
            val ch4Audible = !c4.mute && (!anySolo || c4.solo)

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
                val needed = if (isMicStereo) framesPerBlock * 2 else framesPerBlock
                micRecord.read(micShortBuf, 0, needed)
            } else {
                0
            }

            val sysRec = systemCaptureRecord
            val sysSamplesRead = if (sysRec != null) {
                sysRec.read(sysShortBuf, 0, framesPerBlock * 2, AudioRecord.READ_NON_BLOCKING)
            } else {
                0
            }

            var blockPeak1 = 0f
            var blockPeak2 = 0f
            var blockPeak3 = 0f
            var blockPeak4 = 0f
            var blockPeakML = 0f
            var blockPeakMR = 0f
            var blockDuckDb = 0f
            var limiterTripped = false

            for (i in 0 until framesPerBlock) {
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

                // Channel 1: Karaoke Vocal
                var s1 = rawL * c1.gain
                if (c1.hpfEnabled) s1 = ch1Hpf.process(s1)
                s1 = ch1Gate.process(s1, c1.noiseGateEnabled)
                s1 = ch1Eq.process(s1)
                s1 = ch1DeEsser.process(s1, c1.deEsserAmount)
                s1 = ch1Comp.process(s1, c1.compAmount)
                val post1 = if (ch1Audible) s1 * fader1 else 0f
                blockPeak1 = max(blockPeak1, abs(post1))

                // Channel 2: Ngobrol Vocal
                var s2 = rawR * c2.gain
                if (c2.hpfEnabled) s2 = ch2Hpf.process(s2)
                s2 = ch2Gate.process(s2, c2.noiseGateEnabled)
                s2 = ch2Eq.process(s2)
                s2 = ch2DeEsser.process(s2, c2.deEsserAmount)
                s2 = ch2Comp.process(s2, c2.compAmount)
                val post2 = if (ch2Audible) s2 * fader2 else 0f
                blockPeak2 = max(blockPeak2, abs(post2))

                // Sidechain vocal detector
                val vocalKey = max(abs(post1), abs(post2))
                vocalSidechainEnv = if (vocalKey > vocalSidechainEnv) {
                    scAttack * vocalSidechainEnv + (1f - scAttack) * vocalKey
                } else {
                    scRelease * vocalSidechainEnv + (1f - scRelease) * vocalKey
                }

                // Channel 3: YouTube / Backing Track
                var s3L = 0f
                var s3R = 0f
                if (sysRec != null && (i * 2 + 1) < sysSamplesRead) {
                    s3L = sysShortBuf[i * 2] / 32768f
                    s3R = sysShortBuf[i * 2 + 1] / 32768f
                } else if (backingTrackDecoder.isPlaying) {
                    val frame = backingTrackDecoder.readStereoFrame()
                    s3L = frame.first
                    s3R = frame.second
                }
                s3L = ch3EqL.process(s3L * c3.gain)
                s3R = ch3EqR.process(s3R * c3.gain)

                val duckGain = if (c4.sidechainEnabled && c4.sidechainAmount > 0.02f) {
                    val threshold = 0.04f
                    val over = max(0f, vocalSidechainEnv - threshold)
                    val reduction = (over * 4.5f * c4.sidechainAmount).coerceIn(0f, 0.82f)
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

                // Channel 4: Sub-Mix Bus (sums Ch 1 + Ch 2 + Ch 3)
                var busL = (post1 * pan1L + post2 * pan2L + post3L) * c4.gain
                var busR = (post1 * pan1R + post2 * pan2R + post3R) * c4.gain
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

                // Gate FX send cleanly when Sub-Mix bus is muted
                val fxGate = if (ch4Audible) 1f else 0f
                val revSend = (post1 * c1.reverbSend + post2 * c2.reverbSend) * fxGate
                val echoSend = (post1 * c1.echoSend + post2 * c2.echoSend) * fxGate
                val (fxL, fxR) = fxBus.process(revSend, echoSend)

                var masterL = warmth.processLeft(post4L + fxL, m.warmthEnabled)
                var masterR = warmth.processRight(post4R + fxR, m.warmthEnabled)

                masterL = masterLimiterL.process(masterL, 1f, thresholdOverrideDb = m.limiterThresholdDb)
                masterR = masterLimiterR.process(masterR, 1f, thresholdOverrideDb = m.limiterThresholdDb)
                if (masterLimiterL.isCompressing || masterLimiterR.isCompressing) {
                    limiterTripped = true
                }

                masterL = (masterL * faderMaster).coerceIn(-0.999f, 0.999f)
                masterR = (masterR * faderMaster).coerceIn(-0.999f, 0.999f)

                blockPeakML = max(blockPeakML, abs(masterL))
                blockPeakMR = max(blockPeakMR, abs(masterR))

                val pcmL = (masterL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                val pcmR = (masterR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                outShortBuf[i * 2] = pcmL
                outShortBuf[i * 2 + 1] = pcmR
            }

            if (wavRecorder.isRecording) {
                wavRecorder.writeStereoSamples(outShortBuf, framesPerBlock * 2)
            }

            if (m.directMonitorEnabled && monitorTrack != null) {
                monitorTrack.write(outShortBuf, 0, framesPerBlock * 2, AudioTrack.WRITE_NON_BLOCKING)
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
                    masterLeftLevel = meterMasterL,
                    masterRightLevel = meterMasterR,
                    limiterActive = limiterTripped,
                    sidechainDuckingDb = blockDuckDb
                )
            }

            if (micRecord == null) {
                try {
                    Thread.sleep(5)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }

        try {
            micRecord?.stop()
            micRecord?.release()
        } catch (_: Exception) {
        }
        try {
            monitorTrack?.stop()
            monitorTrack?.release()
        } catch (_: Exception) {
        }
    }

    fun release() {
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        stopAudioEngine()
    }
}
