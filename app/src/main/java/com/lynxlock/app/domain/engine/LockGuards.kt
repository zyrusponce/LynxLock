package com.lynxlock.app.domain.engine

import com.lynxlock.app.ui.model.StrictnessMode

/**
 * One source of truth for lock guards. The engine, ViewModel, and UI all use these rules so
 * they agree on when apps are blocked, when a session may end, and when a timed lock expires.
 */
object LockGuards {

    /** Apps are blocked only in Time Out and Deep Focus while a session phase is active. */
    fun isBlockingActive(mode: StrictnessMode, phase: SessionPhase): Boolean =
        mode != StrictnessMode.NORMAL &&
            phase != SessionPhase.IDLE &&
            phase != SessionPhase.UNLOCKED

    /** Deadline for a timed lock, or null when there is no valid timer (Normal Mode). */
    fun deadlineElapsedMs(lockStartElapsedMs: Long, lockDurationMs: Long): Long? =
        if (lockDurationMs > 0L && lockStartElapsedMs > 0L) {
            lockStartElapsedMs + lockDurationMs
        } else {
            null
        }

    /** True while a Deep Focus timer is still running. */
    fun isDeepFocusLocked(mode: StrictnessMode, lockEndsAtElapsedMs: Long?, nowElapsedMs: Long): Boolean =
        mode == StrictnessMode.DEEP_FOCUS &&
            lockEndsAtElapsedMs != null &&
            nowElapsedMs < lockEndsAtElapsedMs

    /** Normal and Time Out sessions may end early. Deep Focus may end only after 00:00. */
    fun canExitSession(mode: StrictnessMode, lockEndsAtElapsedMs: Long?, nowElapsedMs: Long): Boolean =
        !isDeepFocusLocked(mode, lockEndsAtElapsedMs, nowElapsedMs)

    /**
     * Passing an assessment early marks the chunk mastered but keeps a Deep Focus lock
     * until its timer ends. Time Out and Normal release right away.
     */
    fun shouldKeepLockAfterPass(
        mode: StrictnessMode,
        lockStartElapsedMs: Long,
        lockDurationMs: Long,
        nowElapsedMs: Long,
    ): Boolean = isDeepFocusLocked(
        mode = mode,
        lockEndsAtElapsedMs = deadlineElapsedMs(lockStartElapsedMs, lockDurationMs),
        nowElapsedMs = nowElapsedMs,
    )

    /** A Time Out or Deep Focus lock has reached 00:00 in any active phase. */
    fun hasTimedLockElapsed(
        mode: StrictnessMode,
        phase: SessionPhase,
        lockStartElapsedMs: Long,
        lockDurationMs: Long,
        nowElapsedMs: Long,
    ): Boolean {
        if (mode == StrictnessMode.NORMAL) return false
        if (phase == SessionPhase.IDLE || phase == SessionPhase.UNLOCKED) return false
        val deadline = deadlineElapsedMs(lockStartElapsedMs, lockDurationMs) ?: return false
        return nowElapsedMs >= deadline
    }
}
