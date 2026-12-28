package com.lynxlock.app.domain.engine

/**
 * Calm-friction emergency unlock rules: 60-second monotonic wait, at least 20 words,
 * and a rolling 7-day quota of one pass.
 */
class EmergencyPassPolicy(
    private val waitMs: Long = DEFAULT_WAIT_MS,
    private val minWords: Int = DEFAULT_MIN_WORDS,
    private val quotaMs: Long = DEFAULT_QUOTA_MS,
) {

    sealed interface Decision {
        data class Allowed(val reason: String) : Decision
        data class Denied(val code: Denial, val message: String) : Decision
    }

    enum class Denial {
        WAIT_NOT_FINISHED,
        TOO_FEW_WORDS,
        QUOTA_USED,
    }

    fun wordCount(reason: String): Int =
        reason.trim().split(WHITESPACE).count { it.isNotBlank() }

    fun remainingWaitMs(waitStartedAtElapsedMs: Long, nowElapsedMs: Long): Long =
        (waitMs - (nowElapsedMs - waitStartedAtElapsedMs)).coerceAtLeast(0L)

    fun isWaitFinished(waitStartedAtElapsedMs: Long, nowElapsedMs: Long): Boolean =
        nowElapsedMs - waitStartedAtElapsedMs >= waitMs

    /**
     * Rolling weekly quota. A wall clock moved backward never makes the pass available again.
     */
    fun isQuotaAvailable(usedAtEpochMs: Long?, nowEpochMs: Long): Boolean {
        if (usedAtEpochMs == null) return true
        val elapsed = nowEpochMs - usedAtEpochMs
        return elapsed >= quotaMs
    }

    fun evaluate(
        reason: String,
        waitStartedAtElapsedMs: Long,
        nowElapsedMs: Long,
        usedAtEpochMs: Long?,
        nowEpochMs: Long,
    ): Decision {
        if (!isWaitFinished(waitStartedAtElapsedMs, nowElapsedMs)) {
            return Decision.Denied(Denial.WAIT_NOT_FINISHED, "Wait for the 60-second timer to finish.")
        }
        if (wordCount(reason) < minWords) {
            return Decision.Denied(Denial.TOO_FEW_WORDS, "Write at least $minWords words for your reason.")
        }
        if (!isQuotaAvailable(usedAtEpochMs, nowEpochMs)) {
            return Decision.Denied(Denial.QUOTA_USED, "This week's Emergency Pass is already used.")
        }
        return Decision.Allowed(reason.trim().replace(WHITESPACE, " "))
    }

    companion object {
        const val DEFAULT_WAIT_MS = 60_000L
        const val DEFAULT_MIN_WORDS = 20
        const val DEFAULT_QUOTA_MS = 7L * 24L * 60L * 60L * 1000L
        private val WHITESPACE = Regex("""\s+""")
    }
}
