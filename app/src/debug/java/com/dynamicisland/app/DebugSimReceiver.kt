package com.dynamicisland.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dynamicisland.app.bridge.IslandBridgeClient
import com.dynamicisland.app.bridge.IslandBridgeProvider

class DebugSimReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val arg = intent?.getStringExtra("arg") ?: return
        IslandBridgeClient.call(
            context.applicationContext,
            IslandBridgeProvider.METHOD_TRIGGER_SIM,
            arg = arg
        )
    }
}
