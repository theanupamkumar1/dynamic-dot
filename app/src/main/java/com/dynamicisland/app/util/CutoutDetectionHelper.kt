package com.dynamicisland.app.util

import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.View
import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.model.CutoutPosition
import kotlin.math.abs
import kotlin.math.roundToInt

data class CutoutRectPx(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Float get() = (left + right) / 2f
}

data class DetectedCutoutFit(
    val position: CutoutPosition,
    val offsetX: Float,
    val offsetY: Float,
    val pillWidth: Float,
    val pillHeight: Float,
    val pillRadius: Float,
    val cutoutGap: Float
)

object CutoutDetectionHelper {

    fun computeFitFromCutoutRects(
        screenWidthPx: Int,
        density: Float,
        rects: List<CutoutRectPx>
    ): DetectedCutoutFit {
        val safeDensity = density.coerceAtLeast(1f)
        if (screenWidthPx <= 0 || rects.isEmpty()) {
            return DetectedCutoutFit(
                position = CutoutPosition.CENTER_PUNCH_HOLE,
                offsetX = 0f,
                offsetY = 9f,
                pillWidth = 108f,
                pillHeight = 34f,
                pillRadius = 17f,
                cutoutGap = 32f
            )
        }

        // Pick top-edge camera cutout (smallest top coordinate)
        val topCutout = rects.minByOrNull { it.top } ?: rects.first()
        val halfScreen = screenWidthPx / 2f
        val touchesExactCenter = topCutout.left <= halfScreen && topCutout.right >= halfScreen
        val rawOffsetXDp = ((topCutout.centerX - halfScreen) / safeDensity).roundToInt().toFloat()
        val snappedOffsetX = when {
            touchesExactCenter || abs(rawOffsetXDp) <= 6f -> 0f
            else -> rawOffsetXDp.coerceIn(-180f, 180f)
        }

        val position = when {
            snappedOffsetX < -30f -> CutoutPosition.LEFT_PUNCH_HOLE
            snappedOffsetX > 30f -> CutoutPosition.RIGHT_PUNCH_HOLE
            (topCutout.width / safeDensity) >= 44f -> CutoutPosition.PILL_CUTOUT
            else -> CutoutPosition.CENTER_PUNCH_HOLE
        }

        val cutoutWidthDp = (topCutout.width / safeDensity).coerceIn(16f, 60f)
        val cutoutHeightDp = (topCutout.height / safeDensity).coerceIn(16f, 34f)
        val pillHeightDp = (cutoutHeightDp + 14f).roundToInt().toFloat().coerceIn(34f, 38f)
        val cutoutCenterYDp = (topCutout.top + (topCutout.height / 2f)) / safeDensity
        val offsetYDp = if (topCutout.top <= 0) {
            9f
        } else {
            (cutoutCenterYDp - (pillHeightDp / 2f)).roundToInt().toFloat().coerceIn(6f, 16f)
        }
        val cutoutGapDp = (cutoutWidthDp + 8f).roundToInt().toFloat().coerceIn(22f, 48f)
        val pillWidthDp = maxOf(108f, cutoutGapDp + 64f).roundToInt().toFloat().coerceIn(104f, 180f)
        val pillRadiusDp = (pillHeightDp / 2f).roundToInt().toFloat().coerceIn(15f, 20f)

        return DetectedCutoutFit(
            position = position,
            offsetX = snappedOffsetX,
            offsetY = offsetYDp,
            pillWidth = pillWidthDp,
            pillHeight = pillHeightDp,
            pillRadius = pillRadiusDp,
            cutoutGap = cutoutGapDp
        )
    }

    fun detectFromView(view: View): DetectedCutoutFit {
        val dm = view.resources.displayMetrics
        val portraitW = minOf(dm.widthPixels, dm.heightPixels)
        val rects: List<CutoutRectPx> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cutout = view.rootWindowInsets?.displayCutout
            val pathRect: CutoutRectPx? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    val path: Path? = cutout?.cutoutPath
                    if (path != null && !path.isEmpty) {
                        val b = RectF()
                        path.computeBounds(b, true)
                        if (b.width() > 0f && b.height() > 0f && b.top < (dm.heightPixels / 4f)) {
                            CutoutRectPx(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                        } else null
                    } else null
                } catch (_: Exception) {
                    null
                }
            } else null

            if (pathRect != null) {
                listOf(pathRect)
            } else {
                cutout?.boundingRects
                    ?.filter { it.width() > 0 && it.height() > 0 && it.top < (dm.heightPixels / 4) }
                    ?.map { r: Rect -> CutoutRectPx(r.left, r.top, r.right, r.bottom) }
                    ?: emptyList()
            }
        } else {
            emptyList()
        }
        return computeFitFromCutoutRects(portraitW, dm.density, rects)
    }

    fun applyFitToConfig(config: CutoutConfig, fit: DetectedCutoutFit): CutoutConfig {
        return config.copy(
            position = fit.position,
            offsetX = fit.offsetX,
            offsetY = fit.offsetY,
            pillWidth = fit.pillWidth,
            pillHeight = fit.pillHeight,
            pillRadius = fit.pillRadius,
            cutoutGap = fit.cutoutGap,
            activePresetName = "Auto-Detected Fit"
        )
    }
}
