package com.lynxlock.app.domain.engine

import android.content.Context
import android.os.SystemClock
import com.lynxlock.app.data.datastore.LockStateDataStore
import com.lynxlock.app.data.datastore.PersistedLockState
import com.lynxlock.app.data.repository.ReviewerRepository
import com.lynxlock.app.data.repository.SessionRepository
import com.lynxlock.app.service.LockTimerForegroundService
import com.lynxlock.app.service.LockTimerState
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.SessionOutcome
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.nextUnmasteredChunkAfter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SessionPhase { IDLE, STUDYING, ASSESSMENT, MINI_RELOCK, MASTERED_LOCKED, UNLOCKED }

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
        get() = LockGuards.isBlockingActive(mode, phase)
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
    SessionPhase.MASTERED_LOCKED -> LynxEyesState.DEEP_FOCUS
    SessionPhase.UNLOCKED -> LynxEyesState.UNLOCKED
}

/**
 * Rebuilds the pass result saved with a Deep Focus lock that kept running after a pass,
 * so a restart returns to the complete screen. Returns null for every other phase.
 */
fun PersistedLockState.restoredOutcome(reviewer: Reviewer, chunk: Chunk): SessionOutcome? {
    if (phase != SessionPhase.MASTERED_LOCKED) return null
    return SessionOutcome(
        masteredCount = chunk.items.size,
        totalCount = chunk.items.size,
        firstAttemptCorrect = masteredFirstAttemptCorrect,
        firstAttemptTotal = masteredFirstAttemptTotal,
        retestCorrect = masteredRetestCorrect,
        retestTotal = masteredRetestTotal,
        elapsedSeconds = masteredElapsedSeconds,
        reviewerId = reviewer.id,
        chunkIndex = chunk.index,
        nextChunkId = reviewer.nextUnmasteredChunkAfter(chunk.index)?.id,
    )
}

