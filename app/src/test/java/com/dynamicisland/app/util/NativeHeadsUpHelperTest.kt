package com.dynamicisland.app.util

import org.junit.Assert.assertTrue
import org.junit.Test

class NativeHeadsUpHelperTest {

    @Test
    fun resolveSummary_reflectsActiveSuppressionWhenPermitted() {
        val text = NativeHeadsUpHelper.resolveSummary(
            hideNativePopups = true,
            hasSecurePermission = true,
            nativeHeadsUpCurrentlyEnabled = false,
            hasCompanionAssociation = false
        )
        assertTrue(text.contains("Active", ignoreCase = true))
        assertTrue(text.contains("hidden", ignoreCase = true))
    }

    @Test
    fun resolveSummary_explainsAdbOrPerAppFallbackWhenPermissionMissing() {
        val text = NativeHeadsUpHelper.resolveSummary(
            hideNativePopups = true,
            hasSecurePermission = false,
            nativeHeadsUpCurrentlyEnabled = true,
            hasCompanionAssociation = false
        )
        assertTrue(text.contains("ADB", ignoreCase = true))
        assertTrue(text.contains("Pop on screen", ignoreCase = true))
    }

    @Test
    fun resolveSummary_showsDualPopupChoiceWhenDisabled() {
        val text = NativeHeadsUpHelper.resolveSummary(
            hideNativePopups = false,
            hasSecurePermission = true,
            nativeHeadsUpCurrentlyEnabled = true,
            hasCompanionAssociation = false
        )
        assertTrue(text.contains("both", ignoreCase = true))
    }
}
