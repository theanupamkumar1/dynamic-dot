package com.dynamicisland.app.ui.island

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynamicisland.app.model.IslandTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AudioVisualizerView(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 4,
    width: Dp = 18.dp,
    height: Dp = 16.dp,
    barColor: Color = Color(0xFF30D158), // Apple green
    theme: IslandTheme = IslandTheme.REGULAR
) {
    val heights = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "audio_bars")

        val anim1 by infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar1"
        )

        val anim2 by infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.30f,
            animationSpec = infiniteRepeatable(
                animation = tween(380, delayMillis = 100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar2"
        )

        val anim3 by infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(480, delayMillis = 200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar3"
        )

        val anim4 by infiniteTransition.animateFloat(
            initialValue = 0.70f,
            targetValue = 0.20f,
            animationSpec = infiniteRepeatable(
                animation = tween(340, delayMillis = 80, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar4"
        )

        listOf(anim1, anim2, anim3, anim4)
    } else {
        // When paused / not playing: static resting bars with ZERO motion
        listOf(0.25f, 0.45f, 0.30f, 0.20f)
    }

    val nothingRed = Color(0xFFD71921)

    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
    ) {
        val totalWidth = size.width
        val totalHeight = size.height
        if (totalWidth <= 2f || totalHeight <= 2f || barCount <= 0) return@Canvas
        val barWidth = (totalWidth / (barCount * 1.8f)).coerceAtLeast(1.5f)
        val spacing = if (barCount > 1) {
            ((totalWidth - (barWidth * barCount)) / (barCount - 1)).coerceAtLeast(0.5f)
        } else 0f

        if (theme == IslandTheme.NOTHING) {
            // Nothing OS Glyph Equalizer: Bounded matrix dot bars respecting barColor
            val dotSize = barWidth
            val maxDots = (totalHeight / (dotSize * 1.5f)).toInt().coerceIn(3, 12)

            for (i in 0 until barCount) {
                val hFactor = heights[i % heights.size]
                val activeDots = (maxDots * hFactor).toInt().coerceIn(1, maxDots)
                val left = i * (barWidth + spacing)

                for (d in 0 until activeDots) {
                    val isPeak = d == activeDots - 1 && isPlaying && barColor == nothingRed
                    val dotColor = if (isPeak) nothingRed else barColor
                    val dotTop = totalHeight - ((d + 1) * dotSize * 1.4f)
                    drawCircle(
                        color = dotColor.copy(alpha = if (isPlaying) 1f else 0.50f),
                        radius = dotSize / 2.2f,
                        center = Offset(left + dotSize / 2f, dotTop + dotSize / 2f)
                    )
                }
            }
        } else {
            // Regular Apple iOS Smooth Equalizer
            for (i in 0 until barCount) {
                val hFactor = heights[i % heights.size]
                val currentBarH = (totalHeight * hFactor).coerceAtLeast(barWidth)
                val left = i * (barWidth + spacing)
                val top = (totalHeight - currentBarH) / 2f

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            barColor,
                            barColor.copy(alpha = if (isPlaying) 0.85f else 0.45f)
                        )
                    ),
                    topLeft = Offset(left, top),
                    size = Size(barWidth, currentBarH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

/**
 * Full-width scrolling voice-listening waveform shared by both Nothing and Regular Recording expanded cards.
 */
@Composable
fun LiveVoiceWaveform(
    isRecording: Boolean,
    isNothingStyle: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollPhase = if (isRecording) {
        val transition = rememberInfiniteTransition(label = "live_voice_wave")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voice_phase"
        )
        phase
    } else {
        0f
    }

    val nothingRed = Color(0xFFD71921)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val barCount = if (isNothingStyle) 20 else 24
        val step = w / barCount
        val centerY = h / 2f

        for (i in 0 until barCount) {
            val env = sin((i.toFloat() / (barCount - 1).coerceAtLeast(1)) * PI).toFloat()
                .coerceIn(0.35f, 1f)
            val amp = if (isRecording) {
                val x = i * 0.52f
                val w1 = sin(x - scrollPhase * 2f)
                val w2 = cos(x * 1.4f + scrollPhase * 3f)
                val w3 = sin(x * 0.28f + scrollPhase)
                ((0.46f + 0.26f * w1 + 0.16f * w2 + 0.12f * w3) * env).coerceIn(0.16f, 1f)
            } else {
                0.18f + 0.08f * env
            }

            val cx = (i + 0.5f) * step

            if (isNothingStyle) {
                val maxDots = 5
                val activeDots = if (isRecording) (amp * maxDots).roundToInt().coerceIn(1, maxDots) else 1
                val dotR = (step * 0.18f).coerceIn(1.8.dp.toPx(), 2.8.dp.toPx())
                val dotGap = dotR * 2.5f
                val span = (activeDots - 1) * dotGap
                val startY = centerY - span / 2f

                for (d in 0 until activeDots) {
                    val isPeak = isRecording && amp > 0.72f && (d == 0 || d == activeDots - 1)
                    drawCircle(
                        color = if (isPeak) nothingRed else Color.White.copy(
                            alpha = if (isRecording) (0.55f + 0.45f * amp) else 0.35f
                        ),
                        radius = dotR,
                        center = Offset(cx, startY + d * dotGap)
                    )
                }
            } else {
                val barW = (step * 0.36f).coerceIn(2.dp.toPx(), 3.2.dp.toPx())
                val barH = (h * amp).coerceAtLeast(barW * 1.4f)
                val isHot = isRecording && amp > 0.76f
                drawRoundRect(
                    color = if (isHot) nothingRed else Color.White.copy(
                        alpha = if (isRecording) (0.50f + 0.50f * amp) else 0.35f
                    ),
                    topLeft = Offset(cx - barW / 2f, centerY - barH / 2f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
    }
}
