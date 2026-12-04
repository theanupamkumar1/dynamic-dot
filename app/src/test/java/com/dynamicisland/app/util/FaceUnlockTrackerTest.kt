package com.dynamicisland.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceUnlockTrackerTest {

    @Test
    fun faceUnlockSuccess_stayOnLockscreen_fastCameraCloseShowsUnlockedNeverError() {
        val tracker = FaceUnlockTracker()

        assertEquals(
            FaceUnlockTracker.Action.SHOW_SCANNING,
            tracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            tracker.onFrontCameraAvailable(nowMs = 1900L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.SHOW_UNLOCKED,
            tracker.onPostCloseCheck(
                nowMs = 2080L,
                isKeyguardLocked = true,
                isInteractive = true
            )
        )
        // Swipe up later -> no duplicate unlock animation on home screen
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            tracker.onKeyguardDismissed()
        )
    }

    @Test
    fun faceUnlockSuccess_skipLockscreen_fastOrSlowUnlockShowsUnlockedNeverError() {
        // Fast accept dismissing keyguard within 180ms
        val fastTracker = FaceUnlockTracker()
        assertEquals(
            FaceUnlockTracker.Action.SHOW_SCANNING,
            fastTracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            fastTracker.onFrontCameraAvailable(nowMs = 1800L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.SHOW_UNLOCKED,
            fastTracker.onPostCloseCheck(
                nowMs = 1980L,
                isKeyguardLocked = false,
                isInteractive = true
            )
        )

        // Slow 3.3s accept where keyguard dismisses at +340ms
        val slowTracker = FaceUnlockTracker()
        slowTracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        slowTracker.onFrontCameraAvailable(nowMs = 4340L, isKeyguardLocked = true, isInteractive = true)
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            slowTracker.onPostCloseCheck(nowMs = 4520L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.SHOW_UNLOCKED,
            slowTracker.onPostCloseCheck(nowMs = 4680L, isKeyguardLocked = false, isInteractive = true)
        )
    }

    @Test
    fun faceUnlockSuccess_skipLockscreen_keyguardDismissesBeforeTimerFires_showsUnlocked() {
        val tracker = FaceUnlockTracker()
        tracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        tracker.onFrontCameraAvailable(nowMs = 1700L, isKeyguardLocked = true, isInteractive = true)

        assertEquals(
            FaceUnlockTracker.Action.SHOW_UNLOCKED,
            tracker.onKeyguardDismissed()
        )
    }

    @Test
    fun faceUnlockFailure_slowScanStillLockedAt340ms_showsErrorThenDismissesOnFingerprint() {
        val tracker = FaceUnlockTracker()

        assertEquals(
            FaceUnlockTracker.Action.SHOW_SCANNING,
            tracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            tracker.onFrontCameraAvailable(nowMs = 4200L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            tracker.onPostCloseCheck(nowMs = 4380L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.SHOW_ERROR,
            tracker.onPostCloseCheck(nowMs = 4540L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.DISMISS,
            tracker.onKeyguardDismissed()
        )
    }

    @Test
    fun fingerprintUnlockWhileCameraScanning_dismissesImmediatelyBeforeHomeScreen() {
        val tracker = FaceUnlockTracker()

        assertEquals(
            FaceUnlockTracker.Action.SHOW_SCANNING,
            tracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        )
        // Fingerprint unlocks before camera closes -> DISMISS immediately
        assertEquals(
            FaceUnlockTracker.Action.DISMISS,
            tracker.onKeyguardDismissed()
        )
        // Late camera disconnect after unlock is ignored
        assertEquals(
            FaceUnlockTracker.Action.NONE,
            tracker.onFrontCameraAvailable(nowMs = 1400L, isKeyguardLocked = false, isInteractive = true)
        )
    }

    @Test
    fun fingerprintUnlockAlreadyUnlockedBeforeCameraClose_dismissesImmediately() {
        val tracker = FaceUnlockTracker()

        assertEquals(
            FaceUnlockTracker.Action.SHOW_SCANNING,
            tracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        )
        assertEquals(
            FaceUnlockTracker.Action.DISMISS,
            tracker.onFrontCameraAvailable(nowMs = 1350L, isKeyguardLocked = false, isInteractive = true)
        )
    }

    @Test
    fun screenOff_resetsStateAndDismisses() {
        val tracker = FaceUnlockTracker()

        tracker.onFrontCameraUnavailable(nowMs = 1000L, isKeyguardLocked = true, isInteractive = true)
        assertEquals(FaceUnlockTracker.Action.DISMISS, tracker.onScreenOff())
        assertEquals(FaceUnlockTracker.Action.NONE, tracker.onKeyguardDismissed())
    }
}
