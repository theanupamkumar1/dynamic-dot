package com.dynamicisland.app.util

import com.dynamicisland.app.model.CutoutConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationHelperTest {

    private val density = 2.625f // Pixel density for 1080p Nothing Phone (440dpi)
    private val config = CutoutConfig(
        offsetX = 0f,
        offsetY = 11f,
        pillWidth = 112f,
        pillHeight = 35f,
        cutoutGap = 24f
    )

    @Test
    fun testPortraitCoordinates_Rotation0() {
        val screenW = 1080
        val screenH = 2400

        val (camX, camY) = OrientationHelper.calculateCameraCenter(
            rotation = 0, // Surface.ROTATION_0
            config = config,
            density = density,
            screenW = screenW,
            screenH = screenH
        )

        // Portrait: centered horizontally (540f), Y = (11 * 2.625) + (35 * 2.625 / 2) = 28.875 + 45.9375 = 74.8125
        assertEquals(540f, camX, 1f)
        assertEquals(74.8f, camY, 1f)
    }

    @Test
    fun testLandscapeCoordinates_Rotation90_CameraOnLeft() {
        // Rotated counter-clockwise: Physical top is on the LEFT
        val screenW = 2400
        val screenH = 1080

        val (camX, camY) = OrientationHelper.calculateCameraCenter(
            rotation = 1, // Surface.ROTATION_90
            config = config,
            density = density,
            screenW = screenW,
            screenH = screenH
        )

        // CamX should be near left edge (~74.8f)
        assertEquals(74.8f, camX, 1f)
        // CamY should be vertically centered (1080 / 2 = 540f)
        assertEquals(540f, camY, 1f)
    }

    @Test
    fun testLandscapeCoordinates_Rotation270_CameraOnRight() {
        // Rotated clockwise: Physical top is on the RIGHT
        val screenW = 2400
        val screenH = 1080

        val (camX, camY) = OrientationHelper.calculateCameraCenter(
            rotation = 3, // Surface.ROTATION_270
            config = config,
            density = density,
            screenW = screenW,
            screenH = screenH
        )

        // CamX should be near right edge (2400 - 74.8f = 2325.2f)
        assertEquals(2325.2f, camX, 1f)
        // CamY should be vertically centered (540f)
        assertEquals(540f, camY, 1f)
    }

    @Test
    fun testLandscapeWindowBounds_CenterTop() {
        val screenW = 2400
        val screenH = 1080
        val expectedCollapsedY = ((config.offsetY - 4f).coerceIn(4f, 16f) * density).toInt()
        val expectedExpandedY = (config.offsetY.coerceIn(6f, 20f) * density).toInt()

        val bounds90 = OrientationHelper.calculateWindowBounds(
            rotation = 1, // ROTATION_90
            isExpanded = false,
            config = config,
            density = density,
            screenW = screenW,
            screenH = screenH
        )

        // Rotation 90 collapsed: Centered at the top of the landscaped screen
        assertEquals(0, bounds90.x)
        assertEquals(expectedCollapsedY, bounds90.y)
        assertEquals(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL, bounds90.gravity)

        val bounds270 = OrientationHelper.calculateWindowBounds(
            rotation = 3, // ROTATION_270
            isExpanded = false,
            config = config,
            density = density,
            screenW = screenW,
            screenH = screenH
        )

        // Rotation 270 collapsed: Also centered at the top of the landscaped screen
        assertEquals(0, bounds270.x)
        assertEquals(expectedCollapsedY, bounds270.y)
        assertEquals(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL, bounds270.gravity)

        val expanded90 = OrientationHelper.calculateWindowBounds(
            rotation = 1, // ROTATION_90
            isExpanded = true,
            config = config,
            density = density,
            screenW = screenW,
            screenH = screenH
        )

        // Rotation 90 expanded: Centered horizontally at top of landscaped screen
        assertEquals(0, expanded90.x)
        assertEquals(expectedExpandedY, expanded90.y)
        assertEquals(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL, expanded90.gravity)
    }

    @Test
    fun testLandscapeWindowBounds_AtCameraOptionAnchorsOverCameraCutout() {
        val screenW = 2400
        val screenH = 1080
        val camConfig = config.copy(landscapePosition = "camera")

        val bounds90 = OrientationHelper.calculateWindowBounds(
            rotation = 1, // Camera on LEFT
            isExpanded = false,
            config = camConfig,
            density = density,
            screenW = screenW,
            screenH = screenH
        )
        assertEquals(android.view.Gravity.TOP or android.view.Gravity.START, bounds90.gravity)
        assertEquals(0, bounds90.x)
        assertTrue(bounds90.y in 350..520)

        val bounds270 = OrientationHelper.calculateWindowBounds(
            rotation = 3, // Camera on RIGHT
            isExpanded = false,
            config = camConfig,
            density = density,
            screenW = screenW,
            screenH = screenH
        )
        assertEquals(android.view.Gravity.TOP or android.view.Gravity.START, bounds270.gravity)
        assertTrue(bounds270.x > screenW / 2)
        assertTrue(bounds270.y in 350..520)
    }

    @Test
    fun testPortraitTriplePillBoundsAccommodateBothSideBubblesWithoutClipping() {
        val tripleConfig = CutoutConfig(
            offsetX = 0f,
            offsetY = 9f,
            pillWidth = 104.7f,
            pillHeight = 34f,
            cutoutGap = 49f,
            splitSpacing = 10f,
            secondarySize = 34f,
            enableAutoSplit = false,
            enableTrippleStack = true
        )
        val bounds = OrientationHelper.calculateWindowBounds(
            rotation = 0,
            isExpanded = false,
            config = tripleConfig,
            density = density,
            screenW = 1080,
            screenH = 2392
        )
        // Center max compact pill (49 + 112 = 161dp) + 2 * (10 + 34 + 20)dp = 289dp
        val minRequiredPx = ((49f + 108f + (10f + 34f) * 2f) * density).toInt()
        assertTrue("Expected width >= $minRequiredPx but was ${bounds.width}", bounds.width >= minRequiredPx)
        assertTrue(bounds.width <= 1080)
    }
}
