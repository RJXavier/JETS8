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
import com.rjxavier.jets8.data.Routine
import com.rjxavier.jets8.data.RoutineItem
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.data.working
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

/**
 * One day's log: its sets grouped by exercise, the all-time-best set ids, its name, and the
 * routine it follows ([planned] is empty when none was started).
 */
class DayLog(
    val sets: List<WorkoutSet>,
    val grouped: List<Pair<Long, List<WorkoutSet>>>,
    val bestIds: Set<Long>,
    val name: String,
    val planned: List<RoutineItem>,
    /** Each exercise's previous session (working sets only), for the LAST TIME card. */
    val lastTime: Map<Long, List<WorkoutSet>> = emptyMap(),
    /** Exercises joined to the one before them as a superset. */
    val linked: Set<Long> = emptySet(),
) {
    /** Planned exercises with nothing logged yet. */
    val todo: List<RoutineItem> = planned.filter { p -> grouped.none { it.first == p.exerciseId } }

    /** Minutes from the first set saved to the last; null when there's no real span to show. */
    val minutes: Int? = sets.takeIf { it.size >= 2 }
        ?.let { ((it.maxOf { s -> s.createdAt } - it.minOf { s -> s.createdAt }) / 60_000).toInt() }
        // shortcut: imported or copied sets have made-up save times a millisecond apart, so
        // anything under 5 minutes or over 5 hours is treated as unknown.
        ?.takeIf { it in 5..300 }
}

class LogViewModel(private val repo: Repository) : ViewModel() {
    val library = Library(repo, this)

    /** Days with sets logged, for swiping between workouts and skipping rest days. */
    val trainedDays: Flow<List<Long>> = repo.trainedDays

    /** Everything a day's page shows. Collected per day, so pages can slide in and out together. */
    fun day(day: Long): Flow<DayLog> =
        combine(repo.setsOnDay(day), repo.historyOfExercisesOn(day), repo.workoutDay(day), library.exercises, repo.plannedOn(day)) { sets, history, name, ex, planned ->
            val byEx = history.working().groupBy { it.exerciseId }
            val best = byEx.mapNotNull { (id, s) -> ex[id]?.let { bestSetId(s, it.type) } }.toHashSet()
            val last = byEx.mapNotNull { (id, s) -> s.lastOrNull { it.epochDay < day }?.epochDay?.let { d -> id to s.filter { it.epochDay == d } } }.toMap()
            DayLog(sets, sets.groupBy { it.exerciseId }.toList(), best, name?.name.orEmpty(), planned, last)
        }.combine(repo.supersetLinks(day)) { log, links ->
            DayLog(log.sets, log.grouped, log.bestIds, log.name, log.planned, log.lastTime, links)
        }.flowOn(Dispatchers.Default)

    fun stopRoutine(day: Long) = viewModelScope.launch { repo.stopRoutine(day) }

    /** The routine that comes round next on [day], from the last 4 weeks' rotation. */
    fun nextRoutine(day: Long): Flow<Routine?> = repo.nextRoutine(day)

    fun startRoutine(day: Long, routineId: Long) = viewModelScope.launch { repo.startRoutine(day, routineId) }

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
    /** trained day -> its exercises, for days without a name */
    val exercises: Map<Long, List<String>> = emptyMap(),
    /** trained day -> weight lifted (working sets) */
    val volume: Map<Long, Double> = emptyMap(),
) {
    val trained: Set<Long> = days.keys
}

class CalendarViewModel(repo: Repository) : ViewModel() {
    val data: StateFlow<CalendarData?> = combine(repo.daySummaries, repo.workoutDays, repo.dayExerciseNames) { days, names, exNames ->
        CalendarData(days.associate { it.epochDay to (it.sets to it.exercises) }, names.filter { it.name.isNotBlank() }.associate { it.epochDay to it.name }, exNames, days.associate { it.epochDay to it.volumeKg })
    }.flowOn(Dispatchers.Default).state(this, null)
}

