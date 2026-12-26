package com.dynamicisland.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.*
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
        id = ExperienceModeHelper.MODE_MINIMAL,
        title = "Minimal",
        subtitle = "Compact dot only, quick 2s auto-dismiss, clean center expand.",
        badge = "SUBTLE",
        icon = Icons.Default.BlurOn
    ),
    ModeOption(
        id = ExperienceModeHelper.MODE_BALANCED,
        title = "Balanced",
        subtitle = "Smooth expansion, tap to open details, auto-hide in fullscreen.",
        badge = "DEFAULT",
        icon = Icons.Default.Balance
    ),
    ModeOption(
        id = ExperienceModeHelper.MODE_EXPRESSIVE,
        title = "Expressive",
        subtitle = "Auto-expand alerts, dynamic wave color, extended view time.",
        badge = "DYNAMIC",
        icon = Icons.Default.Whatshot
    )
)

@Composable
internal fun HomeTabContent(
    context: Context,
    config: CutoutConfig,
    isNothing: Boolean,
    hasAccessibilityPermission: Boolean,
    hasNotificationAccess: Boolean,
    needsPowerActivation: Boolean,
    needsLiveAlertActivation: Boolean,
    showTestGuide: Boolean,
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager,
    onStartService: () -> Unit,
    onRequestPowerActivation: () -> Unit,
    onRequestLiveAlert: () -> Unit,
    onRequireNotificationAccess: () -> Unit,
    onDemoStarted: () -> Unit,
    onOpenAdjust: () -> Unit,
    onDismissTestGuide: () -> Unit = {}
) {
    val isDemoRunning by stateManager.isDemoRunning.collectAsState()
    val primaryTask by stateManager.primaryTask.collectAsState()
    val isTestingLive = isDemoRunning || (primaryTask != null && primaryTask !is AmbientTask && primaryTask !is CalibrationTask)
    val isFocusTestGuide = !needsPowerActivation && !needsLiveAlertActivation && showTestGuide && !isTestingLive
    val isAnyHomeFocus = needsPowerActivation || needsLiveAlertActivation || isFocusTestGuide
    val dimAlpha = if (isAnyHomeFocus) 0.30f else 1f
    val testDimAlpha = if (needsPowerActivation || needsLiveAlertActivation) 0.30f else 1f
    val focusBlurModifier = if (isFocusTestGuide || needsLiveAlertActivation) Modifier.blur(8.dp) else Modifier

    // Live Alert Access Card on Home during setup (disappears smoothly once granted)
    AnimatedVisibility(
        visible = needsLiveAlertActivation,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlagshipCard(
                isNothing = isNothing,
                modifier = Modifier.border(
                    width = 2.dp,
                    color = if (isNothing) Color.White else FlagshipColors.accentHighlight(false),
                    shape = RoundedCornerShape(24.dp)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRequestLiveAlert() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isNothing) Color.White.copy(alpha = 0.14f)
                                    else FlagshipColors.accentPrimary(false).copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (isNothing) Color.White else FlagshipColors.accentPrimary(false),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Live Alert",
                                color = FlagshipColors.inkPrimary(isNothing),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                            )
                            Text(
                                text = "Show music, calls, timers, and notifications in the dot.",
                                color = FlagshipColors.inkMuted(isNothing),
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                    FlagshipToggleSwitch(
                        checked = hasNotificationAccess,
                        isNothing = isNothing,
                        onCheckedChange = { onRequestLiveAlert() },
                        label = "Live Alert"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isNothing) FlagshipColors.card(true) else FlagshipColors.accentHighlight(false))
                        .then(
                            if (isNothing) Modifier.border(1.dp, FlagshipColors.cardBorder(true), RoundedCornerShape(16.dp))
                            else Modifier
                        )
                        .clickable { onRequestLiveAlert() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Enable Live Alert to see music, calls, and notifications.",
                        color = if (isNothing) FlagshipColors.inkPrimary(true) else FlagshipColors.canvas(false),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                    )
                }
            }
        }
    }

    // 1. Visual-First Theme Selector (No text-heavy descriptions)
    Column(modifier = Modifier.fillMaxWidth().then(focusBlurModifier).alpha(dimAlpha)) {
    FlagshipSectionLabel(text = "Theme Style", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VisualThemeCard(
            title = "Regular",
            subtitle = "Warm & fluid",
            selected = config.theme == IslandTheme.REGULAR,
            isDotMatrixCard = false,
            isNothingHost = isNothing,
            onClick = { if (!isAnyHomeFocus) settingsRepo.setTheme(IslandTheme.REGULAR) },
            modifier = Modifier.weight(1f)
        )
        VisualThemeCard(
            title = "DOT MATRIX",
            subtitle = "OLED monochrome",
            selected = config.theme == IslandTheme.NOTHING,
            isDotMatrixCard = true,
            isNothingHost = isNothing,
            onClick = { if (!isAnyHomeFocus) settingsRepo.setTheme(IslandTheme.NOTHING) },
            modifier = Modifier.weight(1f)
        )
    }
    }

    Spacer(modifier = Modifier.height(22.dp))

    // 3. Smart Experience Modes (Balanced / Minimal / Expressive)
    Column(modifier = Modifier.fillMaxWidth().then(focusBlurModifier).alpha(dimAlpha)) {
    FlagshipSectionLabel(text = "Experience Mode", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EXPERIENCE_MODES.forEach { mode ->
            val selected = config.experienceMode == mode.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(FlagshipColors.card(isNothing))
                    .border(
                        BorderStroke(
                            if (selected) 1.6.dp else 1.dp,
                            if (selected) FlagshipColors.selectionBorder(isNothing) else FlagshipColors.cardBorder(isNothing)
                        ),
                        RoundedCornerShape(22.dp)
                    )
                    .semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        this.selected = selected
                    }
                    .clickable(enabled = !isAnyHomeFocus, role = Role.RadioButton) {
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
                                if (selected) FlagshipColors.primaryFill(isNothing) else FlagshipColors.innerWell(isNothing)
                            )
                            .border(
                                width = if (selected) 0.dp else 1.dp,
                                color = if (selected) Color.Transparent else FlagshipColors.cardBorder(isNothing),
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = mode.icon,
                            contentDescription = null,
                            tint = if (selected) FlagshipColors.primaryText(isNothing) else FlagshipColors.inkMuted(isNothing),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = mode.title,
                                color = FlagshipColors.inkPrimary(isNothing),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (selected && !isNothing) FlagshipColors.accentHighlight(false).copy(alpha = 0.16f)
                                        else FlagshipColors.innerWell(isNothing)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = mode.badge,
                                    color = if (selected && !isNothing) FlagshipColors.accentTextColored(false) else FlagshipColors.inkMuted(isNothing),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = mode.subtitle,
                            color = FlagshipColors.inkMuted(isNothing),
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) FlagshipColors.primaryFill(isNothing) else Color.Transparent
                        )
                        .border(
                            1.5.dp,
                            if (selected) FlagshipColors.selectionBorder(isNothing) else FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.22f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        if (isNothing) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(FlagshipColors.NothingRed)
                            )
                        } else {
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
    }

    Spacer(modifier = Modifier.height(22.dp))

    // 3. Highlighted Tooltip Guide pointing down-left at Play Demo
    if (!needsPowerActivation && !needsLiveAlertActivation && showTestGuide && !isTestingLive) {
        val pulse = rememberInfiniteTransition(label = "test_guide_pulse")
        val arrowOffset by pulse.animateFloat(
            initialValue = 0f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "arrow_bob"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.Start
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isNothing) FlagshipColors.card(true) else FlagshipColors.accentHighlight(false))
                    .then(
                        if (isNothing) Modifier.border(1.dp, FlagshipColors.cardBorder(true), RoundedCornerShape(16.dp))
                        else Modifier
                    )
                    .clickable {
                        onDismissTestGuide()
                        if (!hasAccessibilityPermission) {
                            onRequestPowerActivation()
                        } else if (!hasNotificationAccess) {
                            onRequireNotificationAccess()
                        } else {
                            onStartService()
                            stateManager.startAutomatedDemo()
                            onDemoStarted()
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.SouthWest,
                    contentDescription = null,
                    tint = if (isNothing) Color.White else FlagshipColors.canvas(false),
                    modifier = Modifier
                        .offset(x = (-arrowOffset / 2f).dp, y = arrowOffset.dp)
                        .size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tap here to preview Dynamic Dot in action.",
                    color = if (isNothing) FlagshipColors.inkPrimary(true) else FlagshipColors.canvas(false),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
            }
        }
    }

    // Side-by-side 'Play Demo' & 'Adjust' Action Bar
    val testBg = when {
        isNothing && isTestingLive -> FlagshipColors.NothingRed
        isNothing -> FlagshipColors.primaryFill(true)
        isTestingLive -> FlagshipColors.inkPrimary(false)
        else -> FlagshipColors.accentPrimary(false)
    }
    val testContentColor = when {
        isNothing && isTestingLive -> Color.White
        isNothing -> FlagshipColors.primaryText(true)
        isTestingLive -> FlagshipColors.canvas(false)
        else -> Color.White
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Play Demo Button
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .then(if (needsLiveAlertActivation) Modifier.blur(8.dp) else Modifier)
                .alpha(testDimAlpha)
                .shadow(if (isTestingLive || needsPowerActivation) 2.dp else 8.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(testBg)
                .then(
                    if (!needsPowerActivation && showTestGuide && !isTestingLive) {
                        Modifier.border(2.dp, FlagshipColors.accentHighlight(isNothing), RoundedCornerShape(22.dp))
                    } else Modifier
                )
                .clickable(enabled = !needsPowerActivation && !needsLiveAlertActivation, role = Role.Button) {
                    onDismissTestGuide()
                    if (!hasAccessibilityPermission) {
                        onRequestPowerActivation()
                        return@clickable
                    }
                    if (!hasNotificationAccess) {
                        onRequireNotificationAccess()
                        return@clickable
                    }
                    onStartService()
                    if (isTestingLive) {
                        stateManager.stopAutomatedDemo()
                        stateManager.clearAllTasks()
                    } else {
                        stateManager.startAutomatedDemo()
                        onDemoStarted()
                    }
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isTestingLive) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = testContentColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    isTestingLive && isNothing -> "STOP DEMO"
                    isTestingLive -> "Stop Demo"
                    isNothing -> "PLAY DEMO"
                    else -> "Play Demo"
                },
                color = testContentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
        }

        // Adjust Button
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .then(focusBlurModifier)
                .alpha(dimAlpha)
                .clip(RoundedCornerShape(22.dp))
                .background(FlagshipColors.card(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(22.dp))
                .clickable(enabled = !isAnyHomeFocus, role = Role.Button) { onOpenAdjust() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "Adjust",
                tint = if (isNothing) Color.White else FlagshipColors.accentHighlight(false),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isNothing) "ADJUST" else "Adjust",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
        }
    }
}

