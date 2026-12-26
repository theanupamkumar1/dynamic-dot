package com.dynamicisland.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CutoutConfigTest {

    @Test
    fun normalizeLandscapePositionKeepsValidModesAndMigratesGamesToDefault() {
        assertEquals("top", CutoutConfig.normalizeLandscapePosition("top"))
        assertEquals(CutoutConfig.DEFAULT_LANDSCAPE_POSITION, CutoutConfig.normalizeLandscapePosition("camera"))
        assertEquals("hide", CutoutConfig.normalizeLandscapePosition("hide"))

        assertEquals(CutoutConfig.DEFAULT_LANDSCAPE_POSITION, CutoutConfig.normalizeLandscapePosition("games"))
        assertEquals(CutoutConfig.DEFAULT_LANDSCAPE_POSITION, CutoutConfig.normalizeLandscapePosition(null))
        assertEquals(CutoutConfig.DEFAULT_LANDSCAPE_POSITION, CutoutConfig.normalizeLandscapePosition("unknown"))
    }
}
