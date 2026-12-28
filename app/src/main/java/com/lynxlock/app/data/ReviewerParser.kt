package com.lynxlock.app.data

import com.lynxlock.app.data.parser.VerbatimReviewerParser
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.StudyItem

/**
 * UI preview adapter over [VerbatimReviewerParser]. It never rewrites, summarizes or
 * paraphrases text.
 */
object ReviewerParser {

    fun parseItems(raw: String, idPrefix: String): List<StudyItem> =
        VerbatimReviewerParser.parse(raw).mapIndexed { position, item ->
            StudyItem(
                id = "$idPrefix-item-${position + 1}",
                term = item.prompt,
                definition = item.exactAnswer,
            )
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
