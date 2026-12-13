package com.dynamicisland.app.bridge

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.*
import com.dynamicisland.app.service.IslandAccessibilityService
import com.dynamicisland.app.service.IslandOverlayService
import org.json.JSONArray
import org.json.JSONObject

object ProcessUtil {
    fun isMainProcess(context: Context): Boolean {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            context.packageName
        }
        return processName == context.packageName
    }
}

object ConfigJsonMapper {
    fun toJson(config: CutoutConfig): String {
            val allowedArray = JSONArray().apply {
                config.allowedPackages.forEach { put(it) }
            }
            val autoExpandArray = JSONArray().apply {
                config.autoExpandPackages.forEach { put(it) }
            }
            return JSONObject().apply {
                put("position", config.position.name)
                put("offsetX", config.offsetX.toDouble())
                put("offsetY", config.offsetY.toDouble())
                put("pillWidth", config.pillWidth.toDouble())
                put("pillHeight", config.pillHeight.toDouble())
                put("pillRadius", config.pillRadius.toDouble())
                put("cutoutGap", config.cutoutGap.toDouble())
                put("ambientWidth", config.ambientWidth.toDouble())
                put("ambientHeight", config.ambientHeight.toDouble())
                put("ambientRadius", config.ambientRadius.toDouble())
                put("splitSpacing", config.splitSpacing.toDouble())
                put("secondarySize", config.secondarySize.toDouble())
                put("enableHaptics", config.enableHaptics)
                put("enableAlertHaptics", config.enableAlertHaptics)
                put("pillEdgePadding", config.pillEdgePadding.toDouble())
                put("enableAutoSplit", config.enableAutoSplit)
                put("enableTrippleStack", config.enableTrippleStack)
                put("enableSwipeDismiss", config.enableSwipeDismiss)
                put("expandedWidth", config.expandedWidth.toDouble())
                put("expandedHeight", config.expandedHeight.toDouble())
                put("theme", config.theme.name)
                put("activePresetName", config.activePresetName ?: JSONObject.NULL)
                put("hideInForeground", config.hideInForeground)
                put("hideInNotificationPanel", config.hideInNotificationPanel)
                put("dynamicWaveColor", config.dynamicWaveColor)
                put("ignoreDnd", config.ignoreDnd)
                put("ignoreOngoing", config.ignoreOngoing)
                put("autoExpandNotifications", config.autoExpandNotifications)
                put("autoExpandAllApps", config.autoExpandAllApps)
                put("autoExpandPackages", autoExpandArray)
                put("allowedPackages", allowedArray)
                put("batteryShowCharging", config.batteryShowCharging)
                put("batteryShowWattage", config.batteryShowWattage)
                put("batteryShowLow", config.batteryShowLow)
                put("batteryShowFull", config.batteryShowFull)
                put("showOnLockscreen", config.showOnLockscreen)
                put("hideSensitiveOnLockscreen", config.hideSensitiveOnLockscreen)
                put("enableFaceUnlock", config.enableFaceUnlock)
                put("pillTimeoutSeconds", config.pillTimeoutSeconds)
                put("expandedTimeoutSeconds", config.expandedTimeoutSeconds)
                put("singleTapAction", config.singleTapAction)
                put("longPressAction", config.longPressAction)
                put("rightSwipeAction", config.rightSwipeAction)
                put("enableInlineReply", config.enableInlineReply)
                put("maxNotificationLines", config.maxNotificationLines)
                put("showNotificationImages", config.showNotificationImages)
                put("blockNativeHeadsUp", config.blockNativeHeadsUp)
                put("animationStyle", config.animationStyle)
                put("landscapePosition", config.landscapePosition)
                put("experienceMode", config.experienceMode)
                put("enableCalls", config.enableCalls)
                put("enableBluetooth", config.enableBluetooth)
                put("vibrationIntensity", config.vibrationIntensity)
            }.toString()
        }

