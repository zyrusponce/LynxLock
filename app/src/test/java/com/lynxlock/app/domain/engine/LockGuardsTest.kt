package com.lynxlock.app.domain.engine

import com.lynxlock.app.data.datastore.PersistedLockState
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.StudyItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockGuardsTest {

    private val start = 1_000L
    private val thirtyMinutes = 30 * 60_000L
    private val deadline = start + thirtyMinutes
    private val beforeDeadline = deadline - 1L

    // region Normal Mode

    @Test
    fun normalModeNeverBlocksAndCanExitAtAnyTime() {
        assertFalse(LockGuards.isBlockingActive(StrictnessMode.NORMAL, SessionPhase.STUDYING))
        assertFalse(LockGuards.isBlockingActive(StrictnessMode.NORMAL, SessionPhase.ASSESSMENT))
        assertFalse(LockGuards.isBlockingActive(StrictnessMode.NORMAL, SessionPhase.MINI_RELOCK))
        assertNull(LockGuards.deadlineElapsedMs(start, 0L))
        assertTrue(LockGuards.canExitSession(StrictnessMode.NORMAL, null, beforeDeadline))
        assertFalse(
            LockGuards.shouldKeepLockAfterPass(StrictnessMode.NORMAL, start, 0L, beforeDeadline),
        )
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.NORMAL,
                SessionPhase.STUDYING,
                start,
                0L,
                deadline,
            ),
        )
    }

    // endregion

    // region Time Out Mode

    @Test
    fun timeOutBlocksAndReleasesWhenTheTimerEnds() {
        assertTrue(LockGuards.isBlockingActive(StrictnessMode.TIMEOUT, SessionPhase.STUDYING))
        assertTrue(LockGuards.isBlockingActive(StrictnessMode.TIMEOUT, SessionPhase.MINI_RELOCK))
        assertEquals(deadline, LockGuards.deadlineElapsedMs(start, thirtyMinutes))
        assertTrue(LockGuards.canExitSession(StrictnessMode.TIMEOUT, deadline, beforeDeadline))
        assertFalse(
            LockGuards.shouldKeepLockAfterPass(StrictnessMode.TIMEOUT, start, thirtyMinutes, beforeDeadline),
        )
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.TIMEOUT,
                SessionPhase.STUDYING,
                start,
                thirtyMinutes,
                beforeDeadline,
            ),
        )
        assertTrue(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.TIMEOUT,
                SessionPhase.STUDYING,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
        assertTrue(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.TIMEOUT,
                SessionPhase.ASSESSMENT,
                start,
                thirtyMinutes,
                deadline + 1L,
            ),
        )
    }

    @Test
    fun timeOutTimerOnInactiveOrUntimedStateDoesNotExpire() {
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.TIMEOUT,
                SessionPhase.IDLE,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.TIMEOUT,
                SessionPhase.UNLOCKED,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.TIMEOUT,
                SessionPhase.STUDYING,
                start,
                0L,
                deadline,
            ),
        )
    }

    // endregion

    // region Deep Focus Mode

    @Test
    fun deepFocusBlocksEarlyExitUntilTheTimerEnds() {
        assertTrue(LockGuards.isBlockingActive(StrictnessMode.DEEP_FOCUS, SessionPhase.STUDYING))
        assertFalse(LockGuards.canExitSession(StrictnessMode.DEEP_FOCUS, deadline, beforeDeadline))
        assertTrue(LockGuards.canExitSession(StrictnessMode.DEEP_FOCUS, deadline, deadline))
        assertTrue(LockGuards.canExitSession(StrictnessMode.DEEP_FOCUS, deadline, deadline + 1L))
        // An untimed record (missing timer) cannot lock the user out forever.
        assertTrue(LockGuards.canExitSession(StrictnessMode.DEEP_FOCUS, null, beforeDeadline))
    }

    @Test
    fun deepFocusPassingEarlyKeepsLockUntilTheTimerEnds() {
        assertTrue(
            LockGuards.shouldKeepLockAfterPass(StrictnessMode.DEEP_FOCUS, start, thirtyMinutes, start),
        )
        assertTrue(
            LockGuards.shouldKeepLockAfterPass(
                StrictnessMode.DEEP_FOCUS,
                start,
                thirtyMinutes,
                beforeDeadline,
            ),
        )
        assertFalse(
            LockGuards.shouldKeepLockAfterPass(
                StrictnessMode.DEEP_FOCUS,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
        assertFalse(
            LockGuards.shouldKeepLockAfterPass(StrictnessMode.DEEP_FOCUS, start, 0L, beforeDeadline),
        )
    }

    @Test
    fun deepFocusTimerExpiresOnlyAfterTheDeadline() {
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.DEEP_FOCUS,
                SessionPhase.STUDYING,
                start,
                thirtyMinutes,
                beforeDeadline,
            ),
        )
        assertTrue(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.DEEP_FOCUS,
                SessionPhase.STUDYING,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
        assertTrue(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.DEEP_FOCUS,
                SessionPhase.ASSESSMENT,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
    }

    @Test
    fun masteredLockedPhaseKeepsBlockingUntilTheTimerEnds() {
        assertTrue(LockGuards.isBlockingActive(StrictnessMode.DEEP_FOCUS, SessionPhase.MASTERED_LOCKED))
        assertFalse(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.DEEP_FOCUS,
                SessionPhase.MASTERED_LOCKED,
                start,
                thirtyMinutes,
                beforeDeadline,
            ),
        )
        assertTrue(
            LockGuards.hasTimedLockElapsed(
                StrictnessMode.DEEP_FOCUS,
                SessionPhase.MASTERED_LOCKED,
                start,
                thirtyMinutes,
                deadline,
            ),
        )
    }

    @Test
    fun masteredLockedStateRestoresTheCompletionOutcome() {
        val item = StudyItem(id = "1", term = "Mitosis", definition = "Cell division")
        val chunk = Chunk(id = "1", index = 0, items = listOf(item))
        val nextChunk = Chunk(id = "2", index = 1, items = listOf(item))
        val reviewer = Reviewer(
            id = "7",
            title = "Biology",
            chunkSize = 5,
            items = listOf(item),
            chunks = listOf(chunk, nextChunk),
        )
        val state = PersistedLockState(
            phase = SessionPhase.MASTERED_LOCKED,
            mode = StrictnessMode.DEEP_FOCUS,
            activeChunkId = 1L,
            masteredFirstAttemptCorrect = 4,
            masteredFirstAttemptTotal = 5,
            masteredRetestCorrect = 1,
            masteredRetestTotal = 1,
            masteredElapsedSeconds = 240L,
        )

        val outcome = state.restoredOutcome(reviewer, chunk)
        requireNotNull(outcome)
        assertEquals(1, outcome.masteredCount)
        assertEquals(1, outcome.totalCount)
        assertEquals(4, outcome.firstAttemptCorrect)
        assertEquals(5, outcome.firstAttemptTotal)
        assertEquals(1, outcome.retestCorrect)
        assertEquals(1, outcome.retestTotal)
        assertEquals(240L, outcome.elapsedSeconds)
        assertEquals("7", outcome.reviewerId)
        assertEquals(0, outcome.chunkIndex)
        assertEquals("2", outcome.nextChunkId)

        // Every other phase still restores as a study session, not as a completed one.
        assertNull(state.copy(phase = SessionPhase.STUDYING).restoredOutcome(reviewer, chunk))
        assertNull(state.copy(phase = SessionPhase.UNLOCKED).restoredOutcome(reviewer, chunk))
    }

    @Test
    fun earlyExitAndTimerExpiryGuardsAgreeForEveryMode() {
        StrictnessMode.entries.forEach { mode ->
            val durationMs = if (mode == StrictnessMode.NORMAL) 0L else thirtyMinutes
            val lockEndsAt = LockGuards.deadlineElapsedMs(start, durationMs)
            listOf(beforeDeadline, deadline, deadline + 5_000L).forEach { now ->
                val canExit = LockGuards.canExitSession(mode, lockEndsAt, now)
                val passKeepsLock = LockGuards.shouldKeepLockAfterPass(mode, start, durationMs, now)
                val timerElapsed = LockGuards.hasTimedLockElapsed(
                    mode,
                    SessionPhase.STUDYING,
                    start,
                    durationMs,
                    now,
                )
                if (mode == StrictnessMode.DEEP_FOCUS) {
                    // Exit, pass, and timer expiry share the same deadline boundary.
                    assertEquals(!canExit, passKeepsLock)
                    assertEquals(canExit, timerElapsed)
                } else {
                    assertTrue(canExit)
                    assertFalse(passKeepsLock)
                }
            }
        }
    }

    // endregion
}
