package com.dynamicisland.app.util

import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.model.CutoutPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CutoutDetectionHelperTest {

    @Test
    fun computeFit_centerCameraPunchHole_snapsToZeroOffsetX() {
        // 1080px screen, density 2.625, real punch hole around x=518..562, y=47..90 (centerY=68.5px)
        val fit = CutoutDetectionHelper.computeFitFromCutoutRects(
            screenWidthPx = 1080,
            density = 2.625f,
            rects = listOf(CutoutRectPx(left = 518, top = 47, right = 562, bottom = 90))
        )
        assertEquals(CutoutPosition.CENTER_PUNCH_HOLE, fit.position)
        assertEquals(0f, fit.offsetX, 0.01f)
        assertEquals(9f, fit.offsetY, 0.01f)
        assertEquals(34f, fit.pillHeight, 0.01f)
        assertTrue(fit.pillWidth >= 96f)
    }

    @Test
    fun computeFit_leftPunchHole_setsNegativeOffsetAndLeftPosition() {
        val fit = CutoutDetectionHelper.computeFitFromCutoutRects(
            screenWidthPx = 1080,
            density = 3.0f,
            rects = listOf(CutoutRectPx(left = 60, top = 30, right = 132, bottom = 102))
        )
        assertEquals(CutoutPosition.LEFT_PUNCH_HOLE, fit.position)
        assertTrue(fit.offsetX < -30f)
    }

    @Test
    fun computeFit_halfCenterBoundingRect_snapsToCenterZeroAndCompactHeight() {
        // Simulates Nothing A001 DisplayCutout boundingRect Rect(454, 0, 540, 126) on 1080px screen
        val fit = CutoutDetectionHelper.computeFitFromCutoutRects(
            screenWidthPx = 1080,
            density = 2.625f,
            rects = listOf(CutoutRectPx(left = 454, top = 0, right = 540, bottom = 126))
        )
        assertEquals(CutoutPosition.CENTER_PUNCH_HOLE, fit.position)
        assertEquals(0f, fit.offsetX, 0.01f)
        assertEquals(9f, fit.offsetY, 0.01f)
        assertTrue(fit.pillHeight in 30f..38f)
    }

    @Test
    fun experienceModes_applyDistinctBehaviorProfiles() {
        val base = CutoutConfig()
        val minimal = ExperienceModeHelper.applyMode(base, ExperienceModeHelper.MODE_MINIMAL)
        assertFalse(minimal.dynamicWaveColor)
        assertEquals("expand", minimal.animationStyle)
        assertEquals(2, minimal.pillTimeoutSeconds)

        val expressive = ExperienceModeHelper.applyMode(base, ExperienceModeHelper.MODE_EXPRESSIVE)
        assertTrue(expressive.autoExpandNotifications)
        assertTrue(expressive.dynamicWaveColor)
        assertEquals("spring", expressive.animationStyle)
        assertFalse(expressive.hideInForeground)
    }

    @Test
    fun computeFit_widePillCutout_scalesCutoutGapAndWidthProportionally() {
        // 1200px wide screen, density 3.0, dual-camera pill cutout 180px (60dp) wide x 60px (20dp) tall
        val fit = CutoutDetectionHelper.computeFitFromCutoutRects(
            screenWidthPx = 1200,
            density = 3.0f,
            rects = listOf(CutoutRectPx(left = 510, top = 36, right = 690, bottom = 96))
        )
        assertEquals(CutoutPosition.PILL_CUTOUT, fit.position)
        assertEquals(0f, fit.offsetX, 0.01f)
        assertTrue(fit.cutoutGap >= 76f)
        assertTrue(fit.pillWidth >= fit.cutoutGap + 60f)
    }
}
