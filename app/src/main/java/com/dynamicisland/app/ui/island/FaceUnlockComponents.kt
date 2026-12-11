package com.dynamicisland.app.ui.island

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynamicisland.app.model.IslandTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Apple-style two-part animated vector padlock:
 * static rounded lock body + keyhole + right-pivoted shackle that lifts (-2.5) and rotates (+30 deg)
 * with spring overshoot when transitioning from locked/scanning to unlocked.
 */
@Composable
fun AnimatedApplePadlock(
    isUnlocking: Boolean,
    isError: Boolean = false,
    theme: IslandTheme = IslandTheme.REGULAR,
    sizeDp: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val isNothing = theme == IslandTheme.NOTHING
    val targetUnlocked = !isUnlocking && !isError

    // Ensure freshly posted unlocked alerts still visibly animate lock -> unlock
    var hasShownLockedFrame by remember { mutableStateOf(isUnlocking || isError) }
    var visualUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(isUnlocking, isError) {
        if (isUnlocking || isError) {
            hasShownLockedFrame = true
            visualUnlocked = false
        } else {
            if (!hasShownLockedFrame) {
                visualUnlocked = false
                delay(45L)
                hasShownLockedFrame = true
            }
            visualUnlocked = true
        }
    }

    val shackleAngle by animateFloatAsState(
        targetValue = if (visualUnlocked) 30f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "padlock_shackle_angle"
    )
    val shackleLift by animateFloatAsState(
        targetValue = if (visualUnlocked) -2.5f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "padlock_shackle_lift"
    )

    val targetStrokeColor = when {
        isError -> Color(0xFFD71921)
        targetUnlocked -> if (isNothing) Color.White else Color(0xFF10B981)
        else -> if (isNothing) Color.White else Color(0xFF60A5FA)
    }
    val strokeColor by animateColorAsState(
        targetValue = targetStrokeColor,
        animationSpec = tween(durationMillis = 200),
        label = "padlock_stroke"
    )

    val targetFillColor = when {
        targetUnlocked -> if (isNothing) Color.White.copy(alpha = 0.14f) else Color(0xFF10B981).copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    val fillColor by animateColorAsState(
        targetValue = targetFillColor,
        animationSpec = tween(durationMillis = 200),
        label = "padlock_fill"
    )

    Canvas(modifier = modifier.size(sizeDp)) {
        val s = size.minDimension / 24f
        val strokePx = 2.2f * s

        // Animated upper shackle pivoting from right foot (17, 11)
        translate(left = 0f, top = shackleLift * s) {
            rotate(degrees = shackleAngle, pivot = Offset(17f * s, 11f * s)) {
                val shacklePath = Path().apply {
                    moveTo(7f * s, 11f * s)
                    lineTo(7f * s, 7f * s)
                    arcTo(
                        rect = Rect(7f * s, 2f * s, 17f * s, 12f * s),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false
                    )
                    lineTo(17f * s, 11f * s)
                }
                drawPath(
                    path = shacklePath,
                    color = strokeColor,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        // Static lock body: x=5, y=11, w=14, h=10, rx=3
        val bodyTopLeft = Offset(5f * s, 11f * s)
        val bodySize = Size(14f * s, 10f * s)
        val bodyRadius = CornerRadius(3f * s, 3f * s)
        if (fillColor.alpha > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = bodyTopLeft,
                size = bodySize,
                cornerRadius = bodyRadius
            )
        }
        drawRoundRect(
            color = strokeColor,
            topLeft = bodyTopLeft,
            size = bodySize,
            cornerRadius = bodyRadius,
            style = Stroke(width = strokePx)
        )

        // Keyhole center dot (#E5252A on error OR Nothing unlock, matches Radial Ring spec)
        val keyholeColor = when {
            isNothing && (targetUnlocked || isError) -> Color(0xFFE5252A)
            else -> strokeColor
        }
        drawCircle(
            color = keyholeColor,
            radius = 1.35f * s,
            center = Offset(12f * s, 16f * s)
        )
    }
}

/**
 * Radial Ring Vector Face Icon (Nothing OS Face Unlock Spec):
 * - Outer ring (#27272A scanning, #FFFFFF success, #E5252A error)
 * - Rotating white sweeping progress arc + #E5252A red leading dot while scanning
 * - Minimalist vertical capsule eyes + animated mouth (neutral -> smile -> frown)
 */
@Composable
fun RadialRingFaceIcon(
    isUnlocking: Boolean,
    isError: Boolean = false,
    theme: IslandTheme = IslandTheme.NOTHING,
    sizeDp: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val isNothing = theme == IslandTheme.NOTHING
    val isSuccess = !isUnlocking && !isError
    val infiniteTransition = rememberInfiniteTransition(label = "radial_face_arc")
    val arcRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radial_arc_spin"
    )

    val errorRed = if (isNothing) Color(0xFFE5252A) else Color(0xFFEF4444)
    val successColor = if (isNothing) Color.White else Color(0xFF10B981)
    val scanArcColor = if (isNothing) Color.White else Color(0xFF3B82F6)
    val scanTipColor = if (isNothing) Color(0xFFE5252A) else Color(0xFF38BDF8)

    val faceColor by animateColorAsState(
        targetValue = when {
            isError -> errorRed
            isSuccess -> successColor
            else -> Color.White
        },
        animationSpec = tween(durationMillis = 180),
        label = "radial_face_color"
    )
    val ringBaseColor by animateColorAsState(
        targetValue = when {
            isError -> errorRed
            isSuccess -> successColor
            else -> Color(0xFF27272A)
        },
        animationSpec = tween(durationMillis = 200),
        label = "radial_ring_base"
    )

    Canvas(modifier = modifier.size(sizeDp)) {
        val s = size.minDimension / 24f
        val center = Offset(12f * s, 12f * s)
        val ringR = 9.2f * s

        // Outer ring
        drawCircle(
            color = ringBaseColor,
            radius = ringR,
            center = center,
            style = Stroke(width = 1.8f * s)
        )

        // Sweeping white progress arc + #E5252A red leading dot during scan
        if (isUnlocking && !isError) {
            rotate(degrees = arcRotation, pivot = center) {
                val rect = Rect(
                    left = center.x - ringR,
                    top = center.y - ringR,
                    right = center.x + ringR,
                    bottom = center.y + ringR
                )
                drawArc(
                    color = scanArcColor,
                    startAngle = -90f,
                    sweepAngle = 132f,
                    useCenter = false,
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    style = Stroke(width = 2.0f * s, cap = StrokeCap.Round)
                )
                // Leading dot at 12-o'clock start tip (rotates at leading edge)
                drawCircle(
                    color = scanTipColor,
                    radius = 1.5f * s,
                    center = Offset(12f * s, 2.8f * s)
                )
            }
        }

        // Minimalist vertical dash eyes
        drawLine(
            color = faceColor,
            start = Offset(9.2f * s, 9.8f * s),
            end = Offset(9.2f * s, 11.2f * s),
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = faceColor,
            start = Offset(14.8f * s, 9.8f * s),
            end = Offset(14.8f * s, 11.2f * s),
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round
        )

        // Expression mouth: Frown on error, Smile on success, Neutral curve on scan
        val mouthPath = Path().apply {
            when {
                isError -> {
                    moveTo(9.2f * s, 15.8f * s)
                    quadraticTo(12.0f * s, 13.7f * s, 14.8f * s, 15.8f * s)
                }
                isSuccess -> {
                    moveTo(8.8f * s, 14.2f * s)
                    quadraticTo(12.0f * s, 17.2f * s, 15.2f * s, 14.2f * s)
                }
                else -> {
                    moveTo(9.6f * s, 14.6f * s)
                    quadraticTo(12.0f * s, 16.0f * s, 14.4f * s, 14.6f * s)
                }
            }
        }
        drawPath(
            path = mouthPath,
            color = faceColor,
            style = Stroke(width = 1.9f * s, cap = StrokeCap.Round)
        )
    }
}

/**
 * Hardware camera cutout scanner matching FaceUnlockDynamicIsland.tsx:
 * - Obsidian / Regular: rotating conic blue sweep while scanning, emerald ring on success, red on error
 * - Nothing OS: 8-dot staggered radial matrix pulse while scanning, solid white on success, red on error
 */
@Composable
fun CutoutCameraScanner(
    isUnlocking: Boolean,
    isError: Boolean = false,
    theme: IslandTheme = IslandTheme.REGULAR,
    sizeDp: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val isNothing = theme == IslandTheme.NOTHING
    val isSuccess = !isUnlocking && !isError

    val infiniteTransition = rememberInfiniteTransition(label = "face_scanner")
    val sweepRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanner_sweep"
    )
    val matrixPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "matrix_dot_phase"
    )

    val ringColor by animateColorAsState(
        targetValue = when {
            isError -> Color(0xFFD71921)
            isSuccess -> if (isNothing) Color.White else Color(0xFF10B981)
            else -> Color.White.copy(alpha = 0.16f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "scanner_ring_color"
    )

    Canvas(modifier = modifier.size(sizeDp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension / 2f

        if (!isNothing && isUnlocking) {
            rotate(degrees = sweepRotation, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.65f to Color(0xFF3B82F6),
                        1.0f to Color(0xFF38BDF8),
                        center = center
                    ),
                    radius = outerR - 1.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        if (isNothing) {
            val orbitR = outerR - 1.5.dp.toPx()
            for (i in 0 until 8) {
                val angleRad = (i * 45.0) * (PI / 180.0)
                val dotCenter = Offset(
                    x = center.x + (cos(angleRad) * orbitR).toFloat(),
                    y = center.y + (sin(angleRad) * orbitR).toFloat()
                )
                val dotColor: Color
                val dotScale: Float
                if (isError) {
                    dotColor = Color(0xFFD71921)
                    dotScale = 1f
                } else if (isSuccess) {
                    dotColor = Color.White
                    dotScale = 1f
                } else {
                    val phase = (matrixPhase + i / 8f) % 1f
                    val wave = 0.5f - 0.5f * cos(phase * 2.0 * PI).toFloat()
                    dotColor = Color.White.copy(alpha = 0.25f + 0.75f * wave)
                    dotScale = 0.85f + 0.35f * wave
                }
                drawCircle(
                    color = dotColor,
                    radius = 1.4.dp.toPx() * dotScale,
                    center = dotCenter
                )
            }
        }

        // Physical camera punch-hole lens dot + status ring
        val lensR = outerR * 0.68f
        drawCircle(
            color = Color(0xFF090B10),
            radius = lensR,
            center = center
        )
        drawCircle(
            color = ringColor,
            radius = lensR,
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
        drawCircle(
            color = Color(0xFF1E3A8A).copy(alpha = 0.85f),
            radius = lensR * 0.42f,
            center = center
        )
    }
}

/**
 * Animated Fingerprint Unlocking Icon for both Regular (Emerald/Blue) and Dot-Matrix (White/Red) themes.
 */
@Composable
fun AnimatedFingerprintIcon(
    isUnlocking: Boolean,
    isError: Boolean = false,
    theme: IslandTheme = IslandTheme.REGULAR,
    sizeDp: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val isNothing = theme == IslandTheme.NOTHING
    val isSuccess = !isUnlocking && !isError
    var popped by remember { mutableStateOf(false) }

    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            popped = true
        } else {
            popped = false
        }
    }

    val popScale by animateFloatAsState(
        targetValue = if (popped) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
        label = "fp_pop_scale"
    )
    val errorRed = if (isNothing) Color(0xFFE5252A) else Color(0xFFEF4444)
    val successColor = if (isNothing) Color.White else Color(0xFF10B981)
    val scanArcColor = if (isNothing) Color.White else Color(0xFF3B82F6)
    val scanTipColor = if (isNothing) Color(0xFFE5252A) else Color(0xFF38BDF8)

    val fpColor by animateColorAsState(
        targetValue = when {
            isError -> errorRed
            isSuccess -> successColor
            else -> Color.White
        },
        animationSpec = tween(durationMillis = 200),
        label = "fp_tint"
    )
    val ringBaseColor by animateColorAsState(
        targetValue = when {
            isError -> errorRed
            isSuccess -> successColor
            else -> if (isNothing) Color(0xFF27272A) else Color(0xFF3B82F6).copy(alpha = 0.25f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "fp_ring_base"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "fp_ring")
    val ringSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fp_spin"
    )

    Box(
        modifier = modifier
            .size(sizeDp)
            .scale(if (isSuccess) popScale else 1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val s = size.minDimension / 24f
            val r = 9.2f * s
            val c = Offset(12f * s, 12f * s)
            drawCircle(
                color = ringBaseColor,
                radius = r,
                center = c,
                style = Stroke(width = 1.6f * s)
            )
            if (isUnlocking && !isError) {
                rotate(degrees = ringSpin, pivot = c) {
                    drawArc(
                        color = scanArcColor,
                        startAngle = -90f,
                        sweepAngle = 132f,
                        useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 1.8f * s, cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = scanTipColor,
                        radius = 1.4f * s,
                        center = Offset(12f * s, 2.8f * s)
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Default.Fingerprint,
            contentDescription = "Fingerprint Unlock",
            tint = fpColor,
            modifier = Modifier.size(sizeDp * 0.62f)
        )
    }
}
