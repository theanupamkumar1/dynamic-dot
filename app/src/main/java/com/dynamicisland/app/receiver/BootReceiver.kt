package com.dynamicisland.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Autostart Receiver: AccessibilityService and NotificationListenerService are rebound by Android
 * automatically on boot/package replace when enabled.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // No-op: overlay is hosted by IslandAccessibilityService.
    }
}
