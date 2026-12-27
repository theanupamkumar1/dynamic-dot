package com.dynamicisland.app

import android.app.Application
import android.util.Log

class DynamicIslandApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Log unhandled exceptions on every thread and always delegate to the system crash handler
        // so background worker failures are never silently swallowed.
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("DynamicIslandApp", "Unhandled exception in thread ${thread.name}: ${throwable.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        lateinit var instance: DynamicIslandApp
            private set
    }
}

