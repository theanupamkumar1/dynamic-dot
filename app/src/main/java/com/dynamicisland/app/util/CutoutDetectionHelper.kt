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

        val cutoutWidthDp = (topCutout.width / safeDensity).coerceIn(14f, 96f)
        val rawCutoutHeightDp = (topCutout.height / safeDensity).coerceIn(14f, 56f)
        // When DisplayCutout only provides a top-touching boundingRect (top <= 0), height spans
        // the full status bar (~42-48dp) rather than the camera hole itself (~16-24dp).
        val effectiveCutoutHeightDp = if (topCutout.top <= 0 && rawCutoutHeightDp >= 36f) {
            (rawCutoutHeightDp * 0.36f).coerceIn(16f, 20f)
        } else {
            rawCutoutHeightDp.coerceIn(14f, 36f)
        }
        val pillHeightDp = (effectiveCutoutHeightDp + 18f).roundToInt().toFloat().coerceIn(32f, 38f)
        val cutoutCenterYDp = (topCutout.top + (topCutout.height / 2f)) / safeDensity
        val offsetYDp = if (topCutout.top <= 0) {
            9f
        } else {
            (cutoutCenterYDp - (pillHeightDp / 2f)).roundToInt().toFloat().coerceIn(4f, 22f)
        }
        val cutoutGapDp = (cutoutWidthDp + 18f).roundToInt().toFloat().coerceIn(24f, 108f)
        val pillWidthDp = maxOf(108f, cutoutGapDp + 64f).roundToInt().toFloat().coerceIn(104f, 220f)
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

    fun hasPortraitCutout(view: View): Boolean {
        val dm = view.resources.displayMetrics
        if (dm.widthPixels > dm.heightPixels) return false
        return extractPortraitCutoutRects(view).isNotEmpty()
    }

    private fun extractPortraitCutoutRects(view: View): List<CutoutRectPx> {
        val dm = view.resources.displayMetrics
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyList()
        val cutout = view.rootWindowInsets?.displayCutout
            ?: (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) view.display?.cutout else null)
            ?: return emptyList()
        val pathRect: CutoutRectPx? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val path: Path? = cutout.cutoutPath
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

        return if (pathRect != null) {
            listOf(pathRect)
        } else {
            cutout.boundingRects
                .filter { it.width() > 0 && it.height() > 0 && it.top < (dm.heightPixels / 4) }
                .map { r: Rect -> CutoutRectPx(r.left, r.top, r.right, r.bottom) }
        }
    }

    fun detectFromView(view: View): DetectedCutoutFit {
        val dm = view.resources.displayMetrics
        val portraitW = minOf(dm.widthPixels, dm.heightPixels)
        val rects = extractPortraitCutoutRects(view)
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
