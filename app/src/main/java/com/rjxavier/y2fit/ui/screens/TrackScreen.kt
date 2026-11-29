package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.data.WorkoutSet
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.timer.RestTimer
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import kotlinx.coroutines.launch

@Composable
fun TrackScreen(exerciseId: Long, day: Long, onBack: () -> Unit) {
    val app = rememberApp()
    val exercise by remember(exerciseId) { app.repo.exercise(exerciseId) }.collectAsState(initial = null)
    val allSets by remember(exerciseId) { app.repo.setsForExercise(exerciseId) }.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ex = exercise
    val catName = categories.firstOrNull { it.id == ex?.categoryId }?.name ?: ""

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = ex?.name ?: "LOADING…", subtitle = "$catName · ${dayLabel(day)}", onBack = onBack)
        TabStrip(listOf("TRACK", "HISTORY", "GRAPH", "RECORDS"), tab) { tab = it }
        if (ex != null) {
            when (tab) {
                0 -> TrackTab(ex, day, allSets)
                1 -> HistoryTab(ex, allSets)
                2 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
                    ExerciseProgressChart(ex, allSets)
                }
                else -> RecordsTab(ex, allSets)
            }
        }
    }
}

// ───────────────────────── TRACK

@Composable
private fun TrackTab(ex: Exercise, day: Long, allSets: List<WorkoutSet>) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val u = LocalUnits.current
    val scope = rememberCoroutineScope()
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
        scope.launch {
            if (editing != null) {
                app.repo.updateSet(s)
                stopEditing()
            } else {
                val prevBest = allSets.maxOfOrNull { prKey(it, ex.type) } ?: 0.0
                app.repo.addSet(s)
                note = ""
                showNote = false
                if (prKey(s, ex.type) > prevBest + 1e-9) ctx.toast("★ NEW ALL-TIME BEST ★")
                if (autoRest) RestTimer.start(ctx, restSec)
            }
        }
    }

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PunkCard(
                title = if (editing != null) "EDIT SET" else null,
                trailing = if (editing != null) ({ Sticker("EDITING", Punk.Yellow, tilt = 3f) }) else null,
            ) {
                when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> {
                        Stepper(
                            "WEIGHT (${u.wUnit})", weight, { weight = it.decimalInput() },
                            onMinus = { weight = ((weight.toDoubleOrNull() ?: 0.0) - step).coerceAtLeast(0.0).clean() },
                            onPlus = { weight = ((weight.toDoubleOrNull() ?: 0.0) + step).clean() },
                        )
                        Spacer(Modifier.height(8.dp))
                        RepsStepper(reps) { reps = it }
                    }
                    ExerciseType.REPS -> RepsStepper(reps) { reps = it }
                    ExerciseType.DISTANCE_TIME -> {
                        Stepper(
                            "DISTANCE (${u.dUnit})", dist, { dist = it.decimalInput() },
                            onMinus = { dist = ((dist.toDoubleOrNull() ?: 0.0) - 0.5).coerceAtLeast(0.0).clean() },
                            onPlus = { dist = ((dist.toDoubleOrNull() ?: 0.0) + 0.5).clean() },
                        )
                        Spacer(Modifier.height(8.dp))
                        TimeInputs(mins, secs, { mins = it }, { secs = it })
                    }
                    ExerciseType.TIME -> TimeInputs(mins, secs, { mins = it }, { secs = it })
                }
                Spacer(Modifier.height(10.dp))
                if (showNote || note.isNotBlank()) {
                    PunkField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "NOTE (OPTIONAL)")
                    Spacer(Modifier.height(10.dp))
                }
                if (editing != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PunkButton("UPDATE", { save() }, Modifier.weight(1f))
                        PunkButton("DELETE", {
                            scope.launch { app.repo.deleteSet(editing) }
                            stopEditing()
                        }, Modifier.weight(1f), BtnStyle.SECONDARY)
                        PunkButton("CANCEL", { stopEditing() }, Modifier.weight(1f), BtnStyle.SECONDARY)
                    }
                } else {
                    PunkButton("SAVE", { save() }, Modifier.fillMaxWidth())
                }
                if (!showNote && note.isBlank()) {
                    Text(
                        "+ note", style = T.label.copy(textDecoration = TextDecoration.Underline),
                        modifier = Modifier.padding(top = 8.dp).clickable { showNote = true },
                    )
                }
            }
        }
        item {
            PunkCard(title = "SESSION · ${shortDay(day)}") {
                if (todays.isEmpty()) {
                    Text("NO SETS RECORDED YET", style = T.label.copy(color = Punk.Faint))
                } else {
                    todays.forEach { s ->
                        SetRow(
                            s, ex.type, u,
                            isBest = s.id == bestId,
                            selected = s.id == editingId,
                            onClick = {
                                if (editingId == s.id) stopEditing()
                                else { editingId = s.id; fill(s); note = s.note; showNote = s.note.isNotBlank() }
                            },
                        )
                    }
                    if (ex.type == ExerciseType.WEIGHT_REPS) {
                        Spacer(Modifier.height(6.dp))
                        val sum = summarize(todays)
                        Text(
                            "VOL ${compact(u.w(sum.volume))} ${u.wUnit} · REPS ${sum.reps} · E1RM ${u.w(sum.best1rm).clean(1)}",
                            style = T.tiny,
                        )
                    }
                    Text("TAP A SET TO EDIT", style = T.tiny)
                }
            }
        }
        if (prevSets.isNotEmpty()) {
            item {
                PunkCard(title = "PREVIOUS · ${dayLabel(prevSets.first().epochDay)}", dim = true) {
                    prevSets.forEach { s -> SetRow(s, ex.type, u, isBest = s.id == bestId, onClick = { fill(s) }) }
                    Spacer(Modifier.height(4.dp))
                    Text("TAP TO LOAD VALUES INTO INPUT", style = T.tiny)
                }
            }
        }
    }
}

