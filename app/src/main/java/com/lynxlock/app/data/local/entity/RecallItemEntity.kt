package com.lynxlock.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recall_items",
    foreignKeys = [
        ForeignKey(
            entity = ReviewerChunkEntity::class,
            parentColumns = ["id"],
            childColumns = ["chunkId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("chunkId")],
)
data class RecallItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val chunkId: Long,
    val prompt: String,
    val exactAnswer: String,
    val alternateAnswersJson: String = "[]",
    val difficulty: Int = 1,
    val missCount: Int = 0,
    /** AI-written question wording as JSON; null for manually typed or edited cards. */
    val aiQuizJson: String? = null,
)
