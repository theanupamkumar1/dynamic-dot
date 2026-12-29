package com.dynamicisland.app.ui.island

import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.math.abs
import kotlin.math.roundToInt
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.AmbientTask
import com.dynamicisland.app.model.BluetoothAlert
import com.dynamicisland.app.model.CalibrationTask
import com.dynamicisland.app.model.CallTask
import com.dynamicisland.app.model.ChargingAlert
import com.dynamicisland.app.model.DeliveryRideTask
import com.dynamicisland.app.model.DndAlert
import com.dynamicisland.app.model.EarbudsTask
import com.dynamicisland.app.model.FaceUnlockAlert
import com.dynamicisland.app.model.FlashlightAlert
import com.dynamicisland.app.model.FlightModeAlert
import com.dynamicisland.app.model.HotspotTask
import com.dynamicisland.app.model.IslandMode
import com.dynamicisland.app.model.IslandTask
import com.dynamicisland.app.model.MediaTask
import com.dynamicisland.app.model.NavigationTask
import com.dynamicisland.app.model.NotificationTask
import com.dynamicisland.app.model.ProgressTask
import com.dynamicisland.app.model.RingerAlert
import com.dynamicisland.app.model.ScreenshotAlert
import com.dynamicisland.app.model.TimerTask
import com.dynamicisland.app.model.VoiceRecordingTask
import com.dynamicisland.app.model.WifiAlert
import com.dynamicisland.app.model.IslandTheme
import com.dynamicisland.app.util.NotificationFilterHelper
import kotlin.math.abs

