package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.example.ui.theme.KnobBlue
import com.example.ui.theme.KnobCyan
import com.example.ui.theme.KnobGreen
import com.example.ui.theme.KnobPurple
import com.example.ui.theme.KnobRed
import com.example.ui.theme.KnobSilver
import com.example.ui.theme.KnobYellow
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
    onUpdate: ((ChannelState) -> ChannelState) -> Unit,
    modifier: Modifier = Modifier
) {
    val rackScroll = rememberScrollState()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.5.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StripRecessed)
            .border(1.dp, Color(0xFF2B313C), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 3.dp)
    ) {
        StripLabelPlate(
            title = channel.fullLabel,
            subtitle = channel.inputLabel,
            accentColor = if (channel.id == 1) LedBlue else LedGreen
        )

        // Compact 2-column DSP rack tailored to portrait phone screens (zero scroll on standard phones)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(0.58f)
                .fillMaxWidth()
                .verticalScroll(rackScroll)
                .padding(vertical = 2.dp)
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
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch${channel.id}_gain"
                )
                RotaryKnob(
                    label = "HIGH",
                    value = channel.eqHigh,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobBlue,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqHigh = v) } },
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch${channel.id}_high"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "MID",
                    value = channel.eqMid,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobYellow,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqMid = v) } },
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch${channel.id}_mid"
                )
                RotaryKnob(
                    label = "LOW",
                    value = channel.eqLow,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobGreen,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqLow = v) } },
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch${channel.id}_low"
                )
            }

            // NOISE GATE + HPF 80Hz side-by-side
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
                    height = 20.dp,
                    fontSizeSp = 6.5f,
                    testTag = "ch${channel.id}_gate"
                )
                HardwareLedButton(
                    label = "HPF",
                    active = channel.hpfEnabled,
                    activeColor = LedAmber,
                    onClick = { onUpdate { it.copy(hpfEnabled = !it.hpfEnabled) } },
                    modifier = Modifier.weight(1f),
                    height = 20.dp,
                    fontSizeSp = 6.5f,
                    testTag = "ch${channel.id}_hpf"
                )
            }

            // COMP (+ GR LED) + DE-ESSER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    LedDot(isOn = grLevel > 0.06f, onColor = LedAmber, label = "GR", size = 5.dp)
                    RotaryKnob(
                        label = "COMP",
                        value = channel.compAmount,
                        range = 0f..1f,
                        defaultValue = 0.35f,
                        capColor = KnobSilver,
                        valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                        onValueChange = { v -> onUpdate { it.copy(compAmount = v) } },
                        knobSize = 22.dp,
                        testTag = "ch${channel.id}_comp"
                    )
                }
                RotaryKnob(
                    label = "DE-ESS",
                    value = channel.deEsserAmount,
                    range = 0f..1f,
                    defaultValue = 0.3f,
                    capColor = KnobSilver,
                    valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                    onValueChange = { v -> onUpdate { it.copy(deEsserAmount = v) } },
                    knobSize = 22.dp,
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
                    knobSize = 23.dp,
                    glowRing = true,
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
                    knobSize = 23.dp,
                    glowRing = true,
                    modifier = Modifier.weight(1f),
                    testTag = "ch${channel.id}_echo"
                )
            }

            // PAN L/R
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
                knobSize = 22.dp,
                testTag = "ch${channel.id}_pan"
            )
        }

        // Pinned Lower Bank: MUTE / SOLO + Fader & VU Meter
        ChannelBottomBank(
            channel = channel,
            meterLevel = meterLevel,
            accentColor = if (channel.id == 1) LedBlue else LedGreen,
            onToggleMute = { onUpdate { it.copy(mute = !it.mute) } },
            onToggleSolo = { onUpdate { it.copy(solo = !it.solo) } },
            onFaderChange = { v -> onUpdate { it.copy(fader = v) } },
            modifier = Modifier
                .weight(0.42f)
                .fillMaxWidth()
        )
    }
}