@Composable
private fun VisualThemeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    isDotMatrixCard: Boolean,
    isNothingHost: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) FlagshipColors.selectionBorder(isNothingHost) else FlagshipColors.cardBorder(isNothingHost)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(FlagshipColors.card(isNothingHost))
            .border(BorderStroke(if (selected) 1.8.dp else 1.dp, borderColor), RoundedCornerShape(22.dp))
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable(role = Role.RadioButton) { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Visual Pill Preview Well showing that theme's own canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(FlagshipColors.canvas(isDotMatrixCard))
                .border(1.dp, FlagshipColors.cardBorder(isDotMatrixCard), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Mini Dynamic Island Pill Preview
            Row(
                modifier = Modifier
                    .width(108.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(if (isDotMatrixCard) CircleShape else RoundedCornerShape(4.dp))
                        .background(FlagshipColors.accentPrimary(isDotMatrixCard))
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A1D))
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val barColor = if (isDotMatrixCard) Color.White else FlagshipColors.card(false)
                    Box(Modifier.width(2.5.dp).height(7.dp).clip(CircleShape).background(barColor))
                    Box(Modifier.width(2.5.dp).height(12.dp).clip(CircleShape).background(FlagshipColors.accentPrimary(isDotMatrixCard)))
                    Box(Modifier.width(2.5.dp).height(8.dp).clip(CircleShape).background(barColor))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = title,
                    color = FlagshipColors.inkPrimary(isNothingHost),
                    fontSize = if (isDotMatrixCard) 11.5.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isDotMatrixCard) FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = FlagshipColors.inkMuted(isNothingHost),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (selected) FlagshipColors.primaryFill(isNothingHost) else Color.Transparent)
                    .border(
                        1.5.dp,
                        if (selected) FlagshipColors.selectionBorder(isNothingHost) else FlagshipColors.inkPrimary(isNothingHost).copy(alpha = 0.22f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = FlagshipColors.primaryText(isNothingHost),
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}
