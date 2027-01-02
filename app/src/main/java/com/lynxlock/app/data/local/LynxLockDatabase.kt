package com.lynxlock.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
    exportSchema = false,
)
abstract class LynxLockDatabase : RoomDatabase() {

    abstract fun reviewerDao(): ReviewerDao

    abstract fun sessionLogDao(): SessionLogDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recall_items ADD COLUMN aiQuizJson TEXT")
            }
        }

        @Volatile
        private var instance: LynxLockDatabase? = null

        fun get(context: Context): LynxLockDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LynxLockDatabase::class.java,
                    "lynxlock.db",
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
