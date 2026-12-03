package com.example.viewmodel

import android.app.Application
import android.media.projection.MediaProjection
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MixLiveAudioEngine
import com.example.data.PresetRepository
import com.example.model.CaptureStatus
import com.example.model.ChannelState
import com.example.model.MasterState
import com.example.model.MeterState
import com.example.model.MixerPreset
import com.example.model.RecordingState
import com.example.model.UsbAudioStatus
import com.example.model.VirtualCableState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MixerUiState(
    val presets: List<MixerPreset> = emptyList(),
    val currentPresetIndex: Int = 0,
    val ch1: ChannelState,
    val ch2: ChannelState,
    val ch3: ChannelState,
    val ch4: ChannelState,
    val master: MasterState,
    val virtualCable: VirtualCableState = VirtualCableState(),
    val recording: RecordingState = RecordingState(),
    val showPresetsModal: Boolean = false,
    val showVirtualCableModal: Boolean = false,
    val activeEqChannelId: Int? = null,
    val showFloatingOverlay: Boolean = false,
    val isInPipMode: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val activeControlReadout: String? = null,
    val bannerMessage: String? = null
) {
    val currentSceneName: String
        get() = presets.getOrNull(currentPresetIndex)?.name ?: "POP STUDIO"
}

class MixerViewModel(application: Application) : AndroidViewModel(application) {
    private val presetRepo = PresetRepository(application)
    val audioEngine = MixLiveAudioEngine(application)

    private val initialPresets = presetRepo.getAllPresets()
    private val firstPreset = initialPresets.first()
    private val initialVirtualCable = presetRepo.loadVirtualCableState()

    private val _uiState = MutableStateFlow(
        MixerUiState(
            presets = initialPresets,
            currentPresetIndex = 0,
            ch1 = firstPreset.ch1,
            ch2 = firstPreset.ch2,
            ch3 = firstPreset.ch3,
            ch4 = firstPreset.ch4,
            master = firstPreset.master.copy(directMonitorEnabled = true),
            virtualCable = initialVirtualCable
        )
    )
    val uiState: StateFlow<MixerUiState> = _uiState.asStateFlow()

    val meterState: StateFlow<MeterState> = audioEngine.meterState
    val usbStatus: StateFlow<UsbAudioStatus> = audioEngine.usbStatus
    val captureStatus: StateFlow<CaptureStatus> = audioEngine.captureStatus

    private var recordingTimerJob: Job? = null
    private var controlFeedbackJob: Job? = null

    init {
        syncEngineParams()
    }

    fun reportControlChange(readout: String) {
        _uiState.update { it.copy(activeControlReadout = readout) }
        controlFeedbackJob?.cancel()
        controlFeedbackJob = viewModelScope.launch {
            delay(1800)
            _uiState.update { it.copy(activeControlReadout = null) }
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(micPermissionGranted = granted) }
        audioEngine.startAudioEngine(granted)
    }

    fun startAudioEngineIfReady(granted: Boolean) {
        _uiState.update { it.copy(micPermissionGranted = granted) }
        audioEngine.startAudioEngine(granted)
    }

    private fun syncEngineParams() {
        val s = _uiState.value
        audioEngine.updateParameters(s.ch1, s.ch2, s.ch3, s.ch4, s.master, s.virtualCable)
    }

    fun updateChannel1(transform: (ChannelState) -> ChannelState) {
        _uiState.update { it.copy(ch1 = transform(it.ch1)) }
        syncEngineParams()
    }

    fun updateChannel2(transform: (ChannelState) -> ChannelState) {
        _uiState.update { it.copy(ch2 = transform(it.ch2)) }
        syncEngineParams()
    }

    fun updateChannel3(transform: (ChannelState) -> ChannelState) {
        _uiState.update { it.copy(ch3 = transform(it.ch3)) }
        syncEngineParams()
    }

    fun updateChannel4(transform: (ChannelState) -> ChannelState) {
        _uiState.update { it.copy(ch4 = transform(it.ch4)) }
        syncEngineParams()
    }

