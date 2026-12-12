package com.rjxavier.jets8.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GymDao {
    // ---- categories
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM categories")
    suspend fun allCategoriesOnce(): List<Category>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query("SELECT * FROM categories WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun categoryByName(name: String): Category?

    @Insert
    suspend fun insertCategory(c: Category): Long

    // ---- exercises
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun exercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises")
    suspend fun allExercisesOnce(): List<Exercise>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun exerciseCount(): Int

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun exercise(id: Long): Flow<Exercise?>

    @Query("SELECT * FROM exercises WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun exerciseByName(name: String): Exercise?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercise(e: Exercise): Long

    @Update
    suspend fun updateExercise(e: Exercise)

    @Delete
    suspend fun deleteExercise(e: Exercise)

    // ---- sets
    @Query("SELECT * FROM sets WHERE epochDay = :day ORDER BY createdAt")
    fun setsOnDay(day: Long): Flow<List<WorkoutSet>>

    @Query("SELECT * FROM sets WHERE epochDay = :day ORDER BY createdAt")
    suspend fun setsOnDayOnce(day: Long): List<WorkoutSet>

    @Query("SELECT * FROM sets WHERE exerciseId = :exId ORDER BY epochDay, createdAt")
    fun setsForExercise(exId: Long): Flow<List<WorkoutSet>>

    @Query("SELECT * FROM sets ORDER BY epochDay, createdAt")
    suspend fun allSetsOnce(): List<WorkoutSet>

    @Query("SELECT * FROM sets ORDER BY epochDay, createdAt")
    fun allSets(): Flow<List<WorkoutSet>>

    @Query("SELECT DISTINCT epochDay FROM sets")
    fun trainedDays(): Flow<List<Long>>

    /** One row per trained day: how many sets and how many different exercises. */
    @Query("SELECT epochDay, COUNT(*) AS sets, COUNT(DISTINCT exerciseId) AS exercises, SUM(CASE WHEN warmup = 0 THEN weightKg * reps ELSE 0 END) AS volumeKg FROM sets GROUP BY epochDay ORDER BY epochDay")
    fun daySummaries(): Flow<List<DaySummary>>

    /** Each trained day's exercises in the order first logged, to label unnamed workouts. */
    @Query("SELECT s.epochDay AS epochDay, e.name AS name FROM sets s JOIN exercises e ON e.id = s.exerciseId GROUP BY s.epochDay, s.exerciseId ORDER BY s.epochDay, MIN(s.createdAt)")
    fun dayExerciseNames(): Flow<List<DayExerciseName>>

    /** Logged sets per exercise, for sorting and labelling exercise lists. */
    /** Each exercise's trained days, for "last done" and this week's sessions in the picker. */
    @Query("SELECT DISTINCT epochDay, exerciseId FROM sets")
    fun exerciseDays(): Flow<List<ExerciseDay>>

    @Query("SELECT exerciseId, COUNT(*) AS sets FROM sets GROUP BY exerciseId")
    fun exerciseCounts(): Flow<List<ExerciseCount>>

    @Query("SELECT * FROM sets WHERE epochDay >= :day ORDER BY epochDay, createdAt")
    fun setsSince(day: Long): Flow<List<WorkoutSet>>

    /**
     * Every set of every exercise trained or planned on [day]: the day's cards mark all-time bests
     * from it, and planned ones show their last session.
     */
    @Query(
        "SELECT * FROM sets WHERE exerciseId IN (SELECT DISTINCT exerciseId FROM sets WHERE epochDay = :day " +
            "UNION SELECT ri.exerciseId FROM routine_items ri JOIN workout_days wd ON wd.routineId = ri.routineId WHERE wd.epochDay = :day) " +
            "ORDER BY epochDay, createdAt",
    )
    fun historyOfExercisesOn(day: Long): Flow<List<WorkoutSet>>

    @Query("SELECT COUNT(*) FROM sets")
    fun setCount(): Flow<Int>

    @Query("SELECT * FROM sets WHERE epochDay = :day AND exerciseId = :exId")
    suspend fun setsForOnce(day: Long, exId: Long): List<WorkoutSet>

    @Insert
    suspend fun insertSet(s: WorkoutSet): Long

    @Insert
    suspend fun insertSets(list: List<WorkoutSet>)

    @Update
    suspend fun updateSet(s: WorkoutSet)

    @Delete
    suspend fun deleteSet(s: WorkoutSet)

    @Query("DELETE FROM sets WHERE epochDay = :day AND exerciseId = :exId")
    suspend fun deleteSetsFor(day: Long, exId: Long)

    @Query("DELETE FROM sets")
    suspend fun deleteAllSets()

    // ---- body weight
    @Query("SELECT * FROM body_weight ORDER BY epochDay")
    fun bodyWeights(): Flow<List<BodyWeight>>

    @Query("SELECT * FROM body_weight ORDER BY epochDay")
    suspend fun bodyWeightsOnce(): List<BodyWeight>

    /** REPLACE + unique index on epochDay = one entry per day, overwritten on re-save. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBody(b: BodyWeight)

    @Delete
    suspend fun deleteBody(b: BodyWeight)

    @Query("DELETE FROM body_weight")
    suspend fun deleteAllBody()

    // ---- supersets
    @Query("SELECT * FROM superset_links WHERE epochDay = :day")
    fun supersetLinks(day: Long): Flow<List<SupersetLink>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupersetLink(l: SupersetLink)

    @Query("DELETE FROM superset_links WHERE epochDay = :day AND exerciseId = :exId")
    suspend fun deleteSupersetLink(day: Long, exId: Long)

    @Query("DELETE FROM superset_links")
    suspend fun deleteAllSupersetLinks()

    // ---- workout names
    @Query("SELECT * FROM workout_days")
    fun workoutDays(): Flow<List<WorkoutDay>>

    @Query("SELECT * FROM workout_days")
    suspend fun workoutDaysOnce(): List<WorkoutDay>

    @Query("SELECT * FROM workout_days WHERE epochDay = :day")
    fun workoutDay(day: Long): Flow<WorkoutDay?>

    @Query("SELECT * FROM workout_days WHERE epochDay = :day")
    suspend fun workoutDayOnce(day: Long): WorkoutDay?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkoutDay(d: WorkoutDay)

    @Query("DELETE FROM workout_days WHERE epochDay = :day")
    suspend fun deleteWorkoutDay(day: Long)

    @Query("DELETE FROM workout_days")
    suspend fun deleteAllWorkoutDays()

    // ---- routines
    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    fun routines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE id = :id")
    fun routine(id: Long): Flow<Routine?>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun routineOnce(id: Long): Routine?

    @Insert
    suspend fun insertRoutine(r: Routine): Long

    @Update
    suspend fun updateRoutine(r: Routine)

    @Delete
    suspend fun deleteRoutine(r: Routine)

    @Query("SELECT * FROM routine_items ORDER BY routineId, position")
    fun allRoutineItems(): Flow<List<RoutineItem>>

    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    suspend fun routinesOnce(): List<Routine>

    @Query("SELECT * FROM routine_items ORDER BY routineId, position")
    suspend fun allRoutineItemsOnce(): List<RoutineItem>

    /** Each routine followed between [since] and the day before [day], with the last day it was. */
    @Query(
        "SELECT routineId, MAX(epochDay) AS lastDay FROM workout_days " +
            "WHERE routineId IS NOT NULL AND epochDay < :day AND epochDay >= :since GROUP BY routineId",
    )
    fun routineUse(day: Long, since: Long): Flow<List<RoutineUse>>

    @Query("SELECT * FROM routine_items WHERE routineId = :id ORDER BY position")
    fun routineItems(id: Long): Flow<List<RoutineItem>>

    @Query("SELECT * FROM routine_items WHERE routineId = :id ORDER BY position")
    suspend fun routineItemsOnce(id: Long): List<RoutineItem>

    /** The plan for [day]: the items of the routine started on it, if any. */
    @Query("SELECT ri.* FROM routine_items ri JOIN workout_days wd ON wd.routineId = ri.routineId WHERE wd.epochDay = :day ORDER BY ri.position")
    fun plannedOn(day: Long): Flow<List<RoutineItem>>

    @Insert
    suspend fun insertRoutineItem(i: RoutineItem): Long

    @Insert
    suspend fun insertRoutineItems(list: List<RoutineItem>)

    @Update
    suspend fun updateRoutineItems(list: List<RoutineItem>)

    @Delete
    suspend fun deleteRoutineItem(i: RoutineItem)
}
