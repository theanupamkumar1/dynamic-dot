package com.dynamicisland.app.util

import com.dynamicisland.app.model.NavDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterHelperTest {

    @Test
    fun ignoresGroupSummaryAndLowImportanceNotifications() {
        assertTrue(
            NotificationFilterHelper.shouldIgnoreGeneralNotification(
                isGroupSummary = true,
                importance = 4, // IMPORTANCE_HIGH
                isOnlyAlertOnce = false,
                isLocalOnly = false,
                ageMs = 100L,
                isAlreadySeenKey = false,
                isSameSignature = false,
                isPreviouslyDismissed = false
            )
        )

        assertTrue(
            NotificationFilterHelper.shouldIgnoreGeneralNotification(
                isGroupSummary = false,
                importance = 1, // IMPORTANCE_MIN
                isOnlyAlertOnce = false,
                isLocalOnly = false,
                ageMs = 100L,
                isAlreadySeenKey = false,
                isSameSignature = false,
                isPreviouslyDismissed = false
            )
        )
    }

    @Test
    fun ignoresStaleOrPreviouslyDismissedSilentUpdates() {
        // Stale > 30s old notification (e.g. lingering sync update) must not ghost-pop
        assertTrue(
            NotificationFilterHelper.shouldIgnoreGeneralNotification(
                isGroupSummary = false,
                importance = 4,
                isOnlyAlertOnce = false,
                isLocalOnly = false,
                ageMs = 45_000L,
                isAlreadySeenKey = false,
                isSameSignature = false,
                isPreviouslyDismissed = false
            )
        )

        // Already dismissed notification re-updating silently with FLAG_ONLY_ALERT_ONCE stays dismissed
        assertTrue(
            NotificationFilterHelper.shouldIgnoreGeneralNotification(
                isGroupSummary = false,
                importance = 4,
                isOnlyAlertOnce = true,
                isLocalOnly = false,
                ageMs = 500L,
                isAlreadySeenKey = true,
                isSameSignature = false,
                isPreviouslyDismissed = true
            )
        )

        // Identical signature already shown -> ignored
        assertTrue(
            NotificationFilterHelper.shouldIgnoreGeneralNotification(
                isGroupSummary = false,
                importance = 4,
                isOnlyAlertOnce = false,
                isLocalOnly = false,
                ageMs = 200L,
                isAlreadySeenKey = true,
                isSameSignature = true,
                isPreviouslyDismissed = false
            )
        )
    }

    @Test
    fun allowsGenuineRealtimeNotifications() {
        assertFalse(
            NotificationFilterHelper.shouldIgnoreGeneralNotification(
                isGroupSummary = false,
                importance = 4,
                isOnlyAlertOnce = false,
                isLocalOnly = false,
                ageMs = 500L,
                isAlreadySeenKey = false,
                isSameSignature = false,
                isPreviouslyDismissed = false
            )
        )
    }

    @Test
    fun shouldDismissOnHorizontalSwipe_allowsDismissForNotificationsAlertsOrSingleTask() {
        assertTrue(
            NotificationFilterHelper.shouldDismissOnHorizontalSwipe(
                swipeDismissEnabled = true,
                taskCount = 2,
                isTransientOrNotification = true
            )
        )
        assertTrue(
            NotificationFilterHelper.shouldDismissOnHorizontalSwipe(
                swipeDismissEnabled = true,
                taskCount = 1,
                isTransientOrNotification = false
            )
        )
        // Multiple ongoing background tasks (e.g., Media + Timer) cycle instead of accidental dismiss
        assertFalse(
            NotificationFilterHelper.shouldDismissOnHorizontalSwipe(
                swipeDismissEnabled = true,
                taskCount = 2,
                isTransientOrNotification = false
            )
        )
        assertFalse(
            NotificationFilterHelper.shouldDismissOnHorizontalSwipe(
                swipeDismissEnabled = false,
                taskCount = 1,
                isTransientOrNotification = true
            )
        )
    }

    @Test
    fun shouldIgnoreForDnd_respectsPriorityAllowedNotificationsAndSuppressesMutedOnes() {
        // Priority DND active (2): app allowed by system DND priority -> DO NOT drop
        assertFalse(
            NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = 2,
                isCallOrAlarm = false,
                isAlarm = false,
                matchesInterruptionFilter = true,
                isPeekSuppressed = false
            )
        )

        // Priority DND active (2): notification suppressed by DND -> drop
        assertTrue(
            NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = 2,
                isCallOrAlarm = false,
                isAlarm = false,
                matchesInterruptionFilter = false,
                isPeekSuppressed = true
            )
        )

        // Total silence (3): drops general messages, keeps alarms/calls
        assertTrue(
            NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = 3,
                isCallOrAlarm = false,
                isAlarm = false,
                matchesInterruptionFilter = true,
                isPeekSuppressed = false
            )
        )
        assertFalse(
            NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = 3,
                isCallOrAlarm = true,
                isAlarm = true,
                matchesInterruptionFilter = true,
                isPeekSuppressed = false
            )
        )

        // Active media transport sessions still drive the live music pill under Priority DND
        assertFalse(
            NotificationFilterHelper.shouldIgnoreForDnd(
                ignoreDnd = true,
                interruptionFilter = 2,
                isCallOrAlarm = false,
                isAlarm = false,
                matchesInterruptionFilter = false,
                isPeekSuppressed = true,
                isMediaTransport = true
            )
        )
    }

    @Test
    fun autoExpandPackages_filtersPerAppSelectionCorrectly() {
        assertFalse(
            NotificationFilterHelper.shouldAutoExpandPackage(
                autoExpandEnabled = false,
                autoExpandAllApps = true,
                autoExpandPackages = emptySet(),
                packageName = "com.whatsapp"
            )
        )
        assertTrue(
            NotificationFilterHelper.shouldAutoExpandPackage(
                autoExpandEnabled = true,
                autoExpandAllApps = true,
                autoExpandPackages = emptySet(),
                packageName = "com.whatsapp"
            )
        )
        assertTrue(
            NotificationFilterHelper.shouldAutoExpandPackage(
                autoExpandEnabled = true,
                autoExpandAllApps = false,
                autoExpandPackages = setOf("com.whatsapp"),
                packageName = "com.whatsapp"
            )
        )
        assertFalse(
            NotificationFilterHelper.shouldAutoExpandPackage(
                autoExpandEnabled = true,
                autoExpandAllApps = false,
                autoExpandPackages = setOf("com.whatsapp"),
                packageName = "com.instagram.android"
            )
        )
    }

    @Test
    fun systemLiveActivity_exemptsTimersRecordingCallsAndScreenRecord() {
        assertTrue(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "com.google.android.deskclock",
                category = "alarm",
                title = "Timer",
                text = "04:59",
                hasMediaSession = false
            )
        )
        assertTrue(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "com.android.systemui",
                category = null,
                title = "Screen recording",
                text = "Tap to stop recording",
                hasMediaSession = false
            )
        )
        assertFalse(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "com.instagram.android",
                category = "social",
                title = "New DM",
                text = "Check this out",
                hasMediaSession = false
            )
        )
    }

    @Test
    fun classifyClockNotification_separatesUpcomingAlarmsFromTimersAndStopwatch() {
        val nowMs = 1_700_000_000_000L

        // Bug #1: Upcoming alarm saying "Alarm will go off in 1 hour (10:30)" must NOT become a Timer!
        assertEquals(
            ClockNotificationKind.NONE,
            NotificationFilterHelper.classifyClockNotification(
                pkg = "com.google.android.deskclock",
                channelId = "UpcomingAlarms",
                category = "alarm",
                title = "Upcoming alarm",
                text = "Mon 10:30 • Alarm will go off in 1 hour",
                hasChronometer = false,
                actionTitles = listOf("Dismiss now"),
                nowMs = nowMs,
                whenMs = nowMs + 3_600_000L
            )
        )

        // Real Timer notification with chronometer / pause & +1:00 actions -> TIMER
        assertEquals(
            ClockNotificationKind.TIMER,
            NotificationFilterHelper.classifyClockNotification(
                pkg = "com.google.android.deskclock",
                channelId = "timer_v2",
                category = null,
                title = "05:00",
                text = "Kitchen Timer",
                hasChronometer = true,
                actionTitles = listOf("Pause", "+1:00", "Reset"),
                nowMs = nowMs,
                whenMs = nowMs + 300_000L
            )
        )

        // Stopwatch notification with Lap / Pause -> STOPWATCH
        assertEquals(
            ClockNotificationKind.STOPWATCH,
            NotificationFilterHelper.classifyClockNotification(
                pkg = "com.google.android.deskclock",
                channelId = "Stopwatch",
                category = "stopwatch",
                title = "Stopwatch",
                text = "00:14",
                hasChronometer = true,
                actionTitles = listOf("Lap", "Pause"),
                nowMs = nowMs,
                whenMs = nowMs - 14_000L
            )
        )

        // Group summary shell when Timer + Stopwatch run simultaneously must NOT spawn a 3rd pill stuck at 0:00
        assertEquals(
            ClockNotificationKind.NONE,
            NotificationFilterHelper.classifyClockNotification(
                pkg = "com.google.android.deskclock",
                channelId = "Stopwatch",
                category = "stopwatch",
                title = "Stopwatch",
                text = "",
                hasChronometer = false,
                actionTitles = emptyList(),
                nowMs = nowMs,
                whenMs = nowMs,
                isGroupSummary = true
            )
        )
    }

    @Test
    fun callClassifier_excludesAiVoiceAssistantsAndPostCallSummaries() {
        // ChatGPT Voice using CATEGORY_CALL must NOT activate Call Pill
        assertFalse(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.openai.chatgpt",
                category = "call",
                title = "ChatGPT",
                text = "Voice session active",
                actionTitles = listOf("End"),
                hasCallStyleExtras = true,
                isOngoing = true
            )
        )

        // Gemini Live listening via mic must NOT activate Call Pill
        assertFalse(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.google.android.apps.googlequicksearchbox",
                category = "call",
                title = "Gemini Live",
                text = "Listening...",
                actionTitles = listOf("Pause"),
                hasCallStyleExtras = false,
                isOngoing = true
            )
        )

        // Truecaller post-call / missed call summary must NOT trigger or sustain Call Pill
        assertFalse(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.truecaller",
                category = null,
                title = "Missed call",
                text = "+91 98765 43210 • 2m ago",
                actionTitles = listOf("Call back", "Message"),
                hasCallStyleExtras = false,
                isOngoing = false
            )
        )

        // Real incoming Phone call with Answer & Decline -> true, and incoming = true
        assertTrue(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.google.android.dialer",
                category = "call",
                title = "John Doe",
                text = "Mobile",
                actionTitles = listOf("Decline", "Answer"),
                hasCallStyleExtras = true,
                isOngoing = true
            )
        )
        assertTrue(
            NotificationFilterHelper.isIncomingCallNotification(
                title = "John Doe",
                text = "Mobile",
                actionTitles = listOf("Decline", "Answer"),
                hasAnswerExtraIntent = true,
                isTelecomRinging = true
            )
        )
        // Ongoing answered call without answer intent -> incoming = false
        assertFalse(
            NotificationFilterHelper.isIncomingCallNotification(
                title = "John Doe",
                text = "00:12",
                actionTitles = listOf("Hang up", "Speaker"),
                hasAnswerExtraIntent = false,
                isTelecomRinging = false
            )
        )
    }

    @Test
    fun navigationClassifier_ignoresOrdinaryMapsNotifications() {
        // Bug #6: Normal Maps notification (review/traffic/saved place) must NOT open Navigation pill
        assertFalse(
            NotificationFilterHelper.isActiveNavigationNotification(
                pkg = "com.google.android.apps.maps",
                category = "recommendation",
                channelId = "Recommendations",
                isOngoing = false,
                title = "Your photo reached 1,000 views",
                text = "See how your contributions help others",
                subText = "",
                actionTitles = emptyList()
            )
        )

        // Real active route with Exit Navigation & ongoing -> true
        assertTrue(
            NotificationFilterHelper.isActiveNavigationNotification(
                pkg = "com.google.android.apps.maps",
                category = "navigation",
                channelId = "Navigation",
                isOngoing = true,
                title = "350 m • Turn right onto MG Road",
                text = "Turn right onto MG Road",
                subText = "12 min (4.1 km)",
                actionTitles = listOf("Exit navigation")
            )
        )
    }

    @Test
    fun whatsappChatWithMuteAction_neverTriggersCallPill() {
        // Bug #5 regression guard: WhatsApp chats have [Reply, Mark as read, Mute] — "Mute" is mute chat, NOT a call!
        assertFalse(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.whatsapp",
                category = "msg",
                title = "Instinct",
                text = "Main badhiya bro 😊",
                actionTitles = listOf("Reply", "Mark as read", "Mute"),
                hasCallStyleExtras = false,
                isOngoing = false
            )
        )
        assertFalse(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.whatsapp",
                category = null,
                title = "Group Chat",
                text = "See you tomorrow",
                actionTitles = listOf("Reply", "Mute"),
                hasCallStyleExtras = false,
                isOngoing = false
            )
        )
    }

    @Test
    fun progressAndScreenshotAndScreenRecord_bypassAllowlistAsSystemLive() {
        assertTrue(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "com.android.providers.downloads",
                category = "progress",
                channelId = "downloads",
                title = "Downloading update.zip",
                text = "64%",
                hasMediaSession = false,
                hasProgress = true
            )
        )
        assertTrue(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "com.android.systemui",
                category = null,
                channelId = "screenshot",
                title = "Screenshot saved",
                text = "Tap to share",
                hasMediaSession = false
            )
        )
        assertTrue(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "in.swiggy.android",
                category = null,
                channelId = "live_order",
                title = "Order on the way",
                text = "Arriving in 6 mins",
                hasMediaSession = false,
                isOngoing = true
            )
        )
        assertFalse(
            NotificationFilterHelper.isSystemLiveActivity(
                pkg = "in.swiggy.android",
                category = "promo",
                channelId = "promos",
                title = "60% OFF!",
                text = "Use coupon SWIGGYIT",
                hasMediaSession = false,
                isOngoing = false
            )
        )
    }

    @Test
    fun parseNavigationData_parsesLiveGoogleMapsWithoutSpoofingDestinationFromSubText() {
        // Real Google Maps ProgressStyle payload: text is null and subText is "Arrive 2:53 am"
        val straight = NotificationFilterHelper.parseNavigationData(
            rawTitle = "Head towards Wazidpur Rd",
            rawBody = "",
            rawSubText = "Arrive 2:53 am"
        )
        assertEquals(NavDirection.STRAIGHT, straight.direction)
        assertEquals("", straight.distanceText)
        assertEquals("Head towards Wazidpur Rd", straight.instruction)
        assertEquals("Arrive 2:53 am", straight.etaText)

        // Real Google Maps turn-right payload: distance + instruction in title, ETA in subText
        val turnRight = NotificationFilterHelper.parseNavigationData(
            rawTitle = "230 m · Turn right onto Wazidpur Rd",
            rawBody = "",
            rawSubText = "Arrive 2:53 am"
        )
        assertEquals(NavDirection.TURN_RIGHT, turnRight.direction)
        assertEquals("230 m", turnRight.distanceText)
        assertEquals("Turn right onto Wazidpur Rd", turnRight.instruction)
        assertEquals("Arrive 2:53 am", turnRight.etaText)

        // Split title + body format
        val split = NotificationFilterHelper.parseNavigationData(
            rawTitle = "350 m",
            rawBody = "Turn left onto MG Road",
            rawSubText = "12 min (4.1 km)"
        )
        assertEquals(NavDirection.TURN_LEFT, split.direction)
        assertEquals("350 m", split.distanceText)
        assertEquals("Turn left onto MG Road", split.instruction)
        assertEquals("12 min (4.1 km)", split.etaText)

        // Explicit arrival text in instruction IS DESTINATION
        val arrived = NotificationFilterHelper.parseNavigationData(
            rawTitle = "You have arrived at India Gate",
            rawBody = "",
            rawSubText = ""
        )
        assertEquals(NavDirection.DESTINATION, arrived.direction)
    }

    @Test
    fun parseNavigationData_extractsLiveDistanceAndEtaFromRemoteTextsAndSubText() {
        val fromRemoteViews = NotificationFilterHelper.parseNavigationData(
            rawTitle = "Turn right onto Ring Rd",
            rawBody = "",
            rawSubText = "",
            remoteTexts = listOf("450 m", "14 min · 5.2 km")
        )
        assertEquals(NavDirection.TURN_RIGHT, fromRemoteViews.direction)
        assertEquals("450 m", fromRemoteViews.distanceText)
        assertEquals("Turn right onto Ring Rd", fromRemoteViews.instruction)
        assertEquals("14 min · 5.2 km", fromRemoteViews.etaText)

        val distanceInSubText = NotificationFilterHelper.parseNavigationData(
            rawTitle = "Keep left onto NH48",
            rawBody = "",
            rawSubText = "1.2 km · 8 min"
        )
        assertEquals("1.2 km", distanceInSubText.distanceText)
        assertEquals("1.2 km · 8 min", distanceInSubText.etaText)
    }

    @Test
    fun shouldIgnoreForDnd_keepsOngoingLiveRecorderActiveUnderPriorityDnd() {
        // Without isOngoingLiveActivity, a DND-suppressed notification is dropped
        val suppressedRegular = NotificationFilterHelper.shouldIgnoreForDnd(
            ignoreDnd = true,
            interruptionFilter = 2,
            isCallOrAlarm = false,
            isAlarm = false,
            matchesInterruptionFilter = false,
            isPeekSuppressed = true,
            isMediaTransport = false,
            isOngoingLiveActivity = false
        )
        assertTrue(suppressedRegular)

        // Active ongoing live recorder/navigation stays visible & interactive under DND
        val keptLiveRecorder = NotificationFilterHelper.shouldIgnoreForDnd(
            ignoreDnd = true,
            interruptionFilter = 2,
            isCallOrAlarm = false,
            isAlarm = false,
            matchesInterruptionFilter = false,
            isPeekSuppressed = true,
            isMediaTransport = false,
            isOngoingLiveActivity = true
        )
        assertFalse(keptLiveRecorder)
    }

    @Test
    fun computeNotificationCardSizeDp_scalesWidthAndHeightResponsively() {
        val shortMsg = NotificationFilterHelper.computeNotificationCardSizeDp(
            title = "Mom",
            appName = "WhatsApp",
            message = "Ok",
            actionCount = 0,
            hasInlineReply = false,
            hasBigPicture = false,
            maxNotificationLines = 6,
            maxExpandedWidthDp = 364f
        )
        assertEquals(364f, shortMsg.widthDp, 0.1f)
        assertTrue(shortMsg.heightDp in 94f..110f)

        val twoActionMsg = NotificationFilterHelper.computeNotificationCardSizeDp(
            title = "Alex",
            appName = "Messages",
            message = "See you at 6?",
            actionCount = 2,
            hasInlineReply = false,
            hasBigPicture = false,
            maxNotificationLines = 6,
            maxExpandedWidthDp = 364f
        )
        assertEquals(364f, twoActionMsg.widthDp, 0.1f)
        assertTrue(twoActionMsg.heightDp in 130f..155f)

        val longMsgWithPhoto = NotificationFilterHelper.computeNotificationCardSizeDp(
            title = "Team Project Update",
            appName = "Gmail",
            message = "Please review the attached sprint release notes and deployment checklist before tonight's rollout.",
            actionCount = 3,
            hasInlineReply = false,
            hasBigPicture = true,
            maxNotificationLines = 6,
            maxExpandedWidthDp = 364f
        )
        assertEquals(364f, longMsgWithPhoto.widthDp, 0.1f)
        assertTrue(longMsgWithPhoto.heightDp > twoActionMsg.heightDp)
    }

    @Test
    fun callClassifier_detectsTeamsMeetingAndIgnoresTeamsChat() {
        assertTrue(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.microsoft.teams",
                category = "call",
                title = "Daily Standup",
                text = "Meeting in progress",
                actionTitles = listOf("Mute", "Leave"),
                hasCallStyleExtras = false,
                isOngoing = true
            )
        )
        assertTrue(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.microsoft.teams",
                category = null,
                title = "Sprint Sync",
                text = "Tap to return to meeting",
                actionTitles = listOf("Mute", "Leave"),
                hasCallStyleExtras = true,
                isOngoing = true
            )
        )
        assertFalse(
            NotificationFilterHelper.isPhoneOrVoipCall(
                pkg = "com.microsoft.teams",
                category = "msg",
                title = "Rahul",
                text = "Can you join the call?",
                actionTitles = listOf("Reply", "Mark as read"),
                hasCallStyleExtras = false,
                isOngoing = false
            )
        )
    }
}
