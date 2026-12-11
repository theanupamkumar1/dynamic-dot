package com.dynamicisland.app.ui.island

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.R
import com.dynamicisland.app.model.NavDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val NothingRed = Color(0xFFD71A21)
val NothingShellBorder = Color(0xFF242424)
val NothingDimDot = Color(0xFF2A2A2A)

@OptIn(ExperimentalTextApi::class)
val DotoFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.doto,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(650),
            FontVariation.Setting("ROND", 100f)
        )
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(750),
            FontVariation.Setting("ROND", 100f)
        )
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(850),
            FontVariation.Setting("ROND", 100f)
        )
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.Setting("ROND", 100f)
        )
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.Setting("ROND", 100f)
        )
    )
)

/**
 * Nothing OS Dotted Circular Progress Ring
 * Used for Charging, Timer, Hotspot, and Countdown features.
 */
@Composable
fun NothingDotRing(
    progress: Float, // 0f to 1f
    modifier: Modifier = Modifier,
    sizeDp: Dp = 56.dp,
    dotCount: Int = 26,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.20f),
    content: @Composable (() -> Unit)? = null
) {
    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 2f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = ((size.minDimension / 2f) - 4.dp.toPx()).coerceAtLeast(2f)
            val dotRadius = 1.65.dp.toPx()
            val effectiveDotCount = maxOf(
                dotCount,
                ((2.0 * PI * radius) / 4.2.dp.toPx()).roundToInt()
            ).coerceAtLeast(8)
            val activeIndex = (effectiveDotCount * progress.coerceIn(0f, 1f)).toInt()

            for (i in 0 until effectiveDotCount) {
                // Start from top (-90 degrees) and rotate clockwise
                val angle = Math.toRadians((i * (360.0 / effectiveDotCount)) - 90.0)
                val x = center.x + (radius * cos(angle)).toFloat()
                val y = center.y + (radius * sin(angle)).toFloat()
                val isActive = i <= activeIndex
                val color = if (isActive) activeColor else inactiveColor

                drawCircle(
                    color = color,
                    radius = if (isActive) dotRadius * 1.15f else dotRadius,
                    center = Offset(x, y)
                )
            }
        }

        content?.invoke()
    }
}

/**
 * Nothing OS Dotted Horizontal Scrubber Line
 * A track of dots where played dots are bright white,
 * the scrubber cursor is a clean vertical bar,
 * and remaining dots are dim gray.
 */
@Composable
fun NothingDotScrubber(
    currentMs: Long,
    durationMs: Long,
    onSeek: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val duration = durationMs.coerceAtLeast(1L)
    val current = currentMs.coerceIn(0L, duration)
    val progress = (current.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp)
            .pointerInput(duration) {
                if (onSeek != null) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((frac * duration).toLong())
                    }
                }
            }
            .pointerInput(duration) {
                if (onSeek != null) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((frac * duration).toLong())
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalW = size.width
            val centerY = size.height / 2f
            if (totalW <= 2f || size.height <= 2f) return@Canvas
            val dotSpacing = 7.dp.toPx().coerceAtLeast(4f)
            val dotCount = (totalW / dotSpacing).toInt().coerceIn(10, 80)
            val dotRadius = 1.6.dp.toPx()
            val activeIndex = (dotCount * progress).toInt()

            for (i in 0 until dotCount) {
                val x = (i * dotSpacing) + (dotSpacing / 2f)
                val isActive = i < activeIndex
                drawCircle(
                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.22f),
                    radius = dotRadius,
                    center = Offset(x, centerY)
                )
            }

            // Scrubber Cursor Bar (|)
            val cursorX = (totalW * progress).coerceIn(4f, totalW - 4f)
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cursorX - 1.5.dp.toPx(), centerY - 5.dp.toPx()),
                size = Size(3.dp.toPx(), 10.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )
        }
    }
}

