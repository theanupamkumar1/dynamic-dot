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
            1 -> { // Surface.ROTATION_90 (90 deg CCW): Physical top edge is on the LEFT
                Pair(camY_p, portraitW - camX_p)
            }
            3 -> { // Surface.ROTATION_270 (90 deg CW): Physical top edge is on the RIGHT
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
     * Calculates window layout parameters for the Dynamic Dot overlay.
     * - Portrait: full-width top-centered window.
     * - Landscape "camera": anchored to the physical camera cutout edge (LEFT on ROTATION_90, RIGHT on ROTATION_270).
     * - Landscape "top" (default): centered at the top edge.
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

        if (!isLandscape) {
            // PORTRAIT: Keep x, y, width, and gravity identical between compact and expanded so
            // WindowManager.updateViewLayout never shifts the Surface left/right/up/down mid-morph.
            val pillH = (config.pillHeight * density).toInt()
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

        if (config.landscapePosition == "camera") {
            // LANDSCAPE "camera": Anchor the window to the physical camera cutout edge
            // (left edge on ROTATION_90, right edge on ROTATION_270) at the camera's Y position.
            val hasSideBubbles = config.enableAutoSplit || config.enableTrippleStack
            val pillW = (maxOf(config.pillWidth, config.cutoutGap + if (hasSideBubbles) 112f else 60f) * density).toInt()
            val pillH = (config.pillHeight * density).toInt()
            val splitExtra = if (hasSideBubbles) {
                ((config.splitSpacing + config.secondarySize + 20f) * 2f * density).toInt()
            } else {
                (48 * density).toInt()
            }
            val expW = minOf((config.expandedWidth * density).toInt() + (8 * density).toInt(), screenW - (32 * density).toInt())
            val collapsedMinW = maxOf(pillW + splitExtra, (220 * density).toInt()).coerceAtMost(screenW)
            val unifiedWidth = maxOf(expW, collapsedMinW).coerceAtMost(screenW)

            val (_, camY) = calculateCameraCenter(rotation, config, density, screenW, screenH)
            val winH = if (isExpanded) {
                val maxExpandedH = maxOf(config.expandedHeight + 170f, 350f)
                minOf((maxExpandedH * density).toInt(), screenH - (24 * density).toInt())
            } else {
                maxOf(pillH + (20 * density).toInt(), (56 * density).toInt())
            }
            val edgeX = ((config.offsetY - 4f) * density).toInt().coerceAtLeast(0)
            val cameraY = (camY - (pillH / 2f) - (4f * density)).toInt()
                .coerceIn(0, (screenH - winH).coerceAtLeast(0))
            val horizontalGravity = if (rotation == 3) Gravity.RIGHT else Gravity.LEFT

            return WindowBounds(
                x = edgeX,
                y = cameraY,
                width = unifiedWidth,
                height = winH,
                gravity = Gravity.TOP or horizontalGravity
            )
        }

        // LANDSCAPE MODE ("top"): Keep x, y, width, and gravity identical between compact and
        // expanded so WindowManager.updateViewLayout never shifts the Surface left/right/up/down
        // after collapsing (same approach as portrait above).
        val hasSideBubbles = config.enableAutoSplit || config.enableTrippleStack
        val pillW = (maxOf(config.pillWidth, config.cutoutGap + if (hasSideBubbles) 112f else 60f) * density).toInt()
        val pillH = (config.pillHeight * density).toInt()
        val splitExtra = if (hasSideBubbles) {
            ((config.splitSpacing + config.secondarySize + 20f) * 2f * density).toInt()
        } else {
            (48 * density).toInt()
        }
        val expW = minOf((config.expandedWidth * density).toInt() + (8 * density).toInt(), screenW - (32 * density).toInt())
        val collapsedMinW = maxOf(pillW + splitExtra, (220 * density).toInt()).coerceAtMost(screenW)
        val unifiedWidth = maxOf(expW, collapsedMinW).coerceAtMost(screenW)
        val unifiedY = ((config.offsetY - 4f).coerceIn(4f, 16f) * density).toInt()

        return if (isExpanded) {
            val maxExpandedH = maxOf(config.expandedHeight + 170f, 350f)
            val expH = minOf((maxExpandedH * density).toInt(), screenH - (24 * density).toInt())

            WindowBounds(
                x = 0,
                y = unifiedY,
                width = unifiedWidth,
                height = expH,
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        } else {
            val winH = maxOf(pillH + (28 * density).toInt(), (64 * density).toInt())

            WindowBounds(
                x = 0,
                y = unifiedY,
                width = unifiedWidth,
                height = winH,
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        }
    }
}