@Composable
fun DynamicIslandOverlay(
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager,
    modifier: Modifier = Modifier
) {
    val config by settingsRepo.configFlow.collectAsState()
    val isServiceActive by settingsRepo.isServiceActiveFlow.collectAsState()
    val mode by stateManager.islandMode.collectAsState()
    val primaryTask by stateManager.primaryTask.collectAsState()
    val secondaryTask by stateManager.secondaryTask.collectAsState()
    val tertiaryTask by stateManager.tertiaryTask.collectAsState()
    val taskCount by stateManager.taskCount.collectAsState()

    val view = LocalView.current
    val context = LocalContext.current
    val isForegroundMatching by stateManager.isForegroundAppMatching.collectAsState()
    val foregroundPkg by stateManager.foregroundPackage.collectAsState()
    val isNotificationPanelOpen by stateManager.isNotificationPanelOpen.collectAsState()
    val isKeyboardActive by stateManager.isKeyboardInputActive.collectAsState()
    val isAutoExpanded by stateManager.isAutoExpanded.collectAsState()
    val isSwipeHidden by stateManager.isSwipeHidden.collectAsState()

    val localConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = localConfig.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val displayRotation = remember(localConfig) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                context.display?.rotation ?: android.view.Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(android.content.Context.WINDOW_SERVICE) as? android.view.WindowManager)
                    ?.defaultDisplay?.rotation ?: android.view.Surface.ROTATION_0
            }
        } catch (_: Exception) {
            android.view.Surface.ROTATION_0
        }
    }
    val isLandscapeCameraMode = isLandscape && config.landscapePosition == "camera"
    val hiddenInLandscape = config.landscapePosition == "hide" && isLandscape

    var lastAlertHapticKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(primaryTask?.id, primaryTask?.timestamp, config.enableAlertHaptics) {
        val task = primaryTask
        if (task == null || task is AmbientTask || task is CalibrationTask) {
            lastAlertHapticKey = null
            return@LaunchedEffect
        }
        val key = when (task) {
            is MediaTask -> "media:${task.id}"
            is TimerTask -> "timer:${task.id}"
            is ProgressTask -> "progress:${task.id}"
            is FlashlightAlert -> "flashlight:${task.id}"
            is VoiceRecordingTask,
            is CallTask,
            is HotspotTask,
            is NavigationTask -> task.id
            else -> "${task.id}:${task.timestamp}"
        }
        if (key != lastAlertHapticKey) {
            lastAlertHapticKey = key
            if (isServiceActive && config.vibrationIntensity > 0 && config.enableAlertHaptics && !hiddenInLandscape) {
                triggerSubtleAlertHaptic(context, config.vibrationIntensity)
            }
        }
    }

    val shouldBeVisible = isServiceActive &&
        !isSwipeHidden &&
        mode != IslandMode.HIDDEN &&
        primaryTask != null &&
        !(config.hideInForeground && isForegroundMatching) &&
        !(config.hideInNotificationPanel && isNotificationPanelOpen) &&
        !hiddenInLandscape

    var renderedTask by remember { mutableStateOf<IslandTask?>(null) }
    var renderedSecondaryTask by remember { mutableStateOf<IslandTask?>(null) }
    var renderedTertiaryTask by remember { mutableStateOf<IslandTask?>(null) }
    var renderedMode by remember { mutableStateOf(IslandMode.HIDDEN) }
    var isRenderable by remember { mutableStateOf(false) }
    val openW = remember { Animatable(0f) } // 0 = centre dot, 1 = full width (overshoots past 1)
    val openH = remember { Animatable(0f) }
    // 0 = auto collapse into center dot; -1 = user swiped left; 1 = user swiped right; 2 = user swiped up
    var closeMotionKind by remember { mutableIntStateOf(0) }
    val exitOffsetX = remember { Animatable(0f) }
    val exitOffsetY = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    if (shouldBeVisible) {
        SideEffect {
            renderedTask = primaryTask
            renderedSecondaryTask = secondaryTask
            renderedTertiaryTask = tertiaryTask
            renderedMode = mode
        }
    }

    LaunchedEffect(shouldBeVisible) {
        if (shouldBeVisible) {
            closeMotionKind = 0
            exitOffsetX.snapTo(0f)
            exitOffsetY.snapTo(0f)
            exitAlpha.snapTo(1f)
            renderedTask = primaryTask
            renderedSecondaryTask = secondaryTask
            renderedTertiaryTask = tertiaryTask
            renderedMode = mode
            if (!isRenderable) {
                openW.snapTo(0f)
                openH.snapTo(0f)
                isRenderable = true
                withFrameNanos { } // draw the dot first
            }
            if (primaryTask is CalibrationTask) {
                openW.snapTo(1f)
                openH.snapTo(1f)
            } else if (!ValueAnimator.areAnimatorsEnabled()) {
                // Honor system "Remove animations" accessibility setting
                openW.snapTo(1f)
                openH.snapTo(1f)
            } else if (config.animationStyle == "expand") {
                launch { openH.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
                openW.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            } else {
                // Exact damped-spring curves from Motion.dc.html (~16.3% width overshoot, ~23% out-of-phase height wobble)
                launch { openH.animateTo(1f, tween(durationMillis = 720, easing = MotionOpenHeightEasing)) }
                openW.animateTo(1f, tween(durationMillis = 720, easing = MotionOpenWidthEasing))
            }
        } else if (isRenderable) {
            if (!ValueAnimator.areAnimatorsEnabled()) {
                openW.snapTo(0f)
                openH.snapTo(0f)
            } else when (closeMotionKind) {
                -1, 1 -> {
                    val targetX = if (closeMotionKind < 0) -260f else 260f
                    launch { exitAlpha.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                    exitOffsetX.animateTo(targetX, tween(220, easing = FastOutSlowInEasing))
                }
                2 -> {
                    launch { exitAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing)) }
                    exitOffsetY.animateTo(-90f, tween(200, easing = FastOutSlowInEasing))
                }
                else -> {
                    // Exact reverse curves from Motion.dc.html (stretches slightly before snapping inward to center dot)
                    launch { openH.animateTo(0f, tween(durationMillis = 680, easing = MotionCloseHeightEasing)) }
                    openW.animateTo(0f, tween(durationMillis = 680, easing = MotionCloseWidthEasing))
                }
            }
            closeMotionKind = 0
            exitOffsetX.snapTo(0f)
            exitOffsetY.snapTo(0f)
            exitAlpha.snapTo(1f)
            isRenderable = false
            renderedTask = null
            renderedSecondaryTask = null
            renderedTertiaryTask = null
            renderedMode = IslandMode.HIDDEN
        }
    }

    val activeTask = renderedTask
    if (!isRenderable || activeTask == null || renderedMode == IslandMode.HIDDEN) {
        if (isSwipeHidden && isServiceActive && primaryTask != null && !hiddenInLandscape && mode != IslandMode.HIDDEN) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = config.offsetX.dp, y = config.offsetY.dp)
                        .size(width = maxOf(config.pillWidth, 96f).dp, height = config.pillHeight.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startX = down.position.x
                                val startY = down.position.y
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    val diffX = change.position.x - startX
                                    val diffY = change.position.y - startY
                                    if (diffX < -22f && abs(diffX) > abs(diffY)) {
                                        change.consume()
                                        if (config.enableHaptics) {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        }
                                        stateManager.setSwipeHidden(false)
                                        break
                                    }
                                    if (!change.pressed) break
                                }
                            }
                        }
                )
            }
        }
        return
    }

    val isCalibrating = activeTask is CalibrationTask
    val isEdgePaddingPreview = (activeTask as? CalibrationTask)?.showEdgePaddingPreview == true
    val isPillWidthPreview = (activeTask as? CalibrationTask)?.showPillWidthPreview == true
    val isCircleCalibrating = isCalibrating && !isEdgePaddingPreview && !isPillWidthPreview
    val isRedCalibrationMarker = isCircleCalibrating || isPillWidthPreview
    val calibrationCircleSizeDp = minOf(config.pillWidth, config.pillHeight)
    val effectiveMode = renderedMode
    val isRenderedExpanded = effectiveMode == IslandMode.EXPANDED

    val currentTaskSnapshot = activeTask
    val faceUnlockTask = currentTaskSnapshot as? FaceUnlockAlert

    // Face Unlock choreographed micro-compression bounce, unlock halo burst, and error shake
    var faceMicroCompress by remember { mutableStateOf(false) }
    val faceHaloAlpha = remember { Animatable(0f) }
    val faceShakeOffsetDp = remember { Animatable(0f) }
    LaunchedEffect(faceUnlockTask?.isUnlocking, faceUnlockTask?.isError, faceUnlockTask?.timestamp) {
        if (faceUnlockTask == null) {
            faceMicroCompress = false
            faceHaloAlpha.snapTo(0f)
            faceShakeOffsetDp.snapTo(0f)
            return@LaunchedEffect
        }
        if (faceUnlockTask.isError) {
            faceMicroCompress = false
            faceHaloAlpha.snapTo(0f)
            faceShakeOffsetDp.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 340
                    0f at 0
                    -7f at 48
                    7f at 96
                    -5f at 144
                    5f at 192
                    -3f at 240
                    3f at 288
                    0f at 340
                }
            )
        } else if (!faceUnlockTask.isUnlocking) {
            faceShakeOffsetDp.snapTo(0f)
            faceMicroCompress = true
            delay(65L)
            faceMicroCompress = false
            faceHaloAlpha.snapTo(0.85f)
            faceHaloAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
        } else {
            faceMicroCompress = false
            faceHaloAlpha.snapTo(0f)
            faceShakeOffsetDp.snapTo(0f)
        }
    }
    val pillScale by animateFloatAsState(
        targetValue = if (faceMicroCompress) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "face_micro_compress"
    )

    val isNothingTheme = config.theme == IslandTheme.NOTHING
    val screenWidthDp = LocalView.current.resources.displayMetrics.let { dm ->
        (dm.widthPixels / dm.density).coerceAtLeast(280f)
    }
    val horizontalMarginDp = if (screenWidthDp < 350f) 20f else 28f
    val responsiveExpandedWidth = minOf(
        config.expandedWidth,
        (screenWidthDp - horizontalMarginDp).coerceAtLeast(260f)
    )
    val notificationCardSize = if (currentTaskSnapshot is NotificationTask) {
        NotificationFilterHelper.computeNotificationCardSizeDp(
            title = currentTaskSnapshot.title,
            appName = currentTaskSnapshot.appName,
            message = currentTaskSnapshot.message,
            actionCount = currentTaskSnapshot.actions.size,
            hasInlineReply = config.enableInlineReply && currentTaskSnapshot.replyActionIntent != null,
            hasBigPicture = config.showNotificationImages && currentTaskSnapshot.bigPicture != null,
            maxNotificationLines = config.maxNotificationLines,
            maxExpandedWidthDp = responsiveExpandedWidth,
            isKeyboardActive = isKeyboardActive
        )
    } else null

    val expandedTargetWidth = (notificationCardSize?.widthDp ?: responsiveExpandedWidth).coerceAtMost(responsiveExpandedWidth).dp
    val expandedTargetHeight = when {
        notificationCardSize != null -> notificationCardSize.heightDp.dp
        currentTaskSnapshot is NavigationTask ->
            if (isNothingTheme) 142.dp
            else if (currentTaskSnapshot.progressPercent != null) 142.dp
            else 128.dp
        currentTaskSnapshot is DeliveryRideTask -> if (isNothingTheme) {
            val hasBottom = currentTaskSnapshot.otpOrCodeText.isNotBlank() ||
                (currentTaskSnapshot.kind == com.dynamicisland.app.model.DeliveryRideKind.CAB_RIDE && currentTaskSnapshot.actionTitle.isNotBlank())
            if (hasBottom) 156.dp else 130.dp
        } else {
            maxOf(config.expandedHeight, 166f).dp
        }
        currentTaskSnapshot is CallTask && currentTaskSnapshot.isIncoming -> 106.dp
        currentTaskSnapshot is CallTask && !currentTaskSnapshot.isIncoming ->
            if (isNothingTheme) 144.dp else 152.dp
        currentTaskSnapshot is VoiceRecordingTask -> 116.dp
        currentTaskSnapshot is TimerTask -> if (isNothingTheme) 136.dp else 106.dp
        currentTaskSnapshot is ChargingAlert -> if (isNothingTheme) 112.dp else 104.dp
        currentTaskSnapshot is ProgressTask -> 112.dp
        currentTaskSnapshot is FlashlightAlert ->
            if (currentTaskSnapshot.isEnabled && currentTaskSnapshot.maxStrengthLevel > 1) {
                if (isNothingTheme) 152.dp else 146.dp
            } else {
                if (isNothingTheme) 110.dp else 106.dp
            }
        currentTaskSnapshot is EarbudsTask ||
            currentTaskSnapshot is HotspotTask ||
            currentTaskSnapshot is RingerAlert ||
            currentTaskSnapshot is FaceUnlockAlert ||
            currentTaskSnapshot is BluetoothAlert ||
            currentTaskSnapshot is WifiAlert ||
            currentTaskSnapshot is DndAlert ||
            currentTaskSnapshot is FlightModeAlert ||
            currentTaskSnapshot is ScreenshotAlert -> if (isNothingTheme) 110.dp else 106.dp
        else -> config.expandedHeight.dp
    }

    val textMeasurer = rememberTextMeasurer()
    val measureDensity = LocalDensity.current
    val maxCompactWidth = (screenWidthDp - 16f).coerceAtLeast(config.pillWidth)
    val compactTargetWidth = when {
        isCircleCalibrating -> calibrationCircleSizeDp.dp
        isPillWidthPreview -> config.pillWidth.dp
        isEdgePaddingPreview -> maxOf(config.pillWidth, config.cutoutGap + 56f + config.pillEdgePadding * 2f).coerceAtMost(maxCompactWidth).dp
        effectiveMode == IslandMode.AMBIENT -> (config.cutoutGap + 16f).dp
        else -> maxOf(
            config.pillWidth,
            config.cutoutGap + compactWingExtraWidth(
                task = currentTaskSnapshot,
                isNothingTheme = isNothingTheme,
                edgePaddingDp = config.pillEdgePadding,
                textMeasurer = textMeasurer,
                density = measureDensity
            )
        ).coerceAtMost(maxCompactWidth).dp
    }
    val compactTargetHeight = if (isCircleCalibrating) calibrationCircleSizeDp.dp else config.pillHeight.dp

    // Full settled dimensions for active mode & task:
    val fullTargetWidth = if (effectiveMode == IslandMode.EXPANDED) expandedTargetWidth else compactTargetWidth
    val fullTargetHeight = if (effectiveMode == IslandMode.EXPANDED) expandedTargetHeight else compactTargetHeight

    val isExpandStyle = config.animationStyle == "expand"
    val fullTargetRadius = when {
        isCircleCalibrating -> (calibrationCircleSizeDp / 2f).dp
        isPillWidthPreview -> (minOf(config.pillWidth, config.pillHeight) / 2f).dp
        effectiveMode == IslandMode.EXPANDED && currentTaskSnapshot is CallTask && currentTaskSnapshot.isIncoming -> 44.dp
        effectiveMode == IslandMode.EXPANDED && currentTaskSnapshot is EarbudsTask -> 40.dp
        effectiveMode == IslandMode.EXPANDED -> 38.dp
        else -> config.pillRadius.dp
    }

    // Settled dimensions for active mode/task transitions (e.g. Compact <-> Expanded) while already open:
    val startSize = minOf(config.pillHeight, 22f).coerceAtLeast(18f).dp
    val widthMorphSpec: FiniteAnimationSpec<androidx.compose.ui.unit.Dp> = when {
        isCalibrating -> snap()
        isExpandStyle && isRenderedExpanded -> spring(dampingRatio = 0.55f, stiffness = 196f)
        isExpandStyle -> spring(dampingRatio = 0.80f, stiffness = 256f)
        isRenderedExpanded -> spring(dampingRatio = 0.40f, stiffness = 240f)
        else -> spring(dampingRatio = 0.44f, stiffness = 260f)
    }
    val heightMorphSpec: FiniteAnimationSpec<androidx.compose.ui.unit.Dp> = when {
        isCalibrating -> snap()
        isExpandStyle && isRenderedExpanded -> spring(dampingRatio = 0.50f, stiffness = 225f)
        isExpandStyle -> spring(dampingRatio = 0.80f, stiffness = 256f)
        isRenderedExpanded -> spring(dampingRatio = 0.38f, stiffness = 230f)
        else -> spring(dampingRatio = 0.44f, stiffness = 260f)
    }

    val settledWidth by animateDpAsState(targetValue = fullTargetWidth, animationSpec = widthMorphSpec, label = "island_w")
    val settledHeight by animateDpAsState(targetValue = fullTargetHeight, animationSpec = heightMorphSpec, label = "island_h")
    val animatedRadius by animateDpAsState(targetValue = fullTargetRadius, animationSpec = heightMorphSpec, label = "island_r")

    val density = LocalDensity.current
    val startPx = with(density) { startSize.toPx() }
    val fullWpx = with(density) { settledWidth.toPx() }
    val fullHpx = with(density) { settledHeight.toPx() }
    val maxExpandedWpx = with(density) { (screenWidthDp - 8f).dp.toPx() }
    val currentWpx = (startPx + (fullWpx - startPx) * openW.value).coerceIn(1f, maxExpandedWpx)
    val currentHpx = (startPx + (fullHpx - startPx) * openH.value).coerceAtLeast(1f)
    val currentPillWidthDp = with(density) { currentWpx.toDp() }
    val currentPillHeightDp = with(density) { currentHpx.toDp() }

    val compactOffsetXFraction by animateFloatAsState(
        targetValue = if (isRenderedExpanded || isLandscape) 0f else config.offsetX,
        animationSpec = if (isCalibrating) snap() else tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "island_offset_x"
    )

    val pillAlpha = if (isCalibrating) 1f else (openW.value / 0.12f).coerceIn(0f, 1f)
    val contentFade = if (isCalibrating) 1f else ((openW.value - 0.55f) / 0.35f).coerceIn(0f, 1f)
    val bubbleProgress = ((openW.value - 0.55f) / 0.45f).coerceIn(0f, 1f)

    val isExpanded = isRenderedExpanded

    // Gesture handling:
    // Collapsed:
    //   - Drag down / Long press: Expand
    //   - Drag left (taskCount > 1): Switch to next activity (Honor / Apple multitasking)
    //   - Drag right (taskCount > 1): Switch to previous activity
    //   - Tap: Expand or open app
    // Expanded:
    //   - Drag up: Collapse
    //   - Drag left: Remove from island AND stop that task/activity
    // Gesture handling:
    // Collapsed (Single, Split, Tripple, Ambient):
    //   - Tap: Expand island immediately!
    //   - Drag down: Expand island
    //   - Horizontal swipe (taskCount > 1): Switch to next/previous activity
    // Expanded:
    //   - Drag up: Collapse
    //   - Drag left: Remove from island AND stop that task/activity
    val currentPrimaryTask by rememberUpdatedState(primaryTask)
    val currentConfig by rememberUpdatedState(config)
    val currentTaskCount by rememberUpdatedState(taskCount)
    val densityPx = LocalDensity.current.density

    var calStartRawX by remember { mutableFloatStateOf(0f) }
    var calStartRawY by remember { mutableFloatStateOf(0f) }
    var calInitOffsetX by remember { mutableFloatStateOf(0f) }
    var calInitOffsetY by remember { mutableFloatStateOf(0f) }
    var calInitWidth by remember { mutableFloatStateOf(108f) }
    var calInitHeight by remember { mutableFloatStateOf(34f) }
    var calInitSpan by remember { mutableFloatStateOf(0f) }

    @OptIn(ExperimentalComposeUiApi::class)
    val calibrationGestureModifier = Modifier.pointerInteropFilter { event ->
        val liveConfig = currentConfig
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                calStartRawX = event.rawX
                calStartRawY = event.rawY
                calInitOffsetX = liveConfig.offsetX
                calInitOffsetY = liveConfig.offsetY
                calInitSpan = 0f
                true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    val dx = event.getX(0) - event.getX(1)
                    val dy = event.getY(0) - event.getY(1)
                    calInitSpan = kotlin.math.hypot(dx, dy)
                    calInitWidth = liveConfig.pillWidth
                    calInitHeight = liveConfig.pillHeight
                }
                true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2 && calInitSpan > 10f) {
                    val dx = event.getX(0) - event.getX(1)
                    val dy = event.getY(0) - event.getY(1)
                    val span = kotlin.math.hypot(dx, dy)
                    val scale = (span / calInitSpan).coerceIn(0.6f, 1.6f)
                    val nextW = (calInitWidth * scale).coerceIn(84f, 220f)
                    val nextH = (calInitHeight * scale).coerceIn(26f, 50f)
                    settingsRepo.updateConfig(
                        liveConfig.copy(
                            pillWidth = nextW,
                            pillHeight = nextH,
                            position = com.dynamicisland.app.model.CutoutPosition.CUSTOM,
                            activePresetName = null
                        )
                    )
                } else {
                    val dxDp = (event.rawX - calStartRawX) / densityPx
                    val dyDp = (event.rawY - calStartRawY) / densityPx
                    val nextX = (calInitOffsetX + dxDp).coerceIn(-180f, 180f)
                    val nextY = (calInitOffsetY + dyDp).coerceIn(0f, 60f)
                    settingsRepo.updateConfig(
                        liveConfig.copy(
                            offsetX = nextX,
                            offsetY = nextY,
                            position = com.dynamicisland.app.model.CutoutPosition.CUSTOM,
                            activePresetName = null
                        )
                    )
                }
                true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                calInitSpan = 0f
                true
            }
            else -> true
        }
    }

    fun isTransientOrNotification(task: IslandTask?): Boolean {
        return task is NotificationTask ||
            task is ChargingAlert ||
            task is RingerAlert ||
            task is BluetoothAlert ||
            task is DndAlert ||
            task is FlightModeAlert ||
            task is ScreenshotAlert ||
            task is FaceUnlockAlert
    }

    val gestureScope = rememberCoroutineScope()
    val collapsedGestureModifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startX = down.position.x
            val startY = down.position.y
            var isActionTaken = false
            val longPressJob = gestureScope.launch {
                delay(450L)
                if (!isActionTaken) {
                    isActionTaken = true
                    val liveTask = currentPrimaryTask
                    val liveConfig = currentConfig
                    if (liveConfig.enableHaptics || liveConfig.vibrationIntensity > 0) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        triggerSubtleAlertHaptic(context, maxOf(liveConfig.vibrationIntensity, 1))
                    }
                    when (liveConfig.longPressAction) {
                        0 -> stateManager.onIslandTapped()
                        1 -> stateManager.expandIsland(autoCollapseSeconds = if (liveConfig.expandedTimeoutSeconds > 0) liveConfig.expandedTimeoutSeconds else null)
                        2 -> liveTask?.takeIf { it !is AmbientTask }?.let { stateManager.dismissTaskByUser(it.id) }
                    }
                }
            }

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    val currentX = change.position.x
                    val currentY = change.position.y
                    val diffX = currentX - startX
                    val diffY = currentY - startY
                    val liveTask = currentPrimaryTask
                    val liveConfig = currentConfig
                    val liveCount = currentTaskCount

                    if (abs(diffX) > 15f || abs(diffY) > 15f) {
                        longPressJob.cancel()
                    }

                    if (isActionTaken) {
                        if (!change.pressed) break
                        continue
                    }

                    // Downward drag to expand
                    if (diffY > 20f && diffY > abs(diffX)) {
                        isActionTaken = true
                        longPressJob.cancel()
                        change.consume()
                        if (liveConfig.enableHaptics) {
                            triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                        }
                        stateManager.expandIsland(autoCollapseSeconds = if (liveConfig.expandedTimeoutSeconds > 0) liveConfig.expandedTimeoutSeconds else null)
                        break
                    }

                    // Upward swipe: always dismiss active pill task immediately (even when multiple tasks are stacked)
                    if (diffY < -12f && abs(diffY) > abs(diffX) * 1.1f && liveTask != null && liveTask !is AmbientTask) {
                        isActionTaken = true
                        longPressJob.cancel()
                        change.consume()
                        if (liveConfig.enableHaptics) {
                            triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                        }
                        closeMotionKind = if (liveCount <= 1) 2 else 0
                        stateManager.dismissTaskByUser(liveTask.id)
                        break
                    }

                    // Horizontal swipe: if Right Swipe Action == Hide (1), swiping right collapses & hides the pill (swipe left to reveal)
                    if (abs(diffX) > 22f && abs(diffX) > abs(diffY) && liveTask != null && liveTask !is AmbientTask) {
                        isActionTaken = true
                        longPressJob.cancel()
                        change.consume()
                        if (liveConfig.rightSwipeAction == 1 && diffX > 0f) {
                            if (liveConfig.enableHaptics) {
                                triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                            }
                            closeMotionKind = 0
                            stateManager.setSwipeHidden(true)
                            break
                        }
                        val shouldDismiss = NotificationFilterHelper.shouldDismissOnHorizontalSwipe(
                            swipeDismissEnabled = liveConfig.enableSwipeDismiss,
                            taskCount = liveCount,
                            isTransientOrNotification = isTransientOrNotification(liveTask)
                        )
                        if (shouldDismiss) {
                            if (liveConfig.enableHaptics) {
                                triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                            }
                            closeMotionKind = if (liveCount <= 1) (if (diffX < 0f) -1 else 1) else 0
                            stateManager.dismissTaskByUser(liveTask.id)
                        } else if (liveCount > 1) {
                            if (liveConfig.enableHaptics) {
                                triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                            }
                            stateManager.cycleStackedTasks(forward = diffX < 0)
                        }
                        break
                    }

                    // Finger lifted (UP) or gesture completed:
                    if (!change.pressed) {
                        longPressJob.cancel()
                        if (!isActionTaken && diffY < -10f && abs(diffY) > abs(diffX) && liveTask != null && liveTask !is AmbientTask) {
                            isActionTaken = true
                            change.consume()
                            if (liveConfig.enableHaptics) {
                                triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                            }
                            closeMotionKind = if (liveCount <= 1) 2 else 0
                            stateManager.dismissTaskByUser(liveTask.id)
                        } else if (!isActionTaken && !change.isConsumed) {
                            change.consume()
                            if (liveConfig.enableHaptics) {
                                triggerSubtleAlertHaptic(context, liveConfig.vibrationIntensity)
                            }
                            when (liveConfig.singleTapAction) {
                                0 -> stateManager.onIslandTapped()
                                1 -> stateManager.expandIsland(autoCollapseSeconds = if (liveConfig.expandedTimeoutSeconds > 0) liveConfig.expandedTimeoutSeconds else null)
                                else -> {}
                            }
                        }
                        break
                    }
                }
            } finally {
                longPressJob.cancel()
            }
        }
    }

    val expandedGestureModifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
            stateManager.notifyExpandedInteraction()
            val startX = down.position.x
            val startY = down.position.y
            val liveConfig = currentConfig
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull() ?: break
                if (change.isConsumed || stateManager.isExpandedChildDragging) {
                    if (!change.pressed) {
                        stateManager.isExpandedChildDragging = false
                        stateManager.notifyExpandedInteraction()
                        break
                    }
                    continue
                }
                val currentX = change.position.x
                val currentY = change.position.y
                val diffX = currentX - startX
                val diffY = currentY - startY

                // Upward swipe anywhere on the expanded card (even over clickable rows/buttons) collapses it
                if (diffY < -30f && abs(diffY) > abs(diffX)) {
                    change.consume()
                    if (liveConfig.enableHaptics || liveConfig.vibrationIntensity > 0) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        triggerSubtleAlertHaptic(context, maxOf(liveConfig.vibrationIntensity, 1))
                    }
                    stateManager.collapseIsland()
                    break
                }

                // Horizontal swipe on expanded card: Remove from island AND stop that task/activity!
                if (abs(diffX) > 48f && abs(diffX) > abs(diffY) * 1.25f) {
                    change.consume()
                    if (liveConfig.enableHaptics || liveConfig.vibrationIntensity > 0) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        triggerSubtleAlertHaptic(context, maxOf(liveConfig.vibrationIntensity, 1))
                    }
                    closeMotionKind = if (currentTaskCount <= 1) (if (diffX < 0f) -1 else 1) else 0
                    stateManager.stopAndDismissActiveTask()
                    break
                }

                if (!change.pressed) {
                    stateManager.notifyExpandedInteraction()
                    break
                }
            }
        }
    }

    val outsideTapModifier = if (isExpanded && !isAutoExpanded) {
        Modifier.pointerInput(Unit) {
            detectTapGestures {
                if (config.enableHaptics) {
                    triggerSubtleAlertHaptic(context, config.vibrationIntensity)
                }
                stateManager.collapseIsland()
            }
        }
    } else Modifier

    val innerPillConsumeModifier = if (isExpanded) {
        Modifier.pointerInput(Unit) {
            detectTapGestures {
                // Consumed so outside dismiss does not trigger when clicking inside card
            }
        }
    } else Modifier

    val pillContainerAlignment = when {
        isLandscapeCameraMode && displayRotation == android.view.Surface.ROTATION_270 -> Alignment.TopEnd
        isLandscapeCameraMode -> Alignment.TopStart
        else -> Alignment.TopCenter
    }
    val pillTransformOrigin = when {
        isLandscapeCameraMode && displayRotation == android.view.Surface.ROTATION_270 -> TransformOrigin(1f, 0f)
        isLandscapeCameraMode -> TransformOrigin(0f, 0f)
        else -> TransformOrigin(0.5f, 0f)
    }

    // Anchored at TopCenter (or camera edge in landscape Camera mode) so expansion animates outward from the punch-hole
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                when {
                    isCalibrating && !isExpanded -> calibrationGestureModifier
                    isExpanded -> outsideTapModifier
                    else -> Modifier
                }
            ),
        contentAlignment = pillContainerAlignment
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp),
            contentAlignment = pillContainerAlignment
        ) {
            // Main Pill Container: ALWAYS anchored strictly at TopCenter (camera cutout)
            // In compact mode, keep vertical center locked to the camera punch hole while growing/shrinking from startSize dot
            val compactVerticalCenterOffset = if (!isExpanded && currentPillHeightDp < config.pillHeight.dp) {
                ((config.pillHeight.dp - currentPillHeightDp) / 2f).coerceAtLeast(0.dp)
            } else {
                0.dp
            }
            val cornerT = ((openW.value - 0.15f) / 0.35f).coerceIn(0f, 1f)
            val dotRadius = (currentPillHeightDp / 2f).coerceAtLeast(0.dp)
            val targetCornerRadius = maxOf(
                animatedRadius.coerceAtLeast(0.dp),
                minOf((currentPillHeightDp / 2f).coerceAtLeast(0.dp), 32.dp)
            )
            val effectiveCornerRadius = dotRadius + (targetCornerRadius - dotRadius) * cornerT
            val pillShape = RoundedCornerShape(effectiveCornerRadius.coerceAtLeast(0.dp))
            Box(
                modifier = Modifier
                    .offset(y = compactVerticalCenterOffset)
                    .layout { m, _ ->
                        val w = currentWpx.roundToInt().coerceAtLeast(1)
                        val h = currentHpx.roundToInt().coerceAtLeast(1)
                        val p = m.measure(Constraints.fixed(w, h))
                        layout(w, h) { p.place(0, 0) }
                    }
                    .then(innerPillConsumeModifier)
                    .graphicsLayer {
                        shape = pillShape
                        clip = true
                        alpha = pillAlpha * exitAlpha.value
                        transformOrigin = pillTransformOrigin
                        scaleX = pillScale
                        scaleY = pillScale
                        translationX = (compactOffsetXFraction + faceShakeOffsetDp.value + exitOffsetX.value) * densityPx
                        translationY = exitOffsetY.value * densityPx
                    }
                    .clip(pillShape)
                    .background(if (isRedCalibrationMarker) Color(0xFFEF4444) else Color.Black)
                    .then(
                        when {
                            isRedCalibrationMarker -> Modifier
                                .border(
                                    width = 4.dp,
                                    color = Color(0xFFEF4444).copy(alpha = 0.35f),
                                    shape = pillShape
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    shape = pillShape
                                )
                            faceUnlockTask != null && faceUnlockTask.isError -> Modifier.border(
                                width = 1.4.dp,
                                color = if (isNothingTheme) Color(0xFFE5252A) else Color(0xFFD71920),
                                shape = pillShape
                            )
                            faceUnlockTask != null && faceHaloAlpha.value > 0.01f -> Modifier.border(
                                width = (1.2f + faceHaloAlpha.value * 1.4f).dp,
                                color = (if (config.theme == IslandTheme.NOTHING) Color.White else Color(0xFF10B981))
                                    .copy(alpha = (0.35f + faceHaloAlpha.value * 0.65f).coerceIn(0f, 1f)),
                                shape = pillShape
                            )
                            faceUnlockTask != null && faceUnlockTask.isUnlocking -> Modifier.border(
                                width = 1.1.dp,
                                color = if (config.theme == IslandTheme.NOTHING) Color.White.copy(alpha = 0.40f) else Color(0xFF60A5FA).copy(alpha = 0.55f),
                                shape = pillShape
                            )
                            config.theme == IslandTheme.NOTHING -> Modifier.border(
                                width = 1.dp,
                                color = Color(0xFF242424),
                                shape = pillShape
                            )
                            else -> Modifier.border(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.28f),
                                        Color.White.copy(alpha = 0.08f)
                                    )
                                ),
                                shape = pillShape
                            )
                        }
                    )
                    .then(
                        when {
                            isExpanded -> expandedGestureModifier
                            !isCalibrating -> collapsedGestureModifier
                            else -> Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Shared Expand.dc.html / Elastic.dc.html choreography:
                // Compact art + bars blur out & fade on expand, and unblur back in after pill shrinks.
                // Expanded content groups stagger top-to-down (smooth in "expand", bouncy in "spring").
                val isExp = effectiveMode == IslandMode.EXPANDED
                val compactSwapAlpha by animateFloatAsState(
                    targetValue = if (isExp) 0f else 1f,
                    animationSpec = if (isExp) {
                        tween(durationMillis = 130, easing = FastOutSlowInEasing)
                    } else {
                        tween(durationMillis = 170, delayMillis = 140, easing = FastOutSlowInEasing)
                    },
                    label = "expand_compact_alpha"
                )
                val expandedKeepAlive by animateFloatAsState(
                    targetValue = if (isExp) 1f else 0f,
                    animationSpec = if (isExp) {
                        tween(durationMillis = 120, easing = FastOutSlowInEasing)
                    } else {
                        tween(durationMillis = 130, easing = FastOutSlowInEasing)
                    },
                    label = "expand_card_keep_alive"
                )

                if (compactSwapAlpha > 0.01f) {
                    val compactBlurDp = ((1f - compactSwapAlpha) * 10f).coerceAtLeast(0f)
                    val compactBlurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && compactBlurDp > 0.25f) {
                        Modifier.blur(compactBlurDp.dp, BlurredEdgeTreatment.Rectangle)
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = Modifier
                            .requiredWidth(compactTargetWidth)
                            .requiredHeight(compactTargetHeight)
                            .then(compactBlurMod)
                            .graphicsLayer {
                                alpha = contentFade * compactSwapAlpha
                                val s = 0.8f + 0.2f * contentFade
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CompactPillView(
                            task = currentTaskSnapshot,
                            cutoutGapDp = config.cutoutGap,
                            edgePaddingDp = config.pillEdgePadding,
                            theme = config.theme,
                            dynamicWaveColor = config.dynamicWaveColor
                        )
                    }
                }
                if (isExp || expandedKeepAlive > 0.01f) {
                    CompositionLocalProvider(
                        LocalExpandRevealState provides ExpandRevealState(
                            active = isExp,
                            isExpandStyle = true,
                            isElasticSpring = !isExpandStyle
                        )
                    ) {
                        val morphWProgress = (settledWidth.value / expandedTargetWidth.value.coerceAtLeast(1f)).coerceIn(0.65f, 1.0f)
                        val morphHProgress = (settledHeight.value / expandedTargetHeight.value.coerceAtLeast(1f)).coerceIn(0.65f, 1.0f)
                        val cardScaleX = if (!isExpandStyle) (0.85f + 0.15f * ((morphWProgress - 0.65f) / 0.35f)).coerceIn(0.85f, 1f) else 1f
                        val cardScaleY = if (!isExpandStyle) (0.85f + 0.15f * ((morphHProgress - 0.65f) / 0.35f)).coerceIn(0.85f, 1f) else 1f
                        Box(
                            modifier = Modifier
                                .requiredWidth(expandedTargetWidth)
                                .requiredHeight(expandedTargetHeight)
                                .clip(pillShape)
                                .graphicsLayer {
                                    alpha = contentFade
                                    scaleX = cardScaleX
                                    scaleY = cardScaleY
                                },
                            contentAlignment = Alignment.TopCenter
                        ) {
                            ExpandedCardView(
                                task = currentTaskSnapshot,
                                stateManager = stateManager,
                                theme = config.theme,
                                dynamicWaveColor = config.dynamicWaveColor,
                                onCollapse = { stateManager.collapseIsland() }
                            )
                        }
                    }
                }
            }

            // Detached Side Bubbles (Apple 2-pill Dual Split & 3-pill Left + Center + Right handling):
            // Emerge outward smoothly as MainPill stretches open, and retract back inward on collapse.
            val bubbleOffsetX = ((currentPillWidthDp / 2f) + config.splitSpacing.dp + (config.secondarySize.dp / 2f)) * bubbleProgress
            val pillCenterYPad = ((config.pillHeight - config.secondarySize) / 2f).coerceAtLeast(0f).dp
            val bubbleScale = 0.45f + 0.55f * bubbleProgress

            val showLeftBubble = effectiveMode == IslandMode.COLLAPSED_TRIPPLE &&
                renderedTertiaryTask != null &&
                config.enableTrippleStack &&
                bubbleProgress > 0.02f
            val showRightBubble = ((effectiveMode == IslandMode.COLLAPSED_SPLIT && config.enableAutoSplit) ||
                (effectiveMode == IslandMode.COLLAPSED_TRIPPLE && (config.enableAutoSplit || config.enableTrippleStack))) &&
                renderedSecondaryTask != null &&
                bubbleProgress > 0.02f

            if (showLeftBubble) {
                renderedTertiaryTask?.let { leftTask ->
                    SplitBubbleView(
                        task = leftTask,
                        sizeDp = config.secondarySize,
                        theme = config.theme,
                        dynamicWaveColor = config.dynamicWaveColor,
                        onClick = {
                            if (config.enableHaptics) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            }
                            stateManager.promoteTaskToPrimary(leftTask.id)
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = -bubbleOffsetX, y = pillCenterYPad)
                            .graphicsLayer {
                                alpha = bubbleProgress
                                scaleX = bubbleScale
                                scaleY = bubbleScale
                            }
                    )
                }
            }

            if (showRightBubble) {
                renderedSecondaryTask?.let { rightTask ->
                    SplitBubbleView(
                        task = rightTask,
                        sizeDp = config.secondarySize,
                        theme = config.theme,
                        dynamicWaveColor = config.dynamicWaveColor,
                        onClick = {
                            if (config.enableHaptics) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            }
                            stateManager.promoteTaskToPrimary(rightTask.id)
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = bubbleOffsetX, y = pillCenterYPad)
                            .graphicsLayer {
                                alpha = bubbleProgress
                                scaleX = bubbleScale
                                scaleY = bubbleScale
                            }
                    )
                }
            }
        }
    }
}

