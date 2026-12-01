package com.rjxavier.jets8.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rjxavier.jets8.Jets8App
import com.rjxavier.jets8.data.BodyWeight
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.Repository
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.bestSetId
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.domain.weekStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Builds a screen's ViewModel from the app's repository, scoped to the current nav entry. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (Jets8App) -> VM): VM {
    val app = LocalContext.current.applicationContext as Jets8App
    return viewModel(factory = viewModelFactory { initializer { create(app) } })
}

private val Eager = SharingStarted.WhileSubscribed(5_000)

private fun <T> Flow<T>.state(vm: ViewModel, initial: T): StateFlow<T> = stateIn(vm.viewModelScope, Eager, initial)

// ───────────────────────── shared lookups

/** Exercises and categories by id, used by most screens. */
class Library(repo: Repository, vm: ViewModel) {
    val exercises: StateFlow<Map<Long, Exercise>> = repo.exercises.map { l -> l.associateBy { it.id } }.state(vm, emptyMap())
    val categories: StateFlow<List<Category>> = repo.categories.state(vm, emptyList())
}

/** Creating, editing and deleting exercises, shared by the picker and the exercise screen. */
class ExerciseEditor(private val repo: Repository, private val vm: ViewModel) {
    /** [done] gets the new id, or -1 if the name is taken. */
    fun create(name: String, categoryId: Long?, newCategory: String, type: ExerciseType, done: (Long) -> Unit) =
        vm.viewModelScope.launch { done(repo.addExercise(name, categoryId, newCategory, type)) }

    /** [done] gets false if another exercise already has the name. */
    fun update(e: Exercise, name: String, categoryId: Long?, newCategory: String, type: ExerciseType, done: (Boolean) -> Unit) =
        vm.viewModelScope.launch { done(repo.updateExercise(e, name, categoryId, newCategory, type)) }

    fun delete(e: Exercise) = vm.viewModelScope.launch { repo.deleteExercise(e) }
}

// ───────────────────────── LOG

/** One day's log: its sets grouped by exercise, the all-time-best set ids, and its name. */
class DayLog(
    val sets: List<WorkoutSet>,
    val grouped: List<Pair<Long, List<WorkoutSet>>>,
    val bestIds: Set<Long>,
    val name: String,
)

class LogViewModel(private val repo: Repository) : ViewModel() {
    val library = Library(repo, this)

    /** Everything a day's page shows. Collected per day, so pages can slide in and out together. */
    fun day(day: Long): Flow<DayLog> =
        combine(repo.setsOnDay(day), repo.historyOfExercisesOn(day), repo.workoutDay(day), library.exercises) { sets, history, name, ex ->
            val best = history.groupBy { it.exerciseId }.mapNotNull { (id, s) -> ex[id]?.let { bestSetId(s, it.type) } }.toHashSet()
            DayLog(sets, sets.groupBy { it.exerciseId }.toList(), best, name?.name.orEmpty())
        }.flowOn(Dispatchers.Default)

    fun setsOn(day: Long): Flow<Int> = repo.setsOnDay(day).map { it.size }

    fun rename(day: Long, name: String) = viewModelScope.launch { repo.setWorkoutName(day, name) }

    fun copy(from: Long, to: Long, done: (Int) -> Unit) = viewModelScope.launch { done(repo.copyWorkout(from, to)) }

    /** Removes an exercise from a day and hands back an undo. */
    fun clearExercise(day: Long, exerciseId: Long, offerUndo: (undo: () -> Unit) -> Unit) = viewModelScope.launch {
        val removed = repo.deleteSetsFor(day, exerciseId)
        if (removed.isNotEmpty()) offerUndo { viewModelScope.launch { repo.restoreSets(removed) } }
    }
}

// ───────────────────────── CALENDAR

class CalendarData(
    /** trained day -> (sets, exercises) */
    val days: Map<Long, Pair<Int, Int>>,
    val names: Map<Long, String>,
) {
    val trained: Set<Long> = days.keys
}

class CalendarViewModel(repo: Repository) : ViewModel() {
    val data: StateFlow<CalendarData?> = combine(repo.daySummaries, repo.workoutDays) { days, names ->
        CalendarData(days.associate { it.epochDay to (it.sets to it.exercises) }, names.associate { it.epochDay to it.name })
    }.flowOn(Dispatchers.Default).state(this, null)
}

/** For the copy-a-workout dialog: trained days, names, and one day's sets to preview. */
class CopyViewModel(private val repo: Repository) : ViewModel() {
    val library = Library(repo, this)
    val days: StateFlow<Map<Long, Int>> = repo.daySummaries.map { l -> l.associate { it.epochDay to it.sets } }.state(this, emptyMap())
    val names: StateFlow<Map<Long, String>> = repo.workoutDays.map { l -> l.associate { it.epochDay to it.name } }.state(this, emptyMap())
    fun setsOn(day: Long): Flow<List<WorkoutSet>> = repo.setsOnDay(day)
}

