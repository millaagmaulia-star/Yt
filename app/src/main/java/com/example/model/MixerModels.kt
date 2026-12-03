package com.example.model

enum class ChannelType {
    VOCAL_1,
    VOCAL_2,
    YOUTUBE_CAPTURE,
    SUB_MIX_BUS
}

val EQ_BAND_LABELS = listOf("63", "160", "400", "1K", "2.5K", "6.3K", "12K")
val EQ_BAND_FULL_LABELS = listOf("63Hz", "160Hz", "400Hz", "1kHz", "2.5kHz", "6.3kHz", "12kHz")

data class ChannelState(
    val id: Int,
    val type: ChannelType,
    val shortTitle: String,
    val fullLabel: String,
    val inputLabel: String,
    val gain: Float = 1.0f,           // 0.0f .. 2.0f (1.0f = 0dB)
    val eqHigh: Float = 0.0f,         // Legacy/summary high dB
    val eqMid: Float = 0.0f,          // Legacy/summary mid dB
    val eqLow: Float = 0.0f,          // Legacy/summary low dB
    val eqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f), // 7-band EQ: 63, 160, 400, 1k, 2.5k, 6.3k, 12k (-12..+12 dB)
    val noiseGateEnabled: Boolean = false,
    val hpfEnabled: Boolean = true,
    val compAmount: Float = 0.35f,    // 0f .. 1f
    val reverbSend: Float = 0.25f,    // 0f .. 1f
    val echoSend: Float = 0.15f,      // 0f .. 1f
    val deEsserAmount: Float = 0.30f, // 0f .. 1f
    val pan: Float = 0.0f,            // -1f (L) .. +1f (R)
    val mute: Boolean = false,
    val solo: Boolean = false,
    val fader: Float = 0.78f,         // 0f .. 1f (0.78f ~ 0dB)
    val sidechainAmount: Float = 0.55f, // 0f .. 1f (Ch 1 Key Send, Ch 3 Duck Depth, Ch 4 Bus SC)
    val sidechainEnabled: Boolean = true // SC ON (Ch 1, Ch 3, Ch 4)
)

data class MasterState(
    val limiterThresholdDb: Float = -0.5f, // -18f .. 0f dB
    val warmthEnabled: Boolean = true,
    val subwooferEnabled: Boolean = true,
    val subwooferLevel: Float = 0.45f,     // 0f .. 1f
    val subwooferFreqHz: Float = 95f,      // 60f .. 130f Hz
    val directMonitorEnabled: Boolean = false,
    val masterFader: Float = 0.82f         // 0f .. 1f
)

data class MeterState(
    val ch1Level: Float = 0f,
    val ch2Level: Float = 0f,
    val ch3Level: Float = 0f,
    val ch4Level: Float = 0f,
    val ch1Gr: Float = 0f,
    val ch2Gr: Float = 0f,
    val ch4Gr: Float = 0f,
    val ch1SidechainActive: Boolean = false,
    val masterLeftLevel: Float = 0f,
    val masterRightLevel: Float = 0f,
    val limiterActive: Boolean = false,
    val subwooferActive: Boolean = false,
    val sidechainDuckingDb: Float = 0f
)

data class UsbAudioStatus(
    val isUsbConnected: Boolean = false,
    val isUsbInputConnected: Boolean = false,
    val isOutputUsbConnected: Boolean = false,
    val isWiredHeadsetConnected: Boolean = false,
    val deviceName: String = "INTERNAL MIC",
    val outputDeviceName: String = "SPEAKER",
    val outputTypeLabel: String = "SPEAKER", // "USB DAC", "USB OTG", "HEADSET", "SPEAKER"
    val inputChannelCount: Int = 1,
    val outputSampleRateHz: Int = 48000
)

data class RecordingState(
    val isRecording: Boolean = false,
    val durationSeconds: Long = 0L,
    val lastSavedFileName: String? = null,
    val statusMessage: String? = null
)

data class CaptureStatus(
    val isSystemAudioCapturing: Boolean = false,
    val isBackingTrackLoaded: Boolean = false,
    val sourceLabel: String = "NO CAPTURE"
)

data class VirtualCableState(
    val asioBufferFrames: Int = 128,          // 64, 128, or 256 frames
    val monitorVocalsCh1Ch2: Boolean = true,  // Route CH 1 & CH 2 dry vocals to headset monitor
    val monitorSystemCh3: Boolean = false,    // Mix-Minus: OFF by default so YouTube audio does not double/mantul
    val monitorFxReturn: Boolean = true,      // Route True-Stereo Reverb & Ping-Pong Echo to headset monitor
    val hardwareDirectBypass: Boolean = false,// Bypass software dry mic return if USB OTG soundcard already monitors mics
    val antiFeedbackAec: Boolean = true       // Hardware AcousticEchoCanceler on non-USB mics to stop room/bleed mantul
)

data class MixerPreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean,
    val ch1: ChannelState,
    val ch2: ChannelState,
    val ch3: ChannelState,
    val ch4: ChannelState,
    val master: MasterState
)

