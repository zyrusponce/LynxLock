package com.lynxlock.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.lynxlock.app.data.local.entity.SessionLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionLogDao {

    @Insert
    suspend fun insert(log: SessionLogEntity): Long

    @Query("SELECT * FROM session_logs ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<SessionLogEntity>>

    @Query("SELECT * FROM session_logs WHERE chunkId = :chunkId ORDER BY startedAt DESC, id DESC")
    fun observeForChunk(chunkId: Long): Flow<List<SessionLogEntity>>
}