/**
 * Nothing OS Earbuds Battery Indicator Pill
 * (e.g. "L 90%" with green level bar)
 */
@Composable
fun NothingBatteryPill(
    label: String, // e.g. "L 90%"
    percent: Int,
    modifier: Modifier = Modifier
) {
    val nothingGreen = Color(0xFF00D26A)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            letterSpacing = (-0.2).sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        // Rounded Mini Level Bar
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(nothingGreen)
            )
        }
    }
}

/**
 * Nothing Ear (2) Iconic Graphic
 * Left earbud: white accent dot.
 * Right earbud: Nothing Red accent dot.
 */
@Composable
fun NothingEarGraphic(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 48.dp
) {
    val nothingRed = Color(0xFFD71921)

    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val stemW = w * 0.16f
        val stemH = h * 0.58f

        // Left Earbud (White indicator)
        val leftX = w * 0.28f
        val leftY = h * 0.20f
        // Bud head
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = w * 0.16f,
            center = Offset(leftX, leftY)
        )
        // Transparent stem
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(leftX - stemW / 2f, leftY + w * 0.08f),
            size = Size(stemW, stemH),
            cornerRadius = CornerRadius(stemW / 2f, stemW / 2f),
            style = Stroke(width = 1.5.dp.toPx())
        )
        // White dot on left stem
        drawCircle(
            color = Color.White,
            radius = stemW * 0.35f,
            center = Offset(leftX, leftY + stemH * 0.55f)
        )

        // Right Earbud (Red indicator)
        val rightX = w * 0.72f
        val rightY = h * 0.20f
        // Bud head
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = w * 0.16f,
            center = Offset(rightX, rightY)
        )
        // Transparent stem
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(rightX - stemW / 2f, rightY + w * 0.08f),
            size = Size(stemW, stemH),
            cornerRadius = CornerRadius(stemW / 2f, stemW / 2f),
            style = Stroke(width = 1.5.dp.toPx())
        )
        // Nothing Red dot on right stem
        drawCircle(
            color = nothingRed,
            radius = stemW * 0.35f,
            center = Offset(rightX, rightY + stemH * 0.55f)
        )
    }
}

/**
 * Concentric Dotted Antenna Waves for Hotspot Feature
 */
