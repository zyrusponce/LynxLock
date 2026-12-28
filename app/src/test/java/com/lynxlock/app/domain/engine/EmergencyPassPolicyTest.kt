package com.lynxlock.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyPassPolicyTest {

    private val policy = EmergencyPassPolicy()

    private fun words(count: Int): String = (1..count).joinToString(" ") { "word$it" }

    @Test
    fun rejectsNineteenWordsAndAcceptsTwentyWords() {
        val start = 1_000L
        val now = start + 60_000L

        val nineteen = policy.evaluate(words(19), start, now, usedAtEpochMs = null, nowEpochMs = 500_000L)
        assertTrue(nineteen is EmergencyPassPolicy.Decision.Denied)
        assertEquals(EmergencyPassPolicy.Denial.TOO_FEW_WORDS, (nineteen as EmergencyPassPolicy.Decision.Denied).code)

        val twenty = policy.evaluate(words(20), start, now, usedAtEpochMs = null, nowEpochMs = 500_000L)
        assertTrue(twenty is EmergencyPassPolicy.Decision.Allowed)
    }

    @Test
    fun waitMustFullyElapseOnMonotonicClock() {
        val start = 2_000L

        val early = policy.evaluate(words(20), start, start + 59_999L, usedAtEpochMs = null, nowEpochMs = 900_000L)
        assertTrue(early is EmergencyPassPolicy.Decision.Denied)
        assertEquals(EmergencyPassPolicy.Denial.WAIT_NOT_FINISHED, (early as EmergencyPassPolicy.Decision.Denied).code)

        val edge = policy.evaluate(words(20), start, start + 60_000L, usedAtEpochMs = null, nowEpochMs = 900_000L)
        assertTrue(edge is EmergencyPassPolicy.Decision.Allowed)
        assertEquals(1_000L, policy.remainingWaitMs(start, start + 59_000L))
        assertEquals(0L, policy.remainingWaitMs(start, start + 61_000L))
    }

    @Test
    fun weeklyQuotaBlocksUntilSevenDaysPass() {
        val usedAt = 1_000_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val start = 5_000L
        val now = start + 60_000L

        assertFalse(policy.isQuotaAvailable(usedAt, usedAt + 6 * dayMs))
        assertTrue(policy.isQuotaAvailable(usedAt, usedAt + 7 * dayMs))
        assertTrue(policy.isQuotaAvailable(null, usedAt))

        val locked = policy.evaluate(words(20), start, now, usedAt, usedAt + 6 * dayMs)
        assertTrue(locked is EmergencyPassPolicy.Decision.Denied)
        assertEquals(EmergencyPassPolicy.Denial.QUOTA_USED, (locked as EmergencyPassPolicy.Decision.Denied).code)

        val reopens = policy.evaluate(words(20), start, now, usedAt, usedAt + 7 * dayMs)
        assertTrue(reopens is EmergencyPassPolicy.Decision.Allowed)

        // Moving the wall clock backwards must never reopen the weekly quota.
        assertFalse(policy.isQuotaAvailable(usedAt, usedAt - dayMs))
    }

    @Test
    fun wordCountIgnoresExtraWhitespace() {
        assertEquals(20, policy.wordCount("  " + words(20).replace(" ", "\n  ") + "  "))
        assertEquals(0, policy.wordCount("   "))
    }
}
