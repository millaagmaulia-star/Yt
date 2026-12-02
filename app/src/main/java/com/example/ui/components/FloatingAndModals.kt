package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.ChannelState
import com.example.model.MasterState
import com.example.model.MeterState
import com.example.model.MixerPreset
import com.example.model.RecordingState
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KnobCyan
import com.example.ui.theme.LcdTextBright
import com.example.ui.theme.LedAmber
import com.example.ui.theme.LedBlue
import com.example.ui.theme.LedGreen
import com.example.ui.theme.LedRed
import com.example.ui.theme.SilkScreenMuted
import com.example.ui.theme.SilkScreenWhite
import com.example.ui.theme.SpaceGroteskFamily
import kotlin.math.roundToInt

/**
 * Draggable In-App Floating Mini Rack Mixer Overlay (fallback + interactive floating rack).
 * Contains 4 channel faders, Master fader, quick MUTE buttons, SC ON, REC, and System PiP launcher.
 */
@Composable
fun FloatingMiniRackOverlay(
    ch1: ChannelState,
    ch2: ChannelState,
    ch3: ChannelState,
    ch4: ChannelState,
    master: MasterState,
    meterState: MeterState,
    recording: RecordingState,
    onCh1Change: ((ChannelState) -> ChannelState) -> Unit,
    onCh2Change: ((ChannelState) -> ChannelState) -> Unit,
    onCh3Change: ((ChannelState) -> ChannelState) -> Unit,
    onCh4Change: ((ChannelState) -> ChannelState) -> Unit,
    onMasterChange: ((MasterState) -> MasterState) -> Unit,
    onToggleRec: () -> Unit,
    onLaunchSystemPip: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val rackW = 300.dp
        val rackH = 230.dp
        val maxX = with(density) { (maxWidth - rackW).coerceAtLeast(0.dp).toPx() }
        val maxY = with(density) { (maxHeight - rackH).coerceAtLeast(0.dp).toPx() }

        var offsetX by remember { mutableFloatStateOf((maxX * 0.5f).coerceAtLeast(8f)) }
        var offsetY by remember { mutableFloatStateOf((maxY * 0.35f).coerceAtLeast(48f)) }

        Column(
            modifier = modifier
                .offset {
                    IntOffset(
                        offsetX.coerceIn(0f, maxX).roundToInt(),
                        offsetY.coerceIn(0f, maxY).roundToInt()
                    )
                }
                .width(rackW)
                .height(rackH)
                .shadow(18.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF282E38), Color(0xFF14181F)))
                )
                .border(1.5.dp, LedBlue.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(8.dp)
        ) {
            // Draggable Top Handle Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0C0F14))
                    .pointerInput(maxX, maxY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxX)
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxY)
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "Drag Floating Rack",
                    tint = LedBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "MINI RACK MIXER",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = SilkScreenWhite
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HardwareLedButton(
                    label = "SYS PiP",
                    active = true,
                    activeColor = LedBlue,
                    onClick = onLaunchSystemPip,
                    height = 22.dp,
                    fontSizeSp = 7.5f,
                    testTag = "launch_system_pip_button"
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("close_floating_rack_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Floating Rack",
                        tint = SilkScreenMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Mini Rack Quick Actions (SC ON + REC)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HardwareLedButton(
                label = "SC ON",
                active = ch4.sidechainEnabled,
                activeColor = LedBlue,
                onClick = { onCh4Change { it.copy(sidechainEnabled = !it.sidechainEnabled) } },
                modifier = Modifier.weight(1f),
                height = 24.dp,
                fontSizeSp = 8f,
                testTag = "mini_sc_on_button"
            )
            HardwareLedButton(
                label = if (recording.isRecording) "● REC WAV" else "REC",
                active = recording.isRecording,
                activeColor = LedRed,
                onClick = onToggleRec,
                modifier = Modifier.weight(1f),
                height = 24.dp,
                fontSizeSp = 8f,
                testTag = "mini_rec_button"
            )
        }

        Spacer(Modifier.height(6.dp))

        // 4 Channel Faders + Master Fader
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MiniRackStrip(
                label = "CH1",
                fader = ch1.fader,
                muted = ch1.mute,
                meterLevel = meterState.ch1Level,
                accentColor = LedBlue,
                onToggleMute = { onCh1Change { it.copy(mute = !it.mute) } },
                onFaderChange = { v -> onCh1Change { it.copy(fader = v) } },
                modifier = Modifier.weight(1f)
            )
            MiniRackStrip(
                label = "CH2",
                fader = ch2.fader,
                muted = ch2.mute,
                meterLevel = meterState.ch2Level,
                accentColor = LedGreen,
                onToggleMute = { onCh2Change { it.copy(mute = !it.mute) } },
                onFaderChange = { v -> onCh2Change { it.copy(fader = v) } },
                modifier = Modifier.weight(1f)
            )
            MiniRackStrip(
                label = "CH3",
                fader = ch3.fader,
                muted = ch3.mute,
                meterLevel = meterState.ch3Level,
                accentColor = LedRed,
                onToggleMute = { onCh3Change { it.copy(mute = !it.mute) } },
                onFaderChange = { v -> onCh3Change { it.copy(fader = v) } },
                modifier = Modifier.weight(1f)
            )
            MiniRackStrip(
                label = "CH4",
                fader = ch4.fader,
                muted = ch4.mute,
                meterLevel = meterState.ch4Level,
                accentColor = KnobCyan,
                onToggleMute = { onCh4Change { it.copy(mute = !it.mute) } },
                onFaderChange = { v -> onCh4Change { it.copy(fader = v) } },
                modifier = Modifier.weight(1f)
            )
            MiniRackStrip(
                label = "MAIN",
                fader = master.masterFader,
                muted = false,
                meterLevel = (meterState.masterLeftLevel + meterState.masterRightLevel) * 0.5f,
                accentColor = LedAmber,
                onToggleMute = null,
                onFaderChange = { v -> onMasterChange { it.copy(masterFader = v) } },
                modifier = Modifier.weight(1f)
            )
        }
        }
    }
}

