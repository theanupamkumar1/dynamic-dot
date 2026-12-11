package com.dynamicisland.app.util

/**
 * Pure state machine coordinating front-camera lifecycle with Keyguard state to support BOTH:
 * 1. "Stay on lock screen until swipe up": fast (<2.6s) camera close while keyguard stays locked -> SHOW_UNLOCKED
 * 2. "Skip lock screen" (direct unlock): camera closes right before keyguard unlocks -> SHOW_UNLOCKED
 * 3. Face Unlock fail/timeout: long (>=2.6s) scan ending with keyguard still locked after settle -> SHOW_ERROR
 * 4. Fingerprint / PIN unlock: keyguard unlocks BEFORE or AT camera close -> DISMISS immediately (no late home-screen popup)
 */
class FaceUnlockTracker {

    enum class Action {
        NONE,
        SHOW_SCANNING,
        SHOW_UNLOCKED,
        SHOW_FINGERPRINT_UNLOCKED,
        SHOW_ERROR,
        DISMISS
    }

    private var frontCameraOpen = false
    private var scanStartMs = 0L
    private var cameraClosedMs = 0L
    private var closedWhileLocked = false
    private var resolvedForCycle = false
    private var wasLockedThisCycle = false
    private var lastResolvedAction = Action.NONE

    fun onLockedObserved() {
        wasLockedThisCycle = true
    }

    fun onFrontCameraUnavailable(nowMs: Long, isKeyguardLocked: Boolean, isInteractive: Boolean): Action {
        if (!isKeyguardLocked || !isInteractive) return Action.NONE
        frontCameraOpen = true
        wasLockedThisCycle = true
        scanStartMs = nowMs
        cameraClosedMs = 0L
        closedWhileLocked = false
        resolvedForCycle = false
        lastResolvedAction = Action.NONE
        return Action.SHOW_SCANNING
    }

    fun onFrontCameraAvailable(nowMs: Long, isKeyguardLocked: Boolean, isInteractive: Boolean): Action {
        if (!frontCameraOpen) return Action.NONE
        frontCameraOpen = false
        cameraClosedMs = nowMs
        if (!isInteractive) {
            reset()
            return Action.DISMISS
        }
        if (!isKeyguardLocked) {
            // Keyguard already unlocked BEFORE Face HAL finished tearing down camera (Fingerprint/PIN).
            resolvedForCycle = true
            lastResolvedAction = Action.DISMISS
            return Action.DISMISS
        }
        closedWhileLocked = true
        return Action.NONE
    }

    fun onPostCloseCheck(
        nowMs: Long,
        isKeyguardLocked: Boolean,
        isInteractive: Boolean
    ): Action {
        if (resolvedForCycle || !closedWhileLocked || cameraClosedMs <= 0L) return Action.NONE
        if (!isInteractive) {
            reset()
            return Action.DISMISS
        }
        val scanDurationMs = cameraClosedMs - scanStartMs
        val elapsedSinceClose = nowMs - cameraClosedMs

        if (!isKeyguardLocked) {
            // Skip-Lockscreen Face Unlock dismissed Keyguard right after camera closed.
            resolvedForCycle = true
            val act = if (scanDurationMs >= MIN_SCAN_DURATION_MS) Action.SHOW_UNLOCKED else Action.DISMISS
            lastResolvedAction = act
            return act
        }

        // Keyguard is still locked after camera closed:
        // - Fast close (<2600ms): Stay-on-Lockscreen Face Unlock succeeded (awaiting swipe-up),
        //   or Skip-Lockscreen transition is still settling; resolve as SHOW_UNLOCKED.
        // - Slow close (>=2600ms): wait up to 340ms for late Skip-Lockscreen transition; if still locked -> SHOW_ERROR.
        return if (scanDurationMs < MIN_SCAN_DURATION_MS) {
            resolvedForCycle = true
            lastResolvedAction = Action.DISMISS
            Action.DISMISS
        } else if (scanDurationMs < FAILURE_MIN_SCAN_MS && elapsedSinceClose >= FAST_SETTLE_MS) {
            resolvedForCycle = true
            lastResolvedAction = Action.SHOW_UNLOCKED
            Action.SHOW_UNLOCKED
        } else if (elapsedSinceClose >= SLOW_ERROR_SETTLE_MS) {
            resolvedForCycle = true
            lastResolvedAction = Action.SHOW_ERROR
            Action.SHOW_ERROR
        } else {
            Action.NONE
        }
    }

    fun onKeyguardDismissed(hasFingerprintHardware: Boolean = false): Action {
        if (resolvedForCycle && (lastResolvedAction == Action.SHOW_UNLOCKED || lastResolvedAction == Action.SHOW_FINGERPRINT_UNLOCKED)) {
            wasLockedThisCycle = false
            return Action.NONE
        }
        // Fast Face Unlock: keyguard dismissed while front camera was open OR right after it closed
        if (frontCameraOpen || (!frontCameraOpen && closedWhileLocked && !resolvedForCycle && cameraClosedMs > 0L)) {
            frontCameraOpen = false
            closedWhileLocked = false
            wasLockedThisCycle = false
            resolvedForCycle = true
            lastResolvedAction = Action.SHOW_UNLOCKED
            return Action.SHOW_UNLOCKED
        }
        // Fingerprint / PIN unlock when device was locked without opening front camera
        if (wasLockedThisCycle && hasFingerprintHardware) {
            wasLockedThisCycle = false
            resolvedForCycle = true
            lastResolvedAction = Action.SHOW_FINGERPRINT_UNLOCKED
            return Action.SHOW_FINGERPRINT_UNLOCKED
        }
        val hadActive = frontCameraOpen || closedWhileLocked || lastResolvedAction != Action.NONE
        reset()
        resolvedForCycle = true
        lastResolvedAction = Action.DISMISS
        return if (hadActive) Action.DISMISS else Action.NONE
    }

    fun onScreenOff(): Action {
        val hadActiveCycle = frontCameraOpen || scanStartMs > 0L || closedWhileLocked || lastResolvedAction != Action.NONE
        reset()
        return if (hadActiveCycle) Action.DISMISS else Action.NONE
    }

    fun reset() {
        frontCameraOpen = false
        scanStartMs = 0L
        cameraClosedMs = 0L
        closedWhileLocked = false
        resolvedForCycle = false
        lastResolvedAction = Action.NONE
    }

    companion object {
        const val FAST_SETTLE_MS = 180L
        const val SLOW_ERROR_SETTLE_MS = 340L
        const val MIN_SCAN_DURATION_MS = 0L
        const val FAILURE_MIN_SCAN_MS = 2600L
    }
}
