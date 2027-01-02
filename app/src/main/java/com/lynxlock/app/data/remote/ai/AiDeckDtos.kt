package com.lynxlock.app.data.remote.ai

import com.lynxlock.app.ui.model.AiQuiz
import kotlinx.serialization.Serializable

const val AI_MAX_RAW_TEXT_CHARS = 14_000
const val AI_MIN_RAW_TEXT_CHARS = 20

@Serializable
data class ExtractedDeckDto(
    val title: String,
    val chunks: List<ExtractedChunkDto>,
)

@Serializable
data class ExtractedChunkDto(
    val chunkTitle: String,
    val cards: List<ExtractedCardDto>,
)

@Serializable
data class ExtractedCardDto(
    val term: String,
    val definition: String,
    val distractors: List<String>,
    // Defaults keep the app working against a Worker that has not been redeployed yet.
    val identification: String = "",
    val blank: String = "",
    val scenario: String = "",
)

fun ExtractedCardDto.toAiQuiz(): AiQuiz = AiQuiz(
    identification = identification.trim(),
    blank = blank.trim(),
    scenario = scenario.trim(),
    distractors = distractors.map { it.trim() }.filter { it.isNotEmpty() },
)

@Serializable
data class AiImportRequest(
    val rawText: String,
)

@Serializable
data class AiErrorDto(
    val error: String? = null,
    val code: String? = null,
)

private val WHITESPACE = Regex("""\s+""")

val ExtractedDeckDto.cardCount: Int
    get() = chunks.sumOf { it.cards.size }

/** Converts extracted cards into the editable "Term - Definition" text used by Feed the Lynx. */
fun ExtractedDeckDto.toEditableText(): String =
    chunks.flatMap { it.cards }
        .mapNotNull { card ->
            val term = card.term.replace(WHITESPACE, " ").trim()
            val definition = card.definition.replace(WHITESPACE, " ").trim()
            if (term.isEmpty() || definition.isEmpty()) null else "$term - $definition"
        }
        .joinToString("\n")

fun ExtractedDeckDto.isValid(): Boolean {
    if (title.isBlank()) return false
    if (chunks.isEmpty()) return false
    return chunks.all { chunk ->
        chunk.cards.isNotEmpty() && chunk.cards.all { card ->
            card.term.isNotBlank() &&
                card.definition.isNotBlank() &&
                card.distractors.size == 3 &&
                card.distractors.all { it.isNotBlank() }
        }
    }
}