@Composable
private fun MiniRackStrip(
    label: String,
    fader: Float,
    muted: Boolean,
    meterLevel: Float,
    accentColor: Color,
    onToggleMute: (() -> Unit)?,
    onFaderChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF0E1015))
            .border(1.dp, Color(0xFF282E38), RoundedCornerShape(5.dp))
            .padding(3.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = accentColor
        )
        if (onToggleMute != null) {
            HardwareLedButton(
                label = "M",
                active = muted,
                activeColor = LedRed,
                onClick = onToggleMute,
                modifier = Modifier.fillMaxWidth(),
                height = 18.dp,
                fontSizeSp = 7.5f
            )
        } else {
            Spacer(Modifier.height(22.dp))
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            VerticalFader(
                value = fader,
                onValueChange = onFaderChange,
                accentColor = accentColor
            )
            LedVuMeter(
                level = meterLevel,
                segments = 12,
                barWidth = 5.dp
            )
        }
    }
}

/**
 * Compact System Picture-in-Picture Rack View displayed inside the OS floating PiP window
 * while YouTube or other apps are open on screen.
 */
@Composable
fun PipMiniRackScreen(
    sceneName: String,
    ch1: ChannelState,
    ch2: ChannelState,
    ch3: ChannelState,
    ch4: ChannelState,
    master: MasterState,
    meterState: MeterState,
    recording: RecordingState
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChassisDark)
            .border(1.dp, LedBlue.copy(alpha = 0.6f))
            .padding(6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "mixLIVE • $sceneName",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = LcdTextBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LedDot(isOn = ch4.sidechainEnabled, onColor = LedBlue, label = "SC", size = 6.dp)
                LedDot(isOn = recording.isRecording, onColor = LedRed, label = "REC", size = 6.dp)
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            PipMeterBar("CH1", meterState.ch1Level, ch1.mute, LedBlue, Modifier.weight(1f))
            PipMeterBar("CH2", meterState.ch2Level, ch2.mute, LedGreen, Modifier.weight(1f))
            PipMeterBar("CH3", meterState.ch3Level, ch3.mute, LedRed, Modifier.weight(1f))
            PipMeterBar("BUS", meterState.ch4Level, ch4.mute, KnobCyan, Modifier.weight(1f))
            PipMeterBar("OUT", (meterState.masterLeftLevel + meterState.masterRightLevel) * 0.5f, false, LedAmber, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PipMeterBar(
    label: String,
    level: Float,
    muted: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxHeight()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            LedVuMeter(level = if (muted) 0f else level, segments = 10, barWidth = 10.dp)
        }
        Text(
            text = if (muted) "MUTE" else label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp,
            color = if (muted) LedRed else color
        )
    }
}

@Composable
fun PresetsModalDialog(
    presets: List<MixerPreset>,
    currentIndex: Int,
    onSelectPreset: (Int) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var presetNameInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF232832), Color(0xFF13161C)))
                )
                .border(1.5.dp, LedGreen.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STUDIO PRESETS MEMORY",
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = SilkScreenWhite
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Presets",
                        tint = SilkScreenMuted
                    )
                }
            }

            // Save Current Console Configuration
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    placeholder = {
                        Text(
                            "New preset name...",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LedGreen,
                        unfocusedBorderColor = Color(0xFF3E4654),
                        focusedTextColor = SilkScreenWhite,
                        unfocusedTextColor = SilkScreenWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_name_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag("save_preset_button")
                        .clip(RoundedCornerShape(8.dp))
                        .background(LedGreen)
                        .clickable {
                            if (presetNameInput.isNotBlank()) {
                                onSavePreset(presetNameInput)
                                presetNameInput = ""
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = "Save Preset",
                        tint = Color(0xFF04140A),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "SAVE",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFF04140A)
                    )
                }
            }

            // Preset List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(presets) { index, preset ->
                    val isSelected = index == currentIndex
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) Color(0xFF0D281D) else Color(0xFF0E1117))
                            .border(
                                1.dp,
                                if (isSelected) LedGreen else Color(0xFF2B313C),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { onSelectPreset(index) }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSelected) LcdTextBright else SilkScreenWhite
                            )
                            Text(
                                text = if (preset.isBuiltIn) "FACTORY SCENE" else "USER MEMORY",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = SilkScreenMuted
                            )
                        }

                        if (!preset.isBuiltIn) {
                            IconButton(
                                onClick = { onDeletePreset(preset.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete Preset",
                                    tint = LedRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = "Active Preset",
                                tint = LedGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
