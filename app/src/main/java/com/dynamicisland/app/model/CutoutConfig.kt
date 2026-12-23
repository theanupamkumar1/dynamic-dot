package com.dynamicisland.app.model

/**
 * Visual design theme for the Dynamic Island
 */
enum class IslandTheme {
    REGULAR,    // Apple iOS Fluid Glass (pure black, smooth curves, iOS accents)
    NOTHING     // Nothing OS Aesthetic (monochrome, dot-matrix typography, Nothing Red accents #D71921)
}

/**
 * User-saved manual calibration preset
 */
data class CustomPreset(
    val id: String,
    val name: String,
    val offsetX: Float,
    val offsetY: Float,
    val pillWidth: Float,
    val pillHeight: Float,
    val pillRadius: Float,
    val cutoutGap: Float,
    val splitSpacing: Float
)

/**
 * Cutout position and sizing calibration configuration.
 * All dimension values are stored in Density-Independent Pixels (DP).
 */
data class CutoutConfig(
    val position: CutoutPosition = CutoutPosition.CENTER_PUNCH_HOLE,
    val offsetX: Float = 0f,          // Horizontal shift from center/anchor
    val offsetY: Float = 9f,          // Distance from top of the screen (calibrated to center over punch hole)
    val pillWidth: Float = 108f,      // Compact active width (Left wing + Cutout Gap + Right wing)
    val pillHeight: Float = 34f,      // Compact active height
    val pillRadius: Float = 17f,      // Corner radius
    val pillEdgePadding: Float = 7f,  // Left & right inner edge padding in compact pill
    val cutoutGap: Float = 32f,       // Protected black gap directly behind the camera punch hole
    val ambientWidth: Float = 48f,    // Idle ambient cover width
    val ambientHeight: Float = 28f,   // Idle ambient cover height
    val ambientRadius: Float = 14f,   // Idle ambient cover corner radius
    val splitSpacing: Float = 10f,    // Gap between primary pill & secondary bubble
    val secondarySize: Float = 34f,   // Size of detached circular bubble
    val enableHaptics: Boolean = true,
    val enableAlertHaptics: Boolean = true,
    val enableAutoSplit: Boolean = false,
    val enableTrippleStack: Boolean = false,
    val enableSwipeDismiss: Boolean = true,
    val showCalibrationPreview: Boolean = false, // Live calibration test pill
    val expandedWidth: Float = 364f,
    val expandedHeight: Float = 175f,
    val theme: IslandTheme = IslandTheme.REGULAR,
    val activePresetName: String? = null,
    val hideInForeground: Boolean = true,       // Auto-hide island when the active app is open on screen
    val hideInNotificationPanel: Boolean = true, // Auto-hide island when notification shade / quick settings is pulled down
    val dynamicWaveColor: Boolean = false,      // Dynamic music equalizer color from artwork (Green when off)
    val ignoreDnd: Boolean = true,              // Respect Do Not Disturb
    val ignoreOngoing: Boolean = true,          // Ignore persistent/ongoing background notifications
    val autoExpandNotifications: Boolean = false, // Automatically expand notification card on receive
    val autoExpandAllApps: Boolean = true,      // Auto-expand for all apps vs selected autoExpandPackages
    val autoExpandPackages: Set<String> = emptySet(),
    val allowedPackages: Set<String> = emptySet(), // Filter notifications to allowed apps (empty = all allowed)
    val batteryShowCharging: Boolean = true,     // Show island on power connect
    val batteryShowWattage: Boolean = true,      // Show fast charging wattage
    val batteryShowLow: Boolean = true,          // Show low battery warning (<15%)
    val batteryShowFull: Boolean = true,         // Show fully charged (100%)
    val showOnLockscreen: Boolean = false,       // Show dot on keyguard/lockscreen
    val hideSensitiveOnLockscreen: Boolean = true, // Mask sensitive message contents on lockscreen
    val enableFaceUnlock: Boolean = false,       // Show biometric unlock animation on lockscreen
    val pillTimeoutSeconds: Int = 6,             // Compact pill auto-dismiss timeout (0 = never auto-hide)
    val expandedTimeoutSeconds: Int = 6,         // Expanded card auto-collapse timeout (0 = never collapse)
    val singleTapAction: Int = 1,                // 0 = Open App, 1 = Expand Island, 2 = None
    val longPressAction: Int = 0,                // 0 = Open App, 1 = Expand Island, 2 = Dismiss
    val rightSwipeAction: Int = 0,               // 0 = None, 1 = Hide (swipe left to reveal)
    val enableInlineReply: Boolean = true,       // Quick reply text box in expanded notification card
    val maxNotificationLines: Int = 6,           // Maximum text lines for notification body
    val showNotificationImages: Boolean = false, // Show inline picture attachments in expanded card
    val blockNativeHeadsUp: Boolean = false,     // Suppress system floating heads-up notifications
    val animationStyle: String = "expand",       // "spring" (bouncy) | "expand" (clean geometric center expand)
    val landscapePosition: String = "top",       // "top" (center-top) | "camera" (follow cutout hole) | "hide" (hide all)
    val experienceMode: String = "balanced",     // balanced | minimal | expressive
    val enableCalls: Boolean = false,
    val enableBluetooth: Boolean = false,
    val vibrationIntensity: Int = 2              // 0 = Off, 1 = Subtle, 2 = Mid, 3 = High
) {
    companion object {
        const val DEFAULT_LANDSCAPE_POSITION = "top"

        fun normalizeLandscapePosition(raw: String?): String = when (raw) {
            "top", "camera", "hide" -> raw
            else -> DEFAULT_LANDSCAPE_POSITION
        }
    }
}
