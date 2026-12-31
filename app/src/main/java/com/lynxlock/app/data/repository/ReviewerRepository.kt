package com.lynxlock.app.data.repository

import androidx.room.withTransaction
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.data.local.LynxLockDatabase
import com.lynxlock.app.data.local.dao.ChunkWithItems
import com.lynxlock.app.data.local.dao.ReviewerWithChunks
import com.lynxlock.app.data.local.entity.RecallItemEntity
import com.lynxlock.app.data.local.entity.ReviewerChunkEntity
import com.lynxlock.app.data.local.entity.ReviewerEntity
import com.lynxlock.app.data.parser.VerbatimReviewerParser
import com.lynxlock.app.data.remote.ai.ExtractedDeckDto
import com.lynxlock.app.data.share.ReviewerShareChunk
import com.lynxlock.app.data.share.ReviewerShareItem
import com.lynxlock.app.data.share.ReviewerSharePayload
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.StudyItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Maps Room entities to the immutable UI models, keyed by numeric Room IDs as strings. */
fun ChunkWithItems.toUiChunk(): Chunk = Chunk(
    id = chunk.id.toString(),
    index = chunk.orderIndex,
    items = items.sortedBy { it.id }.map { item ->
        StudyItem(id = item.id.toString(), term = item.prompt, definition = item.exactAnswer)
    },
    mastered = chunk.masteredAt != null,
)

fun ReviewerWithChunks.toUiReviewer(): Reviewer {
    val orderedChunks = chunks.sortedBy { it.chunk.orderIndex }.map { it.toUiChunk() }
    return Reviewer(
        id = reviewer.id.toString(),
        title = reviewer.title,
        chunkSize = reviewer.chunkSize,
        items = orderedChunks.flatMap { it.items },
        chunks = orderedChunks,
    )
}

class ReviewerRepository(private val database: LynxLockDatabase) {

    private val dao = database.reviewerDao()
    private val json = Json { ignoreUnknownKeys = true }

    val reviewers: Flow<List<Reviewer>> = dao.observeReviewers().map { list ->
        list.map { it.toUiReviewer() }
    }

    suspend fun seedIfEmpty() {
        if (dao.countReviewers() > 0) return
        val now = System.currentTimeMillis()
        database.withTransaction {
            MockLynxLockData.seedReviewers.asReversed().forEach { seed ->
                insertParsedReviewer(seed.title, seed.rawText, seed.chunkSize, now)
            }
        }
    }

    suspend fun createReviewer(title: String, sourceText: String, chunkSize: Int): Reviewer? {
        val items = VerbatimReviewerParser.parse(sourceText)
        if (items.isEmpty()) return null
        val now = System.currentTimeMillis()
        return database.withTransaction {
            insertParsedReviewer(title.trim(), sourceText, chunkSize, now)
        }
    }

    /**
     * Saves an AI-extracted deck as one Room reviewer, keeping the AI chunk grouping. All inserts
     * run in a single transaction so a partial deck is never left behind.
     */
    suspend fun saveExtractedDeck(
        title: String,
        sourceText: String,
        chunkSize: Int,
        deck: ExtractedDeckDto,
    ): Reviewer? {
        val cleanTitle = title.trim().ifEmpty { deck.title.trim() }
        if (cleanTitle.isEmpty()) return null
        val cleanChunks = deck.chunks.map { chunk ->
            chunk.cards.mapNotNull { card ->
                val term = card.term.trim()
                val definition = card.definition.trim()
                if (term.isEmpty() || definition.isEmpty()) null else term to definition
            }
        }.filter { it.isNotEmpty() }
        if (cleanChunks.isEmpty()) return null

        val now = System.currentTimeMillis()
        return database.withTransaction {
            val reviewerId = dao.insertReviewer(
                ReviewerEntity(
                    title = cleanTitle,
                    sourceText = sourceText,
                    chunkSize = chunkSize,
                    createdAt = now,
                    updatedAt = now,
                )
            )
            val uiChunks = cleanChunks.mapIndexed { position, cards ->
                val chunkId = dao.insertChunk(
                    ReviewerChunkEntity(reviewerId = reviewerId, orderIndex = position)
                )
                val entities = cards.map { (term, definition) ->
                    RecallItemEntity(
                        chunkId = chunkId,
                        prompt = term,
                        exactAnswer = definition,
                    )
                }
                val itemIds = dao.insertItems(entities)
                Chunk(
                    id = chunkId.toString(),
                    index = position,
                    items = entities.mapIndexed { index, entity ->
                        StudyItem(
                            id = itemIds[index].toString(),
                            term = entity.prompt,
                            definition = entity.exactAnswer,
                        )
                    },
                )
            }
            Reviewer(
                id = reviewerId.toString(),
                title = cleanTitle,
                chunkSize = chunkSize,
                items = uiChunks.flatMap { it.items },
                chunks = uiChunks,
            )
        }
    }

