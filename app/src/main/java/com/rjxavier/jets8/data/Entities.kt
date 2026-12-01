package com.rjxavier.jets8.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** How an exercise is measured. Room stores enums by name automatically. */
enum class ExerciseType(val label: String) {
    WEIGHT_REPS("WEIGHT × REPS"),
    REPS("REPS ONLY"),
    DISTANCE_TIME("DISTANCE + TIME"),
    TIME("TIME ONLY"),
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "exercises",
    indices = [Index("categoryId"), Index(value = ["name"], unique = true)],
)
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val type: ExerciseType = ExerciseType.WEIGHT_REPS,
)

/**
 * One logged set. Weight is always stored in kg and distance in km;
 * conversion to imperial happens only at display time.
 */
@Entity(
    tableName = "sets",
    indices = [Index("exerciseId"), Index("epochDay")],
    foreignKeys = [
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val epochDay: Long,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val distanceKm: Double = 0.0,
    val durationSec: Int = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "body_weight", indices = [Index(value = ["epochDay"], unique = true)])
data class BodyWeight(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val weightKg: Double,
)

/** Optional name for a day's whole session, e.g. "Chest Day" or "Push". One row per day. */
@Entity(tableName = "workout_days")
data class WorkoutDay(
    @PrimaryKey val epochDay: Long,
    val name: String,
)

/** Query result: one trained day's totals. */
data class DaySummary(val epochDay: Long, val sets: Int, val exercises: Int)

/** Query result: how many sets an exercise has. */
data class ExerciseCount(val exerciseId: Long, val sets: Int)
