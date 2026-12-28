package com.lynxlock.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizGraderTest {

    @Test
    fun eightyPercentGateUsesIntegerCounts() {
        assertFalse(QuizGrader.isPassing(correct = 5, total = 7))
        assertTrue(QuizGrader.isPassing(correct = 6, total = 7))
        assertTrue(QuizGrader.isPassing(correct = 4, total = 5))
        assertFalse(QuizGrader.isPassing(correct = 3, total = 5))
        assertFalse(QuizGrader.isPassing(correct = 7, total = 10))
        assertTrue(QuizGrader.isPassing(correct = 8, total = 10))
        assertFalse(QuizGrader.isPassing(correct = 0, total = 0))
    }

    @Test
    fun scorePercentTruncatesInsteadOfRoundingUp() {
        assertEquals(71, QuizGrader.scorePercent(correct = 5, total = 7))
        assertEquals(85, QuizGrader.scorePercent(correct = 6, total = 7))
        assertEquals(0, QuizGrader.scorePercent(correct = 0, total = 0))
    }

    @Test
    fun matchesWordForWordAfterWhitespaceNormalization() {
        assertTrue(
            QuizGrader.matchesAnswer(
                rawAnswer = "  returns ONLY   the rows.\n",
                expected = "Returns only the rows.",
            )
        )
        assertFalse(
            QuizGrader.matchesAnswer(
                rawAnswer = "Returns matching rows.",
                expected = "Returns only the rows.",
            )
        )
    }

    @Test
    fun punctuationToleranceCanBeToggled() {
        assertTrue(QuizGrader.matchesAnswer("Returns only rows", "Returns only rows."))
        assertFalse(
            QuizGrader.matchesAnswer(
                rawAnswer = "Returns only rows",
                expected = "Returns only rows.",
                toleratePunctuation = false,
            )
        )
        assertTrue(
            QuizGrader.matchesAnswer(
                rawAnswer = "Returns only rows.",
                expected = "Returns only rows.",
                toleratePunctuation = false,
            )
        )
    }

    @Test
    fun termMatchAcceptsFullTermCoreAndAlternates() {
        assertTrue(QuizGrader.matchesTerm("First-Come, First-Served", "First-Come, First-Served (FCFS)"))
        assertTrue(QuizGrader.matchesTerm("fcfs", "First-Come, First-Served (FCFS)", alternateAnswers = listOf("FCFS")))
        assertTrue(QuizGrader.matchesTerm("FCFS", "First-Come, First-Served (FCFS)", alternateAnswers = listOf("FCFS")))
        assertFalse(QuizGrader.matchesTerm("Round Robin", "First-Come, First-Served (FCFS)"))
    }

    @Test
    fun choiceMatchRequiresSelectedIndex() {
        assertTrue(QuizGrader.matchesChoice(2, 2))
        assertFalse(QuizGrader.matchesChoice(1, 2))
        assertFalse(QuizGrader.matchesChoice(null, 2))
    }
}
