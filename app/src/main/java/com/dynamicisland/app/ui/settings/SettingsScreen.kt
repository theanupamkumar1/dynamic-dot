package com.dynamicisland.app.ui.settings

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.dynamicisland.app.bridge.IslandBridgeClient
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.AmbientTask
import com.dynamicisland.app.model.CalibrationTask
import com.dynamicisland.app.model.IslandTheme
import com.dynamicisland.app.util.CutoutDetectionHelper
import com.dynamicisland.app.util.NativeHeadsUpHelper
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsRepo: SettingsRepository,
    stateManager: IslandStateManager,
    onStartService: () -> Unit,
    onStopService: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val config by settingsRepo.configFlow.collectAsState()
    val isServiceActive by settingsRepo.isServiceActiveFlow.collectAsState()
    val savedPresets by settingsRepo.savedPresetsFlow.collectAsState()
    val primaryTask by stateManager.primaryTask.collectAsState()
    val isDemoRunning by stateManager.isDemoRunning.collectAsState()
    val isNothing = config.theme == IslandTheme.NOTHING

    LaunchedEffect(isNothing) {
        (context as? ComponentActivity)?.enableEdgeToEdge(
            statusBarStyle = if (isNothing) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
            navigationBarStyle = if (isNothing) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
        )
    }

    val pagerState = rememberPagerState(initialPage = 0) { SettingsTab.entries.size }
    val selectedTab = SettingsTab.entries[pagerState.currentPage]
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    fun isAccessibilityActuallyRunning(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
        val listActive = try {
            am?.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { it.resolveInfo.serviceInfo.packageName == context.packageName } == true
        } catch (_: Exception) {
            false
        }
        return listActive || IslandBridgeClient.isAccessibilityRunning(context)
    }

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasNotificationAccess by remember {
        mutableStateOf(
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?.contains(context.packageName) == true
        )
    }
    var hasAccessibilityPermission by remember { mutableStateOf(isAccessibilityActuallyRunning()) }

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    var isBatteryOptIgnored by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
            } else true
        )
    }
    var hasSecureHeadsUpPermission by remember {
        mutableStateOf(NativeHeadsUpHelper.hasWriteSecureSettings(context))
    }
    var hasCompanionAssociation by remember {
        mutableStateOf(NativeHeadsUpHelper.hasCompanionDeviceAssociation(context))
    }
    var nativeHeadsUpEnabled by remember {
        mutableStateOf(NativeHeadsUpHelper.isNativeHeadsUpEnabled(context))
    }

    var onboardingCompleted by remember { mutableStateOf(settingsRepo.hasCompletedOnboarding()) }
    var justCompletedOnboarding by remember { mutableStateOf(false) }
    var showAccessibilityPromptDialog by remember { mutableStateOf(false) }
    var pendingAccessibilityActivation by remember { mutableStateOf(false) }
    var showLiveAlertPromptDialog by remember { mutableStateOf(false) }
    var pendingPlayDemoAfterNotificationAccess by remember { mutableStateOf(false) }
    var pendingFeaturesGuide by remember { mutableStateOf(false) }
    var showFeaturesGuide by remember { mutableStateOf(false) }
    var hasShownFeaturesGuide by remember { mutableStateOf(false) }

    LaunchedEffect(pendingFeaturesGuide) {
        if (pendingFeaturesGuide) {
            kotlinx.coroutines.delay(5000L)
            pendingFeaturesGuide = false
            showFeaturesGuide = true
        }
    }
    var showAdjustScreen by remember { mutableStateOf(false) }

    // First-launch hardware DisplayCutout auto-snap (waits for portrait insets before marking done)
    LaunchedEffect(Unit) {
        if (!settingsRepo.hasRunInitialCutoutAutoDetect()) {
            view.post {
                val dm = view.resources.displayMetrics
                if (dm.widthPixels <= dm.heightPixels && CutoutDetectionHelper.hasPortraitCutout(view)) {
                    val fit = CutoutDetectionHelper.detectFromView(view)
                    settingsRepo.updateConfig(CutoutDetectionHelper.applyFitToConfig(config, fit))
                    settingsRepo.markInitialCutoutAutoDetected()
                }
            }
        }
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    fun refreshPermissions() {
        settingsRepo.syncFromBridge()
        hasOverlayPermission = Settings.canDrawOverlays(context)
        hasNotificationAccess = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?.contains(context.packageName) == true
        hasAccessibilityPermission = isAccessibilityActuallyRunning()
        if (!hasAccessibilityPermission && settingsRepo.isServiceActiveFlow.value) {
            settingsRepo.setServiceActive(false)
        }
        if (hasAccessibilityPermission && pendingAccessibilityActivation) {
            pendingAccessibilityActivation = false
            showAccessibilityPromptDialog = false
            settingsRepo.setServiceActive(true)
            onStartService()
            if (onboardingCompleted) {
                justCompletedOnboarding = true
            }
        }
        if (hasNotificationAccess && pendingPlayDemoAfterNotificationAccess) {
            pendingPlayDemoAfterNotificationAccess = false
        }
        isBatteryOptIgnored = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true
        hasSecureHeadsUpPermission = NativeHeadsUpHelper.hasWriteSecureSettings(context)
        hasCompanionAssociation = NativeHeadsUpHelper.hasCompanionDeviceAssociation(context)
        nativeHeadsUpEnabled = NativeHeadsUpHelper.isNativeHeadsUpEnabled(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stateManager.removeTask("calibration_task")
            stateManager.removeTask("secondary_calibration_task")
        }
    }

    val headerSubtitle = when {
        !isServiceActive -> "INACTIVE"
        isDemoRunning -> "DEMO RUNNING"
        primaryTask != null && primaryTask !is AmbientTask -> "LIVE ACTIVITY"
        else -> "ACTIVE"
    }

    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(hasNotificationAccess) {
        if (hasNotificationAccess && pendingPlayDemoAfterNotificationAccess) {
            pendingPlayDemoAfterNotificationAccess = false
            pagerState.animateScrollToPage(SettingsTab.HOME.ordinal)
        }
    }
    val scrollStates = remember {
        mapOf(
            SettingsTab.HOME to androidx.compose.foundation.ScrollState(0),
            SettingsTab.ACTIVITIES to androidx.compose.foundation.ScrollState(0),
            SettingsTab.SETTINGS to androidx.compose.foundation.ScrollState(0)
        )
    }
    val corePermissionsOk = hasAccessibilityPermission && hasNotificationAccess
    val needsPowerActivation = onboardingCompleted && (!hasAccessibilityPermission || !isServiceActive)
    val needsLiveAlertActivation = onboardingCompleted && hasAccessibilityPermission && isServiceActive && !hasNotificationAccess
    val isTestingLive = isDemoRunning || (primaryTask != null && primaryTask !is AmbientTask && primaryTask !is CalibrationTask)
    val isFocusTestGuide = !needsPowerActivation && !needsLiveAlertActivation && justCompletedOnboarding && hasAccessibilityPermission && isServiceActive && hasNotificationAccess && !isTestingLive
    val navigateToPermissions: () -> Unit = {
        coroutineScope.launch {
            pagerState.animateScrollToPage(SettingsTab.SETTINGS.ordinal)
            scrollStates[SettingsTab.SETTINGS]?.animateScrollTo(0)
        }
    }

    val showOnboardingCalibration = !onboardingCompleted
    val isCalibrationOverlayOpen = showOnboardingCalibration || showAdjustScreen

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlagshipColors.canvas(isNothing))
            .then(if (isCalibrationOverlayOpen) Modifier.clearAndSetSemantics {} else Modifier)
    ) {
        if (isNothing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                FlagshipColors.accentPrimary(true).copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            val blockHeaderTouches = isFocusTestGuide || needsLiveAlertActivation || showFeaturesGuide
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (blockHeaderTouches) Modifier.blur(8.dp) else Modifier)
                ) {
                    FlagshipTopHeader(
                        theme = config.theme,
                        isServiceActive = isServiceActive && hasAccessibilityPermission,
                        statusSubtitle = headerSubtitle,
                        highlightPowerSwitch = needsPowerActivation,
                        onToggleService = { active ->
                            if (active) {
                                if (!hasAccessibilityPermission) {
                                    pendingAccessibilityActivation = true
                                    showAccessibilityPromptDialog = true
                                } else {
                                    settingsRepo.setServiceActive(true)
                                    onStartService()
                                }
                            } else {
                                pendingAccessibilityActivation = false
                                settingsRepo.setServiceActive(false)
                                stateManager.clearAllTasks()
                                onStopService()
                                com.dynamicisland.app.service.IslandAccessibilityService.requestDisableSelf(context)
                                hasAccessibilityPermission = false
                            }
                        }
                    )
                }
                if (blockHeaderTouches) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent()
                                    }
                                }
                            }
                    )
                }
            }

            // Unblurred guide tip pointing up-right at the Power Switch
            if (needsPowerActivation) {
                PowerActivationGuideTip(
                    isNothing = isNothing,
                    onClick = {
                        if (!hasAccessibilityPermission) {
                            pendingAccessibilityActivation = true
                            showAccessibilityPromptDialog = true
                        } else {
                            settingsRepo.setServiceActive(true)
                            onStartService()
                        }
                    }
                )
            }

            val blockPagerTouches = needsPowerActivation || showFeaturesGuide
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !needsPowerActivation && !needsLiveAlertActivation && !isFocusTestGuide && !showFeaturesGuide,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (blockPagerTouches) Modifier.blur(8.dp) else Modifier)
                ) { pageIndex ->
                val tab = SettingsTab.entries[pageIndex]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollStates[tab] ?: rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 4.dp, bottom = 112.dp)
                ) {
                    when (tab) {
                        SettingsTab.HOME -> HomeTabContent(
                            context = context,
                            config = config,
                            isNothing = isNothing,
                            hasAccessibilityPermission = hasAccessibilityPermission,
                            hasNotificationAccess = hasNotificationAccess,
                            needsPowerActivation = needsPowerActivation,
                            needsLiveAlertActivation = needsLiveAlertActivation,
                            showTestGuide = justCompletedOnboarding && hasAccessibilityPermission && isServiceActive,
                            settingsRepo = settingsRepo,
                            stateManager = stateManager,
                            onStartService = onStartService,
                            onRequestPowerActivation = {
                                if (!hasAccessibilityPermission) {
                                    pendingAccessibilityActivation = true
                                    showAccessibilityPromptDialog = true
                                } else {
                                    settingsRepo.setServiceActive(true)
                                    onStartService()
                                }
                            },
                            onRequestLiveAlert = { showLiveAlertPromptDialog = true },
                            onRequireNotificationAccess = {
                                pendingPlayDemoAfterNotificationAccess = true
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(SettingsTab.ACTIVITIES.ordinal)
                                    scrollStates[SettingsTab.ACTIVITIES]?.animateScrollTo(0)
                                }
                            },
                            onDemoStarted = {
                                if (!hasShownFeaturesGuide) {
                                    hasShownFeaturesGuide = true
                                    pendingFeaturesGuide = true
                                }
                            },
                            onOpenAdjust = { showAdjustScreen = true },
                            onDismissTestGuide = { justCompletedOnboarding = false }
                        )
                        SettingsTab.ACTIVITIES -> ActivitiesTabContent(
                            context = context,
                            config = config,
                            isNothing = isNothing,
                            hasNotificationAccess = hasNotificationAccess,
                            highlightLiveAlert = pendingPlayDemoAfterNotificationAccess && !hasNotificationAccess,
                            hasSecureHeadsUpPermission = hasSecureHeadsUpPermission,
                            hasCompanionAssociation = hasCompanionAssociation,
                            nativeHeadsUpEnabled = nativeHeadsUpEnabled,
                            settingsRepo = settingsRepo,
                            onNativeHeadsUpChanged = { nativeHeadsUpEnabled = it },
                            onCompanionAssociated = {
                                hasCompanionAssociation = true
                                NativeHeadsUpHelper.triggerChannelSync(context)
                            },
                            onOpenAppsSheet = { activeSheet = ActiveSheet.APPS },
                            onOpenAutoExpandAppsSheet = { activeSheet = ActiveSheet.AUTO_EXPAND_APPS }
                        )
                        SettingsTab.SETTINGS -> SettingsModulesTabContent(
                            context = context,
                            config = config,
                            isNothing = isNothing,
                            hasOverlayPermission = hasOverlayPermission,
                            hasAccessibilityPermission = hasAccessibilityPermission,
                            hasNotificationAccess = hasNotificationAccess,
                            isBatteryOptIgnored = isBatteryOptIgnored,
                            settingsRepo = settingsRepo,
                            onOpenSheet = { activeSheet = it }
                        )
                    }
                }
            }
            if (blockPagerTouches) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent()
                                }
                            }
                        }
                )
            }
            }
        }

        if (showFeaturesGuide) {
            FeaturesGuideTip(
                isNothing = isNothing,
                onClick = {
                    showFeaturesGuide = false
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(SettingsTab.ACTIVITIES.ordinal)
                        scrollStates[SettingsTab.ACTIVITIES]?.animateScrollTo(0)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp)
            )
        }

        val blockNavTouches = needsPowerActivation || needsLiveAlertActivation || isFocusTestGuide
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            FlagshipFloatingNavBar(
                selectedTab = selectedTab,
                isNothing = isNothing,
                highlightFeaturesTab = showFeaturesGuide,
                onSelectTab = { tab ->
                    if (showFeaturesGuide) {
                        if (tab == SettingsTab.ACTIVITIES) {
                            showFeaturesGuide = false
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(tab.ordinal)
                                scrollStates[SettingsTab.ACTIVITIES]?.animateScrollTo(0)
                            }
                        }
                    } else if (!blockNavTouches) {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(tab.ordinal)
                        }
                    }
                },
                modifier = Modifier.then(
                    if (blockNavTouches) {
                        Modifier.blur(8.dp).alpha(0.45f)
                    } else Modifier
                )
            )
            if (blockNavTouches) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent()
                                }
                            }
                        }
                )
            }
        }
    }

    SettingsSheetHost(
        activeSheet = activeSheet,
        context = context,
        config = config,
        savedPresets = savedPresets,
        isNothing = isNothing,
        settingsRepo = settingsRepo,
        stateManager = stateManager,
        onSwitchSheet = { activeSheet = it },
        onDismiss = { activeSheet = null }
    )

    if (isCalibrationOverlayOpen) {
        SizeAndPositionScreen(
            view = view,
            config = config,
            isNothing = isNothing,
            isOnboarding = showOnboardingCalibration && !showAdjustScreen,
            settingsRepo = settingsRepo,
            stateManager = stateManager,
            onStartService = onStartService,
            onComplete = {
                if (showOnboardingCalibration) {
                    settingsRepo.markOnboardingCompleted()
                    onboardingCompleted = true
                }
                showAdjustScreen = false
            }
        )
    }

    if (showAccessibilityPromptDialog && !hasAccessibilityPermission) {
        AccessibilityPermissionDialog(
            isNothing = isNothing,
            onDismiss = {
                showAccessibilityPromptDialog = false
                pendingAccessibilityActivation = false
            },
            onAllow = {
                showAccessibilityPromptDialog = false
                openHighlightedSettings(
                    context,
                    Settings.ACTION_ACCESSIBILITY_SETTINGS,
                    com.dynamicisland.app.service.IslandAccessibilityService::class.java
                )
            }
        )
    }

    if (showLiveAlertPromptDialog && !hasNotificationAccess) {
        LiveAlertPermissionDialog(
            isNothing = isNothing,
            onDismiss = { showLiveAlertPromptDialog = false },
            onAllow = {
                showLiveAlertPromptDialog = false
                openHighlightedSettings(
                    context,
                    Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                    com.dynamicisland.app.service.IslandNotificationListener::class.java
                )
            }
        )
    }
}

