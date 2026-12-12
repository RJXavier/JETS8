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
    val dayExerciseNames: Flow<Map<Long, List<String>>> = dao.dayExerciseNames().map { l -> l.groupBy({ it.epochDay }, { it.name }) }
    val daySummaries: Flow<List<DaySummary>> = dao.daySummaries()
    val exerciseCounts: Flow<Map<Long, Int>> = dao.exerciseCounts().map { list -> list.associate { it.exerciseId to it.sets } }
    val exerciseDays: Flow<List<ExerciseDay>> = dao.exerciseDays()
    val setCount: Flow<Int> = dao.setCount()
    val allSets: Flow<List<WorkoutSet>> = dao.allSets()
    val routines: Flow<List<Routine>> = dao.routines()
    val routineItems: Flow<List<RoutineItem>> = dao.allRoutineItems()

    private val csv = CsvIO(dao)

    fun exercise(id: Long): Flow<Exercise?> = dao.exercise(id)
    fun setsOnDay(day: Long): Flow<List<WorkoutSet>> = dao.setsOnDay(day)
    fun setsForExercise(id: Long): Flow<List<WorkoutSet>> = dao.setsForExercise(id)
    fun workoutDay(day: Long): Flow<WorkoutDay?> = dao.workoutDay(day)
    /** Exercises on [day] joined to the one before them as a superset. */
    fun supersetLinks(day: Long): Flow<Set<Long>> = dao.supersetLinks(day).map { l -> l.mapTo(HashSet()) { it.exerciseId } }
    suspend fun setSuperset(day: Long, exerciseId: Long, on: Boolean) =
        if (on) dao.insertSupersetLink(SupersetLink(day, exerciseId)) else dao.deleteSupersetLink(day, exerciseId)
    fun setsSince(day: Long): Flow<List<WorkoutSet>> = dao.setsSince(day)
    fun historyOfExercisesOn(day: Long): Flow<List<WorkoutSet>> = dao.historyOfExercisesOn(day)
    fun plannedOn(day: Long): Flow<List<RoutineItem>> = dao.plannedOn(day)
    fun routine(id: Long): Flow<Routine?> = dao.routine(id)
    fun routineItems(id: Long): Flow<List<RoutineItem>> = dao.routineItems(id)

    /**
     * The routine to do next on [day]: of those followed in the 4 weeks before it, the one done
     * longest ago, so Push, Pull, Legs comes round in order. Null when none were followed.
     */
    fun nextRoutine(day: Long): Flow<Routine?> =
        kotlinx.coroutines.flow.combine(dao.routineUse(day, day - 28), dao.routines()) { use, all ->
            val byId = all.associateBy { it.id }
            use.filter { it.routineId in byId }.minByOrNull { it.lastDay }?.let { byId[it.routineId] }
        }

    /** Names a day's workout; a blank name removes it (but keeps a started routine). */
    suspend fun setWorkoutName(day: Long, name: String): Unit = db.withTransaction {
        val n = name.trim()
        val routineId = dao.workoutDayOnce(day)?.routineId
        when {
            n.isNotEmpty() -> dao.upsertWorkoutDay(WorkoutDay(day, n, routineId))
            routineId != null -> dao.upsertWorkoutDay(WorkoutDay(day, "", routineId))
            else -> dao.deleteWorkoutDay(day)
        }
    }

    // ---- routines

    suspend fun createRoutine(name: String): Long = dao.insertRoutine(Routine(name = name.trim().ifEmpty { "New routine" }))

    /** Saves [day]'s logged exercises, in order, as a new routine with matching sets and reps. */
    suspend fun createRoutineFromDay(day: Long, name: String): Long = db.withTransaction {
        val id = dao.insertRoutine(Routine(name = name.trim().ifEmpty { "New routine" }))
        val grouped = dao.setsOnDayOnce(day).groupBy { it.exerciseId }
        dao.insertRoutineItems(
            grouped.entries.mapIndexed { i, (exId, sets) ->
                // Target reps: what most sets hit, so one failed last set doesn't lower it.
                val reps = sets.map { it.reps }.filter { it > 0 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 0
                RoutineItem(routineId = id, exerciseId = exId, position = i, sets = sets.size, reps = reps)
            },
        )
        id
    }

    suspend fun renameRoutine(r: Routine, name: String) = dao.updateRoutine(r.copy(name = name.trim().ifEmpty { r.name }))
    suspend fun deleteRoutine(r: Routine) = dao.deleteRoutine(r)

    /** Adds an exercise at the end of a routine. One that's already in it isn't added twice. */
    suspend fun addToRoutine(routineId: Long, exerciseId: Long): Unit = db.withTransaction {
        val items = dao.routineItemsOnce(routineId)
        if (items.any { it.exerciseId == exerciseId }) return@withTransaction
        dao.insertRoutineItem(RoutineItem(routineId = routineId, exerciseId = exerciseId, position = (items.maxOfOrNull { it.position } ?: -1) + 1))
    }

    suspend fun updateRoutineItem(i: RoutineItem) = dao.updateRoutineItems(listOf(i))
    suspend fun removeFromRoutine(i: RoutineItem) = dao.deleteRoutineItem(i)

    /** Moves an item one place up ([delta] = -1) or down (+1). */
    suspend fun moveRoutineItem(item: RoutineItem, delta: Int): Unit = db.withTransaction {
        val list = dao.routineItemsOnce(item.routineId).toMutableList()
        val from = list.indexOfFirst { it.id == item.id }
        val to = from + delta
        if (from < 0 || to !in list.indices) return@withTransaction
        list.add(to, list.removeAt(from))
        dao.updateRoutineItems(list.mapIndexed { i, it -> it.copy(position = i) })
    }

    /** Follows [routineId] on [day]. The day takes the routine's name unless it already has one. */
    suspend fun startRoutine(day: Long, routineId: Long): Unit = db.withTransaction {
        val r = dao.routineOnce(routineId) ?: return@withTransaction
        val cur = dao.workoutDayOnce(day)
        dao.upsertWorkoutDay(WorkoutDay(day, cur?.name?.takeIf { it.isNotBlank() } ?: r.name, routineId))
    }

    suspend fun stopRoutine(day: Long): Unit = db.withTransaction {
        val cur = dao.workoutDayOnce(day) ?: return@withTransaction
        if (cur.name.isBlank()) dao.deleteWorkoutDay(day) else dao.upsertWorkoutDay(cur.copy(routineId = null))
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
        val srcName = dao.workoutDayOnce(fromDay)?.name?.takeIf { it.isNotBlank() }
        val target = dao.workoutDayOnce(toDay)
        if (srcName != null && target?.name.isNullOrBlank()) dao.upsertWorkoutDay(WorkoutDay(toDay, srcName, target?.routineId))
        sets.size
    }

    suspend fun saveBodyWeight(day: Long, kg: Double) = dao.insertBody(BodyWeight(epochDay = day, weightKg = kg))
    suspend fun deleteBodyWeight(b: BodyWeight) = dao.deleteBody(b)
    suspend fun restoreBodyWeight(b: BodyWeight) = dao.insertBody(b)

    suspend fun wipeLogs(): Unit = db.withTransaction {
        dao.deleteAllSets()
        dao.deleteAllBody()
        dao.deleteAllWorkoutDays()
        dao.deleteAllSupersetLinks()
    }

    suspend fun exportWorkouts(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportWorkouts(ctx, uri) }
    suspend fun exportBody(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportBody(ctx, uri) }
    suspend fun exportRoutines(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) { csv.exportRoutines(ctx, uri) }
    /** Reads a CSV the user picked, refusing anything over [Csv.MAX_FILE_CHARS] rather than filling memory. */
    suspend fun readCsv(ctx: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { r ->
            val out = StringBuilder()
            val buf = CharArray(64 * 1024)
            while (true) {
                val k = r.read(buf)
                if (k < 0) break
                out.append(buf, 0, k)
                if (out.length > Csv.MAX_FILE_CHARS) error("File too large")
            }
            out.toString()
        } ?: error("Cannot read file")
    }

    /** All-or-nothing: a bad row halfway through rolls back the categories, exercises and sets added before it. */
    suspend fun importCsv(text: String): String = db.withTransaction { csv.import(text) }
}
