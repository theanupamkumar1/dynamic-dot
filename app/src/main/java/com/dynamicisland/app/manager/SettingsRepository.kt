package com.dynamicisland.app.manager

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import com.dynamicisland.app.bridge.ConfigJsonMapper
import com.dynamicisland.app.bridge.IslandBridgeClient
import com.dynamicisland.app.bridge.IslandBridgeProvider
import com.dynamicisland.app.bridge.ProcessUtil
import com.dynamicisland.app.model.CustomPreset
import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.model.CutoutPosition
import com.dynamicisland.app.model.IslandTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val isMain = ProcessUtil.isMainProcess(appContext)
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(loadConfig())
    val configFlow: StateFlow<CutoutConfig> = _configFlow.asStateFlow()

    private val _isServiceActiveFlow = MutableStateFlow(prefs.getBoolean(KEY_SERVICE_ACTIVE, true))
    val isServiceActiveFlow: StateFlow<Boolean> = _isServiceActiveFlow.asStateFlow()

    private val _savedPresetsFlow = MutableStateFlow(loadSavedPresets())
    val savedPresetsFlow: StateFlow<List<CustomPreset>> = _savedPresetsFlow.asStateFlow()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (!isMain) return@OnSharedPreferenceChangeListener
        _configFlow.value = loadConfig()
        _isServiceActiveFlow.value = prefs.getBoolean(KEY_SERVICE_ACTIVE, true)
        if (key == KEY_SAVED_PRESETS) {
            _savedPresetsFlow.value = loadSavedPresets()
        }
    }

    init {
        if (isMain) {
            prefs.registerOnSharedPreferenceChangeListener(prefListener)
            com.dynamicisland.app.util.DeviceThemeHelper.syncLauncherIcon(appContext, _configFlow.value.theme)
            // Seed an initial preset if empty so user has an immediate example
            if (_savedPresetsFlow.value.isEmpty()) {
                val defaultPreset = CustomPreset(
                    id = "default_preset_1",
                    name = "My Calibrated Notch",
                    offsetX = _configFlow.value.offsetX,
                    offsetY = _configFlow.value.offsetY,
                    pillWidth = _configFlow.value.pillWidth,
                    pillHeight = _configFlow.value.pillHeight,
                    pillRadius = _configFlow.value.pillRadius,
                    cutoutGap = _configFlow.value.cutoutGap,
                    splitSpacing = _configFlow.value.splitSpacing
                )
                savePresetsList(listOf(defaultPreset))
            }
        } else {
            syncFromBridge()
        }
    }

    fun syncFromBridge() {
        if (isMain) return
        val res = IslandBridgeClient.call(appContext, IslandBridgeProvider.METHOD_GET_STATE) ?: return
        applyBridgeResult(res)
    }

    private fun applyBridgeResult(res: Bundle) {
        res.getString(IslandBridgeProvider.KEY_CONFIG_JSON)?.let {
            _configFlow.value = ConfigJsonMapper.fromJson(it)
        }
        if (res.containsKey(IslandBridgeProvider.KEY_SERVICE_ACTIVE)) {
            _isServiceActiveFlow.value = res.getBoolean(IslandBridgeProvider.KEY_SERVICE_ACTIVE, true)
        }
        res.getString(IslandBridgeProvider.KEY_PRESETS_JSON)?.let {
            _savedPresetsFlow.value = ConfigJsonMapper.presetsFromJson(it)
        }
    }

    fun updateConfig(config: CutoutConfig) {
        _configFlow.value = config
        if (!isMain) {
            val extras = Bundle().apply {
                putString(IslandBridgeProvider.KEY_CONFIG_JSON, ConfigJsonMapper.toJson(config))
            }
            IslandBridgeClient.call(appContext, IslandBridgeProvider.METHOD_UPDATE_CONFIG, extras = extras)
            return
        }
        prefs.edit().apply {
            putString(KEY_POSITION, config.position.name)
            putFloat(KEY_OFFSET_X, config.offsetX)
            putFloat(KEY_OFFSET_Y, config.offsetY)
            putFloat(KEY_PILL_WIDTH, config.pillWidth)
            putFloat(KEY_PILL_HEIGHT, config.pillHeight)
            putFloat(KEY_PILL_RADIUS, config.pillRadius)
            putFloat(KEY_PILL_EDGE_PADDING, config.pillEdgePadding)
            putFloat(KEY_CUTOUT_GAP, config.cutoutGap)
            putFloat(KEY_SPLIT_SPACING, config.splitSpacing)
            putBoolean(KEY_HAPTICS, config.enableHaptics)
            putBoolean(KEY_ALERT_HAPTICS, config.enableAlertHaptics)
            putBoolean(KEY_AUTO_SPLIT, config.enableAutoSplit)
            putBoolean(KEY_TRIPPLE_STACK, config.enableTrippleStack)
            putBoolean(KEY_SWIPE_DISMISS, config.enableSwipeDismiss)
            putString(KEY_THEME, config.theme.name)
            putString(KEY_ACTIVE_PRESET_NAME, config.activePresetName)
            putBoolean(KEY_HIDE_IN_FOREGROUND, config.hideInForeground)
            putBoolean(KEY_HIDE_IN_NOTIFICATION_PANEL, config.hideInNotificationPanel)
            putBoolean(KEY_DYNAMIC_WAVE_COLOR, config.dynamicWaveColor)
            putBoolean(KEY_IGNORE_DND, config.ignoreDnd)
            putBoolean(KEY_IGNORE_ONGOING, config.ignoreOngoing)
            putBoolean(KEY_AUTO_EXPAND_NOTIFICATIONS, config.autoExpandNotifications)
            putBoolean(KEY_AUTO_EXPAND_ALL_APPS, config.autoExpandAllApps)
            putStringSet(KEY_AUTO_EXPAND_PACKAGES, config.autoExpandPackages)
            putStringSet(KEY_ALLOWED_PACKAGES, config.allowedPackages)
            putBoolean(KEY_BATTERY_CHARGING, config.batteryShowCharging)
            putBoolean(KEY_BATTERY_WATTAGE, config.batteryShowWattage)
            putBoolean(KEY_BATTERY_LOW, config.batteryShowLow)
            putBoolean(KEY_BATTERY_FULL, config.batteryShowFull)
            putBoolean(KEY_SHOW_ON_LOCKSCREEN, config.showOnLockscreen)
            putBoolean(KEY_HIDE_SENSITIVE_LOCKSCREEN, config.hideSensitiveOnLockscreen)
            putBoolean(KEY_ENABLE_FACE_UNLOCK, config.enableFaceUnlock)
            putInt(KEY_PILL_TIMEOUT_SECONDS, config.pillTimeoutSeconds)
            putInt(KEY_EXPANDED_TIMEOUT_SECONDS, config.expandedTimeoutSeconds)
            putInt(KEY_SINGLE_TAP_ACTION, config.singleTapAction)
            putInt(KEY_LONG_PRESS_ACTION, config.longPressAction)
            putInt(KEY_RIGHT_SWIPE_ACTION, config.rightSwipeAction)
            putBoolean(KEY_ENABLE_INLINE_REPLY, config.enableInlineReply)
            putBoolean(KEY_ENABLE_CALLS, config.enableCalls)
            putBoolean(KEY_ENABLE_BLUETOOTH, config.enableBluetooth)
            putInt(KEY_VIBRATION_INTENSITY, config.vibrationIntensity)
            putInt(KEY_MAX_NOTIFICATION_LINES, config.maxNotificationLines)
            putBoolean(KEY_SHOW_NOTIFICATION_IMAGES, config.showNotificationImages)
            putBoolean(KEY_BLOCK_NATIVE_HEADS_UP, config.blockNativeHeadsUp)
            putString(KEY_ANIMATION_STYLE, config.animationStyle)
            putString(KEY_LANDSCAPE_POSITION, config.landscapePosition)
            putString(KEY_EXPERIENCE_MODE, config.experienceMode)
            apply()
        }

    }

    fun toggleAllowedPackage(pkg: String) {
        val current = _configFlow.value.allowedPackages.toMutableSet()
        if (current.contains(pkg)) {
            current.remove(pkg)
        } else {
            current.add(pkg)
        }
        updateConfig(_configFlow.value.copy(allowedPackages = current))
    }

    fun setAllowedPackages(packages: Set<String>) {
        updateConfig(_configFlow.value.copy(allowedPackages = packages))
    }

    fun setTheme(theme: IslandTheme) {
        val updated = _configFlow.value.copy(theme = theme)
        updateConfig(updated)
    }

    fun applyExperienceMode(modeId: String) {
        val updated = com.dynamicisland.app.util.ExperienceModeHelper.applyMode(_configFlow.value, modeId)
        updateConfig(updated)
    }

    fun hasRunInitialCutoutAutoDetect(): Boolean {
        return prefs.getBoolean(KEY_INITIAL_CUTOUT_AUTO_DETECTED, false)
    }

    fun markInitialCutoutAutoDetected() {
        prefs.edit().putBoolean(KEY_INITIAL_CUTOUT_AUTO_DETECTED, true).apply()
    }

    private val uiPrefs: SharedPreferences = appContext.getSharedPreferences("dynamic_dot_ui_prefs", Context.MODE_PRIVATE)

    fun hasCompletedOnboarding(): Boolean {
        return uiPrefs.getBoolean(KEY_ONBOARDING_COMPLETED, false) ||
            prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    }

    fun markOnboardingCompleted() {
        uiPrefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).commit()
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).commit()
    }

    fun hasShownDemoGuide(): Boolean {
        return uiPrefs.getBoolean(KEY_DEMO_GUIDE_SHOWN, false) ||
            prefs.getBoolean(KEY_DEMO_GUIDE_SHOWN, false)
    }

    fun markDemoGuideShown() {
        uiPrefs.edit().putBoolean(KEY_DEMO_GUIDE_SHOWN, true).apply()
        prefs.edit().putBoolean(KEY_DEMO_GUIDE_SHOWN, true).apply()
    }

    fun hasShownFeaturesGuide(): Boolean {
        return uiPrefs.getBoolean(KEY_FEATURES_GUIDE_SHOWN, false) ||
            prefs.getBoolean(KEY_FEATURES_GUIDE_SHOWN, false)
    }

    fun markFeaturesGuideShown() {
        uiPrefs.edit().putBoolean(KEY_FEATURES_GUIDE_SHOWN, true).apply()
        prefs.edit().putBoolean(KEY_FEATURES_GUIDE_SHOWN, true).apply()
    }

    fun saveCurrentAsCustomPreset(name: String): CustomPreset {
        val current = _configFlow.value
        val newPreset = CustomPreset(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Custom Preset ${_savedPresetsFlow.value.size + 1}" },
            offsetX = current.offsetX,
            offsetY = current.offsetY,
            pillWidth = current.pillWidth,
            pillHeight = current.pillHeight,
            pillRadius = current.pillRadius,
            cutoutGap = current.cutoutGap,
            splitSpacing = current.splitSpacing
        )
        if (!isMain) {
            IslandBridgeClient.call(appContext, IslandBridgeProvider.METHOD_SAVE_PRESET, arg = name)
                ?.let { applyBridgeResult(it) }
            return newPreset
        }
        val currentList = _savedPresetsFlow.value.toMutableList()
        currentList.add(newPreset)
        savePresetsList(currentList)
        updateConfig(current.copy(activePresetName = newPreset.name))
        return newPreset
    }

    fun applyCustomPreset(preset: CustomPreset) {
        val current = _configFlow.value
        val updated = current.copy(
            position = CutoutPosition.CUSTOM,
            offsetX = preset.offsetX,
            offsetY = preset.offsetY,
            pillWidth = preset.pillWidth,
            pillHeight = preset.pillHeight,
            pillRadius = preset.pillRadius,
            cutoutGap = preset.cutoutGap,
            splitSpacing = preset.splitSpacing,
            activePresetName = preset.name
        )
        _configFlow.value = updated
        if (!isMain) {
            IslandBridgeClient.call(appContext, IslandBridgeProvider.METHOD_APPLY_CUSTOM_PRESET, arg = preset.id)
                ?.let { applyBridgeResult(it) }
            return
        }
        updateConfig(updated)
    }

    fun deleteCustomPreset(presetId: String) {
        if (!isMain) {
            IslandBridgeClient.call(appContext, IslandBridgeProvider.METHOD_DELETE_PRESET, arg = presetId)
                ?.let { applyBridgeResult(it) }
            return
        }
        val currentList = _savedPresetsFlow.value.toMutableList()
        currentList.removeAll { it.id == presetId }
        savePresetsList(currentList)
    }

    private fun savePresetsList(presets: List<CustomPreset>) {
        val array = JSONArray()
        for (p in presets) {
            val obj = JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("offsetX", p.offsetX.toDouble())
                put("offsetY", p.offsetY.toDouble())
                put("pillWidth", p.pillWidth.toDouble())
                put("pillHeight", p.pillHeight.toDouble())
                put("pillRadius", p.pillRadius.toDouble())
                put("cutoutGap", p.cutoutGap.toDouble())
                put("splitSpacing", p.splitSpacing.toDouble())
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_SAVED_PRESETS, array.toString()).apply()
        _savedPresetsFlow.value = presets
    }

    private fun loadSavedPresets(): List<CustomPreset> {
        val raw = prefs.getString(KEY_SAVED_PRESETS, null) ?: return emptyList()
        val list = mutableListOf<CustomPreset>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    CustomPreset(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        offsetX = obj.getDouble("offsetX").toFloat(),
                        offsetY = obj.getDouble("offsetY").toFloat(),
                        pillWidth = obj.getDouble("pillWidth").toFloat(),
                        pillHeight = obj.getDouble("pillHeight").toFloat(),
                        pillRadius = obj.getDouble("pillRadius").toFloat(),
                        cutoutGap = obj.getDouble("cutoutGap").toFloat(),
                        splitSpacing = obj.getDouble("splitSpacing").toFloat()
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun setServiceActive(active: Boolean) {
        _isServiceActiveFlow.value = active
        if (!isMain) {
            val extras = Bundle().apply { putBoolean(IslandBridgeProvider.KEY_BOOL, active) }
            IslandBridgeClient.call(appContext, IslandBridgeProvider.METHOD_SET_SERVICE_ACTIVE, extras = extras)
            return
        }
        prefs.edit().putBoolean(KEY_SERVICE_ACTIVE, active).apply()
    }

    fun resetToDefaults() {
        val defaultConfig = CutoutConfig()
        updateConfig(defaultConfig)
    }

    fun applyPreset(position: CutoutPosition) {
        val current = _configFlow.value
        val updated = when (position) {
            CutoutPosition.CENTER_PUNCH_HOLE -> current.copy(
                position = position,
                offsetX = 0f,
                offsetY = 9f,
                pillWidth = 108f,
                pillHeight = 34f,
                pillRadius = 17f,
                cutoutGap = 32f,
                activePresetName = "Center Hole"
            )
            CutoutPosition.LEFT_PUNCH_HOLE -> current.copy(
                position = position,
                offsetX = -120f,
                offsetY = 9f,
                pillWidth = 108f,
                pillHeight = 34f,
                pillRadius = 17f,
                cutoutGap = 32f,
                activePresetName = "Left Hole"
            )
            CutoutPosition.RIGHT_PUNCH_HOLE -> current.copy(
                position = position,
                offsetX = 120f,
                offsetY = 9f,
                pillWidth = 108f,
                pillHeight = 34f,
                pillRadius = 17f,
                cutoutGap = 32f,
                activePresetName = "Right Hole"
            )
            CutoutPosition.PILL_CUTOUT -> current.copy(
                position = position,
                offsetX = 0f,
                offsetY = 9f,
                pillWidth = 135f,
                pillHeight = 36f,
                pillRadius = 18f,
                cutoutGap = 50f,
                activePresetName = "Pill Cutout"
            )
            CutoutPosition.CUSTOM -> current.copy(position = position)
        }
        updateConfig(updated)
    }

    private fun loadConfig(): CutoutConfig {
        val posName = prefs.getString(KEY_POSITION, CutoutPosition.CENTER_PUNCH_HOLE.name)
        val pos = try {
            CutoutPosition.valueOf(posName ?: CutoutPosition.CENTER_PUNCH_HOLE.name)
        } catch (_: Exception) {
            CutoutPosition.CENTER_PUNCH_HOLE
        }

        val defaultTheme = com.dynamicisland.app.util.DeviceThemeHelper.defaultThemeForDevice()
        val themeName = prefs.getString(KEY_THEME, defaultTheme.name)
        val theme = try {
            IslandTheme.valueOf(themeName ?: defaultTheme.name)
        } catch (_: Exception) {
            defaultTheme
        }

        val storedLandscapePosition = prefs.getString(KEY_LANDSCAPE_POSITION, null)
        val landscapePosition = CutoutConfig.normalizeLandscapePosition(storedLandscapePosition)
        if (storedLandscapePosition != null && storedLandscapePosition != landscapePosition) {
            prefs.edit().putString(KEY_LANDSCAPE_POSITION, landscapePosition).apply()
        }

        return CutoutConfig(
            position = pos,
            offsetX = prefs.getFloat(KEY_OFFSET_X, 0f),
            offsetY = prefs.getFloat(KEY_OFFSET_Y, 9f),
            pillWidth = prefs.getFloat(KEY_PILL_WIDTH, 108f),
            pillHeight = prefs.getFloat(KEY_PILL_HEIGHT, 34f),
            pillRadius = prefs.getFloat(KEY_PILL_RADIUS, 17f),
            pillEdgePadding = prefs.getFloat(KEY_PILL_EDGE_PADDING, 7f),
            cutoutGap = prefs.getFloat(KEY_CUTOUT_GAP, 32f),
            splitSpacing = prefs.getFloat(KEY_SPLIT_SPACING, 10f),
            enableHaptics = prefs.getBoolean(KEY_HAPTICS, true),
            enableAlertHaptics = prefs.getBoolean(KEY_ALERT_HAPTICS, true),
            enableAutoSplit = prefs.getBoolean(KEY_AUTO_SPLIT, false),
            enableTrippleStack = prefs.getBoolean(KEY_TRIPPLE_STACK, false),
            enableSwipeDismiss = prefs.getBoolean(KEY_SWIPE_DISMISS, true),
            theme = theme,
            activePresetName = prefs.getString(KEY_ACTIVE_PRESET_NAME, null),
            hideInForeground = prefs.getBoolean(KEY_HIDE_IN_FOREGROUND, true),
            hideInNotificationPanel = prefs.getBoolean(KEY_HIDE_IN_NOTIFICATION_PANEL, true),
            dynamicWaveColor = prefs.getBoolean(
                KEY_DYNAMIC_WAVE_COLOR,
                prefs.getBoolean(KEY_LEGACY_COLORIZE_ARTWORK, false)
            ),
            ignoreDnd = prefs.getBoolean(KEY_IGNORE_DND, true),
            ignoreOngoing = prefs.getBoolean(KEY_IGNORE_ONGOING, true),
            autoExpandNotifications = prefs.getBoolean(KEY_AUTO_EXPAND_NOTIFICATIONS, false),
            autoExpandAllApps = prefs.getBoolean(KEY_AUTO_EXPAND_ALL_APPS, true),
            autoExpandPackages = prefs.getStringSet(KEY_AUTO_EXPAND_PACKAGES, emptySet()) ?: emptySet(),
            allowedPackages = prefs.getStringSet(KEY_ALLOWED_PACKAGES, emptySet()) ?: emptySet(),
            batteryShowCharging = prefs.getBoolean(KEY_BATTERY_CHARGING, true),
            batteryShowWattage = prefs.getBoolean(KEY_BATTERY_WATTAGE, true),
            batteryShowLow = prefs.getBoolean(KEY_BATTERY_LOW, true),
            batteryShowFull = prefs.getBoolean(KEY_BATTERY_FULL, true),
            showOnLockscreen = prefs.getBoolean(KEY_SHOW_ON_LOCKSCREEN, false),
            hideSensitiveOnLockscreen = prefs.getBoolean(KEY_HIDE_SENSITIVE_LOCKSCREEN, true),
            enableFaceUnlock = prefs.getBoolean(KEY_ENABLE_FACE_UNLOCK, false),
            pillTimeoutSeconds = prefs.getInt(KEY_PILL_TIMEOUT_SECONDS, 6),
            expandedTimeoutSeconds = prefs.getInt(KEY_EXPANDED_TIMEOUT_SECONDS, 6),
            singleTapAction = prefs.getInt(KEY_SINGLE_TAP_ACTION, 1),
            longPressAction = prefs.getInt(KEY_LONG_PRESS_ACTION, 0),
            rightSwipeAction = prefs.getInt(KEY_RIGHT_SWIPE_ACTION, 0),
            enableInlineReply = prefs.getBoolean(KEY_ENABLE_INLINE_REPLY, true),
            enableCalls = prefs.getBoolean(KEY_ENABLE_CALLS, false),
            enableBluetooth = prefs.getBoolean(KEY_ENABLE_BLUETOOTH, false),
            vibrationIntensity = prefs.getInt(KEY_VIBRATION_INTENSITY, 2),
            maxNotificationLines = prefs.getInt(KEY_MAX_NOTIFICATION_LINES, 6),
            showNotificationImages = prefs.getBoolean(KEY_SHOW_NOTIFICATION_IMAGES, false),
            blockNativeHeadsUp = prefs.getBoolean(KEY_BLOCK_NATIVE_HEADS_UP, false),
            animationStyle = prefs.getString(KEY_ANIMATION_STYLE, null)
                ?: "expand",
            landscapePosition = landscapePosition,
            experienceMode = prefs.getString(KEY_EXPERIENCE_MODE, "balanced") ?: "balanced"
        )
    }

    companion object {
        private const val PREFS_NAME = "dynamic_island_settings"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_DEMO_GUIDE_SHOWN = "demo_guide_shown"
        private const val KEY_FEATURES_GUIDE_SHOWN = "features_guide_shown"
        private const val KEY_SERVICE_ACTIVE = "service_active"
        private const val KEY_POSITION = "position"
        private const val KEY_OFFSET_X = "offset_x"
        private const val KEY_OFFSET_Y = "offset_y"
        private const val KEY_PILL_WIDTH = "pill_width"
        private const val KEY_PILL_HEIGHT = "pill_height"
        private const val KEY_PILL_RADIUS = "pill_radius"
        private const val KEY_PILL_EDGE_PADDING = "pill_edge_padding"
        private const val KEY_CUTOUT_GAP = "cutout_gap"
        private const val KEY_SPLIT_SPACING = "split_spacing"
        private const val KEY_HAPTICS = "enable_haptics"
        private const val KEY_ALERT_HAPTICS = "enable_alert_haptics"
        private const val KEY_AUTO_SPLIT = "enable_auto_split"
        private const val KEY_TRIPPLE_STACK = "enable_tripple_stack"
        private const val KEY_SWIPE_DISMISS = "enable_swipe_dismiss"
        private const val KEY_THEME = "island_theme"
        private const val KEY_SAVED_PRESETS = "saved_custom_presets"
        private const val KEY_ACTIVE_PRESET_NAME = "active_preset_name"
        private const val KEY_HIDE_IN_FOREGROUND = "hide_in_foreground"
        private const val KEY_HIDE_IN_NOTIFICATION_PANEL = "hide_in_notification_panel"
        private const val KEY_DYNAMIC_WAVE_COLOR = "dynamic_wave_color"
        private const val KEY_LEGACY_COLORIZE_ARTWORK = "colorize_artwork"
        private const val KEY_IGNORE_DND = "ignore_dnd"
        private const val KEY_IGNORE_ONGOING = "ignore_ongoing"
        private const val KEY_AUTO_EXPAND_NOTIFICATIONS = "auto_expand_notifications"
        private const val KEY_AUTO_EXPAND_ALL_APPS = "auto_expand_all_apps"
        private const val KEY_AUTO_EXPAND_PACKAGES = "auto_expand_packages"
        private const val KEY_ALLOWED_PACKAGES = "allowed_packages"
        private const val KEY_BATTERY_CHARGING = "battery_show_charging"
        private const val KEY_BATTERY_WATTAGE = "battery_show_wattage"
        private const val KEY_BATTERY_LOW = "battery_show_low"
        private const val KEY_BATTERY_FULL = "battery_show_full"
        private const val KEY_SHOW_ON_LOCKSCREEN = "show_on_lockscreen"
        private const val KEY_HIDE_SENSITIVE_LOCKSCREEN = "hide_sensitive_lockscreen"
        private const val KEY_ENABLE_FACE_UNLOCK = "enable_face_unlock"
        private const val KEY_PILL_TIMEOUT_SECONDS = "pill_timeout_seconds"
        private const val KEY_EXPANDED_TIMEOUT_SECONDS = "expanded_timeout_seconds"
        private const val KEY_SINGLE_TAP_ACTION = "single_tap_action"
        private const val KEY_LONG_PRESS_ACTION = "long_press_action"
        private const val KEY_RIGHT_SWIPE_ACTION = "right_swipe_action"
        private const val KEY_ENABLE_INLINE_REPLY = "enable_inline_reply"
        private const val KEY_ENABLE_CALLS = "enable_calls"
        private const val KEY_ENABLE_BLUETOOTH = "enable_bluetooth"
        private const val KEY_VIBRATION_INTENSITY = "vibration_intensity"
        private const val KEY_MAX_NOTIFICATION_LINES = "max_notification_lines"
        private const val KEY_SHOW_NOTIFICATION_IMAGES = "show_notification_images"
        private const val KEY_BLOCK_NATIVE_HEADS_UP = "block_native_heads_up"
        private const val KEY_ANIMATION_STYLE = "animation_style"
        private const val KEY_LEGACY_FAST_ANIMATIONS = "fast_animations"
        private const val KEY_LANDSCAPE_POSITION = "landscape_position"
        private const val KEY_EXPERIENCE_MODE = "experience_mode"
        private const val KEY_INITIAL_CUTOUT_AUTO_DETECTED = "initial_cutout_auto_detected"

        @Volatile
        private var INSTANCE: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
