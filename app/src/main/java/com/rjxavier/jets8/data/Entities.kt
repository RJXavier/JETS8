package com.rjxavier.jets8.data

import androidx.room.ColumnInfo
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
    /** Cardio extras, 0 = not recorded. */
    @ColumnInfo(defaultValue = "0") val calories: Int = 0,
    /** Kept so older logs stay intact; no longer entered, shown or exported. */
    @ColumnInfo(defaultValue = "0") val heartRate: Int = 0,
    /** Machine speed in km/h as set or read off the display; 0 = work it out from distance and time. */
    @ColumnInfo(defaultValue = "0") val speed: Double = 0.0,
    /** Treadmill incline in percent. */
    @ColumnInfo(defaultValue = "0") val incline: Double = 0.0,
    /** Rower, ski erg or air bike damper setting, 1 to 10. */
    @ColumnInfo(defaultValue = "0") val damper: Int = 0,
    /** A warm-up set: shown in the log, left out of volume, records and suggestions. */
    @ColumnInfo(defaultValue = "0") val warmup: Boolean = false,
)

/** Only the sets that count: warm-ups are logged but never scored. */
fun List<WorkoutSet>.working(): List<WorkoutSet> = if (none { it.warmup }) this else filterNot { it.warmup }

/** On [epochDay], [exerciseId] is done as a superset with the exercise logged just before it. */
@Entity(tableName = "superset_links", primaryKeys = ["epochDay", "exerciseId"])
data class SupersetLink(val epochDay: Long, val exerciseId: Long)

@Entity(tableName = "body_weight", indices = [Index(value = ["epochDay"], unique = true)])
data class BodyWeight(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val weightKg: Double,
)

/**
 * Optional name for a day's whole session, e.g. "Chest Day" or "Push", and the routine it
 * follows, if one was started. One row per day.
 */
@Entity(tableName = "workout_days")
data class WorkoutDay(
    @PrimaryKey val epochDay: Long,
    val name: String,
    val routineId: Long? = null,
)

/** A saved workout plan, e.g. "Push A". */
@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

/**
 * One exercise in a routine, with its target sets and reps, in [position] order. With [maxReps]
 * above [reps] the target is a range, e.g. 8–12; otherwise it's [reps] exactly.
 */
@Entity(
    tableName = "routine_items",
    indices = [Index("routineId"), Index("exerciseId")],
    foreignKeys = [
        ForeignKey(entity = Routine::class, parentColumns = ["id"], childColumns = ["routineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class RoutineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    val sets: Int = 3,
    val reps: Int = 8,
    @ColumnInfo(defaultValue = "0") val maxReps: Int = 0,
) {
    /** The top of the rep range: [maxReps] when it's set, else [reps]. */
    val topReps: Int get() = if (maxReps > reps) maxReps else reps
}

/** Query result: the last day before some day that a routine was followed. */
data class RoutineUse(val routineId: Long, val lastDay: Long)

/** Query result: one trained day's totals. */
data class DaySummary(val epochDay: Long, val sets: Int, val exercises: Int, val volumeKg: Double = 0.0)

/** Query result: one exercise trained on a day. */
data class DayExerciseName(val epochDay: Long, val name: String)

/** Query result: how many sets an exercise has. */
data class ExerciseCount(val exerciseId: Long, val sets: Int)

/** Query result: an exercise trained on a day. */
data class ExerciseDay(val epochDay: Long, val exerciseId: Long)