    fun updateMaster(transform: (MasterState) -> MasterState) {
        val prevMon = _uiState.value.master.directMonitorEnabled
        _uiState.update { it.copy(master = transform(it.master)) }
        syncEngineParams()
        val s = _uiState.value
        val usb = usbStatus.value
        if (!prevMon && s.master.directMonitorEnabled &&
            s.virtualCable.antiFeedbackAec &&
            !usb.isOutputUsbConnected &&
            !usb.isWiredHeadsetConnected
        ) {
            showBanner("Speaker Anti-Pantul aktif: sambungkan Headset/USB OTG untuk monitor mic")
        }
    }

    fun prevScene() {
        _uiState.update { state ->
            if (state.presets.isEmpty()) return@update state
            val nextIdx = if (state.currentPresetIndex - 1 < 0) state.presets.lastIndex else state.currentPresetIndex - 1
            val p = state.presets[nextIdx]
            state.copy(
                currentPresetIndex = nextIdx,
                ch1 = p.ch1,
                ch2 = p.ch2,
                ch3 = p.ch3,
                ch4 = p.ch4,
                master = p.master.copy(directMonitorEnabled = state.master.directMonitorEnabled)
            )
        }
        syncEngineParams()
    }

    fun nextScene() {
        _uiState.update { state ->
            if (state.presets.isEmpty()) return@update state
            val nextIdx = (state.currentPresetIndex + 1) % state.presets.size
            val p = state.presets[nextIdx]
            state.copy(
                currentPresetIndex = nextIdx,
                ch1 = p.ch1,
                ch2 = p.ch2,
                ch3 = p.ch3,
                ch4 = p.ch4,
                master = p.master.copy(directMonitorEnabled = state.master.directMonitorEnabled)
            )
        }
        syncEngineParams()
    }

    fun loadPreset(index: Int) {
        _uiState.update { state ->
            val p = state.presets.getOrNull(index) ?: return@update state
            state.copy(
                currentPresetIndex = index,
                ch1 = p.ch1,
                ch2 = p.ch2,
                ch3 = p.ch3,
                ch4 = p.ch4,
                master = p.master.copy(directMonitorEnabled = state.master.directMonitorEnabled),
                showPresetsModal = false
            )
        }
        syncEngineParams()
    }