private fun compactWingExtraWidth(
    task: IslandTask?,
    isNothingTheme: Boolean,
    edgePaddingDp: Float = 7f,
    textMeasurer: TextMeasurer? = null,
    density: Density? = null
): Float {
    val padTotal = edgePaddingDp.coerceIn(2f, 20f) * 2f + 4f
    fun textWidthDp(
        text: String,
        fontSizeSp: Float = if (isNothingTheme) 13.5f else 11.5f,
        fontFamily: FontFamily = if (isNothingTheme) DotoFontFamily else FontFamily.Default,
        featureSettings: String? = null
    ): Float {
        val clean = text.trim()
        if (clean.isEmpty()) return 0f
        if (textMeasurer != null && density != null) {
            val measuredPx = textMeasurer.measure(
                text = clean,
                style = TextStyle(
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    fontFeatureSettings = featureSettings
                ),
                maxLines = 1,
                softWrap = false
            ).size.width
            return with(density) { measuredPx.toDp().value } + 6f
        }
        val charW = if (isNothingTheme) 9.8f else 7.6f
        return clean.length * charW + 6f
    }
    fun symmetricExtra(leftDp: Float, rightDp: Float): Float {
        val wing = maxOf(leftDp, rightDp, 22f)
        return wing * 2f + padTotal
    }

    return when (task) {
        is FaceUnlockAlert -> if (!task.isUnlocking && !task.isError) 80f else 68f
        is DeliveryRideTask -> {
            val rightLabel = deliveryRideCompactLabel(task).let {
                if (it.isBlank() && isNothingTheme) "${task.progressPercent ?: 50}%" else it
            }
            symmetricExtra(24f, textWidthDp(rightLabel, featureSettings = "tnum").coerceAtLeast(22f))
        }
        is NavigationTask -> {
            val label = task.distanceText.ifBlank { compactNavEta(task.etaText) }
            symmetricExtra(24f, textWidthDp(label).coerceAtLeast(22f))
        }
        is TimerTask -> {
            val clock = formatPillClock(task.remainingSeconds)
            symmetricExtra(22f, textWidthDp(clock, featureSettings = "tnum"))
        }
        is VoiceRecordingTask -> {
            val clock = formatPillClock(task.durationSeconds)
            symmetricExtra(22f, textWidthDp(clock, featureSettings = "tnum"))
        }
        is CallTask -> if (task.isIncoming) {
            symmetricExtra(22f, 22f)
        } else {
            val clock = formatPillClock(task.durationSeconds)
            symmetricExtra(22f, textWidthDp(clock, featureSettings = "tnum"))
        }
        is ChargingAlert -> {
            val pct = "${task.batteryPercent}%"
            symmetricExtra(22f, textWidthDp(pct, featureSettings = "tnum"))
        }
        is EarbudsTask -> {
            val pct = task.overallBattery?.let { "$it%" } ?: ""
            symmetricExtra(22f, textWidthDp(pct, featureSettings = "tnum").coerceAtLeast(22f))
        }
        is ProgressTask -> {
            val pct = "${task.progressPercent}%"
            symmetricExtra(22f, textWidthDp(pct, featureSettings = "tnum"))
        }
        is DndAlert -> if (isNothingTheme) {
            symmetricExtra(
                22f,
                textWidthDp(
                    text = if (task.isEnabled) "FOCUS" else "OFF",
                    fontSizeSp = 13.5f,
                    fontFamily = FontFamily.Monospace
                )
            )
        } else {
            symmetricExtra(20f, 18f)
        }
        is HotspotTask -> symmetricExtra(22f, textWidthDp("${task.connectedDevices}").coerceAtLeast(22f))
        // Icon-only pills (no text rendered in CompactPillView): keep compact!
        is NotificationTask,
        is WifiAlert,
        is BluetoothAlert,
        is MediaTask,
        is FlashlightAlert,
        is FlightModeAlert,
        is ScreenshotAlert -> symmetricExtra(22f, 20f)
        else -> 58f
    }
}