@Composable
private fun PowerActivationGuideTip(
    isNothing: Boolean,
    onClick: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "power_guide_pulse")
    val arrowOffset by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "power_arrow_bob"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 2.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.End
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (isNothing) FlagshipColors.card(true) else FlagshipColors.accentHighlight(false))
                .then(
                    if (isNothing) Modifier.border(1.dp, FlagshipColors.cardBorder(true), RoundedCornerShape(16.dp))
                    else Modifier
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Turn on Dynamic Dot to continue",
                color = if (isNothing) FlagshipColors.inkPrimary(true) else FlagshipColors.canvas(false),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.NorthEast,
                contentDescription = null,
                tint = if (isNothing) FlagshipColors.NothingRed else FlagshipColors.canvas(false),
                modifier = Modifier
                    .offset(x = (arrowOffset / 2f).dp, y = (-arrowOffset).dp)
                    .size(16.dp)
            )
        }
    }
}

@Composable
private fun FeaturesGuideTip(
    isNothing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isNothing) FlagshipColors.card(true) else FlagshipColors.accentHighlight(false))
            .then(
                if (isNothing) Modifier.border(1.dp, FlagshipColors.cardBorder(true), RoundedCornerShape(16.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Explore Features to customize music, calls, timers & more",
            color = if (isNothing) FlagshipColors.inkPrimary(true) else FlagshipColors.canvas(false),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
        )
    }
}

