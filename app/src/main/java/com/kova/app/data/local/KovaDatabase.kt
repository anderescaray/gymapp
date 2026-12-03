package com.kova.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RoutineDayEntity::class,
        ExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class KovaDatabase : RoomDatabase() {
    abstract fun routineDayDao(): RoutineDayDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
    abstract fun workoutSetDao(): WorkoutSetDao

    companion object {
        @Volatile
        private var instance: KovaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN manualOneRmKg REAL")
                db.execSQL("ALTER TABLE exercises ADD COLUMN manualOneRmDateEpochDay INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routine_days ADD COLUMN includeInRotation INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE exercises ADD COLUMN linkedGroupId TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exercises_linkedGroupId ON exercises (linkedGroupId)")
            }
        }

        fun getInstance(context: Context): KovaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KovaDatabase::class.java,
                    "kova_gym.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
