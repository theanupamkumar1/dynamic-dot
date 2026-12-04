package com.dynamicisland.app.util

/**
 * Pure filtering and swipe-dismiss decision helpers for notifications & island pills.
 */
enum class ClockNotificationKind {
    NONE,
    TIMER,
    STOPWATCH
}

object NotificationFilterHelper {

    const val IMPORTANCE_MIN_THRESHOLD = 1 // NotificationManager.IMPORTANCE_MIN
    const val STALE_NOTIFICATION_AGE_MS = 30_000L

    fun shouldIgnoreGeneralNotification(
        isGroupSummary: Boolean,
        importance: Int,
        isOnlyAlertOnce: Boolean,
        isLocalOnly: Boolean,
        ageMs: Long,
        isAlreadySeenKey: Boolean,
        isSameSignature: Boolean,
        isPreviouslyDismissed: Boolean
    ): Boolean {
        // Group summary wrappers ("WhatsApp: 3 messages") are never standalone alerts
        if (isGroupSummary) return true
        // Hidden / silent-min notifications (foreground sync helpers, silent channels)
        if (importance <= IMPORTANCE_MIN_THRESHOLD) return true
        // Exact duplicate already delivered
        if (isAlreadySeenKey && isSameSignature) return true
        // Already swiped away by user and only silently updated
        if (isPreviouslyDismissed && (isOnlyAlertOnce || isLocalOnly || isAlreadySeenKey)) return true
        // Stale non-ongoing notification synced long after it posted
        if (!isAlreadySeenKey && ageMs > STALE_NOTIFICATION_AGE_MS) return true
        return false
    }

    fun shouldIgnoreForDnd(
        ignoreDnd: Boolean,
        interruptionFilter: Int,
        isCallOrAlarm: Boolean,
        isAlarm: Boolean,
        matchesInterruptionFilter: Boolean,
        isPeekSuppressed: Boolean,
        isMediaTransport: Boolean = false
    ): Boolean {
        if (!ignoreDnd || isMediaTransport) return false
        return when (interruptionFilter) {
            0, 1 -> false // UNKNOWN or ALL
            3 -> !isCallOrAlarm // NONE (Total silence)
            4 -> !isAlarm // ALARMS only
            2 -> !isCallOrAlarm && (!matchesInterruptionFilter || isPeekSuppressed) // PRIORITY (only suppress what DND actually muted)
            else -> !isCallOrAlarm
        }
    }

    fun shouldDismissOnHorizontalSwipe(
        swipeDismissEnabled: Boolean,
        taskCount: Int,
        isTransientOrNotification: Boolean
    ): Boolean {
        if (!swipeDismissEnabled) return false
        return taskCount <= 1 || isTransientOrNotification
    }

    fun shouldAutoExpandPackage(
        autoExpandEnabled: Boolean,
        autoExpandAllApps: Boolean,
        autoExpandPackages: Set<String>,
        packageName: String
    ): Boolean {
        if (!autoExpandEnabled) return false
        if (autoExpandAllApps) return true
        return autoExpandPackages.contains(packageName)
    }

    fun isSystemLiveActivity(
        pkg: String,
        category: String?,
        channelId: String? = null,
        title: String,
        text: String,
        hasMediaSession: Boolean,
        hasProgress: Boolean = false,
        actionTitles: List<String> = emptyList()
    ): Boolean {
        val lowerPkg = pkg.lowercase()
        val lowerChannel = channelId?.lowercase().orEmpty()
        val combined = "$title $text".lowercase()
        val lowerActions = actionTitles.map { it.lowercase() }
        if (isAiVoiceAssistantPackage(pkg, title, text) && !hasMediaSession) return false
        return hasMediaSession ||
            hasProgress ||
            category == "call" ||
            category == "navigation" ||
            category == "alarm" ||
            category == "stopwatch" ||
            category == "transport" ||
            category == "progress" ||
            lowerPkg.contains("dialer") ||
            lowerPkg.contains("telecom") ||
            lowerPkg.contains("clock") ||
            lowerPkg.contains("deskclock") ||
            lowerPkg.contains("recorder") ||
            lowerPkg.contains("screenrecord") ||
            (lowerPkg == "com.android.systemui" && (
                combined.contains("record") ||
                    combined.contains("screen") ||
                    combined.contains("hotspot") ||
                    combined.contains("screenshot") ||
                    lowerChannel.contains("record") ||
                    lowerChannel.contains("screenshot") ||
                    lowerActions.any { it.contains("stop") || it.contains("pause") }
                ))
    }

