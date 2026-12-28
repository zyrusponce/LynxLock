package com.lynxlock.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reviewer_chunks",
    foreignKeys = [
        ForeignKey(
            entity = ReviewerEntity::class,
            parentColumns = ["id"],
            childColumns = ["reviewerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reviewerId")],
)
data class ReviewerChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val reviewerId: Long,
    val orderIndex: Int,
    val studyCount: Int = 0,
    val lastScorePercent: Int? = null,
    val masteredAt: Long? = null,
)
