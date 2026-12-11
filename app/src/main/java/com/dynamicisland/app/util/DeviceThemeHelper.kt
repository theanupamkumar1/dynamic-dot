package com.dynamicisland.app.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.dynamicisland.app.model.IslandTheme

object DeviceThemeHelper {

    private const val ALIAS_REGULAR_SUFFIX = ".LauncherRegular"
    private const val ALIAS_DOT_MATRIX_SUFFIX = ".LauncherDotMatrix"

    fun isNothingDevice(
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty(),
        fingerprint: String = Build.FINGERPRINT.orEmpty(),
        displayId: String = Build.DISPLAY.orEmpty(),
        nothingFeatureProp: String = readSystemProp("ro.build.nothing.feature.base")
    ): Boolean {
        if (nothingFeatureProp.isNotBlank()) return true
        return manufacturer.contains("nothing", ignoreCase = true) ||
            brand.contains("nothing", ignoreCase = true) ||
            fingerprint.contains("nothing", ignoreCase = true) ||
            displayId.startsWith("Nothing", ignoreCase = true)
    }

    fun defaultThemeForDevice(): IslandTheme {
        return if (isNothingDevice()) IslandTheme.NOTHING else IslandTheme.REGULAR
    }

    fun syncLauncherIcon(context: Context, theme: IslandTheme) {
        try {
            val pm = context.packageManager
            val regularCn = ComponentName(context.packageName, "${context.packageName}$ALIAS_REGULAR_SUFFIX")
            val nothingCn = ComponentName(context.packageName, "${context.packageName}$ALIAS_DOT_MATRIX_SUFFIX")

            val wantNothing = theme == IslandTheme.NOTHING
            val enableCn = if (wantNothing) nothingCn else regularCn
            val disableCn = if (wantNothing) regularCn else nothingCn

            if (pm.getComponentEnabledSetting(enableCn) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    enableCn,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            if (pm.getComponentEnabledSetting(disableCn) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    disableCn,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (_: Exception) {
            // Safe no-op if alias is missing in test environments
        }
    }

    private fun readSystemProp(key: String): String {
        return try {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java, String::class.java)
            (get.invoke(null, key, "") as? String).orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
