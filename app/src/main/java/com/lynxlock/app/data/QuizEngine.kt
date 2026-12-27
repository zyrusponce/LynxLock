package com.lynxlock.app.data

import com.lynxlock.app.ui.model.QuestionMode
import com.lynxlock.app.ui.model.QuizQuestion
import com.lynxlock.app.ui.model.StudyItem
import kotlin.random.Random

/**
 * Deterministic closed-book quiz builder and grader. No AI rewriting:
 * every prompt and expected answer comes straight from the student's own text.
 */
object QuizEngine {

    private val parenthetical = Regex("""\s*\([^)]*\)""")
    private val nonAlphanumeric = Regex("""[^a-z0-9]+""")
    private val stopWords = setOf(
        "a", "an", "the", "of", "to", "in", "on", "at", "and", "or", "is", "are", "was", "were",
        "be", "been", "by", "for", "from", "that", "this", "with", "as", "its", "it", "their",
        "there", "into", "than", "which", "when", "where", "not", "can", "has", "have",
    )

    /**
     * Builds one question per item in [items] (in the order of [chunkItems]) and shuffles the
     * question order with [seed]. Question modes stay tied to the item's position in the chunk.
     */
    fun buildQuestions(items: List<StudyItem>, chunkItems: List<StudyItem>, seed: Int): List<QuizQuestion> {
        val wanted = items.map { it.id }.toSet()
        val questions = chunkItems.withIndex()
            .filter { (_, item) -> item.id in wanted }
            .map { (originalIndex, item) ->
                when (originalIndex % 3) {
                    0 -> QuizQuestion(
                        id = "${item.id}-verbatim",
                        itemId = item.id,
                        itemNumber = originalIndex + 1,
                        term = item.term,
                        mode = QuestionMode.VERBATIM_MATCH,
                        prompt = item.term,
                        helper = "Write the definition from memory.",
                        expectedAnswer = item.definition,
                    )
                    1 -> {
                        val masked = maskTerm(item.term, item.definition)
                        QuizQuestion(
                            id = "${item.id}-blank",
                            itemId = item.id,
                            itemNumber = originalIndex + 1,
                            term = item.term,
                            mode = QuestionMode.FILL_IN_THE_BLANK,
                            prompt = masked ?: "________  ${item.definition}",
                            helper = if (masked != null) {
                                "Fill in the blank with the missing term."
                            } else {
                                "Type the term that matches this definition."
                            },
                            expectedAnswer = item.term,
                        )
                    }
                    else -> {
                        val distractors = chunkItems.asSequence()
                            .filter { it.id != item.id }
                            .map { it.term }
                            .distinct()
                            .sorted()
                            .toList()
                            .shuffled(Random(seed + originalIndex * 31 + 7))
                            .take(3)
                        val choices = (distractors + item.term).shuffled(Random(seed + originalIndex * 17 + 3))
                        QuizQuestion(
                            id = "${item.id}-scenario",
                            itemId = item.id,
                            itemNumber = originalIndex + 1,
                            term = item.term,
                            mode = QuestionMode.SCENARIO_CHECK,
                            prompt = "Which term matches this description?",
                            helper = item.definition,
                            expectedAnswer = item.term,
                            choices = choices,
                            correctChoiceIndex = choices.indexOf(item.term),
                        )
                    }
                }
            }
        return questions.shuffled(Random(seed))
    }

    private fun maskTerm(term: String, definition: String): String? {
        val core = term.replace(parenthetical, "").trim()
        val candidates = listOf(term, core).filter { it.length >= 2 }.distinct()
        for (candidate in candidates) {
            val match = Regex(Regex.escape(candidate), RegexOption.IGNORE_CASE).find(definition) ?: continue
            return definition.substring(0, match.range.first) + "________" + definition.substring(match.range.last + 1)
        }
        return null
    }

    fun grade(question: QuizQuestion, rawAnswer: String, selectedChoice: Int?): Boolean = when (question.mode) {
        QuestionMode.SCENARIO_CHECK -> selectedChoice != null && selectedChoice == question.correctChoiceIndex
        QuestionMode.FILL_IN_THE_BLANK -> isTermMatch(rawAnswer, question.expectedAnswer)
        QuestionMode.VERBATIM_MATCH -> isDefinitionMatch(rawAnswer, question.expectedAnswer)
    }

    fun normalize(text: String): String = text.lowercase().replace(nonAlphanumeric, " ").trim()

    /** Accepts the full term or its core form without the abbreviation in parentheses. */
    fun isTermMatch(answer: String, expected: String): Boolean {
        val normalizedAnswer = normalize(answer)
        if (normalizedAnswer.isEmpty()) return false
        val core = expected.replace(parenthetical, "").trim()
        return listOf(expected, core).any { normalize(it) == normalizedAnswer }
    }

    /** Passes when the answer covers at least 80% of the definition's significant words. */
    fun isDefinitionMatch(answer: String, expected: String): Boolean {
        val normalizedAnswer = normalize(answer)
        if (normalizedAnswer.isEmpty()) return false
        val normalizedExpected = normalize(expected)
        if (normalizedAnswer == normalizedExpected) return true
        val answerTokens = normalizedAnswer.split(' ').toSet()
        val expectedTokens = normalizedExpected.split(' ')
            .filter { it.length > 1 && it !in stopWords }
            .toSet()
        if (expectedTokens.isEmpty()) return normalizedAnswer == normalizedExpected
        val covered = expectedTokens.count { it in answerTokens }
        return covered * 100 >= expectedTokens.size * 80
    }

    fun isPassing(correct: Int, total: Int): Boolean = total > 0 && correct * 100 >= total * 80
}
