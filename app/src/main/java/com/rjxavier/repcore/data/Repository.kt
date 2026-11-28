package com.rjxavier.repcore.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class Repository(private val dao: GymDao) {

    val categories: Flow<List<Category>> = dao.categories()
    val exercises: Flow<List<Exercise>> = dao.exercises()
    val allSets: Flow<List<WorkoutSet>> = dao.allSets()
    val trainedDays: Flow<List<Long>> = dao.trainedDays()
    val bodyWeights: Flow<List<BodyWeight>> = dao.bodyWeights()

    private val csv = CsvIO(dao)

    fun exercise(id: Long): Flow<Exercise?> = dao.exercise(id)
    fun setsOnDay(day: Long): Flow<List<WorkoutSet>> = dao.setsOnDay(day)
    fun setsForExercise(id: Long): Flow<List<WorkoutSet>> = dao.setsForExercise(id)

    suspend fun seedIfEmpty() {
        if (dao.categoryCount() > 0 || dao.exerciseCount() > 0) return
        for ((catName, list) in Seed.library) {
            val catId = dao.insertCategory(Category(name = catName))
            list.forEach { (name, type) -> dao.insertExercise(Exercise(name = name, categoryId = catId, type = type)) }
        }
    }

    /** Returns the new exercise id, or -1 if the name already exists / no category given. */
    suspend fun addExercise(name: String, categoryId: Long?, newCategory: String, type: ExerciseType): Long {
        if (name.isBlank() || dao.exerciseByName(name) != null) return -1
        val catId = if (newCategory.isNotBlank()) {
            dao.categoryByName(newCategory)?.id ?: dao.insertCategory(Category(name = newCategory))
        } else categoryId ?: return -1
        return dao.insertExercise(Exercise(name = name, categoryId = catId, type = type))
    }

    suspend fun deleteExercise(e: Exercise) = dao.deleteExercise(e)

    suspend fun addSet(s: WorkoutSet): Long = dao.insertSet(s.copy(id = 0, createdAt = System.currentTimeMillis()))
    suspend fun updateSet(s: WorkoutSet) = dao.updateSet(s)
    suspend fun deleteSet(s: WorkoutSet) = dao.deleteSet(s)
    suspend fun deleteSetsFor(day: Long, exerciseId: Long) = dao.deleteSetsFor(day, exerciseId)

    /** Copies every set from the most recent earlier workout onto [day]. Returns sets copied. */
    suspend fun copyPreviousWorkout(day: Long): Int {
        val prev = dao.previousTrainedDay(day) ?: return 0
        val sets = dao.setsOnDayOnce(prev)
        val now = System.currentTimeMillis()
        dao.insertSets(sets.mapIndexed { i, s -> s.copy(id = 0, epochDay = day, note = "", createdAt = now + i) })
        return sets.size
    }

    suspend fun saveBodyWeight(day: Long, kg: Double) = dao.insertBody(BodyWeight(epochDay = day, weightKg = kg))
    suspend fun deleteBodyWeight(b: BodyWeight) = dao.deleteBody(b)

    suspend fun wipeLogs() {
        dao.deleteAllSets()
        dao.deleteAllBody()
    }

    suspend fun exportWorkouts(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportWorkouts(ctx, uri) }
    suspend fun exportBody(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportBody(ctx, uri) }
    suspend fun importCsv(ctx: Context, uri: Uri): String = withContext(Dispatchers.IO) { csv.import(ctx, uri) }
}
