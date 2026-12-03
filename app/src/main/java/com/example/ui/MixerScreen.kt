package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AsioVirtualCableDialog
import com.example.ui.components.FloatingMiniRackOverlay
import com.example.ui.components.LocalControlFeedback
import com.example.ui.components.MasterOutputStrip
import com.example.ui.components.PipMiniRackScreen
import com.example.ui.components.PresetsModalDialog
import com.example.ui.components.SevenBandEqDialog
import com.example.ui.components.StudioHeader
import com.example.ui.components.SubMixChannelStrip
import com.example.ui.components.VocalChannelStrip
import com.example.ui.components.YoutubeChannelStrip
import com.example.ui.components.brushedSteelPanel
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcdTextBright
import com.example.ui.theme.LedAmber
import com.example.ui.theme.LedGreen
import com.example.ui.theme.SilkScreenWhite
import com.example.viewmodel.MixerViewModel

@Composable
fun MixLiveScreen(
    viewModel: MixerViewModel,
    onRequestMicPermission: () -> Unit,
    onRequestYoutubeCapture: () -> Unit,
    onRequestPickTrack: () -> Unit,
    onEnterSystemPip: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val meterState by viewModel.meterState.collectAsStateWithLifecycle()
    val usbStatus by viewModel.usbStatus.collectAsStateWithLifecycle()
    val captureStatus by viewModel.captureStatus.collectAsStateWithLifecycle()

    // Automatically render compact rack when Android Picture-in-Picture is active
    if (uiState.isInPipMode) {
        PipMiniRackScreen(
            sceneName = uiState.currentSceneName,
            ch1 = uiState.ch1,
            ch2 = uiState.ch2,
            ch3 = uiState.ch3,
            ch4 = uiState.ch4,
            master = uiState.master,
            meterState = meterState,
            recording = uiState.recording
        )
        return
    }

    CompositionLocalProvider(LocalControlFeedback provides viewModel::reportControlChange) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChassisDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .brushedSteelPanel()
        ) {
            // Top Studio Header (LCD Scene + Auto USB Input/DAC Output + ASIO / REC / PRESET / FLOAT)
            StudioHeader(
                sceneName = uiState.currentSceneName,
                usbStatus = usbStatus,
                virtualCable = uiState.virtualCable,
                recordingState = uiState.recording,
                isFloatingActive = uiState.showFloatingOverlay,
                activeControlReadout = uiState.activeControlReadout,
                onPrevScene = viewModel::prevScene,
                onNextScene = viewModel::nextScene,
                onOpenVirtualCable = { viewModel.toggleVirtualCableModal(true) },
                onToggleRec = viewModel::toggleRecording,
                onOpenPresets = { viewModel.togglePresetsModal(true) },
                onToggleFloat = { viewModel.toggleFloatingOverlay() }
            )

            // Mic permission prompt banner if not yet granted
            AnimatedVisibility(visible = !uiState.micPermissionGranted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF2B1B0E))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Enable Mic/USB OTG audio permission for live DSP",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = LedAmber,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "ENABLE",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.Black,
                        modifier = Modifier
                            .testTag("grant_mic_permission_button")
                            .clip(RoundedCornerShape(4.dp))
                            .background(LedAmber)
                            .clickable(onClick = onRequestMicPermission)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Status toast banner inside chassis
            AnimatedVisibility(visible = uiState.bannerMessage != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A2419))
                        .border(0.5.dp, LedGreen.copy(alpha = 0.4f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = uiState.bannerMessage.orEmpty(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = LcdTextBright,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "OK",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = SilkScreenWhite,
                        modifier = Modifier
                            .clickable(onClick = viewModel::clearBanner)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // 4 Vertical Channel Strips + 1 Master Output Strip Side-by-Side
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 3.dp)
            ) {
                val useScroll = maxWidth < 320.dp
                val stripRowModifier = if (useScroll) {
                    Modifier
                        .fillMaxHeight()
                        .horizontalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxSize()
                }

                Row(modifier = stripRowModifier) {
                    val stripModifier = if (useScroll) {
                        Modifier.width(70.dp)
                    } else {
                        Modifier.weight(1f)
                    }
                    val masterModifier = if (useScroll) {
                        Modifier.width(78.dp)
                    } else {
                        Modifier.weight(1.08f)
                    }

                    // CH 1: KARAOKE (Mic 1 USB-L)
                    VocalChannelStrip(
                        channel = uiState.ch1,
                        meterLevel = meterState.ch1Level,
                        grLevel = meterState.ch1Gr,
                        sidechainActive = meterState.ch1SidechainActive,
                        onOpenEq = { viewModel.openEqModal(1) },
                        onUpdate = viewModel::updateChannel1,
                        modifier = stripModifier
                    )

                    // CH 2: NGOBROL (Mic 2 USB-R)
                    VocalChannelStrip(
                        channel = uiState.ch2,
                        meterLevel = meterState.ch2Level,
                        grLevel = meterState.ch2Gr,
                        sidechainActive = false,
                        onOpenEq = { viewModel.openEqModal(2) },
                        onUpdate = viewModel::updateChannel2,
                        modifier = stripModifier
                    )

                    // CH 3: YOUTUBE (System / Tab Capture + Track)
                    YoutubeChannelStrip(
                        channel = uiState.ch3,
                        meterLevel = meterState.ch3Level,
                        duckingDb = meterState.sidechainDuckingDb,
                        captureStatus = captureStatus,
                        onOpenEq = { viewModel.openEqModal(3) },
                        onCaptureYoutube = {
                            if (captureStatus.isSystemAudioCapturing) {
                                viewModel.stopSystemCapture()
                            } else {
                                onRequestYoutubeCapture()
                            }
                        },
                        onPickBackingTrack = {
                            if (captureStatus.isBackingTrackLoaded) {
                                viewModel.stopSystemCapture()
                            } else {
                                onRequestPickTrack()
                            }
                        },
                        onUpdate = viewModel::updateChannel3,
                        modifier = stripModifier
                    )

                    // CH 4: SUB-MIX 1+2+3 + SIDECHAIN
                    SubMixChannelStrip(
                        channel = uiState.ch4,
                        meterLevel = meterState.ch4Level,
                        grLevel = meterState.ch4Gr,
                        duckingDb = meterState.sidechainDuckingDb,
                        onOpenEq = { viewModel.openEqModal(4) },
                        onUpdate = viewModel::updateChannel4,
                        modifier = stripModifier
                    )

                    // MASTER OUTPUT (MAIN)
                    MasterOutputStrip(
                        master = uiState.master,
                        meterState = meterState,
                        onUpdate = viewModel::updateMaster,
                        modifier = masterModifier
                    )
                }
            }
        }

        // Draggable Floating Mini Rack Mixer Overlay
        if (uiState.showFloatingOverlay) {
            FloatingMiniRackOverlay(
                ch1 = uiState.ch1,
                ch2 = uiState.ch2,
                ch3 = uiState.ch3,
                ch4 = uiState.ch4,
                master = uiState.master,
                meterState = meterState,
                recording = uiState.recording,
                onCh1Change = viewModel::updateChannel1,
                onCh2Change = viewModel::updateChannel2,
                onCh3Change = viewModel::updateChannel3,
                onCh4Change = viewModel::updateChannel4,
                onMasterChange = viewModel::updateMaster,
                onToggleRec = viewModel::toggleRecording,
                onLaunchSystemPip = onEnterSystemPip,
                onClose = { viewModel.toggleFloatingOverlay(false) }
            )
        }

        // Studio Presets Memory Modal
        if (uiState.showPresetsModal) {
            PresetsModalDialog(
                presets = uiState.presets,
                currentIndex = uiState.currentPresetIndex,
                onSelectPreset = viewModel::loadPreset,
                onSavePreset = viewModel::saveCustomPreset,
                onDeletePreset = viewModel::deleteCustomPreset,
                onDismiss = { viewModel.togglePresetsModal(false) }
            )
        }

        // 7-Band Studio Equalizer Rack Modal (CH 1 - CH 4)
        val eqChId = uiState.activeEqChannelId
        if (eqChId != null) {
            SevenBandEqDialog(
                activeChannelId = eqChId,
                ch1 = uiState.ch1,
                ch2 = uiState.ch2,
                ch3 = uiState.ch3,
                ch4 = uiState.ch4,
                onSelectChannel = { id -> viewModel.openEqModal(id) },
                onBandChange = viewModel::updateChannelEqBand,
                onResetFlat = viewModel::resetChannelEqFlat,
                onDismiss = { viewModel.openEqModal(null) }
            )
        }

        // ASIO4ALL-style Virtual Cable Routing & USB DAC / OTG Auto-Detection Dialog
        if (uiState.showVirtualCableModal) {
            AsioVirtualCableDialog(
                usbStatus = usbStatus,
                virtualCable = uiState.virtualCable,
                directMonitorEnabled = uiState.master.directMonitorEnabled,
                onToggleDirectMonitor = {
                    viewModel.updateMaster { it.copy(directMonitorEnabled = !it.directMonitorEnabled) }
                },
                onUpdateVirtualCable = viewModel::updateVirtualCable,
                onRescanDevices = viewModel::rescanUsbDevices,
                onDismiss = { viewModel.toggleVirtualCableModal(false) }
            )
        }
    }
    }
}