@Composable
fun NothingHotspotWaves(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 56.dp
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radii = listOf(size.width * 0.22f, size.width * 0.36f, size.width * 0.48f)

        radii.forEachIndexed { ringIdx, r ->
            val count = 8 + (ringIdx * 6)
            for (i in 0 until count) {
                val angle = Math.toRadians((i * (360.0 / count)))
                val x = center.x + (r * cos(angle)).toFloat()
                val y = center.y + (r * sin(angle)).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.3f + (ringIdx * 0.25f)),
                    radius = 1.6.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}

/**
 * Nothing OS Spinning Vinyl Dot-Matrix Record + Mechanical Tonearm
 */
@Composable
fun NothingVinylMatrixDisc(
    isPlaying: Boolean,
    sizeDp: Dp = 74.dp,
    showTonearm: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isSmall = sizeDp <= 34.dp
    var spinDegrees by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dtSec = (frameNs - lastNs) / 1_000_000_000f
                    spinDegrees = (spinDegrees + (360f / 7f) * dtSec) % 360f
                }
                lastNs = frameNs
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 18f else -6f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "tonearm_angle"
    )

    Box(modifier = modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (dim / 2f) - 1.dp.toPx()

            drawCircle(color = Color(0xFF070707), radius = radius, center = center)
            drawCircle(color = Color(0xFF222222), radius = radius, center = center, style = Stroke(1.dp.toPx()))

            val rings = if (isSmall) listOf(0.22f, 0.39f) else listOf(0.19f, 0.30f, 0.41f, 0.48f)
            val spinRad = spinDegrees * (PI.toFloat() / 180f)
            rings.forEachIndexed { rIdx, rFrac ->
                val ringRadius = dim * rFrac
                val count = if (isSmall) 8 + rIdx * 4 else 12 + rIdx * 8
                for (i in 0 until count) {
                    val angle = ((i.toFloat() / count.toFloat()) * (2f * PI.toFloat())) + spinRad
                    val x = center.x + cos(angle) * ringRadius
                    val y = center.y + sin(angle) * ringRadius
                    val highlight = (i + rIdx) % 5 == 0
                    drawCircle(
                        color = if (highlight) Color.White else Color(0xFF6A6A6A),
                        radius = (if (isSmall) 0.9.dp else 1.25.dp).toPx(),
                        center = Offset(x, y)
                    )
                }
            }

            // Red vinyl center label + spindle hole
            drawCircle(
                color = NothingRed,
                radius = (if (isSmall) 3.2.dp else 7.5.dp).toPx(),
                center = center
            )
            drawCircle(
                color = Color.Black,
                radius = (if (isSmall) 1.1.dp else 2.2.dp).toPx(),
                center = center
            )

            // Mechanical Tonearm (Expanded Only)
            if (showTonearm && !isSmall) {
                val pivot = Offset(size.width - 6.dp.toPx(), 8.dp.toPx())
                drawCircle(color = Color(0xFF2A2A2A), radius = 3.5.dp.toPx(), center = pivot)
                drawCircle(color = Color(0xFF777777), radius = 3.5.dp.toPx(), center = pivot, style = Stroke(1.dp.toPx()))

                val rad = (tonearmAngle - 90f + 90f) * (PI.toFloat() / 180f)
                val armLen = dim - 30.dp.toPx()
                val tipX = pivot.x - sin(rad) * armLen - 3.dp.toPx()
                val tipY = pivot.y + cos(rad) * armLen
                drawLine(
                    color = Color(0xFFD4D4D8),
                    start = pivot,
                    end = Offset(tipX, tipY),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawCircle(
                    color = NothingRed,
                    radius = 2.6.dp.toPx(),
                    center = Offset(tipX, tipY)
                )
            }
        }
    }
}

/**
 * Nothing OS 5-Column Dot-Wave Equalizer with Nothing Red center peak dot
 */
@Composable
fun NothingDotWaveEqualizer(
    isPlaying: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val heights = if (compact) listOf(2, 3, 4, 3, 2) else listOf(2, 4, 5, 4, 3)
    val phases = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "nothing_dot_eq")
        val durations = listOf(720, 520, 840, 620, 780)
        val delays = listOf(0, 120, 240, 80, 180)
        durations.indices.map { idx ->
            val v by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durations[idx], delayMillis = delays[idx], easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "neq_$idx"
            )
            v
        }
    } else {
        listOf(0.45f, 0.45f, 0.45f, 0.45f, 0.45f)
    }

    val colSpacing = 3.dp
    val dotSize = if (compact) 2.5.dp else 3.dp
    val maxDots = heights.maxOrNull() ?: 4
    val boxHeight = if (compact) 18.dp else 24.dp
    val boxWidth = (dotSize * 5) + (colSpacing * 4)

    Canvas(modifier = modifier.size(width = boxWidth, height = boxHeight)) {
        val dotR = dotSize.toPx() / 2f
        val gapX = colSpacing.toPx()
        val gapY = (if (compact) 2.dp else 2.2.dp).toPx()
        val colStep = (dotR * 2f) + gapX
        val rowStep = (dotR * 2f) + gapY
        val centerY = size.height / 2f

        heights.forEachIndexed { colIdx, colDots ->
            val factor = phases[colIdx]
            val activeCount = if (isPlaying) {
                (colDots * factor).roundToInt().coerceIn(1, colDots)
            } else {
                colDots.coerceAtMost(maxDots)
            }
            val totalColH = (activeCount * dotR * 2f) + ((activeCount - 1) * gapY)
            val startY = centerY - (totalColH / 2f) + dotR
            val x = (colIdx * colStep) + dotR

            for (d in 0 until activeCount) {
                val isCenterRed = colIdx == 2 && d == activeCount / 2
                drawCircle(
                    color = (if (isCenterRed) NothingRed else Color.White).copy(
                        alpha = if (isPlaying) (0.55f + 0.45f * factor) else 0.40f
                    ),
                    radius = dotR,
                    center = Offset(x, startY + d * rowStep)
                )
            }
        }
    }
}

