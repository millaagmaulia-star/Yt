package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.faderToDbLabel
import com.example.model.CaptureStatus
import com.example.model.ChannelState
import com.example.model.MasterState
import com.example.model.MeterState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KnobCyan
import com.example.ui.theme.KnobPurple
import com.example.ui.theme.KnobRed
import com.example.ui.theme.KnobSilver
import com.example.ui.theme.LedAmber
import com.example.ui.theme.LedBlue
import com.example.ui.theme.LedGreen
import com.example.ui.theme.LedPurple
import com.example.ui.theme.LedRed
import com.example.ui.theme.LedYellow
import com.example.ui.theme.MasterRecessed
import com.example.ui.theme.SilkScreenMuted
import com.example.ui.theme.SilkScreenWhite
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.StripRecessed
import kotlin.math.roundToInt

@Composable
fun VocalChannelStrip(
    channel: ChannelState,
    meterLevel: Float,
    grLevel: Float,
    sidechainActive: Boolean,
    onOpenEq: () -> Unit,
    onUpdate: ((ChannelState) -> ChannelState) -> Unit,
    modifier: Modifier = Modifier
) {
    val stripAccent = if (channel.id == 1) LedBlue else LedGreen

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StripRecessed)
            .border(1.dp, Color(0xFF2B313C), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        val isCompact = maxHeight < 550.dp
        val needsTinyFallbackScroll = maxHeight < 400.dp
        val knobDiameter = if (maxHeight < 480.dp) 18.dp else if (isCompact) 19.5.dp else 22.dp
        val upperWeight = if (isCompact) 0.63f else 0.60f
        val lowerWeight = 1f - upperWeight
        val btnHeight = if (isCompact) 20.dp else 23.dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            StripLabelPlate(
                title = channel.fullLabel,
                subtitle = channel.inputLabel,
                accentColor = stripAccent,
                compact = isCompact
            )

            // Full Upper DSP Rack — all knobs visible without hiding behind scroll on portrait phones
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .weight(upperWeight)
                    .fillMaxWidth()
                    .then(
                        if (needsTinyFallbackScroll) Modifier.verticalScroll(rememberScrollState())
                        else Modifier
                    )
                    .padding(vertical = 1.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        label = "GAIN",
                        value = channel.gain,
                        range = 0.1f..2.0f,
                        defaultValue = 1.0f,
                        capColor = KnobRed,
                        valueFormatter = { v -> "${((v - 1f) * 18f).roundToInt()}dB" },
                        onValueChange = { v -> onUpdate { it.copy(gain = v) } },
                        knobSize = knobDiameter,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch${channel.id}_gain"
                    )
                    RotaryKnob(
                        label = "PAN",
                        value = channel.pan,
                        range = -1f..1f,
                        defaultValue = 0f,
                        capColor = KnobSilver,
                        valueFormatter = { v ->
                            when {
                                v < -0.08f -> "L${(-v * 50).roundToInt()}"
                                v > 0.08f -> "R${(v * 50).roundToInt()}"
                                else -> "C"
                            }
                        },
                        onValueChange = { v -> onUpdate { it.copy(pan = v) } },
                        knobSize = knobDiameter,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch${channel.id}_pan"
                    )
                }

                MiniSevenBandEqButton(
                    eqBands = channel.eqBands,
                    accentColor = stripAccent,
                    onClick = onOpenEq,
                    compact = isCompact,
                    testTag = "ch${channel.id}_7eq_button"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    HardwareLedButton(
                        label = "GATE",
                        active = channel.noiseGateEnabled,
                        activeColor = LedGreen,
                        onClick = { onUpdate { it.copy(noiseGateEnabled = !it.noiseGateEnabled) } },
                        modifier = Modifier.weight(1f),
                        height = btnHeight,
                        fontSizeSp = 6.0f,
                        testTag = "ch${channel.id}_gate"
                    )
                    HardwareLedButton(
                        label = "HPF",
                        active = channel.hpfEnabled,
                        activeColor = LedAmber,
                        onClick = { onUpdate { it.copy(hpfEnabled = !it.hpfEnabled) } },
                        modifier = Modifier.weight(1f),
                        height = btnHeight,
                        fontSizeSp = 6.0f,
                        testTag = "ch${channel.id}_hpf"
                    )
                }

                // COMP (with inline GR LED) + DE-ESSER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RotaryKnob(
                        label = "COMP",
                        value = channel.compAmount,
                        range = 0f..1f,
                        defaultValue = 0.35f,
                        capColor = KnobSilver,
                        valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                        onValueChange = { v -> onUpdate { it.copy(compAmount = v) } },
                        knobSize = knobDiameter,
                        indicatorLit = grLevel > 0.06f,
                        indicatorColor = LedAmber,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch${channel.id}_comp"
                    )
                    RotaryKnob(
                        label = "DE-ESS",
                        value = channel.deEsserAmount,
                        range = 0f..1f,
                        defaultValue = 0.3f,
                        capColor = KnobSilver,
                        valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                        onValueChange = { v -> onUpdate { it.copy(deEsserAmount = v) } },
                        knobSize = knobDiameter,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch${channel.id}_deesser"
                    )
                }

                // Purple glowing FX knobs: REVERB & ECHO FX
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        label = "REV",
                        value = channel.reverbSend,
                        range = 0f..1f,
                        defaultValue = 0.25f,
                        capColor = KnobPurple,
                        valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                        onValueChange = { v -> onUpdate { it.copy(reverbSend = v) } },
                        knobSize = knobDiameter,
                        glowRing = true,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch${channel.id}_reverb"
                    )
                    RotaryKnob(
                        label = "ECHO",
                        value = channel.echoSend,
                        range = 0f..1f,
                        defaultValue = 0.15f,
                        capColor = LedPurple,
                        valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                        onValueChange = { v -> onUpdate { it.copy(echoSend = v) } },
                        knobSize = knobDiameter,
                        glowRing = true,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch${channel.id}_echo"
                    )
                }

                // Channel 1 Sidechain Key Send + SC ON button
                if (channel.id == 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RotaryKnob(
                            label = "SC",
                            value = channel.sidechainAmount,
                            range = 0f..1f,
                            defaultValue = 0.55f,
                            capColor = KnobCyan,
                            valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                            onValueChange = { v -> onUpdate { it.copy(sidechainAmount = v) } },
                            knobSize = knobDiameter,
                            glowRing = channel.sidechainEnabled,
                            indicatorLit = sidechainActive,
                            indicatorColor = KnobCyan,
                            compactText = isCompact,
                            modifier = Modifier.weight(1f),
                            testTag = "ch1_sidechain_knob"
                        )
                        HardwareLedButton(
                            label = "SC ON",
                            active = channel.sidechainEnabled,
                            activeColor = LedBlue,
                            onClick = { onUpdate { it.copy(sidechainEnabled = !it.sidechainEnabled) } },
                            modifier = Modifier.weight(1f),
                            height = if (isCompact) 21.dp else 24.dp,
                            fontSizeSp = 6.2f,
                            testTag = "ch1_sc_on_button"
                        )
                    }
                }
            }

            // Aligned Lower Fader & Meter Bank
            ChannelBottomBank(
                channel = channel,
                meterLevel = meterLevel,
                accentColor = stripAccent,
                compact = isCompact,
                onToggleMute = { onUpdate { it.copy(mute = !it.mute) } },
                onToggleSolo = { onUpdate { it.copy(solo = !it.solo) } },
                onFaderChange = { v -> onUpdate { it.copy(fader = v) } },
                modifier = Modifier
                    .weight(lowerWeight)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
fun YoutubeChannelStrip(
    channel: ChannelState,
    meterLevel: Float,
    duckingDb: Float,
    captureStatus: CaptureStatus,
    onOpenEq: () -> Unit,
    onCaptureYoutube: () -> Unit,
    onPickBackingTrack: () -> Unit,
    onUpdate: ((ChannelState) -> ChannelState) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StripRecessed)
            .border(1.dp, Color(0xFF2B313C), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        val isCompact = maxHeight < 550.dp
        val needsTinyFallbackScroll = maxHeight < 400.dp
        val knobDiameter = if (maxHeight < 480.dp) 18.dp else if (isCompact) 20.dp else 23.dp
        val upperWeight = if (isCompact) 0.63f else 0.60f
        val lowerWeight = 1f - upperWeight

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            StripLabelPlate(
                title = channel.fullLabel,
                subtitle = captureStatus.sourceLabel,
                accentColor = LedRed,
                compact = isCompact
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .weight(upperWeight)
                    .fillMaxWidth()
                    .then(
                        if (needsTinyFallbackScroll) Modifier.verticalScroll(rememberScrollState())
                        else Modifier
                    )
                    .padding(vertical = 1.dp)
            ) {
                HardwareLedButton(
                    label = if (captureStatus.isSystemAudioCapturing) "CAPTURING" else "CAPTURE YT",
                    active = captureStatus.isSystemAudioCapturing,
                    activeColor = LedRed,
                    onClick = onCaptureYoutube,
                    modifier = Modifier.fillMaxWidth(),
                    height = if (isCompact) 23.dp else 26.dp,
                    fontSizeSp = 6.2f,
                    testTag = "capture_youtube_button"
                )

                HardwareLedButton(
                    label = if (captureStatus.isBackingTrackLoaded) "TRACK ON" else "LOAD MP3",
                    active = captureStatus.isBackingTrackLoaded,
                    activeColor = LedAmber,
                    onClick = onPickBackingTrack,
                    modifier = Modifier.fillMaxWidth(),
                    height = if (isCompact) 20.dp else 23.dp,
                    fontSizeSp = 6.2f,
                    testTag = "load_track_button"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        label = "GAIN",
                        value = channel.gain,
                        range = 0.1f..2.0f,
                        defaultValue = 1.0f,
                        capColor = KnobRed,
                        valueFormatter = { v -> "${((v - 1f) * 18f).roundToInt()}dB" },
                        onValueChange = { v -> onUpdate { it.copy(gain = v) } },
                        knobSize = knobDiameter,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch3_gain"
                    )
                    RotaryKnob(
                        label = "SC DUCK",
                        value = channel.sidechainAmount,
                        range = 0f..1f,
                        defaultValue = 0.60f,
                        capColor = KnobCyan,
                        valueFormatter = { v ->
                            if (duckingDb > 0.3f) String.format("-%.1f", duckingDb)
                            else "${(v * 100).roundToInt()}%"
                        },
                        onValueChange = { v -> onUpdate { it.copy(sidechainAmount = v) } },
                        knobSize = knobDiameter,
                        glowRing = channel.sidechainEnabled,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch3_sidechain_knob"
                    )
                }

                HardwareLedButton(
                    label = "SC ON",
                    active = channel.sidechainEnabled,
                    activeColor = LedBlue,
                    onClick = { onUpdate { it.copy(sidechainEnabled = !it.sidechainEnabled) } },
                    modifier = Modifier.fillMaxWidth(),
                    height = if (isCompact) 21.dp else 24.dp,
                    fontSizeSp = 6.4f,
                    testTag = "ch3_sc_on_button"
                )

                MiniSevenBandEqButton(
                    eqBands = channel.eqBands,
                    accentColor = LedRed,
                    onClick = onOpenEq,
                    compact = isCompact,
                    testTag = "ch3_7eq_button"
                )
            }

            ChannelBottomBank(
                channel = channel,
                meterLevel = meterLevel,
                accentColor = LedRed,
                compact = isCompact,
                onToggleMute = { onUpdate { it.copy(mute = !it.mute) } },
                onToggleSolo = { onUpdate { it.copy(solo = !it.solo) } },
                onFaderChange = { v -> onUpdate { it.copy(fader = v) } },
                modifier = Modifier
                    .weight(lowerWeight)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
fun SubMixChannelStrip(
    channel: ChannelState,
    meterLevel: Float,
    grLevel: Float,
    duckingDb: Float,
    onOpenEq: () -> Unit,
    onUpdate: ((ChannelState) -> ChannelState) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StripRecessed)
            .border(1.dp, Color(0xFF2B313C), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        val isCompact = maxHeight < 550.dp
        val needsTinyFallbackScroll = maxHeight < 400.dp
        val knobDiameter = if (maxHeight < 480.dp) 18.dp else if (isCompact) 20.dp else 23.dp
        val upperWeight = if (isCompact) 0.63f else 0.60f
        val lowerWeight = 1f - upperWeight

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            StripLabelPlate(
                title = "CH 4: SUB-MIX",
                subtitle = "BUS 1+2+3",
                accentColor = KnobCyan,
                compact = isCompact
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .weight(upperWeight)
                    .fillMaxWidth()
                    .then(
                        if (needsTinyFallbackScroll) Modifier.verticalScroll(rememberScrollState())
                        else Modifier
                    )
                    .padding(vertical = 1.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RotaryKnob(
                        label = "GAIN",
                        value = channel.gain,
                        range = 0.1f..2.0f,
                        defaultValue = 1.0f,
                        capColor = KnobRed,
                        valueFormatter = { v -> "${((v - 1f) * 18f).roundToInt()}dB" },
                        onValueChange = { v -> onUpdate { it.copy(gain = v) } },
                        knobSize = knobDiameter,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch4_gain"
                    )
                    RotaryKnob(
                        label = "COMP",
                        value = channel.compAmount,
                        range = 0f..1f,
                        defaultValue = 0.35f,
                        capColor = KnobSilver,
                        valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                        onValueChange = { v -> onUpdate { it.copy(compAmount = v) } },
                        knobSize = knobDiameter,
                        indicatorLit = grLevel > 0.06f,
                        indicatorColor = LedAmber,
                        compactText = isCompact,
                        modifier = Modifier.weight(1f),
                        testTag = "ch4_comp"
                    )
                }

                MiniSevenBandEqButton(
                    eqBands = channel.eqBands,
                    accentColor = KnobCyan,
                    onClick = onOpenEq,
                    compact = isCompact,
                    testTag = "ch4_7eq_button"
                )

                RotaryKnob(
                    label = "SIDECHAIN",
                    value = channel.sidechainAmount,
                    range = 0f..1f,
                    defaultValue = 0.55f,
                    capColor = KnobCyan,
                    valueFormatter = { v ->
                        if (duckingDb > 0.3f) String.format("-%.1fdB", duckingDb)
                        else "${(v * 100).roundToInt()}%"
                    },
                    onValueChange = { v -> onUpdate { it.copy(sidechainAmount = v) } },
                    knobSize = if (isCompact) 26.dp else 30.dp,
                    glowRing = channel.sidechainEnabled,
                    compactText = isCompact,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "ch4_sidechain_knob"
                )

                HardwareLedButton(
                    label = "SC ON",
                    active = channel.sidechainEnabled,
                    activeColor = LedBlue,
                    onClick = { onUpdate { it.copy(sidechainEnabled = !it.sidechainEnabled) } },
                    modifier = Modifier.fillMaxWidth(),
                    height = if (isCompact) 22.dp else 25.dp,
                    fontSizeSp = 7.0f,
                    testTag = "ch4_sc_on_button"
                )
            }

            ChannelBottomBank(
                channel = channel,
                meterLevel = meterLevel,
                accentColor = KnobCyan,
                compact = isCompact,
                onToggleMute = { onUpdate { it.copy(mute = !it.mute) } },
                onToggleSolo = { onUpdate { it.copy(solo = !it.solo) } },
                onFaderChange = { v -> onUpdate { it.copy(fader = v) } },
                modifier = Modifier
                    .weight(lowerWeight)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
fun MasterOutputStrip(
    master: MasterState,
    meterState: MeterState,
    onUpdate: ((MasterState) -> MasterState) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MasterRecessed)
            .border(1.5.dp, Color(0xFF454E5E), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        val isCompact = maxHeight < 550.dp
        val needsTinyFallbackScroll = maxHeight < 400.dp
        val upperWeight = if (isCompact) 0.63f else 0.60f
        val lowerWeight = 1f - upperWeight
        val subKnobSize = if (maxHeight < 480.dp) 17.dp else if (isCompact) 18.5.dp else 21.dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            StripLabelPlate(
                title = "MAIN",
                subtitle = "MASTER OUT",
                accentColor = LedAmber,
                compact = isCompact
            )

            // Master Upper Rack: Limiter + Subwoofer DSP + Warmth + Direct Monitor
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .weight(upperWeight)
                    .fillMaxWidth()
                    .then(
                        if (needsTinyFallbackScroll) Modifier.verticalScroll(rememberScrollState())
                        else Modifier
                    )
                    .padding(vertical = 1.dp)
            ) {
                // Master Limiter Module
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0E1014))
                        .border(1.dp, Color(0xFF282E38), RoundedCornerShape(4.dp))
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    RotaryKnob(
                        label = "LIMITER",
                        value = master.limiterThresholdDb,
                        range = -18f..0f,
                        defaultValue = -0.5f,
                        capColor = KnobSilver,
                        valueFormatter = { v -> String.format("%.1fdB", v) },
                        onValueChange = { v -> onUpdate { it.copy(limiterThresholdDb = v) } },
                        knobSize = if (isCompact) 18.dp else 22.dp,
                        indicatorLit = meterState.limiterActive,
                        indicatorColor = LedRed,
                        compactText = isCompact,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "master_limiter_thresh"
                    )
                }

                // Studio Subwoofer DSP Module (Toggle + Level + Crossover Frequency)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0B1117))
                        .border(
                            1.dp,
                            if (master.subwooferEnabled) KnobCyan.copy(alpha = 0.55f) else Color(0xFF282E38),
                            RoundedCornerShape(4.dp)
                        )
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LedDot(
                            isOn = meterState.subwooferActive && master.subwooferEnabled,
                            onColor = KnobCyan,
                            size = 4.5.dp
                        )
                        HardwareLedButton(
                            label = if (master.subwooferEnabled) "SUB ON" else "SUB OFF",
                            active = master.subwooferEnabled,
                            activeColor = KnobCyan,
                            onClick = { onUpdate { it.copy(subwooferEnabled = !it.subwooferEnabled) } },
                            modifier = Modifier.weight(1f),
                            height = if (isCompact) 20.dp else 23.dp,
                            fontSizeSp = 6.0f,
                            testTag = "master_subwoofer_toggle"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RotaryKnob(
                            label = "SUB",
                            value = master.subwooferLevel,
                            range = 0f..1f,
                            defaultValue = 0.45f,
                            capColor = KnobCyan,
                            valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                            onValueChange = { v -> onUpdate { it.copy(subwooferLevel = v) } },
                            knobSize = subKnobSize,
                            glowRing = master.subwooferEnabled,
                            compactText = isCompact,
                            modifier = Modifier.weight(1f),
                            testTag = "master_subwoofer_level"
                        )
                        RotaryKnob(
                            label = "XOVER",
                            value = master.subwooferFreqHz,
                            range = 60f..130f,
                            defaultValue = 95f,
                            capColor = LedAmber,
                            valueFormatter = { v -> "${v.roundToInt()}Hz" },
                            onValueChange = { v -> onUpdate { it.copy(subwooferFreqHz = v) } },
                            knobSize = subKnobSize,
                            compactText = isCompact,
                            modifier = Modifier.weight(1f),
                            testTag = "master_subwoofer_freq"
                        )
                    }
                }

                HardwareLedButton(
                    label = "WARMTH",
                    active = master.warmthEnabled,
                    activeColor = LedAmber,
                    onClick = { onUpdate { it.copy(warmthEnabled = !it.warmthEnabled) } },
                    modifier = Modifier.fillMaxWidth(),
                    height = if (isCompact) 20.dp else 23.dp,
                    fontSizeSp = 6.4f,
                    testTag = "master_warmth_button"
                )

                DirectMonitorToggleSwitch(
                    enabled = master.directMonitorEnabled,
                    onToggle = { onUpdate { it.copy(directMonitorEnabled = !it.directMonitorEnabled) } },
                    compact = isCompact,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Large Stereo MAIN VU Meter (-46 dB to 0 dB) + Master Fader
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(lowerWeight)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0E1014))
                    .border(1.dp, Color(0xFF282E38), RoundedCornerShape(4.dp))
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Text(
                            text = "0dB",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 5.5.sp,
                            color = LedRed
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 1.dp)
                        ) {
                            LedVuMeter(
                                level = meterState.masterLeftLevel,
                                segments = 22,
                                barWidth = 5.5.dp
                            )
                            LedVuMeter(
                                level = meterState.masterRightLevel,
                                segments = 22,
                                barWidth = 5.5.dp
                            )
                        }
                        Text(
                            text = "-46",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 5.5.sp,
                            color = SilkScreenMuted
                        )
                    }

                    VerticalFader(
                        value = master.masterFader,
                        onValueChange = { v -> onUpdate { it.copy(masterFader = v) } },
                        modifier = Modifier.weight(1f),
                        accentColor = LedAmber,
                        feedbackLabel = "MAIN FADER",
                        testTag = "master_fader"
                    )
                }

                Text(
                    text = faderToDbLabel(master.masterFader),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 6.8.sp,
                    color = LedAmber,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ChannelBottomBank(
    channel: ChannelState,
    meterLevel: Float,
    accentColor: Color,
    compact: Boolean,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onFaderChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF0E1014))
            .border(1.dp, Color(0xFF242A34), RoundedCornerShape(4.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        // MUTE (Red) & SOLO (Yellow)
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HardwareLedButton(
                label = "MUTE",
                active = channel.mute,
                activeColor = LedRed,
                onClick = onToggleMute,
                modifier = Modifier.weight(1f),
                height = if (compact) 20.dp else 23.dp,
                fontSizeSp = 6.0f,
                testTag = "ch${channel.id}_mute"
            )
            HardwareLedButton(
                label = "SOLO",
                active = channel.solo,
                activeColor = LedYellow,
                onClick = onToggleSolo,
                modifier = Modifier.weight(1f),
                height = if (compact) 20.dp else 23.dp,
                fontSizeSp = 6.0f,
                testTag = "ch${channel.id}_solo"
            )
        }

        Spacer(Modifier.height(1.dp))

        // Vertical Fader + VU Meter
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerticalFader(
                value = channel.fader,
                onValueChange = onFaderChange,
                modifier = Modifier.weight(1f),
                accentColor = accentColor,
                feedbackLabel = "${channel.shortTitle} FADER",
                testTag = "ch${channel.id}_fader"
            )
            LedVuMeter(
                level = meterLevel,
                segments = 16,
                barWidth = 5.5.dp
            )
        }

        Text(
            text = faderToDbLabel(channel.fader),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 6.5.sp,
            color = SilkScreenWhite.copy(alpha = 0.8f),
            maxLines = 1
        )
    }
}

@Composable
private fun StripLabelPlate(
    title: String,
    subtitle: String,
    accentColor: Color,
    compact: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF252B35), Color(0xFF171A21)))
            )
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(vertical = if (compact) 1.5.dp else 2.dp, horizontal = 2.dp)
    ) {
        Text(
            text = title,
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 6.6.sp else 7.sp,
            color = SilkScreenWhite,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontFamily = JetBrainsMonoFamily,
            fontSize = if (compact) 5.4.sp else 5.8.sp,
            color = accentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