private val MOTION_OPEN_W_SAMPLES = floatArrayOf(
    0f, 0.0492f, 0.1731f, 0.339f, 0.5195f, 0.6938f, 0.8473f, 0.9716f, 1.0634f, 1.1233f,
    1.1548f, 1.163f, 1.1536f, 1.1326f, 1.1052f, 1.0757f, 1.0475f, 1.0229f, 1.0031f, 0.9886f,
    0.9792f, 0.9745f, 0.9735f, 0.9752f, 0.9788f, 0.9833f, 0.9881f, 0.9926f, 0.9966f, 0.9997f,
    1.002f, 1.0035f, 1.0042f, 1.0043f, 1.004f, 1.0034f, 1.0027f, 1.0019f, 1.0011f, 1.0005f, 1f
)

private val MOTION_OPEN_H_SAMPLES = floatArrayOf(
    0f, 0.0721f, 0.2499f, 0.479f, 0.7132f, 0.9191f, 1.0769f, 1.1788f, 1.227f, 1.2304f,
    1.2014f, 1.1532f, 1.098f, 1.0454f, 1.0016f, 0.9703f, 0.952f, 0.9455f, 0.9483f, 0.9574f,
    0.9696f, 0.9825f, 0.9941f, 1.0031f, 1.0091f, 1.0122f, 1.0127f, 1.0113f, 1.0088f, 1.0058f,
    1.0029f, 1.0004f, 0.9986f, 0.9975f, 0.997f, 0.9971f, 0.9976f, 0.9982f, 0.9989f, 0.9996f, 1f
)

