package com.dynamicisland.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.service.IslandOverlayService
import com.dynamicisland.app.ui.settings.SettingsScreen

class MainActivity : ComponentActivity() {

    private lateinit var settingsRepo: SettingsRepository
    private val stateManager = IslandStateManager.instance
    private var requestedRuntimePermsThisSession = false
    private var showRuntimePermIntro by mutableStateOf(false)
    private var hasHandledRuntimePermIntro by mutableStateOf(false)

    private val runtimePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            hasHandledRuntimePermIntro = true
            if (results.values.any { it } && settingsRepo.isServiceActiveFlow.value && Settings.canDrawOverlays(this)) {
                // Restart/notify overlay service so newly granted Telephony / Bluetooth monitors attach immediately
                startOverlayService()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        stateManager.attachIpcContext(applicationContext)
        settingsRepo = SettingsRepository.getInstance(this)
        val missingRuntimePerms = getMissingHardwareAndCallPermissions()
        if (missingRuntimePerms.isNotEmpty()) {
            showRuntimePermIntro = true
        } else {
            hasHandledRuntimePermIntro = true
        }

        if (settingsRepo.isServiceActiveFlow.value && Settings.canDrawOverlays(this)) {
            startOverlayService()
        }

        setContent {
            val currentMissing = getMissingHardwareAndCallPermissions()
            SettingsScreen(
                settingsRepo = settingsRepo,
                stateManager = stateManager,
                showRuntimePermIntro = showRuntimePermIntro && currentMissing.isNotEmpty(),
                hasHandledRuntimePermIntro = hasHandledRuntimePermIntro,
                needsBluetoothPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    Manifest.permission.BLUETOOTH_CONNECT in currentMissing,
                needsPhonePermissions = Manifest.permission.READ_PHONE_STATE in currentMissing ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Manifest.permission.ANSWER_PHONE_CALLS in currentMissing),
                onContinueRuntimePermissions = {
                    showRuntimePermIntro = false
                    requestMissingHardwareAndCallPermissionsOnce()
                },
                onDismissRuntimePermissions = {
                    showRuntimePermIntro = false
                    hasHandledRuntimePermIntro = true
                },
                onStartService = {
                    if (getMissingHardwareAndCallPermissions().isNotEmpty() && !requestedRuntimePermsThisSession) {
                        showRuntimePermIntro = true
                    }
                    startOverlayService()
                },
                onStopService = { stopOverlayService() }
            )
        }
    }

    private fun getMissingHardwareAndCallPermissions(): List<String> {
        return buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
    }

    private fun requestMissingHardwareAndCallPermissionsOnce() {
        if (requestedRuntimePermsThisSession) return
        val needed = getMissingHardwareAndCallPermissions()

        if (needed.isNotEmpty()) {
            requestedRuntimePermsThisSession = true
            try {
                runtimePermissionLauncher.launch(needed.toTypedArray())
            } catch (_: Exception) {
                hasHandledRuntimePermIntro = true
            }
        } else {
            hasHandledRuntimePermIntro = true
        }
    }

    override fun onResume() {
        super.onResume()
        settingsRepo.syncFromBridge()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val component = android.content.ComponentName(this, com.dynamicisland.app.service.IslandNotificationListener::class.java)
                android.service.notification.NotificationListenerService.requestRebind(component)
            }
        } catch (_: Exception) {}

        if (settingsRepo.isServiceActiveFlow.value && Settings.canDrawOverlays(this)) {
            startOverlayService()
        }
    }

    override fun onPause() {
        super.onPause()
        stateManager.removeTask("calibration_task")
        stateManager.removeTask("secondary_calibration_task")
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            // Defer launcher icon alias switching until user leaves MainActivity so Android's
            // PackageManager never force-closes the app mid-session when toggling themes.
            settingsRepo.syncFromBridge()
            com.dynamicisland.app.util.DeviceThemeHelper.syncLauncherIcon(
                applicationContext,
                settingsRepo.configFlow.value.theme
            )
        }
    }

    private fun startOverlayService() {
        if (!Settings.canDrawOverlays(this)) return

        val intent = Intent(this, IslandOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopOverlayService() {
        val intent = Intent(this, IslandOverlayService::class.java)
        stopService(intent)
    }
}