/**
 * Horizontal Dotted Matrix Bar shared across Charging, Timer, Nearby Share, and Delivery/Ride
 */
@Composable
fun NothingDotMatrixBar(
    fraction: Float,
    dotCount: Int = 24,
    filledColor: Color = Color.White,
    leadColor: Color = NothingRed,
    blinkLead: Boolean = false,
    onSeekFraction: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val leadAlpha = if (blinkLead) {
        val tr = rememberInfiniteTransition(label = "lead_dot_blink")
        val a by tr.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(550, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "lead_alpha"
        )
        a
    } else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .then(
                if (onSeekFraction != null) {
                    Modifier.pointerInput(dotCount) {
                        detectTapGestures { offset ->
                            onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            if (w <= 4f || dotCount <= 1) return@Canvas
            val effectiveDotCount = maxOf(dotCount, (w / 4.4.dp.toPx()).roundToInt()).coerceAtLeast(2)
            val activeCount = (clamped * effectiveDotCount).roundToInt().coerceIn(0, effectiveDotCount)
            val step = w / effectiveDotCount.toFloat()
            val cy = size.height / 2f
            val baseR = 1.4.dp.toPx()

            for (i in 0 until effectiveDotCount) {
                val cx = (i * step) + (step / 2f)
                val isHead = activeCount > 0 && i == activeCount - 1
                val isFilled = i < activeCount
                val color = when {
                    isHead -> leadColor.copy(alpha = leadAlpha)
                    isFilled -> filledColor
                    else -> NothingDimDot
                }
                val r = if (isHead) 2.0.dp.toPx() else if (isFilled) 1.55.dp.toPx() else baseR
                drawCircle(color = color, radius = r, center = Offset(cx, cy))
            }
        }
    }
}

/**
 * Nothing OS Solid Red Media Seek Bar with White Circular Notch
 */
@Composable
fun NothingSolidSeekBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = NothingRed,
    trackColor: Color = Color(0xFF424242),
    thumbColor: Color = Color.White,
    onSeekFraction: ((Float) -> Unit)? = null
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp)
            .then(
                if (onSeekFraction != null) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                onSeekFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            if (w <= 4f) return@Canvas
            val cy = size.height / 2f
            val trackH = 5.dp.toPx()
            val thumbR = 5.5.dp.toPx()
            val usableW = (w - thumbR * 2f).coerceAtLeast(1f)
            val thumbX = thumbR + (usableW * clamped)
            val corner = CornerRadius(trackH / 2f, trackH / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(w, trackH),
                cornerRadius = corner
            )
            if (thumbX > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(thumbX.coerceAtMost(w), trackH),
                    cornerRadius = corner
                )
            }
            drawCircle(
                color = thumbColor,
                radius = thumbR,
                center = Offset(thumbX, cy)
            )
        }
    }
}

/**
 * Circular Dot-Matrix Avatar used for Incoming/Ongoing Call in Nothing OS Theme
 */
