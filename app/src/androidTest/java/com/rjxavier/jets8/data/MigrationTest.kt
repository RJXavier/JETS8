package com.rjxavier.jets8.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks that upgrading the database keeps people's logs. Each test builds an old-version
 * database from its exported schema, fills it, migrates, and lets Room validate the result
 * against the current schema.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun v1ToV2KeepsLogsAndAddsWorkoutNames() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Chest')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'Bench Press', 1, 'WEIGHT_REPS')")
            execSQL(
                "INSERT INTO sets (id, exerciseId, epochDay, weightKg, reps, distanceKm, durationSec, note, createdAt) " +
                    "VALUES (1, 1, 20000, 100.0, 5, 0.0, 0, 'felt good', 1)",
            )
            execSQL("INSERT INTO body_weight (id, epochDay, weightKg) VALUES (1, 20000, 80.5)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 2, true, AppDatabase.MIGRATION_1_2)

        db.query("SELECT weightKg, reps, note FROM sets WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(100.0, c.getDouble(0), 0.0)
            assertEquals(5, c.getInt(1))
            assertEquals("felt good", c.getString(2))
        }
        db.query("SELECT weightKg FROM body_weight").use { c ->
            c.moveToFirst()
            assertEquals(80.5, c.getDouble(0), 0.0)
        }
        // The new table exists and accepts a name.
        db.execSQL("INSERT INTO workout_days (epochDay, name) VALUES (20000, 'Push')")
        db.query("SELECT COUNT(*) FROM workout_days").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    @Test
    fun v2ToV3KeepsLogsAndAddsRoutinesAndCardio() {
        helper.createDatabase(dbName, 2).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Cardio')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'Running', 1, 'DISTANCE_TIME')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (2, 'treadmill', 1, 'DISTANCE_TIME')")
            execSQL(
                "INSERT INTO sets (id, exerciseId, epochDay, weightKg, reps, distanceKm, durationSec, note, createdAt) " +
                    "VALUES (1, 1, 20000, 0.0, 0, 5.0, 1500, '', 1)",
            )
            execSQL("INSERT INTO workout_days (epochDay, name) VALUES (20000, 'Run')")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true, AppDatabase.MIGRATION_2_3)

        db.query("SELECT distanceKm, calories, heartRate FROM sets WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(5.0, c.getDouble(0), 0.0)
            assertEquals(0, c.getInt(1))
            assertEquals(0, c.getInt(2))
        }
        db.query("SELECT name, routineId FROM workout_days").use { c ->
            c.moveToFirst()
            assertEquals("Run", c.getString(0))
            assertEquals(true, c.isNull(1))
        }
        // New cardio was added under Cardio, but an existing name in another case wasn't duplicated.
        db.query("SELECT COUNT(*) FROM exercises WHERE name = 'Swimming' AND categoryId = 1").use { c ->
            c.moveToFirst(); assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM exercises WHERE name LIKE 'treadmill'").use { c ->
            c.moveToFirst(); assertEquals(1, c.getInt(0))
        }
        db.execSQL("INSERT INTO routines (id, name) VALUES (1, 'Push')")
        db.execSQL("INSERT INTO routine_items (routineId, exerciseId, position, sets, reps) VALUES (1, 1, 0, 3, 8)")
    }

    @Test
    fun v3ToV4AddsRepRangesAndKeepsRoutines() {
        helper.createDatabase(dbName, 3).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Chest')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'Bench', 1, 'WEIGHT_REPS')")
            execSQL("INSERT INTO routines (id, name) VALUES (1, 'Push')")
            execSQL("INSERT INTO routine_items (routineId, exerciseId, position, sets, reps) VALUES (1, 1, 0, 3, 8)")
            // An early v3 build had this table; v4 must not trip over it.
            execSQL("CREATE TABLE measurements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, epochDay INTEGER NOT NULL, kind TEXT NOT NULL, value REAL NOT NULL)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 4, true, AppDatabase.MIGRATION_3_4)

        db.query("SELECT sets, reps, maxReps FROM routine_items").use { c ->
            c.moveToFirst()
            assertEquals(3, c.getInt(0))
            assertEquals(8, c.getInt(1))
            assertEquals(0, c.getInt(2))
        }
        db.query("SELECT COUNT(*) FROM sqlite_master WHERE name = 'measurements'").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun v4ToV5AddsInclineAndDamperAndKeepsSets() {
        helper.createDatabase(dbName, 4).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Cardio')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'Treadmill', 1, 'DISTANCE_TIME')")
            execSQL(
                "INSERT INTO sets (id, exerciseId, epochDay, weightKg, reps, distanceKm, durationSec, note, createdAt, calories, heartRate) " +
                    "VALUES (1, 1, 20000, 0.0, 0, 5.0, 1500, '', 1, 300, 140)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 5, true, AppDatabase.MIGRATION_4_5)

        db.query("SELECT distanceKm, calories, incline, damper FROM sets WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(5.0, c.getDouble(0), 0.0)
            assertEquals(300, c.getInt(1))
            assertEquals(0.0, c.getDouble(2), 0.0)
            assertEquals(0, c.getInt(3))
        }
    }

    @Test
    fun v5ToV6AddsSpeedAndKeepsSets() {
        helper.createDatabase(dbName, 5).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Cardio')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'Treadmill', 1, 'DISTANCE_TIME')")
            execSQL(
                "INSERT INTO sets (id, exerciseId, epochDay, weightKg, reps, distanceKm, durationSec, note, createdAt, calories, heartRate, incline, damper) " +
                    "VALUES (1, 1, 20000, 0.0, 0, 5.0, 1500, '', 1, 300, 0, 6.0, 0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 6, true, AppDatabase.MIGRATION_5_6)

        db.query("SELECT distanceKm, incline, speed FROM sets WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(5.0, c.getDouble(0), 0.0)
            assertEquals(6.0, c.getDouble(1), 0.0)
            assertEquals(0.0, c.getDouble(2), 0.0)
        }
    }

    @Test
    fun v6ToV7AddsTapeAndKeepsBodyWeight() {
        helper.createDatabase(dbName, 6).apply {
            execSQL("INSERT INTO body_weight (id, epochDay, weightKg) VALUES (1, 20000, 80.5)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 7, true, AppDatabase.MIGRATION_6_7)

        db.query("SELECT weightKg FROM body_weight").use { c ->
            c.moveToFirst()
            assertEquals(80.5, c.getDouble(0), 0.0)
        }
        // One value per kind per day: saving again replaces it.
        db.execSQL("INSERT INTO tape (epochDay, kind, value, source) VALUES (20000, 'WAIST', 84.0, '')")
        db.execSQL("INSERT OR REPLACE INTO tape (epochDay, kind, value, source) VALUES (20000, 'WAIST', 83.5, '')")
        db.query("SELECT COUNT(*), MAX(value) FROM tape").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
            assertEquals(83.5, c.getDouble(1), 0.0)
        }
    }

    @Test
    fun v7ToV8AddsWarmupsAndSupersetsAndKeepsSets() {
        helper.createDatabase(dbName, 7).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Back')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'Deadlift', 1, 'WEIGHT_REPS')")
            execSQL(
                "INSERT INTO sets (id, exerciseId, epochDay, weightKg, reps, distanceKm, durationSec, note, createdAt, calories, heartRate, speed, incline, damper) " +
                    "VALUES (1, 1, 20000, 140.0, 5, 0.0, 0, '', 1, 0, 0, 0.0, 0.0, 0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 8, true, AppDatabase.MIGRATION_7_8)

        db.query("SELECT weightKg, warmup FROM sets WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(140.0, c.getDouble(0), 0.0)
            assertEquals(0, c.getInt(1)) // old sets are working sets
        }
        db.execSQL("INSERT INTO superset_links (epochDay, exerciseId) VALUES (20000, 1)")
        db.execSQL("INSERT OR REPLACE INTO superset_links (epochDay, exerciseId) VALUES (20000, 1)")
        db.query("SELECT COUNT(*) FROM superset_links").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    @Test
    fun v8ToV9DropsTapeAndKeepsBodyWeight() {
        helper.createDatabase(dbName, 8).apply {
            execSQL("INSERT INTO body_weight (id, epochDay, weightKg) VALUES (1, 20000, 80.5)")
            execSQL("INSERT INTO tape (epochDay, kind, value, source) VALUES (20000, 'WAIST', 84.0, '')")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 9, true, AppDatabase.MIGRATION_8_9)

        db.query("SELECT weightKg FROM body_weight").use { c ->
            c.moveToFirst()
            assertEquals(80.5, c.getDouble(0), 0.0)
        }
        db.query("SELECT COUNT(*) FROM sqlite_master WHERE name = 'tape'").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun v9ToV10AddsExercisesWithoutDuplicates() {
        helper.createDatabase(dbName, 9).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'chest')")
            // The user already made one of the new names, under their own category.
            execSQL("INSERT INTO categories (id, name) VALUES (2, 'Mine')")
            execSQL("INSERT INTO exercises (id, name, categoryId, type) VALUES (1, 'pec deck', 2, 'WEIGHT_REPS')")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 10, true, AppDatabase.MIGRATION_9_10)

        db.query("SELECT categoryId FROM exercises WHERE name = 'pec deck' COLLATE NOCASE").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(2, c.getInt(0))
        }
        db.query("SELECT c.name FROM exercises e JOIN categories c ON c.id = e.categoryId WHERE e.name = 'Pendlay Row'").use { c ->
            c.moveToFirst()
            assertEquals("Back", c.getString(0))
        }
        db.query("SELECT COUNT(*) FROM categories WHERE name = 'chest' COLLATE NOCASE").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }
}