// ───────────────────────── STATS

/** The numbers behind the Stats overview, weekly chart and split, from the last 90 days. */
class StatsData(
    val recent: List<WorkoutSet>,
    val trainedDays: Set<Long>,
    val streak: Int,
    val bestStreak: Int,
    val byWeek: Map<Long, List<WorkoutSet>>,
)

class StatsViewModel(private val repo: Repository) : ViewModel() {
    val library = Library(repo, this)
    val counts: StateFlow<Map<Long, Int>> = repo.exerciseCounts.state(this, emptyMap())

    /** Null until loaded; an empty [StatsData.trainedDays] means nothing has been logged yet. */
    val data: StateFlow<StatsData?> = combine(repo.setsSince(today() - 90), repo.trainedDays) { recent, days ->
        val t = today()
        val weeks = days.map { weekStart(it) }.toHashSet()
        var w = weekStart(t)
        if (w !in weeks) w -= 7
        var streak = 0
        while (w in weeks) { streak++; w -= 7 }
        var best = 0
        var run = 0
        var prev: Long? = null
        for (wk in weeks.sorted()) {
            run = if (prev != null && wk - prev == 7L) run + 1 else 1
            best = maxOf(best, run)
            prev = wk
        }
        StatsData(recent, days.toHashSet(), streak, best, recent.groupBy { weekStart(it.epochDay) })
    }.flowOn(Dispatchers.Default).state(this, null)

    fun setsFor(exerciseId: Long): Flow<List<WorkoutSet>> = repo.setsForExercise(exerciseId)
}

// ───────────────────────── BODY

class BodyViewModel(private val repo: Repository) : ViewModel() {
    /** Null until loaded, so the screen doesn't flash its empty state. */
    val entries: StateFlow<List<BodyWeight>?> = repo.bodyWeights.state(this, null)

    fun save(day: Long, kg: Double) = viewModelScope.launch { repo.saveBodyWeight(day, kg) }

    fun delete(b: BodyWeight, offerUndo: (undo: () -> Unit) -> Unit) = viewModelScope.launch {
        repo.deleteBodyWeight(b)
        offerUndo { viewModelScope.launch { repo.restoreBodyWeight(b) } }
    }
}

// ───────────────────────── TRACK

class TrackViewModel(private val repo: Repository, exerciseId: Long) : ViewModel() {
    /** (loaded, exercise): a deleted exercise loads as null and must not read as "still loading". */
    val exercise: StateFlow<Pair<Boolean, Exercise?>> = repo.exercise(exerciseId).map { true to it }.state(this, false to null)
    val sets: StateFlow<List<WorkoutSet>> = repo.setsForExercise(exerciseId).state(this, emptyList())
    val categories: StateFlow<List<Category>> = repo.categories.state(this, emptyList())
    val editor = ExerciseEditor(repo, this)

    fun add(s: WorkoutSet) = viewModelScope.launch { repo.addSet(s) }
    fun update(s: WorkoutSet) = viewModelScope.launch { repo.updateSet(s) }

    fun delete(s: WorkoutSet, offerUndo: (undo: () -> Unit) -> Unit) = viewModelScope.launch {
        repo.deleteSet(s)
        offerUndo { viewModelScope.launch { repo.restoreSets(listOf(s)) } }
    }
}

// ───────────────────────── PICKER

class PickerViewModel(private val repo: Repository) : ViewModel() {
    val exercises: StateFlow<List<Exercise>> = repo.exercises.state(this, emptyList())
    val categories: StateFlow<List<Category>> = repo.categories.state(this, emptyList())
    val counts: StateFlow<Map<Long, Int>> = repo.exerciseCounts.state(this, emptyMap())
    val editor = ExerciseEditor(repo, this)
}

// ───────────────────────── SETTINGS

class SettingsViewModel(repo: Repository) : ViewModel() {
    val setCount: StateFlow<Int> = repo.setCount.state(this, 0)
    val exerciseCount: StateFlow<Int> = repo.exercises.map { it.size }.state(this, 0)
    val bodyCount: StateFlow<Int> = repo.bodyWeights.map { it.size }.state(this, 0)

    /**
     * Runs an export, import or wipe in the ViewModel's scope, so leaving the screen halfway
     * through doesn't cancel it, then reports [ok] or [failed] through [toast].
     */
    fun <R> run(work: suspend () -> R, ok: (R) -> String, failed: String, toast: (String) -> Unit) = viewModelScope.launch {
        runCatching { withContext(NonCancellable) { work() } }
            .onSuccess { toast(ok(it)) }
            .onFailure { toast("$failed: ${it.message}") }
    }
}
