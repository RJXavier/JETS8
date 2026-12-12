package com.rjxavier.jets8.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** On-device database file name. */
internal const val DB_FILE = "jets8.db"

@Database(
    entities = [
        Category::class, Exercise::class, WorkoutSet::class, BodyWeight::class, WorkoutDay::class,
        Routine::class, RoutineItem::class, SupersetLink::class,
    ],
    version = 10,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): GymDao

    companion object {
        /** v2 adds named workout days. Existing logs are kept. */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `workout_days` (`epochDay` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`epochDay`))",
                )
            }
        }

        /**
         * v3 adds routines, cardio calories and heart rate, and a few more
         * cardio exercises for people who already have the Cardio category.
         */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `calories` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `heartRate` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `workout_days` ADD COLUMN `routineId` INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS `routines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `routine_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `routineId` INTEGER NOT NULL, " +
                        "`exerciseId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `sets` INTEGER NOT NULL, `reps` INTEGER NOT NULL, " +
                                                "FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_items_routineId` ON `routine_items` (`routineId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_items_exerciseId` ON `routine_items` (`exerciseId`)")
                for ((name, type) in Seed.newCardio) {
                    db.execSQL(
                        "INSERT INTO exercises (name, categoryId, type) SELECT ?, id, ? FROM categories " +
                            "WHERE name = 'Cardio' COLLATE NOCASE AND NOT EXISTS (SELECT 1 FROM exercises WHERE name = ? COLLATE NOCASE) LIMIT 1",
                        arrayOf<Any>(name, type.name, name),
                    )
                }
            }
        }

        /**
         * v4 adds rep ranges to routines. Some early v3 builds had a measurements table, since
         * removed, so it's dropped here; and the column is only added where it's missing.
         */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val hasMax = db.query("PRAGMA table_info(`routine_items`)").use { c ->
                    val name = c.getColumnIndex("name")
                    generateSequence { if (c.moveToNext()) c.getString(name) else null }.any { it == "maxReps" }
                }
                if (!hasMax) db.execSQL("ALTER TABLE `routine_items` ADD COLUMN `maxReps` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("DROP TABLE IF EXISTS `measurements`")
            }
        }

        /** v5 adds treadmill incline and rower damper to cardio sets. */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `incline` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `damper` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v6 adds a typed-in speed to cardio sets (a treadmill's setting, say). */
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `speed` REAL NOT NULL DEFAULT 0")
            }
        }

        /** v7 adds tape measurements and typed-in body fat / lean mass. */
        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tape` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                        "`kind` TEXT NOT NULL, `value` REAL NOT NULL, `source` TEXT NOT NULL)",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tape_epochDay_kind` ON `tape` (`epochDay`, `kind`)")
            }
        }

        /** v8 adds warm-up sets and supersets. Existing logs are kept. */
        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `warmup` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `superset_links` (`epochDay` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`epochDay`, `exerciseId`))",
                )
            }
        }

        /** v9 drops tape measurements and typed-in body fat: body is weight and BMI only. */
        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `tape`")
            }
        }

        /** v10 adds a wider exercise library. Names already taken (any case) are left alone. */
        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for ((cat, list) in Seed.v10) {
                    db.execSQL(
                        "INSERT INTO categories (name) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = ? COLLATE NOCASE)",
                        arrayOf<Any>(cat, cat),
                    )
                    for ((name, type) in list) db.execSQL(
                        "INSERT INTO exercises (name, categoryId, type) SELECT ?, id, ? FROM categories " +
                            "WHERE name = ? COLLATE NOCASE AND NOT EXISTS (SELECT 1 FROM exercises WHERE name = ? COLLATE NOCASE) LIMIT 1",
                        arrayOf<Any>(name, type.name, cat, name),
                    )
                }
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_FILE)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                .build()
    }
}
