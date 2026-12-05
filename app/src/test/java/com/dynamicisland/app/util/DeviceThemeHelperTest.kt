package com.dynamicisland.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceThemeHelperTest {

    @Test
    fun `isNothingDevice detects Nothing hardware and Nothing OS properties`() {
        assertTrue(
            DeviceThemeHelper.isNothingDevice(
                manufacturer = "Nothing",
                brand = "Nothing",
                fingerprint = "Nothing/GalagaIND/Galaga:16/BP2A.250605.031.A3/2606151653:user/release-keys",
                displayId = "B4.1-260615-1653",
                nothingFeatureProp = ""
            )
        )
        assertTrue(
            DeviceThemeHelper.isNothingDevice(
                manufacturer = "Qualcomm",
                brand = "Custom",
                fingerprint = "custom/build",
                displayId = "1.0",
                nothingFeatureProp = "0xe24800001004458438"
            )
        )
    }

    @Test
    fun `isNothingDevice returns false for non-Nothing devices`() {
        assertFalse(
            DeviceThemeHelper.isNothingDevice(
                manufacturer = "Google",
                brand = "google",
                fingerprint = "google/panther/panther:15/AP3A",
                displayId = "AP3A.241005.015",
                nothingFeatureProp = ""
            )
        )
    }
}
