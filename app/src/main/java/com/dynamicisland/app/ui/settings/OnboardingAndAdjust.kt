package com.dynamicisland.app.ui.settings

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.CalibrationTask
import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.util.CutoutDetectionHelper

@Composable
private fun PermissionDisclosureDialogShell(
    isNothing: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    privacyText: String,
    onDismiss: () -> Unit,
    onContinue: () -> Unit,
    middleContent: @Composable ColumnScope.() -> Unit
) {
    val successColor = FlagshipColors.successText(isNothing)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = FlagshipColors.card(isNothing),
            border = BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(successColor.copy(alpha = 0.14f))
                        .border(1.dp, successColor.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = successColor,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = subtitle,
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                middleContent()

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(FlagshipColors.innerWell(isNothing))
                        .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = successColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = privacyText,
                        color = FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        lineHeight = 17.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Not now"
                                role = Role.Button
                            },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Not now",
                            color = FlagshipColors.inkPrimary(isNothing),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Continue"
                                role = Role.Button
                            },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FlagshipColors.primaryFill(isNothing),
                            contentColor = FlagshipColors.primaryText(isNothing)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Continue",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionFeatureRow(
    icon: ImageVector,
    lead: String,
    detail: String,
    isNothing: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(FlagshipColors.innerWell(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FlagshipColors.inkPrimary(isNothing),
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(lead)
                }
                withStyle(SpanStyle(color = FlagshipColors.inkMuted(isNothing))) {
                    append(" $detail")
                }
            },
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun AccessibilityPermissionDialog(
    isNothing: Boolean,
    onDismiss: () -> Unit,
    onAllow: () -> Unit
) {
    PermissionDisclosureDialogShell(
        isNothing = isNothing,
        icon = Icons.Outlined.VerifiedUser,
        title = "Enable Dynamic Dot",
        subtitle = "Dynamic Dot uses Accessibility Service so the pill can sit above your status bar and respond to taps.",
        privacyText = "All processing stays on your device. No data is collected or shared.",
        onDismiss = onDismiss,
        onContinue = onAllow
    ) {
        Spacer(modifier = Modifier.height(22.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PermissionFeatureRow(
                icon = Icons.Outlined.Layers,
                lead = "Display the pill",
                detail = "above your status bar across apps",
                isNothing = isNothing
            )
            PermissionFeatureRow(
                icon = Icons.Outlined.VisibilityOff,
                lead = "Auto-hide smoothly",
                detail = "in selected apps, notification shade, and quick settings",
                isNothing = isNothing
            )
            PermissionFeatureRow(
                icon = Icons.Outlined.Lock,
                lead = "Stays private",
                detail = "never reads other apps' screen text or personal content",
                isNothing = isNothing
            )
        }
    }
}

private data class LiveAlertPreviewItem(
    val leftIcon: ImageVector,
    val leftTint: Color,
    val rightText: String?,
    val isMusicEqualizer: Boolean = false
)

@Composable
internal fun LiveAlertPermissionDialog(
    isNothing: Boolean,
    onDismiss: () -> Unit,
    onAllow: () -> Unit
) {
    val previews = remember {
        listOf(
            LiveAlertPreviewItem(Icons.Default.MusicNote, Color(0xFF1DB954), null, isMusicEqualizer = true),
            LiveAlertPreviewItem(Icons.AutoMirrored.Filled.Chat, Color(0xFF25D366), "now"),
            LiveAlertPreviewItem(Icons.Default.DirectionsCar, Color(0xFF38BDF8), "3m"),
            LiveAlertPreviewItem(Icons.Default.Timer, Color(0xFFF59E0B), "04:32")
        )
    }
    var previewIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1400L)
            previewIndex = (previewIndex + 1) % previews.size
        }
    }

    PermissionDisclosureDialogShell(
        isNothing = isNothing,
        icon = Icons.Outlined.NotificationsActive,
        title = "Enable Live Alerts",
        subtitle = "Show your active music, timers, calls, and rides right inside Dynamic Dot.",
        privacyText = "All processing stays on your device. No personal data is collected or shared.",
        onDismiss = onDismiss,
        onContinue = onAllow
    ) {
        Spacer(modifier = Modifier.height(18.dp))

        // Quick animated Dynamic Dot pill preview (split around camera dot) — kept as-is
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(16.dp))
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = previews[previewIndex],
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically { it / 3 }) togetherWith
                        (fadeOut(tween(200)) + slideOutVertically { -it / 3 })
                },
                label = "live_alert_pill_preview"
            ) { item ->
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(item.leftTint.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.leftIcon,
                            contentDescription = null,
                            tint = item.leftTint,
                            modifier = Modifier.size(12.dp)
                        )
                    }

                    // Simulated camera cutout dot
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141416))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                    )

                    if (item.isMusicEqualizer) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(7.dp, 13.dp, 9.dp, 11.dp).forEach { barH ->
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(barH)
                                        .clip(CircleShape)
                                        .background(item.leftTint)
                                )
                            }
                        }
                    } else if (item.rightText != null) {
                        Text(
                            text = item.rightText,
                            color = item.leftTint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PermissionFeatureRow(
                icon = Icons.Outlined.MusicNote,
                lead = "Media & music",
                detail = "live artwork, title, and playback status",
                isNothing = isNothing
            )
            PermissionFeatureRow(
                icon = Icons.Outlined.Timer,
                lead = "Timers & rides",
                detail = "real-time countdowns and arrival ETAs",
                isNothing = isNothing
            )
            PermissionFeatureRow(
                icon = Icons.Outlined.Lock,
                lead = "Stays private",
                detail = "processed locally, never uploaded",
                isNothing = isNothing
            )
        }
    }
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
    val previewScope = rememberCoroutineScope()
    var previewRevertJob by remember { mutableStateOf<Job?>(null) }

    fun postCirclePreview() {
        previewRevertJob?.cancel()
        previewRevertJob = null
        stateManager.postTask(CalibrationTask())
    }

    fun postGeometryPreview(edgePadding: Boolean) {
        previewRevertJob?.cancel()
        previewRevertJob = null
        stateManager.postTask(
            CalibrationTask(
                showEdgePaddingPreview = edgePadding,
                showPillWidthPreview = !edgePadding
            )
        )
    }

    fun scheduleCircleRevert(delayMs: Long = 800L) {
        previewRevertJob?.cancel()
        previewRevertJob = previewScope.launch {
            delay(delayMs)
            stateManager.postTask(CalibrationTask())
        }
    }

    LaunchedEffect(Unit) {
        onStartService()
        stateManager.clearAllTasks()
        stateManager.postTask(CalibrationTask())
    }
    DisposableEffect(Unit) {
        onDispose {
            previewRevertJob?.cancel()
            stateManager.removeTask("calibration_task")
            stateManager.removeTask("secondary_calibration_task")
        }
    }

    BackHandler(enabled = !isOnboarding) {
        onComplete()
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
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        if (!isOnboarding) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(FlagshipColors.card(isNothing))
                        .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape)
                        .semantics {
                            contentDescription = "Back"
                            role = Role.Button
                        }
                        .clickable(role = Role.Button) { onComplete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = FlagshipColors.inkPrimary(isNothing),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Headline
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = "Align with Camera",
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Position the Dynamic Dot around your phone's camera cutout",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Interactive Calibration Grid + Auto-Detect Button
            val latestConfig by rememberUpdatedState(config)
            val density = androidx.compose.ui.platform.LocalDensity.current
            val gridInk = FlagshipColors.inkPrimary(isNothing)
            FlagshipCard(isNothing = isNothing) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(FlagshipColors.innerWell(isNothing))
                            .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dxDp = with(density) { dragAmount.x.toDp().value }
                                    val dyDp = with(density) { dragAmount.y.toDp().value }
                                    val cur = latestConfig
                                    settingsRepo.updateConfig(
                                        cur.copy(
                                            offsetX = (cur.offsetX + dxDp).coerceIn(-120f, 120f),
                                            offsetY = (cur.offsetY + dyDp).coerceIn(0f, 60f),
                                            activePresetName = null
                                        )
                                    )
                                    postCirclePreview()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 14.dp.toPx()
                            var x = step
                            while (x < size.width) {
                                var y = step
                                while (y < size.height) {
                                    drawCircle(
                                        color = gridInk.copy(alpha = 0.14f),
                                        radius = 1.2.dp.toPx(),
                                        center = androidx.compose.ui.geometry.Offset(x, y)
                                    )
                                    y += step
                                }
                                x += step
                            }
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            drawLine(
                                color = gridInk.copy(alpha = 0.12f),
                                start = androidx.compose.ui.geometry.Offset(0f, cy),
                                end = androidx.compose.ui.geometry.Offset(size.width, cy),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = gridInk.copy(alpha = 0.12f),
                                start = androidx.compose.ui.geometry.Offset(cx, 0f),
                                end = androidx.compose.ui.geometry.Offset(cx, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(
                                color = gridInk.copy(alpha = 0.10f),
                                radius = 32.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(cx, cy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())
                            )
                            drawCircle(
                                color = gridInk.copy(alpha = 0.06f),
                                radius = 48.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(cx, cy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())
                            )
                        }

                        // Draggable Target Reticle
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = (config.offsetX * 0.45f).dp,
                                    y = ((config.offsetY - 12f) * 0.45f).dp
                                )
                                .size(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(FlagshipColors.accentPrimary(isNothing).copy(alpha = 0.25f))
                                    .border(2.dp, FlagshipColors.accentPrimary(isNothing), CircleShape)
                            )
                        }
                    }

                    Text(
                        text = "Drag circle over camera • X ${config.offsetX.toInt()} dp · Y ${config.offsetY.toInt()} dp",
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = {
                            val fit = CutoutDetectionHelper.detectFromView(view)
                            val snapped = CutoutDetectionHelper.applyFitToConfig(config, fit)
                            settingsRepo.updateConfig(
                                snapped.copy(activePresetName = null)
                            )
                            postCirclePreview()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FlagshipColors.accentPrimary(isNothing),
                            contentColor = FlagshipColors.accentOnPrimary(isNothing)
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        modifier = Modifier.height(44.dp).fillMaxWidth(0.72f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Auto-Detect Cutout",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNothing) "AUTO-DETECT CUTOUT" else "Auto-Detect Cutout",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                        )
                    }
                }
            }

            // Secondary Surface Card with Manual Sliders (X, Y, Width, Height, Edge Padding)
            FlagshipCard(isNothing = isNothing) {
                Text(
                    text = "Dot Position & Size",
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )

                FlagshipDivider(isNothing, compact = true)

                FlagshipCapsuleSlider(
                    label = "Horizontal (X)",
                    value = config.offsetX,
                    valueRange = -120f..120f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChange = { newX ->
                        settingsRepo.updateConfig(config.copy(offsetX = newX, activePresetName = null))
                        postCirclePreview()
                    }
                )

                FlagshipDivider(isNothing, compact = true)

                FlagshipCapsuleSlider(
                    label = "Vertical (Y)",
                    value = config.offsetY,
                    valueRange = 0f..60f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChange = { newY ->
                        settingsRepo.updateConfig(config.copy(offsetY = newY, activePresetName = null))
                        postCirclePreview()
                    }
                )

                FlagshipDivider(isNothing, compact = true)

                FlagshipCapsuleSlider(
                    label = "Width",
                    value = config.pillWidth,
                    valueRange = 28f..180f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChangeFinished = { scheduleCircleRevert() },
                    onValueChange = { newW ->
                        val clampedRadius = (minOf(newW, config.pillHeight) / 2f).coerceAtMost(26f)
                        settingsRepo.updateConfig(
                            config.copy(pillWidth = newW, pillRadius = clampedRadius, activePresetName = null)
                        )
                        postGeometryPreview(edgePadding = false)
                    }
                )

                FlagshipDivider(isNothing, compact = true)

                FlagshipCapsuleSlider(
                    label = "Height",
                    value = config.pillHeight,
                    valueRange = 20f..54f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChangeFinished = { scheduleCircleRevert() },
                    onValueChange = { newH ->
                        val clampedRadius = (minOf(config.pillWidth, newH) / 2f).coerceAtMost(26f)
                        settingsRepo.updateConfig(
                            config.copy(pillHeight = newH, pillRadius = clampedRadius, activePresetName = null)
                        )
                        postGeometryPreview(edgePadding = false)
                    }
                )

                FlagshipDivider(isNothing, compact = true)

                FlagshipCapsuleSlider(
                    label = "Edge Padding",
                    value = config.pillEdgePadding,
                    valueRange = 2f..18f,
                    unit = "dp",
                    isNothing = isNothing,
                    onValueChangeFinished = { scheduleCircleRevert() },
                    onValueChange = { newPad ->
                        settingsRepo.updateConfig(
                            config.copy(pillEdgePadding = newPad, activePresetName = null)
                        )
                        postGeometryPreview(edgePadding = true)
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
            val isPillWidthPreview = calTask.showPillWidthPreview
            val isCirclePreview = !isEdgePreview && !isPillWidthPreview
            val circleSize = minOf(config.pillWidth, config.pillHeight)
            val previewWidth = when {
                isEdgePreview -> maxOf(config.pillWidth, config.cutoutGap + 56f + config.pillEdgePadding * 2f)
                isPillWidthPreview -> config.pillWidth
                else -> circleSize
            }
            val previewHeight = if (isCirclePreview) circleSize else config.pillHeight
            val previewShape = if (isCirclePreview) {
                CircleShape
            } else {
                RoundedCornerShape((minOf(previewWidth, previewHeight) / 2f).dp)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = config.offsetX.dp, y = config.offsetY.dp)
                    .size(width = previewWidth.dp, height = previewHeight.dp)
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
                                .background(FlagshipColors.NothingRed.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = FlagshipColors.NothingRed,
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
