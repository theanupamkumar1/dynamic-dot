package com.dynamicisland.app.service

import android.Manifest
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import android.os.Handler
import android.os.Looper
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
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.model.*
import com.dynamicisland.app.util.ClockNotificationKind
import com.dynamicisland.app.util.DeliveryRideParser
import com.dynamicisland.app.util.NativeHeadsUpHelper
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
    private val activeTimerNotifications = ConcurrentHashMap<String, StatusBarNotification>()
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

    private val channelSyncReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NativeHeadsUpHelper.ACTION_SYNC_HEADS_UP_CHANNELS) {
                val cfg = try {
                    com.dynamicisland.app.manager.SettingsRepository.getInstance(applicationContext).configFlow.value
                } catch (_: Exception) {
                    com.dynamicisland.app.model.CutoutConfig()
                }
                val forceRestoreAll = intent.getBooleanExtra(NativeHeadsUpHelper.EXTRA_FORCE_RESTORE_ALL, false)
                val hidePopups = if (intent.hasExtra(NativeHeadsUpHelper.EXTRA_HIDE_NATIVE_POPUPS)) {
                    intent.getBooleanExtra(NativeHeadsUpHelper.EXTRA_HIDE_NATIVE_POPUPS, false)
                } else {
                    cfg.blockNativeHeadsUp
                }
                scope.launch(Dispatchers.IO) {
                    if (forceRestoreAll && !hidePopups) {
                        NativeHeadsUpHelper.restoreDefaultHeadsUpChannels(this@IslandNotificationListener)
                    } else {
                        NativeHeadsUpHelper.syncAllPackagesHeadsUpChannels(
                            this@IslandNotificationListener,
                            hidePopups
                        )
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        setupStateCallbacks()
        try {
            val filter = IntentFilter(NativeHeadsUpHelper.ACTION_SYNC_HEADS_UP_CHANNELS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(channelSyncReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(channelSyncReceiver, filter)
            }
        } catch (_: Exception) {}
        try {
            initMediaSessionManager()
        } catch (_: Exception) {}
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        initMediaSessionManager()
        try {
            val cfg = com.dynamicisland.app.manager.SettingsRepository.getInstance(applicationContext).configFlow.value
            if (cfg.blockNativeHeadsUp &&
                NativeHeadsUpHelper.hasCompanionDeviceAssociation(applicationContext)
            ) {
                scope.launch(Dispatchers.IO) {
                    NativeHeadsUpHelper.syncAllPackagesHeadsUpChannels(
                        this@IslandNotificationListener,
                        true
                    )
                }
            }
        } catch (_: Exception) {}
        try {
            // On service reconnect, only restore active ongoing tasks (Calls, Nav, Timers)
            // and record existing notifications so old shade notifications don't pop up as new alerts.
            activeNotifications?.forEach { sbn ->
                val cat = sbn.notification?.category
                val extras = sbn.notification?.extras
                val t = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
                val m = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                val sub = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: ""
                val shortCrit = extras?.getCharSequence("android.shortCriticalText")?.toString() ?: ""
                val maxProg = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
                val isOngoingNotif = ((sbn.notification?.flags ?: 0) and Notification.FLAG_ONGOING_EVENT) != 0
                val isLiveDelivery = DeliveryRideParser.isDeliveryOrRideNotification(
                    pkg = sbn.packageName,
                    channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) sbn.notification?.channelId else null,
                    category = cat,
                    isOngoing = isOngoingNotif,
                    hasProgress = maxProg > 0 || cat == Notification.CATEGORY_PROGRESS,
                    title = t,
                    text = m,
                    subText = sub,
                    shortCriticalText = shortCrit
                )
                if (cat == Notification.CATEGORY_CALL ||
                    cat == Notification.CATEGORY_NAVIGATION ||
                    cat == Notification.CATEGORY_ALARM ||
                    cat == Notification.CATEGORY_TRANSPORT ||
                    isLiveDelivery
                ) {
                    onNotificationPosted(sbn)
                } else if (sbn.key != null) {
                    seenNotificationSignatures[sbn.key] = "${sbn.postTime}|$t|$m"
                }
            }
        } catch (e: Exception) {
            Log.w("DynamicIsland", "Error reading active notifications on connect", e)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            NativeHeadsUpHelper.syncAllPackagesHeadsUpChannels(this, false)
        } catch (_: Exception) {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(ComponentName(this, IslandNotificationListener::class.java))
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        try {
            NativeHeadsUpHelper.syncAllPackagesHeadsUpChannels(this, false)
        } catch (_: Exception) {}
        super.onDestroy()
        try {
            unregisterReceiver(channelSyncReceiver)
        } catch (_: Exception) {}
        scope.cancel()
        mediaProgressJob?.cancel()
        activeMediaController?.unregisterCallback(mediaCallback)
    }

    override fun onNotificationChannelModified(
        pkg: String?,
        user: android.os.UserHandle?,
        channel: android.app.NotificationChannel?,
        modificationType: Int
    ) {
        super.onNotificationChannelModified(pkg, user, channel, modificationType)
        if (pkg == null || user == null || channel == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            channel.importance >= NotificationManager.IMPORTANCE_HIGH
        ) {
            val cfg = try {
                com.dynamicisland.app.manager.SettingsRepository.getInstance(applicationContext).configFlow.value
            } catch (_: Exception) {
                null
            } ?: return
            if (cfg.blockNativeHeadsUp) {
                NativeHeadsUpHelper.downgradeChannelIfNeeded(this, pkg, user, channel)
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val pkg = sbn.packageName

        // Ignore our own notifications
        if (pkg == packageName) return

        // Ignore Android group summary containers (e.g. Google Clock Timer + Stopwatch summary)
        // so grouped child activities do not spawn an extra stuck/blank duplicate pill.
        val isGroupSummaryFlag = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (isGroupSummaryFlag) {
            trackedKeyToTaskId.remove(sbn.key)?.let { prevId ->
                taskIdToNotificationKey.remove(prevId)
                timerTotalSeconds.remove(prevId)
                stateManager.removeTask(prevId)
            }
            return
        }

        if (!com.dynamicisland.app.manager.SettingsRepository.getInstance(applicationContext).isServiceActiveFlow.value) return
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
        val shortCriticalText = extras.getCharSequence("android.shortCriticalText")?.toString()?.trim().orEmpty()
        val isOngoingFlag = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val hasChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val actionTitlesList = notification.actions?.mapNotNull { it.title?.toString() }.orEmpty()
        val maxProgress = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val hasProgress = maxProgress > 0 ||
            category == Notification.CATEGORY_PROGRESS ||
            extras.containsKey("android.progressSegments")

        // Inspect custom RemoteViews (used by Clock, OEM Recorders, Nav, and Delivery/Ride live trackers)
        val shouldInspectRemoteViews = (pkg.contains("clock", ignoreCase = true) ||
            pkg.contains("deskclock", ignoreCase = true) ||
            pkg.contains("recorder", ignoreCase = true) ||
            pkg == "com.android.systemui" ||
            pkg.contains("tethering", ignoreCase = true) ||
            pkg == "com.google.android.apps.maps" ||
            pkg == "com.waze" ||
            DeliveryRideParser.isDeliveryOrRidePackage(pkg)) &&
            (notification.contentView != null || notification.bigContentView != null || notification.headsUpContentView != null)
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
            whenMs = effectiveWhenMs,
            isGroupSummary = isGroupSummaryFlag
        )

        val isSystemLive = clockKind != ClockNotificationKind.NONE || NotificationFilterHelper.isSystemLiveActivity(
            pkg = pkg,
            category = category,
            channelId = channelId,
            title = rawTitle,
            text = rawText,
            hasMediaSession = mediaSessionToken != null,
            hasProgress = hasProgress || (remoteSnap.progressPercent != null),
            actionTitles = actionTitlesList,
            isOngoing = isOngoingFlag,
            subText = rawSubText,
            extraTexts = remoteSnap.texts,
            shortCriticalText = shortCriticalText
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
            val isOngoingLiveActivity = isSystemLive && isOngoingFlag
            val shouldDropForDnd = NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = filter,
                isCallOrAlarm = category == Notification.CATEGORY_CALL || category == Notification.CATEGORY_ALARM || clockKind != ClockNotificationKind.NONE,
                isAlarm = category == Notification.CATEGORY_ALARM || clockKind != ClockNotificationKind.NONE,
                matchesInterruptionFilter = matchesFilter,
                isPeekSuppressed = isPeekSuppressed,
                isMediaTransport = isMediaTransport,
                isOngoingLiveActivity = isOngoingLiveActivity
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
            val isTeamsApp = pkg.contains("teams", ignoreCase = true)
            if (!isTeamsApp && !com.dynamicisland.app.manager.SettingsRepository.getInstance(this).configFlow.value.enableCalls) return
            activeCallNotification = sbn
            stateManager.removeTask("mic_recording_task")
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
            val callAppIcon = if (isTeamsApp) extractAppIconBitmap(pkg, notification) else null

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
                val hasUnmuteAction = lowerActs.any { it.contains("unmute") || it.contains("turn on mic") || it.contains("mic on") }
                val hasMuteAction = lowerActs.any { (it.contains("mute") && !it.contains("unmute")) || it.contains("turn off mic") || it.contains("mic off") }
                val notifSpeaker = lowerActs.any { it.contains("speaker off") || it.contains("turn off speaker") || it.contains("earpiece") }
                if (hasUnmuteAction || hasMuteAction || notifSpeaker) {
                    val resolvedMuted = when {
                        hasUnmuteAction -> true
                        hasMuteAction -> false
                        else -> stateManager.isCallMuted.value
                    }
                    stateManager.setCallAudioState(
                        muted = resolvedMuted,
                        speakerOn = if (notifSpeaker) true else stateManager.isCallSpeakerOn.value,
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
                    isTimerRunning = !isIncoming && (hasChronometer || isTeamsApp),
                    appName = getAppName(pkg),
                    callerPhoto = callerPhoto,
                    appIcon = callAppIcon,
                    packageName = pkg,
                    accentColor = if (isTeamsApp) 0xFF7B83EBL else null
                )
            )
            if (shouldAutoExpandIncoming && !stateManager.isKeyboardInputActive.value) {
                // Incoming calls stay in compact pill so they don't collide with native/Truecaller UI; tap to expand.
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
        val navBody = extractNotificationBodyWithoutSubText(extras).ifEmpty {
            if (pkg == "com.google.android.apps.maps" || pkg == "com.waze") {
                remoteSnap.texts.drop(1).joinToString(" · ")
            } else {
                ""
            }
        }
        if (NotificationFilterHelper.isActiveNavigationNotification(
                pkg = pkg,
                category = category,
                channelId = channelId,
                isOngoing = isOngoingFlag,
                title = rawTitle,
                text = navBody,
                subText = rawSubText,
                actionTitles = actionTitlesList
            )
        ) {
            val parsedNav = NotificationFilterHelper.parseNavigationData(
                rawTitle = rawTitle,
                rawBody = navBody,
                rawSubText = rawSubText,
                shortCriticalText = shortCriticalText,
                remoteTexts = remoteSnap.texts
            )
            val navTaskId = "nav_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = navTaskId
            taskIdToNotificationKey[navTaskId] = sbn.key
            val maxProg = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val curProg = extras.getInt(Notification.EXTRA_PROGRESS, 0)
            val progressPct = if (maxProg > 0) ((curProg * 100) / maxProg).coerceIn(0, 100) else null
            val rawLargeNavIcon = extractLargeAvatarBitmap(notification, extras)
            val appIcon = extractAppIconBitmap(pkg, notification)
            val maneuverBitmap = if (rawLargeNavIcon != null &&
                !com.dynamicisland.app.util.NotificationIconHelper.areBitmapsVisuallySimilar(rawLargeNavIcon, appIcon)
            ) {
                rawLargeNavIcon
            } else {
                null
            }
            val tintManeuverWhite = com.dynamicisland.app.util.NotificationIconHelper.isTransparentMonochromeMask(maneuverBitmap)
            stateManager.postTask(
                NavigationTask(
                    id = navTaskId,
                    direction = parsedNav.direction,
                    distanceText = parsedNav.distanceText,
                    instruction = parsedNav.instruction,
                    etaText = parsedNav.etaText,
                    progressPercent = progressPct,
                    appName = getAppName(pkg),
                    maneuverBitmap = maneuverBitmap,
                    tintManeuverWhite = tintManeuverWhite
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
            activeTimerNotifications[timerTaskId] = sbn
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
                // Guard against phantom 0:00 placeholder/summary notifications lacking any active
                // chronometer or parsed stopwatch time (e.g., OEM Clock group shells).
                if (existingTimer == null &&
                    !effectiveChrono &&
                    parsedTextElapsed == 0L &&
                    (isPaused || actionTitlesList.isEmpty())
                ) {
                    trackedKeyToTaskId.remove(sbn.key)
                    taskIdToNotificationKey.remove(timerTaskId)
                    return
                }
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

        // 3aa. Track SystemUI / Settings / Tethering Hotspot Notification for live connected device count
        val isHotspotPackage = pkg == "com.android.systemui" ||
            pkg == "com.android.settings" ||
            pkg.contains("tethering", ignoreCase = true) ||
            pkg == "android"
        if (isHotspotPackage && (combinedMetaLower.contains("hotspot") || combinedMetaLower.contains("tether"))) {
            activeHotspotNotification = sbn
            val searchSpace = (listOf(title, text, extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty(), rawSubText) + remoteSnap.texts).joinToString(" ")
            val deviceCount = when {
                Regex("""\bno\s+(?:devices?|clients?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(searchSpace) -> 0
                else -> Regex("""(\d+)\s*(?:/\d+\s*)?(?:devices?|clients?|connected|users?)""", RegexOption.IGNORE_CASE)
                    .find(searchSpace)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: Regex("""(?:connected|devices?)\s*[:\-]\s*(\d+)""", RegexOption.IGNORE_CASE)
                        .find(searchSpace)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            if (deviceCount != null || (stateManager.findTask("hotspot_task") as? HotspotTask)?.connectedDevices == null) {
                stateManager.postTask(HotspotTask(connectedDevices = deviceCount ?: 0, isEnabled = true))
            }
            return
        }

        // 3b. Voice / Screen Recording Notification (Voice Recorder, Nothing Recorder, Screen Recorder)
        val combinedRecText = (listOf(title, text, rawSubText, remoteSnap.chronometerText.orEmpty()) + remoteSnap.texts).joinToString(" ")
        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val isSavedGroup = sbn.groupKey?.contains("saved", ignoreCase = true) == true ||
            sbn.tag?.contains("saved", ignoreCase = true) == true
        val isOngoingOrFgs = (notification.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0
        val isRecorderPkg = pkg.contains("recorder", ignoreCase = true) ||
            pkg.contains("screenrecord", ignoreCase = true) ||
            (pkg == "com.android.systemui" &&
                (combinedRecText.contains("record", ignoreCase = true) ||
                    channelId?.contains("record", ignoreCase = true) == true ||
                    actionTitlesList.any { it.contains("stop", ignoreCase = true) }))
        val isCompletedNotice = combinedRecText.contains("saved", ignoreCase = true) ||
            combinedRecText.contains("tap to view", ignoreCase = true) ||
            combinedRecText.contains("ready to view", ignoreCase = true)
        if (isRecorderPkg && (isCompletedNotice || isGroupSummary || isSavedGroup)) {
            if (sbn.id == activeRecordingNotification?.id || sbn.key == activeRecordingNotification?.key) {
                activeRecordingNotification = null
                stateManager.removeTask("rec_${sbn.id}")
            }
        }
        val canTrackSystemUiRec = pkg != "com.android.systemui" || isOngoingOrFgs ||
            actionTitlesList.any { it.contains("stop", ignoreCase = true) }
        if (isRecorderPkg && !isCompletedNotice && !isGroupSummary && !isSavedGroup && canTrackSystemUiRec) {
            activeRecordingNotification = sbn
            val recTaskId = "rec_${sbn.id}"
            trackedKeyToTaskId[sbn.key] = recTaskId
            taskIdToNotificationKey[recTaskId] = sbn.key
            stateManager.removeTask("mic_recording_task")
            val elapsedRt = SystemClock.elapsedRealtime()
            val hasVisibleResume = remoteSnap.visibleViewNames.any { it.contains("resume", ignoreCase = true) }
            val hasVisiblePause = remoteSnap.visibleViewNames.any { it.contains("pause", ignoreCase = true) }
            val isPaused = (actionTitlesList.any { it.contains("resume", ignoreCase = true) } &&
                actionTitlesList.none { it.contains("pause", ignoreCase = true) }) ||
                (hasVisibleResume && !hasVisiblePause) ||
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

        // 3b. Live Delivery & Cab / Ride Tracking (Swiggy, Zomato, Blinkit, Zepto, Uber, Ola, Rapido, Amazon)
        val currentProgress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val isGroupSummaryProgress = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val effectiveProgPct: Int? = when {
            maxProgress > 0 -> ((currentProgress * 100) / maxProgress).coerceIn(0, 100)
            remoteSnap.progressPercent != null -> remoteSnap.progressPercent
            else -> null
        }
        var api36ProgressPct: Int? = null
        var api36ShortCriticalText = ""
        var isApi36PromotedLiveUpdate = false
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                isApi36PromotedLiveUpdate = notification.hasPromotableCharacteristics()
                api36ShortCriticalText = notification.shortCriticalText?.toString()?.trim().orEmpty()
                val recoveredStyle = Notification.Builder.recoverBuilder(applicationContext, notification).style
                if (recoveredStyle is Notification.ProgressStyle) {
                    val segTotal = recoveredStyle.progressSegments.sumOf { it.length }
                    val maxVal = maxOf(segTotal, recoveredStyle.progressMax)
                    if (maxVal > 0) {
                        api36ProgressPct = ((recoveredStyle.progress * 100) / maxVal).coerceIn(0, 100)
                    }
                }
            } catch (_: Exception) {}
        }
        val effectiveShortCritical = api36ShortCriticalText.ifBlank { shortCriticalText }
        val effectiveProgPct2: Int? = api36ProgressPct ?: effectiveProgPct
        val isDeliveryOrRide = !isGroupSummaryProgress && (
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = pkg,
                channelId = channelId,
                category = category,
                isOngoing = isOngoingFlag,
                hasProgress = hasProgress || effectiveProgPct2 != null,
                title = title,
                text = text,
                subText = rawSubText,
                extraTexts = remoteSnap.texts,
                shortCriticalText = effectiveShortCritical
            ) || (isApi36PromotedLiveUpdate && api36ProgressPct != null)
        )
        if (isDeliveryOrRide) {
            val deliveryTaskId = "delivery_$pkg"
            if (DeliveryRideParser.isSecondaryPinReminder(title, text, hasProgress || effectiveProgPct2 != null)) {
                val existing = stateManager.findTask(deliveryTaskId) as? DeliveryRideTask
                if (existing != null && existing.otpOrCodeText.isBlank()) {
                    val pinText = DeliveryRideParser.extractPinCode("$title $text ${remoteSnap.texts.joinToString(" ")}")
                    if (pinText.isNotEmpty()) {
                        stateManager.postTask(existing.copy(otpOrCodeText = pinText))
                    }
                }
                return
            }
            trackedKeyToTaskId[sbn.key] = deliveryTaskId
            taskIdToNotificationKey[deliveryTaskId] = sbn.key
            val appName = getAppName(pkg)
            val appIcon = extractAppIconBitmap(pkg, notification)
            val parsed = DeliveryRideParser.parseDeliveryRide(
                pkg = pkg,
                appName = appName,
                rawTitle = title,
                rawBody = text,
                rawSubText = rawSubText,
                extraTexts = remoteSnap.texts,
                shortCriticalText = effectiveShortCritical,
                rawProgressPercent = effectiveProgPct2
            )
            val notifAccent = extractNotificationAccentColor(notification, appIcon)
            val finalAccent = notifAccent ?: parsed.accentColorHex
            val primaryAction = notification.actions?.firstOrNull { act ->
                val actTitle = act.title?.toString()?.trim().orEmpty()
                act.actionIntent != null &&
                    actTitle.isNotEmpty() &&
                    !actTitle.contains("dismiss", ignoreCase = true) &&
                    !actTitle.contains("mute", ignoreCase = true) &&
                    !actTitle.contains("mark as read", ignoreCase = true) &&
                    (act.remoteInputs == null || act.remoteInputs.isEmpty())
            }
            stateManager.postTask(
                DeliveryRideTask(
                    id = deliveryTaskId,
                    kind = parsed.kind,
                    packageName = pkg,
                    appName = appName,
                    title = parsed.title,
                    statusText = parsed.statusText,
                    etaText = parsed.etaText,
                    otpOrCodeText = parsed.otpOrCodeText,
                    progressPercent = parsed.progressPercent,
                    currentStageIndex = parsed.currentStageIndex,
                    stageLabels = parsed.stageLabels,
                    isCompleted = parsed.isCompleted,
                    accentColor = finalAccent,
                    appIcon = appIcon,
                    contentIntent = notification.contentIntent,
                    actionTitle = primaryAction?.title?.toString()?.trim().orEmpty(),
                    actionIntent = primaryAction?.actionIntent,
                    autoDismissSeconds = if (parsed.isCompleted) 5L else null
                )
            )
            return
        }

        // 4. Generic Progress Notification (Downloads, QuickShare, Play Store, file transfers)
        val isIndeterminateProgress = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if ((maxProgress > 0 || remoteSnap.progressPercent != null) && !isGroupSummaryProgress && !isIndeterminateProgress) {
            val pct = effectiveProgPct ?: 0
            val isCompleted = pct >= 100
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

        // 4b. Google Play Services Fast Pair / Earbuds battery notifications -> route to BluetoothAlert (and respect enableBluetooth)
        val gmsChannel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId.orEmpty() else ""
        val isFastPairEarbuds = pkg == "com.google.android.gms" && (
            gmsChannel.contains("fast_pair", ignoreCase = true) ||
                gmsChannel.contains("nearby", ignoreCase = true) ||
                Regex("""\b(left|right|case)\s+\d{1,3}%""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
                (Regex("""\b(buds|pods|earbuds|airpods|headset|headphones|neckband)\b""", RegexOption.IGNORE_CASE).containsMatchIn("$title $text") && text.contains("%"))
            )
        if (isFastPairEarbuds) {
            if (!config.enableBluetooth) return
            val eventTime = maxOf(sbn.postTime, notification.`when`)
            val sig = "$eventTime|$title|$text"
            if (seenNotificationSignatures[sbn.key] == sig) return
            seenNotificationSignatures[sbn.key] = sig
            val leftPct = Regex("""\bleft\s+(\d{1,3})%""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
            val rightPct = Regex("""\bright\s+(\d{1,3})%""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
            val casePct = Regex("""\bcase\s+(\d{1,3})%""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
            val overallPct = listOfNotNull(leftPct, rightPct).minOrNull()
                ?: Regex("""(\d{1,3})%""").find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
            stateManager.removeTask("bluetooth_alert")
            stateManager.postTask(
                EarbudsTask(
                    deviceName = title.ifBlank { "Earbuds" },
                    leftBattery = leftPct,
                    rightBattery = rightPct,
                    caseBattery = casePct,
                    overallBattery = overallPct,
                    isConnected = true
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
            val eventTime = maxOf(sbn.postTime, notification.`when`)
            val signature = "$eventTime|$title|$text"
            val prevSignature = seenNotificationSignatures[sbn.key]
            val dismissedAt = dismissedNotificationPostTimes[sbn.key]
            val isPreviouslyDismissed = dismissedAt != null && eventTime <= dismissedAt
            val ageMs = (System.currentTimeMillis() - eventTime).coerceAtLeast(0L)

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
                Log.d("DynamicIsland", "Filtered general notification pkg=$pkg summary=$isGroupSummary imp=$importance ageMs=$ageMs prevDismissed=$isPreviouslyDismissed")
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

            val bigPicture = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap
            }
            val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
            val isChatNotification = category == Notification.CATEGORY_MESSAGE ||
                template.contains("MessagingStyle", ignoreCase = true) ||
                replyIntent != null ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && (
                    extras.containsKey(Notification.EXTRA_MESSAGES) ||
                        extras.containsKey(Notification.EXTRA_MESSAGING_PERSON)
                    ))
            val rawLargeIcon = if (isChatNotification && (bigPicture == null || template.contains("MessagingStyle", ignoreCase = true))) {
                extractLargeAvatarBitmap(notification, extras)
            } else {
                null
            }
            val appIcon = extractAppIconBitmap(pkg, notification)
            val largeIcon = if (com.dynamicisland.app.util.NotificationIconHelper.areBitmapsVisuallySimilar(rawLargeIcon, appIcon)) {
                null
            } else {
                rawLargeIcon
            }
            val accentColor = extractNotificationAccentColor(notification, appIcon)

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
                stateManager.expandIsland(autoCollapseSeconds = if (config.expandedTimeoutSeconds > 0) config.expandedTimeoutSeconds else null, isAutoExpanded = true)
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
            if (taskIdToNotificationKey[taskId] == sbn.key) {
                taskIdToNotificationKey.remove(taskId)
                timerTotalSeconds.remove(taskId)
                activeTimerNotifications.remove(taskId)
                stateManager.removeTask(taskId)
            }
        }
        if (sbn.id == activeCallNotification?.id) {
            activeCallNotification = null
        }
        activeTimerNotifications.remove("timer_$id")
        if (sbn.id == activeTimerNotification?.id) {
            activeTimerNotification = activeTimerNotifications.values.firstOrNull()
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
        stateManager.removeTask("delivery_$id")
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
                val current = stateManager.findTask("media_task") as? MediaTask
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

        stateManager.onMediaLikeToggle = { liked ->
            activeMediaController?.let { controller ->
                try {
                    val custom = controller.playbackState?.customActions?.firstOrNull { ca ->
                        val key = "${ca.action} ${ca.name}".lowercase()
                        key.contains("like") || key.contains("heart") || key.contains("favorite") ||
                            key.contains("thumb") || key.contains("love") || key.contains("save")
                    }
                    if (custom != null) {
                        controller.transportControls?.sendCustomAction(custom, null)
                    } else {
                        when (controller.ratingType) {
                            android.media.Rating.RATING_HEART ->
                                controller.transportControls?.setRating(android.media.Rating.newHeartRating(liked))
                            android.media.Rating.RATING_THUMB_UP_DOWN ->
                                controller.transportControls?.setRating(android.media.Rating.newThumbRating(liked))
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        stateManager.onMediaLoopShuffleToggle = { mode ->
            activeMediaController?.let { controller ->
                try {
                    val actions = controller.playbackState?.customActions.orEmpty()
                    val match = when (mode) {
                        1 -> actions.firstOrNull {
                            "${it.action} ${it.name}".lowercase().contains("shuffle")
                        }
                        2 -> actions.firstOrNull {
                            val k = "${it.action} ${it.name}".lowercase()
                            k.contains("repeat") || k.contains("loop")
                        }
                        else -> actions.firstOrNull {
                            val k = "${it.action} ${it.name}".lowercase()
                            k.contains("repeat") || k.contains("loop") || k.contains("shuffle")
                        }
                    }
                    if (match != null) {
                        controller.transportControls?.sendCustomAction(match, null)
                    }
                } catch (_: Exception) {}
            }
        }

        stateManager.onCallHangup = {
            var handled = false
            resolveActiveCallNotification()?.let { sbn ->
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
                    t.contains("decline") || t.contains("hang") || t.contains("reject") ||
                        t.contains("end") || t.contains("disconnect") || t.contains("leave")
                }?.actionIntent

                val pi = declineIntent ?: hangUpIntent ?: actionIntent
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
            val targetId = stateManager.primaryTask.value?.id
            val sbn = (targetId?.let { activeTimerNotifications[it] }) ?: activeTimerNotification
            sbn?.let { notifSbn ->
                val actions = notifSbn.notification?.actions
                val toggleAction = actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("pause") || t.contains("resume") || (t.contains("start") && !t.contains("restart"))
                }
                toggleAction?.actionIntent?.let { sendPendingIntentCompat(it) }
            }
        }

        stateManager.onTimerCancel = {
            val targetId = stateManager.primaryTask.value?.id
            val sbn = (targetId?.let { activeTimerNotifications[it] }) ?: activeTimerNotification
            sbn?.let { notifSbn ->
                val actions = notifSbn.notification?.actions
                val cancelAction = actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("cancel") || t.contains("stop") || t.contains("dismiss") || t.contains("delete") || t.contains("reset")
                }
                cancelAction?.actionIntent?.let { sendPendingIntentCompat(it) }
                try {
                    cancelNotification(notifSbn.key)
                } catch (_: Exception) {}
                activeTimerNotifications.remove("timer_${notifSbn.id}")
                stateManager.removeTask("timer_${notifSbn.id}")
            }
        }

        stateManager.onCallNotificationMute = {
            var handled = false
            resolveActiveCallNotification()?.notification?.actions?.firstOrNull { action ->
                val t = action.title?.toString()?.lowercase() ?: ""
                t.contains("mute") || t.contains("unmute") ||
                    t.contains("mic off") || t.contains("mic on") ||
                    t.contains("turn off mic") || t.contains("turn on mic")
            }?.actionIntent?.let { pi ->
                if (sendPendingIntentCompat(pi)) {
                    handled = true
                }
            }
            handled
        }

        stateManager.onCallNotificationSpeaker = {
            var handled = false
            resolveActiveCallNotification()?.notification?.actions?.firstOrNull { action ->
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
            var handled = false
            val sbn = resolveActiveRecordingNotification()
            if (sbn != null) {
                val notification = sbn.notification
                val stopKeywords = listOf("stop", "save_record", "save", "finish", "done", "end")
                val stopExclude = listOf("start", "resume", "pause")
                val stopAction = notification?.actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    (t.contains("stop") || t.contains("save") || t.contains("finish") || t.contains("done") || t.contains("end")) &&
                        !t.contains("start")
                }
                if (stopAction?.actionIntent != null && sendPendingIntentCompat(stopAction.actionIntent)) {
                    Log.d("DynamicIsland", "onRecordingStop dispatched standard action=${stopAction.title} for ${sbn.packageName}")
                    handled = true
                }
                if (!handled && notification != null) {
                    handled = triggerRemoteViewsButton(
                        pkg = sbn.packageName,
                        notification = notification,
                        matchKeywords = stopKeywords,
                        excludeKeywords = stopExclude
                    )
                }
                if (!handled && sbn.packageName == "com.nothing.ntessentialrecorder") {
                    handled = sendBroadcastActionFallback(sbn.packageName, "com.nothing.ntessentialrecorder.ACTION_RECORD_STOP")
                }
                if (handled) {
                    activeRecordingNotification = null
                    stateManager.removeTask("rec_${sbn.id}")
                    stateManager.removeTask("mic_recording_task")
                } else if (notification != null) {
                    // Recorders such as Nothing SoundRecorder only reveal "Save" in RemoteViews after pausing.
                    val pausedFirst = triggerRemoteViewsButton(
                        pkg = sbn.packageName,
                        notification = notification,
                        matchKeywords = listOf("pause_record", "pause"),
                        excludeKeywords = listOf("stop", "save", "resume")
                    )
                    if (pausedFirst) {
                        handled = true
                        val targetKey = sbn.key
                        val targetPkg = sbn.packageName
                        val targetTaskId = "rec_${sbn.id}"
                        scope.launch {
                            var saved = false
                            for (attempt in 0 until 4) {
                                delay(250L)
                                val updatedSbn = runCatching { activeNotifications }.getOrNull()
                                    ?.firstOrNull { it.key == targetKey }
                                    ?: activeRecordingNotification?.takeIf { it.key == targetKey }
                                val updatedNotif = updatedSbn?.notification ?: continue
                                saved = triggerRemoteViewsButton(
                                    pkg = targetPkg,
                                    notification = updatedNotif,
                                    matchKeywords = stopKeywords,
                                    excludeKeywords = stopExclude
                                )
                                if (saved) {
                                    Log.d("DynamicIsland", "onRecordingStop completed two-step pause->save on attempt=${attempt + 1} for $targetPkg")
                                    activeRecordingNotification = null
                                    stateManager.removeTask(targetTaskId)
                                    stateManager.removeTask("mic_recording_task")
                                    break
                                }
                            }
                            if (!saved) {
                                Log.w("DynamicIsland", "onRecordingStop paused $targetPkg but save/stop button did not appear")
                            }
                        }
                    }
                }
                if (!handled) {
                    Log.w("DynamicIsland", "onRecordingStop found no stop action for pkg=${sbn.packageName} id=${sbn.id}")
                }
            }
            handled
        }

        stateManager.onRecordingToggle = {
            var handled = false
            val sbn = resolveActiveRecordingNotification()
            if (sbn != null) {
                val notification = sbn.notification
                val toggleAction = notification?.actions?.firstOrNull { action ->
                    val t = action.title?.toString()?.lowercase() ?: ""
                    t.contains("pause") || t.contains("resume")
                }
                if (toggleAction?.actionIntent != null && sendPendingIntentCompat(toggleAction.actionIntent)) {
                    Log.d("DynamicIsland", "onRecordingToggle dispatched standard action=${toggleAction.title} for ${sbn.packageName}")
                    handled = true
                }
                if (!handled && notification != null) {
                    handled = triggerRemoteViewsButton(
                        pkg = sbn.packageName,
                        notification = notification,
                        matchKeywords = listOf("pause_record", "resume_record", "pause", "resume"),
                        excludeKeywords = listOf("stop", "save", "delete", "cancel")
                    )
                }
                if (!handled && sbn.packageName == "com.nothing.ntessentialrecorder") {
                    val recTask = stateManager.findTask("rec_${sbn.id}") as? VoiceRecordingTask
                    val broadcastAction = if (recTask?.isRecording != false) {
                        "com.nothing.ntessentialrecorder.ACTION_RECORD_PAUSE"
                    } else {
                        "com.nothing.ntessentialrecorder.ACTION_RECORD_RESUME"
                    }
                    handled = sendBroadcastActionFallback(sbn.packageName, broadcastAction)
                }
                if (!handled) {
                    Log.w("DynamicIsland", "onRecordingToggle found no pause/resume action for pkg=${sbn.packageName} id=${sbn.id}")
                }
            }
            handled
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
        val direct = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct
        try {
            val messages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            }
            val lastBundle = messages?.lastOrNull() as? Bundle
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val senderPerson = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lastBundle?.getParcelable("sender_person", Person::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    lastBundle?.getParcelable("sender_person") as? Person
                }
                senderPerson?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            }
            lastBundle?.getCharSequence("sender")?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        } catch (_: Exception) {}
        return ""
    }

    private fun extractNotificationBodyWithoutSubText(extras: Bundle): String {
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

        return try {
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                    ?.lastOrNull { !it.isNullOrBlank() }?.toString()?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractNotificationText(extras: Bundle): String {
        return extractNotificationBodyWithoutSubText(extras)
            .ifEmpty {
                try {
                    extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim() ?: ""
                } catch (_: Exception) {
                    ""
                }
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
        } catch (e: Exception) {
            Log.w("DynamicIsland", "sendPendingIntentCompat failed: ${e.javaClass.simpleName}: ${e.message}")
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
        val chronometerText: String? = null,
        val visibleViewNames: Set<String> = emptySet(),
        val progressPercent: Int? = null
    )

    private fun extractRemoteViewsSnapshot(pkg: String, notification: Notification): RemoteViewsSnapshot {
        val rv = notification.bigContentView
            ?: notification.contentView
            ?: notification.headsUpContentView
            ?: return RemoteViewsSnapshot()
        return try {
            val pkgContext = createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
            val root = rv.apply(pkgContext, FrameLayout(this))
            val texts = mutableListOf<String>()
            val visibleViewNames = mutableSetOf<String>()
            var chronoBase: Long? = null
            var chronoCountDown: Boolean? = null
            var chronoText: String? = null
            var progressPct: Int? = null
            val queue = ArrayDeque<Pair<View, Boolean>>()
            queue.add(root to (root.visibility == View.VISIBLE))
            while (queue.isNotEmpty()) {
                val (v, parentVisible) = queue.removeFirst()
                val effVisible = parentVisible && v.visibility == View.VISIBLE
                if (effVisible && v.id != View.NO_ID) {
                    val entryName = runCatching {
                        pkgContext.resources.getResourceEntryName(v.id)
                    }.getOrNull()
                    if (!entryName.isNullOrBlank()) {
                        visibleViewNames.add(entryName)
                    }
                }
                when (v) {
                    is Chronometer -> {
                        chronoBase = v.base
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            chronoCountDown = v.isCountDown
                        }
                        val t = v.text?.toString()?.trim()
                        if (!t.isNullOrEmpty()) chronoText = t
                    }
                    is ProgressBar -> {
                        if (effVisible && !v.isIndeterminate && v.max > 0) {
                            progressPct = ((v.progress * 100) / v.max).coerceIn(0, 100)
                        }
                    }
                    is TextView -> {
                        if (effVisible) {
                            val t = v.text?.toString()?.trim()
                            val isSingleDigitBox = t?.length == 1 && t[0].isDigit()
                            if (!t.isNullOrEmpty() && (isSingleDigitBox || !texts.contains(t))) {
                                texts.add(t)
                            }
                        }
                    }
                    is ViewGroup -> {
                        for (i in 0 until v.childCount) {
                            val child = v.getChildAt(i)
                            queue.addLast(child to effVisible)
                        }
                    }
                }
            }
            RemoteViewsSnapshot(
                texts = texts,
                chronometerBaseMs = chronoBase,
                chronometerIsCountDown = chronoCountDown,
                chronometerText = chronoText,
                visibleViewNames = visibleViewNames,
                progressPercent = progressPct
            )
        } catch (_: Exception) {
            RemoteViewsSnapshot()
        }
    }

    private fun resolveActiveCallNotification(): StatusBarNotification? {
        val current = activeCallNotification
        val livePanel = runCatching { activeNotifications }.getOrNull()
        if (current != null) {
            val refreshed = livePanel?.firstOrNull { it.key == current.key }
            if (refreshed != null) {
                activeCallNotification = refreshed
                return refreshed
            }
        }
        val trackedCallKey = trackedKeyToTaskId.entries
            .firstOrNull { it.value.startsWith("call_") }
            ?.key
        val fromPanel = livePanel?.firstOrNull { sbn ->
            sbn.key == trackedCallKey ||
                (sbn.packageName.contains("teams", ignoreCase = true) &&
                    sbn.notification?.actions?.any { act ->
                        val t = act.title?.toString()?.lowercase() ?: ""
                        t.contains("leave") || t.contains("hang") || t.contains("end") || t.contains("mute") || t.contains("unmute")
                    } == true)
        }
        if (fromPanel != null) {
            activeCallNotification = fromPanel
            return fromPanel
        }
        return current
    }

    private fun resolveActiveRecordingNotification(): StatusBarNotification? {
        val current = activeRecordingNotification
        val livePanel = runCatching { activeNotifications }.getOrNull()
        if (current != null) {
            val refreshed = livePanel?.firstOrNull { it.key == current.key }
            if (refreshed != null) {
                activeRecordingNotification = refreshed
                return refreshed
            }
            return current
        }
        val trackedRecKey = trackedKeyToTaskId.entries
            .firstOrNull { it.value.startsWith("rec_") }
            ?.key
        val fromPanel = livePanel?.firstOrNull { sbn ->
            sbn.key == trackedRecKey ||
                taskIdToNotificationKey.entries.any { it.key.startsWith("rec_") && it.value == sbn.key }
        } ?: livePanel?.firstOrNull { sbn ->
            val pkg = sbn.packageName ?: return@firstOrNull false
            val notif = sbn.notification ?: return@firstOrNull false
            val ongoing = (notif.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0
            val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notif.channelId.orEmpty() else ""
            val isSummaryOrSaved = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0 ||
                sbn.groupKey?.contains("saved", ignoreCase = true) == true
            ongoing && !isSummaryOrSaved && (
                pkg.contains("recorder", ignoreCase = true) ||
                    pkg.contains("screenrecord", ignoreCase = true) ||
                    (pkg == "com.android.systemui" && channel.contains("record", ignoreCase = true))
                )
        }
        if (fromPanel != null) {
            activeRecordingNotification = fromPanel
        }
        return fromPanel
    }

    private fun sendBroadcastActionFallback(pkg: String, actionName: String): Boolean {
        return try {
            val intent = Intent(actionName).setPackage(pkg)
            sendBroadcast(intent)
            Log.d("DynamicIsland", "Sent broadcast fallback action=$actionName to $pkg")
            true
        } catch (e: Exception) {
            Log.w("DynamicIsland", "Broadcast fallback failed action=$actionName pkg=$pkg", e)
            false
        }
    }

    private fun triggerRemoteViewsButton(
        pkg: String,
        notification: Notification,
        matchKeywords: List<String>,
        excludeKeywords: List<String> = emptyList()
    ): Boolean {
        val remoteViewsList = listOfNotNull(
            notification.bigContentView,
            notification.contentView,
            notification.headsUpContentView
        ).distinct()
        if (remoteViewsList.isEmpty()) return false

        val pkgContext = runCatching {
            createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrNull() ?: return false

        data class ViewNode(
            val view: View,
            val effectivelyVisible: Boolean,
            val clickableTarget: View?
        )

        data class MatchCandidate(
            val view: View,
            val clickableTarget: View?,
            val resEntryName: String,
            val pendingIntent: PendingIntent?,
            val effectivelyVisible: Boolean,
            val keywordIndex: Int
        )

        for (rv in remoteViewsList) {
            val clickIntents = extractClickPendingIntents(rv)
            val root = runCatching { rv.apply(pkgContext, FrameLayout(this)) }.getOrNull()
            if (root != null) {
                val candidates = mutableListOf<MatchCandidate>()
                val queue = ArrayDeque<ViewNode>()
                val rootClickable = if (root.hasOnClickListeners() || root.isClickable || clickIntents.containsKey(root.id)) root else null
                queue.add(ViewNode(root, root.visibility == View.VISIBLE, rootClickable))

                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    val v = node.view
                    val entryName = if (v.id != View.NO_ID) {
                        runCatching { pkgContext.resources.getResourceEntryName(v.id).lowercase() }.getOrDefault("")
                    } else ""
                    val desc = v.contentDescription?.toString()?.lowercase()?.trim().orEmpty()
                    val text = if (v is TextView) v.text?.toString()?.lowercase()?.trim().orEmpty() else ""
                    val signals = listOf(entryName, desc, text).filter { it.isNotEmpty() }

                    if (signals.isNotEmpty()) {
                        val excluded = excludeKeywords.any { ex -> signals.any { it.contains(ex) } }
                        if (!excluded) {
                            val kwIdx = matchKeywords.indexOfFirst { kw -> signals.any { it.contains(kw) } }
                            if (kwIdx >= 0) {
                                val target = node.clickableTarget ?: v
                                val pi = clickIntents[v.id] ?: clickIntents[target.id]
                                candidates.add(
                                    MatchCandidate(
                                        view = v,
                                        clickableTarget = target,
                                        resEntryName = entryName,
                                        pendingIntent = pi,
                                        effectivelyVisible = node.effectivelyVisible,
                                        keywordIndex = kwIdx
                                    )
                                )
                            }
                        }
                    }

                    if (v is ViewGroup) {
                        for (i in 0 until v.childCount) {
                            val child = v.getChildAt(i)
                            val childVis = node.effectivelyVisible && child.visibility == View.VISIBLE
                            val childClickable = if (child.hasOnClickListeners() || child.isClickable || clickIntents.containsKey(child.id)) {
                                child
                            } else {
                                node.clickableTarget
                            }
                            queue.addLast(ViewNode(child, childVis, childClickable))
                        }
                    }
                }

                // Only pick effectively visible views if any visible view matches cleanly
                val visibleMatches = candidates.filter { it.effectivelyVisible }
                val pool = if (visibleMatches.isNotEmpty()) visibleMatches else candidates
                val best = pool.sortedWith(
                    compareByDescending<MatchCandidate> { it.pendingIntent != null }
                        .thenByDescending { it.clickableTarget?.hasOnClickListeners() == true || it.clickableTarget?.isClickable == true }
                        .thenBy { it.keywordIndex }
                ).firstOrNull()

                if (best != null) {
                    best.pendingIntent?.let { pi ->
                        if (sendPendingIntentCompat(pi)) {
                            Log.d("DynamicIsland", "RemoteViews click sent PendingIntent for pkg=$pkg view=${best.resEntryName}")
                            return true
                        }
                    }
                    val targetView = best.clickableTarget ?: best.view
                    if (performClickOnMain(targetView)) {
                        Log.d("DynamicIsland", "RemoteViews click invoked performClick for pkg=$pkg view=${best.resEntryName}")
                        return true
                    }
                }
            } else if (clickIntents.isNotEmpty()) {
                for (kw in matchKeywords) {
                    val match = clickIntents.entries.firstOrNull { (viewId, _) ->
                        val name = runCatching { pkgContext.resources.getResourceEntryName(viewId).lowercase() }.getOrDefault("")
                        name.contains(kw) && excludeKeywords.none { ex -> name.contains(ex) }
                    }
                    if (match != null && sendPendingIntentCompat(match.value)) {
                        Log.d("DynamicIsland", "RemoteViews fallback PendingIntent sent for pkg=$pkg kw=$kw")
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun performClickOnMain(view: View): Boolean {
        if (!view.hasOnClickListeners()) return false
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return runCatching { view.performClick() }.getOrDefault(false)
        }
        val mainHandler = Handler(Looper.getMainLooper())
        return runCatching {
            mainHandler.post { runCatching { view.performClick() } }
            true
        }.getOrDefault(false)
    }

    private fun extractClickPendingIntents(rv: RemoteViews): Map<Int, PendingIntent> {
        val result = mutableMapOf<Int, PendingIntent>()
        return try {
            val actions = readFieldHierarchy(rv, "mActions") as? List<*> ?: return result
            for (action in actions) {
                if (action == null) continue
                val viewId = (readFieldHierarchy(action, "viewId")
                    ?: readFieldHierarchy(action, "mViewId")) as? Int ?: continue
                val directPi = (readFieldHierarchy(action, "pendingIntent")
                    ?: readFieldHierarchy(action, "mPendingIntent")) as? PendingIntent
                    ?: findPendingIntentInObject(action, maxDepth = 2)
                if (directPi != null) {
                    result[viewId] = directPi
                    continue
                }
                val response = readFieldHierarchy(action, "mResponse")
                    ?: readFieldHierarchy(action, "response")
                if (response != null) {
                    val respPi = (readFieldHierarchy(response, "mPendingIntent")
                        ?: readFieldHierarchy(response, "pendingIntent")) as? PendingIntent
                        ?: findPendingIntentInObject(response, maxDepth = 1)
                    if (respPi != null) {
                        result[viewId] = respPi
                    }
                }
            }
            result
        } catch (e: Exception) {
            Log.d("DynamicIsland", "extractClickPendingIntents unavailable: ${e.javaClass.simpleName}")
            result
        }
    }

    private fun findPendingIntentInObject(target: Any, maxDepth: Int): PendingIntent? {
        if (maxDepth < 0) return null
        var cls: Class<*>? = target.javaClass
        while (cls != null && cls != Any::class.java) {
            for (field in cls.declaredFields) {
                val value = runCatching {
                    field.isAccessible = true
                    field.get(target)
                }.getOrNull() ?: continue
                if (value is PendingIntent) return value
                if (maxDepth > 0 && !field.type.isPrimitive && value !is CharSequence && value !is Number) {
                    findPendingIntentInObject(value, maxDepth - 1)?.let { return it }
                }
            }
            cls = cls.superclass
        }
        return null
    }

    private fun readFieldHierarchy(target: Any, fieldName: String): Any? {
        var cls: Class<*>? = target.javaClass
        while (cls != null && cls != Any::class.java) {
            try {
                val field = cls.getDeclaredField(fieldName)
                field.isAccessible = true
                return field.get(target)
            } catch (_: NoSuchFieldException) {
                cls = cls.superclass
            } catch (_: Throwable) {
                return null
            }
        }
        return null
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