    fun classifyClockNotification(
        pkg: String,
        channelId: String?,
        category: String?,
        title: String,
        text: String,
        hasChronometer: Boolean,
        actionTitles: List<String>,
        nowMs: Long,
        whenMs: Long
    ): ClockNotificationKind {
        val lowerPkg = pkg.lowercase()
        val isClockApp = category == "alarm" ||
            category == "stopwatch" ||
            lowerPkg.contains("clock") ||
            lowerPkg.contains("deskclock")
        if (!isClockApp) return ClockNotificationKind.NONE

        val lowerChannel = channelId?.lowercase().orEmpty()
        val combined = "$title $text".lowercase()
        val lowerActions = actionTitles.map { it.lowercase() }

        // Stopwatch: explicit category/channel/wording or "Lap" action
        val isStopwatch = category == "stopwatch" ||
            lowerChannel.contains("stopwatch") ||
            combined.contains("stopwatch") ||
            lowerActions.any { it.contains("lap") }
        if (isStopwatch) return ClockNotificationKind.STOPWATCH

        // Scheduled / Upcoming / Missed alarms MUST render as a normal notification pill, never a Timer pill
        val isUpcomingOrMissedAlarm = lowerChannel.contains("upcoming") ||
            lowerChannel.contains("missed") ||
            lowerChannel.contains("snooz") ||
            combined.contains("upcoming alarm") ||
            combined.contains("alarm in ") ||
            combined.contains("alarm set for") ||
            combined.contains("alarm at ") ||
            combined.contains("missed alarm") ||
            combined.contains("will go off") ||
            (combined.contains("alarm") && !combined.contains("timer") && lowerActions.any { it.contains("dismiss now") })
        if (isUpcomingOrMissedAlarm) return ClockNotificationKind.NONE

        // Active Timer: channel/text explicitly mentions timer, OR active chronometer countdown with timer controls
        val hasTimerControl = lowerActions.any {
            it.contains("pause") || it.contains("resume") || it.contains("add 1") || it.contains("+1") || it.contains("reset") || it.contains("stop")
        }
        val isCountDownFuture = hasChronometer && whenMs > nowMs + 500L
        val isTimer = lowerChannel.contains("timer") ||
            combined.contains("timer") ||
            (hasChronometer && (hasTimerControl || isCountDownFuture))

        return if (isTimer) ClockNotificationKind.TIMER else ClockNotificationKind.NONE
    }

    fun isAiVoiceAssistantPackage(
        pkg: String,
        title: String = "",
        text: String = ""
    ): Boolean {
        val p = pkg.lowercase()
        if (p.contains("chatgpt") ||
            p.contains("openai") ||
            p.contains("gemini") ||
            p.contains("bard") ||
            p.contains("perplexity") ||
            p.contains("claude") ||
            p.contains("copilot")
        ) {
            return true
        }
        val combined = "$title $text".lowercase()
        if (p.contains("googlequicksearchbox")) {
            return combined.contains("gemini") ||
                combined.contains("assistant") ||
                combined.contains("listening") ||
                combined.contains("live")
        }
        return false
    }