@Composable
private fun RepsStepper(reps: String, onChange: (String) -> Unit) {
    Stepper(
        "REPS", reps, { onChange(it.filter(Char::isDigit)) },
        onMinus = { onChange(((reps.toIntOrNull() ?: 0) - 1).coerceAtLeast(0).toString()) },
        onPlus = { onChange(((reps.toIntOrNull() ?: 0) + 1).toString()) },
        keyboardType = KeyboardType.Number,
    )
}

@Composable
private fun TimeInputs(mins: String, secs: String, onMins: (String) -> Unit, onSecs: (String) -> Unit) {
    Text("TIME (MIN : SEC)", style = T.tiny)
    Spacer(Modifier.height(3.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        PunkField(mins, { onMins(it.filter(Char::isDigit).take(4)) }, Modifier.weight(1f), "MM", KeyboardType.Number, center = true, led = true, big = true)
        Text("  :  ", style = T.display)
        PunkField(
            secs, { v -> onSecs(v.filter(Char::isDigit).take(2).let { if ((it.toIntOrNull() ?: 0) > 59) "59" else it }) },
            Modifier.weight(1f), "SS", KeyboardType.Number, center = true, led = true, big = true,
        )
    }
}

// ───────────────────────── HISTORY

@Composable
private fun HistoryTab(ex: Exercise, allSets: List<WorkoutSet>) {
    val u = LocalUnits.current
    val bestId = remember(allSets) { bestSetId(allSets, ex.type) }
    val byDay = remember(allSets) { allSets.groupBy { it.epochDay }.entries.sortedByDescending { it.key } }
    if (byDay.isEmpty()) {
        EmptyState("NO HISTORY", "Log a set to start building history.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(byDay, key = { it.key }) { entry ->
            PunkCard(title = dayLabel(entry.key)) {
                entry.value.forEach { s -> SetRow(s, ex.type, u, isBest = s.id == bestId) }
                val sum = summarize(entry.value)
                Spacer(Modifier.height(4.dp))
                val line = when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> "VOL ${compact(u.w(sum.volume))} ${u.wUnit} · E1RM ${u.w(sum.best1rm).clean(1)} ${u.wUnit}"
                    ExerciseType.REPS -> "TOTAL REPS ${sum.reps}"
                    ExerciseType.DISTANCE_TIME -> "TOTAL ${u.d(sum.distance).clean(2)} ${u.dUnit} · ${fmtDuration(sum.duration)}"
                    ExerciseType.TIME -> "TOTAL ${fmtDuration(sum.duration)}"
                }
                Text(line, style = T.tiny)
            }
        }
        item { Hint("★ = YOUR ALL-TIME BEST SET") }
    }
}

// ───────────────────────── RECORDS

