package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.ChassisLight
import com.example.ui.theme.ChassisMid
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LedOff
import com.example.ui.theme.SilkScreenMuted
import com.example.ui.theme.SilkScreenWhite
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.SteelShadow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val LocalControlFeedback = staticCompositionLocalOf<(String) -> Unit> { {} }

fun Modifier.brushedSteelPanel(
    topHighlight: Color = SteelHighlight,
    baseTop: Color = ChassisLight,
    baseBottom: Color = ChassisDark
): Modifier = this.drawBehind {
    drawRect(
        brush = Brush.verticalGradient(listOf(baseTop, ChassisMid, baseBottom))
    )
    // Micro-brushed horizontal metallic grain lines
    val step = 3.dp.toPx()
    var y = 0f
    var idx = 0
    while (y < size.height) {
        val alpha = if (idx % 2 == 0) 0.035f else 0.015f
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f
        )
        y += step
        idx++
    }
    drawLine(
        color = topHighlight.copy(alpha = 0.6f),
        start = Offset(0f, 0.5f),
        end = Offset(size.width, 0.5f),
        strokeWidth = 1.5f
    )
    drawLine(
        color = SteelShadow,
        start = Offset(0f, size.height - 0.5f),
        end = Offset(size.width, size.height - 0.5f),
        strokeWidth = 2f
    )
}

