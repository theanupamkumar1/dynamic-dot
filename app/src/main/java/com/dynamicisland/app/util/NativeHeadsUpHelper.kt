package com.dynamicisland.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Controls Android's global floating heads-up notification banners ("heads_up_notifications_enabled")
 * when WRITE_SECURE_SETTINGS has been granted once via ADB, and provides a one-tap shortcut to
 * system per-app notification settings when running without ADB grant.
 */
object NativeHeadsUpHelper {

    const val HEADS_UP_SETTING_KEY = "heads_up_notifications_enabled"
    const val ADB_GRANT_COMMAND =
        "adb shell pm grant com.dynamicisland.app android.permission.WRITE_SECURE_SETTINGS"

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isNativeHeadsUpEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(context.contentResolver, HEADS_UP_SETTING_KEY, 1) != 0
        } catch (_: Exception) {
            true
        }
    }

    fun applyNativeHeadsUpChoice(context: Context, hideNativePopups: Boolean): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        return try {
            Settings.Global.putInt(
                context.contentResolver,
                HEADS_UP_SETTING_KEY,
                if (hideNativePopups) 0 else 1
            )
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun resolveSummary(
        hideNativePopups: Boolean,
        hasSecurePermission: Boolean,
        nativeHeadsUpCurrentlyEnabled: Boolean
    ): String {
        return when {
            hideNativePopups && hasSecurePermission && !nativeHeadsUpCurrentlyEnabled ->
                "Active: Only Dynamic Island pill pops up (native Android banners hidden; notification shade still receives alerts)"
            hideNativePopups && !hasSecurePermission ->
                "Needs one-time ADB permission (or turn off 'Pop on screen' in Android App Settings below) to hide native banners"
            hideNativePopups ->
                "Tap toggle to hide native Android floating pop-up banners"
            else ->
                "Show both native Android pop-up banners and the Dynamic Island pill"
        }
    }

    fun openSystemNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {}
        }
    }
}
