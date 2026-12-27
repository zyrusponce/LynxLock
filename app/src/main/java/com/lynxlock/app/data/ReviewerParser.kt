package com.lynxlock.app.data

import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.StudyItem

/**
 * Deterministic, on-device parser. It never rewrites, summarizes or paraphrases text.
 * Supported input: "Term - Definition", "Term: Definition" or term and definition on separate lines.
 */
object ReviewerParser {

    // First separator wins: " - ", " – ", " — ", ": " or a tab.
    private val pairRegex = Regex("""^(.+?)(?:\s[-–—]\s|:\s|\t)(.+)$""")

    fun parseItems(raw: String, idPrefix: String): List<StudyItem> {
        val lines = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val pairs = mutableListOf<Pair<String, String>>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val match = pairRegex.matchEntire(line)
            if (match != null) {
                val term = match.groupValues[1].trim()
                val definition = match.groupValues[2].trim()
                if (term.isNotEmpty() && definition.isNotEmpty()) {
                    pairs += term to definition
                    index++
                    continue
                }
            }

            // Line pair: the current line is the term, the next non-delimited line is the definition.
            val next = lines.getOrNull(index + 1)
            if (next != null && pairRegex.matchEntire(next) == null) {
                pairs += line to next
                index += 2
                continue
            }

            // Dangling line: keep its text by appending it to the previous definition.
            if (pairs.isNotEmpty()) {
                val last = pairs.removeAt(pairs.lastIndex)
                pairs += last.first to "${last.second} $line"
            }
            index++
        }

        return pairs.mapIndexed { position, (term, definition) ->
            StudyItem(
                id = "$idPrefix-item-${position + 1}",
                term = term,
                definition = definition,
            )
        }
    }

    fun chunkItems(reviewerId: String, items: List<StudyItem>, chunkSize: Int): List<Chunk> {
        if (items.isEmpty()) return emptyList()
        val size = chunkSize.coerceAtLeast(1)
        return items.chunked(size).mapIndexed { position, chunk ->
            Chunk(
                id = "$reviewerId-c${position + 1}",
                index = position,
                items = chunk,
            )
        }
    }

    fun buildReviewer(id: String, title: String, rawText: String, chunkSize: Int): Reviewer {
        val items = parseItems(rawText, id)
        return Reviewer(
            id = id,
            title = title,
            chunkSize = chunkSize,
            items = items,
            chunks = chunkItems(id, items, chunkSize),
        )
    }
}