        fun fromJson(raw: String?): CutoutConfig {
            if (raw.isNullOrBlank()) return CutoutConfig()
            return try {
                val o = JSONObject(raw)
                val allowed = mutableSetOf<String>()
                val arr = o.optJSONArray("allowedPackages")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        allowed.add(arr.getString(i))
                    }
                }
                val autoExpandPkgs = mutableSetOf<String>()
                val aeArr = o.optJSONArray("autoExpandPackages")
                if (aeArr != null) {
                    for (i in 0 until aeArr.length()) {
                        autoExpandPkgs.add(aeArr.getString(i))
                    }
                }
                val pos = try {
                    CutoutPosition.valueOf(o.optString("position", CutoutPosition.CENTER_PUNCH_HOLE.name))
                } catch (_: Exception) {
                    CutoutPosition.CENTER_PUNCH_HOLE
                }
                val theme = try {
                    IslandTheme.valueOf(o.optString("theme", IslandTheme.REGULAR.name))
                } catch (_: Exception) {
                    IslandTheme.REGULAR
                }
                val presetName = if (o.isNull("activePresetName")) null else o.optString("activePresetName", "").ifEmpty { null }
                CutoutConfig(
                    position = pos,
                    offsetX = o.optDouble("offsetX", 0.0).toFloat(),
                    offsetY = o.optDouble("offsetY", 9.0).toFloat(),
                    pillWidth = o.optDouble("pillWidth", 108.0).toFloat(),
                    pillHeight = o.optDouble("pillHeight", 34.0).toFloat(),
                    pillRadius = o.optDouble("pillRadius", 17.0).toFloat(),
                    cutoutGap = o.optDouble("cutoutGap", 32.0).toFloat(),
                    ambientWidth = o.optDouble("ambientWidth", 48.0).toFloat(),
                    ambientHeight = o.optDouble("ambientHeight", 28.0).toFloat(),
                    ambientRadius = o.optDouble("ambientRadius", 14.0).toFloat(),
                    splitSpacing = o.optDouble("splitSpacing", 10.0).toFloat(),
                    secondarySize = o.optDouble("secondarySize", 34.0).toFloat(),
                    enableHaptics = o.optBoolean("enableHaptics", true),
                    enableAlertHaptics = o.optBoolean("enableAlertHaptics", true),
                    pillEdgePadding = o.optDouble("pillEdgePadding", 5.0).toFloat(),
                    enableAutoSplit = o.optBoolean("enableAutoSplit", true),
                    enableTrippleStack = o.optBoolean("enableTrippleStack", true),
                    enableSwipeDismiss = o.optBoolean("enableSwipeDismiss", true),
                    expandedWidth = o.optDouble("expandedWidth", 364.0).toFloat(),
                    expandedHeight = o.optDouble("expandedHeight", 175.0).toFloat(),
                    theme = theme,
                    activePresetName = presetName,
                    hideInForeground = o.optBoolean("hideInForeground", true),
                    hideInNotificationPanel = o.optBoolean("hideInNotificationPanel", true),
                    dynamicWaveColor = o.optBoolean("dynamicWaveColor", o.optBoolean("colorizeFromArtwork", true)),
                    ignoreDnd = o.optBoolean("ignoreDnd", true),
                    ignoreOngoing = o.optBoolean("ignoreOngoing", true),
                    autoExpandNotifications = o.optBoolean("autoExpandNotifications", false),
                    autoExpandAllApps = o.optBoolean("autoExpandAllApps", true),
                    autoExpandPackages = autoExpandPkgs,
                    allowedPackages = allowed,
                    batteryShowCharging = o.optBoolean("batteryShowCharging", true),
                    batteryShowWattage = o.optBoolean("batteryShowWattage", true),
                    batteryShowLow = o.optBoolean("batteryShowLow", true),
                    batteryShowFull = o.optBoolean("batteryShowFull", true),
                    showOnLockscreen = o.optBoolean("showOnLockscreen", true),
                    hideSensitiveOnLockscreen = o.optBoolean("hideSensitiveOnLockscreen", true),
                    enableFaceUnlock = o.optBoolean("enableFaceUnlock", true),
                    pillTimeoutSeconds = o.optInt("pillTimeoutSeconds", 4),
                    expandedTimeoutSeconds = o.optInt("expandedTimeoutSeconds", 4),
                    singleTapAction = o.optInt("singleTapAction", 1),
                    longPressAction = o.optInt("longPressAction", 0),
                    rightSwipeAction = o.optInt("rightSwipeAction", 0),
                    enableInlineReply = o.optBoolean("enableInlineReply", true),
                    maxNotificationLines = o.optInt("maxNotificationLines", 6),
                    showNotificationImages = o.optBoolean("showNotificationImages", true),
                    blockNativeHeadsUp = o.optBoolean("blockNativeHeadsUp", false),
                    animationStyle = o.optString("animationStyle", "expand"),
                    landscapePosition = o.optString("landscapePosition", "top"),
                    experienceMode = o.optString("experienceMode", "balanced"),
                    enableCalls = o.optBoolean("enableCalls", false),
                    enableBluetooth = o.optBoolean("enableBluetooth", false),
                    vibrationIntensity = o.optInt("vibrationIntensity", 2).coerceIn(0, 3)
                )
        } catch (_: Exception) {
            CutoutConfig()
        }
    }

    fun presetsToJson(presets: List<CustomPreset>): String {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("offsetX", p.offsetX.toDouble())
                put("offsetY", p.offsetY.toDouble())
                put("pillWidth", p.pillWidth.toDouble())
                put("pillHeight", p.pillHeight.toDouble())
                put("pillRadius", p.pillRadius.toDouble())
                put("cutoutGap", p.cutoutGap.toDouble())
                put("splitSpacing", p.splitSpacing.toDouble())
            })
        }
        return arr.toString()
    }

    fun presetsFromJson(raw: String?): List<CustomPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        val list = mutableListOf<CustomPreset>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    CustomPreset(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        offsetX = o.getDouble("offsetX").toFloat(),
                        offsetY = o.getDouble("offsetY").toFloat(),
                        pillWidth = o.getDouble("pillWidth").toFloat(),
                        pillHeight = o.getDouble("pillHeight").toFloat(),
                        pillRadius = o.getDouble("pillRadius").toFloat(),
                        cutoutGap = o.getDouble("cutoutGap").toFloat(),
                        splitSpacing = o.getDouble("splitSpacing").toFloat()
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }
}

class IslandBridgeProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val ctx = context ?: return Bundle()
        val repo = SettingsRepository.getInstance(ctx)
        val state = IslandStateManager.instance
        val result = Bundle()

        when (method) {
            METHOD_UPDATE_CONFIG -> {
                val cfg = ConfigJsonMapper.fromJson(extras?.getString(KEY_CONFIG_JSON))
                repo.updateConfig(cfg)
                if (!cfg.enableFaceUnlock) {
                    state.removeTask("face_unlock_alert")
                }
            }
            METHOD_SET_SERVICE_ACTIVE -> {
                val active = extras?.getBoolean(KEY_BOOL, true) ?: true
                repo.setServiceActive(active)
                val serviceIntent = Intent(ctx, IslandOverlayService::class.java)
                if (active) {
                    if (Settings.canDrawOverlays(ctx)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            ctx.startForegroundService(serviceIntent)
                        } else {
                            ctx.startService(serviceIntent)
                        }
                    }
                } else {
                    ctx.stopService(serviceIntent)
                }
            }
            METHOD_SAVE_PRESET -> {
                repo.saveCurrentAsCustomPreset(arg ?: "")
            }
            METHOD_APPLY_CUSTOM_PRESET -> {
                val id = arg
                val preset = repo.savedPresetsFlow.value.firstOrNull { it.id == id }
                if (preset != null) {
                    repo.applyCustomPreset(preset)
                }
            }
            METHOD_DELETE_PRESET -> {
                if (arg != null) {
                    repo.deleteCustomPreset(arg)
                }
            }
            METHOD_RESET_DEFAULTS -> {
                repo.resetToDefaults()
            }
            METHOD_POST_CALIBRATION -> {
                val showSplit = extras?.getBoolean(KEY_BOOL, false) ?: false
                val showEdgePad = extras?.getBoolean("edge_pad", false) ?: false
                if (showSplit) {
                    state.postTask(SecondaryCalibrationTask())
                } else {
                    state.removeTask("secondary_calibration_task")
                }
                state.postTask(CalibrationTask(showSplit = showSplit, showEdgePaddingPreview = showEdgePad))
            }
            METHOD_REMOVE_CALIBRATION -> {
                state.removeTask("calibration_task")
                state.removeTask("secondary_calibration_task")
            }
            METHOD_START_DEMO -> {
                state.startAutomatedDemo()
            }
            METHOD_STOP_DEMO -> {
                state.stopAutomatedDemo()
            }
            METHOD_CLEAR_ALL -> {
                state.clearAllTasks()
            }
            METHOD_TRIGGER_SIM -> {
                when (arg) {
                    "clear" -> state.clearAllTasks()
                    "expand" -> state.expandIsland(autoCollapseSeconds = null)
                    "collapse" -> state.collapseIsland()
                    "ambient" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                    }
                    "charging" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(ChargingAlert(batteryPercent = 78, isCharging = true, isFastCharging = true, wattage = "67W fast charging", chargeTimeRemainingMs = 32 * 60_000L, autoDismissSeconds = null))
                    }
                    "music" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(MediaTask(title = "Starboy (feat. Daft Punk)", artist = "The Weeknd", isPlaying = true, playbackPositionMs = 45000, trackDurationMs = 230000, accentColor = 0xFFFF2D55L, autoDismissSeconds = null))
                    }
                    "music_blinding" -> state.postTask(MediaTask(title = "Blinding Lights", artist = "The Weeknd", isPlaying = true))
                    "music_spotify" -> state.postTask(MediaTask(title = "Spotify Live", artist = "The Weeknd", isPlaying = true))
                    "timer" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(TimerTask(label = "Timer", remainingSeconds = 180, totalSeconds = 300, isRunning = true, autoDismissSeconds = null))
                    }
                    "voice_rec" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(VoiceRecordingTask(durationSeconds = 42L, isRecording = true, autoDismissSeconds = null))
                    }
                    "call_incoming" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(CallTask(callerName = "Sarah Jenkins", callerNumber = "+1 555-019-2834", isIncoming = true, isVoip = true, appName = "WhatsApp", autoDismissSeconds = null))
                    }
                    "call_ongoing" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(CallTask(callerName = "Alex Rivera", callerNumber = "+1 555-438-9201", isIncoming = false, durationSeconds = 184, isMuted = false, isSpeakerOn = true, appName = "Phone", autoDismissSeconds = null))
                    }
                    "nav" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(NavigationTask(direction = NavDirection.TURN_RIGHT, distanceText = "150 m", instruction = "Turn right onto Silicon Valley Blvd", etaText = "8 min", autoDismissSeconds = null))
                    }
                    "earbuds" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(EarbudsTask(deviceName = "Wireless Earbuds", leftBattery = 90, rightBattery = 80, caseBattery = 60, autoDismissSeconds = null))
                    }
                    "hotspot" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(HotspotTask(connectedDevices = 2, isEnabled = true, autoDismissSeconds = null))
                    }
                    "ringer_silent" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(RingerAlert(state = RingerState.SILENT, autoDismissSeconds = null))
                    }
                    "face_unlock" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(FaceUnlockAlert(isUnlocking = false, isError = false, autoDismissSeconds = null, unlockMethod = UnlockMethod.FACE))
                    }
                    "fingerprint_unlock" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(FaceUnlockAlert(isUnlocking = false, isError = false, autoDismissSeconds = null, unlockMethod = UnlockMethod.FINGERPRINT))
                    }
                    "dnd" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(DndAlert(isEnabled = true, autoDismissSeconds = null))
                    }
                    "flight" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(FlightModeAlert(isEnabled = true, autoDismissSeconds = null))
                    }
                    "bluetooth" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(BluetoothAlert(deviceName = "WH-1000XM5", batteryPercent = 85, isConnected = true, autoDismissSeconds = null))
                    }
                    "wifi" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(WifiAlert(isConnected = true, label = "Home 5G", autoDismissSeconds = null))
                    }
                    "flashlight" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(FlashlightAlert(isEnabled = true, autoDismissSeconds = null, strengthLevel = 3, maxStrengthLevel = 5))
                    }
                    "screenshot" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(ScreenshotAlert(autoDismissSeconds = null))
                    }
                    "progress" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(ProgressTask(title = "System Update", progressPercent = 64, speedText = "42 MB/s · 1.2 GB of 1.9 GB", autoDismissSeconds = null))
                    }
                    "delivery", "delivery_food" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(DeliveryRideTask.demoFoodDelivery())
                    }
                    "ride", "delivery_cab" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(DeliveryRideTask.demoCabRide())
                    }
                    "delivery_grocery" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(DeliveryRideTask(id = "demo_grocery", kind = DeliveryRideKind.GROCERY_DELIVERY, appName = "Blinkit", title = "Order packed & out", statusText = "Rohan is 4 mins away", etaText = "4 min", progressPercent = 78, currentStageIndex = 2, stageLabels = listOf("Ordered", "Packed", "On way", "Arrived"), accentColor = 0xFF22C55EL, autoDismissSeconds = null))
                    }
                    "delivery_parcel" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(DeliveryRideTask(id = "demo_parcel", kind = DeliveryRideKind.PARCEL_DELIVERY, appName = "Amazon", title = "Out for delivery", statusText = "Arriving today by 2 PM", etaText = "Today", progressPercent = 72, currentStageIndex = 2, stageLabels = listOf("Ordered", "Shipped", "Out", "Delivered"), accentColor = 0xFF0A84FFL, autoDismissSeconds = null))
                    }
                    "split" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(MediaTask(title = "Blinding Lights", artist = "The Weeknd", isPlaying = true, autoDismissSeconds = null))
                        state.postTask(TimerTask(label = "Oven", remainingSeconds = 125, totalSeconds = 300, autoDismissSeconds = null))
                    }
                    "tripple" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(MediaTask(title = "Spotify Live", artist = "The Weeknd", isPlaying = true, autoDismissSeconds = null))
                        state.postTask(TimerTask(label = "Tea Timer", remainingSeconds = 180, autoDismissSeconds = null))
                        state.postTask(NavigationTask(direction = NavDirection.TURN_LEFT, distanceText = "300 m", instruction = "Keep left towards Highway 101", autoDismissSeconds = null))
                    }
                    "notification" -> {
                        state.clearAllTasks()
                        state.collapseIsland()
                        state.postTask(NotificationTask(id = "msg_sim_${System.currentTimeMillis()}", title = "Maya Lin", message = "Hey! Are we still on for coffee at 5 PM?", packageName = "com.whatsapp", appName = "WhatsApp", accentColor = 0xFF25D366L, autoDismissSeconds = null))
                    }
                }
            }
        }

        result.putString(KEY_CONFIG_JSON, ConfigJsonMapper.toJson(repo.configFlow.value))
        result.putBoolean(KEY_SERVICE_ACTIVE, repo.isServiceActiveFlow.value)
        result.putString(KEY_PRESETS_JSON, ConfigJsonMapper.presetsToJson(repo.savedPresetsFlow.value))
        result.putBoolean(KEY_ACCESSIBILITY_RUNNING, IslandAccessibilityService.isRunning)
        result.putBoolean(KEY_DEMO_RUNNING, state.isDemoRunning.value)
        result.putString(KEY_DEMO_STEP, state.demoCurrentStep.value)
        return result
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, sa: Array<out String>?, so: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, sa: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, sa: Array<out String>?): Int = 0

    companion object {
        const val METHOD_GET_STATE = "get_state"
        const val METHOD_UPDATE_CONFIG = "update_config"
        const val METHOD_SET_SERVICE_ACTIVE = "set_service_active"
        const val METHOD_SAVE_PRESET = "save_preset"
        const val METHOD_APPLY_CUSTOM_PRESET = "apply_custom_preset"
        const val METHOD_DELETE_PRESET = "delete_preset"
        const val METHOD_RESET_DEFAULTS = "reset_defaults"
        const val METHOD_POST_CALIBRATION = "post_calibration"
        const val METHOD_REMOVE_CALIBRATION = "remove_calibration"
        const val METHOD_START_DEMO = "start_demo"
        const val METHOD_STOP_DEMO = "stop_demo"
        const val METHOD_CLEAR_ALL = "clear_all"
        const val METHOD_TRIGGER_SIM = "trigger_sim"

        const val KEY_CONFIG_JSON = "config_json"
        const val KEY_PRESETS_JSON = "presets_json"
        const val KEY_SERVICE_ACTIVE = "service_active"
        const val KEY_ACCESSIBILITY_RUNNING = "accessibility_running"
        const val KEY_DEMO_RUNNING = "demo_running"
        const val KEY_DEMO_STEP = "demo_step"
        const val KEY_BOOL = "bool_arg"

        fun uri(context: Context): Uri = Uri.parse("content://${context.packageName}.bridge")
    }
}

object IslandBridgeClient {
    fun call(context: Context, method: String, arg: String? = null, extras: Bundle? = null): Bundle? {
        return try {
            context.contentResolver.call(IslandBridgeProvider.uri(context), method, arg, extras)
        } catch (_: Exception) {
            null
        }
    }

    fun isAccessibilityRunning(context: Context): Boolean {
        if (ProcessUtil.isMainProcess(context)) {
            return IslandAccessibilityService.isRunning
        }
        return call(context, IslandBridgeProvider.METHOD_GET_STATE)
            ?.getBoolean(IslandBridgeProvider.KEY_ACCESSIBILITY_RUNNING, false) ?: false
    }
}
