package com.dynamicisland.app.receiver

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.NotificationManager
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.net.ConnectivityManager
import android.net.NetworkInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.BluetoothAlert
import com.dynamicisland.app.model.CallTask
import com.dynamicisland.app.model.ChargingAlert
import com.dynamicisland.app.model.DndAlert
import com.dynamicisland.app.model.EarbudsTask
import com.dynamicisland.app.model.FaceUnlockAlert
import com.dynamicisland.app.model.FlashlightAlert
import com.dynamicisland.app.model.FlightModeAlert
import com.dynamicisland.app.model.HotspotTask
import com.dynamicisland.app.model.RingerAlert
import com.dynamicisland.app.model.RingerState
import com.dynamicisland.app.model.VoiceRecordingTask
import com.dynamicisland.app.model.WifiAlert
import com.dynamicisland.app.util.FaceUnlockTracker

class HardwareEventReceiver(
    private val stateManager: IslandStateManager,
    private val onScreenLockStateChanged: (isInteractiveAndUnlocked: Boolean) -> Unit
) : BroadcastReceiver() {

    private var lastBatteryLevel = -1
    private var lastChargingState = false
    private var audioRecordingCallback: AudioManager.AudioRecordingCallback? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var torchCallback: CameraManager.TorchCallback? = null
    private var cameraAvailabilityCallback: CameraManager.AvailabilityCallback? = null
    private var telephonyCallback: Any? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val knownAudioDeviceIds = mutableSetOf<Int>()
    private val torchStateByCamera = mutableMapOf<String, Boolean>()
    private val frontCameraIds = mutableSetOf<String>()
    private val initialFrontCameraReported = mutableSetOf<String>()
    private val faceUnlockTracker = FaceUnlockTracker()
    private val faceCheckToken = Any()
    private val unlockSyncToken = Any()
    @Volatile private var activeTorchCameraId: String? = null
    @Volatile private var lastCallState: Int = TelephonyManager.CALL_STATE_IDLE
    @Volatile private var lastDeviceLocked: Boolean? = null
    @Volatile private var lastInteractive: Boolean? = null

    fun registerExtraMonitors(context: Context) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && am != null) {
            try {
                val cb = object : AudioManager.AudioRecordingCallback() {
                    override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
                        val hasCallOrRec = stateManager.hasActiveCallOrNotificationRecorder()
                        val inVoiceOrVoipCall = try {
                            am.mode == AudioManager.MODE_IN_COMMUNICATION || am.mode == AudioManager.MODE_IN_CALL
                        } catch (_: Exception) {
                            false
                        }
                        val active = !configs.isNullOrEmpty() && !hasCallOrRec && !inVoiceOrVoipCall
                        if (active) {
                            if (activeMicRecording.compareAndSet(false, true)) {
                                stateManager.postTask(
                                    VoiceRecordingTask(
                                        id = "mic_recording_task",
                                        durationSeconds = 0L,
                                        isRecording = true,
                                        autoDismissSeconds = null
                                    )
                                )
                            }
                        } else if (activeMicRecording.compareAndSet(true, false)) {
                            stateManager.removeTask("mic_recording_task")
                        }
                    }
                }
                audioRecordingCallback = cb
                am.registerAudioRecordingCallback(cb, mainHandler)
            } catch (_: Exception) {}
        }

        if (am != null) {
            registerAudioDeviceMonitor(appContext, am)
            registerCallAudioControls(appContext, am)
        }
        registerTorchMonitor(appContext)
        registerFaceUnlockMonitor(appContext)
        registerCallStateMonitor(appContext, am)
        registerHotspotTurnOffControl(appContext)

        // Seed baseline states so the very first hardware toggle (Silent/Vibrate/Ring, DND, Wi-Fi) invokes the pill.
        seedInitialToggleBaselines(appContext, am)

        // Sync initial hotspot state safely
        checkInitialHotspotState(appContext)
    }

    private fun seedInitialToggleBaselines(context: Context, am: AudioManager?) {
        if (lastRingerState == null && am != null) {
            lastRingerState = mapRingerState(am.ringerMode)
        }
        if (lastInterruptionFilter == -1) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null) {
                lastInterruptionFilter = nm.currentInterruptionFilter
            }
        }
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (lastWifiState == -1 && wm != null) {
            lastWifiState = wm.wifiState
        }
        if (lastWifiConnected == null) {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val onWifi = try {
                val active = cm?.activeNetwork
                val caps = cm?.getNetworkCapabilities(active)
                caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
            } catch (_: Exception) {
                false
            }
            lastWifiConnected = onWifi
        }
        val km = context.applicationContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        lastDeviceLocked = isDeviceCurrentlyLocked(km)
        lastInteractive = pm?.isInteractive ?: true
    }

    fun unregisterExtraMonitors(context: Context) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            audioRecordingCallback?.let { cb ->
                try {
                    am?.unregisterAudioRecordingCallback(cb)
                } catch (_: Exception) {}
                audioRecordingCallback = null
            }
        }
        audioDeviceCallback?.let { cb ->
            try {
                am?.unregisterAudioDeviceCallback(cb)
            } catch (_: Exception) {}
            audioDeviceCallback = null
        }
        torchCallback?.let { cb ->
            try {
                val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                cm?.unregisterTorchCallback(cb)
            } catch (_: Exception) {}
            torchCallback = null
        }
        cameraAvailabilityCallback?.let { cb ->
            try {
                val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                cm?.unregisterAvailabilityCallback(cb)
            } catch (_: Exception) {}
            cameraAvailabilityCallback = null
        }
        mainHandler.removeCallbacksAndMessages(faceCheckToken)
        mainHandler.removeCallbacksAndMessages(unlockSyncToken)
        faceUnlockTracker.reset()
        unregisterCallStateMonitor(appContext)
    }

    private fun registerAudioDeviceMonitor(context: Context, am: AudioManager) {
        try {
            val initialOutputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            knownAudioDeviceIds.clear()
            val initialEarphones = initialOutputs.filter { isEarphoneAudioDevice(it) }
            initialEarphones.forEach { knownAudioDeviceIds.add(it.id) }
            stateManager.setEarphoneConnected(initialEarphones.isNotEmpty())
            syncCallAudioState(am)

            val cb = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                    val currentEarphones = try {
                        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { isEarphoneAudioDevice(it) }
                    } catch (_: Exception) {
                        emptyList()
                    }
                    stateManager.setEarphoneConnected(currentEarphones.isNotEmpty())
                    syncCallAudioState(am)

                    val newlyAdded = addedDevices.filter {
                        isEarphoneAudioDevice(it) && knownAudioDeviceIds.add(it.id)
                    }
                    if (newlyAdded.isNotEmpty()) {
                        val preferred = newlyAdded.firstOrNull { isBluetoothAudioType(it.type) }
                            ?: newlyAdded.first()
                        val rawName = preferred.productName?.toString()?.trim()
                        val deviceName = if (!rawName.isNullOrBlank() && !rawName.equals(Build.MODEL, ignoreCase = true)) {
                            rawName
                        } else if (isBluetoothAudioType(preferred.type)) {
                            "Earbuds"
                        } else {
                            "Wired Earphones"
                        }
                        val battery = if (isBluetoothAudioType(preferred.type)) {
                            findConnectedBluetoothBattery(context, deviceName)
                        } else {
                            null
                        }
                        if (shouldEmit("audio_ear_$deviceName", 1800L)) {
                            stateManager.postTask(
                                EarbudsTask(
                                    deviceName = deviceName,
                                    overallBattery = battery,
                                    isConnected = true
                                )
                            )
                        }
                    }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                    var hadEarphoneRemoved = false
                    removedDevices.forEach { dev ->
                        if (knownAudioDeviceIds.remove(dev.id) && isEarphoneAudioDevice(dev)) {
                            hadEarphoneRemoved = true
                        }
                    }
                    val remaining = try {
                        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { isEarphoneAudioDevice(it) }
                    } catch (_: Exception) {
                        emptyList()
                    }
                    stateManager.setEarphoneConnected(remaining.isNotEmpty())
                    syncCallAudioState(am)

                    if (hadEarphoneRemoved && remaining.isEmpty()) {
                        stateManager.removeTask("earbuds_task")
                    }
                }
            }
            audioDeviceCallback = cb
            am.registerAudioDeviceCallback(cb, mainHandler)
        } catch (_: Exception) {}
    }

    private fun isBluetoothAudioType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
            return true
        }
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
    }

    private fun isEarphoneAudioDevice(info: AudioDeviceInfo): Boolean {
        if (isBluetoothAudioType(info.type)) return true
        return info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            info.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && info.type == AudioDeviceInfo.TYPE_HEARING_AID)
    }

    @SuppressLint("MissingPermission")
    private fun findConnectedBluetoothBattery(context: Context, nameHint: String): Int? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val bonded = bm?.adapter?.bondedDevices ?: return null
            val match = bonded.firstOrNull { dev ->
                val n = try { dev.name } catch (_: SecurityException) { null }
                !n.isNullOrBlank() && (n.equals(nameHint, ignoreCase = true) || n.contains(nameHint, ignoreCase = true) || nameHint.contains(n, ignoreCase = true))
            }
            safeBatteryLevel(match)
        } catch (_: Exception) {
            null
        }
    }

    private fun getTorchStrengthInfo(cm: CameraManager, cameraId: String): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1 to 1
        return try {
            val max = cm.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            val current = if (max > 1) cm.getTorchStrengthLevel(cameraId).coerceIn(1, max) else 1
            current to max
        } catch (_: Exception) {
            1 to 1
        }
    }

    private fun registerTorchMonitor(context: Context) {
        try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            torchStateByCamera.clear()
            val cb = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    val hadKnownState = torchStateByCamera.containsKey(cameraId)
                    val previous = torchStateByCamera.put(cameraId, enabled)
                    if (!hadKnownState) {
                        if (enabled) {
                            activeTorchCameraId = cameraId
                            val (level, max) = getTorchStrengthInfo(cm, cameraId)
                            stateManager.postTask(
                                FlashlightAlert(
                                    isEnabled = true,
                                    autoDismissSeconds = null,
                                    strengthLevel = level,
                                    maxStrengthLevel = max
                                )
                            )
                        }
                        return
                    }
                    if (previous == enabled) return
                    if (enabled) {
                        activeTorchCameraId = cameraId
                        if (shouldEmit("torch_on", 600L)) {
                            val (level, max) = getTorchStrengthInfo(cm, cameraId)
                            stateManager.postTask(
                                FlashlightAlert(
                                    isEnabled = true,
                                    autoDismissSeconds = null,
                                    strengthLevel = level,
                                    maxStrengthLevel = max
                                )
                            )
                        }
                    } else {
                        if (activeTorchCameraId == cameraId) {
                            activeTorchCameraId = null
                        }
                        if (torchStateByCamera.values.none { it }) {
                            stateManager.removeTask("flashlight_alert")
                        }
                    }
                }

                override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                    if (torchStateByCamera[cameraId] != true) return
                    activeTorchCameraId = cameraId
                    val (_, max) = getTorchStrengthInfo(cm, cameraId)
                    stateManager.postTask(
                        FlashlightAlert(
                            isEnabled = true,
                            autoDismissSeconds = null,
                            strengthLevel = newStrengthLevel.coerceIn(1, max.coerceAtLeast(1)),
                            maxStrengthLevel = max.coerceAtLeast(1)
                        )
                    )
                }

                override fun onTorchModeUnavailable(cameraId: String) {
                    if (torchStateByCamera.put(cameraId, false) == true && torchStateByCamera.values.none { it }) {
                        stateManager.removeTask("flashlight_alert")
                    }
                }
            }
            torchCallback = cb
            cm.registerTorchCallback(cb, mainHandler)

            stateManager.onTorchTurnOff = {
                try {
                    val camId = activeTorchCameraId ?: cm.cameraIdList.firstOrNull { id ->
                        cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    }
                    if (camId != null) {
                        cm.setTorchMode(camId, false)
                    }
                } catch (_: Exception) {}
                stateManager.removeTask("flashlight_alert")
            }

            stateManager.onTorchStrengthChange = { requestedLevel ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    try {
                        val camId = activeTorchCameraId ?: cm.cameraIdList.firstOrNull { id ->
                            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                        }
                        if (camId != null) {
                            val max = cm.getCameraCharacteristics(camId)
                                .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                            if (max > 1) {
                                val clamped = requestedLevel.coerceIn(1, max)
                                cm.turnOnTorchWithStrengthLevel(camId, clamped)
                                stateManager.postTask(
                                    FlashlightAlert(
                                        isEnabled = true,
                                        autoDismissSeconds = null,
                                        strengthLevel = clamped,
                                        maxStrengthLevel = max
                                    )
                                )
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}
    }

    private fun isFaceUnlockWidgetEnabled(context: Context): Boolean {
        return try {
            SettingsRepository.getInstance(context.applicationContext).configFlow.value.enableFaceUnlock
        } catch (_: Exception) {
            true
        }
    }

    fun onFastKeyguardDismissed(context: Context) {
        mainHandler.removeCallbacksAndMessages(faceCheckToken)
        if (!isFaceUnlockWidgetEnabled(context)) {
            faceUnlockTracker.reset()
            stateManager.removeTask("face_unlock_alert")
            return
        }
        val hasFingerprint = try {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        } catch (_: Exception) {
            false
        }
        applyFaceUnlockAction(faceUnlockTracker.onKeyguardDismissed(hasFingerprint))
    }

    private fun applyFaceUnlockAction(action: FaceUnlockTracker.Action) {
        when (action) {
            FaceUnlockTracker.Action.SHOW_SCANNING -> {
                onScreenLockStateChanged(true)
                if (shouldEmit("face_scan", 900L)) {
                    stateManager.postTask(
                        FaceUnlockAlert(
                            isUnlocking = true,
                            isError = false,
                            autoDismissSeconds = 4L,
                            unlockMethod = com.dynamicisland.app.model.UnlockMethod.FACE
                        )
                    )
                }
            }
            FaceUnlockTracker.Action.SHOW_UNLOCKED -> {
                if (shouldEmit("face_unlocked", 900L)) {
                    stateManager.postTask(
                        FaceUnlockAlert(
                            isUnlocking = false,
                            isError = false,
                            autoDismissSeconds = 2L,
                            unlockMethod = com.dynamicisland.app.model.UnlockMethod.FACE
                        )
                    )
                }
            }
            FaceUnlockTracker.Action.SHOW_FINGERPRINT_UNLOCKED -> {
                if (shouldEmit("fp_unlocked", 900L)) {
                    stateManager.postTask(
                        FaceUnlockAlert(
                            isUnlocking = false,
                            isError = false,
                            autoDismissSeconds = 2L,
                            unlockMethod = com.dynamicisland.app.model.UnlockMethod.FINGERPRINT
                        )
                    )
                }
            }
            FaceUnlockTracker.Action.SHOW_ERROR -> {
                if (shouldEmit("face_error", 900L)) {
                    stateManager.postTask(
                        FaceUnlockAlert(
                            isUnlocking = false,
                            isError = true,
                            autoDismissSeconds = 2L
                        )
                    )
                }
            }
            FaceUnlockTracker.Action.DISMISS -> {
                stateManager.removeTask("face_unlock_alert")
            }
            FaceUnlockTracker.Action.NONE -> {}
        }
    }

    private fun isDeviceCurrentlyLocked(km: KeyguardManager?): Boolean {
        if (km == null) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            km.isDeviceLocked
        } else {
            km.isKeyguardLocked
        }
    }

    private fun scheduleUnlockSyncChecks(context: Context) {
        val appContext = context.applicationContext
        mainHandler.removeCallbacksAndMessages(unlockSyncToken)
        val delays = longArrayOf(0L, 100L, 300L, 700L, 1500L)
        delays.forEach { delayMs ->
            mainHandler.postAtTime(
                { checkDeviceUnlockTransition(appContext) },
                unlockSyncToken,
                android.os.SystemClock.uptimeMillis() + delayMs
            )
        }
    }

    private fun checkDeviceUnlockTransition(context: Context) {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isLocked = isDeviceCurrentlyLocked(km)
        val isInteractive = pm?.isInteractive ?: true
        val wasLocked = lastDeviceLocked
        lastDeviceLocked = isLocked
        lastInteractive = isInteractive

        if (wasLocked == true && !isLocked && isInteractive) {
            mainHandler.removeCallbacksAndMessages(unlockSyncToken)
            onScreenLockStateChanged(true)
            onFastKeyguardDismissed(context)
        } else if (isLocked && wasLocked != true) {
            faceUnlockTracker.onLockedObserved()
            onScreenLockStateChanged(false)
        }
    }

    private fun registerFaceUnlockMonitor(context: Context) {
        try {
            val appContext = context.applicationContext
            val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val km = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            frontCameraIds.clear()
            initialFrontCameraReported.clear()
            cm.cameraIdList.forEach { id ->
                try {
                    val facing = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
                    if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                        frontCameraIds.add(id)
                    }
                } catch (_: Exception) {}
            }
            if (frontCameraIds.isEmpty()) return

            val cb = object : CameraManager.AvailabilityCallback() {
                override fun onCameraUnavailable(cameraId: String) {
                    if (!frontCameraIds.contains(cameraId)) return
                    initialFrontCameraReported.add(cameraId)
                    if (!isFaceUnlockWidgetEnabled(appContext)) return
                    mainHandler.removeCallbacksAndMessages(faceCheckToken)
                    val interactive = pm?.isInteractive ?: true
                    val action = faceUnlockTracker.onFrontCameraUnavailable(
                        nowMs = System.currentTimeMillis(),
                        isKeyguardLocked = km.isKeyguardLocked,
                        isInteractive = interactive
                    )
                    applyFaceUnlockAction(action)
                }

                override fun onCameraAvailable(cameraId: String) {
                    if (!frontCameraIds.contains(cameraId)) return
                    initialFrontCameraReported.add(cameraId)
                    if (!isFaceUnlockWidgetEnabled(appContext)) return
                    mainHandler.removeCallbacksAndMessages(faceCheckToken)
                    val immediateAction = faceUnlockTracker.onFrontCameraAvailable(
                        nowMs = System.currentTimeMillis(),
                        isKeyguardLocked = km.isKeyguardLocked,
                        isInteractive = pm?.isInteractive ?: true
                    )
                    if (immediateAction != FaceUnlockTracker.Action.NONE) {
                        applyFaceUnlockAction(immediateAction)
                        return
                    }
                    // Poll briefly at 180ms & 340ms to distinguish Skip-lockscreen unlock, Stay-on-lockscreen success, and slow Reject/Timeout.
                    val checkDelays = longArrayOf(
                        FaceUnlockTracker.FAST_SETTLE_MS,
                        FaceUnlockTracker.SLOW_ERROR_SETTLE_MS
                    )
                    for (delayMs in checkDelays) {
                        mainHandler.postAtTime({
                            val action = faceUnlockTracker.onPostCloseCheck(
                                nowMs = System.currentTimeMillis(),
                                isKeyguardLocked = km.isKeyguardLocked,
                                isInteractive = pm?.isInteractive ?: true
                            )
                            if (action != FaceUnlockTracker.Action.NONE) {
                                mainHandler.removeCallbacksAndMessages(faceCheckToken)
                                applyFaceUnlockAction(action)
                            }
                        }, faceCheckToken, android.os.SystemClock.uptimeMillis() + delayMs)
                    }
                }
            }
            cameraAvailabilityCallback = cb
            cm.registerAvailabilityCallback(cb, mainHandler)
        } catch (_: Exception) {}
    }

    private fun registerHotspotTurnOffControl(context: Context) {
        stateManager.onHotspotTurnOff = {
            var syncHandled = stateManager.onHotspotNotificationTurnOff?.invoke() == true
            var securityDenied = false

            if (!syncHandled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    @SuppressLint("WrongConstant")
                    val tm = context.applicationContext.getSystemService("tethering")
                    if (tm != null) {
                        val stopMethod = tm.javaClass.getMethod("stopTethering", Int::class.javaPrimitiveType)
                        stopMethod.invoke(tm, 0)
                        Log.i("DynamicIsland", "TetheringManager.stopTethering(0) requested")
                    }
                } catch (t: Throwable) {
                    val cause = t.cause ?: t
                    if (cause is SecurityException) securityDenied = true
                    Log.w("DynamicIsland", "TetheringManager.stopTethering(0) failed: ${cause.javaClass.simpleName}: ${cause.message}")
                }
            }

            if (!syncHandled) {
                try {
                    val connMgr = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    val stopMethod = connMgr?.javaClass?.getMethod("stopTethering", Int::class.javaPrimitiveType)
                    stopMethod?.invoke(connMgr, 0)
                    Log.i("DynamicIsland", "ConnectivityManager.stopTethering(0) requested")
                } catch (t: Throwable) {
                    val cause = t.cause ?: t
                    if (cause is SecurityException) securityDenied = true
                    Log.w("DynamicIsland", "ConnectivityManager.stopTethering(0) failed: ${cause.javaClass.simpleName}: ${cause.message}")
                }
            }

            if (!syncHandled) {
                try {
                    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    val stopSoftAp = wm?.javaClass?.getMethod("stopSoftAp")
                    val res = stopSoftAp?.invoke(wm) as? Boolean
                    if (res == true) {
                        syncHandled = true
                        Log.i("DynamicIsland", "WifiManager.stopSoftAp() succeeded")
                    }
                } catch (t: Throwable) {
                    val cause = t.cause ?: t
                    if (cause is SecurityException) securityDenied = true
                    Log.w("DynamicIsland", "WifiManager.stopSoftAp() failed: ${cause.javaClass.simpleName}: ${cause.message}")
                }
            }

            if (!syncHandled) {
                try {
                    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    val wifiCfgClass = Class.forName("android.net.wifi.WifiConfiguration")
                    val setAp = wm?.javaClass?.getMethod("setWifiApEnabled", wifiCfgClass, Boolean::class.javaPrimitiveType)
                    val res = setAp?.invoke(wm, null, false) as? Boolean
                    if (res == true) {
                        syncHandled = true
                        Log.i("DynamicIsland", "WifiManager.setWifiApEnabled(null, false) succeeded")
                    }
                } catch (t: Throwable) {
                    val cause = t.cause ?: t
                    if (cause is SecurityException) securityDenied = true
                    Log.w("DynamicIsland", "WifiManager.setWifiApEnabled failed: ${cause.javaClass.simpleName}: ${cause.message}")
                }
            }

            // Re-check whether hotspot actually turned off; never silently redirect into Settings
            mainHandler.postDelayed({
                val stillOn = isHotspotCurrentlyEnabled(context)
                if (!stillOn) {
                    lastHotspotEnabled = false
                    stateManager.removeTask("hotspot_task")
                } else {
                    Log.w("DynamicIsland", "Hotspot still active after turn-off attempt (securityDenied=$securityDenied)")
                    Toast.makeText(
                        context.applicationContext,
                        "Android restricts apps from turning off Hotspot directly",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }, 350L)
        }
    }

    private fun isHotspotCurrentlyEnabled(context: Context): Boolean {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return false
            val method = wm.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            (method.invoke(wm) as? Boolean) == true
        } catch (_: Exception) {
            false
        }
    }

    private fun registerCallAudioControls(context: Context, am: AudioManager) {
        stateManager.onCallSpeakerToggle = {
            try {
                val targetSpeaker = !stateManager.isCallSpeakerOn.value
                val notifHandled = stateManager.onCallNotificationSpeaker?.invoke() == true
                var audioSwitched = false

                if (!notifHandled) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val devices = am.availableCommunicationDevices
                        if (targetSpeaker) {
                            val speaker = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                            if (speaker != null) {
                                audioSwitched = am.setCommunicationDevice(speaker)
                            }
                        } else {
                            val preferred = devices.firstOrNull { isEarphoneAudioDevice(it) }
                                ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                            if (preferred != null) {
                                audioSwitched = am.setCommunicationDevice(preferred)
                            } else {
                                am.clearCommunicationDevice()
                                audioSwitched = true
                            }
                        }
                    }
                    @Suppress("DEPRECATION")
                    if (!audioSwitched) {
                        am.isSpeakerphoneOn = targetSpeaker
                    }
                }

                stateManager.setCallAudioState(
                    muted = stateManager.isCallMuted.value,
                    speakerOn = targetSpeaker,
                    onEarphone = !targetSpeaker && stateManager.isEarphoneConnected.value
                )
            } catch (_: Exception) {}
        }

        stateManager.onCallBluetoothRouteToggle = {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val devices = am.availableCommunicationDevices
                    val currentType = am.communicationDevice?.type
                    val earphoneDev = devices.firstOrNull { isEarphoneAudioDevice(it) }
                    if (earphoneDev != null && currentType != earphoneDev.type) {
                        am.setCommunicationDevice(earphoneDev)
                    } else {
                        val earpiece = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                        if (earpiece != null) am.setCommunicationDevice(earpiece)
                        else am.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                }
                syncCallAudioState(am)
            } catch (_: Exception) {}
        }

        stateManager.onCallMuteToggle = {
            try {
                val targetMute = !stateManager.isCallMuted.value
                val notifHandled = stateManager.onCallNotificationMute?.invoke() == true
                if (!notifHandled) {
                    am.isMicrophoneMute = targetMute
                }
                stateManager.setCallAudioState(
                    muted = targetMute,
                    speakerOn = stateManager.isCallSpeakerOn.value,
                    onEarphone = stateManager.isCallOnEarphone.value
                )
            } catch (_: Exception) {}
        }
    }

    private fun syncCallAudioState(am: AudioManager) {
        val isSpeaker = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn
        }
        val isOnEarphone = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.communicationDevice?.let { isEarphoneAudioDevice(it) } == true
        } else {
            stateManager.isEarphoneConnected.value && !isSpeaker
        }
        stateManager.setCallAudioState(
            muted = try { am.isMicrophoneMute } catch (_: Exception) { false },
            speakerOn = isSpeaker,
            onEarphone = isOnEarphone
        )
    }

    private fun registerCallStateMonitor(context: Context, am: AudioManager?) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
            lastCallState = tm.callState
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        handleTelephonyCallState(state, am)
                    }
                }
                tm.registerTelephonyCallback(context.mainExecutor, cb)
                telephonyCallback = cb
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        handleTelephonyCallState(state, am)
                    }
                }
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                telephonyCallback = listener
            }
        } catch (_: Exception) {}
    }

    private fun unregisterCallStateMonitor(context: Context) {
        val cb = telephonyCallback ?: return
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cb is TelephonyCallback) {
                tm.unregisterTelephonyCallback(cb)
            } else if (cb is PhoneStateListener) {
                @Suppress("DEPRECATION")
                tm.listen(cb, PhoneStateListener.LISTEN_NONE)
            }
        } catch (_: Exception) {}
        telephonyCallback = null
    }

    private fun handleTelephonyCallState(state: Int, am: AudioManager?) {
        val prev = lastCallState
        lastCallState = state
        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (prev == TelephonyManager.CALL_STATE_RINGING || prev == TelephonyManager.CALL_STATE_IDLE) {
                    stateManager.markActiveCallsAnswered()
                }
                am?.let { syncCallAudioState(it) }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (prev != TelephonyManager.CALL_STATE_IDLE) {
                    stateManager.removeAllCallTasks()
                    stateManager.setCallAudioState(
                        muted = false,
                        speakerOn = false,
                        onEarphone = stateManager.isEarphoneConnected.value
                    )
                }
            }
        }
    }

    private fun checkInitialHotspotState(context: Context) {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            val method = wm.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            val enabled = (method.invoke(wm) as? Boolean) == true
            lastHotspotEnabled = enabled
            if (enabled) {
                val existingCount = (stateManager.findTask("hotspot_task") as? HotspotTask)?.connectedDevices ?: 0
                stateManager.postTask(HotspotTask(connectedDevices = existingCount, isEnabled = true))
            }
        } catch (_: Exception) {}
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (!SettingsRepository.getInstance(context).isServiceActiveFlow.value) return
        when (intent?.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                handleBatteryChange(context, isPluggedEvent = true)
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                handleBatteryChange(context, isUnpluggedEvent = true)
            }
            Intent.ACTION_BATTERY_CHANGED -> {
                handleBatteryChange(context, isPluggedEvent = false)
            }
            AudioManager.RINGER_MODE_CHANGED_ACTION,
            ACTION_INTERNAL_RINGER_MODE_CHANGED -> {
                handleRingerChange(context, intent)
            }
            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                if (SettingsRepository.getInstance(context).configFlow.value.enableBluetooth) {
                    handleBluetoothAdapterState(intent)
                }
            }
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (SettingsRepository.getInstance(context).configFlow.value.enableBluetooth) {
                    handleBluetoothDeviceEvent(intent, isConnected = true)
                }
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                if (SettingsRepository.getInstance(context).configFlow.value.enableBluetooth) {
                    handleBluetoothDeviceEvent(intent, isConnected = false)
                }
            }
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                if (!SettingsRepository.getInstance(context).configFlow.value.enableBluetooth) return
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    handleBluetoothDeviceEvent(intent, isConnected = true, preferEarbuds = true)
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    handleBluetoothDeviceEvent(intent, isConnected = false, preferEarbuds = true)
                }
            }
            ACTION_BATTERY_LEVEL_CHANGED -> {
                if (!SettingsRepository.getInstance(context).configFlow.value.enableBluetooth) return
                val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                val device = getParcelableDevice(intent)
                if (level in 0..100 && device != null) {
                    val name = safeDeviceName(device)
                    if (shouldEmit("bt_bat_$name:$level", 3000L)) {
                        stateManager.postTask(
                            EarbudsTask(
                                deviceName = name,
                                overallBattery = level,
                                isConnected = true
                            )
                        )
                    }
                }
            }
            WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                handleWifiState(intent)
            }
            WifiManager.NETWORK_STATE_CHANGED_ACTION -> {
                handleWifiNetworkState(context, intent)
            }
            ACTION_WIFI_AP_STATE_CHANGED -> {
                handleHotspotState(intent)
            }
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val filter = nm.currentInterruptionFilter
                if (lastInterruptionFilter != -1 && lastInterruptionFilter != filter) {
                    val enabled = filter != NotificationManager.INTERRUPTION_FILTER_ALL
                    if (shouldEmit("dnd_$enabled", 1200L)) {
                        stateManager.postTask(DndAlert(isEnabled = enabled))
                    }
                }
                lastInterruptionFilter = filter
            }
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                val enabled = intent.getBooleanExtra("state", false)
                if (shouldEmit("flight_$enabled", 1200L)) {
                    stateManager.postTask(FlightModeAlert(isEnabled = enabled))
                }
            }
            Intent.ACTION_SCREEN_OFF -> {
                mainHandler.removeCallbacksAndMessages(faceCheckToken)
                applyFaceUnlockAction(faceUnlockTracker.onScreenOff())
                faceUnlockTracker.onLockedObserved()
                lastDeviceLocked = true
                lastInteractive = false
                onScreenLockStateChanged(false)
                scheduleUnlockSyncChecks(context)
            }
            Intent.ACTION_SCREEN_ON -> {
                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val isLocked = isDeviceCurrentlyLocked(km) || (km?.isKeyguardLocked == true)
                if (isLocked) {
                    faceUnlockTracker.onLockedObserved()
                }
                onScreenLockStateChanged(!isLocked)
                scheduleUnlockSyncChecks(context)
            }
            Intent.ACTION_USER_PRESENT,
            Intent.ACTION_USER_UNLOCKED -> {
                mainHandler.removeCallbacksAndMessages(unlockSyncToken)
                lastDeviceLocked = false
                lastInteractive = true
                onScreenLockStateChanged(true)
                onFastKeyguardDismissed(context)
            }
        }
    }

    private fun handleBatteryChange(context: Context, isPluggedEvent: Boolean = false, isUnpluggedEvent: Boolean = false) {
        val batteryIntent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        if (level < 0 || scale <= 0) return
        val pct = (level * 100 / scale).coerceIn(0, 100)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL || plugged > 0

        val isFast = plugged == BatteryManager.BATTERY_PLUGGED_AC && pct < 90

        val maxCurrentUa = batteryIntent?.getIntExtra("max_charging_current", -1) ?: -1
        val maxVoltageUv = batteryIntent?.getIntExtra("max_charging_voltage", -1) ?: -1
        val computedWatts = if (maxCurrentUa > 0 && maxVoltageUv > 0) {
            ((maxCurrentUa.toDouble() / 1_000_000.0) * (maxVoltageUv.toDouble() / 1_000_000.0)).toInt()
        } else 0

        val config = try {
            com.dynamicisland.app.manager.SettingsRepository.getInstance(context).configFlow.value
        } catch (_: Exception) {
            com.dynamicisland.app.model.CutoutConfig()
        }

        if (isPluggedEvent || (isCharging && !lastChargingState) || (isUnpluggedEvent && lastChargingState)) {
            if (config.batteryShowCharging && shouldEmit("bat_plug_$isCharging", 1000L)) {
                val chargeLabel = when {
                    !isCharging -> "Unplugged"
                    config.batteryShowWattage && computedWatts > 0 -> "${computedWatts}W Charging"
                    isFast -> "Fast Charging"
                    else -> "Charging"
                }
                val chargeTimeMs = if (isCharging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    try {
                        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                        bm?.computeChargeTimeRemaining()?.takeIf { it > 0L }
                    } catch (_: Exception) {
                        null
                    }
                } else null
                stateManager.postTask(
                    ChargingAlert(
                        batteryPercent = pct,
                        isCharging = isCharging,
                        isFastCharging = isFast,
                        wattage = chargeLabel,
                        chargeTimeRemainingMs = chargeTimeMs
                    )
                )
            }
        } else if (pct == 100 && lastBatteryLevel in 0..99 && isCharging) {
            if (config.batteryShowFull && shouldEmit("bat_full", 5000L)) {
                stateManager.postTask(
                    ChargingAlert(
                        batteryPercent = 100,
                        isCharging = true,
                        isFullyCharged = true,
                        wattage = "Fully Charged (100%)"
                    )
                )
            }
        } else if (pct in 1..14 && lastBatteryLevel >= 15 && !isCharging) {
            if (config.batteryShowLow && shouldEmit("bat_low_$pct", 5000L)) {
                stateManager.postTask(
                    ChargingAlert(
                        batteryPercent = pct,
                        isCharging = false,
                        isLowBattery = true,
                        wattage = "Low Battery ($pct%)"
                    )
                )
            }
        }
        lastBatteryLevel = pct
        lastChargingState = isCharging
    }

    private fun mapRingerState(mode: Int): RingerState = when (mode) {
        AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
        AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
        else -> RingerState.RING
    }

    private fun handleRingerChange(context: Context, intent: Intent) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, audioManager.ringerMode)
        val ringerState = mapRingerState(mode)
        if (lastRingerState != ringerState && shouldEmit("ringer_$ringerState", 800L)) {
            Log.i("DynamicIsland", "Ringer changed -> $ringerState (prev=$lastRingerState action=${intent.action})")
            stateManager.postTask(RingerAlert(state = ringerState))
        }
        lastRingerState = ringerState
    }

    private fun handleBluetoothAdapterState(intent: Intent) {
        val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
        val prev = intent.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_STATE, BluetoothAdapter.ERROR)
        if (state == prev) return
        when (state) {
            BluetoothAdapter.STATE_ON -> {
                if (shouldEmit("bt_adapter_on", 1500L)) {
                    stateManager.postTask(BluetoothAlert(deviceName = "Bluetooth On", isConnected = true))
                }
            }
            BluetoothAdapter.STATE_OFF -> {
                if (shouldEmit("bt_adapter_off", 1500L)) {
                    stateManager.removeTask("earbuds_task")
                    stateManager.postTask(BluetoothAlert(deviceName = "Bluetooth Off", isConnected = false))
                }
            }
        }
    }

    private fun getParcelableDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun safeDeviceName(device: BluetoothDevice?): String {
        return try {
            device?.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device"
        } catch (_: SecurityException) {
            "Bluetooth Device"
        }
    }

    private fun safeBatteryLevel(device: BluetoothDevice?): Int? {
        if (device == null) return null
        return try {
            val m = device.javaClass.getMethod("getBatteryLevel")
            val level = m.invoke(device) as? Int ?: -1
            if (level in 0..100) level else null
        } catch (_: Exception) {
            null
        }
    }

    private fun isAudioDevice(device: BluetoothDevice?): Boolean {
        if (device == null) return false
        return try {
            val major = device.bluetoothClass?.majorDeviceClass
            major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                major == BluetoothClass.Device.Major.WEARABLE
        } catch (_: SecurityException) {
            false
        }
    }

    private fun handleBluetoothDeviceEvent(
        intent: Intent,
        isConnected: Boolean,
        preferEarbuds: Boolean = false
    ) {
        val device = getParcelableDevice(intent)
        val name = safeDeviceName(device)
        if (!isConnected) {
            if (shouldEmit("bt_disc_$name", 1500L)) {
                stateManager.removeTask("earbuds_task")
                stateManager.postTask(BluetoothAlert(deviceName = "$name Disconnected", isConnected = false))
            }
            return
        }

        val battery = safeBatteryLevel(device)
        val isAudio = preferEarbuds || isAudioDevice(device) ||
            name.contains("ear", true) || name.contains("pod", true) ||
            name.contains("bud", true) || name.contains("head", true) || name.contains("tws", true)

        if (isAudio) {
            if (battery != null || shouldEmit("audio_ear_$name", 2500L)) {
                stateManager.postTask(
                    EarbudsTask(
                        deviceName = if (name == "Bluetooth Device") "Earbuds" else name,
                        overallBattery = battery,
                        isConnected = true
                    )
                )
            }
        } else if (shouldEmit("bt_conn_$name", 1800L)) {
            stateManager.postTask(
                BluetoothAlert(
                    deviceName = name,
                    batteryPercent = battery,
                    isConnected = true
                )
            )
        }
    }

    private fun handleWifiState(intent: Intent) {
        val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
        val prev = intent.getIntExtra(WifiManager.EXTRA_PREVIOUS_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
        if (state == prev) return
        lastWifiState = state
        if (state == WifiManager.WIFI_STATE_DISABLED) {
            lastWifiConnected = false
        }
    }

    private fun handleWifiNetworkState(context: Context, intent: Intent) {
        @Suppress("DEPRECATION")
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO, NetworkInfo::class.java)
        } else {
            intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO)
        }
        val connected = info?.isConnected == true
        if (lastWifiConnected == null) {
            lastWifiConnected = connected
            return
        }
        if (connected && lastWifiConnected == false) {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val rawSsid = try {
                wm?.connectionInfo?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
            } catch (_: Exception) {
                null
            }
            val label = rawSsid ?: "Wi-Fi Connected"
            if (shouldEmit("wifi_conn_$label", 2500L)) {
                stateManager.postTask(WifiAlert(isConnected = true, label = label))
            }
        }
        lastWifiConnected = connected
    }

    private fun handleHotspotState(intent: Intent) {
        val state = intent.getIntExtra("wifi_state", -1)
        when (state) {
            13 -> { // WIFI_AP_STATE_ENABLED
                lastHotspotEnabled = true
                if (shouldEmit("hotspot_on", 1500L)) {
                    val existingCount = (stateManager.findTask("hotspot_task") as? HotspotTask)?.connectedDevices
                    stateManager.postTask(HotspotTask(connectedDevices = existingCount, isEnabled = true))
                }
            }
            11 -> { // WIFI_AP_STATE_DISABLED
                if (lastHotspotEnabled) {
                    lastHotspotEnabled = false
                    stateManager.removeTask("hotspot_task")
                }
            }
        }
    }

    companion object {
        private const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        private const val ACTION_INTERNAL_RINGER_MODE_CHANGED = "android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION"
        private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"

        private val recentEvents = java.util.concurrent.ConcurrentHashMap<String, Long>()
        private val activeMicRecording = java.util.concurrent.atomic.AtomicBoolean(false)
        @Volatile private var lastRingerState: RingerState? = null
        @Volatile private var lastWifiState: Int = -1
        @Volatile private var lastWifiConnected: Boolean? = null
        @Volatile private var lastHotspotEnabled: Boolean = false
        @Volatile private var lastInterruptionFilter: Int = -1

        private fun shouldEmit(key: String, windowMs: Long): Boolean {
            val now = System.currentTimeMillis()
            val prev = recentEvents[key]
            if (prev != null && (now - prev) < windowMs) return false
            recentEvents[key] = now
            return true
        }

        fun createIntentFilter(): IntentFilter {
            return IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction(ACTION_INTERNAL_RINGER_MODE_CHANGED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(ACTION_BATTERY_LEVEL_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                addAction(ACTION_WIFI_AP_STATE_CHANGED)
                addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
                addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    addAction(Intent.ACTION_USER_UNLOCKED)
                }
            }
        }
    }
}
