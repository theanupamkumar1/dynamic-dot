package com.dynamicisland.app.util

import com.dynamicisland.app.model.CutoutConfig

object ExperienceModeHelper {
    const val MODE_BALANCED = "balanced"
    const val MODE_MINIMAL = "minimal"
    const val MODE_EXPRESSIVE = "expressive"

    fun applyMode(config: CutoutConfig, modeId: String): CutoutConfig {
        return when (modeId) {
            MODE_MINIMAL -> config.copy(
                experienceMode = MODE_MINIMAL,
                dynamicWaveColor = false,
                singleTapAction = 2,
                animationStyle = "expand",
                autoExpandNotifications = false,
                pillTimeoutSeconds = 2,
                expandedTimeoutSeconds = 3,
                hideInForeground = true
            )
            MODE_EXPRESSIVE -> config.copy(
                experienceMode = MODE_EXPRESSIVE,
                dynamicWaveColor = true,
                singleTapAction = 1,
                animationStyle = "spring",
                autoExpandNotifications = true,
                pillTimeoutSeconds = 6,
                expandedTimeoutSeconds = 6,
                hideInForeground = false
            )
            else -> config.copy(
                experienceMode = MODE_BALANCED,
                dynamicWaveColor = false,
                singleTapAction = 1,
                animationStyle = "expand",
                autoExpandNotifications = false,
                pillTimeoutSeconds = 4,
                expandedTimeoutSeconds = 4,
                hideInForeground = true
            )
        }
    }
}
