package com.dynamicisland.app.util

/**
 * Pure filtering and swipe-dismiss decision helpers for notifications & island pills.
 */
import com.dynamicisland.app.model.NavDirection

enum class ClockNotificationKind {
    NONE,
    TIMER,
    STOPWATCH
}

data class NavigationParsedData(
    val direction: NavDirection,
    val distanceText: String,
    val instruction: String,
    val etaText: String
)

data class NotificationCardSize(
    val widthDp: Float,
    val heightDp: Float
)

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
        isMediaTransport: Boolean = false,
        isOngoingLiveActivity: Boolean = false
    ): Boolean {
        if (!ignoreDnd || isMediaTransport || isOngoingLiveActivity) return false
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
        actionTitles: List<String> = emptyList(),
        isOngoing: Boolean = false,
        subText: String = "",
        extraTexts: List<String> = emptyList(),
        shortCriticalText: String = ""
    ): Boolean {
        val lowerPkg = pkg.lowercase()
        val lowerChannel = channelId?.lowercase().orEmpty()
        val combined = "$title $text".lowercase()
        val lowerActions = actionTitles.map { it.lowercase() }
        if (isAiVoiceAssistantPackage(pkg, title, text) && !hasMediaSession) return false
        val isDeliveryOrRide = DeliveryRideParser.isDeliveryOrRideNotification(
            pkg = pkg,
            channelId = channelId,
            category = category,
            isOngoing = isOngoing,
            hasProgress = hasProgress,
            title = title,
            text = text,
            subText = subText,
            extraTexts = extraTexts,
            shortCriticalText = shortCriticalText
        )
        return hasMediaSession ||
            hasProgress ||
            isDeliveryOrRide ||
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
        whenMs: Long,
        isGroupSummary: Boolean = false
    ): ClockNotificationKind {
        if (isGroupSummary) return ClockNotificationKind.NONE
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
        val isMeetingApp = lowerPkg.contains("teams") ||
            lowerPkg.contains("zoom") ||
            lowerPkg.contains("tachyon") ||
            lowerPkg.contains("meet") ||
            lowerPkg.contains("webex")
        val hasActiveCallAction = lowerActions.any {
            it.contains("answer") || it.contains("accept") || it.contains("pick up") ||
                it.contains("decline") || it.contains("reject") ||
                it.contains("hang up") || it.contains("hangup") || it.contains("end call") ||
                it.contains("end meeting") || it.contains("disconnect") ||
                (isMeetingApp && (it.contains("leave") || it.contains("unmute")))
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
            combined.contains("video call") ||
            (isMeetingApp && (
                combined.contains("meeting in progress") ||
                    combined.contains("ongoing meeting") ||
                    combined.contains("in a meeting") ||
                    combined.contains("in meeting") ||
                    combined.contains("in a call") ||
                    combined.contains("call in progress") ||
                    combined.contains("tap to return to call") ||
                    combined.contains("tap to return to meeting") ||
                    combined.contains("return to meeting") ||
                    combined.contains("on hold")
                ))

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

    /**
     * Parses live turn-by-turn navigation notification fields without ever leaking
     * [rawSubText] (e.g. "Arrive 2:53 am") into [rawBody] or direction detection.
     */
    fun parseNavigationData(
        rawTitle: String,
        rawBody: String,
        rawSubText: String,
        shortCriticalText: String = "",
        remoteTexts: List<String> = emptyList()
    ): NavigationParsedData {
        val distanceRegex = Regex(
            """\b(\d+(?:[.,]\d+)?\s*(?:m|km|ft|mi|yd|yards|meters))\b""",
            RegexOption.IGNORE_CASE
        )
        val distanceText = (listOf(shortCriticalText, rawTitle, rawBody) + remoteTexts + listOf(rawSubText))
            .firstNotNullOfOrNull { source ->
                distanceRegex.find(source)?.value?.replace(Regex("""\s+"""), " ")?.trim()
            }
            .orEmpty()

        val etaText = when {
            rawSubText.isNotBlank() -> rawSubText.trim()
            else -> (listOf(rawBody) + remoteTexts).firstNotNullOfOrNull { source ->
                Regex(
                    """\b(\d+\s*(?:min|hr|h)\b(?:\s*\d+\s*min)?(?:\s*[·•]\s*[^·•\n]+)?|arrive\s+[^\n·•]+)""",
                    RegexOption.IGNORE_CASE
                ).find(source)?.value?.trim()
            }.orEmpty()
        }

        val effectiveBody = rawBody.ifBlank {
            remoteTexts.drop(1).joinToString(" · ")
        }
        val direction = detectNavDirection(rawTitle = rawTitle, rawBody = effectiveBody)

        val cleanTitle = stripNavDistanceAndEta(rawTitle, distanceText, etaText)
        val cleanBody = stripNavDistanceAndEta(effectiveBody, distanceText, etaText)
        val instruction = when {
            cleanBody.isNotBlank() && cleanTitle.isNotBlank() -> {
                when {
                    cleanTitle.equals(cleanBody, ignoreCase = true) -> cleanTitle
                    cleanTitle.contains(cleanBody, ignoreCase = true) -> cleanTitle
                    cleanBody.contains(cleanTitle, ignoreCase = true) -> cleanBody
                    cleanBody.length >= 4 && cleanTitle.length >= 4 -> "$cleanTitle · $cleanBody"
                    else -> if (cleanBody.length >= cleanTitle.length) cleanBody else cleanTitle
                }
            }
            cleanBody.isNotBlank() -> cleanBody
            cleanTitle.isNotBlank() -> cleanTitle
            else -> rawTitle.ifBlank { rawBody }.trim()
        }

        val finalEta = if (etaText.equals(instruction, ignoreCase = true)) "" else etaText
        return NavigationParsedData(
            direction = direction,
            distanceText = distanceText,
            instruction = instruction,
            etaText = finalEta
        )
    }

    internal fun detectNavDirection(rawTitle: String, rawBody: String): NavDirection {
        // Never inspect subText ("Arrive 2:53 am") here so ETA arrival times cannot spoof DESTINATION.
        val combined = "$rawTitle $rawBody".lowercase()
        return when {
            Regex("""\b(u-turn|u turn|make a u-turn)\b""").containsMatchIn(combined) -> NavDirection.U_TURN
            Regex("""\b(roundabout|rotary|traffic circle)\b""").containsMatchIn(combined) -> NavDirection.ROUNDABOUT
            Regex("""\b(slight left|bear left|keep left)\b""").containsMatchIn(combined) -> NavDirection.TURN_SLIGHT_LEFT
            Regex("""\b(slight right|bear right|keep right)\b""").containsMatchIn(combined) -> NavDirection.TURN_SLIGHT_RIGHT
            Regex("""\b(turn left|sharp left|left onto|left toward|left towards|left)\b""").containsMatchIn(combined) -> NavDirection.TURN_LEFT
            Regex("""\b(turn right|sharp right|right onto|right toward|right towards|right)\b""").containsMatchIn(combined) -> NavDirection.TURN_RIGHT
            Regex("""\b(you have arrived|you(?:'|’)ve arrived|arrived|approaching destination|destination (?:is|will be|ahead|on)|reach(?:ed)? destination|arrive at)\b""")
                .containsMatchIn(combined) -> NavDirection.DESTINATION
            else -> NavDirection.STRAIGHT
        }
    }

    private fun stripNavDistanceAndEta(text: String, distanceText: String, etaText: String): String {
        var result = text.trim()
        if (result.isEmpty()) return ""
        if (etaText.isNotBlank() && result.equals(etaText, ignoreCase = true)) return ""
        if (distanceText.isNotBlank()) {
            val distEsc = Regex.escape(distanceText)
            result = result.replace(Regex("""^$distEsc(?:\s*[·•\-–:,]\s*|\s+)?""", RegexOption.IGNORE_CASE), "").trim()
            if (result.equals(distanceText, ignoreCase = true)) return ""
        }
        if (etaText.isNotBlank()) {
            val etaEsc = Regex.escape(etaText)
            result = result.replace(Regex("""(?:\s*[·•\-–]\s*)?$etaEsc$""", RegexOption.IGNORE_CASE), "").trim()
        }
        return result.trim('·', '•', '-', '–', ':', ' ')
    }

    fun computeNotificationCardSizeDp(
        title: String,
        appName: String,
        message: String,
        actionCount: Int,
        hasInlineReply: Boolean,
        hasBigPicture: Boolean,
        maxNotificationLines: Int,
        maxExpandedWidthDp: Float,
        isKeyboardActive: Boolean = false
    ): NotificationCardSize {
        val targetW = maxExpandedWidthDp.coerceAtLeast(260f)
        val effectiveActions = if (actionCount > 0) actionCount.coerceAtMost(3) else if (hasInlineReply) 1 else 0

        val usableMsgW = (targetW - 28f - 46f - 12f).coerceAtLeast(120f)
        val charsPerLine = (usableMsgW / 6.8f).toInt().coerceAtLeast(16)
        val lineLimit = maxNotificationLines.coerceAtLeast(2).coerceAtMost(8)
        val visibleLines = if (message.isBlank()) {
            0
        } else {
            val wrapped = message.split('\n').sumOf { line ->
                ((line.length.coerceAtLeast(1) - 1) / charsPerLine) + 1
            }
            wrapped.coerceIn(1, lineLimit)
        }

        val headerH = 39f
        val bodyH = if (visibleLines > 0) 2f + (visibleLines * 17f) else 0f
        val topBlockH = maxOf(50f, headerH + bodyH)
        val imageH = if (hasBigPicture) 88f else 0f
        val bottomH = if (effectiveActions > 0 || isKeyboardActive) 46f else 0f
        val targetH = (36f + topBlockH + imageH + bottomH).coerceIn(94f, 336f)

        return NotificationCardSize(widthDp = targetW, heightDp = targetH)
    }
}
