package com.dynamicisland.app.service

import android.Manifest
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.model.*
import com.dynamicisland.app.util.ClockNotificationKind
import com.dynamicisland.app.util.NotificationFilterHelper
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

class IslandNotificationListener : NotificationListenerService() {

    private val stateManager = IslandStateManager.instance
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaController: MediaController? = null
    private var mediaProgressJob: Job? = null
    private var activeCallNotification: StatusBarNotification? = null
    private var activeTimerNotification: StatusBarNotification? = null
    private var activeRecordingNotification: StatusBarNotification? = null
    private var activeHotspotNotification: StatusBarNotification? = null
    private val appIconCache = ConcurrentHashMap<String, Bitmap>()
    private val seenNotificationSignatures = ConcurrentHashMap<String, String>()
    private val dismissedNotificationPostTimes = ConcurrentHashMap<String, Long>()
    private val trackedKeyToTaskId = ConcurrentHashMap<String, String>()
    private val taskIdToNotificationKey = ConcurrentHashMap<String, String>()
    private val timerTotalSeconds = ConcurrentHashMap<String, Long>()
    private var dismissedMediaTrackKey: String? = null

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updateMediaState()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateMediaState()
        }
    }

    override fun onCreate() {
        super.onCreate()
        setupStateCallbacks()
        try {
            initMediaSessionManager()
        } catch (_: Exception) {}
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        initMediaSessionManager()
        try {
            // On service reconnect, only restore active ongoing tasks (Calls, Nav, Timers)
            // and record existing notifications so old shade notifications don't pop up as new alerts.
            activeNotifications?.forEach { sbn ->
                val cat = sbn.notification?.category
                if (cat == Notification.CATEGORY_CALL ||
                    cat == Notification.CATEGORY_NAVIGATION ||
                    cat == Notification.CATEGORY_ALARM ||
                    cat == Notification.CATEGORY_TRANSPORT
                ) {
                    onNotificationPosted(sbn)
                } else if (sbn.key != null) {
                    val extras = sbn.notification?.extras
                    val t = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
                    val m = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                    seenNotificationSignatures[sbn.key] = "${sbn.postTime}|$t|$m"
                }
            }
        } catch (e: Exception) {
            Log.w("DynamicIsland", "Error reading active notifications on connect", e)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(ComponentName(this, IslandNotificationListener::class.java))
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        mediaProgressJob?.cancel()
        activeMediaController?.unregisterCallback(mediaCallback)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val pkg = sbn.packageName

        // Ignore our own notifications
        if (pkg == packageName) return

        val config = try {
            com.dynamicisland.app.manager.SettingsRepository.getInstance(applicationContext).configFlow.value
        } catch (_: Exception) {
            com.dynamicisland.app.model.CutoutConfig()
        }

        // NOTE: Never call snoozeNotification() in onNotificationPosted() because unsnoozing
        // re-posts the notification every few seconds and triggers continuous chimes.
        val category = notification.category
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId else null
        var rawTitle = extractNotificationTitle(extras)
        var rawText = extractNotificationText(extras)
        val rawSubText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim() ?: ""
        val isOngoingFlag = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val hasChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val actionTitlesList = notification.actions?.mapNotNull { it.title?.toString() }.orEmpty()
        val maxProgress = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val hasProgress = maxProgress > 0 || category == Notification.CATEGORY_PROGRESS

        // Inspect custom RemoteViews (used by Google Clock Timer/Stopwatch & OEM Screen/Voice Recorders)
        val shouldInspectRemoteViews = (pkg.contains("clock", ignoreCase = true) ||
            pkg.contains("deskclock", ignoreCase = true) ||
            pkg.contains("recorder", ignoreCase = true) ||
            pkg == "com.android.systemui") &&
            (notification.contentView != null || notification.bigContentView != null)
        val remoteSnap = if (shouldInspectRemoteViews) {
            extractRemoteViewsSnapshot(pkg, notification)
        } else {
            RemoteViewsSnapshot()
        }
        if (rawTitle.isEmpty() && remoteSnap.texts.isNotEmpty()) {
            rawTitle = remoteSnap.texts.firstOrNull().orEmpty()
        }
        if (rawText.isEmpty() && remoteSnap.texts.size > 1) {
            rawText = remoteSnap.texts.drop(1).joinToString(" • ")
        }
        val effectiveChrono = hasChronometer || (remoteSnap.chronometerBaseMs != null)
        val nowMs = System.currentTimeMillis()
        val effectiveWhenMs = if (remoteSnap.chronometerBaseMs != null) {
            nowMs + (remoteSnap.chronometerBaseMs - SystemClock.elapsedRealtime())
        } else {
            notification.`when`
        }

        val mediaSessionToken = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
        }

        val clockKind = NotificationFilterHelper.classifyClockNotification(
            pkg = pkg,
            channelId = channelId,
            category = category,
            title = listOfNotNull(rawTitle, remoteSnap.chronometerText, notification.sortKey?.toString()).joinToString(" "),
            text = rawText,
            hasChronometer = effectiveChrono,
            actionTitles = actionTitlesList,
            nowMs = nowMs,
            whenMs = effectiveWhenMs
        )

        val isSystemLive = clockKind != ClockNotificationKind.NONE || NotificationFilterHelper.isSystemLiveActivity(
            pkg = pkg,
            category = category,
            channelId = channelId,
            title = rawTitle,
            text = rawText,
            hasMediaSession = mediaSessionToken != null,
            hasProgress = hasProgress,
            actionTitles = actionTitlesList
        )

        // dynamicSpot prefAppSelect: Filter app notifications to allowed apps,
        // while keeping system live activities (Calls, Timers, Maps, Media, Recordings) active.
        if (!isSystemLive && config.allowedPackages.isNotEmpty() && !config.allowedPackages.contains(pkg)) {
            Log.i("DynamicIsland", "Ignored $pkg (not in custom allowedPackages allowlist)")
            return
        }

        // dynamicSpot prefPopupLockscreen & prefIgnoreLocked: Check device lock state
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        val isLocked = km?.isKeyguardLocked ?: false
        if (isLocked && !config.showOnLockscreen) {
            return
        }

        // dynamicSpot prefIgnoreSensitive: Mask sensitive message contents on lockscreen
        val title = if (isLocked && config.hideSensitiveOnLockscreen && rawTitle.isNotEmpty()) "New Notification" else rawTitle
        val text = if (isLocked && config.hideSensitiveOnLockscreen && rawText.isNotEmpty()) "Unlock to view message content" else rawText

        // dynamicSpot prefIgnoreDnd: Ignore notifications suppressed by DND while still allowing Priority exceptions & live media
        if (config.ignoreDnd) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            val filter = nm?.currentInterruptionFilter ?: android.app.NotificationManager.INTERRUPTION_FILTER_ALL
            val ranking = Ranking()
            val hasRanking = try {
                currentRanking?.getRanking(sbn.key, ranking) == true
            } catch (_: Exception) {
                false
            }
            val matchesFilter = if (hasRanking) ranking.matchesInterruptionFilter() else true
            val isPeekSuppressed = if (hasRanking && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (ranking.suppressedVisualEffects and android.app.NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK) != 0
            } else {
                false
            }
            val isMediaTransport = category == Notification.CATEGORY_TRANSPORT || mediaSessionToken != null
            val shouldDropForDnd = NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = filter,
                isCallOrAlarm = category == Notification.CATEGORY_CALL || category == Notification.CATEGORY_ALARM || clockKind != ClockNotificationKind.NONE,
                isAlarm = category == Notification.CATEGORY_ALARM || clockKind != ClockNotificationKind.NONE,
                matchesInterruptionFilter = matchesFilter,
                isPeekSuppressed = isPeekSuppressed,
                isMediaTransport = isMediaTransport
            )
            if (shouldDropForDnd) {
                Log.i("DynamicIsland", "Ignored $pkg (suppressed by DND filter=$filter match=$matchesFilter peekSuppressed=$isPeekSuppressed)")
                return
            }
        }

        // dynamicSpot prefIgnoreOngoing: Ignore persistent background notifications, keeping live activities
        if (config.ignoreOngoing) {
            val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 || !sbn.isClearable
            if (isOngoing &&
                !isSystemLive &&
                category != Notification.CATEGORY_CALL &&
                category != Notification.CATEGORY_NAVIGATION &&
                category != Notification.CATEGORY_ALARM &&
                category != Notification.CATEGORY_TRANSPORT
            ) {
                return
            }
        }

        if (mediaSessionToken != null) {
            try {
                val controller = MediaController(this, mediaSessionToken)
                if (isIgnoredNewsController(controller)) {
                    Log.d("DynamicIsland", "Ignored Nothing News notification session token: $pkg")
                    return
                }
                Log.d("DynamicIsland", "Found media session token in notification from: $pkg")
                updateActiveController(controller)
                return
            } catch (e: Exception) {
                Log.w("DynamicIsland", "Failed to create MediaController from token for $pkg", e)
            }
        }

        // Any media / transport notification or session change: refresh media sessions immediately
        if (category == Notification.CATEGORY_TRANSPORT ||
            mediaSessionToken != null ||
            notification.actions?.any { it.title?.toString()?.matches(Regex("(?i)play|pause|next|prev|skip")) == true } == true ||
            pkg.contains("music") || pkg.contains("spotify") || pkg.contains("audio") || pkg.contains("youtube") || pkg.contains("sound")
        ) {
            refreshActiveSessions()
        }

        // 1. Phone / VoIP Call Notification (strictly active ringing/ongoing calls; excludes AI voice assistants & post-call summaries)
        val answerIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extras.getParcelable(Notification.EXTRA_ANSWER_INTENT, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable("android.answerIntent") as? PendingIntent
        }
        val declineIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extras.getParcelable(Notification.EXTRA_DECLINE_INTENT, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable("android.declineIntent") as? PendingIntent
        }
        val hangUpIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extras.getParcelable(Notification.EXTRA_HANG_UP_INTENT, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable("android.hangUpIntent") as? PendingIntent
        }

        val templateName = extras.getString(Notification.EXTRA_TEMPLATE) ?: ""
        val isCallStyle = templateName.contains("CallStyle", ignoreCase = true)
        val hasCallStyleExtras = answerIntent != null || hangUpIntent != null || declineIntent != null || isCallStyle
        val isCallNotification = NotificationFilterHelper.isPhoneOrVoipCall(
            pkg = pkg,
            category = category,
            title = rawTitle,
            text = rawText,
            actionTitles = actionTitlesList,
            hasCallStyleExtras = hasCallStyleExtras,
            isOngoing = isOngoingFlag
        )

        if (isCallNotification) {
            activeCallNotification = sbn
            val callTaskId = "call_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = callTaskId
            taskIdToNotificationKey[callTaskId] = sbn.key

            val telephonyCallState = getTelephonyCallStateSafe()
            val isIncomingByHeuristic = NotificationFilterHelper.isIncomingCallNotification(
                title = rawTitle,
                text = rawText,
                actionTitles = actionTitlesList,
                hasAnswerExtraIntent = answerIntent != null,
                isTelecomRinging = telephonyCallState == TelephonyManager.CALL_STATE_RINGING
            )
            val isIncoming = when (telephonyCallState) {
                TelephonyManager.CALL_STATE_RINGING -> true
                TelephonyManager.CALL_STATE_OFFHOOK -> {
                    // VoIP call might ring even if GSM isn't, or if this notification explicitly has answer intent
                    answerIntent != null || (isIncomingByHeuristic && !hasChronometer)
                }
                else -> isIncomingByHeuristic
            }

            val callPerson = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
            } else {
                null
            }
            val callerPhoto = callPerson?.icon?.loadDrawable(this)?.let { drawableToBitmap(it, 128) }
                ?: extractLargeAvatarBitmap(notification, extras)

            val callerDisplayName = callPerson?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: title.ifEmpty { rawText.takeIf { it.isNotEmpty() } ?: "Incoming Call" }
            val numberOrSubtitle = text.takeIf { !it.equals(callerDisplayName, ignoreCase = true) } ?: ""

            val nowMs = System.currentTimeMillis()
            val callStartWhen = notification.`when`
            val elapsedSec = if (!isIncoming && hasChronometer && callStartWhen in 1L..nowMs) {
                ((nowMs - callStartWhen) / 1000L).coerceIn(0L, 86400L)
            } else {
                0L
            }

            val existingCall = stateManager.findTask(callTaskId) as? CallTask
            val shouldAutoExpandIncoming = isIncoming && (existingCall == null || !existingCall.isIncoming)

            if (!isIncoming) {
                val lowerActs = actionTitlesList.map { it.lowercase() }
                val notifMuted = lowerActs.any { it.contains("unmute") }
                val notifSpeaker = lowerActs.any { it.contains("speaker off") || it.contains("turn off speaker") || it.contains("earpiece") }
                if (notifMuted || notifSpeaker) {
                    stateManager.setCallAudioState(
                        muted = notifMuted,
                        speakerOn = notifSpeaker,
                        onEarphone = !notifSpeaker && stateManager.isEarphoneConnected.value
                    )
                }
            }

            stateManager.postTask(
                CallTask(
                    id = callTaskId,
                    callerName = callerDisplayName,
                    callerNumber = numberOrSubtitle,
                    isIncoming = isIncoming,
                    isVoip = !pkg.contains("dialer", ignoreCase = true) && !pkg.contains("telecom", ignoreCase = true),
                    durationSeconds = elapsedSec,
                    appName = getAppName(pkg),
                    callerPhoto = callerPhoto
                )
            )
            if (shouldAutoExpandIncoming && !stateManager.isKeyboardInputActive.value) {
                stateManager.expandIsland(autoCollapseSeconds = null)
            }
            return
        } else {
            // If an active call notification was updated in-place into a post-call / missed-call summary, tear down the call pill immediately.
            val prevTaskId = trackedKeyToTaskId[sbn.key]
            if (prevTaskId != null && prevTaskId.startsWith("call_")) {
                trackedKeyToTaskId.remove(sbn.key)
                taskIdToNotificationKey.remove(prevTaskId)
                stateManager.removeTask(prevTaskId)
                if (sbn.id == activeCallNotification?.id) {
                    activeCallNotification = null
                }
            }
        }

        // 2. Navigation Notification (only active turn-by-turn navigation; normal Maps alerts fall through as NotificationTask)
        if (NotificationFilterHelper.isActiveNavigationNotification(
                pkg = pkg,
                category = category,
                channelId = channelId,
                isOngoing = isOngoingFlag,
                title = rawTitle,
                text = rawText,
                subText = rawSubText,
                actionTitles = actionTitlesList
            )
        ) {
            val direction = detectNavDirection(rawText, rawTitle)
            val navTaskId = "nav_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = navTaskId
            taskIdToNotificationKey[navTaskId] = sbn.key
            val distance = parseDistance(rawText, rawTitle)
            val eta = extractEtaText(rawSubText, rawText)
            val maxProg = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val curProg = extras.getInt(Notification.EXTRA_PROGRESS, 0)
            val progressPct = if (maxProg > 0) ((curProg * 100) / maxProg).coerceIn(0, 100) else null
            stateManager.postTask(
                NavigationTask(
                    id = navTaskId,
                    direction = direction,
                    distanceText = distance,
                    instruction = text.ifEmpty { title },
                    etaText = eta,
                    progressPercent = progressPct,
                    appName = getAppName(pkg)
                )
            )
            return
        } else {
            val prevTaskId = trackedKeyToTaskId[sbn.key]
            if (prevTaskId != null && prevTaskId.startsWith("nav_")) {
                trackedKeyToTaskId.remove(sbn.key)
                taskIdToNotificationKey.remove(prevTaskId)
                stateManager.removeTask(prevTaskId)
            }
        }

        // 3. Timer / Stopwatch Notification (upcoming alarms return NONE and fall through to normal Notification pill)
        if (clockKind == ClockNotificationKind.TIMER || clockKind == ClockNotificationKind.STOPWATCH) {
            activeTimerNotification = sbn
            val timerTaskId = "timer_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = timerTaskId
            taskIdToNotificationKey[timerTaskId] = sbn.key
            val sortKeyText = notification.sortKey?.toString().orEmpty()
            val combinedClockTexts = (listOf(title, text, rawSubText, remoteSnap.chronometerText.orEmpty(), sortKeyText) + remoteSnap.texts)
                .filter { it.isNotBlank() }
                .joinToString(" ")

            val isPaused = (actionTitlesList.any {
                it.contains("resume", ignoreCase = true) ||
                    (it.contains("start", ignoreCase = true) && !it.contains("restart", ignoreCase = true))
            } && actionTitlesList.none { it.contains("pause", ignoreCase = true) }) ||
                sortKeyText.contains("PAUSED", ignoreCase = true) ||
                combinedClockTexts.contains("paused", ignoreCase = true)

            val isStopwatch = clockKind == ClockNotificationKind.STOPWATCH
            val elapsedRt = SystemClock.elapsedRealtime()
            val existingTimer = stateManager.findTask(timerTaskId) as? TimerTask

            if (isStopwatch) {
                val elapsedFromChrono = if (!isPaused && remoteSnap.chronometerBaseMs != null && remoteSnap.chronometerBaseMs in 1L..elapsedRt) {
                    ((elapsedRt - remoteSnap.chronometerBaseMs) / 1000L).coerceIn(0L, 864000L)
                } else if (!isPaused && hasChronometer && notification.`when` in 1L..nowMs) {
                    ((nowMs - notification.`when`) / 1000L).coerceIn(0L, 864000L)
                } else {
                    null
                }
                val parsedTextElapsed = parseClockDurationFromTexts(
                    remoteSnap.chronometerText,
                    remoteSnap.texts,
                    listOf(title, text, rawSubText, extractSortKeyClockText(sortKeyText))
                )
                val elapsed = elapsedFromChrono
                    ?: parsedTextElapsed.takeIf { it > 0L }
                    ?: existingTimer?.remainingSeconds
                    ?: 0L

                val swLabel = remoteSnap.texts.firstOrNull {
                    it.isNotBlank() && !it.contains(":") && !it.equals("Paused", ignoreCase = true)
                } ?: title.takeIf { it.isNotEmpty() && !it.equals("Stopwatch", ignoreCase = true) }
                ?: "Stopwatch"

                stateManager.postTask(
                    TimerTask(
                        id = timerTaskId,
                        label = swLabel,
                        remainingSeconds = elapsed,
                        totalSeconds = 0L,
                        isRunning = !isPaused,
                        isStopwatch = true
                    )
                )
            } else {
                val remainingFromChrono = if (!isPaused && remoteSnap.chronometerBaseMs != null && remoteSnap.chronometerBaseMs > elapsedRt + 400L) {
                    ((remoteSnap.chronometerBaseMs - elapsedRt + 999L) / 1000L).coerceAtLeast(1L)
                } else if (!isPaused && hasChronometer && notification.`when` > nowMs + 400L) {
                    ((notification.`when` - nowMs + 999L) / 1000L).coerceAtLeast(1L)
                } else {
                    null
                }
                val parsedTextRemaining = parseClockDurationFromTexts(
                    remoteSnap.chronometerText,
                    remoteSnap.texts,
                    listOf(extractSortKeyClockText(sortKeyText), title, text, rawSubText)
                )
                val remaining = remainingFromChrono
                    ?: parsedTextRemaining.takeIf { it > 0L }
                    ?: existingTimer?.remainingSeconds
                    ?: 0L

                val sortKeyTotal = parseClockDurationFromTexts(null, emptyList(), listOf(extractSortKeyTotalText(sortKeyText)))
                val prevTotal = maxOf(timerTotalSeconds[timerTaskId] ?: 0L, sortKeyTotal)
                val total = maxOf(prevTotal, remaining).coerceAtLeast(1L)
                timerTotalSeconds[timerTaskId] = total

                val timerLabel = remoteSnap.texts.firstOrNull {
                    it.isNotBlank() && !it.contains(":") && !it.equals("Paused", ignoreCase = true)
                } ?: title.ifEmpty { "Timer" }

                stateManager.postTask(
                    TimerTask(
                        id = timerTaskId,
                        label = timerLabel,
                        remainingSeconds = remaining,
                        totalSeconds = total,
                        isRunning = !isPaused,
                        isStopwatch = false
                    )
                )
            }
            return
        }

        // 3a. SystemUI Screenshot Alert
        val combinedMetaLower = "$title $text $rawSubText ${channelId.orEmpty()}".lowercase()
        if ((pkg == "com.android.systemui" || pkg.contains("screenshot", ignoreCase = true)) &&
            combinedMetaLower.contains("screenshot") &&
            !combinedMetaLower.contains("screen record")
        ) {
            val thumb = extractBigPictureBitmap(extras) ?: extractLargeAvatarBitmap(notification, extras)
            if (shouldEmitSystemEvent("screenshot_${sbn.id}", 1500L) || thumb != null) {
                stateManager.postTask(ScreenshotAlert(thumbnail = thumb, autoDismissSeconds = 4L))
            }
            return
        }

        // 3aa. Track SystemUI / Settings Hotspot Notification for "Turn off" action & connected device count
        if ((pkg == "com.android.systemui" || pkg == "com.android.settings") &&
            combinedMetaLower.contains("hotspot")
        ) {
            activeHotspotNotification = sbn
            val deviceCount = Regex("""(\d+)\s+device""", RegexOption.IGNORE_CASE)
                .find("$title $text $rawSubText")
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (deviceCount != null) {
                stateManager.postTask(HotspotTask(connectedDevices = deviceCount, isEnabled = true))
            }
            return
        }

        // 3b. Voice / Screen Recording Notification (Voice Recorder, Nothing Recorder, Screen Recorder)
        val combinedRecText = (listOf(title, text, rawSubText, remoteSnap.chronometerText.orEmpty()) + remoteSnap.texts).joinToString(" ")
        val isRecorderPkg = pkg.contains("recorder", ignoreCase = true) ||
            pkg.contains("screenrecord", ignoreCase = true) ||
            (pkg == "com.android.systemui" &&
                (combinedRecText.contains("record", ignoreCase = true) ||
                    channelId?.contains("record", ignoreCase = true) == true ||
                    actionTitlesList.any { it.contains("stop", ignoreCase = true) }))
        val isCompletedNotice = combinedRecText.contains("saved", ignoreCase = true) ||
            combinedRecText.contains("tap to view", ignoreCase = true) ||
            combinedRecText.contains("ready to view", ignoreCase = true)
        if (isRecorderPkg && !isCompletedNotice) {
            activeRecordingNotification = sbn
            val recTaskId = "rec_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = recTaskId
            taskIdToNotificationKey[recTaskId] = sbn.key
            val elapsedRt = SystemClock.elapsedRealtime()
            val isPaused = (actionTitlesList.any { it.contains("resume", ignoreCase = true) } &&
                actionTitlesList.none { it.contains("pause", ignoreCase = true) }) ||
                combinedRecText.contains("paused", ignoreCase = true)
            val elapsed = when {
                !isPaused && remoteSnap.chronometerBaseMs != null && remoteSnap.chronometerBaseMs in 1L..elapsedRt ->
                    ((elapsedRt - remoteSnap.chronometerBaseMs) / 1000L).coerceIn(0L, 86400L)
                !isPaused && hasChronometer && notification.`when` in 1L..nowMs ->
                    ((nowMs - notification.`when`) / 1000L).coerceIn(0L, 86400L)
                else -> parseClockDurationFromTexts(remoteSnap.chronometerText, remoteSnap.texts, listOf(title, text))
            }
            stateManager.postTask(
                VoiceRecordingTask(
                    id = recTaskId,
                    durationSeconds = elapsed,
                    isRecording = !isPaused
                )
            )
            return
        }

        // 4. Progress Notification (Downloads, QuickShare, Play Store, Uber/Swiggy delivery)
        val currentProgress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val isGroupSummaryProgress = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (maxProgress > 0 && !isGroupSummaryProgress) {
            val pct = ((currentProgress * 100) / maxProgress).coerceIn(0, 100)
            val isCompleted = currentProgress >= maxProgress
            val progressTaskId = "progress_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = progressTaskId
            taskIdToNotificationKey[progressTaskId] = sbn.key
            stateManager.postTask(
                ProgressTask(
                    id = progressTaskId,
                    title = title.ifEmpty { getAppName(pkg) },
                    progressPercent = pct,
                    speedText = text.ifEmpty { rawSubText },
                    autoDismissSeconds = if (isCompleted) 4L else null
                )
            )
            return
        }

        // 5. General & Messaging Notifications from any allowed app
        if (title.isNotEmpty() || text.isNotEmpty()) {
            val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            val importance = try {
                val ranking = Ranking()
                if (currentRanking?.getRanking(sbn.key, ranking) == true) {
                    ranking.importance
                } else {
                    NotificationManager.IMPORTANCE_DEFAULT
                }
            } catch (_: Exception) {
                NotificationManager.IMPORTANCE_DEFAULT
            }
            val signature = "${sbn.postTime}|$title|$text"
            val prevSignature = seenNotificationSignatures[sbn.key]
            val dismissedAt = dismissedNotificationPostTimes[sbn.key]
            val isPreviouslyDismissed = dismissedAt != null && sbn.postTime <= dismissedAt
            val ageMs = (System.currentTimeMillis() - sbn.postTime).coerceAtLeast(0L)

            if (NotificationFilterHelper.shouldIgnoreGeneralNotification(
                    isGroupSummary = isGroupSummary,
                    importance = importance,
                    isOnlyAlertOnce = (notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0,
                    isLocalOnly = (notification.flags and Notification.FLAG_LOCAL_ONLY) != 0,
                    ageMs = ageMs,
                    isAlreadySeenKey = prevSignature != null,
                    isSameSignature = prevSignature == signature,
                    isPreviouslyDismissed = isPreviouslyDismissed
                )
            ) {
                return
            }
            if (isPreviouslyDismissed) return

            dismissedNotificationPostTimes.remove(sbn.key)
            seenNotificationSignatures[sbn.key] = signature

            var replyIntent: android.app.PendingIntent? = null
            var replyResultKey: String? = null
            var replyLabel: String? = null
            val actionItems = mutableListOf<NotificationActionItem>()

            notification.actions?.forEach { action ->
                action.remoteInputs?.forEach { ri ->
                    if (ri.resultKey != null && replyIntent == null) {
                        replyIntent = action.actionIntent
                        replyResultKey = ri.resultKey
                        replyLabel = ri.label?.toString()
                    }
                }
                if (action.title != null) {
                    actionItems.add(NotificationActionItem(action.title.toString(), action.actionIntent))
                }
            }

            val rawLargeIcon = extractLargeAvatarBitmap(notification, extras)
            val appIcon = extractAppIconBitmap(pkg, notification)
            val largeIcon = if (com.dynamicisland.app.util.NotificationIconHelper.areBitmapsVisuallySimilar(rawLargeIcon, appIcon)) {
                null
            } else {
                rawLargeIcon
            }
            val accentColor = extractNotificationAccentColor(notification, appIcon)

            val bigPicture = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap
            }

            val timeoutSec = if (config.pillTimeoutSeconds > 0) config.pillTimeoutSeconds.toLong() else null
            val msgTaskId = "msg_${sbn.key.hashCode()}"
            trackedKeyToTaskId[sbn.key] = msgTaskId
            taskIdToNotificationKey[msgTaskId] = sbn.key

            val task = NotificationTask(
                id = msgTaskId,
                title = title.ifEmpty { getAppName(pkg) },
                message = text,
                packageName = pkg,
                appName = getAppName(pkg),
                accentColor = accentColor,
                appIcon = appIcon,
                largeIcon = largeIcon,
                bigPicture = bigPicture,
                contentIntent = notification.contentIntent,
                replyActionIntent = replyIntent,
                replyResultKey = replyResultKey,
                replyLabel = replyLabel,
                actions = actionItems,
                timestamp = System.currentTimeMillis(),
                autoDismissSeconds = timeoutSec
            )
            stateManager.postTask(task)
            if (NotificationFilterHelper.shouldAutoExpandPackage(
                    autoExpandEnabled = config.autoExpandNotifications,
                    autoExpandAllApps = config.autoExpandAllApps,
                    autoExpandPackages = config.autoExpandPackages,
                    packageName = pkg
                ) && !stateManager.isKeyboardInputActive.value
            ) {
                stateManager.expandIsland(autoCollapseSeconds = if (config.expandedTimeoutSeconds > 0) config.expandedTimeoutSeconds else null)
            }
        }
        reconcileWithNotificationPanel()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        val id = sbn.id
        seenNotificationSignatures.remove(sbn.key)
        dismissedNotificationPostTimes.remove(sbn.key)
        trackedKeyToTaskId.remove(sbn.key)?.let { taskId ->
            taskIdToNotificationKey.remove(taskId)
            timerTotalSeconds.remove(taskId)
            stateManager.removeTask(taskId)
        }
        if (sbn.id == activeCallNotification?.id) {
            activeCallNotification = null
        }
        if (sbn.id == activeTimerNotification?.id) {
            activeTimerNotification = null
        }
        if (sbn.id == activeRecordingNotification?.id) {
            activeRecordingNotification = null
        }
        if (sbn.id == activeHotspotNotification?.id) {
            activeHotspotNotification = null
        }
        timerTotalSeconds.remove("timer_$id")
        stateManager.removeTask("call_$id")
        stateManager.removeTask("nav_$id")
        stateManager.removeTask("timer_$id")
        stateManager.removeTask("rec_$id")
        stateManager.removeTask("progress_$id")
        stateManager.removeTask("msg_$id")
        stateManager.removeTask("msg_${sbn.key.hashCode()}")
        reconcileWithNotificationPanel()
    }

    private fun reconcileWithNotificationPanel() {
        val currentPanel = try {
            activeNotifications
        } catch (_: Exception) {
            null
        } ?: return
        val activeKeys = currentPanel.mapTo(HashSet(currentPanel.size)) { it.key }
        val staleEntries = trackedKeyToTaskId.entries.filter { (key, _) -> !activeKeys.contains(key) }
        staleEntries.forEach { (key, taskId) ->
            trackedKeyToTaskId.remove(key)
            taskIdToNotificationKey.remove(taskId)
            seenNotificationSignatures.remove(key)
            stateManager.removeTask(taskId)
        }
    }

    private fun initMediaSessionManager() {
        try {
            mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val component = ComponentName(this, IslandNotificationListener::class.java)
            mediaSessionManager?.addOnActiveSessionsChangedListener({ controllers ->
                Log.d("DynamicIsland", "Active media sessions changed: count = ${controllers?.size}")
                updateActiveController(findBestController(controllers))
            }, component)

            // Initial controller check
            val controllers = mediaSessionManager?.getActiveSessions(component)
            Log.d("DynamicIsland", "Initial media controllers found: count = ${controllers?.size}")
            updateActiveController(findBestController(controllers))
        } catch (e: SecurityException) {
            Log.w("DynamicIsland", "SecurityException initializing MediaSessionManager", e)
        }
    }

    private fun isNothingNews(controller: MediaController?): Boolean {
        if (controller == null) return false
        val pkg = controller.packageName?.lowercase() ?: ""
        val title = controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.lowercase() ?: ""
        return pkg.contains("hearthstone") || pkg.contains("nothing.news") || title.contains("news reporter")
    }

    private fun isIgnoredNewsController(controller: MediaController?): Boolean {
        if (controller == null) return false
        if (!isNothingNews(controller)) return false
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        // Nothing News should ONLY be shown if actively playing.
        // When paused/stopped/idle, ignore it completely so island is idle!
        return !isPlaying
    }

    private fun findBestController(controllers: List<MediaController>?): MediaController? {
        if (controllers.isNullOrEmpty()) return null

        // Filter out Nothing News if not actively playing
        val validControllers = controllers.filterNot { isIgnoredNewsController(it) }
        if (validControllers.isEmpty()) return null

        // 1. Prioritize actively playing controller
        val playing = validControllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        if (playing != null) {
            Log.d("DynamicIsland", "Selected actively PLAYING media controller: ${playing.packageName}")
            return playing
        }

        // 2. Controller with metadata and non-zero duration (paused or buffering)
        val withMeta = validControllers.firstOrNull {
            val s = it.playbackState?.state
            (s == PlaybackState.STATE_PAUSED || s == PlaybackState.STATE_BUFFERING) && it.metadata != null
        }
        if (withMeta != null) {
            Log.d("DynamicIsland", "Selected PAUSED controller with metadata: ${withMeta.packageName}")
            return withMeta
        }

        // 3. Any controller with metadata
        return validControllers.firstOrNull { it.metadata != null } ?: validControllers.firstOrNull()
    }

    private fun refreshActiveSessions() {
        try {
            val component = ComponentName(this, IslandNotificationListener::class.java)
            val controllers = mediaSessionManager?.getActiveSessions(component)
            val best = findBestController(controllers)
            if (best != null) {
                updateActiveController(best)
            } else {
                // No active or valid media session
                if (activeMediaController != null) {
                    activeMediaController?.unregisterCallback(mediaCallback)
                    activeMediaController = null
                    stateManager.removeTask("media_task")
                    mediaProgressJob?.cancel()
                }
            }
        } catch (e: Exception) {
            Log.w("DynamicIsland", "Could not refresh active media sessions", e)
        }
    }

    private fun updateActiveController(controller: MediaController?) {
        if (controller == null || isIgnoredNewsController(controller)) return
        if (activeMediaController?.sessionToken == controller.sessionToken) {
            updateMediaState()
            return
        }
        activeMediaController?.unregisterCallback(mediaCallback)
        activeMediaController = controller
        activeMediaController?.registerCallback(mediaCallback)
        Log.i("DynamicIsland", "Bound active MediaController: ${controller.packageName}")
        updateMediaState()
    }

    private fun updateMediaState() {
        val controller = activeMediaController
        if (controller == null || isIgnoredNewsController(controller)) {
            stateManager.removeTask("media_task")
            mediaProgressJob?.cancel()
            if (controller != null && isIgnoredNewsController(controller)) {
                activeMediaController?.unregisterCallback(mediaCallback)
                activeMediaController = null
                refreshActiveSessions()
            }
            return
        }

        val metadata = controller.metadata
        val playbackState = controller.playbackState
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING
        val state = playbackState?.state ?: PlaybackState.STATE_NONE

        if ((state == PlaybackState.STATE_NONE || state == PlaybackState.STATE_STOPPED) && !isPlaying) {
            stateManager.removeTask("media_task")
            mediaProgressJob?.cancel()
            return
        }

        // Fallback extraction from notification if metadata is not yet populated
        var fallbackTitle: String? = null
        var fallbackArtist: String? = null
        var fallbackBitmap: Bitmap? = null
        if (metadata == null) {
            try {
                val matchingSbn = activeNotifications?.firstOrNull { it.packageName == controller.packageName }
                matchingSbn?.notification?.let { notif ->
                    fallbackTitle = notif.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                    fallbackArtist = notif.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                    fallbackBitmap = notif.getLargeIcon()?.loadDrawable(this)?.let { drawable ->
                        if (drawable is android.graphics.drawable.BitmapDrawable) drawable.bitmap else null
                    }
                }
            } catch (_: Exception) {}
        }

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: fallbackTitle
            ?: "Now Playing"
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: fallbackArtist
            ?: "Playing"
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val position = playbackState?.position ?: 0L
        val artBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: fallbackBitmap

        val accentColor = extractAccentColor(artBitmap)
        val mediaKey = "${controller.packageName}|$title|$artist|$isPlaying"
        if (dismissedMediaTrackKey == mediaKey) {
            return
        }
        if (!isPlaying && dismissedMediaTrackKey?.startsWith("${controller.packageName}|$title|$artist|") == true) {
            return
        }
        dismissedMediaTrackKey = null

        val task = MediaTask(
            packageName = controller.packageName ?: "",
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            playbackPositionMs = position,
            trackDurationMs = duration,
            albumArt = artBitmap,
            accentColor = accentColor
        )
        stateManager.postTask(task)

        // Keep position updated while playing
        if (isPlaying) {
            startMediaProgressTracking(controller)
        } else {
            mediaProgressJob?.cancel()
        }
    }

    private fun extractAccentColor(bitmap: Bitmap?): Long? {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null
        return try {
            val w = bitmap.width
            val h = bitmap.height
            val samples = intArrayOf(
                bitmap.getPixel(w / 2, h / 2),
                bitmap.getPixel(w / 4, h / 4),
                bitmap.getPixel((w * 3) / 4, h / 4),
                bitmap.getPixel(w / 4, (h * 3) / 4),
                bitmap.getPixel((w * 3) / 4, (h * 3) / 4)
            )
            var bestColor = samples[0]
            var maxChroma = -1f
            val hsv = FloatArray(3)
            for (color in samples) {
                android.graphics.Color.colorToHSV(color, hsv)
                val saturation = hsv[1]
                val value = hsv[2]
                if (value in 0.20f..0.98f && saturation > maxChroma) {
                    maxChroma = saturation
                    bestColor = color
                }
            }
            (bestColor.toLong() and 0xFFFFFFFFL) or 0xFF000000L
        } catch (_: Exception) {
            null
        }
    }

    private fun startMediaProgressTracking(controller: MediaController) {
        mediaProgressJob?.cancel()
        mediaProgressJob = scope.launch {
            while (isActive) {
                delay(1000)
                if (activeMediaController?.sessionToken != controller.sessionToken) break
                val pbState = controller.playbackState
                if (pbState?.state != PlaybackState.STATE_PLAYING) break
                val current = stateManager.primaryTask.value as? MediaTask
                if (current != null && current.isPlaying) {
                    val pos = pbState.position
                    stateManager.postTask(current.copy(playbackPositionMs = pos))
                }
            }
        }
    }

    private fun setupStateCallbacks() {
        stateManager.onTaskDismissedByUser = { task ->
            when (task) {
                is MediaTask -> {
                    dismissedMediaTrackKey = "${task.packageName}|${task.title}|${task.artist}|${task.isPlaying}"
                    mediaProgressJob?.cancel()
                }
                else -> {
                    taskIdToNotificationKey.remove(task.id)?.let { sbnKey ->
                        dismissedNotificationPostTimes[sbnKey] = System.currentTimeMillis()
                    }
                }
            }
        }

        stateManager.onMediaPlayPauseToggle = {
            activeMediaController?.let { controller ->
                val state = controller.playbackState?.state
                if (state == PlaybackState.STATE_PLAYING) {
                    controller.transportControls?.pause()
                } else {
                    controller.transportControls?.play()
                }
            }
        }

        stateManager.onMediaNext = {
            activeMediaController?.transportControls?.skipToNext()
        }

        stateManager.onMediaPrevious = {
            activeMediaController?.transportControls?.skipToPrevious()
        }

        stateManager.onMediaSeek = { positionMs ->
            activeMediaController?.transportControls?.seekTo(positionMs)
        }

        stateManager.onMediaStop = {
            activeMediaController?.let { controller ->
                try {
                    controller.transportControls?.stop()
                    controller.transportControls?.pause()
                } catch (_: Exception) {}
            }
            mediaProgressJob?.cancel()
        }

        stateManager.onCallHangup = {
            var handled = false
            activeCallNotification?.let { sbn ->
                val extras = sbn.notification?.extras
                val declineIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    extras?.getParcelable(Notification.EXTRA_DECLINE_INTENT, PendingIntent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    extras?.getParcelable("android.declineIntent") as? PendingIntent
                }
                val hangUpIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    extras?.getParcelable(Notification.EXTRA_HANG_UP_INTENT, PendingIntent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    extras?.getParcelable("android.hangUpIntent") as? PendingIntent
                }
                val actions = sbn.notification?.actions
                val actionIntent = actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("decline") || t.contains("hang") || t.contains("reject") || t.contains("end") || t.contains("disconnect")
                }?.actionIntent

                val pi = declineIntent ?: hangUpIntent ?: actionIntent ?: actions?.firstOrNull()?.actionIntent
                if (pi != null && sendPendingIntentCompat(pi)) {
                    handled = true
                }
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
                try {
                    val tm = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    @Suppress("DEPRECATION")
                    if (tm?.endCall() == true) {
                        handled = true
                    }
                } catch (_: Exception) {}
            }
            if (handled) {
                stateManager.removeAllCallTasks()
                activeCallNotification = null
            }
        }

        stateManager.onCallAnswer = {
            var handled = false
            activeCallNotification?.let { sbn ->
                val extras = sbn.notification?.extras
                val answerIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    extras?.getParcelable(Notification.EXTRA_ANSWER_INTENT, PendingIntent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    extras?.getParcelable("android.answerIntent") as? PendingIntent
                }
                val actions = sbn.notification?.actions
                val actionIntent = actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("answer") || t.contains("accept") || t.contains("pick")
                }?.actionIntent

                val pi = answerIntent ?: actionIntent
                if (pi != null && sendPendingIntentCompat(pi)) {
                    handled = true
                }
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
                try {
                    val tm = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    @Suppress("DEPRECATION")
                    tm?.acceptRingingCall()
                    handled = true
                } catch (_: Exception) {}
            }
            if (handled) {
                stateManager.markActiveCallsAnswered()
            }
        }

        stateManager.onTimerToggle = {
            activeTimerNotification?.let { sbn ->
                val actions = sbn.notification?.actions
                val toggleAction = actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("pause") || t.contains("resume") || (t.contains("start") && !t.contains("restart"))
                }
                toggleAction?.actionIntent?.let { sendPendingIntentCompat(it) }
            }
        }

        stateManager.onTimerCancel = {
            activeTimerNotification?.let { sbn ->
                val actions = sbn.notification?.actions
                val cancelAction = actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("cancel") || t.contains("stop") || t.contains("dismiss") || t.contains("delete") || t.contains("reset")
                }
                cancelAction?.actionIntent?.let { sendPendingIntentCompat(it) }
                try {
                    cancelNotification(sbn.key)
                } catch (_: Exception) {}
                stateManager.removeTask("timer_${sbn.id}")
            }
        }

        stateManager.onCallNotificationMute = {
            var handled = false
            activeCallNotification?.notification?.actions?.firstOrNull { action ->
                val t = action.title?.toString()?.lowercase() ?: ""
                t.contains("mute") || t.contains("unmute")
            }?.actionIntent?.let { pi ->
                if (sendPendingIntentCompat(pi)) {
                    handled = true
                }
            }
            handled
        }

        stateManager.onCallNotificationSpeaker = {
            var handled = false
            activeCallNotification?.notification?.actions?.firstOrNull { action ->
                val t = action.title?.toString()?.lowercase() ?: ""
                t.contains("speaker") || t.contains("audio") || t.contains("earpiece")
            }?.actionIntent?.let { pi ->
                if (sendPendingIntentCompat(pi)) {
                    handled = true
                }
            }
            handled
        }

        stateManager.onRecordingStop = {
            activeRecordingNotification?.let { sbn ->
                val stopAction = sbn.notification?.actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    (t.contains("stop") || t.contains("save") || t.contains("finish") || t.contains("done") || t.contains("end")) &&
                        !t.contains("start")
                }
                stopAction?.actionIntent?.let { sendPendingIntentCompat(it) }
                try {
                    cancelNotification(sbn.key)
                } catch (_: Exception) {}
                stateManager.removeTask("rec_${sbn.id}")
            }
        }

        stateManager.onRecordingToggle = {
            activeRecordingNotification?.let { sbn ->
                val toggleAction = sbn.notification?.actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("pause") || t.contains("resume")
                }
                toggleAction?.actionIntent?.let { sendPendingIntentCompat(it) }
            }
        }

        stateManager.onHotspotNotificationTurnOff = {
            var handled = false
            activeHotspotNotification?.notification?.actions?.firstOrNull { action ->
                val t = action.title?.toString()?.lowercase() ?: ""
                t.contains("turn off") || t.contains("off") || t.contains("stop") || t.contains("disable")
            }?.actionIntent?.let { pi ->
                if (sendPendingIntentCompat(pi)) {
                    handled = true
                }
            }
            handled
        }

        stateManager.onAppLaunchRequest = { pkg ->
            Log.d("DynamicIsland", "onAppLaunchRequest: $pkg")
            try {
                val optionsBundle = if (Build.VERSION.SDK_INT >= 34) {
                    android.app.ActivityOptions.makeBasic().apply {
                        setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    }.toBundle()
                } else null

                // If active media controller matches this package and has sessionActivity, use it!
                val sessionIntent = if (activeMediaController != null && (pkg.isEmpty() || activeMediaController?.packageName == pkg)) {
                    activeMediaController?.sessionActivity
                } else null

                if (sessionIntent != null) {
                    try {
                        if (optionsBundle != null) {
                            sessionIntent.send(this, 0, null, null, null, null, optionsBundle)
                        } else {
                            sessionIntent.send()
                        }
                        Log.d("DynamicIsland", "Launched app via sessionActivity PendingIntent")
                    } catch (e: Exception) {
                        launchAppPackage(pkg)
                    }
                } else {
                    launchAppPackage(pkg)
                }
            } catch (e: Exception) {
                Log.e("DynamicIsland", "Failed to launch app for pkg: $pkg", e)
            }
        }
    }

    private fun launchAppPackage(pkg: String) {
        val optionsBundle = if (Build.VERSION.SDK_INT >= 34) {
            android.app.ActivityOptions.makeBasic().apply {
                setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }.toBundle()
        } else null

        if (pkg.isNotEmpty()) {
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                startActivity(launchIntent, optionsBundle)
                return
            }
        }
        try {
            val dialIntent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(dialIntent, optionsBundle)
        } catch (_: Exception) {}
    }

    private fun getAppName(packageName: String): String {
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    private fun extractNotificationTitle(extras: Bundle): String {
        return extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: ""
    }

    private fun extractNotificationText(extras: Bundle): String {
        try {
            val messages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            }
            val latestMsg = (messages?.lastOrNull() as? Bundle)?.getCharSequence("text")?.toString()?.trim()
            if (!latestMsg.isNullOrEmpty()) return latestMsg
        } catch (_: Exception) {}

        try {
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }

            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            val lastLine = lines?.lastOrNull { !it.isNullOrBlank() }?.toString()?.trim()
            if (!lastLine.isNullOrEmpty()) return lastLine

            return extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim() ?: ""
        } catch (_: Exception) {
            return ""
        }
    }

    private fun extractLargeAvatarBitmap(notification: Notification, extras: Bundle): Bitmap? {
        try {
            // 1. Modern Icon API (handles AdaptiveIcon / MessagingStyle avatars on Android 11+)
            notification.getLargeIcon()?.loadDrawable(this)?.let { drawable ->
                drawableToBitmap(drawable, 128)?.let { return it }
            }

            // 2. Deprecated Bitmap extra fallback
            val extraBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_LARGE_ICON, Bitmap::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
            }
            toSafeSoftwareBitmap(extraBitmap)?.let { return it }

            // 3. MessagingStyle sender Person icon
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                val lastBundle = messages?.lastOrNull() as? Bundle
                val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lastBundle?.getParcelable("sender_person", Person::class.java)
                        ?: extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON, Person::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    (lastBundle?.getParcelable("sender_person") as? Person)
                        ?: (@Suppress("DEPRECATION") extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON) as? Person)
                }
                person?.icon?.loadDrawable(this)?.let { drawable ->
                    drawableToBitmap(drawable, 128)?.let { return it }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    private fun toSafeSoftwareBitmap(bitmap: Bitmap?): Bitmap? {
        if (bitmap == null || bitmap.isRecycled) return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractAppIconBitmap(packageName: String, notification: Notification): Bitmap? {
        appIconCache[packageName]?.let { return it }
        try {
            val appDrawable = packageManager.getApplicationIcon(packageName)
            val bmp = drawableToBitmap(appDrawable, 96)
            if (bmp != null) {
                appIconCache[packageName] = bmp
                return bmp
            }
        } catch (_: Exception) {}
        return try {
            notification.smallIcon?.loadDrawable(this)?.let { drawableToBitmap(it, 64) }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractNotificationAccentColor(notification: Notification, appIcon: Bitmap?): Long? {
        if (notification.color != Notification.COLOR_DEFAULT && notification.color != 0) {
            return (notification.color.toLong() and 0xFFFFFFFFL) or 0xFF000000L
        }
        return extractAccentColor(appIcon)
    }

    private fun drawableToBitmap(drawable: Drawable, maxSizePx: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                return toSafeSoftwareBitmap(drawable.bitmap)
            }
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
            val scale = minOf(maxSizePx.toFloat() / maxOf(w, h), 1f)
            val targetW = (w * scale).toInt().coerceAtLeast(1)
            val targetH = (h * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, targetW, targetH)
            drawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun detectNavDirection(text: String, title: String): NavDirection {
        val combined = "$text $title".lowercase()
        return when {
            combined.contains("slight left") -> NavDirection.TURN_SLIGHT_LEFT
            combined.contains("slight right") -> NavDirection.TURN_SLIGHT_RIGHT
            combined.contains("left") -> NavDirection.TURN_LEFT
            combined.contains("right") -> NavDirection.TURN_RIGHT
            combined.contains("roundabout") -> NavDirection.ROUNDABOUT
            combined.contains("u-turn") -> NavDirection.U_TURN
            combined.contains("arrive") || combined.contains("destination") -> NavDirection.DESTINATION
            else -> NavDirection.STRAIGHT
        }
    }

    private fun sendPendingIntentCompat(pi: PendingIntent): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                val optionsBundle = ActivityOptions.makeBasic().apply {
                    setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                }.toBundle()
                pi.send(this, 0, null, null, null, null, optionsBundle)
            } else {
                pi.send()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getTelephonyCallStateSafe(): Int {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return TelephonyManager.CALL_STATE_IDLE
        }
        return try {
            val tm = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            @Suppress("DEPRECATION")
            tm?.callState ?: TelephonyManager.CALL_STATE_IDLE
        } catch (_: Exception) {
            TelephonyManager.CALL_STATE_IDLE
        }
    }

    private fun parseDistance(text: String, title: String): String {
        val regex = Regex("""\b(\d+(?:\.\d+)?\s*(?:m|km|ft|mi|yd|yards|meters))\b""", RegexOption.IGNORE_CASE)
        val match = regex.find("$title $text")
        return match?.value?.trim() ?: ""
    }

    private fun extractEtaText(subText: String, text: String): String {
        if (subText.isNotEmpty()) {
            return subText
        }
        val etaMatch = Regex("""\b(\d+\s*(?:min|hr|h)\b(?:\s*\d+\s*min)?(?:\s*·[^·\n]+)?)""", RegexOption.IGNORE_CASE).find(text)
        return etaMatch?.value?.trim() ?: ""
    }

    private fun parseRemainingSecondsOrZero(text: String): Long {
        val colonMatch = Regex("""(\d+):(\d{2})(?::(\d{2}))?""").find(text)
        if (colonMatch != null) {
            val g1 = colonMatch.groupValues[1].toLongOrNull() ?: 0L
            val g2 = colonMatch.groupValues[2].toLongOrNull() ?: 0L
            val g3 = colonMatch.groupValues[3].toLongOrNull()
            return if (g3 != null) g1 * 3600 + g2 * 60 + g3 else g1 * 60 + g2
        }
        return 0L
    }

    private fun parseRemainingSeconds(text: String): Long {
        val parsed = parseRemainingSecondsOrZero(text)
        if (parsed > 0L) return parsed
        val hMatch = Regex("""(\d+)\s*h""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val mMatch = Regex("""(\d+)\s*m""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val sMatch = Regex("""(\d+)\s*s""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return hMatch * 3600 + mMatch * 60 + sMatch
    }

    private data class RemoteViewsSnapshot(
        val texts: List<String> = emptyList(),
        val chronometerBaseMs: Long? = null,
        val chronometerIsCountDown: Boolean? = null,
        val chronometerText: String? = null
    )

    private fun extractRemoteViewsSnapshot(pkg: String, notification: Notification): RemoteViewsSnapshot {
        val rv = notification.bigContentView ?: notification.contentView ?: return RemoteViewsSnapshot()
        return try {
            val pkgContext = createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
            val root = rv.apply(pkgContext, FrameLayout(this))
            val texts = mutableListOf<String>()
            var chronoBase: Long? = null
            var chronoCountDown: Boolean? = null
            var chronoText: String? = null
            val queue = ArrayDeque<View>()
            queue.add(root)
            while (queue.isNotEmpty()) {
                val v = queue.removeFirst()
                when (v) {
                    is Chronometer -> {
                        chronoBase = v.base
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            chronoCountDown = v.isCountDown
                        }
                        val t = v.text?.toString()?.trim()
                        if (!t.isNullOrEmpty()) chronoText = t
                    }
                    is TextView -> {
                        if (v.visibility == View.VISIBLE) {
                            val t = v.text?.toString()?.trim()
                            if (!t.isNullOrEmpty() && !texts.contains(t)) {
                                texts.add(t)
                            }
                        }
                    }
                    is ViewGroup -> {
                        for (i in 0 until v.childCount) {
                            queue.addLast(v.getChildAt(i))
                        }
                    }
                }
            }
            RemoteViewsSnapshot(
                texts = texts,
                chronometerBaseMs = chronoBase,
                chronometerIsCountDown = chronoCountDown,
                chronometerText = chronoText
            )
        } catch (_: Exception) {
            RemoteViewsSnapshot()
        }
    }

    private fun extractSortKeyClockText(sortKey: String): String {
        // Google Clock encodes live remaining in sortKey like "...|Σ0:01:30|Δ0:00:00|⏳0:01:30"
        val rem = Regex("""⏳\s*([0-9:]+)""").find(sortKey)?.groupValues?.getOrNull(1)
        if (!rem.isNullOrEmpty()) return rem
        return sortKey
    }

    private fun extractSortKeyTotalText(sortKey: String): String {
        return Regex("""Σ\s*([0-9:]+)""").find(sortKey)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun parseClockDurationFromTexts(
        chronoText: String?,
        remoteTexts: List<String>,
        fallbacks: List<String>
    ): Long {
        if (!chronoText.isNullOrBlank()) {
            val v = parseRemainingSecondsOrZero(chronoText)
            if (v > 0L) return v
        }
        for (txt in remoteTexts) {
            val v = parseRemainingSecondsOrZero(txt)
            if (v > 0L) return v
        }
        for (txt in fallbacks) {
            val v = parseRemainingSeconds(txt)
            if (v > 0L) return v
        }
        return 0L
    }

    private fun extractBigPictureBitmap(extras: Bundle): Bitmap? {
        return try {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap
            }
            toSafeSoftwareBitmap(raw)
        } catch (_: Exception) {
            null
        }
    }

    private val systemEventTimestamps = ConcurrentHashMap<String, Long>()
    private fun shouldEmitSystemEvent(key: String, windowMs: Long): Boolean {
        val now = System.currentTimeMillis()
        val prev = systemEventTimestamps[key]
        if (prev != null && now - prev < windowMs) return false
        systemEventTimestamps[key] = now
        return true
    }
}
