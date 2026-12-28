package com.lynxlock.app.domain.engine

import android.content.Context
import android.os.SystemClock
import com.lynxlock.app.data.datastore.LockStateDataStore
import com.lynxlock.app.data.datastore.PersistedLockState
import com.lynxlock.app.data.repository.ReviewerRepository
import com.lynxlock.app.data.repository.SessionRepository
import com.lynxlock.app.service.LockTimerForegroundService
import com.lynxlock.app.service.LockTimerState
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.model.StrictnessMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SessionPhase { IDLE, STUDYING, ASSESSMENT, MINI_RELOCK, UNLOCKED }

/**
 * Immutable snapshot of the lock state for the UI and the accessibility service.
 * The Crimson lock-in eye is [LynxEyesState.INTERCEPT] (the design's LOCKIN state).
 */
data class ActiveLockSnapshot(
    val phase: SessionPhase = SessionPhase.IDLE,
    val mode: StrictnessMode = StrictnessMode.NORMAL,
    val eyeState: LynxEyesState = LynxEyesState.NORMAL,
    val chunkId: Long? = null,
    val blocklist: Set<String> = emptySet(),
    val lockStartElapsedMs: Long = 0L,
    val lockDurationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val relockMissedItemIds: List<Long> = emptyList(),
    val blockSettingsDuringDeepFocus: Boolean = false,
) {
    val isBlockingActive: Boolean
        get() = when (phase) {
            SessionPhase.ASSESSMENT, SessionPhase.MINI_RELOCK -> true
            SessionPhase.STUDYING -> mode != StrictnessMode.NORMAL
            SessionPhase.IDLE, SessionPhase.UNLOCKED -> false
        }
}

fun PersistedLockState.toSnapshot(nowElapsedMs: Long = SystemClock.elapsedRealtime()): ActiveLockSnapshot {
    val remaining = if (lockDurationMs > 0L && lockStartElapsedMs > 0L) {
        (lockStartElapsedMs + lockDurationMs - nowElapsedMs).coerceAtLeast(0L)
    } else {
        0L
    }
    return ActiveLockSnapshot(
        phase = phase,
        mode = mode,
        eyeState = eyeStateFor(),
        chunkId = activeChunkId,
        blocklist = selectedBlocklist,
        lockStartElapsedMs = lockStartElapsedMs,
        lockDurationMs = lockDurationMs,
        remainingMs = remaining,
        relockMissedItemIds = relockMissedItemIds,
        blockSettingsDuringDeepFocus = blockSettingsDuringDeepFocus,
    )
}

private fun PersistedLockState.eyeStateFor(): LynxEyesState = when (phase) {
    SessionPhase.IDLE -> LynxEyesState.NORMAL
    SessionPhase.STUDYING -> when (mode) {
        StrictnessMode.NORMAL -> LynxEyesState.NORMAL
        StrictnessMode.TIMEOUT -> LynxEyesState.TIMEOUT
        StrictnessMode.DEEP_FOCUS -> LynxEyesState.DEEP_FOCUS
    }
    SessionPhase.ASSESSMENT -> LynxEyesState.DEEP_FOCUS
    SessionPhase.MINI_RELOCK -> LynxEyesState.INTERCEPT
    SessionPhase.UNLOCKED -> LynxEyesState.UNLOCKED
}

/**
 * The lock and grading state machine. Every transition is persisted to DataStore before the
 * foreground service and accessibility service are synced, so a process kill cannot drop a lock.
 */
