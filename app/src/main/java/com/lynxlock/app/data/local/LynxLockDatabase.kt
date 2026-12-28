package com.lynxlock.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.lynxlock.app.data.local.dao.ReviewerDao
import com.lynxlock.app.data.local.dao.SessionLogDao
import com.lynxlock.app.data.local.entity.RecallItemEntity
import com.lynxlock.app.data.local.entity.ReviewerChunkEntity
import com.lynxlock.app.data.local.entity.ReviewerEntity
import com.lynxlock.app.data.local.entity.SessionLogEntity

@Database(
    entities = [
        ReviewerEntity::class,
        ReviewerChunkEntity::class,
        RecallItemEntity::class,
        SessionLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LynxLockDatabase : RoomDatabase() {

    abstract fun reviewerDao(): ReviewerDao

    abstract fun sessionLogDao(): SessionLogDao

    companion object {
        @Volatile
        private var instance: LynxLockDatabase? = null

        fun get(context: Context): LynxLockDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LynxLockDatabase::class.java,
                    "lynxlock.db",
                ).build().also { instance = it }
            }
    }
}
