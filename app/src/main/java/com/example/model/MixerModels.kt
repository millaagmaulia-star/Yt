package com.example.model

enum class ChannelType {
    VOCAL_1,
    VOCAL_2,
    YOUTUBE_CAPTURE,
    SUB_MIX_BUS
}

data class ChannelState(
    val id: Int,
    val type: ChannelType,
    val shortTitle: String,
    val fullLabel: String,
    val inputLabel: String,
    val gain: Float = 1.0f,           // 0.0f .. 2.0f (1.0f = 0dB)
    val eqHigh: Float = 0.0f,         // -12f .. +12f dB
    val eqMid: Float = 0.0f,          // -12f .. +12f dB
    val eqLow: Float = 0.0f,          // -12f .. +12f dB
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
    val sidechainAmount: Float = 0.55f, // 0f .. 1f (Ch 4)
    val sidechainEnabled: Boolean = true // SC ON (Ch 4)
)

data class MasterState(
    val limiterThresholdDb: Float = -0.5f, // -18f .. 0f dB
    val warmthEnabled: Boolean = true,
    val directMonitorEnabled: Boolean = true,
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
    val masterLeftLevel: Float = 0f,
    val masterRightLevel: Float = 0f,
    val limiterActive: Boolean = false,
    val sidechainDuckingDb: Float = 0f
)

data class UsbAudioStatus(
    val isUsbConnected: Boolean = false,
    val deviceName: String = "INTERNAL MIC",
    val inputChannelCount: Int = 1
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
