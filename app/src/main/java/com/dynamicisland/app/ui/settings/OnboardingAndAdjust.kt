package com.dynamicisland.app.ui.settings

import android.view.View
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.CalibrationTask
import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.util.CutoutDetectionHelper

@Composable
internal fun AccessibilityPermissionDialog(
    isNothing: Boolean,
    onDismiss: () -> Unit,
    onAllow: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlagshipColors.card(isNothing),
        shape = RoundedCornerShape(28.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AccessibilityNew,
                    contentDescription = null,
                    tint = FlagshipColors.accentHighlight(isNothing),
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        title = {
            Text(
                text = if (isNothing) "ACCESSIBILITY PERMISSION" else "Accessibility Permission",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Dynamic Dot needs Accessibility Service to display the pill above your status bar and respond to taps and swipes across all apps.",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(FlagshipColors.canvas(isNothing))
                        .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = FlagshipColors.accentHighlight(isNothing),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "We do not collect any data or read your screen content, messages, or passwords.",
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAllow,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Allow"
                    role = Role.Button
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlagshipColors.primaryFill(isNothing),
                    contentColor = FlagshipColors.primaryText(isNothing)
                )
            ) {
                Text(
                    text = "Allow",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Close"
                    role = Role.Button
                }
            ) {
                Text(
                    text = "Close",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
internal fun SizeAndPositionScreen(
    view: View,
    config: CutoutConfig,
    isNothing: Boolean,
    isOnboarding: Boolean,
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager,
    onStartService: () -> Unit,
    onComplete: () -> Unit
) {
    val primaryTask by stateManager.primaryTask.collectAsState()
    val isOverlayServiceRunning by com.dynamicisland.app.service.IslandAccessibilityService.isRunningFlow.collectAsState()

    LaunchedEffect(Unit) {
        onStartService()
        stateManager.clearAllTasks()
        stateManager.postTask(CalibrationTask())
    }
    DisposableEffect(Unit) {
        onDispose {
            stateManager.removeTask("calibration_task")
            stateManager.removeTask("secondary_calibration_task")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlagshipColors.canvas(isNothing))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // Leave clear space at top for the live red overlay pill behind the camera cutout
        Spacer(modifier = Modifier.height(34.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Alignment Status Pill Badge
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(FlagshipColors.card(isNothing))
                    .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(FlagshipColors.accentPrimary(isNothing))
                )
                Text(
                    text = "Align Pill with Camera",
                    color = FlagshipColors.accentHighlight(isNothing),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
            }

            // Headline & Instructions
            Text(
                text = "Place the red pill behind your camera",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            // Animated Demo showing the red circle sliding into alignment behind the black camera punch-hole
            CutoutAlignmentAnimation(isNothing = isNothing)

            // Secondary Surface Card with 4 Sliders (X, Y, Width, Height) + Auto-Detect
            FlagshipCard(isNothing = isNothing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pill Position & Size",
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(FlagshipColors.canvas(isNothing))
                            .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape)
                            .clickable {
                                val fit = CutoutDetectionHelper.detectFromView(view)
                                val snapped = CutoutDetectionHelper.applyFitToConfig(config, fit)
                                settingsRepo.updateConfig(
                                    snapped.copy(activePresetName = null)
                                )
                                stateManager.postTask(CalibrationTask())
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Auto-Detect",
                            tint = FlagshipColors.accentHighlight(isNothing),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Auto-Detect",
                            color = FlagshipColors.inkPrimary(isNothing),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                FlagshipDivider(isNothing)

                FlagshipCapsuleSlider(
                    label = "Horizontal (X)",
                    value = config.offsetX,
                    valueRange = -120f..120f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChange = { newX ->
                        settingsRepo.updateConfig(config.copy(offsetX = newX, activePresetName = null))
                        stateManager.postTask(CalibrationTask())
                    }
                )

                FlagshipDivider(isNothing)

                FlagshipCapsuleSlider(
                    label = "Vertical (Y)",
                    value = config.offsetY,
                    valueRange = 0f..60f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChange = { newY ->
                        settingsRepo.updateConfig(config.copy(offsetY = newY, activePresetName = null))
                        stateManager.postTask(CalibrationTask())
                    }
                )

                FlagshipDivider(isNothing)

                FlagshipCapsuleSlider(
                    label = "Width",
                    value = config.pillWidth,
                    valueRange = 28f..180f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChange = { newW ->
                        val clampedRadius = (minOf(newW, config.pillHeight) / 2f).coerceAtMost(26f)
                        settingsRepo.updateConfig(
                            config.copy(pillWidth = newW, pillRadius = clampedRadius, activePresetName = null)
                        )
                        stateManager.postTask(CalibrationTask())
                    }
                )

                FlagshipDivider(isNothing)

                FlagshipCapsuleSlider(
                    label = "Height",
                    value = config.pillHeight,
                    valueRange = 20f..54f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChange = { newH ->
                        val clampedRadius = (minOf(config.pillWidth, newH) / 2f).coerceAtMost(26f)
                        settingsRepo.updateConfig(
                            config.copy(pillHeight = newH, pillRadius = clampedRadius, activePresetName = null)
                        )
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
                    onValueChange = { newPad ->
                        settingsRepo.updateConfig(
                            config.copy(pillEdgePadding = newPad, activePresetName = null)
                        )
                        stateManager.postTask(CalibrationTask(showEdgePaddingPreview = true))
                    }
                )
            }
        }

        // Primary 15% Accent CTA (#D71921)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 16.dp)
        ) {
            Button(
                onClick = onComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .shadow(10.dp, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlagshipColors.primaryFill(isNothing),
                    contentColor = FlagshipColors.primaryText(isNothing)
                )
            ) {
                Text(
                    text = if (isOnboarding) "Confirm Center & Continue" else "Confirm & Save",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        }

        // In-app cutout alignment preview when Accessibility overlay is not yet active (e.g. onboarding).
        val calTask = primaryTask as? CalibrationTask
        if (!isOverlayServiceRunning && calTask != null) {
            val isEdgePreview = calTask.showEdgePaddingPreview
            val previewWidth = if (isEdgePreview) {
                maxOf(config.pillWidth, config.cutoutGap + 56f + config.pillEdgePadding * 2f)
            } else {
                config.pillWidth
            }
            val previewShape = RoundedCornerShape(
                if (isEdgePreview) config.pillRadius.dp
                else (minOf(config.pillWidth, config.pillHeight) / 2f).dp
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = config.offsetX.dp, y = config.offsetY.dp)
                    .size(width = previewWidth.dp, height = config.pillHeight.dp)
                    .clip(previewShape)
                    .background(if (isEdgePreview) Color.Black else Color(0xFFEF4444))
                    .then(
                        if (isEdgePreview) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), previewShape)
                        } else {
                            Modifier
                                .border(4.dp, Color(0xFFEF4444).copy(alpha = 0.35f), previewShape)
                                .border(1.dp, Color.White.copy(alpha = 0.85f), previewShape)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isEdgePreview) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = config.pillEdgePadding.coerceIn(2f, 20f).dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD71920).copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = Color(0xFFD71920),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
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

@Composable
private fun CutoutAlignmentAnimation(isNothing: Boolean) {
    val transition = rememberInfiniteTransition(label = "cutout_align_demo")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                0f at 0 using FastOutSlowInEasing
                1f at 1200 using FastOutSlowInEasing
                1f at 2200
                0f at 2600
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "circle_align_progress"
    )
    val haloScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )

    // Red circle glides from offset (-26dp, 12dp) into (0dp, 0dp) concentric behind black camera dot
    val redOffsetX = (-26f * (1f - progress)).dp
    val redOffsetY = (12f * (1f - progress)).dp
    val isSnapped = progress > 0.9f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(FlagshipColors.card(isNothing))
            .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(20.dp))
            .padding(vertical = 12.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Subtle crosshair guide lines
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(1.dp)
                    .background(FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.12f))
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(44.dp)
                    .background(FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.12f))
            )

            // Moving Red Circle Marker
            Box(
                modifier = Modifier
                    .offset(x = redOffsetX, y = redOffsetY)
                    .scale(if (isSnapped) haloScale else 1f)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.85f))
                    .border(
                        width = 3.dp,
                        color = if (isSnapped) FlagshipColors.accentHighlight(isNothing).copy(alpha = 0.55f) else FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.28f),
                        shape = CircleShape
                    )
            )

            // Fixed Physical Camera Punch-Hole
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isSnapped) "Centered behind camera cutout" else "Center the red marker around the camera",
            color = if (isSnapped) FlagshipColors.accentHighlight(isNothing) else FlagshipColors.inkMuted(isNothing),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
            textAlign = TextAlign.Center
        )
    }
}
