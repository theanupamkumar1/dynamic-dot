package com.dynamicisland.app.util

import android.view.Gravity
import android.view.Surface
import com.dynamicisland.app.model.CutoutConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationHelperTest {

    private val defaultConfig = CutoutConfig(
        offsetX = 0f,
        offsetY = 9f,
        pillWidth = 108f,
        pillHeight = 34f,
        landscapePosition = "camera"
    )

    @Test
    fun portrait_usesFullWidthTopCenter() {
        val bounds = OrientationHelper.calculateWindowBounds(
            rotation = Surface.ROTATION_0,
            isExpanded = false,
            config = defaultConfig,
            density = 3f,
            screenW = 1080,
            screenH = 2400
        )
        assertEquals(Gravity.TOP or Gravity.CENTER_HORIZONTAL, bounds.gravity)
        assertEquals(1080, bounds.width)
        assertEquals(0, bounds.x)
    }

    @Test
    fun landscapeCamera_rotation90_anchorsToLeftCameraEdge() {
        val bounds = OrientationHelper.calculateWindowBounds(
            rotation = Surface.ROTATION_90,
            isExpanded = false,
            config = defaultConfig,
            density = 3f,
            screenW = 2400,
            screenH = 1080
        )
        assertEquals(Gravity.TOP or Gravity.LEFT, bounds.gravity)
        assertEquals(((9f - 4f) * 3f).toInt(), bounds.x)
        // Camera is centered vertically on the left edge (screenH = 1080 -> ~540px)
        assertTrue(bounds.y in 400..540)
    }

    @Test
    fun landscapeCamera_rotation270_anchorsToRightCameraEdge() {
        val bounds = OrientationHelper.calculateWindowBounds(
            rotation = Surface.ROTATION_270,
            isExpanded = false,
            config = defaultConfig,
            density = 3f,
            screenW = 2400,
            screenH = 1080
        )
        assertEquals(Gravity.TOP or Gravity.RIGHT, bounds.gravity)
        assertEquals(((9f - 4f) * 3f).toInt(), bounds.x)
        assertTrue(bounds.y in 400..540)
    }

    @Test
    fun landscapeTop_remainsTopCentered() {
        val bounds = OrientationHelper.calculateWindowBounds(
            rotation = Surface.ROTATION_90,
            isExpanded = false,
            config = defaultConfig.copy(landscapePosition = "top"),
            density = 3f,
            screenW = 2400,
            screenH = 1080
        )
        assertEquals(Gravity.TOP or Gravity.CENTER_HORIZONTAL, bounds.gravity)
        assertEquals(0, bounds.x)
    }
}
