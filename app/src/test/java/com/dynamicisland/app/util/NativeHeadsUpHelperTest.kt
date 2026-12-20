package com.dynamicisland.app.util

import org.junit.Assert.assertTrue
import org.junit.Test

class NativeHeadsUpHelperTest {

    @Test
    fun resolveSummary_reflectsActiveSuppressionWhenAssociated() {
        val text = NativeHeadsUpHelper.resolveSummary(
            hideNativePopups = true,
            hasCompanionAssociation = true
        )
        assertTrue(text.contains("Active", ignoreCase = true))
        assertTrue(text.contains("hidden", ignoreCase = true))
    }

    @Test
    fun resolveSummary_promptsOneTapModeWhenAssociationMissing() {
        val text = NativeHeadsUpHelper.resolveSummary(
            hideNativePopups = true,
            hasCompanionAssociation = false
        )
        assertTrue(text.contains("One-Tap Mode", ignoreCase = true))
    }

    @Test
    fun resolveSummary_showsDualPopupChoiceWhenDisabled() {
        val text = NativeHeadsUpHelper.resolveSummary(
            hideNativePopups = false,
            hasCompanionAssociation = false
        )
        assertTrue(text.contains("both", ignoreCase = true))
    }
}