class SessionEngine(
    private val context: Context,
    private val lockStateStore: LockStateDataStore,
    private val reviewerRepository: ReviewerRepository,
    private val sessionRepository: SessionRepository,
    private val emergencyPassPolicy: EmergencyPassPolicy,
    private val lockTimerState: LockTimerState,
    scope: CoroutineScope,
    private val elapsedClock: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClock: () -> Long = { System.currentTimeMillis() },
) {

    val activeLock: StateFlow<ActiveLockSnapshot> = lockStateStore.state
        .map { it.toSnapshot() }
        .stateIn(scope, SharingStarted.Eagerly, PersistedLockState().toSnapshot())

    private val transitionMutex = Mutex()

    suspend fun resyncServiceFromStore() {
        syncService(lockStateStore.state.first())
    }

    suspend fun startStudy(
        chunkId: Long,
        mode: StrictnessMode,
        timeoutMinutes: Int,
        blocklistPackages: Set<String>,
    ) {
        transitionMutex.withLock {
            val now = elapsedClock()
            val durationMs = if (mode == StrictnessMode.TIMEOUT) {
                timeoutMinutes.coerceAtLeast(1) * 60_000L
            } else {
                0L
            }
            val next = lockStateStore.update { current ->
                current.copy(
                    phase = SessionPhase.STUDYING,
                    mode = mode,
                    activeChunkId = chunkId,
                    selectedBlocklist = blocklistPackages,
                    lockStartElapsedMs = now,
                    lockDurationMs = durationMs,
                    relockMissedItemIds = emptyList(),
                    sessionStartedAtElapsedMs = now,
                )
            }
            syncService(next)
        }
    }

    /** NORMAL study can exit freely; ending the session clears every active lock field. */
    suspend fun endSession() {
        transitionMutex.withLock {
            val next = lockStateStore.update { current ->
                current.copy(
                    phase = SessionPhase.IDLE,
                    mode = StrictnessMode.NORMAL,
                    activeChunkId = null,
                    lockStartElapsedMs = 0L,
                    lockDurationMs = 0L,
                    relockMissedItemIds = emptyList(),
                    sessionStartedAtElapsedMs = 0L,
                )
            }
            syncService(next)
        }
    }

    suspend fun enterAssessment() {
        transitionMutex.withLock {
            var changed = false
            val next = lockStateStore.update { current ->
                if (current.phase == SessionPhase.STUDYING || current.phase == SessionPhase.MINI_RELOCK) {
                    changed = true
                    current.copy(
                        phase = SessionPhase.ASSESSMENT,
                        lockStartElapsedMs = elapsedClock(),
                        lockDurationMs = 0L,
                        relockMissedItemIds = emptyList(),
                    )
                } else {
                    current
                }
            }
            if (changed) syncService(next)
        }
    }

    /**
     * TIMEOUT timer reached 00:00 while studying: move to ASSESSMENT automatically.
     * Apps stay blocked until the assessment is passed.
     */
    suspend fun onTimeoutElapsed(): Boolean {
        return transitionMutex.withLock {
            var transitioned = false
            val now = elapsedClock()
            val next = lockStateStore.update { current ->
                val deadline = current.lockStartElapsedMs + current.lockDurationMs
                if (current.phase == SessionPhase.STUDYING &&
                    current.mode == StrictnessMode.TIMEOUT &&
                    now >= deadline
                ) {
                    transitioned = true
                    current.copy(
                        phase = SessionPhase.ASSESSMENT,
                        lockStartElapsedMs = now,
                        lockDurationMs = 0L,
                        relockMissedItemIds = emptyList(),
                    )
                } else {
                    current
                }
            }
            if (transitioned) syncService(next)
            transitioned
        }
    }

    /**
     * Records a missed attempt (< 80%), increments miss counts, logs the attempt, and starts
     * the unskippable 60-second MINI_RELOCK for the missed items.
     */
    suspend fun recordMissedAttempt(
        chunkId: Long,
        mode: StrictnessMode,
        sessionStartedAtElapsedMs: Long,
        scorePercent: Int,
        missedItemIds: List<Long>,
    ) {
        transitionMutex.withLock {
            val nowElapsed = elapsedClock()
            val nowEpoch = wallClock()
            val durationMs = durationSince(sessionStartedAtElapsedMs, nowElapsed)
            reviewerRepository.recordAttempt(chunkId, scorePercent)
            reviewerRepository.incrementMissCounts(missedItemIds)
            sessionRepository.logSession(
                chunkId = chunkId,
                mode = mode,
                startedAtEpochMs = nowEpoch - durationMs,
                endedAtEpochMs = nowEpoch,
                durationMs = durationMs,
                scorePercent = scorePercent,
                passed = false,
                usedEmergencyPass = false,
            )
            val next = lockStateStore.update { current ->
                current.copy(
                    phase = SessionPhase.MINI_RELOCK,
                    activeChunkId = chunkId,
                    lockStartElapsedMs = nowElapsed,
                    lockDurationMs = RELOCK_DURATION_MS,
                    relockMissedItemIds = missedItemIds,
                )
            }
            syncService(next)
        }
    }

    suspend fun completeAssessment(
        chunkId: Long,
        mode: StrictnessMode,
        sessionStartedAtElapsedMs: Long,
        scorePercent: Int,
    ) {
        transitionMutex.withLock {
            val nowElapsed = elapsedClock()
            val nowEpoch = wallClock()
            val durationMs = durationSince(sessionStartedAtElapsedMs, nowElapsed)
            reviewerRepository.markChunkMastered(chunkId, scorePercent)
            sessionRepository.logSession(
                chunkId = chunkId,
                mode = mode,
                startedAtEpochMs = nowEpoch - durationMs,
                endedAtEpochMs = nowEpoch,
                durationMs = durationMs,
                scorePercent = scorePercent,
                passed = true,
                usedEmergencyPass = false,
            )
            val next = lockStateStore.update { current ->
                current.copy(
                    phase = SessionPhase.UNLOCKED,
                    lockStartElapsedMs = 0L,
                    lockDurationMs = 0L,
                    relockMissedItemIds = emptyList(),
                )
            }
            syncService(next)
        }
    }

    suspend fun useEmergencyPass(
        reason: String,
        waitStartedAtElapsedMs: Long,
    ): EmergencyPassPolicy.Decision {
        transitionMutex.withLock {
            val current = lockStateStore.state.first()
            val nowElapsed = elapsedClock()
            val nowEpoch = wallClock()
            val decision = emergencyPassPolicy.evaluate(
                reason = reason,
                waitStartedAtElapsedMs = waitStartedAtElapsedMs,
                nowElapsedMs = nowElapsed,
                usedAtEpochMs = current.emergencyPassUsedAtEpochMs,
                nowEpochMs = nowEpoch,
            )
            if (decision is EmergencyPassPolicy.Decision.Allowed) {
                val durationMs = durationSince(current.sessionStartedAtElapsedMs, nowElapsed)
                sessionRepository.logSession(
                    chunkId = current.activeChunkId ?: 0L,
                    mode = current.mode,
                    startedAtEpochMs = nowEpoch - durationMs,
                    endedAtEpochMs = nowEpoch,
                    durationMs = durationMs,
                    scorePercent = 0,
                    passed = true,
                    usedEmergencyPass = true,
                )
                val next = lockStateStore.update { state ->
                    state.copy(
                        phase = SessionPhase.UNLOCKED,
                        emergencyPassUsedAtEpochMs = nowEpoch,
                        lockStartElapsedMs = 0L,
                        lockDurationMs = 0L,
                        relockMissedItemIds = emptyList(),
                    )
                }
                syncService(next)
            }
            return decision
        }
    }

    suspend fun setDefaultBlocklist(packages: Set<String>) {
        lockStateStore.setDefaultBlocklist(packages)
    }

    suspend fun setBlockSettingsDuringDeepFocus(enabled: Boolean) {
        lockStateStore.update { it.copy(blockSettingsDuringDeepFocus = enabled) }
    }

    private fun durationSince(startedAtElapsedMs: Long, nowElapsedMs: Long): Long =
        if (startedAtElapsedMs in 1L..nowElapsedMs) nowElapsedMs - startedAtElapsedMs else 0L

    private fun syncService(state: PersistedLockState) {
        if (!state.isBlockingActive) {
            lockTimerState.reset()
            LockTimerForegroundService.stop(context)
            return
        }
        lockTimerState.active.value = true
        when {
            state.phase == SessionPhase.STUDYING && state.mode == StrictnessMode.TIMEOUT ->
                LockTimerForegroundService.start(
                    context = context,
                    mode = state.mode,
                    phase = state.phase,
                    deadlineElapsedMs = state.lockStartElapsedMs + state.lockDurationMs,
                )
            state.phase == SessionPhase.MINI_RELOCK ->
                LockTimerForegroundService.start(
                    context = context,
                    mode = state.mode,
                    phase = state.phase,
                    deadlineElapsedMs = state.lockStartElapsedMs + state.lockDurationMs,
                )
            else ->
                LockTimerForegroundService.start(
                    context = context,
                    mode = state.mode,
                    phase = state.phase,
                    deadlineElapsedMs = null,
                )
        }
    }

    companion object {
        const val RELOCK_DURATION_MS = 60_000L
    }
}