private fun PersistedLockState.withMasteredOutcomeCleared(): PersistedLockState = copy(
    masteredFirstAttemptCorrect = 0,
    masteredFirstAttemptTotal = 0,
    masteredRetestCorrect = 0,
    masteredRetestTotal = 0,
    masteredElapsedSeconds = 0L,
)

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
        lockMinutes: Int,
        blocklistPackages: Set<String>,
    ) {
        transitionMutex.withLock {
            val now = elapsedClock()
            val durationMs = if (mode == StrictnessMode.NORMAL) {
                0L
            } else {
                lockMinutes.coerceAtLeast(1) * 60_000L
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
                    relockEndElapsedMs = 0L,
                    sessionStartedAtElapsedMs = now,
                ).withMasteredOutcomeCleared()
            }
            syncService(next)
        }
    }

    /**
     * Normal and Time Out sessions can end freely. An active Deep Focus timer refuses early
     * exit and returns false; ending the session clears every active lock field.
     */
    suspend fun endSession(): Boolean {
        return transitionMutex.withLock {
            var ended = false
            val next = lockStateStore.update { current ->
                val deadline = LockGuards.deadlineElapsedMs(
                    current.lockStartElapsedMs,
                    current.lockDurationMs,
                )
                if (!LockGuards.canExitSession(current.mode, deadline, elapsedClock())) {
                    return@update current
                }
                ended = true
                current.copy(
                    phase = SessionPhase.IDLE,
                    mode = StrictnessMode.NORMAL,
                    activeChunkId = null,
                    lockStartElapsedMs = 0L,
                    lockDurationMs = 0L,
                    relockMissedItemIds = emptyList(),
                    relockEndElapsedMs = 0L,
                    sessionStartedAtElapsedMs = 0L,
                ).withMasteredOutcomeCleared()
            }
            if (ended) syncService(next)
            ended
        }
    }

    suspend fun enterAssessment() {
        transitionMutex.withLock {
            var changed = false
            val next = lockStateStore.update { current ->
                if (current.phase == SessionPhase.STUDYING || current.phase == SessionPhase.MINI_RELOCK) {
                    changed = true
                    val keepTimer = current.mode != StrictnessMode.NORMAL
                    current.copy(
                        phase = SessionPhase.ASSESSMENT,
                        lockStartElapsedMs = if (keepTimer) current.lockStartElapsedMs else elapsedClock(),
                        lockDurationMs = if (keepTimer) current.lockDurationMs else 0L,
                        relockMissedItemIds = emptyList(),
                        relockEndElapsedMs = 0L,
                    )
                } else {
                    current
                }
            }
            if (changed) syncService(next)
        }
    }

    /**
     * Keeps the active lock timer and returns to STUDYING for a new chunk, so a Deep Focus user
     * who passed early can keep learning instead of waiting on the complete screen.
     */
    suspend fun continueStudying(chunkId: Long) {
        transitionMutex.withLock {
            var changed = false
            val now = elapsedClock()
            val next = lockStateStore.update { current ->
                val active = current.phase == SessionPhase.STUDYING ||
                    current.phase == SessionPhase.ASSESSMENT ||
                    current.phase == SessionPhase.MINI_RELOCK ||
                    current.phase == SessionPhase.MASTERED_LOCKED
                if (!active) return@update current
                changed = true
                current.copy(
                    phase = SessionPhase.STUDYING,
                    activeChunkId = chunkId,
                    relockMissedItemIds = emptyList(),
                    relockEndElapsedMs = 0L,
                    sessionStartedAtElapsedMs = now,
                ).withMasteredOutcomeCleared()
            }
            if (changed) syncService(next)
        }
    }

    /**
     * Timed lock (Time Out or Deep Focus) reached 00:00 in any active phase: release the lock
     * and end the session. An active Deep Focus session cannot be ended before this point.
     */
    suspend fun onLockTimerElapsed(): Boolean {
        return transitionMutex.withLock {
            var transitioned = false
            val now = elapsedClock()
            val next = lockStateStore.update { current ->
                if (LockGuards.hasTimedLockElapsed(
                        mode = current.mode,
                        phase = current.phase,
                        lockStartElapsedMs = current.lockStartElapsedMs,
                        lockDurationMs = current.lockDurationMs,
                        nowElapsedMs = now,
                    )
                ) {
                    transitioned = true
                    current.copy(
                        phase = SessionPhase.UNLOCKED,
                        lockStartElapsedMs = 0L,
                        lockDurationMs = 0L,
                        relockMissedItemIds = emptyList(),
                        relockEndElapsedMs = 0L,
                    ).withMasteredOutcomeCleared()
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
                    relockMissedItemIds = missedItemIds,
                    relockEndElapsedMs = nowElapsed + RELOCK_DURATION_MS,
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
        firstAttemptCorrect: Int,
        firstAttemptTotal: Int,
        retestCorrect: Int,
        retestTotal: Int,
        elapsedSeconds: Long,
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
                val keepLock = LockGuards.shouldKeepLockAfterPass(
                    mode = current.mode,
                    lockStartElapsedMs = current.lockStartElapsedMs,
                    lockDurationMs = current.lockDurationMs,
                    nowElapsedMs = nowElapsed,
                )
                if (keepLock) {
                    // Deep Focus stays locked until its timer ends even after passing. The
                    // MASTERED_LOCKED phase and the score fields let a restart show the
                    // complete screen instead of the study screen.
                    current.copy(
                        phase = SessionPhase.MASTERED_LOCKED,
                        relockMissedItemIds = emptyList(),
                        relockEndElapsedMs = 0L,
                        masteredFirstAttemptCorrect = firstAttemptCorrect,
                        masteredFirstAttemptTotal = firstAttemptTotal,
                        masteredRetestCorrect = retestCorrect,
                        masteredRetestTotal = retestTotal,
                        masteredElapsedSeconds = elapsedSeconds,
                    )
                } else {
                    current.copy(
                        phase = SessionPhase.UNLOCKED,
                        lockStartElapsedMs = 0L,
                        lockDurationMs = 0L,
                        relockMissedItemIds = emptyList(),
                        relockEndElapsedMs = 0L,
                    ).withMasteredOutcomeCleared()
                }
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
                        relockEndElapsedMs = 0L,
                    ).withMasteredOutcomeCleared()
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
        val deadline = if (state.lockDurationMs > 0L && state.lockStartElapsedMs > 0L) {
            state.lockStartElapsedMs + state.lockDurationMs
        } else {
            null
        }
        LockTimerForegroundService.start(
            context = context,
            mode = state.mode,
            phase = state.phase,
            deadlineElapsedMs = deadline,
        )
    }

    companion object {
        const val RELOCK_DURATION_MS = 60_000L
    }
}
