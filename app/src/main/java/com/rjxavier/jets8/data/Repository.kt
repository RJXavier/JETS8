package com.rjxavier.jets8.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class Repository(private val db: AppDatabase) {

    private val dao: GymDao = db.dao()

    val categories: Flow<List<Category>> = dao.categories()
    val exercises: Flow<List<Exercise>> = dao.exercises()
    val trainedDays: Flow<List<Long>> = dao.trainedDays()
    val bodyWeights: Flow<List<BodyWeight>> = dao.bodyWeights()
    val workoutDays: Flow<List<WorkoutDay>> = dao.workoutDays()
    val daySummaries: Flow<List<DaySummary>> = dao.daySummaries()
    val exerciseCounts: Flow<Map<Long, Int>> = dao.exerciseCounts().map { list -> list.associate { it.exerciseId to it.sets } }
    val setCount: Flow<Int> = dao.setCount()

    private val csv = CsvIO(dao)

    fun exercise(id: Long): Flow<Exercise?> = dao.exercise(id)
    fun setsOnDay(day: Long): Flow<List<WorkoutSet>> = dao.setsOnDay(day)
    fun setsForExercise(id: Long): Flow<List<WorkoutSet>> = dao.setsForExercise(id)
    fun workoutDay(day: Long): Flow<WorkoutDay?> = dao.workoutDay(day)
    fun setsSince(day: Long): Flow<List<WorkoutSet>> = dao.setsSince(day)
    fun historyOfExercisesOn(day: Long): Flow<List<WorkoutSet>> = dao.historyOfExercisesOn(day)

    /** Names a day's workout; a blank name removes it. */
    suspend fun setWorkoutName(day: Long, name: String) {
        val n = name.trim()
        if (n.isEmpty()) dao.deleteWorkoutDay(day) else dao.upsertWorkoutDay(WorkoutDay(day, n))
    }

    suspend fun seedIfEmpty(): Unit = db.withTransaction {
        if (dao.categoryCount() > 0 || dao.exerciseCount() > 0) return@withTransaction
        for ((catName, list) in Seed.library) {
            val catId = dao.insertCategory(Category(name = catName))
            list.forEach { (name, type) -> dao.insertExercise(Exercise(name = name, categoryId = catId, type = type)) }
        }
    }

    /** Returns the new exercise id, or -1 if the name already exists / no category given. */
    suspend fun addExercise(name: String, categoryId: Long?, newCategory: String, type: ExerciseType): Long = db.withTransaction {
        if (name.isBlank() || dao.exerciseByName(name) != null) return@withTransaction -1L
        val catId = if (newCategory.isNotBlank()) {
            dao.categoryByName(newCategory)?.id ?: dao.insertCategory(Category(name = newCategory))
        } else categoryId ?: return@withTransaction -1L
        dao.insertExercise(Exercise(name = name, categoryId = catId, type = type))
    }

    suspend fun deleteExercise(e: Exercise) = dao.deleteExercise(e)

    /**
     * Renames, moves or retypes an exercise. A new category name creates that category.
     * Returns false if another exercise already has [name], or no category was given.
     */
    suspend fun updateExercise(e: Exercise, name: String, categoryId: Long?, newCategory: String, type: ExerciseType): Boolean = db.withTransaction {
        val clash = dao.exerciseByName(name)
        if (name.isBlank() || (clash != null && clash.id != e.id)) return@withTransaction false
        val catId = if (newCategory.isNotBlank()) {
            dao.categoryByName(newCategory)?.id ?: dao.insertCategory(Category(name = newCategory))
        } else categoryId ?: return@withTransaction false
        dao.updateExercise(e.copy(name = name, categoryId = catId, type = type))
        true
    }

    suspend fun addSet(s: WorkoutSet): Long = dao.insertSet(s.copy(id = 0, createdAt = System.currentTimeMillis()))
    suspend fun updateSet(s: WorkoutSet) = dao.updateSet(s)
    suspend fun deleteSet(s: WorkoutSet) = dao.deleteSet(s)
    /** Deletes one exercise's sets on [day] and returns them, so the delete can be undone. */
    suspend fun deleteSetsFor(day: Long, exerciseId: Long): List<WorkoutSet> = db.withTransaction {
        dao.setsForOnce(day, exerciseId).also { dao.deleteSetsFor(day, exerciseId) }
    }

    /** Puts deleted sets back exactly as they were (same ids, same order). */
    suspend fun restoreSets(sets: List<WorkoutSet>) = dao.insertSets(sets)

    /**
     * Copies every set from [fromDay] onto [toDay] (appended after anything already logged).
     * The workout name comes along too unless [toDay] already has one. Returns sets copied.
     */
    suspend fun copyWorkout(fromDay: Long, toDay: Long): Int = db.withTransaction {
        if (fromDay == toDay) return@withTransaction 0
        val sets = dao.setsOnDayOnce(fromDay)
        if (sets.isEmpty()) return@withTransaction 0
        val now = System.currentTimeMillis()
        dao.insertSets(sets.mapIndexed { i, s -> s.copy(id = 0, epochDay = toDay, note = "", createdAt = now + i) })
        val srcName = dao.workoutDayOnce(fromDay)?.name
        if (srcName != null && dao.workoutDayOnce(toDay) == null) dao.upsertWorkoutDay(WorkoutDay(toDay, srcName))
        sets.size
    }

    suspend fun saveBodyWeight(day: Long, kg: Double) = dao.insertBody(BodyWeight(epochDay = day, weightKg = kg))
    suspend fun deleteBodyWeight(b: BodyWeight) = dao.deleteBody(b)
    suspend fun restoreBodyWeight(b: BodyWeight) = dao.insertBody(b)

    suspend fun wipeLogs(): Unit = db.withTransaction {
        dao.deleteAllSets()
        dao.deleteAllBody()
        dao.deleteAllWorkoutDays()
    }

    suspend fun exportWorkouts(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportWorkouts(ctx, uri) }
    suspend fun exportBody(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportBody(ctx, uri) }
    suspend fun importCsv(ctx: Context, uri: Uri): String {
        val text = withContext(Dispatchers.IO) {
            ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } ?: error("Cannot read file")
        // All-or-nothing: a bad row halfway through rolls back the categories, exercises and sets added before it.
        return db.withTransaction { csv.import(text) }
    }
}
