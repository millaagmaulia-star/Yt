package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RecordingState
import com.example.model.UsbAudioStatus
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LcdAmber
import com.example.ui.theme.LcdBackground
import com.example.ui.theme.LcdBorder
import com.example.ui.theme.LcdTextBright
import com.example.ui.theme.LcdTextDim
import com.example.ui.theme.LedAmber
import com.example.ui.theme.LedBlue
import com.example.ui.theme.LedGreen
import com.example.ui.theme.LedRed
import com.example.ui.theme.SilkScreenMuted
import com.example.ui.theme.SilkScreenWhite
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.SteelHighlight

@Composable
fun StudioHeader(
    sceneName: String,
    usbStatus: UsbAudioStatus,
    recordingState: RecordingState,
    isFloatingActive: Boolean,
    onPrevScene: () -> Unit,
    onNextScene: () -> Unit,
    onToggleRec: () -> Unit,
    onOpenPresets: () -> Unit,
    onToggleFloat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .brushedSteelPanel(
                topHighlight = SteelHighlight,
                baseTop = Color(0xFF282E38),
                baseBottom = Color(0xFF14171D)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top hardware faceplate row: Brand Plate + REC + PRESETS + FLOAT
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Brushed aluminum mixLIVE badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF0C0E12))
                    .border(1.dp, Color(0xFF39414E), RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(LedBlue)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "mixLIVE",
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = SilkScreenWhite,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "PRO",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    color = LedAmber,
                    maxLines = 1
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // REC button (red illuminated)
                val recGlow by animateColorAsState(
                    targetValue = if (recordingState.isRecording) LedRed else Color(0xFF6B1822),
                    label = "rec_glow"
                )
                HeaderHardwareAction(
                    label = if (recordingState.isRecording) {
                        val m = recordingState.durationSeconds / 60
                        val s = recordingState.durationSeconds % 60
                        String.format("%02d:%02d", m, s)
                    } else "REC",
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.FiberManualRecord,
                            contentDescription = "Record Master Mix",
                            tint = if (recordingState.isRecording) Color.White else LedRed,
                            modifier = Modifier.size(10.dp)
                        )
                    },
                    bgColor = recGlow,
                    borderColor = if (recordingState.isRecording) Color(0xFFFF8A80) else Color(0xFF8C2532),
                    textColor = Color.White,
                    onClick = onToggleRec,
                    testTag = "rec_button"
                )

                // PRESETS button (green illuminated)
                HeaderHardwareAction(
                    label = "PRESETS",
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Manage Presets",
                            tint = Color(0xFF06160D),
                            modifier = Modifier.size(10.dp)
                        )
                    },
                    bgColor = Color(0xFF00C853),
                    borderColor = LedGreen,
                    textColor = Color(0xFF04140A),
                    onClick = onOpenPresets,
                    testTag = "presets_button"
                )

                // FLOAT button (blue/orange illuminated PiP / Overlay toggle)
                HeaderHardwareAction(
                    label = "FLOAT",
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.PictureInPictureAlt,
                            contentDescription = "Floating Window Mode",
                            tint = Color(0xFF060A10),
                            modifier = Modifier.size(10.dp)
                        )
                    },
                    bgColor = if (isFloatingActive) LedAmber else LedBlue,
                    borderColor = if (isFloatingActive) Color(0xFFFFD180) else Color(0xFF80D8FF),
                    textColor = Color(0xFF060A10),
                    onClick = onToggleFloat,
                    testTag = "float_button"
                )
            }
        }

        // Recessed Studio Backlit LCD Screen
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF04110B), LcdBackground, Color(0xFF05140E))
                    )
                )
                .border(1.5.dp, LcdBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag("scene_prev_button")
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0D281D))
                        .border(1.dp, LcdTextDim.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onPrevScene)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Scene",
                        tint = LcdTextBright,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = "CURRENT SCENE: $sceneName",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = LcdTextBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag("scene_next_button")
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0D281D))
                        .border(1.dp, LcdTextDim.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onNextScene)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Scene",
                        tint = LcdTextBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // LCD Bottom Telemetry Row: USB OTG Status + Recording/Engine Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (usbStatus.isUsbConnected) LedGreen else LcdAmber)
                    )
                    Text(
                        text = if (usbStatus.isUsbConnected) {
                            "USB OTG CONNECTED (${usbStatus.deviceName})"
                        } else {
                            "USB OTG: STANDBY • INTERNAL MIC"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = if (usbStatus.isUsbConnected) LcdTextBright else LcdAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (recordingState.isRecording) "● REC WAV" else "48kHz DSP",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    color = if (recordingState.isRecording) LedRed else LcdTextDim
                )
            }
        }
    }
}

@Composable
private fun HeaderHardwareAction(
    label: String,
    icon: @Composable () -> Unit,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .testTag(testTag)
            .defaultMinSize(minHeight = 32.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.verticalGradient(
                    listOf(bgColor, bgColor.copy(alpha = 0.72f))
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        icon()
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = textColor,
            maxLines = 1
        )
    }
}
