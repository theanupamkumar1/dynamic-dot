package com.dynamicisland.app.ui.settings

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.CalibrationTask
import com.dynamicisland.app.model.CustomPreset
import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.model.SecondaryCalibrationTask
import com.dynamicisland.app.util.CutoutDetectionHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheetHost(
    activeSheet: ActiveSheet?,
    context: Context,
    config: CutoutConfig,
    savedPresets: List<CustomPreset>,
    isNothing: Boolean,
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager,
    onSwitchSheet: (ActiveSheet) -> Unit,
    onDismiss: () -> Unit
) {
    if (activeSheet == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FlagshipColors.card(isNothing),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.22f))
            )
        }
    ) {
        val (title, subtitle) = when (activeSheet) {
            ActiveSheet.CUTOUT -> "Cutout Calibration" to "Fine-tune dot coordinates and save presets"
            ActiveSheet.VISUALS -> "Visual Effects" to "Customize wave color, motion style, and timers"
            ActiveSheet.GESTURES -> "Gestures & Touch" to "Configure taps, swipes, and haptic feedback"
            ActiveSheet.BATTERY -> "Battery & Charging" to "Choose which charging events animate in the dot"
            ActiveSheet.PRIVACY -> "Lockscreen & Privacy" to "Control lockscreen, DND, and visibility"
            ActiveSheet.APPS -> "Notification Sources" to "Choose which apps can trigger Dynamic Dot"
            ActiveSheet.AUTO_EXPAND_APPS -> "Auto-Expand Apps" to "Choose which apps auto-expand on arrival"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = if (isNothing) 14.sp else 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                    )
                    Text(
                        text = subtitle,
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(FlagshipColors.canvas(isNothing))
                            .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = FlagshipColors.inkPrimary(isNothing),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = FlagshipColors.divider(isNothing))
            Spacer(modifier = Modifier.height(14.dp))

            when (activeSheet) {
                ActiveSheet.CUTOUT -> CutoutSheetBody(
                    config = config,
                    savedPresets = savedPresets,
                    isNothing = isNothing,
                    settingsRepo = settingsRepo,
                    stateManager = stateManager
                )
                ActiveSheet.VISUALS -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FlagshipToggleRow(
                        title = "Dynamic Music Wave Color",
                        subtitle = "Match equalizer wave bars to album art (green when off).",
                        checked = config.dynamicWaveColor,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(dynamicWaveColor = it)) }
                    )
                    FlagshipDivider(isNothing)
                    Text(
                        text = "Animation Style",
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlagshipSegmentedControl(
                        options = listOf("Spring", "Expand"),
                        selectedIndex = if (config.animationStyle == "expand") 1 else 0,
                        isNothing = isNothing,
                        onSelect = { idx ->
                            val next = if (idx == 1) "expand" else "spring"
                            settingsRepo.updateConfig(config.copy(animationStyle = next))
                        }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipCapsuleSlider(
                        label = "Max Message Lines",
                        value = config.maxNotificationLines.toFloat(),
                        valueRange = 1f..10f,
                        unit = "lines",
                        isNothing = isNothing,
                        onValueChange = { settingsRepo.updateConfig(config.copy(maxNotificationLines = it.toInt())) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipCapsuleSlider(
                        label = "Compact Dot Auto-Dismiss",
                        value = config.pillTimeoutSeconds.toFloat(),
                        valueRange = 0f..20f,
                        unit = "sec",
                        zeroLabel = "Never",
                        isNothing = isNothing,
                        onValueChange = { settingsRepo.updateConfig(config.copy(pillTimeoutSeconds = it.toInt())) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipCapsuleSlider(
                        label = "Expanded Card Timeout",
                        value = config.expandedTimeoutSeconds.toFloat(),
                        valueRange = 0f..20f,
                        unit = "sec",
                        zeroLabel = "Never",
                        isNothing = isNothing,
                        onValueChange = { settingsRepo.updateConfig(config.copy(expandedTimeoutSeconds = it.toInt())) }
                    )
                }
                ActiveSheet.GESTURES -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Single Tap Action", color = FlagshipColors.inkPrimary(isNothing), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlagshipSegmentedControl(
                        options = listOf("Open App", "Expand", "None"),
                        selectedIndex = config.singleTapAction.coerceIn(0, 2),
                        isNothing = isNothing,
                        onSelect = { settingsRepo.updateConfig(config.copy(singleTapAction = it)) }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Long Press Action", color = FlagshipColors.inkPrimary(isNothing), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlagshipSegmentedControl(
                        options = listOf("Open App", "Expand", "Dismiss"),
                        selectedIndex = config.longPressAction.coerceIn(0, 2),
                        isNothing = isNothing,
                        onSelect = { settingsRepo.updateConfig(config.copy(longPressAction = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Swipe to Dismiss",
                        subtitle = "Slide horizontally to clear alerts.",
                        checked = config.enableSwipeDismiss,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(enableSwipeDismiss = it)) }
                    )
                    FlagshipDivider(isNothing)
                    Text(
                        text = "Right Swipe Action",
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Hide the dot on right swipe; swipe left on the cutout to reveal it again.",
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlagshipSegmentedControl(
                        options = listOf("None", "Hide"),
                        selectedIndex = if (config.rightSwipeAction == 1) 1 else 0,
                        isNothing = isNothing,
                        onSelect = { idx ->
                            settingsRepo.updateConfig(config.copy(rightSwipeAction = idx))
                        }
                    )
                    FlagshipDivider(isNothing)
                    Text(
                        text = "Vibration Intensity",
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Controls haptic feedback on gestures and incoming alerts.",
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlagshipSegmentedControl(
                        options = listOf("Off", "Subtle", "Mid", "High"),
                        selectedIndex = config.vibrationIntensity.coerceIn(0, 3),
                        isNothing = isNothing,
                        onSelect = { level ->
                            val enabled = level > 0
                            settingsRepo.updateConfig(
                                config.copy(
                                    vibrationIntensity = level,
                                    enableHaptics = enabled,
                                    enableAlertHaptics = enabled
                                )
                            )
                            previewVibrationIntensity(context, level)
                        }
                    )
                }
                ActiveSheet.BATTERY -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FlagshipToggleRow(
                        title = "Charger Connected",
                        subtitle = "Animate the dot when plugged into power.",
                        checked = config.batteryShowCharging,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(batteryShowCharging = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Fast Charging Wattage",
                        subtitle = "Show live SuperVOOC / USB-PD charging speed.",
                        checked = config.batteryShowWattage,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(batteryShowWattage = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Low Battery Warning (<15%)",
                        subtitle = "Pulse a low battery alert below 15%.",
                        checked = config.batteryShowLow,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(batteryShowLow = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Battery Fully Charged",
                        subtitle = "Notify when charge reaches 100%.",
                        checked = config.batteryShowFull,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(batteryShowFull = it)) }
                    )
                }
                ActiveSheet.PRIVACY -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FlagshipToggleRow(
                        title = "Show on Lockscreen & AOD",
                        subtitle = "Display the dot while your device is locked.",
                        checked = config.showOnLockscreen,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(showOnLockscreen = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Biometric Unlock Widget",
                        subtitle = "Show an unlock animation when unlocking your device.",
                        checked = config.enableFaceUnlock,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(enableFaceUnlock = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Hide Sensitive Content",
                        subtitle = "Mask message text until unlocked.",
                        checked = config.hideSensitiveOnLockscreen,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(hideSensitiveOnLockscreen = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Respect Do Not Disturb",
                        subtitle = "Follow system DND rules (priority alerts allowed).",
                        checked = config.ignoreDnd,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(ignoreDnd = it)) }
                    )
                    FlagshipDivider(isNothing)
                    FlagshipToggleRow(
                        title = "Ignore Persistent Services",
                        subtitle = "Hide background system and ongoing notifications.",
                        checked = config.ignoreOngoing,
                        isNothing = isNothing,
                        onCheckedChange = { settingsRepo.updateConfig(config.copy(ignoreOngoing = it)) }
                    )
                }
                ActiveSheet.APPS -> AppsSheetBody(
                    context = context,
                    isNothing = isNothing,
                    allToggleTitle = "Allow All Installed Apps",
                    allToggleActiveSubtitle = "All apps active",
                    allowAllInitially = config.allowedPackages.isEmpty(),
                    selectedPackages = config.allowedPackages,
                    actionLabel = "Apply Filter",
                    onSave = { allowAll, updated ->
                        settingsRepo.setAllowedPackages(if (allowAll) emptySet() else updated)
                        onDismiss()
                    }
                )
                ActiveSheet.AUTO_EXPAND_APPS -> AppsSheetBody(
                    context = context,
                    isNothing = isNothing,
                    allToggleTitle = "Auto-Expand All Apps",
                    allToggleActiveSubtitle = "Every allowed notification auto-expands",
                    allowAllInitially = config.autoExpandAllApps,
                    selectedPackages = config.autoExpandPackages,
                    actionLabel = "Save Auto-Expand Apps",
                    onSave = { allowAll, updated ->
                        settingsRepo.updateConfig(
                            config.copy(
                                autoExpandAllApps = allowAll,
                                autoExpandPackages = if (allowAll) config.autoExpandPackages else updated
                            )
                        )
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun CutoutSheetBody(
    config: CutoutConfig,
    savedPresets: List<CustomPreset>,
    isNothing: Boolean,
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager
) {
    val view = LocalView.current
    var showPresetInput by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Saved Presets", color = FlagshipColors.inkPrimary(isNothing), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(FlagshipColors.accentPrimary(isNothing))
                    .clickable { showPresetInput = !showPresetInput }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val onAccent = FlagshipColors.accentOnPrimary(isNothing)
                Icon(Icons.Default.Add, contentDescription = null, tint = onAccent, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save", color = onAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (showPresetInput) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    placeholder = { Text("Preset name...", color = FlagshipColors.inkMuted(isNothing), fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = FlagshipColors.inkPrimary(isNothing),
                        unfocusedTextColor = FlagshipColors.inkPrimary(isNothing),
                        focusedBorderColor = FlagshipColors.accentPrimary(isNothing),
                        unfocusedBorderColor = FlagshipColors.cardBorder(isNothing)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        settingsRepo.saveCurrentAsCustomPreset(
                            newPresetName.ifBlank { "Setup ${savedPresets.size + 1}" }
                        )
                        newPresetName = ""
                        showPresetInput = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FlagshipColors.accentPrimary(isNothing)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Add", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        if (savedPresets.isEmpty() && !showPresetInput) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "No saved presets yet. Tap Save to store this alignment.",
                color = FlagshipColors.inkMuted(isNothing),
                fontSize = 11.5.sp
            )
        } else if (savedPresets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(savedPresets, key = { it.id }) { p ->
                    val active = config.activePresetName == p.name
                    Column(
                        modifier = Modifier
                            .widthIn(min = 138.dp, max = 176.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (active) FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.12f)
                                else FlagshipColors.canvas(isNothing)
                            )
                            .border(
                                1.dp,
                                if (active) FlagshipColors.accentPrimary(isNothing) else FlagshipColors.cardBorder(isNothing),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                settingsRepo.applyCustomPreset(p)
                                stateManager.postTask(CalibrationTask())
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = p.name,
                                color = FlagshipColors.inkPrimary(isNothing),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { settingsRepo.deleteCustomPreset(p.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Delete preset ${p.name}",
                                    tint = FlagshipColors.inkMuted(isNothing),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = "X:${p.offsetX.toInt()} Y:${p.offsetY.toInt()} W:${p.pillWidth.toInt()}",
                            color = FlagshipColors.inkMuted(isNothing),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        FlagshipCapsuleSlider(
            label = "Horizontal Shift (X)",
            value = config.offsetX,
            valueRange = -180f..180f,
            unit = "dp",
            isNothing = isNothing,
            onValueChange = {
                settingsRepo.updateConfig(config.copy(offsetX = it, activePresetName = null))
                stateManager.removeTask("secondary_calibration_task")
                stateManager.postTask(CalibrationTask())
            }
        )
        FlagshipDivider(isNothing)
        FlagshipCapsuleSlider(
            label = "Vertical Margin (Y)",
            value = config.offsetY,
            valueRange = 0f..60f,
            unit = "dp",
            isNothing = isNothing,
            onValueChange = {
                settingsRepo.updateConfig(config.copy(offsetY = it, activePresetName = null))
                stateManager.removeTask("secondary_calibration_task")
                stateManager.postTask(CalibrationTask())
            }
        )
        FlagshipDivider(isNothing)
        FlagshipCapsuleSlider(
            label = "Dot Width",
            value = config.pillWidth,
            valueRange = 84f..220f,
            unit = "dp",
            isNothing = isNothing,
            onValueChange = {
                settingsRepo.updateConfig(config.copy(pillWidth = it, activePresetName = null))
                stateManager.removeTask("secondary_calibration_task")
                stateManager.postTask(CalibrationTask())
            }
        )
        FlagshipDivider(isNothing)
        FlagshipCapsuleSlider(
            label = "Dot Height",
            value = config.pillHeight,
            valueRange = 26f..50f,
            unit = "dp",
            isNothing = isNothing,
            onValueChange = {
                settingsRepo.updateConfig(config.copy(pillHeight = it, activePresetName = null))
                stateManager.removeTask("secondary_calibration_task")
                stateManager.postTask(CalibrationTask())
            }
        )
        FlagshipDivider(isNothing)
        FlagshipCapsuleSlider(
            label = "Corner Radius",
            value = config.pillRadius,
            valueRange = 4f..26f,
            unit = "dp",
            isNothing = isNothing,
            onValueChange = {
                settingsRepo.updateConfig(config.copy(pillRadius = it, activePresetName = null))
                stateManager.removeTask("secondary_calibration_task")
                stateManager.postTask(CalibrationTask())
            }
        )
        FlagshipDivider(isNothing)
        FlagshipCapsuleSlider(
            label = "Edge Padding",
            value = config.pillEdgePadding,
            valueRange = 2f..18f,
            unit = "dp",
            isNothing = isNothing,
            onValueChange = {
                settingsRepo.updateConfig(config.copy(pillEdgePadding = it, activePresetName = null))
                stateManager.removeTask("secondary_calibration_task")
                stateManager.postTask(CalibrationTask(showEdgePaddingPreview = true))
            }
        )


        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(16.dp))
                .clickable {
                    val fit = CutoutDetectionHelper.detectFromView(view)
                    settingsRepo.updateConfig(CutoutDetectionHelper.applyFitToConfig(config, fit))
                    stateManager.removeTask("secondary_calibration_task")
                    stateManager.postTask(CalibrationTask())
                }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, tint = FlagshipColors.accentPrimary(isNothing), modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Reset to Auto-Detected Cutout",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val icon: Bitmap?
)

internal fun drawableToAppBitmap(drawable: android.graphics.drawable.Drawable): Bitmap {
    if (drawable is android.graphics.drawable.BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val w = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 48
    val h = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 48
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    drawable.setBounds(0, 0, c.width, c.height)
    drawable.draw(c)
    return bmp
}

@Composable
private fun AppsSheetBody(
    context: Context,
    isNothing: Boolean,
    allToggleTitle: String,
    allToggleActiveSubtitle: String,
    allowAllInitially: Boolean,
    selectedPackages: Set<String>,
    actionLabel: String,
    onSave: (Boolean, Set<String>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var allowAllState by remember(allowAllInitially) { mutableStateOf(allowAllInitially) }
    val currentSelected = remember(selectedPackages) {
        mutableStateMapOf<String, Boolean>().apply {
            selectedPackages.forEach { put(it, true) }
        }
    }
    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            installedApps = pm.queryIntentActivities(intent, 0)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo.packageName
                    if (pkg == context.packageName) return@mapNotNull null
                    InstalledAppItem(
                        packageName = pkg,
                        label = ri.loadLabel(pm).toString(),
                        icon = drawableToAppBitmap(ri.loadIcon(pm))
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            isLoading = false
        }
    }

    val filtered = remember(searchQuery, installedApps) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search apps or packages...", color = FlagshipColors.inkMuted(isNothing), fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = FlagshipColors.inkPrimary(isNothing),
                unfocusedTextColor = FlagshipColors.inkPrimary(isNothing),
                focusedBorderColor = FlagshipColors.accentPrimary(isNothing),
                unfocusedBorderColor = FlagshipColors.cardBorder(isNothing)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Master allow-all row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(allToggleTitle, color = FlagshipColors.inkPrimary(isNothing), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (allowAllState) allToggleActiveSubtitle else "${currentSelected.size} custom apps active",
                    color = FlagshipColors.accentPrimary(isNothing),
                    fontSize = 11.sp
                )
            }
            FlagshipToggleSwitch(
                checked = allowAllState,
                isNothing = isNothing,
                onCheckedChange = { allowAll ->
                    allowAllState = allowAll
                    currentSelected.clear()
                },
                label = allToggleTitle
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FlagshipColors.accentPrimary(isNothing))
            }
        } else if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SearchOff,
                    contentDescription = null,
                    tint = FlagshipColors.inkMuted(isNothing),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (searchQuery.isNotBlank()) "No apps match \"$searchQuery\"" else "No launchable apps found",
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (searchQuery.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(onClick = { searchQuery = "" }) {
                        Text(
                            text = "Clear search",
                            color = FlagshipColors.accentTextColored(isNothing),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            val toggleApp: (String, Boolean) -> Unit = { pkg, targetChecked ->
                if (allowAllState) {
                    if (!targetChecked) {
                        allowAllState = false
                        currentSelected.clear()
                        installedApps.forEach { item ->
                            if (item.packageName != pkg) {
                                currentSelected[item.packageName] = true
                            }
                        }
                    }
                } else {
                    if (targetChecked) {
                        currentSelected[pkg] = true
                        if (installedApps.isNotEmpty() && installedApps.all { currentSelected[it.packageName] == true }) {
                            allowAllState = true
                            currentSelected.clear()
                        }
                    } else {
                        currentSelected.remove(pkg)
                    }
                }
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = allowAllState || currentSelected[app.packageName] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toggleApp(app.packageName, !checked) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (app.icon != null) {
                            Image(
                                bitmap = app.icon.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(FlagshipColors.canvas(isNothing))
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                color = FlagshipColors.inkPrimary(isNothing),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                color = FlagshipColors.inkMuted(isNothing),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FlagshipToggleSwitch(
                            checked = checked,
                            isNothing = isNothing,
                            onCheckedChange = { isChecked -> toggleApp(app.packageName, isChecked) },
                            label = app.label
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { onSave(allowAllState, currentSelected.keys.toSet()) },
            enabled = allowAllState || currentSelected.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(
                containerColor = FlagshipColors.accentPrimary(isNothing),
                disabledContainerColor = FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.1f)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = if (allowAllState || currentSelected.isNotEmpty()) actionLabel else "Select at least 1 app",
                color = if (allowAllState || currentSelected.isNotEmpty()) Color.White else FlagshipColors.inkMuted(isNothing),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun previewVibrationIntensity(context: Context, intensity: Int) {
    if (intensity <= 0) return
    val (durationMs, amplitude) = when (intensity) {
        1 -> 10L to 45
        3 -> 45L to 255
        else -> 24L to 145
    }
    try {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vm?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val attrs = android.os.VibrationAttributes.Builder()
                .setUsage(android.os.VibrationAttributes.USAGE_TOUCH)
                .build()
            vibrator.vibrate(android.os.VibrationEffect.createOneShot(durationMs, amplitude), attrs)
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            vibrator.vibrate(android.os.VibrationEffect.createOneShot(durationMs, amplitude))
        } else {
            vibrator.vibrate(durationMs)
        }
    } catch (_: Exception) {
    }
}
