package com.example.ui.components

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.ChannelState
import com.example.model.EQ_BAND_LABELS
import com.example.model.MasterState
import com.example.model.MeterState
import com.example.model.MixerPreset
import com.example.model.RecordingState
import com.example.model.UsbAudioStatus
import com.example.model.VirtualCableState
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
                modifier = Modifier.weight(1f),
                accentColor = accentColor,
                feedbackLabel = "$label MINI FADER"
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

@Composable
fun SevenBandEqDialog(
    activeChannelId: Int,
    ch1: ChannelState,
    ch2: ChannelState,
    ch3: ChannelState,
    ch4: ChannelState,
    onSelectChannel: (Int) -> Unit,
    onBandChange: (channelId: Int, bandIndex: Int, db: Float) -> Unit,
    onResetFlat: (channelId: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val activeChannel = when (activeChannelId) {
        1 -> ch1
        2 -> ch2
        3 -> ch3
        else -> ch4
    }
    val accentColor = when (activeChannelId) {
        1 -> LedBlue
        2 -> LedGreen
        3 -> LedRed
        else -> KnobCyan
    }
    val bandColors = listOf(
        Color(0xFFE53935),
        Color(0xFFFFAB00),
        Color(0xFFFDD835),
        Color(0xFF43A047),
        Color(0xFF00ACC1),
        Color(0xFF1E88E5),
        Color(0xFFAB47BC)
    )

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF252B36), Color(0xFF12161D)))
                )
                .border(1.5.dp, accentColor.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "7-BAND STUDIO EQUALIZER",
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = SilkScreenWhite
                    )
                    Text(
                        text = activeChannel.fullLabel,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = accentColor
                    )
                }
                HardwareLedButton(
                    label = "FLAT 0dB",
                    active = activeChannel.eqBands.all { kotlin.math.abs(it) < 0.1f },
                    activeColor = LedAmber,
                    onClick = { onResetFlat(activeChannelId) },
                    height = 28.dp,
                    fontSizeSp = 8.5f,
                    testTag = "eq_flat_button"
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("close_eq_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Equalizer",
                        tint = SilkScreenMuted
                    )
                }
            }

            // Channel Switcher Tabs (CH 1 - CH 4)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(1, "CH 1", LedBlue),
                    Triple(2, "CH 2", LedGreen),
                    Triple(3, "CH 3", LedRed),
                    Triple(4, "CH 4", KnobCyan)
                ).forEach { (id, title, color) ->
                    HardwareLedButton(
                        label = title,
                        active = activeChannelId == id,
                        activeColor = color,
                        onClick = { onSelectChannel(id) },
                        modifier = Modifier.weight(1f),
                        height = 26.dp,
                        fontSizeSp = 8.5f,
                        testTag = "eq_tab_ch$id"
                    )
                }
            }

            // Live Frequency Response Curve OLED Screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF070B10))
                    .border(1.dp, Color(0xFF28303D), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val midY = size.height / 2f
                    // Grid horizontal lines (+12, 0, -12)
                    drawLine(Color(0xFF1D2430), Offset(0f, 4.dp.toPx()), Offset(size.width, 4.dp.toPx()), 1f)
                    drawLine(Color(0xFF334155), Offset(0f, midY), Offset(size.width, midY), 1.4f)
                    drawLine(Color(0xFF1D2430), Offset(0f, size.height - 4.dp.toPx()), Offset(size.width, size.height - 4.dp.toPx()), 1f)

                    val pts = (0 until 7).map { i ->
                        val db = activeChannel.eqBands.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
                        val x = (i / 6f) * size.width
                        val y = midY - (db / 12f) * (midY - 6.dp.toPx())
                        Offset(x, y)
                    }
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val cx = (p0.x + p1.x) * 0.5f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = accentColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    pts.forEachIndexed { idx, p ->
                        drawCircle(
                            color = bandColors[idx],
                            radius = 3.5.dp.toPx(),
                            center = p
                        )
                    }
                }
            }

            // 7 Vertical Precision EQ Sliders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0E1117))
                    .border(1.dp, Color(0xFF282E3A), RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for (bandIdx in 0 until 7) {
                    val db = activeChannel.eqBands.getOrElse(bandIdx) { 0f }
                    EqBandVerticalSlider(
                        freqLabel = EQ_BAND_LABELS[bandIdx],
                        dbValue = db,
                        bandColor = bandColors[bandIdx],
                        onDbChange = { newDb -> onBandChange(activeChannelId, bandIdx, newDb) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("eq_ch${activeChannelId}_band$bandIdx")
                    )
                }
            }
        }
    }
}