@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    capColor: Color,
    valueFormatter: (Float) -> String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    knobSize: Dp = 36.dp,
    glowRing: Boolean = false,
    indicatorLit: Boolean? = null,
    indicatorColor: Color = capColor,
    compactText: Boolean = false,
    testTag: String = ""
) {
    val norm = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestFormatter by rememberUpdatedState(valueFormatter)
    val reportFeedback by rememberUpdatedState(LocalControlFeedback.current)
    var isDragging by remember { mutableStateOf(false) }

    val labelSp = if (compactText) 6.sp else 6.8.sp
    val valueSp = if (compactText) 6.sp else 6.8.sp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .pointerInput(range.start, range.endInclusive, defaultValue, label) {
                var lastTapMs = 0L
                val touchSlopPx = 4.dp.toPx()
                val dragSpanPx = 96.dp.toPx().coerceAtLeast(1f)
                val span = range.endInclusive - range.start
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var currentVal = latestValue
                    var movedDist = 0f
                    var totalDx = 0f
                    var totalDy = 0f
                    var lockedAxis = 0 // 0 = unlocked, 1 = vertical (-dy), 2 = horizontal (+dx)
                    isDragging = true
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (movedDist < touchSlopPx) {
                                    val now = SystemClock.uptimeMillis()
                                    if (now - lastTapMs < 320L) {
                                        latestOnChange(defaultValue)
                                        reportFeedback("$label: ${latestFormatter(defaultValue)}")
                                        lastTapMs = 0L
                                    } else {
                                        lastTapMs = now
                                        reportFeedback("$label: ${latestFormatter(currentVal)}")
                                    }
                                }
                                break
                            }
                            val deltaOffset = change.positionChange()
                            movedDist += deltaOffset.getDistance()
                            totalDx += abs(deltaOffset.x)
                            totalDy += abs(deltaOffset.y)
                            if (lockedAxis == 0 && movedDist >= touchSlopPx) {
                                lockedAxis = if (totalDx > totalDy * 1.5f) 2 else 1
                            }
                            val activeDelta = if (lockedAxis == 2) deltaOffset.x else -deltaOffset.y
                            if (activeDelta != 0f) {
                                change.consume()
                                val rawDelta = activeDelta / dragSpanPx
                                currentVal = (currentVal + rawDelta * span).coerceIn(range.start, range.endInclusive)
                                latestOnChange(currentVal)
                                reportFeedback("$label: ${latestFormatter(currentVal)}")
                            } else if (deltaOffset.x != 0f || deltaOffset.y != 0f) {
                                change.consume()
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                }
            }
            .padding(vertical = if (compactText) 0.5.dp else 1.5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (indicatorLit != null) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(if (indicatorLit) indicatorColor else LedOff)
                        .border(0.5.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
                )
            }
            Text(
                text = label,
                fontFamily = SpaceGroteskFamily,
                fontWeight = FontWeight.Bold,
                fontSize = labelSp,
                color = if (isDragging) capColor else SilkScreenMuted,
                letterSpacing = 0.1.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
        Spacer(Modifier.height(if (compactText) 0.5.dp else 1.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(knobSize + 5.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = (knobSize.toPx() / 2f)
                val ringRadius = outerRadius + 3.dp.toPx()

                // Scale tick dots around 270 deg sweep (-225 deg to +45 deg)
                val tickCount = 9
                for (i in 0 until tickCount) {
                    val t = i / (tickCount - 1f)
                    val angleDeg = 135f + t * 270f
                    val rad = (angleDeg * PI / 180.0).toFloat()
                    val pStart = Offset(
                        center.x + cos(rad) * (ringRadius - 1.dp.toPx()),
                        center.y + sin(rad) * (ringRadius - 1.dp.toPx())
                    )
                    val pEnd = Offset(
                        center.x + cos(rad) * (ringRadius + 1.5.dp.toPx()),
                        center.y + sin(rad) * (ringRadius + 1.5.dp.toPx())
                    )
                    val lit = t <= norm + 0.02f
                    drawLine(
                        color = if (lit) capColor.copy(alpha = 0.9f) else Color(0xFF333944),
                        start = pStart,
                        end = pEnd,
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Active LED arc if glowing FX/SC knob OR actively dragging
                if ((glowRing || isDragging) && norm > 0.01f) {
                    drawArc(
                        color = capColor.copy(alpha = if (isDragging) 0.85f else 0.48f),
                        startAngle = 135f,
                        sweepAngle = 270f * norm,
                        useCenter = false,
                        topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                        size = Size(ringRadius * 2f, ringRadius * 2f),
                        style = Stroke(width = if (isDragging) 3.4.dp.toPx() else 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // 3D Drop shadow beneath knob skirt
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent),
                        center = Offset(center.x + 1.5.dp.toPx(), center.y + 3.dp.toPx()),
                        radius = outerRadius + 3.dp.toPx()
                    ),
                    radius = outerRadius + 3.dp.toPx(),
                    center = Offset(center.x + 1.5.dp.toPx(), center.y + 3.dp.toPx())
                )

                // Machined gunmetal knurled skirt
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF4F5765), Color(0xFF1D2128), Color(0xFF0A0C0F)),
                        start = Offset(center.x - outerRadius, center.y - outerRadius),
                        end = Offset(center.x + outerRadius, center.y + outerRadius)
                    ),
                    radius = outerRadius,
                    center = center
                )

                // Subtle rim highlight
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = outerRadius - 0.8.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Colored anodized top cap
                val capRadius = outerRadius * 0.72f
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            capColor.copy(alpha = 0.95f),
                            capColor.copy(alpha = 0.65f),
                            Color(0xFF14161A)
                        ),
                        start = Offset(center.x - capRadius, center.y - capRadius),
                        end = Offset(center.x + capRadius, center.y + capRadius)
                    ),
                    radius = capRadius,
                    center = center
                )

                // Indicator pointer line
                val pointerAngle = (135f + norm * 270f) * PI / 180.0
                val pInner = Offset(
                    center.x + cos(pointerAngle).toFloat() * (capRadius * 0.22f),
                    center.y + sin(pointerAngle).toFloat() * (capRadius * 0.22f)
                )
                val pOuter = Offset(
                    center.x + cos(pointerAngle).toFloat() * (outerRadius * 0.88f),
                    center.y + sin(pointerAngle).toFloat() * (outerRadius * 0.88f)
                )
                drawLine(
                    color = Color.White,
                    start = pInner,
                    end = pOuter,
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(
            text = valueFormatter(value),
            fontFamily = JetBrainsMonoFamily,
            fontSize = valueSp,
            color = SilkScreenWhite.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun VerticalFader(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = SilkScreenWhite,
    feedbackLabel: String = "FADER",
    testTag: String = ""
) {
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val reportFeedback by rememberUpdatedState(LocalControlFeedback.current)
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minWidth = 34.dp)
            .fillMaxHeight()
            .pointerInput(feedbackLabel) {
                var lastTapMs = 0L
                val touchSlopPx = 4.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var currentVal = latestValue
                    var movedDist = 0f
                    val trackPad = 10.dp.toPx()
                    val usableH = (size.height - trackPad * 2f).coerceAtLeast(1f)
                    isDragging = true
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (movedDist < touchSlopPx) {
                                    val now = SystemClock.uptimeMillis()
                                    if (now - lastTapMs < 320L) {
                                        latestOnChange(0.78f)
                                        reportFeedback("$feedbackLabel: 0.0 dB")
                                        lastTapMs = 0L
                                    } else {
                                        lastTapMs = now
                                        val rel = 1f - ((change.position.y - trackPad) / usableH).coerceIn(0f, 1f)
                                        latestOnChange(rel)
                                        reportFeedback("$feedbackLabel: ${(rel * 100).roundToInt()}%")
                                    }
                                }
                                break
                            }
                            val dy = change.positionChange().y
                            movedDist += abs(dy)
                            if (dy != 0f) {
                                change.consume()
                                currentVal = (currentVal - dy / usableH).coerceIn(0f, 1f)
                                latestOnChange(currentVal)
                                reportFeedback("$feedbackLabel: ${(currentVal * 100).roundToInt()}%")
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val trackTop = 11.dp.toPx()
            val trackBottom = size.height - 11.dp.toPx()
            val trackHeight = (trackBottom - trackTop).coerceAtLeast(1f)

            // Precision dB scale markings along sides
            val marks = listOf(0f, 0.22f, 0.42f, 0.62f, 0.78f, 0.90f, 1.0f)
            marks.forEach { m ->
                val y = trackBottom - m * trackHeight
                val isUnity = m == 0.78f
                val tickLen = if (isUnity) 11.dp.toPx() else 7.dp.toPx()
                val tickColor = if (isUnity) accentColor.copy(alpha = 0.85f) else Color(0xFF47505E)
                drawLine(
                    color = tickColor,
                    start = Offset(centerX - tickLen - 3.dp.toPx(), y),
                    end = Offset(centerX - 4.dp.toPx(), y),
                    strokeWidth = if (isUnity) 1.5.dp.toPx() else 1.dp.toPx()
                )
                drawLine(
                    color = tickColor,
                    start = Offset(centerX + 4.dp.toPx(), y),
                    end = Offset(centerX + tickLen + 3.dp.toPx(), y),
                    strokeWidth = if (isUnity) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            // Recessed dark fader slot
            drawRoundRect(
                color = Color(0xFF050608),
                topLeft = Offset(centerX - 2.5.dp.toPx(), trackTop),
                size = Size(5.dp.toPx(), trackHeight),
                cornerRadius = CornerRadius(2.5.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF2B313C),
                topLeft = Offset(centerX - 2.5.dp.toPx(), trackTop),
                size = Size(5.dp.toPx(), trackHeight),
                cornerRadius = CornerRadius(2.5.dp.toPx()),
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Fader Cap geometry (3D concave machined metallic slider)
            val capY = trackBottom - value.coerceIn(0f, 1f) * trackHeight
            val capW = 24.dp.toPx()
            val capH = 22.dp.toPx()
            val capLeft = centerX - capW / 2f
            val capTop = capY - capH / 2f

            // Cap shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.75f),
                topLeft = Offset(capLeft + 1.dp.toPx(), capTop + 3.dp.toPx()),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx())
            )

            // Cap machined body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF7B8596),
                        Color(0xFF3E4552),
                        Color(0xFF1E222A),
                        Color(0xFF4C5564)
                    ),
                    startY = capTop,
                    endY = capTop + capH
                ),
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx())
            )

            // Cap outer metallic bevel
            drawRoundRect(
                color = if (isDragging) accentColor else Color.White.copy(alpha = 0.28f),
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = if (isDragging) 1.5.dp.toPx() else 1.dp.toPx())
            )

            // Center hairline groove
            drawLine(
                color = accentColor,
                start = Offset(capLeft + 3.dp.toPx(), capY),
                end = Offset(capLeft + capW - 3.dp.toPx(), capY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun LedVuMeter(
    level: Float,
    modifier: Modifier = Modifier,
    segments: Int = 16,
    barWidth: Dp = 7.dp
) {
    Canvas(
        modifier = modifier
            .width(barWidth)
            .fillMaxHeight()
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF07090C))
            .padding(1.dp)
    ) {
        val gap = 1.5.dp.toPx()
        val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(1f)
        val activeSegments = (level.coerceIn(0f, 1f) * segments).roundToInt()

        for (i in 0 until segments) {
            val y = size.height - ((i + 1) * segH + i * gap)
            val normPos = (i + 1f) / segments
            val baseColor = when {
                normPos > 0.85f -> Color(0xFFFF1744)
                normPos > 0.65f -> Color(0xFFFFD600)
                else -> Color(0xFF00E676)
            }
            val isLit = i < activeSegments
            drawRoundRect(
                color = if (isLit) baseColor else baseColor.copy(alpha = 0.14f),
                topLeft = Offset(0f, y),
                size = Size(size.width, segH),
                cornerRadius = CornerRadius(1.dp.toPx())
            )
        }
    }
}