@Composable
fun NothingDotMatrixAvatar(
    sizeDp: Dp = 44.dp,
    accentColor: Color = NothingRed,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val grid = 9
        val step = w / grid
        val cx = w / 2f
        val cy = h / 2f
        val maxR = w * 0.44f
        for (gx in 0 until grid) {
            for (gy in 0 until grid) {
                val x = (gx + 0.5f) * step
                val y = (gy + 0.5f) * step
                val dx = x - cx
                val dy = y - cy
                val dist = kotlin.math.hypot(dx, dy)
                if (dist <= maxR) {
                    val isCenterAccent = dist < maxR * 0.25f
                    drawCircle(
                        color = if (isCenterAccent) accentColor else Color.White.copy(alpha = if (dist < maxR * 0.72f) 0.9f else 0.45f),
                        radius = step * 0.28f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

/**
 * Vertical Glyph LED Pulse Bars (used in Ringer Silent / Sound Alert)
 */
@Composable
fun NothingGlyphWaveBars(
    highlightColor: Color = NothingRed,
    isPulsing: Boolean = true,
    heightDp: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val heights = listOf(0.45f, 0.78f, 1.0f, 0.68f, 0.88f, 0.50f, 0.72f)
    val tr = rememberInfiniteTransition(label = "glyph_wave")
    val animAlphas = heights.indices.map { i ->
        if (isPulsing) {
            val a by tr.animateFloat(
                initialValue = 0.28f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(800, delayMillis = i * 110, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "gw_$i"
            )
            a
        } else 0.75f
    }

    val barW = 4.5.dp
    val gap = 5.dp
    val totalW = (barW * heights.size) + (gap * (heights.size - 1))

    Canvas(modifier = modifier.size(width = totalW, height = heightDp)) {
        val bw = barW.toPx()
        val g = gap.toPx()
        heights.forEachIndexed { idx, frac ->
            val bh = size.height * frac * (0.72f + 0.28f * animAlphas[idx])
            val x = idx * (bw + g)
            val y = (size.height - bh) / 2f
            drawRoundRect(
                color = (if (idx == 2) highlightColor else Color.White).copy(alpha = animAlphas[idx]),
                topLeft = Offset(x, y),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f)
            )
        }
    }
}

/**
 * Live Direction-Aware Dotted Map Grid with travelling pulse radar & glowing vehicle position
 */
@Composable
fun NothingMapDotGrid(
    direction: NavDirection = NavDirection.STRAIGHT,
    distanceText: String = "",
    progressFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    // Infer proximity toward maneuver when progressPercent isn't provided by Maps notification
    val inferredApproach = remember(distanceText, progressFraction) {
        if (progressFraction != null) {
            progressFraction.coerceIn(0.10f, 0.94f)
        } else {
            val num = Regex("""(\d+(?:[.,]\d+)?)""").find(distanceText)?.value?.replace(',', '.')?.toFloatOrNull()
            val isKm = distanceText.contains("km", ignoreCase = true) || distanceText.contains("mi", ignoreCase = true)
            when {
                num == null -> 0.45f
                isKm -> (0.35f - (num * 0.05f)).coerceIn(0.16f, 0.40f)
                num <= 60f -> 0.80f
                num <= 200f -> 0.62f
                num <= 500f -> 0.48f
                else -> 0.34f
            }
        }
    }

    val liveTransition = rememberInfiniteTransition(label = "nothing_nav_live_map")
    val pulsePhase by liveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nav_pulse"
    )
    val haloScale by liveTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nav_marker_halo"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0A0A))
            .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 7.dp)) {
            val cols = 26
            val rows = 7
            val stepX = size.width / (cols - 1).coerceAtLeast(1)
            val stepY = size.height / (rows - 1).coerceAtLeast(1)

            // Build route geometry matching the real maneuver direction
            val routePoints = when (direction) {
                NavDirection.TURN_RIGHT, NavDirection.TURN_SLIGHT_RIGHT -> buildList {
                    for (c in 1..12) add(c to 5)
                    for (r in 5 downTo 1) add(12 to r)
                    for (c in 13..24) add(c to 1)
                }
                NavDirection.TURN_LEFT, NavDirection.TURN_SLIGHT_LEFT -> buildList {
                    for (c in 1..12) add(c to 1)
                    for (r in 1..5) add(12 to r)
                    for (c in 13..24) add(c to 5)
                }
                NavDirection.U_TURN -> buildList {
                    for (c in 2..16) add(c to 1)
                    for (r in 2..5) add(16 to r)
                    for (c in 15 downTo 2) add(c to 5)
                }
                NavDirection.ROUNDABOUT -> buildList {
                    for (c in 1..8) add(c to 3)
                    add(9 to 2); add(11 to 1); add(13 to 2)
                    add(14 to 3); add(13 to 4); add(11 to 5); add(9 to 4)
                    for (c in 15..24) add(c to 3)
                }
                NavDirection.DESTINATION -> buildList {
                    for (c in 1..22) add(c to 3)
                }
                NavDirection.STRAIGHT -> buildList {
                    for (c in 1..24) add(c to 3)
                }
            }.distinct()

            val routeIndexMap = HashMap<Pair<Int, Int>, Int>(routePoints.size)
            routePoints.forEachIndexed { idx, pt -> routeIndexMap[pt] = idx }

            val baseIdx = (inferredApproach * (routePoints.size - 1)).roundToInt().coerceIn(0, routePoints.lastIndex)
            val markerCoord = routePoints[baseIdx]
            // Travelling forward radar pulse moving ahead of vehicle along route
            val aheadSpan = (routePoints.size - 1 - baseIdx).coerceAtLeast(1)
            val pulseIdx = (baseIdx + (pulsePhase * aheadSpan).roundToInt()).coerceAtMost(routePoints.lastIndex)

            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    val coord = c to r
                    val x = c * stepX
                    val y = r * stepY
                    val routeIdx = routeIndexMap[coord]
                    when {
                        coord == markerCoord -> {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.24f),
                                radius = (4.8f * haloScale).dp.toPx(),
                                center = Offset(x, y)
                            )
                            drawCircle(color = Color.White, radius = 3.1.dp.toPx(), center = Offset(x, y))
                        }
                        routeIdx != null -> {
                            val isPulseHead = routeIdx == pulseIdx || routeIdx == (pulseIdx - 1)
                            val dotColor = when {
                                direction == NavDirection.DESTINATION && routeIdx >= routePoints.lastIndex - 1 -> NothingRed
                                routeIdx < baseIdx -> Color.White.copy(alpha = 0.72f)
                                isPulseHead -> Color.White
                                else -> NothingRed
                            }
                            val dotRad = if (isPulseHead) 2.1.dp.toPx() else 1.55.dp.toPx()
                            drawCircle(color = dotColor, radius = dotRad, center = Offset(x, y))
                        }
                        else -> {
                            drawCircle(color = Color(0xFF222222), radius = 1.05.dp.toPx(), center = Offset(x, y))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Circular 16-Dot Meter for Earbuds L / R / CASE
 */
@Composable
fun NothingEarbudDotRing(
    value: Int,
    label: String,
    accent: Boolean = false,
    sizeDp: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val totalDots = 24
    val activeDots = ((value.coerceIn(0, 100) / 100f) * totalDots).roundToInt()

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(sizeDp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = (size.minDimension / 2f) - 3.dp.toPx()
                for (i in 0 until totalDots) {
                    val ang = ((i.toFloat() / totalDots) * 2f * PI.toFloat()) - (PI.toFloat() / 2f)
                    val x = c.x + cos(ang) * r
                    val y = c.y + sin(ang) * r
                    val filled = i < activeDots
                    drawCircle(
                        color = when {
                            filled && accent -> Color.White
                            filled -> Color.White
                            else -> Color(0xFF3F3F46)
                        },
                        radius = (if (filled) 1.65.dp else 1.25.dp).toPx(),
                        center = Offset(x, y)
                    )
                }
            }
            Text(
                text = "$value",
                color = if (accent) NothingRed else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color(0xFFA1A1AA),
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.2.sp
        )
    }
}
