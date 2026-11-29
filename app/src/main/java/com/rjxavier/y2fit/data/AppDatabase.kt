package com.rjxavier.y2fit.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Exercise::class, WorkoutSet::class, BodyWeight::class, WorkoutDay::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): GymDao

    companion object {
        /** v2 adds named workout days. Existing logs are kept. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `workout_days` (`epochDay` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`epochDay`))",
                )
            }
        }

        fun build(context: Context): AppDatabase =
            // The file keeps its original name so existing logs survive the rename to JETS8.
            Room.databaseBuilder(context, AppDatabase::class.java, "y2fit.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
