package com.dynamicisland.app.ui.settings

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.dynamicisland.app.bridge.IslandBridgeClient
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.AmbientTask
import com.dynamicisland.app.model.IslandTheme
import com.dynamicisland.app.util.CutoutDetectionHelper
import com.dynamicisland.app.util.NativeHeadsUpHelper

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

    var selectedTab by remember { mutableStateOf(SettingsTab.HOME) }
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
    var nativeHeadsUpEnabled by remember {
        mutableStateOf(NativeHeadsUpHelper.isNativeHeadsUpEnabled(context))
    }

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
        isBatteryOptIgnored = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true
        hasSecureHeadsUpPermission = NativeHeadsUpHelper.hasWriteSecureSettings(context)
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
        !isServiceActive -> "PAUSED"
        isDemoRunning -> "DEMO RUNNING"
        primaryTask != null && primaryTask !is AmbientTask -> "LIVE ACTIVITY"
        else -> "ACTIVE"
    }

    val scrollStates = remember {
        mapOf(
            SettingsTab.HOME to androidx.compose.foundation.ScrollState(0),
            SettingsTab.ACTIVITIES to androidx.compose.foundation.ScrollState(0),
            SettingsTab.SETTINGS to androidx.compose.foundation.ScrollState(0)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlagshipColors.canvas(isNothing))
    ) {
        if (!isNothing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF6366F1).copy(alpha = 0.22f),
                                Color(0xFF3B82F6).copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            FlagshipTopHeader(
                theme = config.theme,
                isServiceActive = isServiceActive,
                statusSubtitle = headerSubtitle,
                onToggleService = { active ->
                    settingsRepo.setServiceActive(active)
                    if (active) onStartService() else onStopService()
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollStates[selectedTab] ?: rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 112.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    when (selectedTab) {
                        SettingsTab.HOME -> HomeTabContent(
                            context = context,
                            config = config,
                            isNothing = isNothing,
                            settingsRepo = settingsRepo,
                            stateManager = stateManager,
                            onStartService = onStartService,
                            onOpenCutoutSheet = { activeSheet = ActiveSheet.CUTOUT }
                        )
                        SettingsTab.ACTIVITIES -> ActivitiesTabContent(
                            context = context,
                            config = config,
                            isNothing = isNothing,
                            hasSecureHeadsUpPermission = hasSecureHeadsUpPermission,
                            nativeHeadsUpEnabled = nativeHeadsUpEnabled,
                            settingsRepo = settingsRepo,
                            onNativeHeadsUpChanged = { nativeHeadsUpEnabled = it },
                            onOpenAppsSheet = { activeSheet = ActiveSheet.APPS }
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
        }

        FlagshipFloatingNavBar(
            selectedTab = selectedTab,
            isNothing = isNothing,
            onSelectTab = { selectedTab = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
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
}
