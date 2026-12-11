package com.dynamicisland.app.util

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.ContextCompat

/**
 * Controls Android's floating heads-up notification banners via:
 * 1. Global setting ("heads_up_notifications_enabled") when WRITE_SECURE_SETTINGS is granted, OR
 * 2. CompanionDeviceManager + NotificationListenerService.updateNotificationChannel() (no ADB),
 *    downgrading IMPORTANCE_HIGH channels to IMPORTANCE_DEFAULT and restoring them when turned off.
 */
object NativeHeadsUpHelper {

    const val HEADS_UP_SETTING_KEY = "heads_up_notifications_enabled"
    const val ADB_GRANT_COMMAND =
        "adb shell pm grant com.theanupamkumar.dynamicdot android.permission.WRITE_SECURE_SETTINGS"
    const val ACTION_SYNC_HEADS_UP_CHANNELS = "com.theanupamkumar.dynamicdot.ACTION_SYNC_HEADS_UP_CHANNELS"
    private const val PREFS_CHANNEL_BACKUP = "heads_up_channel_backup"

    private val EXCLUDED_PACKAGES = setOf(
        "com.android.deskclock",
        "com.google.android.deskclock"
    )

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCompanionDeviceAssociation(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cdm.myAssociations.isNotEmpty()
            } else {
                @Suppress("DEPRECATION")
                cdm.associations.isNotEmpty()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun requestCompanionAssociation(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        onAssociated: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onError("Requires Android 8.0 or higher")
            return
        }
        try {
            val cdm = activity.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
            if (cdm == null) {
                onError("Companion Device service unavailable on this device")
                return
            }
            val request = AssociationRequest.Builder().build()
            val callback = object : CompanionDeviceManager.Callback() {
                @Deprecated("Deprecated in Java")
                override fun onDeviceFound(chooserLauncher: IntentSender) {
                    try {
                        launcher.launch(IntentSenderRequest.Builder(chooserLauncher).build())
                    } catch (e: Exception) {
                        onError(e.message ?: "Unable to open device chooser")
                    }
                }

                override fun onAssociationPending(intentSender: IntentSender) {
                    try {
                        launcher.launch(IntentSenderRequest.Builder(intentSender).build())
                    } catch (e: Exception) {
                        onError(e.message ?: "Unable to open device chooser")
                    }
                }

                override fun onAssociationCreated(associationInfo: AssociationInfo) {
                    onAssociated()
                }

                override fun onFailure(error: CharSequence?) {
                    onError(error?.toString()?.takeIf { it.isNotBlank() } ?: "Device association cancelled")
                }
            }
            cdm.associate(request, callback, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            onError(e.message ?: "Unable to start device pairing")
        }
    }

    fun triggerChannelSync(context: Context) {
        try {
            val intent = Intent(ACTION_SYNC_HEADS_UP_CHANNELS).setPackage(context.packageName)
            context.sendBroadcast(intent)
        } catch (_: Exception) {}
    }

    private fun shouldSkipChannel(pkg: String, channel: NotificationChannel): Boolean {
        if (pkg == "com.theanupamkumar.dynamicdot" || pkg == "com.dynamicisland.app" || pkg in EXCLUDED_PACKAGES) return true
        val idLower = channel.id.lowercase()
        val nameLower = channel.name?.toString()?.lowercase() ?: ""
        return idLower.contains("alarm") || nameLower.contains("alarm")
    }

    fun downgradeChannelIfNeeded(
        listener: NotificationListenerService,
        pkg: String,
        user: UserHandle,
        channel: NotificationChannel
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (pkg == listener.packageName || shouldSkipChannel(pkg, channel)) return
        if (channel.importance < NotificationManager.IMPORTANCE_HIGH) return
        if (!hasCompanionDeviceAssociation(listener)) return

        val prefs = listener.getSharedPreferences(PREFS_CHANNEL_BACKUP, Context.MODE_PRIVATE)
        val key = "$pkg|${user.hashCode()}|${channel.id}"
        try {
            if (!prefs.contains(key)) {
                prefs.edit().putInt(key, channel.importance).apply()
            }
            channel.importance = NotificationManager.IMPORTANCE_DEFAULT
            listener.updateNotificationChannel(pkg, user, channel)
        } catch (e: SecurityException) {
            Log.w("DynamicIsland", "updateNotificationChannel SecurityException for $pkg: ${e.message}")
        } catch (e: Exception) {
            Log.w("DynamicIsland", "updateNotificationChannel failed for $pkg: ${e.message}")
        }
    }

    fun syncAllPackagesHeadsUpChannels(
        listener: NotificationListenerService,
        hideNativePopups: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!hasCompanionDeviceAssociation(listener)) return
        val prefs = listener.getSharedPreferences(PREFS_CHANNEL_BACKUP, Context.MODE_PRIVATE)
        val user = Process.myUserHandle()

        if (hideNativePopups) {
            val pm = listener.packageManager
            val packages = try {
                val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val launcherPkgs = pm.queryIntentActivities(launcherIntent, 0)
                    .mapNotNull { it.activityInfo?.packageName }
                val activePkgs = try {
                    listener.activeNotifications?.map { it.packageName }.orEmpty()
                } catch (_: Exception) {
                    emptyList()
                }
                (launcherPkgs + activePkgs).distinct()
            } catch (_: Exception) {
                emptyList()
            }
            val editor = prefs.edit()
            for (pkg in packages) {
                if (pkg == listener.packageName || pkg in EXCLUDED_PACKAGES) continue
                val channels = try {
                    listener.getNotificationChannels(pkg, user)
                } catch (_: Exception) {
                    null
                } ?: continue
                for (ch in channels) {
                    if (ch.importance >= NotificationManager.IMPORTANCE_HIGH && !shouldSkipChannel(pkg, ch)) {
                        val key = "$pkg|${user.hashCode()}|${ch.id}"
                        if (!prefs.contains(key)) {
                            editor.putInt(key, ch.importance)
                        }
                        ch.importance = NotificationManager.IMPORTANCE_DEFAULT
                        try {
                            listener.updateNotificationChannel(pkg, user, ch)
                        } catch (_: Exception) {}
                    }
                }
            }
            editor.apply()
        } else {
            val allEntries = prefs.all.toMap()
            if (allEntries.isEmpty()) return
            val byPkg = mutableMapOf<String, MutableMap<String, Int>>()
            for ((k, v) in allEntries) {
                val origImp = (v as? Int) ?: continue
                val parts = k.split("|", limit = 3)
                if (parts.size == 3) {
                    byPkg.getOrPut(parts[0]) { mutableMapOf() }[parts[2]] = origImp
                }
            }
            for ((pkg, channelMap) in byPkg) {
                val channels = try {
                    listener.getNotificationChannels(pkg, user)
                } catch (_: Exception) {
                    null
                } ?: continue
                for (ch in channels) {
                    val origImp = channelMap[ch.id] ?: continue
                    if (ch.importance != origImp) {
                        ch.importance = origImp
                        try {
                            listener.updateNotificationChannel(pkg, user, ch)
                        } catch (_: Exception) {}
                    }
                }
            }
            prefs.edit().clear().apply()
        }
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
        hasCompanionAssociation: Boolean,
        nativeHeadsUpCurrentlyEnabled: Boolean
    ): String {
        return when {
            hideNativePopups && hasSecurePermission && !nativeHeadsUpCurrentlyEnabled ->
                "Active: Only Dynamic Dot pill pops up (native Android banners hidden; notification shade still receives alerts)"
            hideNativePopups && hasCompanionAssociation ->
                "Active (One-Tap Channel Mode): Native pop-up banners are hidden via Companion Device without ADB"
            hideNativePopups && !hasSecurePermission ->
                "Tap 'Enable One-Tap Mode' below (pick any Bluetooth/Wi-Fi device once) to hide native banners without ADB"
            hideNativePopups ->
                "Tap toggle to hide native Android floating pop-up banners"
            else ->
                "Show both native Android pop-up banners and the Dynamic Dot pill"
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