/** For the copy-a-workout dialog: trained days, names, and one day's sets to preview. */
class CopyViewModel(private val repo: Repository) : ViewModel() {
    val library = Library(repo, this)
    val days: StateFlow<Map<Long, Int>> = repo.daySummaries.map { l -> l.associate { it.epochDay to it.sets } }.state(this, emptyMap())
    val names: StateFlow<Map<Long, String>> = repo.workoutDays.map { l -> l.filter { it.name.isNotBlank() }.associate { it.epochDay to it.name } }.state(this, emptyMap())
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
    val data: StateFlow<StatsData?> = combine(repo.setsSince(today() - 90).map { it.working() }, repo.trainedDays) { recent, days ->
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

    fun setsFor(exerciseId: Long): Flow<List<WorkoutSet>> = repo.setsForExercise(exerciseId).map { it.working() }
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

class TrackViewModel(private val repo: Repository, private val exerciseId: Long, private val day: Long) : ViewModel() {
    val library = Library(repo, this)

    /** This exercise's target in the routine started on the day, if there is one. */
    val target: StateFlow<RoutineItem?> = repo.plannedOn(day).map { l -> l.firstOrNull { it.exerciseId == exerciseId } }.state(this, null)

    /**
     * The routine's next exercise with sets still to do: the first after this one, wrapping
     * round to earlier ones. Null without a routine or when everything else is done.
     */
    val next: StateFlow<RoutineItem?> = combine(repo.plannedOn(day), repo.setsOnDay(day)) { plan, sets ->
        val done = sets.groupingBy { it.exerciseId }.eachCount()
        val open = plan.filter { it.exerciseId != exerciseId && (done[it.exerciseId] ?: 0) < it.sets }
        val pos = plan.firstOrNull { it.exerciseId == exerciseId }?.position ?: -1
        open.firstOrNull { it.position > pos } ?: open.firstOrNull()
    }.state(this, null)

    /** (loaded, exercise): a deleted exercise loads as null and must not read as "still loading". */
    val exercise: StateFlow<Pair<Boolean, Exercise?>> = repo.exercise(exerciseId).map { true to it }.state(this, false to null)
    val sets: StateFlow<List<WorkoutSet>> = repo.setsForExercise(exerciseId).state(this, emptyList())

    /**
     * The exercise logged just before this one on the day (or the last one, if this hasn't been
     * logged yet), and whether this one is supersetted to it.
     */
    val previous: StateFlow<Pair<Long, Boolean>?> = combine(repo.setsOnDay(day), repo.supersetLinks(day)) { sets, links ->
        val order = sets.map { it.exerciseId }.distinct()
        val i = order.indexOf(exerciseId)
        val prev = if (i < 0) order.lastOrNull() else order.getOrNull(i - 1)
        prev?.let { it to (exerciseId in links) }
    }.state(this, null)

    fun setSuperset(on: Boolean) = viewModelScope.launch { repo.setSuperset(day, exerciseId, on) }

    /** True when the exercise after this one on the day is supersetted to it: no rest in between. */
    val supersetNext: StateFlow<Boolean> = combine(repo.setsOnDay(day), repo.supersetLinks(day)) { sets, links ->
        val order = sets.map { it.exerciseId }.distinct()
        val i = order.indexOf(exerciseId)
        i >= 0 && order.getOrNull(i + 1) in links
    }.state(this, false)
    val categories: StateFlow<List<Category>> = repo.categories.state(this, emptyList())
    val editor = ExerciseEditor(repo, this)

    /** Saves [s]; [offerUndo] gets a way to take the saved set back out. */
    fun add(s: WorkoutSet, offerUndo: (undo: () -> Unit) -> Unit = {}) = viewModelScope.launch {
        val id = repo.addSet(s)
        offerUndo { viewModelScope.launch { repo.deleteSet(s.copy(id = id)) } }
    }
    fun update(s: WorkoutSet) = viewModelScope.launch { repo.updateSet(s) }

    fun delete(s: WorkoutSet, offerUndo: (undo: () -> Unit) -> Unit) = viewModelScope.launch {
        repo.deleteSet(s)
        offerUndo { viewModelScope.launch { repo.restoreSets(listOf(s)) } }
    }
}

// ───────────────────────── ROUTINES

class RoutinesViewModel(private val repo: Repository, day: Long) : ViewModel() {
    val library = Library(repo, this)
    val routines: StateFlow<List<Routine>?> = repo.routines.state(this, null)
    val items: StateFlow<Map<Long, List<RoutineItem>>> = repo.routineItems.map { l -> l.groupBy { it.routineId } }.state(this, emptyMap())
    val daySets: StateFlow<Int> = repo.setsOnDay(day).map { it.size }.state(this, 0)

    fun create(name: String, done: (Long) -> Unit) = viewModelScope.launch { done(repo.createRoutine(name)) }
    fun createFromDay(day: Long, name: String, done: (Long) -> Unit) = viewModelScope.launch { done(repo.createRoutineFromDay(day, name)) }
    fun start(day: Long, id: Long, done: () -> Unit) = viewModelScope.launch { repo.startRoutine(day, id); done() }
}

class RoutineEditViewModel(private val repo: Repository, val routineId: Long) : ViewModel() {
    val library = Library(repo, this)
    val counts: StateFlow<Map<Long, Int>> = repo.exerciseCounts.state(this, emptyMap())
    /** (loaded, routine): null after loading means it was deleted. */
    val routine: StateFlow<Pair<Boolean, Routine?>> = repo.routine(routineId).map { true to it }.state(this, false to null)
    val items: StateFlow<List<RoutineItem>> = repo.routineItems(routineId).state(this, emptyList())

    fun rename(r: Routine, name: String) = viewModelScope.launch { repo.renameRoutine(r, name) }
    fun add(exerciseId: Long) = viewModelScope.launch { repo.addToRoutine(routineId, exerciseId) }
    fun update(i: RoutineItem) = viewModelScope.launch { repo.updateRoutineItem(i) }
    fun move(i: RoutineItem, delta: Int) = viewModelScope.launch { repo.moveRoutineItem(i, delta) }
    fun remove(i: RoutineItem) = viewModelScope.launch { repo.removeFromRoutine(i) }
    fun delete(r: Routine) = viewModelScope.launch { repo.deleteRoutine(r) }
}

// ───────────────────────── PICKER

class PickerViewModel(private val repo: Repository) : ViewModel() {
    val exercises: StateFlow<List<Exercise>> = repo.exercises.state(this, emptyList())
    val categories: StateFlow<List<Category>> = repo.categories.state(this, emptyList())
    val counts: StateFlow<Map<Long, Int>> = repo.exerciseCounts.state(this, emptyMap())
    /** Each exercise's trained days, newest first. */
    val days: StateFlow<Map<Long, List<Long>>> = repo.exerciseDays
        .map { l -> l.groupBy({ it.exerciseId }, { it.epochDay }).mapValues { e -> e.value.sortedDescending() } }
        .flowOn(Dispatchers.Default).state(this, emptyMap())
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
