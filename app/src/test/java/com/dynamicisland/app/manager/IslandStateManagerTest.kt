package com.dynamicisland.app.manager

import com.dynamicisland.app.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateManagerTest {

    private lateinit var manager: IslandStateManager
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        manager = IslandStateManager.instance
        manager.alwaysShowAmbient = false
        manager.clearAllTasks()
        manager.collapseIsland()
        manager.setForegroundPackage(null)
        manager.onTaskDismissedByUser = null
        manager.onMediaStop = null
    }

    @After
    fun teardown() {
        manager.clearAllTasks()
        Dispatchers.resetMain()
    }

    @Test
    fun testPriorityArbitration_CallOverMedia() = runTest {
        val media = MediaTask(title = "Sparks", artist = "Coldplay", isPlaying = true)
        val call = CallTask(callerName = "Anupam", isIncoming = true)

        manager.postTask(media)
        assertEquals(media.id, manager.primaryTask.value?.id)
        assertEquals(IslandMode.COLLAPSED_SINGLE, manager.islandMode.value)

        // Incoming Call has higher priority than Media
        manager.postTask(call)
        assertEquals(call.id, manager.primaryTask.value?.id)
        // Secondary task should be media (split / dual-island)
        assertEquals(media.id, manager.secondaryTask.value?.id)
        assertEquals(IslandMode.COLLAPSED_SPLIT, manager.islandMode.value)
    }

    @Test
    fun testPriorityArbitration_AlertOverCall() = runTest {
        try {
            val call = CallTask(callerName = "Anupam", isIncoming = false, durationSeconds = 30)
            val alert = ChargingAlert(batteryPercent = 62, isCharging = true, wattage = "67W Fast")

            manager.postTask(call)
            manager.postTask(alert)

            // Alert has higher priority than Call
            assertEquals(alert.id, manager.primaryTask.value?.id)
            assertEquals(call.id, manager.secondaryTask.value?.id)
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun testExpandAndCollapseTransitions() = runTest {
        val media = MediaTask(title = "Sparks", artist = "Coldplay", isPlaying = true)
        manager.postTask(media)

        assertEquals(IslandMode.COLLAPSED_SINGLE, manager.islandMode.value)

        manager.expandIsland()
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        manager.collapseIsland()
        assertEquals(IslandMode.COLLAPSED_SINGLE, manager.islandMode.value)
    }

    @Test
    fun testRemoveTask_RestoresLowerPriority() = runTest {
        try {
            val media = MediaTask(title = "Sparks", artist = "Coldplay", isPlaying = true)
            val timer = TimerTask(label = "Timer", remainingSeconds = 207)

            manager.postTask(media)
            manager.postTask(timer)

            // Timer has higher priority than media
            assertEquals(timer.id, manager.primaryTask.value?.id)

            // Removing timer restores media as primary
            manager.removeTask(timer.id)
            assertEquals(media.id, manager.primaryTask.value?.id)
            assertNull(manager.secondaryTask.value)
            assertEquals(IslandMode.COLLAPSED_SINGLE, manager.islandMode.value)
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun testAmbientState_WhenNoTasks() = runTest {
        manager.alwaysShowAmbient = true
        manager.clearAllTasks()

        val primary = manager.primaryTask.value
        assertNotNull(primary)
        assertTrue(primary is AmbientTask)
        assertEquals(IslandMode.AMBIENT, manager.islandMode.value)
    }

    @Test
    fun testForegroundAppAutoHiding() = runTest {
        val spotifyMedia = MediaTask(
            title = "Starboy",
            artist = "The Weeknd",
            isPlaying = true,
            packageName = "com.spotify.music"
        )
        manager.postTask(spotifyMedia)

        // Initially no foreground app set
        assertFalse(manager.isForegroundAppMatching.value)

        // When user switches to Spotify app on screen:
        manager.setForegroundPackage("com.spotify.music")
        assertTrue(manager.isForegroundAppMatching.value)

        // When user switches to WhatsApp:
        manager.setForegroundPackage("com.whatsapp")
        assertFalse(manager.isForegroundAppMatching.value)

        // When returning to home screen / launcher (no package or launcher):
        manager.setForegroundPackage(null)
        assertFalse(manager.isForegroundAppMatching.value)
    }

    @Test
    fun testArtworkColorTintingPreserved() = runTest {
        val media = MediaTask(
            title = "Blinding Lights",
            artist = "The Weeknd",
            isPlaying = true,
            packageName = "com.spotify.music",
            accentColor = 0xFF1DB954L // Spotify green
        )
        manager.postTask(media)

        val active = manager.primaryTask.value as? MediaTask
        assertNotNull(active)
        assertEquals(0xFF1DB954L, active?.accentColor)
    }

    @Test
    fun testCycleStackedTasks() = runTest {
        try {
            val media = MediaTask(title = "Track", artist = "Artist", isPlaying = true)
            val timer = TimerTask(label = "Oven", remainingSeconds = 120)

            manager.postTask(media)
            manager.postTask(timer)

            // Timer has higher priority (80 vs 50)
            assertEquals(timer.id, manager.primaryTask.value?.id)
            assertEquals(media.id, manager.secondaryTask.value?.id)

            // Swipe / cycle forward
            manager.cycleStackedTasks(forward = true)
            assertEquals(media.id, manager.primaryTask.value?.id)
            assertEquals(timer.id, manager.secondaryTask.value?.id)

            // Cycle backward
            manager.cycleStackedTasks(forward = false)
            assertEquals(timer.id, manager.primaryTask.value?.id)
            assertEquals(media.id, manager.secondaryTask.value?.id)
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun testStopAndDismissActiveTask() = runTest {
        var mediaStopCalled = false
        manager.onMediaStop = { mediaStopCalled = true }

        val media = MediaTask(title = "Song", artist = "Band", isPlaying = true)
        manager.postTask(media)
        assertEquals(media.id, manager.primaryTask.value?.id)

        // Stop and dismiss (e.g. left swipe on expanded card)
        manager.stopAndDismissActiveTask()
        assertTrue(mediaStopCalled)
        assertNotEquals(media.id, manager.primaryTask.value?.id)
    }

    @Test
    fun testNotificationPanelAutoCollapse() = runTest {
        val media = MediaTask(title = "Song", artist = "Band", isPlaying = true)
        manager.postTask(media)
        manager.expandIsland()
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        // Pulling down notification shade automatically collapses expanded card
        manager.setNotificationPanelOpen(true)
        assertEquals(IslandMode.COLLAPSED_SINGLE, manager.islandMode.value)
    }

    @Test
    fun testNewNotificationPromotesOverOlderNotificationAndCollapsesExpanded() = runTest {
        val whatsappOld = NotificationTask(
            id = "msg_101",
            title = "Alice",
            message = "Earlier message",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            timestamp = 1000L,
            autoDismissSeconds = null
        )
        manager.postTask(whatsappOld)
        manager.expandIsland()
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)
        assertEquals(whatsappOld.id, manager.primaryTask.value?.id)

        // New realtime notification arrives from another app
        val telegramNew = NotificationTask(
            id = "msg_202",
            title = "Bob",
            message = "New realtime ping",
            packageName = "org.telegram.messenger",
            appName = "Telegram",
            timestamp = 2000L,
            autoDismissSeconds = null
        )
        manager.postTask(telegramNew)

        // Must immediately focus the new realtime notification in default collapsed position, NOT stay expanded on old one
        assertEquals(telegramNew.id, manager.primaryTask.value?.id)
        assertEquals(whatsappOld.id, manager.secondaryTask.value?.id)
        assertNotEquals(IslandMode.EXPANDED, manager.islandMode.value)
    }

    @Test
    fun testNewNotificationTakesSpotlightOverActiveMedia() = runTest {
        val media = MediaTask(title = "Starboy", artist = "The Weeknd", isPlaying = true)
        manager.postTask(media)
        assertEquals(media.id, manager.primaryTask.value?.id)

        val notif = NotificationTask(
            id = "msg_303",
            title = "Instinct",
            message = "Hello!",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            autoDismissSeconds = null
        )
        manager.postTask(notif)

        assertEquals(notif.id, manager.primaryTask.value?.id)
        assertEquals(media.id, manager.secondaryTask.value?.id)

        manager.removeTask(notif.id)
        assertEquals(media.id, manager.primaryTask.value?.id)
    }

    @Test
    fun testExpandedTimeoutPausesWhileTypingAndResumesAfterFinish() = runTest {
        val notif = NotificationTask(
            id = "msg_reply_test",
            title = "Alex",
            message = "Can you check this?",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            autoDismissSeconds = null
        )
        manager.postTask(notif)
        manager.expandIsland(autoCollapseSeconds = 4)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        // User starts typing inline reply after 2s
        testDispatcher.scheduler.advanceTimeBy(2000L)
        manager.setKeyboardInputActive(true)

        // Even well past the initial 4s timeout (12s total), card MUST remain expanded while typing
        testDispatcher.scheduler.advanceTimeBy(12000L)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        // When user cancels/closes reply input, timeout starts cleanly again (4s)
        manager.setKeyboardInputActive(false)
        testDispatcher.scheduler.advanceTimeBy(2500L)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        testDispatcher.scheduler.advanceTimeBy(1600L)
        assertNotEquals(IslandMode.EXPANDED, manager.islandMode.value)
    }

    @Test
    fun testExpandedTimeoutResetsOnUserInteraction() = runTest {
        val media = MediaTask(title = "Track", artist = "Artist", isPlaying = true, autoDismissSeconds = null)
        manager.postTask(media)
        manager.expandIsland(autoCollapseSeconds = 4)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        // At 3s, user taps Next/Pause/Seek -> resets 4s countdown
        testDispatcher.scheduler.advanceTimeBy(3000L)
        manager.notifyExpandedInteraction()

        // At 5s total (2s after interaction), still expanded!
        testDispatcher.scheduler.advanceTimeBy(2000L)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)

        // At 7.1s total (4.1s after interaction with no more taps), collapses!
        testDispatcher.scheduler.advanceTimeBy(2100L)
        assertEquals(IslandMode.COLLAPSED_SINGLE, manager.islandMode.value)
    }

    @Test
    fun testDismissTaskByUserInvokesCallbackAndRemovesTask() = runTest {
        var dismissedTaskId: String? = null
        manager.onTaskDismissedByUser = { dismissedTaskId = it.id }

        val media = MediaTask(title = "Song", artist = "Band", isPlaying = true)
        val notif = NotificationTask(
            id = "msg_dismiss",
            title = "Bob",
            message = "Ping",
            packageName = "com.whatsapp",
            appName = "WhatsApp"
        )
        manager.postTask(media)
        manager.postTask(notif)

        assertEquals(notif.id, manager.primaryTask.value?.id)
        manager.dismissTaskByUser(notif.id)

        assertEquals(notif.id, dismissedTaskId)
        assertEquals(media.id, manager.primaryTask.value?.id)
        assertEquals(1, manager.taskCount.value)
    }

    @Test
    fun testAutoDismissAndIncomingNotificationsWaitWhileReplyingInExpandedCard() = runTest {
        val whatsapp = NotificationTask(
            id = "msg_reply_pinned",
            title = "Alex",
            message = "Reply to me",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            timestamp = 1000L,
            autoDismissSeconds = 4L
        )
        manager.postTask(whatsapp)
        manager.expandIsland(autoCollapseSeconds = 4)
        manager.setKeyboardInputActive(true)

        // Advance well past both expandedTimeoutSeconds (4s) and autoDismissSeconds (4s)
        testDispatcher.scheduler.advanceTimeBy(15000L)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)
        assertEquals(whatsapp.id, manager.primaryTask.value?.id)

        // Another notification arrives while typing: must NOT hijack primary or collapse reply
        val gmail = NotificationTask(
            id = "msg_other",
            title = "Gmail",
            message = "Receipt",
            packageName = "com.google.android.gm",
            appName = "Gmail",
            timestamp = 5000L,
            autoDismissSeconds = null
        )
        manager.postTask(gmail)
        assertEquals(IslandMode.EXPANDED, manager.islandMode.value)
        assertEquals(whatsapp.id, manager.primaryTask.value?.id)

        // Once user clicks elsewhere (collapseIsland), keyboard pauses clear & card leaves expanded
        manager.collapseIsland()
        assertNotEquals(IslandMode.EXPANDED, manager.islandMode.value)
    }

    @Test
    fun testIdleStateHidesWhenAlwaysOnNotchCoverRemoved() = runTest {
        manager.alwaysShowAmbient = false
        manager.clearAllTasks()
        assertNull(manager.primaryTask.value)
        assertEquals(IslandMode.HIDDEN, manager.islandMode.value)
    }

    @Test
    fun testLiveTickerUpdatesTimerCallAndRecordingCounters() = runTest {
        try {
            manager.postTask(TimerTask(id = "timer_live", label = "Timer", remainingSeconds = 10L, totalSeconds = 60L, isRunning = true, timestamp = 1000L))
            manager.postTask(CallTask(id = "call_live", callerName = "Alex", isIncoming = false, durationSeconds = 5L, timestamp = 2000L))
            manager.postTask(VoiceRecordingTask(id = "rec_live", durationSeconds = 2L, isRecording = true, timestamp = 3000L))

            testDispatcher.scheduler.advanceTimeBy(3100L)

            // Call has priority 80 -> primary; Recording (ts 3000) & Timer (ts 1000) share priority 60 -> secondary & tertiary
            assertEquals(8L, (manager.primaryTask.value as? CallTask)?.durationSeconds)
            assertEquals(5L, (manager.secondaryTask.value as? VoiceRecordingTask)?.durationSeconds)
            assertEquals(7L, (manager.tertiaryTask.value as? TimerTask)?.remainingSeconds)
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun testStopwatchCountsUpAndIncomingCallWaitsUntilAnswered() = runTest {
        try {
            val stopwatch = TimerTask(
                id = "sw_1",
                label = "Stopwatch",
                remainingSeconds = 4L,
                totalSeconds = 0L,
                isRunning = true,
                isStopwatch = true,
                timestamp = 1000L
            )
            val incomingCall = CallTask(
                id = "call_1",
                callerName = "John",
                isIncoming = true,
                durationSeconds = 0L,
                timestamp = 2000L
            )
            manager.postTask(stopwatch)
            manager.postTask(incomingCall)

            // While ringing (isIncoming = true), call duration must stay 0; stopwatch must count UP to 7s
            testDispatcher.scheduler.advanceTimeBy(3100L)
            assertEquals(0L, (manager.primaryTask.value as? CallTask)?.durationSeconds)
            assertEquals(7L, (manager.secondaryTask.value as? TimerTask)?.remainingSeconds)

            // Once answered via markActiveCallsAnswered(), call duration ticks normally
            manager.markActiveCallsAnswered()
            testDispatcher.scheduler.advanceTimeBy(2100L)
            val activeCall = manager.primaryTask.value as? CallTask
            assertEquals(false, activeCall?.isIncoming)
            assertEquals(2L, activeCall?.durationSeconds)

            // Hanging up removes all call tasks cleanly
            manager.removeAllCallTasks()
            assertFalse(manager.hasActiveCall())
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun `hasActiveCallOrNotificationRecorder recognizes call and rec tasks without counting hardware mic task`() = runTest(testDispatcher) {
        manager.clearAllTasks()
        try {
            assertFalse(manager.hasActiveCallOrNotificationRecorder())

            manager.postTask(VoiceRecordingTask(id = "mic_recording_task", durationSeconds = 0L, isRecording = true))
            assertFalse(manager.hasActiveCallOrNotificationRecorder())

            manager.removeTask("mic_recording_task")
            manager.postTask(VoiceRecordingTask(id = "rec_4274", durationSeconds = 5L, isRecording = true))
            assertTrue(manager.hasActiveCallOrNotificationRecorder())

            manager.removeTask("rec_4274")
            assertFalse(manager.hasActiveCallOrNotificationRecorder())

            manager.postTask(CallTask(id = "call_101", callerName = "Test", durationSeconds = 1L, isIncoming = false))
            assertTrue(manager.hasActiveCallOrNotificationRecorder())
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun `promoteTaskToPrimary swaps tapped side bubble with center pill without disturbing other side`() = runTest(testDispatcher) {
        manager.clearAllTasks()
        try {
            val timer = TimerTask(id = "timer_swap", label = "Timer", remainingSeconds = 120L, timestamp = 3000L)
            val nav = NavigationTask(id = "nav_swap", instruction = "Turn left", distanceText = "200 m", timestamp = 2000L)
            val media = MediaTask(id = "media_swap", title = "Song", artist = "Artist", isPlaying = true, timestamp = 1000L)

            manager.postTask(timer)
            manager.postTask(nav)
            manager.postTask(media)

            // Initial priority sort: Nav(70) = primary, Timer(60) = right secondary, Media(50) = left tertiary
            assertEquals(IslandMode.COLLAPSED_TRIPPLE, manager.islandMode.value)
            assertEquals(nav.id, manager.primaryTask.value?.id)
            assertEquals(timer.id, manager.secondaryTask.value?.id)
            assertEquals(media.id, manager.tertiaryTask.value?.id)

            // Tap LEFT bubble (media): Media swaps into Center; Nav moves to LEFT; Right stays Timer
            manager.promoteTaskToPrimary(media.id)
            assertEquals(media.id, manager.primaryTask.value?.id)
            assertEquals(timer.id, manager.secondaryTask.value?.id)
            assertEquals(nav.id, manager.tertiaryTask.value?.id)

            // Tap RIGHT bubble (timer): Timer swaps into Center; Media moves to RIGHT; Left stays Nav
            manager.promoteTaskToPrimary(timer.id)
            assertEquals(timer.id, manager.primaryTask.value?.id)
            assertEquals(media.id, manager.secondaryTask.value?.id)
            assertEquals(nav.id, manager.tertiaryTask.value?.id)
        } finally {
            manager.clearAllTasks()
        }
    }

    @Test
    fun `user promoted lower priority music stays in center and expanded even when higher priority timer and stopwatch update`() = runTest(testDispatcher) {
        manager.clearAllTasks()
        try {
            val timer = TimerTask(id = "timer_1", label = "Timer", remainingSeconds = 120L, totalSeconds = 300L, isRunning = true, timestamp = 3000L)
            val stopwatch = TimerTask(id = "timer_2", label = "Stopwatch", remainingSeconds = 15L, totalSeconds = 0L, isRunning = true, isStopwatch = true, timestamp = 2000L)
            val media = MediaTask(id = "media_task", title = "Sparks", artist = "Coldplay", isPlaying = true, playbackPositionMs = 10000L, timestamp = 1000L)

            manager.postTask(timer)
            manager.postTask(stopwatch)
            manager.postTask(media)

            // Initially Timer leads; Stopwatch Right; Media Left
            assertEquals(timer.id, manager.primaryTask.value?.id)
            assertEquals(stopwatch.id, manager.secondaryTask.value?.id)
            assertEquals(media.id, manager.tertiaryTask.value?.id)

            // User taps/swipes Music into Center
            manager.promoteTaskToPrimary(media.id)
            assertEquals(media.id, manager.primaryTask.value?.id)

            // Background updates fire from Timer, Stopwatch, AND Media playback progress
            manager.postTask(timer.copy(remainingSeconds = 119L, timestamp = 4000L))
            manager.postTask(stopwatch.copy(remainingSeconds = 16L, timestamp = 4500L))
            manager.postTask(media.copy(playbackPositionMs = 11000L, timestamp = 5000L))

            // Music MUST stay in Center! Timer must NOT snap back to primary!
            assertEquals(media.id, manager.primaryTask.value?.id)
            assertEquals(stopwatch.id, manager.secondaryTask.value?.id)
            assertEquals(timer.id, manager.tertiaryTask.value?.id)

            // User expands Music -> Music MUST remain expanded despite ongoing Timer/Stopwatch updates
            manager.expandIsland(autoCollapseSeconds = 4)
            assertEquals(IslandMode.EXPANDED, manager.islandMode.value)
            manager.postTask(timer.copy(remainingSeconds = 118L, timestamp = 6000L))
            manager.postTask(media.copy(playbackPositionMs = 12000L, timestamp = 6500L))
            assertEquals(IslandMode.EXPANDED, manager.islandMode.value)
            assertEquals(media.id, manager.primaryTask.value?.id)
        } finally {
            manager.clearAllTasks()
        }
    }
}
