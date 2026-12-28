package com.lynxlock.app.data.repository

import com.lynxlock.app.data.local.dao.SessionLogDao
import com.lynxlock.app.data.local.entity.SessionLogEntity
import com.lynxlock.app.ui.model.StrictnessMode
import kotlinx.coroutines.flow.Flow

class SessionRepository(private val dao: SessionLogDao) {

    val recentLogs: Flow<List<SessionLogEntity>> = dao.observeAll()

    fun observeForChunk(chunkId: Long): Flow<List<SessionLogEntity>> = dao.observeForChunk(chunkId)

    suspend fun logSession(
        chunkId: Long,
        mode: StrictnessMode,
        startedAtEpochMs: Long,
        endedAtEpochMs: Long,
        durationMs: Long,
        scorePercent: Int,
        passed: Boolean,
        usedEmergencyPass: Boolean,
    ): Long = dao.insert(
        SessionLogEntity(
            chunkId = chunkId,
            mode = mode.name,
            startedAt = startedAtEpochMs.coerceAtLeast(0L),
            endedAt = endedAtEpochMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            scorePercent = scorePercent.coerceIn(0, 100),
            passed = passed,
            usedEmergencyPass = usedEmergencyPass,
        )
    )
}