private fun sampleLinearCurve(samples: FloatArray, t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    val scaled = clamped * (samples.size - 1)
    val idx = scaled.toInt().coerceIn(0, samples.size - 2)
    val frac = scaled - idx
    return samples[idx] + (samples[idx + 1] - samples[idx]) * frac
}

private val MotionOpenWidthEasing = Easing { t -> sampleLinearCurve(MOTION_OPEN_W_SAMPLES, t) }
private val MotionOpenHeightEasing = Easing { t -> sampleLinearCurve(MOTION_OPEN_H_SAMPLES, t) }
// Reverse curve for Animatable.animateTo(0f): Compose passes fraction 0..1 to easing on 1->0,
// where eased=0 keeps start(1) and eased=1 reaches target(0); 1 - open(1 - t) matches CSS close!
private val MotionCloseWidthEasing = Easing { t -> 1f - sampleLinearCurve(MOTION_OPEN_W_SAMPLES, 1f - t) }
private val MotionCloseHeightEasing = Easing { t -> 1f - sampleLinearCurve(MOTION_OPEN_H_SAMPLES, 1f - t) }

@Suppress("DEPRECATION")
private fun triggerSubtleAlertHaptic(context: android.content.Context, intensity: Int = 2) {
    if (intensity <= 0) return
    val (durationMs, amplitude) = when (intensity) {
        1 -> 10L to 45
        3 -> 45L to 255
        else -> 24L to 145
    }
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vm?.defaultVibrator
        } else {
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = android.os.VibrationAttributes.Builder()
                .setUsage(android.os.VibrationAttributes.USAGE_TOUCH)
                .build()
            vibrator.vibrate(android.os.VibrationEffect.createOneShot(durationMs, amplitude), attrs)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(android.os.VibrationEffect.createOneShot(durationMs, amplitude))
        } else {
            vibrator.vibrate(durationMs)
        }
    } catch (_: Exception) {
    }
}
