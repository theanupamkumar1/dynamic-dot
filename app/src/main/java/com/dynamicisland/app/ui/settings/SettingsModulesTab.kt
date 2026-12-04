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
        hasNotificationAccess &&
        isBatteryOptIgnored

    if (!corePermissionsOk) {
        FlagshipSectionLabel(text = "Required Permissions", isNothing = isNothing)
        Spacer(modifier = Modifier.height(10.dp))

        FlagshipCard(isNothing = isNothing) {
            var needsDivider = false
            if (!hasOverlayPermission) {
                PermissionRow(
                    title = "Display Over Other Apps",
                    subtitle = "Required to render the pill over apps",
                    accent = Color(0xFF3B82F6),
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
            if (!hasNotificationAccess) {
                if (needsDivider) FlagshipDivider()
                PermissionRow(
                    title = "Notification Listener",
                    subtitle = "Reads live chats, calls & music",
                    accent = Color(0xFF3B82F6),
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (_: Exception) {}
                    }
                )
                needsDivider = true
            }
            if (!isBatteryOptIgnored) {
                if (needsDivider) FlagshipDivider()
                PermissionRow(
                    title = "Unrestricted Battery",
                    subtitle = "Keeps Nothing OS from killing the service",
                    accent = Color(0xFFFF453A),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            try {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                )
                            } catch (_: Exception) {}
                        }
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
                .background(Color(0xFF102619).copy(alpha = 0.7f))
                .border(1.dp, Color(0xFF34D399).copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = FlagshipColors.EmeraldActive,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Core overlay & notification permissions active",
                color = Color(0xFFD1FAE5),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
    }

    // Optional Accessibility Status (Status Bar Priority vs Overlay-Only GPay-Safe Fallback)
    FlagshipSectionLabel(text = "Overlay Layer (Optional)", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    FlagshipCard(isNothing = isNothing) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = if (hasAccessibilityPermission) {
                        "Accessibility Overlay Active"
                    } else {
                        "Overlay-Only Fallback Active"
                    },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (hasAccessibilityPermission) {
                        "Draws above status bar. Turn off in Accessibility if sideloaded APKs are flagged by Google Pay / UPI."
                    } else {
                        "GPay/UPI safe for sideloaded builds. Enable Accessibility for status bar priority."
                    },
                    color = Color(0xFFA1A1AA),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (hasAccessibilityPermission) Color(0xFF27272A)
                        else FlagshipColors.accentPrimary(isNothing)
                    )
                    .clickable {
                        try {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        } catch (_: Exception) {}
                    }
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (hasAccessibilityPermission) "Manage" else "Enable",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(18.dp))

    // 4 Consolidated Master Module Cards
    FlagshipSectionLabel(text = "System Modules", isNothing = isNothing)
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "Tap any category to open detailed controls, or flip its master switch.",
        color = Color(0xFF71717A),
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
                "${if (config.showOnLockscreen) "Visible on lock" else "Hidden on lock"} • ${if (config.enableFaceUnlock) "Face ID widget on" else "Face ID widget off"}"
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
                        when {
                            isNothing && enabled -> FlagshipColors.NothingRed
                            isNothing -> Color(0xFF202020)
                            enabled -> FlagshipColors.BlueEnd.copy(alpha = 0.2f)
                            else -> Color.White.copy(alpha = 0.05f)
                        }
                    )
                    .border(
                        width = if (!isNothing && enabled) 1.dp else 0.dp,
                        color = if (!isNothing && enabled) FlagshipColors.BlueEnd.copy(alpha = 0.35f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        enabled && isNothing -> Color.White
                        enabled -> FlagshipColors.BlueText
                        else -> Color(0xFF71717A)
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = if (isNothing) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFF71717A),
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = Color(0xFFA1A1AA),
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
            Text(text = title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = Color(0xFFA1A1AA), fontSize = 11.sp)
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
                color = if (accent == Color(0xFFFF9500)) Color.Black else Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
