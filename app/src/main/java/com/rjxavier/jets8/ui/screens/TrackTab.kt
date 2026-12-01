package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.timer.RestTimer
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.TrackViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage

/** Logging sets: steppers for the exercise's type, today's session, and the previous one to copy from. */
@Composable
fun TrackTab(ex: Exercise, day: Long, allSets: List<WorkoutSet>, vm: TrackViewModel) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val u = LocalUnits.current
    val undo = LocalUndo.current
    val haptics = rememberHaptics()
    val step by app.prefs.weightStep.collectAsState()
    val restSec by app.prefs.restSeconds.collectAsState()
    val autoRest by app.prefs.autoRest.collectAsState()

    val todays = remember(allSets, day) { allSets.filter { it.epochDay == day } }
    val bestId = remember(allSets) { bestSetId(allSets, ex.type) }
    val prevSets = remember(allSets, day) {
        val d = allSets.lastOrNull { it.epochDay < day }?.epochDay
        if (d == null) emptyList() else allSets.filter { it.epochDay == d }
    }

    var weight by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    var dist by rememberSaveable { mutableStateOf("") }
    var mins by rememberSaveable { mutableStateOf("") }
    var secs by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var showNote by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableLongStateOf(-1L) }
    var primed by rememberSaveable { mutableStateOf(false) }
    // Typed numbers are in the unit shown; if the unit changes in Settings, convert them so a
    // save doesn't read 80 kg as 80 lb.
    var inputImperial by rememberSaveable { mutableStateOf(u.imperial) }
    LaunchedEffect(u.imperial) {
        if (inputImperial != u.imperial) {
            val old = Units(inputImperial)
            weight.toDoubleOrNull()?.let { weight = u.w(old.toKg(it)).clean() }
            dist.toDoubleOrNull()?.let { dist = u.d(old.toKm(it)).clean() }
            inputImperial = u.imperial
        }
    }

    fun fill(s: WorkoutSet) {
        weight = if (s.weightKg > 0) u.w(s.weightKg).clean() else ""
        reps = if (s.reps > 0) s.reps.toString() else ""
        dist = if (s.distanceKm > 0) u.d(s.distanceKm).clean() else ""
        mins = if (s.durationSec > 0) (s.durationSec / 60).toString() else ""
        secs = if (s.durationSec > 0) (s.durationSec % 60).toString() else ""
    }

    // Pre-fill inputs with the most recent set once data arrives.
    LaunchedEffect(allSets) {
        if (!primed && allSets.isNotEmpty()) {
            fill(todays.lastOrNull() ?: allSets.last())
            primed = true
        }
    }

    fun build(base: WorkoutSet?): WorkoutSet? {
        val w = weight.toDoubleOrNull() ?: 0.0
        val r = reps.toIntOrNull() ?: 0
        val d = dist.toDoubleOrNull() ?: 0.0
        val dur = (mins.toIntOrNull() ?: 0) * 60 + (secs.toIntOrNull() ?: 0)
        val valid = when (ex.type) {
            ExerciseType.WEIGHT_REPS, ExerciseType.REPS -> r > 0
            ExerciseType.DISTANCE_TIME -> d > 0 || dur > 0
            ExerciseType.TIME -> dur > 0
        }
        if (!valid) return null
        val b = base ?: WorkoutSet(exerciseId = ex.id, epochDay = day)
        return b.copy(
            weightKg = if (ex.type == ExerciseType.WEIGHT_REPS) u.toKg(w) else 0.0,
            reps = if (ex.type == ExerciseType.WEIGHT_REPS || ex.type == ExerciseType.REPS) r else 0,
            distanceKm = if (ex.type == ExerciseType.DISTANCE_TIME) u.toKm(d) else 0.0,
            durationSec = if (ex.type == ExerciseType.DISTANCE_TIME || ex.type == ExerciseType.TIME) dur else 0,
            note = note.trim(),
        )
    }

    val editing = todays.firstOrNull { it.id == editingId }

    fun stopEditing() { editingId = -1L; note = ""; showNote = false }

    fun save() {
        val s = build(editing)
        if (day > today()) { ctx.toast("YOU CAN'T LOG FUTURE WORKOUTS"); return }
        if (s == null) { ctx.toast("ENTER A VALUE FIRST"); return }
        if (editing != null) {
            vm.update(s)
            haptics.confirm()
            stopEditing()
        } else {
            val prevBest = allSets.maxOfOrNull { prKey(it, ex.type) } ?: 0.0
            vm.add(s)
            note = ""
            showNote = false
            if (prKey(s, ex.type) > prevBest + 1e-9) {
                haptics.heavy()
                ctx.toast("★ NEW ALL-TIME BEST ★")
            } else haptics.confirm()
            if (autoRest) RestTimer.start(ctx, restSec)
        }
    }

    val weightStepper: @Composable (Modifier) -> Unit = { m ->
        Stepper(
            "WEIGHT · ${u.wUnit}", weight, { weight = it.decimalInput() },
            onMinus = { weight = ((weight.toDoubleOrNull() ?: 0.0) - step).coerceAtLeast(0.0).clean() },
            onPlus = { weight = ((weight.toDoubleOrNull() ?: 0.0) + step).clean() },
            modifier = m, onPage = true,
        )
    }
    val repsStepper: @Composable (Modifier) -> Unit = { m ->
        Stepper(
            "REPS", reps, { reps = it.filter(Char::isDigit) },
            onMinus = { reps = ((reps.toIntOrNull() ?: 0) - 1).coerceAtLeast(0).toString() },
            onPlus = { reps = ((reps.toIntOrNull() ?: 0) + 1).toString() },
            modifier = m, keyboardType = KeyboardType.Number, onPage = true,
        )
    }

    LazyColumn(contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin), verticalArrangement = Arrangement.spacedBy(Page.Gap)) {
        item {
            Column {
                if (editing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                        Sticker("EDITING", Punk.Yellow)
                        Spacer(Modifier.width(8.dp))
                        Text(formatSet(editing, ex.type, u), style = T.label.onPage())
                    }
                }
                when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        weightStepper(Modifier.weight(1f))
                        repsStepper(Modifier.weight(1f))
                    }
                    ExerciseType.REPS -> repsStepper(Modifier.fillMaxWidth())
                    ExerciseType.DISTANCE_TIME -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stepper(
                            "DISTANCE · ${u.dUnit}", dist, { dist = it.decimalInput() },
                            onMinus = { dist = ((dist.toDoubleOrNull() ?: 0.0) - 0.5).coerceAtLeast(0.0).clean() },
                            onPlus = { dist = ((dist.toDoubleOrNull() ?: 0.0) + 0.5).clean() },
                            modifier = Modifier.weight(1f), onPage = true,
                        )
                        TimeInputs(mins, secs, { mins = it }, { secs = it }, Modifier.weight(1f))
                    }
                    ExerciseType.TIME -> TimeInputs(mins, secs, { mins = it }, { secs = it }, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                if (showNote || note.isNotBlank()) {
                    PunkField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "note (optional)")
                    Spacer(Modifier.height(10.dp))
                }
                if (editing != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PunkButton("UPDATE", { save() }, Modifier.weight(1f))
                        PunkButton("DELETE", {
                            haptics.heavy()
                            vm.delete(editing) { restore -> undo.show("Deleted ${formatSet(editing, ex.type, u)}", restore) }
                            stopEditing()
                        }, Modifier.weight(1f), BtnStyle.SECONDARY)
                        PunkButton("CANCEL", { stopEditing() }, Modifier.weight(1f), BtnStyle.SECONDARY)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PunkButton("SAVE SET", { save() }, Modifier.weight(1f))
                        if (!showNote && note.isBlank()) {
                            TextAction("+ note", { showNote = true }, style = T.label.copy(textDecoration = TextDecoration.Underline).onPage(), description = "Add a note")
                        }
                    }
                }
            }
        }
        item {
            Column {
                SectionLabel("SESSION · ${shortDay(day)}")
                PunkCard {
                    if (todays.isEmpty()) {
                        EmptyLine("No sets logged yet.")
                    } else {
                        todays.forEachIndexed { i, s ->
                            SetRow(
                                s, ex.type, u,
                                isBest = s.id == bestId,
                                first = i == 0,
                                selected = s.id == editingId,
                                onClick = {
                                    if (editingId == s.id) stopEditing()
                                    else { editingId = s.id; fill(s); note = s.note; showNote = s.note.isNotBlank() }
                                },
                            )
                        }
                        if (ex.type == ExerciseType.WEIGHT_REPS) {
                            Hairline()
                            val sum = summarize(todays)
                            Text(
                                "${compact(u.w(sum.volume))} ${u.wUnit} · ${sum.reps} reps · e1RM ${u.w(sum.best1rm).clean(1)}",
                                style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }
                    }
                }
                if (todays.isNotEmpty()) Hint("tap a set to edit it", Modifier.padding(top = 6.dp))
            }
        }
        if (prevSets.isNotEmpty()) {
            item {
                Column {
                    SectionLabel("PREVIOUS · ${shortDay(prevSets.first().epochDay)}", trailing = "tap to load")
                    PunkCard(dim = true) {
                        prevSets.forEachIndexed { i, s -> SetRow(s, ex.type, u, isBest = s.id == bestId, first = i == 0, dim = true, onClick = { fill(s) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeInputs(mins: String, secs: String, onMins: (String) -> Unit, onSecs: (String) -> Unit, modifier: Modifier) {
    Column(modifier) {
        FieldLabel("TIME · MIN : SEC", onPage = true)
        Row(Modifier.fillMaxWidth().inked(fill = Punk.Black).height(Ctl.Height), verticalAlignment = Alignment.CenterVertically) {
            PunkField(
                mins, { onMins(it.filter(Char::isDigit).take(4)) }, Modifier.weight(1f).fillMaxHeight(), "MM", KeyboardType.Number,
                center = true, led = true, big = true, description = "Minutes",
            )
            Text(":", style = T.led, modifier = Modifier.clearAndSetSemantics { })
            PunkField(
                secs, { v -> onSecs(v.filter(Char::isDigit).take(2).let { if ((it.toIntOrNull() ?: 0) > 59) "59" else it }) },
                Modifier.weight(1f).fillMaxHeight(), "SS", KeyboardType.Number, center = true, led = true, big = true, description = "Seconds",
            )
        }
    }
}
