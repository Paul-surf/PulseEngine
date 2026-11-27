package com.pulseengine.heartmonitor.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ExerciseEntity::class, BodyMetricsEntity::class, PendingExerciseDeletionEntity::class, PersonalRecordEntity::class],
    version = 15,
    exportSchema = false
)
@TypeConverters(Converters::class, PersonalRecordCategoryConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun bodyMetricsDao(): BodyMetricsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE exercises ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE exercises ADD COLUMN syncUpdatedAtMillis INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE exercises ADD COLUMN syncDirty INTEGER NOT NULL DEFAULT 1")
                database.execSQL("UPDATE exercises SET syncId = lower(hex(randomblob(16))), syncUpdatedAtMillis = dateMillis")

                database.execSQL("ALTER TABLE body_metrics ADD COLUMN syncUpdatedAtMillis INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE body_metrics ADD COLUMN syncDirty INTEGER NOT NULL DEFAULT 1")
                database.execSQL("UPDATE body_metrics SET syncUpdatedAtMillis = COALESCE(lastSyncTimeMillis, 0)")
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS pending_exercise_deletions (" +
                        "syncId TEXT NOT NULL, " +
                        "deletedAtMillis INTEGER NOT NULL, " +
                        "PRIMARY KEY(syncId)" +
                    ")"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE exercises ADD COLUMN diveLengthMeters INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE exercises ADD COLUMN estimatedDiveLengthMeters INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE exercises ADD COLUMN diveSplits TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE exercises ADD COLUMN recoveryHrData TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE exercises ADD COLUMN recoverySpo2Data TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE exercises ADD COLUMN recoveryDurationSeconds INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN apneaTableBreathHoldSplitsSeconds TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS personal_records (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "category TEXT NOT NULL, " +
                        "value INTEGER NOT NULL, " +
                        "recordedAtMillis INTEGER NOT NULL, " +
                        "exerciseId INTEGER, " +
                        "notes TEXT NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_personal_records_category ON personal_records(category)")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE personal_records ADD COLUMN diveTimeSeconds INTEGER")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN divePoolLengthMeters INTEGER NOT NULL DEFAULT 25")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN breathUpHrData TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN breathUpSpo2Data TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pulse_engine_database"
                )
                .addMigrations(MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