@Composable
fun LedDot(
    isOn: Boolean,
    onColor: Color,
    label: String? = null,
    size: Dp = 7.dp
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (isOn) onColor else LedOff
                )
                .border(0.7.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
        )
        if (label != null) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp,
                color = if (isOn) onColor else SilkScreenMuted
            )
        }
    }
}

@Composable
fun HardwareLedButton(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    fontSizeSp: Float = 8.5f,
    testTag: String = ""
) {
    val reportFeedback by rememberUpdatedState(LocalControlFeedback.current)
    val bgBrush = if (active) {
        Brush.verticalGradient(
            listOf(activeColor.copy(alpha = 0.92f), activeColor.copy(alpha = 0.62f))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFF2D333E), Color(0xFF1A1E25))
        )
    }
    val borderCol = if (active) activeColor.copy(alpha = 0.95f) else Color(0xFF3B4352)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minHeight = height)
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(bgBrush)
            .border(1.dp, borderCol, RoundedCornerShape(4.dp))
            .clickable {
                onClick()
                reportFeedback("$label: ${if (!active) "ON" else "OFF"}")
            }
            .padding(horizontal = 3.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSizeSp.sp,
            color = if (active) Color(0xFF06080A) else SilkScreenWhite.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DirectMonitorToggleSwitch(
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .testTag("direct_monitor_switch")
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF111419))
            .border(1.dp, if (enabled) Color(0xFF00E676).copy(alpha = 0.6f) else Color(0xFF333B48), RoundedCornerShape(5.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = if (compact) 2.5.dp else 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "D.MON",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 6.2.sp else 7.sp,
                color = SilkScreenMuted
            )
            Text(
                text = if (enabled) "ON" else "OFF",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 6.2.sp else 7.sp,
                color = if (enabled) Color(0xFF00E676) else SilkScreenMuted
            )
        }
        Spacer(Modifier.height(if (compact) 2.dp else 3.dp))
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(if (compact) 14.dp else 16.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (enabled) Color(0xFF103625) else Color(0xFF0A0C0F))
                .border(1.dp, if (enabled) Color(0xFF00E676) else Color(0xFF3C4452), RoundedCornerShape(9.dp))
                .padding(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(if (enabled) 16.dp.roundToPx() else 0, 0) }
                    .size(if (compact) 10.dp else 12.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (enabled) listOf(Color(0xFF69F0AE), Color(0xFF00C853))
                            else listOf(Color(0xFF90A4AE), Color(0xFF455A64))
                        )
                    )
            )
        }
    }
}