@Composable
private fun EqBandVerticalSlider(
    freqLabel: String,
    dbValue: Float,
    bandColor: Color,
    onDbChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestDb by rememberUpdatedState(dbValue)
    val latestOnChange by rememberUpdatedState(onDbChange)
    var isDragging by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 1.dp)
    ) {
        Text(
            text = String.format("%+.1f", dbValue),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = if (!isDragging && kotlin.math.abs(dbValue) < 0.1f) SilkScreenMuted else bandColor,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(freqLabel) {
                    var lastTapMs = 0L
                    val touchSlopPx = 4.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var currentDb = latestDb
                        var movedDist = 0f
                        val pad = 10.dp.toPx()
                        val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
                        isDragging = true
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (movedDist < touchSlopPx) {
                                        val now = SystemClock.uptimeMillis()
                                        if (now - lastTapMs < 320L) {
                                            latestOnChange(0f)
                                            lastTapMs = 0L
                                        } else {
                                            lastTapMs = now
                                            val rel = 1f - ((change.position.y - pad) / usableH).coerceIn(0f, 1f)
                                            latestOnChange(((rel * 24f) - 12f).coerceIn(-12f, 12f))
                                        }
                                    }
                                    break
                                }
                                val dy = change.positionChange().y
                                movedDist += kotlin.math.abs(dy)
                                if (dy != 0f) {
                                    change.consume()
                                    val deltaDb = (-dy / usableH) * 24f
                                    currentDb = (currentDb + deltaDb).coerceIn(-12f, 12f)
                                    latestOnChange(currentDb)
                                }
                            }
                        } finally {
                            isDragging = false
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val topY = 10.dp.toPx()
                val botY = size.height - 10.dp.toPx()
                val trackH = (botY - topY).coerceAtLeast(1f)
                val midY = topY + trackH * 0.5f

                // Recessed slot
                drawRoundRect(
                    color = Color(0xFF050608),
                    topLeft = Offset(cx - 2.dp.toPx(), topY),
                    size = Size(4.dp.toPx(), trackH),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                // Center 0 dB tick
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(cx - 8.dp.toPx(), midY),
                    end = Offset(cx + 8.dp.toPx(), midY),
                    strokeWidth = 1.2.dp.toPx()
                )
                // Active boost/cut bar from 0dB center
                val norm = ((dbValue + 12f) / 24f).coerceIn(0f, 1f)
                val capY = botY - norm * trackH
                val activeTop = minOf(midY, capY)
                val activeH = kotlin.math.abs(capY - midY)
                if (activeH > 1f) {
                    drawRoundRect(
                        color = bandColor.copy(alpha = 0.75f),
                        topLeft = Offset(cx - 2.dp.toPx(), activeTop),
                        size = Size(4.dp.toPx(), activeH),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }

                // Metallic EQ fader cap
                val capW = 20.dp.toPx()
                val capH = 14.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF8C96A6), Color(0xFF3E4552), Color(0xFF1B1F27))
                    ),
                    topLeft = Offset(cx - capW / 2f, capY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                if (isDragging) {
                    drawRoundRect(
                        color = bandColor,
                        topLeft = Offset(cx - capW / 2f, capY - capH / 2f),
                        size = Size(capW, capH),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
                drawLine(
                    color = bandColor,
                    start = Offset(cx - capW / 2f + 2.dp.toPx(), capY),
                    end = Offset(cx + capW / 2f - 2.dp.toPx(), capY),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(
            text = freqLabel,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = SilkScreenWhite,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
fun AsioVirtualCableDialog(
    usbStatus: UsbAudioStatus,
    virtualCable: VirtualCableState,
    directMonitorEnabled: Boolean,
    onToggleDirectMonitor: () -> Unit,
    onUpdateVirtualCable: ((VirtualCableState) -> VirtualCableState) -> Unit,
    onRescanDevices: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF212834), Color(0xFF10141B)))
                )
                .border(1.5.dp, KnobCyan.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ASIO VIRTUAL CABLE",
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = SilkScreenWhite
                    )
                    Text(
                        text = "USB DAC / OTG AUTO-ROUTER & ANTI-MANTUL",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = KnobCyan
                    )
                }
                IconButton(
                    onClick = onRescanDevices,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("rescan_usb_devices_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Scan USB OTG / DAC",
                        tint = KnobCyan
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("close_asio_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Virtual Cable",
                        tint = SilkScreenMuted
                    )
                }
            }

            // Auto-detected USB OTG Soundcard & USB DAC Readout
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF070C10))
                    .border(1.dp, Color(0xFF24303E), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LedDot(
                        isOn = usbStatus.isUsbInputConnected,
                        onColor = LedGreen,
                        label = "IN: ${usbStatus.deviceName}",
                        size = 7.dp
                    )
                    Text(
                        text = if (usbStatus.inputChannelCount >= 2) "STEREO OTG (L/R)" else "MONO MIC",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = if (usbStatus.isUsbInputConnected) LedGreen else LedAmber
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LedDot(
                        isOn = usbStatus.isOutputUsbConnected,
                        onColor = KnobCyan,
                        label = "OUT: ${usbStatus.outputTypeLabel} (${usbStatus.outputDeviceName})",
                        size = 7.dp
                    )
                    Text(
                        text = "${usbStatus.outputSampleRateHz / 1000} kHz",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = if (usbStatus.isOutputUsbConnected) KnobCyan else SilkScreenMuted
                    )
                }
            }

            // ASIO Buffer Size / Latency Selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ASIO BUFFER LATENCY (ULTRA LOW)",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    color = SilkScreenMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        64 to "64F (1.3ms)",
                        128 to "128F (2.7ms)",
                        256 to "256F (5.3ms)"
                    ).forEach { (frames, title) ->
                        HardwareLedButton(
                            label = title,
                            active = virtualCable.asioBufferFrames == frames,
                            activeColor = KnobCyan,
                            onClick = {
                                onUpdateVirtualCable { it.copy(asioBufferFrames = frames) }
                            },
                            modifier = Modifier.weight(1f),
                            height = 26.dp,
                            fontSizeSp = 7.6f,
                            testTag = "asio_buffer_$frames"
                        )
                    }
                }
            }

            // Virtual Cable Matrix (Mix-Minus & Anti-Mantul Controls)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0C1016))
                    .border(1.dp, Color(0xFF28313E), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MONITOR CABLE MATRIX",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = SilkScreenWhite
                    )
                    HardwareLedButton(
                        label = if (directMonitorEnabled) "D.MON: ON" else "D.MON: OFF",
                        active = directMonitorEnabled,
                        activeColor = LedGreen,
                        onClick = onToggleDirectMonitor,
                        height = 22.dp,
                        fontSizeSp = 7.5f,
                        testTag = "asio_dmon_toggle"
                    )
                }

                VirtualCableRouteRow(
                    title = "CH 1+2 VOCAL -> MONITOR",
                    subtitle = "Kirim suara mic ke headset monitor",
                    active = virtualCable.monitorVocalsCh1Ch2,
                    activeColor = LedBlue,
                    onClick = {
                        onUpdateVirtualCable { it.copy(monitorVocalsCh1Ch2 = !it.monitorVocalsCh1Ch2) }
                    },
                    testTag = "vc_mon_vocals"
                )

                VirtualCableRouteRow(
                    title = "CH 3 YOUTUBE -> MONITOR",
                    subtitle = if (!virtualCable.monitorSystemCh3) {
                        "MIX-MINUS AKTIF (Anti-Mantul ke headset)"
                    } else {
                        "Monitor CH3 ON (pakai utk MP3 lokal)"
                    },
                    active = virtualCable.monitorSystemCh3,
                    activeColor = LedAmber,
                    onClick = {
                        onUpdateVirtualCable { it.copy(monitorSystemCh3 = !it.monitorSystemCh3) }
                    },
                    testTag = "vc_mon_ch3"
                )

                VirtualCableRouteRow(
                    title = "STEREO FX -> MONITOR",
                    subtitle = "Reverb L/R & Ping-Pong Echo di headset",
                    active = virtualCable.monitorFxReturn,
                    activeColor = KnobCyan,
                    onClick = {
                        onUpdateVirtualCable { it.copy(monitorFxReturn = !it.monitorFxReturn) }
                    },
                    testTag = "vc_mon_fx"
                )

                VirtualCableRouteRow(
                    title = "USB HW MONITOR BYPASS",
                    subtitle = "Mute vocal kering di app jika OTG ada monitor hardware",
                    active = virtualCable.hardwareDirectBypass,
                    activeColor = LedRed,
                    onClick = {
                        onUpdateVirtualCable { it.copy(hardwareDirectBypass = !it.hardwareDirectBypass) }
                    },
                    testTag = "vc_hw_bypass"
                )

                VirtualCableRouteRow(
                    title = "ANTI-MANTUL SPEAKER GUARD",
                    subtitle = "Blokir pantulan mic ke speaker saat tanpa headset/OTG",
                    active = virtualCable.antiFeedbackAec,
                    activeColor = LedGreen,
                    onClick = {
                        onUpdateVirtualCable { it.copy(antiFeedbackAec = !it.antiFeedbackAec) }
                    },
                    testTag = "vc_aec_guard"
                )
            }
        }
    }
}

@Composable
private fun VirtualCableRouteRow(
    title: String,
    subtitle: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF121720))
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.6f) else Color(0xFF28303D),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.8.sp,
                color = if (active) SilkScreenWhite else SilkScreenMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 7.4.sp,
                color = if (active) activeColor else SilkScreenMuted.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        HardwareLedButton(
            label = if (active) "ON" else "OFF",
            active = active,
            activeColor = activeColor,
            onClick = onClick,
            height = 22.dp,
            fontSizeSp = 7.5f
        )
    }
}

