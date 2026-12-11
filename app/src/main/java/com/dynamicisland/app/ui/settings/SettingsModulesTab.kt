package com.dynamicisland.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.CutoutConfig

@Composable
internal fun SettingsModulesTabContent(
    context: Context,
    config: CutoutConfig,
    isNothing: Boolean,
    hasOverlayPermission: Boolean,
    hasAccessibilityPermission: Boolean,
    hasNotificationAccess: Boolean,
    isBatteryOptIgnored: Boolean,
    settingsRepo: SettingsRepository,
    onOpenSheet: (ActiveSheet) -> Unit
) {
    val corePermissionsOk = hasOverlayPermission &&
        hasAccessibilityPermission &&
        hasNotificationAccess

    if (!corePermissionsOk) {
        FlagshipSectionLabel(text = "Required Permissions", isNothing = isNothing)
        Spacer(modifier = Modifier.height(10.dp))

        FlagshipCard(isNothing = isNothing) {
            var needsDivider = false
            if (!hasOverlayPermission) {
                PermissionRow(
                    title = "Display Over Other Apps",
                    subtitle = "Allows the Dynamic Dot pill to appear on top of other apps.",
                    accent = FlagshipColors.accentPrimary(isNothing),
                    isNothing = isNothing,
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        } catch (_: Exception) {}
                    }
                )
                needsDivider = true
            }
            if (!hasAccessibilityPermission) {
                if (needsDivider) FlagshipDivider(isNothing)
                PermissionRow(
                    title = "Accessibility Service",
                    subtitle = "Keeps the pill above the status bar and makes it tap-and-swipe interactable.",
                    accent = FlagshipColors.accentPrimary(isNothing),
                    isNothing = isNothing,
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        } catch (_: Exception) {}
                    }
                )
                needsDivider = true
            }
            if (!hasNotificationAccess) {
                if (needsDivider) FlagshipDivider(isNothing)
                PermissionRow(
                    title = "Notification Listener",
                    subtitle = "Reads live notifications, music playback, timers & calls for the island.",
                    accent = FlagshipColors.accentPrimary(isNothing),
                    isNothing = isNothing,
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (_: Exception) {}
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(FlagshipColors.card(isNothing))
                .border(1.dp, FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = FlagshipColors.accentPrimary(isNothing),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "All required permissions active",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
    }

    // 4 Consolidated Master Module Cards
    FlagshipSectionLabel(text = "System Modules", isNothing = isNothing)
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "Tap any category to open detailed controls, or flip its master switch.",
        color = FlagshipColors.inkMuted(isNothing),
        fontSize = 11.5.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
    Spacer(modifier = Modifier.height(12.dp))

    val visualsOn = config.dynamicWaveColor
    val gesturesOn = config.singleTapAction != 2 || config.enableSwipeDismiss || config.enableHaptics
    val batteryOn = config.batteryShowCharging || config.batteryShowWattage ||
        config.batteryShowLow || config.batteryShowFull
    val privacyOn = config.showOnLockscreen || config.enableFaceUnlock || config.ignoreDnd || config.hideInForeground

    val tapLabel = when (config.singleTapAction) {
        0 -> "Open App"
        1 -> "Expand"
        else -> "Off"
    }
    val motionLabel = if (config.animationStyle == "expand") "Expand" else "Spring"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MasterModuleCard(
            title = "Visual Effects",
            summary = "${if (config.dynamicWaveColor) "Dynamic Music Wave" else "Green Wave Default"} • ${config.maxNotificationLines} lines",
            icon = Icons.Default.AutoAwesome,
            enabled = visualsOn,
            isNothing = isNothing,
            onCardClick = { onOpenSheet(ActiveSheet.VISUALS) },
            onToggle = { enable ->
                settingsRepo.updateConfig(
                    config.copy(dynamicWaveColor = enable)
                )
            }
        )

        MasterModuleCard(
            title = "Gestures & Touch",
            summary = if (gesturesOn) {
                "Tap: $tapLabel • Motion: $motionLabel"
            } else {
                "Module disabled"
            },
            icon = Icons.Default.TouchApp,
            enabled = gesturesOn,
            isNothing = isNothing,
            onCardClick = { onOpenSheet(ActiveSheet.GESTURES) },
            onToggle = { enable ->
                settingsRepo.updateConfig(
                    config.copy(
                        singleTapAction = if (enable) 1 else 2,
                        enableSwipeDismiss = enable,
                        enableHaptics = enable
                    )
                )
            }
        )

        MasterModuleCard(
            title = "Battery & Charging",
            summary = if (batteryOn) {
                "${if (config.batteryShowWattage) "Wattage readout" else "Basic alert"} • Low <15%"
            } else {
                "Module disabled"
            },
            icon = Icons.Default.BatteryChargingFull,
            enabled = batteryOn,
            isNothing = isNothing,
            onCardClick = { onOpenSheet(ActiveSheet.BATTERY) },
            onToggle = { enable ->
                settingsRepo.updateConfig(
                    config.copy(
                        batteryShowCharging = enable,
                        batteryShowWattage = enable,
                        batteryShowLow = enable,
                        batteryShowFull = enable
                    )
                )
            }
        )

        MasterModuleCard(
            title = "Lockscreen & Privacy",
            summary = if (privacyOn) {
                "${if (config.showOnLockscreen) "Visible on lock" else "Hidden on lock"} • ${if (config.enableFaceUnlock) "Biometric unlock on" else "Biometric unlock off"}"
            } else {
                "Module disabled"
            },
            icon = Icons.Default.Security,
            enabled = privacyOn,
            isNothing = isNothing,
            onCardClick = { onOpenSheet(ActiveSheet.PRIVACY) },
            onToggle = { enable ->
                settingsRepo.updateConfig(
                    config.copy(
                        showOnLockscreen = enable,
                        enableFaceUnlock = enable,
                        ignoreDnd = enable,
                        hideInForeground = enable
                    )
                )
            }
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    // Optional OEM Background Stability Tip (opens standard App Info; no restricted permission)
    FlagshipSectionLabel(text = "Background Stability", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(FlagshipColors.card(isNothing))
            .border(BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)), RoundedCornerShape(24.dp))
            .clickable {
                try {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                } catch (_: Exception) {}
            }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(FlagshipColors.canvas(isNothing))
                    .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BatterySaver,
                    contentDescription = null,
                    tint = FlagshipColors.accentHighlight(isNothing),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Keep Active on All Devices",
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = if (isNothing) 12.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "If the pill pauses on Xiaomi, Oppo, Vivo or Realme, set Battery to Unrestricted in App Info.",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "App Info",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MasterModuleCard(
    title: String,
    summary: String,
    icon: ImageVector,
    enabled: Boolean,
    isNothing: Boolean,
    onCardClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(FlagshipColors.card(isNothing))
            .border(BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)), RoundedCornerShape(24.dp))
            .clickable { onCardClick() }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (enabled) FlagshipColors.accentPrimary(isNothing) else FlagshipColors.canvas(isNothing)
                    )
                    .border(
                        width = if (enabled) 0.dp else 1.dp,
                        color = if (enabled) Color.Transparent else FlagshipColors.cardBorder(isNothing),
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color.White else FlagshipColors.inkMuted(isNothing),
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = if (isNothing) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = FlagshipColors.inkMuted(isNothing),
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FlagshipToggleSwitch(
            checked = enabled,
            isNothing = isNothing,
            onCheckedChange = onToggle
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    accent: Color,
    isNothing: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = FlagshipColors.inkPrimary(isNothing), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = FlagshipColors.inkMuted(isNothing), fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(accent)
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Fix",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
