package com.lynxlock.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.lynxlock.app.data.local.entity.RecallItemEntity
import com.lynxlock.app.data.local.entity.ReviewerChunkEntity
import com.lynxlock.app.data.local.entity.ReviewerEntity
import kotlinx.coroutines.flow.Flow

data class ReviewerWithChunks(
    @Embedded val reviewer: ReviewerEntity,
    @Relation(
        entity = ReviewerChunkEntity::class,
        parentColumn = "id",
        entityColumn = "reviewerId",
    )
    val chunks: List<ChunkWithItems>,
)

data class ChunkWithItems(
    @Embedded val chunk: ReviewerChunkEntity,
    @Relation(
        entity = RecallItemEntity::class,
        parentColumn = "id",
        entityColumn = "chunkId",
    )
    val items: List<RecallItemEntity>,
)

@Dao
abstract class ReviewerDao {

    @Transaction
    @Query("SELECT * FROM reviewers ORDER BY createdAt DESC, id DESC")
    abstract fun observeReviewers(): Flow<List<ReviewerWithChunks>>

    @Transaction
    @Query("SELECT * FROM reviewers ORDER BY createdAt DESC, id DESC")
    abstract suspend fun getAllReviewers(): List<ReviewerWithChunks>

    @Transaction
    @Query("SELECT * FROM reviewers WHERE id = :reviewerId")
    abstract suspend fun getReviewer(reviewerId: Long): ReviewerWithChunks?

    @Transaction
    @Query("SELECT * FROM reviewer_chunks WHERE id = :chunkId")
    abstract fun observeChunk(chunkId: Long): Flow<ChunkWithItems?>

    @Transaction
    @Query("SELECT * FROM reviewer_chunks WHERE id = :chunkId")
    abstract suspend fun getChunk(chunkId: Long): ChunkWithItems?

    @Query("SELECT COUNT(*) FROM reviewers")
    abstract suspend fun countReviewers(): Int

    @Insert
    abstract suspend fun insertReviewer(reviewer: ReviewerEntity): Long

    @Insert
    abstract suspend fun insertChunk(chunk: ReviewerChunkEntity): Long

    @Insert
    abstract suspend fun insertItems(items: List<RecallItemEntity>): List<Long>

    @Update
    abstract suspend fun updateReviewer(reviewer: ReviewerEntity)

    @Query("UPDATE reviewers SET title = :title, updatedAt = :updatedAt WHERE id = :reviewerId")
    abstract suspend fun renameReviewer(reviewerId: Long, title: String, updatedAt: Long)

    @Query("DELETE FROM reviewers WHERE id = :reviewerId")
    abstract suspend fun deleteReviewer(reviewerId: Long)

    @Query(
        "UPDATE recall_items SET prompt = :prompt, exactAnswer = :exactAnswer, " +
            "alternateAnswersJson = '[]', aiQuizJson = NULL WHERE id = :itemId"
    )
    abstract suspend fun updateRecallItem(itemId: Long, prompt: String, exactAnswer: String)

    @Query("UPDATE reviewer_chunks SET masteredAt = NULL WHERE id = :chunkId")
    abstract suspend fun clearMastered(chunkId: Long)

    @Query(
        "UPDATE reviewer_chunks SET studyCount = studyCount + 1, lastScorePercent = :scorePercent " +
            "WHERE id = :chunkId"
    )
    abstract suspend fun recordAttempt(chunkId: Long, scorePercent: Int)

    @Query("UPDATE reviewer_chunks SET masteredAt = :masteredAt WHERE id = :chunkId")
    abstract suspend fun markMastered(chunkId: Long, masteredAt: Long)

    @Query("UPDATE recall_items SET missCount = missCount + 1 WHERE id IN (:itemIds)")
    abstract suspend fun incrementMissCounts(itemIds: List<Long>)
}