    fun saveCustomPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val s = _uiState.value
        presetRepo.saveCustomPreset(clean, s.ch1, s.ch2, s.ch3, s.ch4, s.master)
        val refreshed = presetRepo.getAllPresets()
        val newIdx = refreshed.indexOfFirst { it.name.equals(clean, ignoreCase = true) }.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                presets = refreshed,
                currentPresetIndex = newIdx,
                bannerMessage = "Preset '${clean.uppercase()}' saved"
            )
        }
    }

    fun deleteCustomPreset(id: String) {
        presetRepo.deleteCustomPreset(id)
        val refreshed = presetRepo.getAllPresets()
        _uiState.update {
            it.copy(
                presets = refreshed,
                currentPresetIndex = it.currentPresetIndex.coerceIn(0, (refreshed.size - 1).coerceAtLeast(0))
            )
        }
    }

    fun togglePresetsModal(show: Boolean) {
        _uiState.update { it.copy(showPresetsModal = show) }
    }

    fun toggleVirtualCableModal(show: Boolean) {
        if (show) audioEngine.refreshAudioDevices()
        _uiState.update { it.copy(showVirtualCableModal = show) }
    }

    fun updateVirtualCable(transform: (VirtualCableState) -> VirtualCableState) {
        _uiState.update { s ->
            val updated = transform(s.virtualCable)
            presetRepo.saveVirtualCableState(updated)
            s.copy(virtualCable = updated)
        }
        syncEngineParams()
    }

    fun rescanUsbDevices() {
        audioEngine.refreshAudioDevices()
        val u = audioEngine.usbStatus.value
        showBanner("IN: ${u.deviceName} • OUT: ${u.outputTypeLabel} (${u.outputDeviceName})")
    }

    fun refreshAudioRouting() {
        audioEngine.refreshAudioDevices()
    }

    fun openEqModal(channelId: Int?) {
        _uiState.update { it.copy(activeEqChannelId = channelId) }
    }

    fun updateChannelEqBand(channelId: Int, bandIndex: Int, valueDb: Float) {
        val clamped = valueDb.coerceIn(-12f, 12f)
        val transform: (ChannelState) -> ChannelState = { ch ->
            val updated = ch.eqBands.toMutableList()
            while (updated.size < 7) updated.add(0f)
            if (bandIndex in 0..6) updated[bandIndex] = clamped
            ch.copy(
                eqBands = updated,
                eqLow = updated[0],
                eqMid = updated[3],
                eqHigh = updated[6]
            )
        }
        when (channelId) {
            1 -> updateChannel1(transform)
            2 -> updateChannel2(transform)
            3 -> updateChannel3(transform)
            4 -> updateChannel4(transform)
        }
    }

    fun resetChannelEqFlat(channelId: Int) {
        val flat = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f)
        val transform: (ChannelState) -> ChannelState = { ch ->
            ch.copy(eqBands = flat, eqLow = 0f, eqMid = 0f, eqHigh = 0f)
        }
        when (channelId) {
            1 -> updateChannel1(transform)
            2 -> updateChannel2(transform)
            3 -> updateChannel3(transform)
            4 -> updateChannel4(transform)
        }
    }

    fun toggleFloatingOverlay(show: Boolean? = null) {
        _uiState.update { it.copy(showFloatingOverlay = show ?: !it.showFloatingOverlay) }
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update { it.copy(isInPipMode = inPip) }
    }

    fun toggleRecording() {
        val currentlyRecording = _uiState.value.recording.isRecording
        if (!currentlyRecording) {
            val started = audioEngine.startRecording()
            if (started) {
                _uiState.update {
                    it.copy(
                        recording = RecordingState(
                            isRecording = true,
                            durationSeconds = 0L,
                            lastSavedFileName = it.recording.lastSavedFileName,
                            statusMessage = "REC ACTIVE (48kHz WAV)"
                        )
                    )
                }
                recordingTimerJob?.cancel()
                recordingTimerJob = viewModelScope.launch {
                    while (true) {
                        delay(1000)
                        _uiState.update { s ->
                            if (!s.recording.isRecording) return@update s
                            s.copy(
                                recording = s.recording.copy(durationSeconds = s.recording.durationSeconds + 1)
                            )
                        }
                    }
                }
            } else {
                showBanner("Unable to start WAV recorder")
            }
        } else {
            recordingTimerJob?.cancel()
            val (fileName, _) = audioEngine.stopRecording()
            _uiState.update {
                it.copy(
                    recording = RecordingState(
                        isRecording = false,
                        durationSeconds = 0L,
                        lastSavedFileName = fileName,
                        statusMessage = if (fileName != null) "SAVED: $fileName" else "REC STOPPED"
                    ),
                    bannerMessage = if (fileName != null) "Master mix saved to Music/mixLIVE/$fileName" else null
                )
            }
        }
    }

    fun onMediaProjectionGranted(projection: MediaProjection) {
        val ok = audioEngine.startSystemAudioCapture(projection)
        showBanner(if (ok) "CH 3 capturing YouTube / internal system audio" else "System audio capture unavailable on this device")
    }

    fun stopSystemCapture() {
        audioEngine.stopSystemAudioCapture()
        audioEngine.stopBackingTrack()
        showBanner("CH 3 audio capture stopped")
    }

    fun loadBackingTrack(uri: Uri, name: String) {
        audioEngine.loadBackingTrack(uri, name)
        showBanner("CH 3 playing track: $name")
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun showBanner(msg: String) {
        _uiState.update { it.copy(bannerMessage = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        recordingTimerJob?.cancel()
        audioEngine.release()
    }
}