@Composable
fun YoutubeChannelStrip(
    channel: ChannelState,
    meterLevel: Float,
    captureStatus: CaptureStatus,
    onCaptureYoutube: () -> Unit,
    onPickBackingTrack: () -> Unit,
    onUpdate: ((ChannelState) -> ChannelState) -> Unit,
    modifier: Modifier = Modifier
) {
    val rackScroll = rememberScrollState()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.5.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StripRecessed)
            .border(1.dp, Color(0xFF2B313C), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 3.dp)
    ) {
        StripLabelPlate(
            title = channel.fullLabel,
            subtitle = captureStatus.sourceLabel,
            accentColor = LedRed
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .weight(0.58f)
                .fillMaxWidth()
                .verticalScroll(rackScroll)
                .padding(vertical = 3.dp)
        ) {
            HardwareLedButton(
                label = if (captureStatus.isSystemAudioCapturing) "CAPTURING" else "CAPTURE YT",
                active = captureStatus.isSystemAudioCapturing,
                activeColor = LedRed,
                onClick = onCaptureYoutube,
                modifier = Modifier.fillMaxWidth(),
                height = 26.dp,
                fontSizeSp = 6.8f,
                testTag = "capture_youtube_button"
            )

            HardwareLedButton(
                label = if (captureStatus.isBackingTrackLoaded) "TRACK ON" else "LOAD MP3",
                active = captureStatus.isBackingTrackLoaded,
                activeColor = LedAmber,
                onClick = onPickBackingTrack,
                modifier = Modifier.fillMaxWidth(),
                height = 20.dp,
                fontSizeSp = 6.8f,
                testTag = "load_track_button"
            )

            Spacer(Modifier.height(2.dp))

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
                    knobSize = 24.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch3_gain"
                )
                RotaryKnob(
                    label = "HIGH",
                    value = channel.eqHigh,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobBlue,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqHigh = v) } },
                    knobSize = 24.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch3_high"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "MID",
                    value = channel.eqMid,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobYellow,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqMid = v) } },
                    knobSize = 24.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch3_mid"
                )
                RotaryKnob(
                    label = "LOW",
                    value = channel.eqLow,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobGreen,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqLow = v) } },
                    knobSize = 24.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch3_low"
                )
            }
        }

        ChannelBottomBank(
            channel = channel,
            meterLevel = meterLevel,
            accentColor = LedRed,
            onToggleMute = { onUpdate { it.copy(mute = !it.mute) } },
            onToggleSolo = { onUpdate { it.copy(solo = !it.solo) } },
            onFaderChange = { v -> onUpdate { it.copy(fader = v) } },
            modifier = Modifier
                .weight(0.42f)
                .fillMaxWidth()
        )
    }
}

@Composable
fun SubMixChannelStrip(
    channel: ChannelState,
    meterLevel: Float,
    grLevel: Float,
    duckingDb: Float,
    onUpdate: ((ChannelState) -> ChannelState) -> Unit,
    modifier: Modifier = Modifier
) {
    val rackScroll = rememberScrollState()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.5.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StripRecessed)
            .border(1.dp, Color(0xFF2B313C), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 3.dp)
    ) {
        StripLabelPlate(
            title = "CH 4: SUB-MIX",
            subtitle = "BUS 1+2+3",
            accentColor = KnobCyan
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(0.58f)
                .fillMaxWidth()
                .verticalScroll(rackScroll)
                .padding(vertical = 2.dp)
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
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch4_gain"
                )
                RotaryKnob(
                    label = "HIGH",
                    value = channel.eqHigh,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobBlue,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqHigh = v) } },
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch4_high"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "MID",
                    value = channel.eqMid,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobYellow,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqMid = v) } },
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch4_mid"
                )
                RotaryKnob(
                    label = "LOW",
                    value = channel.eqLow,
                    range = -12f..12f,
                    defaultValue = 0f,
                    capColor = KnobGreen,
                    valueFormatter = { v -> String.format("%+.0f", v) },
                    onValueChange = { v -> onUpdate { it.copy(eqLow = v) } },
                    knobSize = 23.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "ch4_low"
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LedDot(isOn = grLevel > 0.06f, onColor = LedAmber, label = "GR", size = 5.dp)
                RotaryKnob(
                    label = "COMP",
                    value = channel.compAmount,
                    range = 0f..1f,
                    defaultValue = 0.35f,
                    capColor = KnobSilver,
                    valueFormatter = { v -> "${(v * 100).roundToInt()}%" },
                    onValueChange = { v -> onUpdate { it.copy(compAmount = v) } },
                    knobSize = 24.dp,
                    testTag = "ch4_comp"
                )
            }

            // Large metallic SIDECHAIN knob + blue illuminated SC ON button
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
                knobSize = 32.dp,
                glowRing = channel.sidechainEnabled,
                testTag = "ch4_sidechain_knob"
            )

            HardwareLedButton(
                label = "SC ON",
                active = channel.sidechainEnabled,
                activeColor = LedBlue,
                onClick = { onUpdate { it.copy(sidechainEnabled = !it.sidechainEnabled) } },
                modifier = Modifier.fillMaxWidth(),
                height = 24.dp,
                fontSizeSp = 7.5f,
                testTag = "ch4_sc_on_button"
            )
        }

        ChannelBottomBank(
            channel = channel,
            meterLevel = meterLevel,
            accentColor = KnobCyan,
            onToggleMute = { onUpdate { it.copy(mute = !it.mute) } },
            onToggleSolo = { onUpdate { it.copy(solo = !it.solo) } },
            onFaderChange = { v -> onUpdate { it.copy(fader = v) } },
            modifier = Modifier
                .weight(0.42f)
                .fillMaxWidth()
        )
    }
}

