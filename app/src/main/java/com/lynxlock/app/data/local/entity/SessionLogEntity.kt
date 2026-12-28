package com.lynxlock.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session_logs",
    indices = [Index("chunkId")],
)
data class SessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val chunkId: Long,
    val mode: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationMs: Long,
    val scorePercent: Int,
    val passed: Boolean,
    val usedEmergencyPass: Boolean,
)
