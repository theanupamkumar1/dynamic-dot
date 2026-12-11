package com.dynamicisland.app.util

import android.view.Gravity
import com.dynamicisland.app.model.CutoutConfig

data class WindowBounds(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val gravity: Int
)

object OrientationHelper {

    /**
     * Calculates the physical center coordinates (camX, camY) of the camera punch-hole
     * in the current display coordinate system based on display rotation.
     */
    fun calculateCameraCenter(
        rotation: Int, // 0 = ROTATION_0, 1 = ROTATION_90, 2 = ROTATION_180, 3 = ROTATION_270
        config: CutoutConfig,
        density: Float,
        screenW: Int,
        screenH: Int
    ): Pair<Float, Float> {
        val portraitW = minOf(screenW, screenH).toFloat()
        val portraitH = maxOf(screenW, screenH).toFloat()

        val camX_p = (portraitW / 2f) + (config.offsetX * density)
        val camY_p = (config.offsetY * density) + ((config.pillHeight * density) / 2f)

        return when (rotation) {
            1 -> { // Surface.ROTATION_90: Physical top edge is on the LEFT
                Pair(camY_p, portraitW - camX_p)
            }
            3 -> { // Surface.ROTATION_270: Physical top edge is on the RIGHT
                Pair(portraitH - camY_p, camX_p)
            }
            2 -> { // Surface.ROTATION_180: Upside down
                Pair(portraitW - camX_p, portraitH - camY_p)
            }
            else -> { // Surface.ROTATION_0: Standard portrait
                Pair(camX_p, camY_p)
            }
        }
    }

    /**
     * Calculates window layout parameters for the Dynamic Island overlay,
     * ensuring it stays strictly anchored to the camera in both portrait and landscape.
     */
    fun calculateWindowBounds(
        rotation: Int,
        isExpanded: Boolean,
        config: CutoutConfig,
        density: Float,
        screenW: Int,
        screenH: Int
    ): WindowBounds {
        val isLandscape = rotation == 1 || rotation == 3 || screenW > screenH
        val (camX, camY) = calculateCameraCenter(rotation, config, density, screenW, screenH)

        if (!isLandscape) {
            // PORTRAIT: Keep x, y, width, and gravity identical between compact and expanded so
            // WindowManager.updateViewLayout never shifts the Surface left/right/up/down mid-morph.
            val hasSideBubbles = config.enableAutoSplit || config.enableTrippleStack
            val pillW = (maxOf(config.pillWidth, config.cutoutGap + if (hasSideBubbles) 112f else 60f) * density).toInt()
            val pillH = (config.pillHeight * density).toInt()
            val splitExtra = if (hasSideBubbles) {
                ((config.splitSpacing + config.secondarySize + 20f) * 2f * density).toInt()
            } else {
                (64 * density).toInt()
            }
            val unifiedWidth = screenW
            val unifiedY = ((config.offsetY - 4f) * density).toInt().coerceAtLeast(0)

            return if (isExpanded) {
                val maxExpandedH = maxOf(config.expandedHeight + 170f, 350f)
                WindowBounds(
                    x = 0,
                    y = unifiedY,
                    width = unifiedWidth,
                    height = minOf((maxExpandedH * density).toInt(), screenH - (24 * density).toInt()),
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                )
            } else {
                WindowBounds(
                    x = 0,
                    y = unifiedY,
                    width = unifiedWidth,
                    height = maxOf(pillH + (20 * density).toInt(), (56 * density).toInt()),
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                )
            }
        }

        // LANDSCAPE MODE:
        // Respect user preference: "camera" anchors over the physical cutout; "top" centers at top edge.
        if (config.landscapePosition == "camera") {
            return if (isExpanded) {
                val maxExpandedH = maxOf(config.expandedHeight + 170f, 350f)
                val expW = minOf((config.expandedWidth * density).toInt() + (8 * density).toInt(), screenW - (32 * density).toInt())
                val expH = minOf((maxExpandedH * density).toInt(), screenH - (24 * density).toInt())
                val targetX = (camX - (expW / 2f)).toInt().coerceIn((12 * density).toInt(), (screenW - expW - (12 * density).toInt()).coerceAtLeast(0))
                val targetY = (camY - ((config.pillHeight * density) / 2f)).toInt().coerceIn((6 * density).toInt(), (screenH - expH - (12 * density).toInt()).coerceAtLeast(0))
                WindowBounds(
                    x = targetX,
                    y = targetY,
                    width = expW,
                    height = expH,
                    gravity = Gravity.TOP or Gravity.START
                )
            } else {
                val hasSideBubbles = config.enableAutoSplit || config.enableTrippleStack
                val pillW = (maxOf(config.pillWidth, config.cutoutGap + if (hasSideBubbles) 112f else 60f) * density).toInt()
                val pillH = (config.pillHeight * density).toInt()
                val splitExtra = if (hasSideBubbles) {
                    ((config.splitSpacing + config.secondarySize + 20f) * 2f * density).toInt()
                } else {
                    (48 * density).toInt()
                }
                val winW = maxOf(pillW + splitExtra, (220 * density).toInt()).coerceAtMost(screenW)
                val winH = maxOf(pillH + (28 * density).toInt(), (64 * density).toInt())
                val targetX = (camX - (winW / 2f)).toInt().coerceIn(0, (screenW - winW).coerceAtLeast(0))
                val targetY = (camY - (pillH / 2f) - (4 * density)).toInt().coerceIn(0, (screenH - winH).coerceAtLeast(0))
                WindowBounds(
                    x = targetX,
                    y = targetY,
                    width = winW,
                    height = winH,
                    gravity = Gravity.TOP or Gravity.START
                )
            }
        }

        return if (isExpanded) {
            val maxExpandedH = maxOf(config.expandedHeight + 170f, 350f)
            val expW = minOf((config.expandedWidth * density).toInt() + (8 * density).toInt(), screenW - (32 * density).toInt())
            val expH = minOf((maxExpandedH * density).toInt(), screenH - (24 * density).toInt())
            val targetY = (config.offsetY.coerceIn(6f, 20f) * density).toInt()

            WindowBounds(
                x = 0,
                y = targetY,
                width = expW,
                height = expH,
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        } else {
            val hasSideBubbles = config.enableAutoSplit || config.enableTrippleStack
            val pillW = (maxOf(config.pillWidth, config.cutoutGap + if (hasSideBubbles) 112f else 60f) * density).toInt()
            val pillH = (config.pillHeight * density).toInt()
            val splitExtra = if (hasSideBubbles) {
                ((config.splitSpacing + config.secondarySize + 20f) * 2f * density).toInt()
            } else {
                (48 * density).toInt()
            }
            val winW = maxOf(pillW + splitExtra, (220 * density).toInt()).coerceAtMost(screenW)
            val winH = maxOf(pillH + (28 * density).toInt(), (64 * density).toInt())
            val targetY = ((config.offsetY - 4f).coerceIn(4f, 16f) * density).toInt()

            WindowBounds(
                x = 0,
                y = targetY,
                width = winW,
                height = winH,
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        }
    }
}