    suspend fun importShared(payload: ReviewerSharePayload): Long {
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val reviewerId = dao.insertReviewer(
                ReviewerEntity(
                    title = payload.title.trim(),
                    sourceText = payload.toSourceText(),
                    chunkSize = payload.chunkSize,
                    createdAt = now,
                    updatedAt = now,
                )
            )
            payload.chunks.sortedBy { it.orderIndex }.forEachIndexed { position, chunk ->
                val chunkId = dao.insertChunk(
                    ReviewerChunkEntity(
                        reviewerId = reviewerId,
                        orderIndex = chunk.orderIndex.takeIf { it >= 0 } ?: position,
                    )
                )
                val entities = chunk.items.map { item ->
                    RecallItemEntity(
                        chunkId = chunkId,
                        prompt = item.prompt,
                        exactAnswer = item.exactAnswer,
                        alternateAnswersJson = json.encodeToString(item.alternateAnswers),
                        difficulty = item.difficulty.coerceIn(1, 5),
                    )
                }
                if (entities.isNotEmpty()) dao.insertItems(entities)
            }
            reviewerId
        }
    }

    suspend fun recordAttempt(chunkId: Long, scorePercent: Int) {
        dao.recordAttempt(chunkId, scorePercent.coerceIn(0, 100))
    }

    suspend fun markChunkMastered(chunkId: Long, scorePercent: Int) {
        dao.recordAttempt(chunkId, scorePercent.coerceIn(0, 100))
        dao.markMastered(chunkId, System.currentTimeMillis())
    }

    suspend fun incrementMissCounts(itemIds: List<Long>) {
        if (itemIds.isEmpty()) return
        dao.incrementMissCounts(itemIds)
    }

    private suspend fun insertParsedReviewer(
        title: String,
        sourceText: String,
        chunkSize: Int,
        timestamp: Long,
    ): Reviewer {
        val parsed = VerbatimReviewerParser.parse(sourceText)
        val chunks = VerbatimReviewerParser.chunk(parsed, chunkSize)
        val reviewerId = dao.insertReviewer(
            ReviewerEntity(
                title = title,
                sourceText = sourceText,
                chunkSize = chunkSize,
                createdAt = timestamp,
                updatedAt = timestamp,
            )
        )
        val uiChunks = chunks.mapIndexed { position, chunkItems ->
            val chunkId = dao.insertChunk(
                ReviewerChunkEntity(reviewerId = reviewerId, orderIndex = position)
            )
            val entities = chunkItems.map { item ->
                RecallItemEntity(
                    chunkId = chunkId,
                    prompt = item.prompt,
                    exactAnswer = item.exactAnswer,
                )
            }
            val itemIds = dao.insertItems(entities)
            Chunk(
                id = chunkId.toString(),
                index = position,
                items = entities.mapIndexed { index, entity ->
                    StudyItem(
                        id = itemIds[index].toString(),
                        term = entity.prompt,
                        definition = entity.exactAnswer,
                    )
                },
            )
        }
        return Reviewer(
            id = reviewerId.toString(),
            title = title,
            chunkSize = chunkSize,
            items = uiChunks.flatMap { it.items },
            chunks = uiChunks,
        )
    }

    private fun ReviewerSharePayload.toSourceText(): String =
        chunks.sortedBy { it.orderIndex }
            .flatMap { chunk: ReviewerShareChunk -> chunk.items }
            .joinToString("\n") { item: ReviewerShareItem -> "${item.prompt} - ${item.exactAnswer}" }
}
