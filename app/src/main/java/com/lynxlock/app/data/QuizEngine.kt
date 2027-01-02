package com.lynxlock.app.data

import com.lynxlock.app.domain.engine.QuizGrader
import com.lynxlock.app.ui.model.QuestionMode
import com.lynxlock.app.ui.model.QuizQuestion
import com.lynxlock.app.ui.model.StudyItem
import kotlin.random.Random

/**
 * Closed-book quiz builder. Uses the AI-written question wording stored on a card when it is
 * usable, and otherwise builds from the student's own text. Expected answers are always the
 * card's term. Runs offline; grading lives in [QuizGrader].
 */
object QuizEngine {

    private const val BLANK = "________"
    private val parenthetical = Regex("""\s*\([^)]*\)""")

    /**
     * Builds one question per item in [items] (in the order of [chunkItems]) and shuffles the
     * question order with [seed]. Question modes stay tied to the item's position in the chunk.
     * Scenario distractors come from sibling terms in [deckItems] (the whole reviewer deck).
     */
    fun buildQuestions(
        items: List<StudyItem>,
        chunkItems: List<StudyItem>,
        seed: Int,
        deckItems: List<StudyItem> = chunkItems,
    ): List<QuizQuestion> {
        val wanted = items.map { it.id }.toSet()
        val distractorPool = if (deckItems.isNotEmpty()) deckItems else chunkItems
        val questions = chunkItems.withIndex()
            .filter { (_, item) -> item.id in wanted }
            .map { (originalIndex, item) ->
                when (originalIndex % 3) {
                    0 -> QuizQuestion(
                        id = "${item.id}-identification",
                        itemId = item.id,
                        itemNumber = originalIndex + 1,
                        term = item.term,
                        mode = QuestionMode.IDENTIFICATION,
                        prompt = item.aiQuiz?.identification
                            ?.takeIf { it.isNotBlank() && !leaks(it, item.term) }
                            ?: item.definition,
                        helper = "Identify the term described.",
                        expectedAnswer = item.term,
                    )
                    1 -> {
                        val masked = item.aiQuiz?.blank
                            ?.takeIf { BLANK in it && !leaks(it, item.term) }
                            ?: maskTerm(item.term, item.definition)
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
                        val aiScenario = item.aiQuiz?.scenario
                            ?.takeIf { it.isNotBlank() && !leaks(it, item.term) }
                        val aiDistractors = item.aiQuiz?.distractors.orEmpty()
                            .filter { it.isNotBlank() && !it.equals(item.term, ignoreCase = true) }
                            .distinct()
                        val deckTerms = distractorPool.asSequence()
                            .filter { it.id != item.id && it.term != item.term }
                            .map { it.term }
                            .distinct()
                            .sorted()
                            .toList()
                            .shuffled(Random(seed + originalIndex * 31 + 7))
                        val distractors = (aiDistractors + deckTerms)
                            .distinctBy { it.lowercase() }
                            .take(3)
                        val choices = (distractors + item.term).shuffled(Random(seed + originalIndex * 17 + 3))
                        QuizQuestion(
                            id = "${item.id}-scenario",
                            itemId = item.id,
                            itemNumber = originalIndex + 1,
                            term = item.term,
                            mode = QuestionMode.SCENARIO_CHECK,
                            prompt = aiScenario ?: "Which term matches this description?",
                            helper = if (aiScenario != null) "Pick the best answer." else item.definition,
                            expectedAnswer = item.term,
                            choices = choices,
                            correctChoiceIndex = choices.indexOf(item.term),
                        )
                    }
                }
            }
        return questions.shuffled(Random(seed))
    }

    /** True when AI wording gives the answer away. */
    private fun leaks(text: String, term: String): Boolean {
        val core = term.replace(parenthetical, "").trim().ifEmpty { term }
        val word = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(core)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
        return word.containsMatchIn(text)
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
        QuestionMode.SCENARIO_CHECK -> QuizGrader.matchesChoice(selectedChoice, question.correctChoiceIndex)
        QuestionMode.FILL_IN_THE_BLANK -> QuizGrader.matchesTerm(rawAnswer, question.expectedAnswer)
        QuestionMode.IDENTIFICATION -> QuizGrader.matchesTerm(rawAnswer, question.expectedAnswer)
    }

    fun isPassing(correct: Int, total: Int): Boolean = QuizGrader.isPassing(correct, total)

    fun scorePercent(correct: Int, total: Int): Int = QuizGrader.scorePercent(correct, total)
}
