package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.RoutineItem
import com.rjxavier.jets8.domain.dayLabel
import com.rjxavier.jets8.domain.isTimed
import com.rjxavier.jets8.domain.shortDay
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.RoutineEditViewModel
import com.rjxavier.jets8.ui.state.RoutinesViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor

/** "3 × 8", or "3 × 8–12" for a range; "3 sets" when reps don't apply. */
fun targetText(i: RoutineItem, type: ExerciseType?): String = when {
    type == null || type.isTimed || i.reps <= 0 -> "${i.sets} ${if (i.sets == 1) "set" else "sets"}"
    i.topReps > i.reps -> "${i.sets} × ${i.reps}–${i.topReps}"
    else -> "${i.sets} × ${i.reps}"
}

/** Saved routines: start one on [day], make a new one, or save [day]'s workout as one. */
@Composable
fun RoutinesScreen(day: Long, onBack: () -> Unit, onStarted: () -> Unit, onEdit: (Long) -> Unit) {
    val vm = appViewModel { RoutinesViewModel(it.repo, day) }
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val loaded by vm.routines.collectAsState()
    val items by vm.items.collectAsState()
    val exMap by vm.library.exercises.collectAsState()
    val daySets by vm.daySets.collectAsState()
    var naming by remember { mutableStateOf<Boolean?>(null) } // true = from this day, false = empty

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            "ROUTINES", "START ON ${dayLabel(day)}", onBack,
            // With no routines yet, the empty card's button is the one way in.
            actions = { if (!loaded.isNullOrEmpty()) NewKey({ naming = false }, "New routine") },
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
            verticalArrangement = Arrangement.spacedBy(Page.Gap),
        ) {
            val list = loaded
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    // Empty state: a dashed "idea" card with a sticker, then the one action.
                    PunkCard(dim = true) {
                        Sticker("NO ROUTINES YET", Punk.Yellow)
                        Spacer(Modifier.height(10.dp))
                        Text("Save your usual workouts with target sets and reps. Start one and the log shows what's left, NEXT suggests your weights from last time, and the next exercise is one tap away.", style = T.label)
                        Spacer(Modifier.height(12.dp))
                        PunkButton("+ NEW ROUTINE", { naming = false }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            list?.forEach { r ->
                item(key = r.id) {
                    val its = items[r.id].orEmpty()
                    PunkCard(Modifier.animateItem(), title = r.name, trailing = {
                        EditKey({ onEdit(r.id) }, "Edit ${r.name}")
                    }) {
                        if (its.isEmpty()) EmptyLine("No exercises yet. Tap the pencil to add some.")
                        its.forEachIndexed { i, it ->
                            if (i > 0) Hairline()
                            val ex = exMap[it.exerciseId]
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                CategoryBar(catColor(ex?.categoryId ?: 0), 16.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(ex?.name ?: "…", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(targetText(it, ex?.type), style = T.tiny.copy(color = Punk.Muted))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PunkButton("▶ START · ${its.sumOf { it.sets }} SETS", {
                            vm.start(day, r.id) {
                                haptics.confirm()
                                ctx.toast("${r.name.uppercase()} LOADED")
                                onStarted()
                            }
                        }, Modifier.fillMaxWidth(), enabled = its.isNotEmpty())
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            val few = !list.isNullOrEmpty() && list.size < 3
            if (few) {
                // With only a routine or two, the rest of the screen says how to make more.
                item(key = "idea") {
                    PunkCard(Modifier.animateItem(), dim = true) {
                        Sticker("SAVE A DAY, START IT IN ONE TAP", Punk.Yellow)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (daySets > 0) "Turn ${shortDay(day)}'s workout into a routine, then start it on any day."
                            else "Log a workout, come back here and save it as a routine. Or make one from scratch with + NEW.",
                            style = T.label,
                        )
                        if (daySets > 0) {
                            Spacer(Modifier.height(10.dp))
                            PunkButton("⧉ SAVE ${shortDay(day)} AS A ROUTINE", { naming = true }, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            if (daySets > 0 && !few) {
                item(key = "fromDay") {
                    PunkButton("⧉ SAVE ${shortDay(day)} AS A ROUTINE", { naming = true }, Modifier.fillMaxWidth().animateItem(), BtnStyle.SECONDARY)
                }
            }
        }
    }

    naming?.let { fromDay ->
        RoutineNameDialog(
            title = if (fromDay) "SAVE AS ROUTINE" else "NEW ROUTINE",
            initial = "",
            onDismiss = { naming = null },
            onSave = { name ->
                naming = null
                if (fromDay) vm.createFromDay(day, name) { onEdit(it) } else vm.create(name) { onEdit(it) }
            },
        )
    }
}

@Composable
private fun RoutineNameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    PunkDialog(title, onDismiss) {
        FieldLabel("NAME")
        PunkField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), placeholder = "Push A")
        Spacer(Modifier.height(18.dp))
        Row {
            PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton("SAVE", { onSave(name) }, Modifier.weight(1f), enabled = name.isNotBlank())
        }
    }
}

/** Edit one routine: rename it, add, reorder and remove exercises, and set targets. */
@Composable
fun RoutineEditScreen(routineId: Long, onBack: () -> Unit) {
    val vm = appViewModel { RoutineEditViewModel(it.repo, routineId) }
    val haptics = rememberHaptics()
    val state by vm.routine.collectAsState()
    val items by vm.items.collectAsState()
    val exMap by vm.library.exercises.collectAsState()
    val counts by vm.counts.collectAsState()
    var renaming by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val (loaded, routine) = state

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            routine?.name ?: if (loaded) "ROUTINE NOT FOUND" else "LOADING…",
            "${items.size} EXERCISES", onBack,
            actions = { if (routine != null) EditKey({ renaming = true }, "Rename routine") },
        )
        if (routine == null) {
            if (loaded) EmptyState("NOT FOUND", "This routine was deleted.")
            return@Column
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
            verticalArrangement = Arrangement.spacedBy(Page.Gap),
        ) {
            itemsIndexed(items, key = { _, it -> it.id }) { i, item ->
                val ex = exMap[item.exerciseId]
                val showReps = ex != null && !ex.type.isTimed
                PunkCard(Modifier.animateItem(), title = ex?.name ?: "…", dot = ex?.let { catColor(it.categoryId) }, trailing = {
                    TextAction("↑", { if (i > 0) vm.move(item, -1) }, style = T.head, color = if (i > 0) Punk.Ink else Punk.Quiet, description = "Move up")
                    TextAction("↓", { if (i < items.lastIndex) vm.move(item, 1) }, style = T.head, color = if (i < items.lastIndex) Punk.Ink else Punk.Quiet, description = "Move down")
                    TextAction("✕", { haptics.heavy(); vm.remove(item) }, style = T.chip, description = "Remove from routine")
                }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        TargetStepper("SETS", item.sets, 1..20, Modifier.weight(1f)) { vm.update(item.copy(sets = it)) }
                        if (showReps) {
                            TargetStepper("REPS", item.reps, 1..100, Modifier.weight(1f)) { vm.update(item.copy(reps = it)) }
                        }
                    }
                    if (showReps) {
                        // Top of the range; empty means off and the target is exact.
                        TargetStepper(
                            "TOP OF REP RANGE", item.maxReps.takeIf { it > item.reps } ?: 0, (item.reps + 1)..100,
                            Modifier.fillMaxWidth().padding(bottom = 4.dp), allowOff = true,
                        ) { vm.update(item.copy(maxReps = it)) }
                    }
                }
            }
            item(key = "add") {
                PunkButton("+ ADD EXERCISE", { adding = true }, Modifier.fillMaxWidth().animateItem())
            }
            item(key = "delete") {
                Column(Modifier.animateItem()) {
                    Spacer(Modifier.height(12.dp))
                    PunkButton("DELETE ROUTINE", { deleting = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)
                    Hint("deleting a routine keeps every set you logged with it", Modifier.padding(top = 6.dp))
                }
            }
        }
    }

    if (renaming && routine != null) {
        RoutineNameDialog("RENAME ROUTINE", routine.name, { renaming = false }) { vm.rename(routine, it); renaming = false }
    }
    if (adding) {
        // Exercises already in the routine aren't offered again.
        val all = remember(exMap, counts, items) {
            val inIt = items.mapTo(HashSet()) { it.exerciseId }
            exMap.values.filter { it.id !in inIt }.sortedWith(compareByDescending<Exercise> { counts[it.id] ?: 0 }.thenBy { it.name })
        }
        ExerciseSelectDialog(all, counts, onDismiss = { adding = false }) { id -> vm.add(id); adding = false }
    }
    if (deleting && routine != null) {
        ConfirmDialog(
            title = "DELETE ROUTINE",
            message = "Delete \"${routine.name}\"? Your logged sets stay.",
            confirmText = "DELETE",
            onConfirm = { deleting = false; vm.delete(routine); onBack() },
            onDismiss = { deleting = false },
        )
    }
}

/**
 * A stepper for a routine target. Typing is kept on screen while it's being edited and only a
 * number inside [range] is saved, so clearing the box to type a new value works. With
 * [allowOff], an empty box (or stepping below the range) saves 0, meaning "off".
 */
@Composable
private fun TargetStepper(
    label: String,
    value: Int,
    range: IntRange,
    modifier: Modifier,
    allowOff: Boolean = false,
    onCommit: (Int) -> Unit,
) {
    fun shown(v: Int) = if (allowOff && v == 0) "" else v.toString()
    var text by remember { mutableStateOf(shown(value)) }
    // Follow saved changes (from − and +, or another screen) unless they match what's typed.
    LaunchedEffect(value) { if ((text.toIntOrNull() ?: 0) != value) text = shown(value) }
    Stepper(
        label, text,
        { v ->
            text = v.filter(Char::isDigit).take(3)
            val n = text.toIntOrNull()
            when {
                n == null && allowOff -> onCommit(0)
                n != null && n in range -> onCommit(n)
            }
        },
        onMinus = {
            val n = value - 1
            onCommit(if (n in range) n else if (allowOff) 0 else range.first)
        },
        onPlus = {
            // At 100 reps there's no room above for a range; the box stays off.
            if (!range.isEmpty()) {
                val n = if (allowOff && value == 0) range.first + 1 else value + 1
                onCommit(n.coerceIn(range))
            }
        },
        modifier = modifier, keyboardType = KeyboardType.Number, placeholder = if (allowOff) "off" else "0",
    )
}
