package com.lynxlock.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reviewers")
data class ReviewerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceText: String,
    val chunkSize: Int,
    val createdAt: Long,
    val updatedAt: Long,
)