@Composable
fun MiniSevenBandEqButton(
    eqBands: List<Float>,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    testTag: String = ""
) {
    val bandColors = listOf(
        Color(0xFFE53935),
        Color(0xFFFFAB00),
        Color(0xFFFDD835),
        Color(0xFF43A047),
        Color(0xFF00ACC1),
        Color(0xFF1E88E5),
        Color(0xFFAB47BC)
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compact) 32.dp else 40.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0B0E13), Color(0xFF121720)))
            )
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = if (compact) 2.dp else 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "7-EQ",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 6.5.sp,
                color = accentColor
            )
            Text(
                text = "EDIT",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 5.5.sp,
                color = SilkScreenMuted
            )
        }
        Spacer(Modifier.height(1.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 18.dp else 23.dp)
        ) {
            val midY = size.height / 2f
            drawLine(
                color = Color(0xFF2B323D),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx()
            )
            val count = 7
            val slotW = size.width / count
            val barW = (slotW * 0.58f).coerceAtLeast(2.dp.toPx())
            for (i in 0 until count) {
                val db = eqBands.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
                val cx = slotW * i + slotW * 0.5f
                val left = cx - barW * 0.5f
                val norm = db / 12f
                val barTop: Float
                val barH: Float
                if (norm >= 0f) {
                    val h = (norm * (midY - 2.dp.toPx())).coerceAtLeast(2.dp.toPx())
                    barTop = midY - h
                    barH = h
                } else {
                    val h = (-norm * (midY - 2.dp.toPx())).coerceAtLeast(2.dp.toPx())
                    barTop = midY
                    barH = h
                }
                // Dim recessed slot
                drawRoundRect(
                    color = Color(0xFF1A2029),
                    topLeft = Offset(left, 1.dp.toPx()),
                    size = Size(barW, size.height - 2.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )
                // Active glowing EQ band bar
                drawRoundRect(
                    color = bandColors[i],
                    topLeft = Offset(left, barTop),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )
            }
        }
    }
}
