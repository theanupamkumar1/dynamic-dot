package com.dynamicisland.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log

class DynamicIslandApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this

        // 1. Log unhandled exceptions on every thread and always delegate to the system crash handler
        // so background worker failures are never silently swallowed.
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("DynamicIslandApp", "Unhandled exception in thread ${thread.name}: ${throwable.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }

        // 2. Pre-create foreground service notification channels
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "dynamic_island_core_channel",
                "Dynamic Dot Core Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Dynamic Dot running 24/7 seamlessly in background"
                setShowBadge(false)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    companion object {
        lateinit var instance: DynamicIslandApp
            private set
    }
}