    fun isPhoneOrVoipCall(
        pkg: String,
        category: String?,
        title: String,
        text: String,
        actionTitles: List<String>,
        hasCallStyleExtras: Boolean,
        isOngoing: Boolean
    ): Boolean {
        if (isAiVoiceAssistantPackage(pkg, title, text)) return false

        // Standard messaging/email/social notifications (even from WhatsApp/Telegram) are NEVER Phone/VoIP calls!
        if (!hasCallStyleExtras && (
                category == "msg" ||
                category == "email" ||
                category == "social" ||
                category == "promo" ||
                category == "recommendation"
            )
        ) {
            return false
        }

        val lowerPkg = pkg.lowercase()
        val combined = "$title $text".lowercase()
        val lowerActions = actionTitles.map { it.lowercase() }

        // Chat notifications on WhatsApp/Telegram/Slack carry [Reply], [Mark as read], [Mute] — never treat those as calls!
        val isChatMessageAction = lowerActions.any {
            it.contains("reply") || it.contains("mark as read") || it.contains("archive")
        }
        if (isChatMessageAction && category != "call" && !hasCallStyleExtras) {
            return false
        }

        // Ignore post-call summaries, missed call notices, caller ID popups, voicemails
        val isPostCallOrSummary = (combined.contains("missed call") ||
            combined.contains("missed ") ||
            combined.contains("call ended") ||
            combined.contains("ended •") ||
            combined.contains("call log") ||
            combined.contains("voicemail") ||
            combined.contains("tap to call back") ||
            combined.contains("identified") ||
            combined.contains("spam") ||
            combined.contains("blocked call")) && !hasCallStyleExtras
        if (isPostCallOrSummary) return false

        val isDialerOrVoipApp = lowerPkg.contains("dialer") ||
            lowerPkg.contains("telecom") ||
            lowerPkg.contains("incallui") ||
            lowerPkg.contains("whatsapp") ||
            lowerPkg.contains("telegram") ||
            lowerPkg.contains("messenger") ||
            lowerPkg.contains("discord") ||
            lowerPkg.contains("teams") ||
            lowerPkg.contains("zoom") ||
            lowerPkg.contains("tachyon") || // Google Meet / Duo
            lowerPkg.contains("truecaller")

        // NOTE: Do NOT match bare "mute" (WhatsApp chats have "Mute" notification action!)
        val hasActiveCallAction = lowerActions.any {
            it.contains("answer") || it.contains("accept") || it.contains("pick up") ||
                it.contains("decline") || it.contains("reject") ||
                it.contains("hang up") || it.contains("hangup") || it.contains("end call") ||
                it.contains("disconnect")
        }
        val hasActiveCallText = combined.contains("incoming call") ||
            combined.contains("incoming voice") ||
            combined.contains("incoming video") ||
            combined.contains("ongoing voice call") ||
            combined.contains("ongoing video call") ||
            combined.contains("ongoing call") ||
            combined.contains("dialing") ||
            combined.contains("dialling") ||
            combined.contains("voice call") ||
            combined.contains("video call")

        if (category == "call" || hasCallStyleExtras) {
            return hasActiveCallAction || isOngoing || hasActiveCallText || isDialerOrVoipApp
        }
        if (lowerPkg.contains("truecaller")) {
            // Truecaller only triggers CallTask when an actual live call is ringing or in progress
            return hasCallStyleExtras || (isOngoing && hasActiveCallAction) || hasActiveCallText
        }
        return isDialerOrVoipApp && (hasActiveCallAction || (isOngoing && hasActiveCallText))
    }

    fun isIncomingCallNotification(
        title: String,
        text: String,
        actionTitles: List<String>,
        hasAnswerExtraIntent: Boolean,
        isTelecomRinging: Boolean = false
    ): Boolean {
        if (isTelecomRinging) return true
        if (hasAnswerExtraIntent) return true
        val lowerActions = actionTitles.map { it.lowercase() }
        val hasAnswerAndDeclineActions = lowerActions.any {
            it.contains("answer") || it.contains("accept") || it.contains("pick up")
        }
        if (hasAnswerAndDeclineActions) return true
        val combined = "$title $text".lowercase()
        return combined.contains("incoming") || combined.contains("is calling") || combined.contains("ringing")
    }

    fun isActiveNavigationNotification(
        pkg: String,
        category: String?,
        channelId: String?,
        isOngoing: Boolean,
        title: String,
        text: String,
        subText: String,
        actionTitles: List<String>
    ): Boolean {
        if (category == "navigation") return true
        val lowerPkg = pkg.lowercase()
        val isMapApp = lowerPkg == "com.google.android.apps.maps" || lowerPkg == "com.waze"
        if (!isMapApp) return false

        // Non-ongoing notifications from Maps (reviews, saved places, commute tips, promos) are normal notifications
        if (!isOngoing) return false

        val lowerChannel = channelId?.lowercase().orEmpty()
        val lowerActions = actionTitles.map { it.lowercase() }
        val combined = "$title $text $subText".lowercase()

        return lowerChannel.contains("nav") ||
            lowerChannel.contains("turn") ||
            lowerActions.any { it.contains("exit") || it.contains("stop navigation") || it.contains("end route") } ||
            Regex("""\b\d+(\.\d+)?\s*(m|km|ft|mi|min|hr)\b""").containsMatchIn(combined)
    }
}
