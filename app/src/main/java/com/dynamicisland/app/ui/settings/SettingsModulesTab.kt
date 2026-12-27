package com.dynamicisland.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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
    hasAccessibilityPermission: Boolean,
    hasNotificationAccess: Boolean,
    isBatteryOptIgnored: Boolean,
    settingsRepo: SettingsRepository,
    onOpenSheet: (ActiveSheet) -> Unit
) {
    val corePermissionsOk = hasAccessibilityPermission && hasNotificationAccess

    if (!corePermissionsOk) {
        FlagshipSectionLabel(text = "Required Permissions", isNothing = isNothing)
        Spacer(modifier = Modifier.height(10.dp))

        FlagshipCard(isNothing = isNothing) {
            var needsDivider = false
            if (!hasAccessibilityPermission) {
                if (needsDivider) FlagshipDivider(isNothing)
                PermissionRow(
                    title = "Accessibility Service",
                    subtitle = "Keeps the dot above the status bar and enables tap and swipe gestures.",
                    accent = FlagshipColors.accentPrimary(isNothing),
                    isNothing = isNothing,
                    onClick = {
                        try {
                            openHighlightedSettings(
                                context,
                                Settings.ACTION_ACCESSIBILITY_SETTINGS,
                                com.dynamicisland.app.service.IslandAccessibilityService::class.java
                            )
                        } catch (_: Exception) {}
                    }
                )
                needsDivider = true
            }
            if (!hasNotificationAccess) {
                if (needsDivider) FlagshipDivider(isNothing)
                PermissionRow(
                    title = "Live Alert",
                    subtitle = "Shows live notifications, music playback, timers, and calls in the dot.",
                    accent = FlagshipColors.accentPrimary(isNothing),
                    isNothing = isNothing,
                    onClick = {
                        try {
                            openHighlightedSettings(
                                context,
                                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                                com.dynamicisland.app.service.IslandNotificationListener::class.java
                            )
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
                .border(1.dp, FlagshipColors.successText(isNothing).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = FlagshipColors.successText(isNothing),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "All required permissions active",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
    }

    var activeInfoDialog by remember { mutableStateOf<String?>(null) }
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) { "1.0" }
    }

    // Support & Info Section (Help & Support, Contact Us, Privacy Policy, About Us)
    FlagshipSectionLabel(text = "Support & Info", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    FlagshipCard(isNothing = isNothing) {
        SettingsInfoRow(
            icon = Icons.Default.HelpOutline,
            title = "Help & Support",
            subtitle = "Setup tips, permissions & troubleshooting",
            isNothing = isNothing,
            onClick = { activeInfoDialog = "help" }
        )
        FlagshipDivider(isNothing)
        SettingsInfoRow(
            icon = Icons.Default.MailOutline,
            title = "Contact Us",
            subtitle = "Send feedback or report an issue",
            isNothing = isNothing,
            onClick = {
                try {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:theanupamkumar7802@gmail.com")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, "Dynamic Dot Support")
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    activeInfoDialog = "contact"
                }
            }
        )
        FlagshipDivider(isNothing)
        SettingsInfoRow(
            icon = Icons.Default.Policy,
            title = "Privacy Policy",
            subtitle = "How Dynamic Dot handles permissions & local data",
            isNothing = isNothing,
            onClick = { activeInfoDialog = "privacy" }
        )
        FlagshipDivider(isNothing)
        SettingsInfoRow(
            icon = Icons.Default.Info,
            title = "About Us",
            subtitle = "Dynamic Dot v$versionName",
            isNothing = isNothing,
            onClick = { activeInfoDialog = "about" }
        )
        FlagshipDivider(isNothing)
        SettingsInfoRow(
            icon = Icons.Default.RestartAlt,
            title = "Reset All Settings",
            subtitle = "Restore all dot preferences to default values",
            isNothing = isNothing,
            isDestructive = true,
            onClick = { activeInfoDialog = "reset" }
        )
    }

    if (activeInfoDialog == "reset") {
        AlertDialog(
            onDismissRequest = { activeInfoDialog = null },
            containerColor = FlagshipColors.card(isNothing),
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Reset All Settings?",
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
            },
            text = {
                Text(
                    text = "This will restore all Dynamic Dot preferences, gestures, and defaults on this device.",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsRepo.resetToDefaults()
                        activeInfoDialog = null
                        Toast.makeText(context, "All settings reset to defaults", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlagshipColors.dangerText(isNothing),
                        contentColor = Color.White
                    )
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeInfoDialog = null }) {
                    Text("Cancel", color = FlagshipColors.inkMuted(isNothing), fontSize = 12.5.sp)
                }
            }
        )
    } else if (activeInfoDialog != null) {
        val isPrivacyDialog = activeInfoDialog == "privacy"
        val (dialogTitle, dialogBody) = when (activeInfoDialog) {
            "help" -> "Help & Support" to
                "• Dot not visible? Ensure the top Power switch is ON and Accessibility Service is enabled.\n\n" +
                "• Music, timers, or notifications missing? Enable Live Alert access in the Features tab.\n\n" +
                "• Dot pausing in the background? Open App Info below and set Battery to Unrestricted."
            "contact" -> "Contact Us" to
                "For bug reports, feature requests, or support, reach out to:\n\ntheanupamkumar7802@gmail.com"
            "privacy" -> "Privacy Policy" to
                "Dynamic Dot processes all notifications, calls, media, and device events strictly on your device.\n\n" +
                "• Accessibility Service is used only to render the Dynamic Dot overlay above the status bar, handle touch gestures, check the active foreground app package name (for Hide in Foreground), and check system window bounds and System UI labels to hide when the notification shade or quick settings panel is open. It never reads, logs, or transmits other apps' screen text, passwords, or personal content.\n" +
                "• Notification Access is used only to display live activities inside the dot.\n" +
                "• All processing stays local on your device. We do not collect, store, or transmit personal data."
            else -> "About Dynamic Dot" to
                "Dynamic Dot brings an interactive dot around your camera cutout for live music, timers, calls, deliveries, and system alerts.\n\n" +
                "Version: $versionName"
        }
        AlertDialog(
            onDismissRequest = { activeInfoDialog = null },
            containerColor = FlagshipColors.card(isNothing),
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = dialogTitle,
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = dialogBody,
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    if (isPrivacyDialog) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://github.com/theanupamkumar1/dynamic-dot/blob/main/PRIVACY_POLICY.md")
                                        )
                                    )
                                } catch (_: Exception) {}
                            },
                            border = BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "View Online Privacy Policy",
                                color = FlagshipColors.inkPrimary(isNothing),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { activeInfoDialog = null },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlagshipColors.primaryFill(isNothing),
                        contentColor = FlagshipColors.primaryText(isNothing)
                    )
                ) {
                    Text("Close", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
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
            .clickable(role = Role.Button) {
                try {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        putExtra(":settings:fragment_args_key", "battery_settings")
                        putExtra(
                            ":settings:show_fragment_args",
                            android.os.Bundle().apply { putString(":settings:fragment_args_key", "battery_settings") }
                        )
                    }
                    context.startActivity(intent)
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
                    tint = if (isNothing) Color.White else FlagshipColors.accentHighlight(false),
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
                    text = "If the dot pauses on Xiaomi, Oppo, Vivo, or Realme devices, set Battery to Unrestricted in App Info.",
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
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isNothing: Boolean,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val iconTint = when {
        isDestructive -> FlagshipColors.dangerText(isNothing)
        isNothing -> Color.White
        else -> FlagshipColors.accentTextColored(false)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { onClick() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (isDestructive) FlagshipColors.dangerText(isNothing).copy(alpha = 0.12f)
                        else FlagshipColors.innerWell(isNothing)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = if (isDestructive) FlagshipColors.dangerText(isNothing) else FlagshipColors.inkPrimary(isNothing),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
                Text(
                    text = subtitle,
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 11.5.sp
                )
            }
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = if (isDestructive) FlagshipColors.dangerText(isNothing).copy(alpha = 0.7f) else FlagshipColors.inkMuted(isNothing),
            modifier = Modifier.size(18.dp)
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
                        if (enabled) FlagshipColors.primaryFill(isNothing) else FlagshipColors.innerWell(isNothing)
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
                    tint = if (enabled) FlagshipColors.primaryText(isNothing) else FlagshipColors.inkMuted(isNothing),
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
            onCheckedChange = onToggle,
            label = title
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
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = if (isNothing) Color.White else accent,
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
                .heightIn(min = 34.dp)
                .clip(CircleShape)
                .background(accent)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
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