@Composable
private fun RecordsTab(ex: Exercise, allSets: List<WorkoutSet>) {
    val u = LocalUnits.current
    if (allSets.isEmpty()) {
        EmptyState("NO RECORDS", "Personal bests appear here once you log sets.")
        return
    }
    val sum = remember(allSets) { summarize(allSets) }
    val byDay = remember(allSets) { allSets.groupBy { it.epochDay } }

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PunkCard(title = "PERSONAL BESTS", tape = true) {
                when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> {
                        allSets.maxByOrNull { e1rm(it.weightKg, it.reps) }?.let {
                            RecordLine("EST. 1RM", "${u.w(e1rm(it.weightKg, it.reps)).clean(1)} ${u.wUnit}", "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}")
                        }
                        allSets.filter { it.reps > 0 }.maxByOrNull { it.weightKg }?.let {
                            RecordLine("MAX WEIGHT", "${u.w(it.weightKg).clean()} ${u.wUnit}", "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}")
                        }
                        allSets.maxByOrNull { it.reps }?.let {
                            RecordLine("MAX REPS", "${it.reps}", "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}")
                        }
                        byDay.maxByOrNull { e -> e.value.sumOf { it.weightKg * it.reps } }?.let { e ->
                            RecordLine("BEST SESSION VOLUME", "${compact(u.w(e.value.sumOf { it.weightKg * it.reps }))} ${u.wUnit}", "${e.value.size} SETS · ${shortDay(e.key)}")
                        }
                    }
                    ExerciseType.REPS -> {
                        allSets.maxByOrNull { it.reps }?.let { RecordLine("MAX REPS (SET)", "${it.reps}", shortDay(it.epochDay)) }
                        byDay.maxByOrNull { e -> e.value.sumOf { it.reps } }?.let { e ->
                            RecordLine("MOST REPS (SESSION)", "${e.value.sumOf { it.reps }}", shortDay(e.key))
                        }
                    }
                    ExerciseType.DISTANCE_TIME -> {
                        allSets.maxByOrNull { it.distanceKm }?.let { RecordLine("LONGEST DISTANCE", "${u.d(it.distanceKm).clean(2)} ${u.dUnit}", shortDay(it.epochDay)) }
                        allSets.maxByOrNull { it.durationSec }?.let { RecordLine("LONGEST TIME", fmtDuration(it.durationSec), shortDay(it.epochDay)) }
                        allSets.filter { it.distanceKm > 0 && it.durationSec > 0 }.minByOrNull { it.durationSec / it.distanceKm }?.let {
                            RecordLine("BEST PACE", fmtDuration(u.pace(it.durationSec / it.distanceKm).toInt()) + "/" + u.dUnit, "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}")
                        }
                    }
                    ExerciseType.TIME -> {
                        allSets.maxByOrNull { it.durationSec }?.let { RecordLine("LONGEST", fmtDuration(it.durationSec), shortDay(it.epochDay)) }
                    }
                }
            }
        }
        if (ex.type == ExerciseType.WEIGHT_REPS) {
            item {
                PunkCard(title = "REP MAXES") {
                    repMaxes(allSets).forEach { (n, s) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${n}RM", style = T.title.copy(color = Punk.Red), modifier = Modifier.width(52.dp))
                            Text(s?.let { "${u.w(it.weightKg).clean()} ${u.wUnit}" } ?: "—", style = T.bodyBold, modifier = Modifier.weight(1f))
                            Text(s?.let { "× ${it.reps} · ${shortDay(it.epochDay)}" } ?: "", style = T.tiny)
                        }
                        DashLine()
                    }
                }
            }
        }
        item {
            PunkCard(title = "LIFETIME TOTALS") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedTile("SESSIONS", sum.sessions.toString(), Modifier.weight(1f))
                    LedTile("SETS", sum.sets.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (ex.type) {
                        ExerciseType.WEIGHT_REPS -> {
                            LedTile("REPS", sum.reps.toString(), Modifier.weight(1f))
                            LedTile("VOLUME", "${compact(u.w(sum.volume))} ${u.wUnit}", Modifier.weight(1f))
                        }
                        ExerciseType.REPS -> LedTile("REPS", sum.reps.toString(), Modifier.weight(1f))
                        ExerciseType.DISTANCE_TIME -> {
                            LedTile("DISTANCE", "${u.d(sum.distance).clean(1)} ${u.dUnit}", Modifier.weight(1f))
                            LedTile("TIME", fmtDuration(sum.duration), Modifier.weight(1f))
                        }
                        ExerciseType.TIME -> LedTile("TIME", fmtDuration(sum.duration), Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("FIRST LOGGED ${dayLabel(allSets.first().epochDay)}", style = T.tiny)
            }
        }
    }
}

@Composable
private fun RecordLine(label: String, value: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = T.bodyBold.copy(fontSize = 13.sp))
            Text(detail, style = T.tiny)
        }
        Text(value, style = T.head.copy(color = Punk.Red))
    }
    DashLine()
}
