package com.lynxlock.app.domain.engine

/**
 * Pure, deterministic answer grading. Countdown and score math never uses floating point
 * rounding for the 80% gate: correct * 100 >= total * 80.
 */
object QuizGrader {

    const val PASSING_PERCENT = 80

    private val whitespace = Regex("""\s+""")
    private val punctuation = Regex("""[^\p{L}\p{N}\s]""")
    private val parenthetical = Regex("""\s*\([^)]*\)""")
    private val nonAlphanumeric = Regex("""[^a-z0-9]+""")

    fun scorePercent(correct: Int, total: Int): Int =
        if (total <= 0) 0 else (correct.coerceAtLeast(0) * 100) / total

    fun isPassing(correct: Int, total: Int): Boolean =
        total > 0 && correct.coerceAtLeast(0) * 100 >= total * PASSING_PERCENT

    /** Lowercase alphanumeric-only normalization used for jargon and code-like terms. */
    fun normalize(text: String): String = text.lowercase().replace(nonAlphanumeric, " ").trim()

    fun normalizeAnswer(text: String, toleratePunctuation: Boolean): String {
        val collapsed = text.lowercase().replace(whitespace, " ").trim()
        if (!toleratePunctuation) return collapsed
        return collapsed.replace(punctuation, " ").replace(whitespace, " ").trim()
    }

    /** Word-for-word match after trimming and collapsing repeated whitespace. */
    fun matchesAnswer(
        rawAnswer: String,
        expected: String,
        alternateAnswers: List<String> = emptyList(),
        toleratePunctuation: Boolean = true,
    ): Boolean {
        val answer = normalizeAnswer(rawAnswer, toleratePunctuation)
        if (answer.isEmpty()) return false
        return (listOf(expected) + alternateAnswers).any { candidate ->
            candidate.isNotBlank() && normalizeAnswer(candidate, toleratePunctuation) == answer
        }
    }

    /** Accepts the full term or its core form without a trailing parenthetical abbreviation. */
    fun matchesTerm(
        rawAnswer: String,
        expectedTerm: String,
        alternateAnswers: List<String> = emptyList(),
        toleratePunctuation: Boolean = true,
    ): Boolean {
        val answer = normalizeAnswer(rawAnswer, toleratePunctuation)
        if (answer.isEmpty()) return false
        val core = expectedTerm.replace(parenthetical, "").trim()
        val candidates = listOf(expectedTerm, core) + alternateAnswers
        return candidates.any { candidate ->
            candidate.isNotBlank() && normalizeAnswer(candidate, toleratePunctuation) == answer
        }
    }

    fun matchesChoice(selectedIndex: Int?, correctChoiceIndex: Int): Boolean =
        selectedIndex != null && correctChoiceIndex >= 0 && selectedIndex == correctChoiceIndex
}
