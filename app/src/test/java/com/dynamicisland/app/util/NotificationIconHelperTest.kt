package com.dynamicisland.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationIconHelperTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int {
        return ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }

    @Test
    fun identicalIconGrids_areDetectedAsSimilar() {
        val gridSize = 16
        val iconA = IntArray(gridSize * gridSize) { argb(255, 92, 46, 204) }
        val iconB = IntArray(gridSize * gridSize) { argb(255, 94, 48, 200) }
        assertTrue(NotificationIconHelper.areScaledGridsSimilar(iconA, iconB, gridSize))
    }

    @Test
    fun sameCenterLogoWithDifferentOuterPadding_isDetectedAsSimilar() {
        val gridSize = 16
        val fullSquare = IntArray(gridSize * gridSize) { argb(255, 92, 46, 204) }
        val paddedCircle = IntArray(gridSize * gridSize) { idx ->
            val x = idx % gridSize
            val y = idx / gridSize
            if (x in 3..12 && y in 3..12) argb(255, 92, 46, 204) else argb(0, 0, 0, 0)
        }
        assertTrue(NotificationIconHelper.areScaledGridsSimilar(fullSquare, paddedCircle, gridSize))
    }

    @Test
    fun distinctContactAvatarAndAppIcon_areNotDetectedAsSimilar() {
        val gridSize = 16
        val contactPhoto = IntArray(gridSize * gridSize) { idx ->
            val y = idx / gridSize
            if (y < 8) argb(255, 230, 180, 150) else argb(255, 40, 45, 60)
        }
        val whatsappIcon = IntArray(gridSize * gridSize) { argb(255, 37, 211, 102) }
        assertFalse(NotificationIconHelper.areScaledGridsSimilar(contactPhoto, whatsappIcon, gridSize))
    }

    @Test
    fun transparentMonochromeMask_detectsBlackManeuverArrowAndRejectsOpaqueColorfulBadge() {
        val gridSize = 16
        val blackArrowOnTransparent = IntArray(gridSize * gridSize) { idx ->
            val x = idx % gridSize
            val y = idx / gridSize
            if (x in 6..9 && y in 3..12) argb(255, 0, 0, 0) else argb(0, 0, 0, 0)
        }
        assertTrue(NotificationIconHelper.isScaledGridTransparentMonochrome(blackArrowOnTransparent))

        val opaqueBlueBadge = IntArray(gridSize * gridSize) { argb(255, 10, 132, 255) }
        assertFalse(NotificationIconHelper.isScaledGridTransparentMonochrome(opaqueBlueBadge))
    }
}
