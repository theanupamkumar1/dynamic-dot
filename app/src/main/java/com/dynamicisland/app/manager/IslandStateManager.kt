package com.dynamicisland.app.manager

import com.dynamicisland.app.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class IslandStateManager private constructor() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val activeTasks = mutableListOf<IslandTask>()
    private var userSelectedPrimaryId: String? = null
    private var ipcContext: android.content.Context? = null
    private var remoteDemoPollJob: Job? = null

    fun attachIpcContext(context: android.content.Context) {
        val appCtx = context.applicationContext
        if (!com.dynamicisland.app.bridge.ProcessUtil.isMainProcess(appCtx)) {
            ipcContext = appCtx
        }
    }

    private fun isRemoteUiProcess(): Boolean = ipcContext != null

    private val _primaryTask = MutableStateFlow<IslandTask?>(null)
    val primaryTask: StateFlow<IslandTask?> = _primaryTask.asStateFlow()

    private val _secondaryTask = MutableStateFlow<IslandTask?>(null)
    val secondaryTask: StateFlow<IslandTask?> = _secondaryTask.asStateFlow()

    private val _tertiaryTask = MutableStateFlow<IslandTask?>(null)
    val tertiaryTask: StateFlow<IslandTask?> = _tertiaryTask.asStateFlow()

    private val _islandMode = MutableStateFlow(IslandMode.HIDDEN)
    val islandMode: StateFlow<IslandMode> = _islandMode.asStateFlow()

    private val _taskCount = MutableStateFlow(0)
    val taskCount: StateFlow<Int> = _taskCount.asStateFlow()

    private val _isNotificationPanelOpen = MutableStateFlow(false)
    val isNotificationPanelOpen: StateFlow<Boolean> = _isNotificationPanelOpen.asStateFlow()

    private val _isKeyboardInputActive = MutableStateFlow(false)
    val isKeyboardInputActive: StateFlow<Boolean> = _isKeyboardInputActive.asStateFlow()

    private val _isSwipeHidden = MutableStateFlow(false)
    val isSwipeHidden: StateFlow<Boolean> = _isSwipeHidden.asStateFlow()

    fun setSwipeHidden(hidden: Boolean) {
        _isSwipeHidden.value = hidden
    }

    fun setKeyboardInputActive(active: Boolean) {
        _isKeyboardInputActive.value = active
        if (active) {
            expandJob?.cancel()
            expandJob = null
        } else if (_islandMode.value == IslandMode.EXPANDED) {
            scheduleExpandTimeout()
        }
    }

    /**
     * Resets the expanded card auto-collapse deadline on any user touch, scroll, click, or typing
     * interaction so the expanded card never shrinks while the user is actively interacting.
     */
    fun notifyExpandedInteraction() {
        if (_islandMode.value == IslandMode.EXPANDED && !_isKeyboardInputActive.value) {
            scheduleExpandTimeout()
        }
    }

    // Call audio routing & hardware action states
    private val _isEarphoneConnected = MutableStateFlow(false)
    val isEarphoneConnected: StateFlow<Boolean> = _isEarphoneConnected.asStateFlow()

    private val _isCallMuted = MutableStateFlow(false)
    val isCallMuted: StateFlow<Boolean> = _isCallMuted.asStateFlow()

    private val _isCallSpeakerOn = MutableStateFlow(false)
    val isCallSpeakerOn: StateFlow<Boolean> = _isCallSpeakerOn.asStateFlow()

    private val _isCallOnEarphone = MutableStateFlow(false)
    val isCallOnEarphone: StateFlow<Boolean> = _isCallOnEarphone.asStateFlow()

    fun setEarphoneConnected(connected: Boolean) {
        _isEarphoneConnected.value = connected
    }

    fun setCallAudioState(muted: Boolean, speakerOn: Boolean, onEarphone: Boolean) {
        _isCallMuted.value = muted
        _isCallSpeakerOn.value = speakerOn
        _isCallOnEarphone.value = onEarphone
    }

    fun hasActiveCall(): Boolean = synchronized(activeTasks) {
        activeTasks.any { it is CallTask || it.id.startsWith("call_") }
    }

    fun hasActiveCallOrNotificationRecorder(): Boolean = synchronized(activeTasks) {
        activeTasks.any {
            it is CallTask ||
                it.id.startsWith("call_") ||
                (it is VoiceRecordingTask && it.id.startsWith("rec_"))
        }
    }

    fun findTask(id: String): IslandTask? = synchronized(activeTasks) {
        activeTasks.firstOrNull { it.id == id }
    }

    // Listener callbacks for system interactions
    var onMediaPlayPauseToggle: (() -> Unit)? = null
    var onMediaNext: (() -> Unit)? = null
    var onMediaPrevious: (() -> Unit)? = null
    var onMediaSeek: ((Long) -> Unit)? = null
    var onMediaStop: (() -> Unit)? = null
    var onMediaLikeToggle: ((Boolean) -> Unit)? = null
    var onMediaLoopShuffleToggle: ((Int) -> Unit)? = null
    var onCallHangup: (() -> Unit)? = null
    var onCallAnswer: (() -> Unit)? = null
    var onCallMuteToggle: (() -> Unit)? = null
    var onCallSpeakerToggle: (() -> Unit)? = null
    var onCallBluetoothRouteToggle: (() -> Unit)? = null
    var onCallNotificationMute: (() -> Boolean)? = null
    var onCallNotificationSpeaker: (() -> Boolean)? = null
    var onTorchTurnOff: (() -> Unit)? = null
    var onTorchStrengthChange: ((Int) -> Unit)? = null
    @Volatile var isExpandedChildDragging: Boolean = false
    var onHotspotTurnOff: (() -> Unit)? = null
    var onHotspotNotificationTurnOff: (() -> Boolean)? = null
    var onRecordingStop: (() -> Boolean)? = null
    var onRecordingToggle: (() -> Boolean)? = null
    var onTimerToggle: (() -> Unit)? = null
    var onTimerCancel: (() -> Unit)? = null
    var onAppLaunchRequest: ((String) -> Unit)? = null
    var onTaskDismissedByUser: ((IslandTask) -> Unit)? = null

    init {
        recomputeMode()
    }

    private val autoDismissJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()

    /**
     * Submit or update an active task in the island
     */
    fun postTask(task: IslandTask) {
        ipcContext?.let { ctx ->
            when (task) {
                is CalibrationTask -> {
                    val b = android.os.Bundle().apply {
                        putBoolean(com.dynamicisland.app.bridge.IslandBridgeProvider.KEY_BOOL, task.showSplit)
                        putBoolean("edge_pad", task.showEdgePaddingPreview)
                        putBoolean("pill_width", task.showPillWidthPreview)
                    }
                    com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_POST_CALIBRATION, extras = b)
                }
                is SecondaryCalibrationTask -> {
                    // Handled together with CalibrationTask(showSplit = true)
                }
                is ChargingAlert -> com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = "charging")
                is MediaTask -> {
                    val simArg = when {
                        task.title.contains("Blinding", ignoreCase = true) -> "music_blinding"
                        task.title.contains("Spotify", ignoreCase = true) -> "music_spotify"
                        else -> "music"
                    }
                    com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = simArg)
                }
                is TimerTask -> com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = "timer")
                is CallTask -> com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = "call_incoming")
                is NavigationTask -> com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = "nav")
                is DeliveryRideTask -> {
                    val simArg = if (task.kind == DeliveryRideKind.CAB_RIDE) "ride" else "delivery"
                    com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = simArg)
                }
                is NotificationTask -> com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_TRIGGER_SIM, arg = "notification")
                else -> {}
            }
            // Still update local _primaryTask if calibration so UI button flips to "Hide Alignment Notch"
            if (task is CalibrationTask) {
                _primaryTask.value = task
            }
            return
        }
        android.util.Log.d("DynamicIsland", "postTask: ${task.id}, priority: ${task.priority}")
        synchronized(activeTasks) {
            val previousPrimaryId = _primaryTask.value?.id
            val existingIndex = activeTasks.indexOfFirst { it.id == task.id }
            val previousTask = if (existingIndex >= 0) activeTasks[existingIndex] else null
            val isNewNotification = task is NotificationTask && (existingIndex < 0 || previousTask != task)
            val priorityEscalated = previousTask != null && task.priority.value > previousTask.priority.value
            if (existingIndex >= 0) {
                activeTasks[existingIndex] = task
            } else {
                activeTasks.add(task)
                _isSwipeHidden.value = false
            }
            // Whenever a new real-time notification arrives while another task was expanded,
            // return to default compact pill position unless the user is actively typing a reply.
            if (isNewNotification &&
                _islandMode.value == IslandMode.EXPANDED &&
                !_isKeyboardInputActive.value &&
                previousPrimaryId != task.id
            ) {
                currentExpandTimeoutSeconds = null
                expandJob?.cancel()
                expandJob = null
                _islandMode.value = IslandMode.COLLAPSED_SINGLE
            }

            if (existingIndex >= 0 && !isNewNotification && !priorityEscalated) {
                // Preserve user-selected pill slot order and active expanded card when an existing
                // background live activity (Media position, Timer/Stopwatch tick, Nav update) refreshes.
                recomputeStateWithoutSorting()
            } else {
                if (existingIndex < 0 &&
                    (isNewNotification || task.priority.value >= TaskPriority.NAVIGATION.value) &&
                    !(_islandMode.value == IslandMode.EXPANDED && _isKeyboardInputActive.value)
                ) {
                    userSelectedPrimaryId = null
                }
                sortAndRecomputeState()
            }
        }

        // Schedule auto-dismiss for transient alerts independently per taskId.
        // Never remove a task while it is expanded or while the user is typing a reply.
        task.autoDismissSeconds?.let { seconds ->
            autoDismissJobs[task.id]?.cancel()
            autoDismissJobs[task.id] = scope.launch {
                var waitMs = seconds * 1000L
                while (true) {
                    delay(waitMs)
                    val pinnedByExpandedOrTyping = _isKeyboardInputActive.value ||
                        (_islandMode.value == IslandMode.EXPANDED && _primaryTask.value?.id == task.id)
                    if (!pinnedByExpandedOrTyping) {
                        break
                    }
                    while (_isKeyboardInputActive.value ||
                        (_islandMode.value == IslandMode.EXPANDED && _primaryTask.value?.id == task.id)
                    ) {
                        delay(400L)
                    }
                    waitMs = minOf(seconds * 1000L, 2500L)
                }
                removeTask(task.id)
                autoDismissJobs.remove(task.id)
            }
        }
    }

    /**
     * Remove a task from the island
     */
    fun removeTask(taskId: String) {
        ipcContext?.let { ctx ->
            if (taskId == "calibration_task") {
                com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_REMOVE_CALIBRATION)
                if (_primaryTask.value is CalibrationTask) {
                    _primaryTask.value = null
                }
            }
            return
        }
        autoDismissJobs.remove(taskId)?.cancel()
        synchronized(activeTasks) {
            if (userSelectedPrimaryId == taskId) {
                userSelectedPrimaryId = null
            }
            activeTasks.removeAll { it.id == taskId }
            if (activeTasks.isEmpty()) {
                _isSwipeHidden.value = false
            }
            sortAndRecomputeState()
        }
    }

    /**
     * Clear all active tasks from the island
     */
    fun clearAllTasks() {
        ipcContext?.let { ctx ->
            com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_CLEAR_ALL)
            _primaryTask.value = null
            return
        }
        liveTickerJob?.cancel()
        liveTickerJob = null
        autoDismissJobs.values.forEach { it.cancel() }
        autoDismissJobs.clear()
        synchronized(activeTasks) {
            userSelectedPrimaryId = null
            activeTasks.clear()
            sortAndRecomputeState()
        }
    }

    /**
     * Dismisses a task because the user explicitly swiped/cleared it from the pill.
     */
    fun dismissTaskByUser(taskId: String) {
        val dismissedTask = synchronized(activeTasks) {
            activeTasks.firstOrNull { it.id == taskId }
        }
        if (dismissedTask != null) {
            onTaskDismissedByUser?.invoke(dismissedTask)
        }
        removeTask(taskId)
        if (_islandMode.value == IslandMode.EXPANDED && _primaryTask.value == null) {
            collapseIsland()
        }
    }

    /**
     * Stops the active task/activity and dismisses it from the island
     * (e.g. on swipe of expanded card)
     */
    fun stopAndDismissActiveTask() {
        val task = _primaryTask.value ?: return
        onTaskDismissedByUser?.invoke(task)
        when (task) {
            is MediaTask -> {
                onMediaStop?.invoke()
                removeTask(task.id)
                collapseIsland()
            }
            is CallTask -> {
                onCallHangup?.invoke()
                removeTask(task.id)
                collapseIsland()
            }
            is TimerTask -> {
                onTimerCancel?.invoke()
                removeTask(task.id)
                collapseIsland()
            }
            else -> {
                removeTask(task.id)
                collapseIsland()
            }
        }
    }

    /**
     * Set notification panel state: when notification shade / quick settings is open,
     * the island is hidden completely.
     */
    fun setNotificationPanelOpen(open: Boolean) {
        if (_isNotificationPanelOpen.value != open) {
            _isNotificationPanelOpen.value = open
            if (open && _islandMode.value == IslandMode.EXPANDED) {
                // If shade is pulled down while island is expanded, collapse to compact pill
                collapseIsland()
            }
        }
    }

    /**
     * Honor Magic Capsule & Multitasking:
     * Swipe left or right on the compact pill to cycle through active tasks
     */
    fun cycleStackedTasks(forward: Boolean) {
        synchronized(activeTasks) {
            if (activeTasks.size <= 1) return
            if (forward) {
                val first = activeTasks.removeAt(0)
                activeTasks.add(first)
            } else {
                val last = activeTasks.removeAt(activeTasks.size - 1)
                activeTasks.add(0, last)
            }
            userSelectedPrimaryId = activeTasks.firstOrNull()?.id
            recomputeStateWithoutSorting()
        }
    }

    /**
     * Apple 3-pill handling: tap either flanking bubble (left = tertiary, right = secondary)
     * to swap it cleanly into the center primary pill without disturbing the other side bubble.
     */
    fun promoteTaskToPrimary(taskId: String) {
        synchronized(activeTasks) {
            val idx = activeTasks.indexOfFirst { it.id == taskId }
            if (idx <= 0) return
            val currentPrimary = activeTasks[0]
            activeTasks[0] = activeTasks[idx]
            activeTasks[idx] = currentPrimary
            userSelectedPrimaryId = activeTasks.firstOrNull()?.id
            recomputeStateWithoutSorting()
        }
    }

    /**
     * Tap action: Launch the originating application
     */
    fun onIslandTapped() {
        val current = _primaryTask.value ?: return
        when (current) {
            is MediaTask -> onAppLaunchRequest?.invoke(current.packageName)
            is NavigationTask -> onAppLaunchRequest?.invoke("com.google.android.apps.maps")
            is DeliveryRideTask -> onAppLaunchRequest?.invoke(current.packageName)
            is CallTask -> onAppLaunchRequest?.invoke("")
            else -> expandIsland()
        }
    }

    private fun sortAndRecomputeState() {
        // Keep active expanded card or user-selected pill pinned at primary index so background updates don't hijack focus
        val currentPrimaryId = _primaryTask.value?.id
        val pinnedPrimaryId = when {
            _islandMode.value == IslandMode.EXPANDED && _isKeyboardInputActive.value -> currentPrimaryId
            _islandMode.value == IslandMode.EXPANDED && currentPrimaryId != null && activeTasks.any { it.id == currentPrimaryId } -> currentPrimaryId
            userSelectedPrimaryId != null && activeTasks.any { it.id == userSelectedPrimaryId } -> userSelectedPrimaryId
            else -> null
        }
        // Sort descending by priority, then newest timestamp first so real-time notifications lead
        activeTasks.sortWith(
            compareByDescending<IslandTask> { it.id == pinnedPrimaryId }
                .thenByDescending { it.priority.value }
                .thenByDescending { it.timestamp }
        )
        recomputeStateWithoutSorting()
    }

    private fun recomputeStateWithoutSorting() {
        _taskCount.value = activeTasks.size
        _primaryTask.value = activeTasks.getOrNull(0)
        _secondaryTask.value = activeTasks.getOrNull(1)
        _tertiaryTask.value = activeTasks.getOrNull(2)

        checkForegroundMatch()

        if (_islandMode.value != IslandMode.EXPANDED) {
            recomputeMode()
        }
        syncLiveTickerLocked()
    }

    fun removeAllCallTasks() {
        synchronized(activeTasks) {
            val removed = activeTasks.removeAll { it is CallTask || it.id.startsWith("call_") }
            if (removed) {
                sortAndRecomputeState()
                if (_islandMode.value == IslandMode.EXPANDED && _primaryTask.value == null) {
                    collapseIsland()
                }
            }
        }
    }

    fun markActiveCallsAnswered() {
        synchronized(activeTasks) {
            var changed = false
            for (i in activeTasks.indices) {
                val t = activeTasks[i]
                if (t is CallTask && t.isIncoming) {
                    activeTasks[i] = t.copy(isIncoming = false, durationSeconds = 0L)
                    changed = true
                }
            }
            if (changed) {
                sortAndRecomputeState()
            }
        }
    }

    private var liveTickerJob: Job? = null

    private fun hasTickableTaskLocked(): Boolean {
        return activeTasks.any { task ->
            (task is TimerTask && task.isRunning && (task.isStopwatch || task.remainingSeconds > 0L)) ||
                (task is CallTask && !task.isIncoming) ||
                (task is VoiceRecordingTask && task.isRecording)
        }
    }

    private fun syncLiveTickerLocked() {
        if (isRemoteUiProcess()) return
        val needsTicker = hasTickableTaskLocked()
        if (!needsTicker) {
            liveTickerJob?.cancel()
            liveTickerJob = null
            return
        }
        if (liveTickerJob?.isActive == true) return
        liveTickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                var shouldContinue = false
                var changed = false
                synchronized(activeTasks) {
                    for (i in activeTasks.indices) {
                        when (val t = activeTasks[i]) {
                            is TimerTask -> {
                                if (t.isRunning) {
                                    if (t.isStopwatch) {
                                        activeTasks[i] = t.copy(remainingSeconds = t.remainingSeconds + 1L)
                                        changed = true
                                        shouldContinue = true
                                    } else if (t.remainingSeconds > 0L) {
                                        activeTasks[i] = t.copy(remainingSeconds = t.remainingSeconds - 1L)
                                        changed = true
                                        if (t.remainingSeconds - 1L > 0L) shouldContinue = true
                                    }
                                }
                            }
                            is CallTask -> {
                                if (!t.isIncoming && t.isTimerRunning) {
                                    activeTasks[i] = t.copy(durationSeconds = t.durationSeconds + 1L)
                                    changed = true
                                    shouldContinue = true
                                }
                            }
                            is VoiceRecordingTask -> {
                                if (t.isRecording) {
                                    activeTasks[i] = t.copy(durationSeconds = t.durationSeconds + 1L)
                                    changed = true
                                    shouldContinue = true
                                }
                            }
                            else -> {}
                        }
                    }
                    if (changed) {
                        _primaryTask.value = activeTasks.getOrNull(0)
                        _secondaryTask.value = activeTasks.getOrNull(1)
                        _tertiaryTask.value = activeTasks.getOrNull(2)
                    }
                }
                if (!shouldContinue) break
            }
            liveTickerJob = null
        }
    }

    val foregroundPackage = MutableStateFlow<String?>(null)
    val isForegroundAppMatching = MutableStateFlow(false)

    /**
     * dynamicSpot Feature: Detect current foreground app to auto-hide the island
     * when looking at the originating app (e.g. YouTube Music, Spotify).
     */
    fun setForegroundPackage(pkg: String?) {
        if (foregroundPackage.value != pkg) {
            foregroundPackage.value = pkg
            checkForegroundMatch()
        }
    }

    private fun checkForegroundMatch() {
        val fg = foregroundPackage.value ?: run {
            isForegroundAppMatching.value = false
            return
        }
        val task = _primaryTask.value
        if (task == null) {
            isForegroundAppMatching.value = false
            return
        }
        val matches = when (task) {
            is MediaTask -> task.packageName.isNotEmpty() && task.packageName == fg
            is CallTask -> fg.contains("dialer") || fg.contains("telecom") || fg.contains("phone")
            is NavigationTask -> fg.contains("maps")
            is DeliveryRideTask -> task.packageName.isNotEmpty() && task.packageName == fg
            is TimerTask -> fg.contains("clock")
            is NotificationTask -> task.packageName.isNotEmpty() && task.packageName == fg
            else -> false
        }
        isForegroundAppMatching.value = matches
    }

    var alwaysShowAmbient: Boolean = false

    private var expandJob: Job? = null
    private var currentExpandTimeoutSeconds: Int? = null
    private val _isAutoExpanded = MutableStateFlow(false)
    val isAutoExpanded: StateFlow<Boolean> = _isAutoExpanded.asStateFlow()

    fun expandIsland(autoCollapseSeconds: Int? = null, isAutoExpanded: Boolean = false) {
        _isAutoExpanded.value = isAutoExpanded
        _islandMode.value = IslandMode.EXPANDED
        currentExpandTimeoutSeconds = autoCollapseSeconds
        if (!_isKeyboardInputActive.value) {
            scheduleExpandTimeout()
        } else {
            expandJob?.cancel()
            expandJob = null
        }
    }

    private fun scheduleExpandTimeout() {
        expandJob?.cancel()
        val seconds = currentExpandTimeoutSeconds
        if (seconds != null && seconds > 0) {
            expandJob = scope.launch {
                delay(seconds * 1000L)
                if (_islandMode.value == IslandMode.EXPANDED && !_isKeyboardInputActive.value) {
                    collapseIsland()
                }
            }
        }
    }

    fun collapseIsland() {
        _isAutoExpanded.value = false
        currentExpandTimeoutSeconds = null
        expandJob?.cancel()
        expandJob = null
        _isKeyboardInputActive.value = false
        recomputeMode()
    }

    /**
     * Sends an inline RemoteInput reply to WhatsApp, Telegram, Messages, etc.
     */
    fun sendInlineReply(
        context: android.content.Context,
        replyIntent: android.app.PendingIntent?,
        resultKey: String?,
        replyText: String
    ) {
        if (replyIntent == null || resultKey == null || replyText.isBlank()) return
        try {
            val intent = android.content.Intent()
            val bundle = android.os.Bundle()
            bundle.putCharSequence(resultKey, replyText)
            android.app.RemoteInput.addResultsToIntent(
                arrayOf(android.app.RemoteInput.Builder(resultKey).build()),
                intent,
                bundle
            )
            replyIntent.send(context, 0, intent)
            val current = _primaryTask.value
            if (current != null) {
                removeTask(current.id)
            }
            collapseIsland()
        } catch (e: Exception) {
            android.util.Log.e("DynamicIsland", "Error sending inline reply", e)
        }
    }

    private fun recomputeMode() {
        val count = activeTasks.size
        if (count == 0) {
            if (alwaysShowAmbient) {
                _islandMode.value = IslandMode.AMBIENT
                _primaryTask.value = AmbientTask()
            } else {
                _islandMode.value = IslandMode.HIDDEN
                _primaryTask.value = null
            }
        } else {
            _islandMode.value = when (count) {
                1 -> IslandMode.COLLAPSED_SINGLE
                2 -> IslandMode.COLLAPSED_SPLIT
                else -> IslandMode.COLLAPSED_TRIPPLE
            }
        }
    }

    // Automated Feature Test & Demo Runner
    private var demoJob: Job? = null
    val isDemoRunning = MutableStateFlow(false)
    val demoCurrentStep = MutableStateFlow("")

    fun startAutomatedDemo() {
        ipcContext?.let { ctx ->
            com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_START_DEMO)
            isDemoRunning.value = true
            remoteDemoPollJob?.cancel()
            remoteDemoPollJob = scope.launch {
                while (isActive) {
                    val res = com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_GET_STATE)
                    val running = res?.getBoolean(com.dynamicisland.app.bridge.IslandBridgeProvider.KEY_DEMO_RUNNING, false) ?: false
                    val step = res?.getString(com.dynamicisland.app.bridge.IslandBridgeProvider.KEY_DEMO_STEP) ?: ""
                    isDemoRunning.value = running
                    demoCurrentStep.value = step
                    if (!running) break
                    delay(400)
                }
            }
            return
        }
        demoJob?.cancel()
        demoJob = scope.launch {
            isDemoRunning.value = true
            try {
                clearAllTasks()
                collapseIsland()

                // 1. Ambient Notch Cover (Idle)
                demoCurrentStep.value = "1. Ambient Notch Mask (Idle)"
                delay(2200)

                // 2. Music Playing (Minimised) - Sparks by Coldplay
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "2. Music: Sparks - Coldplay (Minimised)"
                postTask(MediaTask(
                    title = "Sparks",
                    artist = "Coldplay",
                    isPlaying = true,
                    playbackPositionMs = 84000,
                    trackDurationMs = 228000,
                    packageName = "app.morphe.android.apps.youtube.music",
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 3. Music Playing (Expanded)
                demoCurrentStep.value = "3. Music: Sparks (Expanded Dotted Scrubber)"
                expandIsland()
                delay(4000)
                collapseIsland()
                delay(600)

                // 4. Incoming Call: Alex Rivera (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "4. Incoming Call: Alex Rivera (Minimised)"
                postTask(CallTask(
                    callerName = "Alex Rivera",
                    callerNumber = "+1 (555) 019-2834",
                    isIncoming = true,
                    isVoip = true,
                    appName = "Phone",
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 5. Incoming Call (Expanded)
                demoCurrentStep.value = "5. Incoming Call (Expanded Avatar Card)"
                expandIsland()
                delay(3800)
                collapseIsland()
                delay(600)

                // 6. Timer 03:27 (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "6. Timer: 03:27 (Minimised)"
                postTask(TimerTask(
                    label = "Timer",
                    remainingSeconds = 207,
                    totalSeconds = 300,
                    isRunning = true,
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 7. Timer (Expanded) - Nothing Dotted Ring
                demoCurrentStep.value = "7. Timer (Expanded Dotted Circular Ring)"
                expandIsland()
                delay(3800)
                collapseIsland()
                delay(600)

                // 8. Navigation (Minimised) - 200 m
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "8. Navigation: 200 m Turn Right"
                postTask(NavigationTask(
                    direction = NavDirection.TURN_RIGHT,
                    distanceText = "200 m",
                    instruction = "Turn right",
                    etaText = "12 min",
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 9. Navigation (Expanded)
                demoCurrentStep.value = "9. Navigation (Expanded Route Track)"
                expandIsland()
                delay(3600)
                collapseIsland()
                delay(600)

                // 10. Voice Recording 00:12 (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "10. Voice Recording (Minimised Wave)"
                postTask(VoiceRecordingTask(
                    durationSeconds = 12L,
                    isRecording = true,
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 11. Voice Recording (Expanded)
                demoCurrentStep.value = "11. Voice Recording (Expanded Card)"
                expandIsland()
                delay(3600)
                collapseIsland()
                delay(600)

                // 12. Charging 62% (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "12. Charging 62% (Minimised Arc)"
                postTask(ChargingAlert(
                    batteryPercent = 78,
                    isCharging = true,
                    isFastCharging = true,
                    wattage = "67W fast charging",
                    chargeTimeRemainingMs = 32 * 60_000L,
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 13. Charging 62% (Expanded) - Nothing Dot Ring + Bolt
                demoCurrentStep.value = "13. Charging 62% (Expanded Dot Ring)"
                expandIsland()
                delay(3800)
                collapseIsland()
                delay(600)

                // 14. Earbuds Connected: Nothing Ear (2) (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "14. Wireless Earbuds Connected"
                postTask(EarbudsTask(
                    deviceName = "Wireless Earbuds",
                    leftBattery = 90,
                    rightBattery = 80,
                    caseBattery = 60,
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 15. Earbuds Connected (Expanded) - Iconic Graphic + L/R/Case Pills
                demoCurrentStep.value = "15. Wireless Earbuds (Expanded)"
                expandIsland()
                delay(4000)
                collapseIsland()
                delay(600)

                // 16. Hotspot / Tethering 1 device (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "16. Hotspot (1 Device Connected)"
                postTask(HotspotTask(
                    connectedDevices = 1,
                    isEnabled = true,
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 17. Hotspot (Expanded) - Concentric Antenna Waves
                demoCurrentStep.value = "17. Hotspot (Expanded Concentric Dot Waves)"
                expandIsland()
                delay(3800)
                collapseIsland()
                delay(600)

                // 18. Video Playing / YouTube (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "18. YouTube Video Playing"
                postTask(MediaTask(
                    title = "Midnight Horizon (Official Video)",
                    artist = "YouTube",
                    isPlaying = true,
                    playbackPositionMs = 45000,
                    trackDurationMs = 180000,
                    packageName = "com.google.android.youtube",
                    autoDismissSeconds = null
                ))
                delay(3000)

                // 19. Silent Mode (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "19. Silent Mode On (Minimised)"
                postTask(RingerAlert(state = RingerState.SILENT, autoDismissSeconds = null))
                delay(2800)

                // 20. Silent Mode (Expanded)
                demoCurrentStep.value = "20. Silent Mode (Expanded Red Bell)"
                expandIsland()
                delay(3400)
                collapseIsland()
                delay(600)

                // 21. Face Unlock Alert (Scanning -> Apple Lock Morph to Unlocked)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "21. Face Unlock (Scanning -> Unlocked)"
                postTask(FaceUnlockAlert(isUnlocking = true, isError = false, autoDismissSeconds = null))
                delay(750)
                postTask(FaceUnlockAlert(isUnlocking = false, isError = false, autoDismissSeconds = null))
                delay(1850)

                // 21b. Fingerprint Unlock Alert
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "21b. Fingerprint Unlock"
                postTask(FaceUnlockAlert(isUnlocking = false, isError = false, autoDismissSeconds = null, unlockMethod = UnlockMethod.FINGERPRINT))
                delay(2200)

                // 22. Do Not Disturb (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "22. Do Not Disturb (Minimised)"
                postTask(DndAlert(isEnabled = true, autoDismissSeconds = null))
                delay(2200)
                demoCurrentStep.value = "22b. Do Not Disturb (Expanded)"
                expandIsland()
                delay(2800)
                collapseIsland()
                delay(500)

                // 23. Flight Mode (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "23. Flight Mode (Minimised)"
                postTask(FlightModeAlert(isEnabled = true, autoDismissSeconds = null))
                delay(2200)
                demoCurrentStep.value = "23b. Flight Mode (Expanded)"
                expandIsland()
                delay(2800)
                collapseIsland()
                delay(500)

                // 24. Bluetooth Connection (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "24. Bluetooth Connected (Minimised)"
                postTask(BluetoothAlert(deviceName = "WH-1000XM5", batteryPercent = 85, isConnected = true, autoDismissSeconds = null))
                delay(2200)
                demoCurrentStep.value = "24b. Bluetooth Connected (Expanded)"
                expandIsland()
                delay(2800)
                collapseIsland()
                delay(500)

                // 25. System Alert: Screenshot Saved (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "25. Screenshot Saved (Minimised)"
                postTask(ScreenshotAlert(autoDismissSeconds = null))
                delay(2200)
                demoCurrentStep.value = "25b. Screenshot Saved (Expanded)"
                expandIsland()
                delay(2800)
                collapseIsland()
                delay(500)

                // 26. Ongoing Call (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "26. Ongoing Call (Minimised)"
                postTask(CallTask(callerName = "Alex Rivera", callerNumber = "+1 555-438-9201", isIncoming = false, durationSeconds = 184, isMuted = false, isSpeakerOn = true, appName = "Phone", autoDismissSeconds = null))
                delay(2400)
                demoCurrentStep.value = "26b. Ongoing Call (Expanded)"
                expandIsland()
                delay(3000)
                collapseIsland()
                delay(500)

                // 27. Notification Message (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "27. Message Notification (Minimised)"
                postTask(NotificationTask(id = "demo_notif", title = "Maya Lin", message = "Hey! Are we still on for coffee at 5 PM?", packageName = "com.whatsapp", appName = "WhatsApp", accentColor = 0xFF25D366L, autoDismissSeconds = null))
                delay(2400)
                demoCurrentStep.value = "27b. Message Notification (Expanded)"
                expandIsland()
                delay(3200)
                collapseIsland()
                delay(500)

                // 28. Flashlight / Torch (Minimised + Expanded with Intensity Slider)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "28. Flashlight On (Minimised)"
                postTask(FlashlightAlert(isEnabled = true, autoDismissSeconds = null, strengthLevel = 3, maxStrengthLevel = 5))
                delay(2200)
                demoCurrentStep.value = "28b. Flashlight On (Expanded)"
                expandIsland()
                delay(3000)
                collapseIsland()
                delay(500)

                // 29. Wi-Fi Connected (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "29. Wi-Fi Connected (Minimised)"
                postTask(WifiAlert(isConnected = true, label = "Home 5G", autoDismissSeconds = null))
                delay(2200)
                demoCurrentStep.value = "29b. Wi-Fi Connected (Expanded)"
                expandIsland()
                delay(2800)
                collapseIsland()
                delay(500)

                // 30. File Transfer / Download Progress (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "30. Download Progress (Minimised)"
                postTask(ProgressTask(title = "System Update", progressPercent = 64, speedText = "42 MB/s · 1.2 GB of 1.9 GB", autoDismissSeconds = null))
                delay(2200)
                demoCurrentStep.value = "30b. Download Progress (Expanded)"
                expandIsland()
                delay(3000)
                collapseIsland()
                delay(500)

                // 31. Food Delivery Tracking (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "31. Food Delivery (Minimised)"
                postTask(DeliveryRideTask.demoFoodDelivery())
                delay(2400)
                demoCurrentStep.value = "31b. Food Delivery (Expanded)"
                expandIsland()
                delay(3200)
                collapseIsland()
                delay(500)

                // 32. Cab Ride Tracking (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "32. Cab Ride (Minimised)"
                postTask(DeliveryRideTask.demoCabRide())
                delay(2400)
                demoCurrentStep.value = "32b. Cab Ride (Expanded)"
                expandIsland()
                delay(3200)
                collapseIsland()
                delay(500)

                // 33. Quick Grocery Delivery (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "33. Grocery Delivery (Minimised)"
                postTask(DeliveryRideTask(id = "demo_grocery", kind = DeliveryRideKind.GROCERY_DELIVERY, appName = "Blinkit", title = "Order packed & out", statusText = "Rohan is 4 mins away", etaText = "4 min", progressPercent = 78, currentStageIndex = 2, stageLabels = listOf("Ordered", "Packed", "On way", "Arrived"), accentColor = 0xFF22C55EL, autoDismissSeconds = null))
                delay(2400)
                demoCurrentStep.value = "33b. Grocery Delivery (Expanded)"
                expandIsland()
                delay(3200)
                collapseIsland()
                delay(500)

                // 34. Parcel Delivery (Minimised + Expanded)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "34. Parcel Delivery (Minimised)"
                postTask(DeliveryRideTask(id = "demo_parcel", kind = DeliveryRideKind.PARCEL_DELIVERY, appName = "Amazon", title = "Out for delivery", statusText = "Arriving today by 2 PM", etaText = "Today", progressPercent = 72, currentStageIndex = 2, stageLabels = listOf("Ordered", "Shipped", "Out", "Delivered"), accentColor = 0xFF0A84FFL, autoDismissSeconds = null))
                delay(2400)
                demoCurrentStep.value = "34b. Parcel Delivery (Expanded)"
                expandIsland()
                delay(3200)
                collapseIsland()
                delay(500)

                // 35. Multiple Activities / Multi-task Stack (Minimised)
                clearAllTasks()
                collapseIsland()
                demoCurrentStep.value = "26. Multiple Activities Stack"
                postTask(MediaTask(
                    title = "Sparks",
                    artist = "Coldplay",
                    isPlaying = true,
                    packageName = "app.morphe.android.apps.youtube.music",
                    autoDismissSeconds = null
                ))
                postTask(TimerTask(
                    label = "Timer",
                    remainingSeconds = 207,
                    autoDismissSeconds = null
                ))
                postTask(NavigationTask(
                    direction = NavDirection.TURN_RIGHT,
                    distanceText = "200 m",
                    autoDismissSeconds = null
                ))
                delay(4000)

                // 27. Finished! Reset to Ambient
                demoCurrentStep.value = "Dynamic Dot Demo Complete!"
                clearAllTasks()
                collapseIsland()
                delay(1500)
                demoCurrentStep.value = ""
            } finally {
                isDemoRunning.value = false
            }
        }
    }

    fun stopAutomatedDemo() {
        ipcContext?.let { ctx ->
            remoteDemoPollJob?.cancel()
            com.dynamicisland.app.bridge.IslandBridgeClient.call(ctx, com.dynamicisland.app.bridge.IslandBridgeProvider.METHOD_STOP_DEMO)
            isDemoRunning.value = false
            demoCurrentStep.value = ""
            return
        }
        demoJob?.cancel()
        demoJob = null
        isDemoRunning.value = false
        demoCurrentStep.value = ""
        clearAllTasks()
        collapseIsland()
    }

    companion object {
        val instance: IslandStateManager by lazy { IslandStateManager() }
    }
}