internal fun openHighlightedSettings(
    context: android.content.Context,
    action: String,
    serviceClass: Class<*>
) {
    val component = android.content.ComponentName(context, serviceClass)
    val componentName = component.flattenToString()
    val newTaskFlag = if (context !is android.app.Activity) Intent.FLAG_ACTIVITY_NEW_TASK else 0

    // On Android 11+ (API 30+), Notification Listener has an official direct detail page for our service.
    if (action == Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val detailIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
            putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, componentName)
            if (newTaskFlag != 0) addFlags(newTaskFlag)
        }
        try {
            context.startActivity(detailIntent)
            return
        } catch (_: Exception) {
            // Fall through to highlighted list settings
        }
    }

    val intent = Intent(action).apply {
        putExtra(":settings:fragment_args_key", componentName)
        putExtra(
            ":settings:show_fragment_args",
            android.os.Bundle().apply { putString(":settings:fragment_args_key", componentName) }
        )
        putExtra(Intent.EXTRA_COMPONENT_NAME, component)
        if (newTaskFlag != 0) addFlags(newTaskFlag)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(
                Intent(action).apply { if (newTaskFlag != 0) addFlags(newTaskFlag) }
            )
        } catch (_: Exception) {}
    }
}

@Composable
private fun RuntimePermissionsIntroDialog(
    isNothing: Boolean,
    needsBluetooth: Boolean,
    needsPhone: Boolean,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlagshipColors.card(isNothing),
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isNothing) "QUICK PERMISSIONS" else "Quick Permissions",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Before Android asks you, here is why Dynamic Dot requests these permissions:",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
                if (needsBluetooth) {
                    RuntimePermReasonRow(
                        icon = Icons.Default.Bluetooth,
                        title = "Nearby Devices (Bluetooth)",
                        reason = "Reads connected earbuds or headphone names and battery levels for Bluetooth pop-ups. We do not scan or track location.",
                        isNothing = isNothing
                    )
                }
                if (needsPhone) {
                    RuntimePermReasonRow(
                        icon = Icons.Default.Call,
                        title = "Phone & Call Controls",
                        reason = "Detects incoming or active calls so the pill can show live call status and let you answer or hang up.",
                        isNothing = isNothing
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlagshipColors.accentPrimary(isNothing),
                    contentColor = FlagshipColors.accentOnPrimary(isNothing)
                )
            ) {
                Text(
                    text = "Continue",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Not now",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 12.5.sp
                )
            }
        }
    )
}

@Composable
private fun RuntimePermReasonRow(
    icon: ImageVector,
    title: String,
    reason: String,
    isNothing: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = FlagshipColors.accentHighlight(isNothing),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = reason,
                color = FlagshipColors.inkMuted(isNothing),
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
    }
}
