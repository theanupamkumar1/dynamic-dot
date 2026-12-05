package com.dynamicisland.app.ui.settings

import android.content.Context
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.*
import com.dynamicisland.app.util.CutoutDetectionHelper
import com.dynamicisland.app.util.ExperienceModeHelper

private data class ModeOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector
)

private val EXPERIENCE_MODES = listOf(
    ModeOption(
        id = ExperienceModeHelper.MODE_BALANCED,
        title = "Balanced",
        subtitle = "Spring motion, tap to expand, auto-hide in fullscreen",
        badge = "DEFAULT",
        icon = Icons.Default.Balance
    ),
    ModeOption(
        id = ExperienceModeHelper.MODE_MINIMAL,
        title = "Minimal",
        subtitle = "Compact pill only, fast 2s dismiss, clean center expand",
        badge = "SUBTLE",
        icon = Icons.Default.BlurOn
    ),
    ModeOption(
        id = ExperienceModeHelper.MODE_EXPRESSIVE,
        title = "Expressive",
        subtitle = "Auto-expand alerts, dynamic wave color, persistent cards",
        badge = "DYNAMIC",
        icon = Icons.Default.Whatshot
    )
)

@Composable
internal fun HomeTabContent(
    context: Context,
    config: CutoutConfig,
    isNothing: Boolean,
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager,
    onStartService: () -> Unit,
    onOpenCutoutSheet: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val isDemoRunning by stateManager.isDemoRunning.collectAsState()
    val primaryTask by stateManager.primaryTask.collectAsState()
    val isTestingLive = isDemoRunning || (primaryTask != null && primaryTask !is AmbientTask && primaryTask !is CalibrationTask)

    var isStageDragging by remember { mutableStateOf(false) }
    val latestConfig by rememberUpdatedState(config)

    val triggerPreviewState: (IslandTask) -> Unit = { task ->
        if (!Settings.canDrawOverlays(context)) {
            Toast.makeText(
                context,
                "Please allow 'Display Over Other Apps' in Settings tab first.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            onStartService()
            stateManager.stopAutomatedDemo()
            stateManager.clearAllTasks()
            stateManager.postTask(task)
        }
    }

    // 1. Hero Island Stage Card
    FlagshipCard(isNothing = isNothing) {
        // Header Row: Drag Prompt + Compact ▶ Test Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.OpenWith,
                    contentDescription = null,
                    tint = FlagshipColors.accentText(isNothing),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "Drag stage to move • Pinch to resize",
                    color = Color(0xFFE4E4E7),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (isTestingLive) {
                            if (isNothing) Brush.horizontalGradient(listOf(Color.White, Color.White))
                            else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.16f)))
                        } else {
                            if (isNothing) Brush.horizontalGradient(listOf(FlagshipColors.NothingRed, FlagshipColors.NothingRed))
                            else FlagshipColors.primaryBrush(false)
                        }
                    )
                    .border(
                        width = if (isTestingLive && !isNothing) 1.dp else 0.dp,
                        color = if (isTestingLive && !isNothing) Color.White.copy(alpha = 0.2f) else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable {
                        if (!Settings.canDrawOverlays(context)) {
                            Toast.makeText(
                                context,
                                "Allow 'Display Over Other Apps' in Settings first.",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@clickable
                        }
                        onStartService()
                        if (isTestingLive) {
                            stateManager.stopAutomatedDemo()
                            stateManager.clearAllTasks()
                        } else {
                            stateManager.startAutomatedDemo()
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isTestingLive) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = if (isTestingLive && isNothing) Color.Black else Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isTestingLive) "Stop" else "Test",
                    color = if (isTestingLive && isNothing) Color.Black else Color.White,
                    fontSize = if (isNothing) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Direct Manipulation Touch Pad: Drag moves live overlay pill, Pinch resizes width/height
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isNothing) Color(0xFF0A0A0A) else Color.Black.copy(alpha = 0.36f))
                .border(
                    1.dp,
                    if (isStageDragging) FlagshipColors.NothingRed.copy(alpha = 0.85f)
                    else Color.White.copy(alpha = 0.06f),
                    RoundedCornerShape(16.dp)
                )
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val live = latestConfig
                        val hasPan = kotlin.math.abs(pan.x) > 0.2f || kotlin.math.abs(pan.y) > 0.2f
                        val hasZoom = kotlin.math.abs(zoom - 1f) > 0.005f
                        if (!hasPan && !hasZoom) return@detectTransformGestures
                        isStageDragging = true
                        onStartService()
                        if (stateManager.primaryTask.value !is CalibrationTask) {
                            stateManager.postTask(CalibrationTask())
                        }
                        val nextX = (live.offsetX + pan.x / density).coerceIn(-180f, 180f)
                        val nextY = (live.offsetY + pan.y / density).coerceIn(0f, 60f)
                        val nextW = (live.pillWidth * zoom).coerceIn(84f, 220f)
                        val nextH = (live.pillHeight * zoom).coerceIn(26f, 50f)
                        settingsRepo.updateConfig(
                            live.copy(
                                offsetX = nextX,
                                offsetY = nextY,
                                pillWidth = nextW,
                                pillHeight = nextH,
                                position = CutoutPosition.CUSTOM,
                                activePresetName = null
                            )
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Subtle dashed alignment crosshair
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(
                        if (isStageDragging) FlagshipColors.NothingRed.copy(alpha = 0.65f)
                        else Color.White.copy(alpha = 0.08f)
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        if (isStageDragging) FlagshipColors.NothingRed.copy(alpha = 0.55f)
                        else Color.White.copy(alpha = 0.06f)
                    )
            )

            // Live miniature pill visual mirror inside the stage
            Box(
                modifier = Modifier
                    .widthIn(min = 124.dp, max = 180.dp)
                    .height((config.pillHeight * 0.8f).dp.coerceIn(24.dp, 36.dp))
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(
                        1.dp,
                        if (isStageDragging) FlagshipColors.NothingRed else FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.6f),
                        CircleShape
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X:${config.offsetX.toInt()}  Y:${config.offsetY.toInt()}  ${config.pillWidth.toInt()}×${config.pillHeight.toInt()}",
                    color = Color(0xFFD4D4D8),
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }

        // Minimal Floating Preview Strip (Visible only while ▶ Test is active)
        AnimatedVisibility(visible = isTestingLive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isNothing) Color(0xFF0A0A0A) else Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PreviewMiniChip(
                    label = "Music",
                    active = primaryTask is MediaTask,
                    isNothing = isNothing,
                    onClick = {
                        triggerPreviewState(
                            MediaTask(
                                title = "Midnight City",
                                artist = "M83",
                                isPlaying = true,
                                playbackPositionMs = 45000,
                                trackDurationMs = 230000,
                                accentColor = 0xFFFF2D55L
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                PreviewMiniChip(
                    label = "Call",
                    active = primaryTask is CallTask,
                    isNothing = isNothing,
                    onClick = {
                        triggerPreviewState(
                            CallTask(
                                callerName = "Aarav Sharma",
                                isIncoming = true,
                                isVoip = true,
                                appName = "WhatsApp"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                PreviewMiniChip(
                    label = "Charge",
                    active = primaryTask is ChargingAlert,
                    isNothing = isNothing,
                    onClick = {
                        triggerPreviewState(
                            ChargingAlert(batteryPercent = 88, isCharging = true, isFastCharging = true, wattage = "67W Fast")
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                PreviewMiniChip(
                    label = "Maps",
                    active = primaryTask is NavigationTask,
                    isNothing = isNothing,
                    onClick = {
                        triggerPreviewState(
                            NavigationTask(
                                direction = NavDirection.TURN_RIGHT,
                                distanceText = "250 m",
                                instruction = "Turn right onto MI Road",
                                etaText = "6 min"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                PreviewMiniChip(
                    label = "Split",
                    active = stateManager.taskCount.collectAsState().value >= 2,
                    isNothing = isNothing,
                    onClick = {
                        if (!Settings.canDrawOverlays(context)) return@PreviewMiniChip
                        onStartService()
                        stateManager.stopAutomatedDemo()
                        stateManager.clearAllTasks()
                        stateManager.postTask(MediaTask(title = "Blinding Lights", artist = "The Weeknd", isPlaying = true))
                        stateManager.postTask(TimerTask(label = "Timer", remainingSeconds = 134, totalSeconds = 300))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 0.8.dp)
        Spacer(modifier = Modifier.height(10.dp))

        // 3 Clean Cutout Snap Chips (Auto-Fit | Center | Left) + Single 'Adjust' Sheet Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val isAutoFit = config.activePresetName == "Auto-Detected Fit"
                val isCenter = !isAutoFit && config.position == CutoutPosition.CENTER_PUNCH_HOLE
                val isLeft = !isAutoFit && config.position == CutoutPosition.LEFT_PUNCH_HOLE

                CutoutSnapChip(
                    label = "Auto-Fit",
                    active = isAutoFit,
                    isNothing = isNothing,
                    onClick = {
                        isStageDragging = false
                        val fit = CutoutDetectionHelper.detectFromView(view)
                        settingsRepo.updateConfig(CutoutDetectionHelper.applyFitToConfig(config, fit))
                        onStartService()
                        stateManager.postTask(CalibrationTask())
                    }
                )
                CutoutSnapChip(
                    label = "Center",
                    active = isCenter,
                    isNothing = isNothing,
                    onClick = {
                        isStageDragging = false
                        settingsRepo.applyPreset(CutoutPosition.CENTER_PUNCH_HOLE)
                        onStartService()
                        stateManager.postTask(CalibrationTask())
                    }
                )
                CutoutSnapChip(
                    label = "Left",
                    active = isLeft,
                    isNothing = isNothing,
                    onClick = {
                        isStageDragging = false
                        settingsRepo.applyPreset(CutoutPosition.LEFT_PUNCH_HOLE)
                        onStartService()
                        stateManager.postTask(CalibrationTask())
                    }
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isNothing) Color(0xFF1E1E1E) else Color.White.copy(alpha = 0.07f))
                    .border(
                        1.dp,
                        if (isNothing) Color(0xFF303030) else Color.White.copy(alpha = 0.10f),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        isStageDragging = false
                        onOpenCutoutSheet()
                    }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Adjust",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Adjust",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    // 3. Visual Style Switcher
    FlagshipSectionLabel(text = "Visual Style", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StyleCard(
            title = "Classic Island",
            description = "Glossy OLED black pill, smooth springs & dynamic color waves.",
            selected = config.theme == IslandTheme.REGULAR,
            bgBrush = if (config.theme == IslandTheme.REGULAR) {
                Brush.verticalGradient(listOf(Color(0xFF4F46E5).copy(alpha = 0.22f), FlagshipColors.ObsidianCard))
            } else {
                Brush.verticalGradient(listOf(FlagshipColors.card(isNothing), FlagshipColors.card(isNothing)))
            },
            borderColor = if (config.theme == IslandTheme.REGULAR) FlagshipColors.BlueEnd else FlagshipColors.cardBorder(isNothing),
            checkColor = FlagshipColors.BlueEnd,
            monoTitle = false,
            onClick = { settingsRepo.setTheme(IslandTheme.REGULAR) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )

        StyleCard(
            title = "Dot Matrix Island",
            description = "Monospace labels, matte black frame & signature red accents.",
            selected = config.theme == IslandTheme.NOTHING,
            bgBrush = Brush.verticalGradient(listOf(FlagshipColors.NothingCard, FlagshipColors.NothingCard)),
            borderColor = if (config.theme == IslandTheme.NOTHING) FlagshipColors.NothingRed else FlagshipColors.cardBorder(isNothing),
            checkColor = FlagshipColors.NothingRed,
            monoTitle = true,
            onClick = { settingsRepo.setTheme(IslandTheme.NOTHING) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    // 4. Smart Experience Modes (Balanced / Minimal / Expressive)
    FlagshipSectionLabel(text = "Experience Mode", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EXPERIENCE_MODES.forEach { mode ->
            val selected = config.experienceMode == mode.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        when {
                            isNothing -> FlagshipColors.NothingCard
                            selected -> Color(0xFF1C1C24)
                            else -> FlagshipColors.ObsidianCard.copy(alpha = 0.85f)
                        }
                    )
                    .border(
                        BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            when {
                                selected && isNothing -> FlagshipColors.NothingRed
                                selected -> FlagshipColors.BlueEnd
                                isNothing -> Color(0xFF222222)
                                else -> Color.White.copy(alpha = 0.08f)
                            }
                        ),
                        RoundedCornerShape(22.dp)
                    )
                    .clickable {
                        settingsRepo.applyExperienceMode(mode.id)
                    }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                when {
                                    isNothing && selected -> FlagshipColors.NothingRed
                                    isNothing -> Color(0xFF1F1F1F)
                                    selected -> FlagshipColors.BlueEnd.copy(alpha = 0.2f)
                                    else -> Color.White.copy(alpha = 0.05f)
                                }
                            )
                            .border(
                                width = if (!isNothing && selected) 1.dp else 0.dp,
                                color = if (!isNothing && selected) FlagshipColors.BlueEnd.copy(alpha = 0.45f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = mode.icon,
                            contentDescription = null,
                            tint = when {
                                selected && isNothing -> Color.White
                                selected -> FlagshipColors.BlueText
                                else -> Color(0xFFA1A1AA)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = mode.title,
                                color = Color.White,
                                fontSize = if (isNothing) 12.5.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isNothing) Color(0xFF222222) else Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = mode.badge,
                                    color = Color(0xFFD4D4D8),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = mode.subtitle,
                            color = Color(0xFFA1A1AA),
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp,
                            maxLines = 2
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                selected && isNothing -> FlagshipColors.NothingRed
                                selected -> FlagshipColors.accentPrimary(false)
                                else -> Color.Transparent
                            }
                        )
                        .border(
                            1.5.dp,
                            when {
                                selected && isNothing -> FlagshipColors.NothingRed
                                selected -> FlagshipColors.accentPrimary(false)
                                else -> Color.White.copy(alpha = 0.18f)
                            },
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewMiniChip(
    label: String,
    active: Boolean,
    isNothing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (active) Modifier.background(FlagshipColors.accentPrimary(isNothing)) else Modifier
            )
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) FlagshipColors.accentOnPrimary(isNothing) else Color(0xFFA1A1AA),
            fontSize = if (isNothing && active) 9.sp else 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (isNothing && active) FontFamily.Monospace else FontFamily.Default
        )
    }
}

@Composable
private fun CutoutSnapChip(
    label: String,
    active: Boolean,
    isNothing: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    active && isNothing -> Color.White
                    active -> FlagshipColors.BlueEnd.copy(alpha = 0.2f)
                    isNothing -> Color(0xFF1D1D1D)
                    else -> Color.White.copy(alpha = 0.05f)
                }
            )
            .border(
                1.dp,
                when {
                    active && !isNothing -> FlagshipColors.BlueEnd.copy(alpha = 0.55f)
                    else -> Color.Transparent
                },
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                active && isNothing -> Color.Black
                active -> FlagshipColors.BlueText
                else -> Color(0xFFA1A1AA)
            },
            fontSize = if (active && isNothing) 9.5.sp else 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (active && isNothing) FontFamily.Monospace else FontFamily.Default
        )
    }
}

@Composable
private fun StyleCard(
    title: String,
    description: String,
    selected: Boolean,
    bgBrush: Brush,
    borderColor: Color,
    checkColor: Color,
    monoTitle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bgBrush)
            .border(BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor), RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = if (monoTitle) 11.sp else 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (monoTitle) FontFamily.Monospace else FontFamily.Default,
                maxLines = 2,
                lineHeight = 14.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (selected) checkColor else Color.Transparent)
                    .border(
                        1.5.dp,
                        if (selected) checkColor else Color.White.copy(alpha = 0.18f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            color = Color(0xFFA1A1AA),
            fontSize = 11.sp,
            lineHeight = 14.5.sp
        )
    }
}
