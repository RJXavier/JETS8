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
}