@Composable
fun MasterOutputStrip(
    master: MasterState,
    meterState: MeterState,
    onUpdate: ((MasterState) -> MasterState) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 1.5.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MasterRecessed)
            .border(1.5.dp, Color(0xFF454E5E), RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp, vertical = 3.dp)
    ) {
        StripLabelPlate(
            title = "MAIN",
            subtitle = "MASTER OUT",
            accentColor = LedAmber
        )

        Spacer(Modifier.height(3.dp))

        // Master Limiter Section
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0E1014))
                .border(1.dp, Color(0xFF282E38), RoundedCornerShape(4.dp))
                .padding(vertical = 3.dp, horizontal = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "LIMITER",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 6.5.sp,
                    color = SilkScreenMuted
                )
                LedDot(isOn = meterState.limiterActive, onColor = LedRed, label = "LIM", size = 5.dp)
            }
            RotaryKnob(
                label = "THRESH",
                value = master.limiterThresholdDb,
                range = -18f..0f,
                defaultValue = -0.5f,
                capColor = KnobSilver,
                valueFormatter = { v -> String.format("%.1f", v) },
                onValueChange = { v -> onUpdate { it.copy(limiterThresholdDb = v) } },
                knobSize = 26.dp,
                testTag = "master_limiter_thresh"
            )
        }

        Spacer(Modifier.height(3.dp))

        HardwareLedButton(
            label = "WARMTH",
            active = master.warmthEnabled,
            activeColor = LedAmber,
            onClick = { onUpdate { it.copy(warmthEnabled = !it.warmthEnabled) } },
            modifier = Modifier.fillMaxWidth(),
            height = 22.dp,
            fontSizeSp = 7f,
            testTag = "master_warmth_button"
        )

        Spacer(Modifier.height(3.dp))

        DirectMonitorToggleSwitch(
            enabled = master.directMonitorEnabled,
            onToggle = { onUpdate { it.copy(directMonitorEnabled = !it.directMonitorEnabled) } },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(3.dp))

        // Large Stereo MAIN VU Meter (-46 dB to 0 dB) + Master Fader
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
                    fontSize = 6.sp,
                    color = LedRed
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp)
                ) {
                    LedVuMeter(
                        level = meterState.masterLeftLevel,
                        segments = 24,
                        barWidth = 6.dp
                    )
                    LedVuMeter(
                        level = meterState.masterRightLevel,
                        segments = 24,
                        barWidth = 6.dp
                    )
                }
                Text(
                    text = "-46",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 6.sp,
                    color = SilkScreenMuted
                )
            }

            VerticalFader(
                value = master.masterFader,
                onValueChange = { v -> onUpdate { it.copy(masterFader = v) } },
                accentColor = LedAmber,
                testTag = "master_fader"
            )
        }

        Text(
            text = faderToDbLabel(master.masterFader),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp,
            color = LedAmber
        )
    }
}

@Composable
private fun ChannelBottomBank(
    channel: ChannelState,
    meterLevel: Float,
    accentColor: Color,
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
                height = 20.dp,
                fontSizeSp = 6.2f,
                testTag = "ch${channel.id}_mute"
            )
            HardwareLedButton(
                label = "SOLO",
                active = channel.solo,
                activeColor = LedYellow,
                onClick = onToggleSolo,
                modifier = Modifier.weight(1f),
                height = 20.dp,
                fontSizeSp = 6.2f,
                testTag = "ch${channel.id}_solo"
            )
        }

        Spacer(Modifier.height(2.dp))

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
                accentColor = accentColor,
                testTag = "ch${channel.id}_fader"
            )
            LedVuMeter(
                level = meterLevel,
                segments = 18,
                barWidth = 6.dp
            )
        }

        Text(
            text = faderToDbLabel(channel.fader),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 7.sp,
            color = SilkScreenWhite.copy(alpha = 0.8f),
            maxLines = 1
        )
    }
}

@Composable
private fun StripLabelPlate(
    title: String,
    subtitle: String,
    accentColor: Color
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
            .padding(vertical = 2.dp, horizontal = 2.dp)
    ) {
        Text(
            text = title,
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 7.2.sp,
            color = SilkScreenWhite,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 6.sp,
            color = accentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
