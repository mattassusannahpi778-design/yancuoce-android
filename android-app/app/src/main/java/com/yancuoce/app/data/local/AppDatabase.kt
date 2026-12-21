package com.yancuoce.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaxonomyNodeEntity::class,
        MistakeEntity::class,
        ExamPaperEntity::class,
        ExamQuestionEntity::class,
        ReviewLogEntity::class,
        StudyDailyStatEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taxonomyDao(): TaxonomyDao
    abstract fun mistakeDao(): MistakeDao
    abstract fun examDao(): ExamDao
    abstract fun reviewLogDao(): ReviewLogDao
    abstract fun studyDailyStatDao(): StudyDailyStatDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_daily_stats` (
                        `dateIso` TEXT NOT NULL,
                        `totalSeconds` INTEGER NOT NULL,
                        `hourlySecondsJson` TEXT NOT NULL,
                        `sessionCount` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`dateIso`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "yancuoce_vault.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
