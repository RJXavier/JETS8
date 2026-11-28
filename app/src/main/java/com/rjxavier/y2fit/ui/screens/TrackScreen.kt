package com.rjxavier.y2fit.ui.screens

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.data.WorkoutSet
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.timer.RestTimer
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K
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
        ScreenHeader(title = ex?.name ?: "LOADING…", subtitle = "$catName // ${dayLabel(day)}", onBack = onBack)
        TabStrip(listOf("TRACK", "HISTORY", "GRAPH", "RECORDS"), tab) { tab = it }
        if (ex != null) {
            when (tab) {
                0 -> TrackTab(ex, day, allSets)
                1 -> HistoryTab(ex, allSets)
                2 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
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
    val prIds = remember(allSets) { prSetIds(allSets, ex.type) }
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

    fun save() {
        val s = build(editing)
        if (day > today()) { ctx.toast("YOU CAN'T LOG FUTURE WORKOUTS"); return }
        if (s == null) { ctx.toast("ENTER A VALUE FIRST"); return }
        scope.launch {
            if (editing != null) {
                app.repo.updateSet(s)
                editingId = -1L
                note = ""
            } else {
                val prevBest = allSets.maxOfOrNull { prKey(it, ex.type) } ?: 0.0
                app.repo.addSet(s)
                note = ""
                if (allSets.isNotEmpty() && prKey(s, ex.type) > prevBest + 1e-9) ctx.toast("★ NEW PERSONAL RECORD ★")
                if (autoRest) RestTimer.start(ctx, restSec)
            }
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel(
                title = if (editing != null) "EDIT SET" else "INPUT",
                code = ex.type.label,
                accent = if (editing != null) Y2K.Pink else Y2K.Blue,
            ) {
                when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> {
                        Stepper(
                            "WEIGHT (${u.wUnit})", weight, { weight = it.decimalInput() },
                            onMinus = { weight = ((weight.toDoubleOrNull() ?: 0.0) - step).coerceAtLeast(0.0).clean() },
                            onPlus = { weight = ((weight.toDoubleOrNull() ?: 0.0) + step).clean() },
                        )
                        Spacer(Modifier.height(12.dp))
                        RepsStepper(reps) { reps = it }
                    }
                    ExerciseType.REPS -> RepsStepper(reps) { reps = it }
                    ExerciseType.DISTANCE_TIME -> {
                        Stepper(
                            "DISTANCE (${u.dUnit})", dist, { dist = it.decimalInput() },
                            onMinus = { dist = ((dist.toDoubleOrNull() ?: 0.0) - 0.5).coerceAtLeast(0.0).clean() },
                            onPlus = { dist = ((dist.toDoubleOrNull() ?: 0.0) + 0.5).clean() },
                        )
                        Spacer(Modifier.height(12.dp))
                        TimeInputs(mins, secs, { mins = it }, { secs = it })
                    }
                    ExerciseType.TIME -> TimeInputs(mins, secs, { mins = it }, { secs = it })
                }
                Spacer(Modifier.height(12.dp))
                Y2KField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "NOTE (OPTIONAL)")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Y2KButton(if (editing != null) "UPDATE" else "SAVE", { save() }, Modifier.weight(1f))
                    if (editing != null) {
                        Y2KButton("DELETE", {
                            scope.launch { app.repo.deleteSet(editing) }
                            editingId = -1L
                        }, Modifier.weight(1f), BtnStyle.DANGER)
                        Y2KButton("CANCEL", { editingId = -1L; note = "" }, Modifier.weight(1f), BtnStyle.GHOST)
                    } else {
                        Y2KButton("CLEAR", { weight = ""; reps = ""; dist = ""; mins = ""; secs = ""; note = "" }, Modifier.weight(1f), BtnStyle.GHOST)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Y2KButton("REST TIMER // ${fmtDuration(restSec)}", { RestTimer.start(ctx, restSec) }, Modifier.fillMaxWidth(), BtnStyle.GHOST)
            }
        }
        item {
            Panel(title = "SESSION // ${shortDay(day)}", code = "${todays.size} SETS") {
                if (todays.isEmpty()) {
                    Text("NO SETS RECORDED YET", style = T.label.copy(color = Y2K.Faint))
                } else {
                    todays.forEachIndexed { i, s ->
                        SetRow(
                            i + 1, s, ex.type, u,
                            isPr = s.id in prIds,
                            selected = s.id == editingId,
                            onClick = {
                                if (editingId == s.id) { editingId = -1L; note = "" }
                                else { editingId = s.id; fill(s); note = s.note }
                            },
                        )
                    }
                    if (ex.type == ExerciseType.WEIGHT_REPS) {
                        Spacer(Modifier.height(6.dp))
                        HLine()
                        Spacer(Modifier.height(6.dp))
                        val sum = summarize(todays)
                        Text(
                            "VOL ${compact(u.w(sum.volume))} ${u.wUnit}  //  REPS ${sum.reps}  //  E1RM ${u.w(sum.best1rm).clean(1)}",
                            style = T.tiny.copy(color = Y2K.Muted),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("TAP A SET TO EDIT", style = T.tiny)
                }
            }
        }
        if (prevSets.isNotEmpty()) {
            item {
                Panel(title = "PREVIOUS // ${dayLabel(prevSets.first().epochDay)}", code = "REF", accent = Y2K.Muted) {
                    prevSets.forEachIndexed { i, s -> SetRow(i + 1, s, ex.type, u, isPr = s.id in prIds, onClick = { fill(s) }) }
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
    Text("TIME (MIN : SEC)", style = T.label)
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Y2KField(mins, { onMins(it.filter(Char::isDigit).take(4)) }, Modifier.weight(1f), "MM", KeyboardType.Number, center = true, big = true)
        Text("  :  ", style = T.num.copy(color = Y2K.Blue))
        Y2KField(
            secs, { v -> onSecs(v.filter(Char::isDigit).take(2).let { if ((it.toIntOrNull() ?: 0) > 59) "59" else it }) },
            Modifier.weight(1f), "SS", KeyboardType.Number, center = true, big = true,
        )
    }
}

// ───────────────────────── HISTORY

@Composable
private fun HistoryTab(ex: Exercise, allSets: List<WorkoutSet>) {
    val u = LocalUnits.current
    val prIds = remember(allSets) { prSetIds(allSets, ex.type) }
    val byDay = remember(allSets) { allSets.groupBy { it.epochDay }.entries.sortedByDescending { it.key } }
    if (byDay.isEmpty()) {
        EmptyState("NO HISTORY", "Log a set to start building history.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(byDay, key = { it.key }) { entry ->
            Panel(title = dayLabel(entry.key), code = "${entry.value.size} SETS") {
                entry.value.forEachIndexed { i, s -> SetRow(i + 1, s, ex.type, u, isPr = s.id in prIds) }
                val sum = summarize(entry.value)
                Spacer(Modifier.height(4.dp))
                val line = when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> "VOL ${compact(u.w(sum.volume))} ${u.wUnit} // E1RM ${u.w(sum.best1rm).clean(1)} ${u.wUnit}"
                    ExerciseType.REPS -> "TOTAL REPS ${sum.reps}"
                    ExerciseType.DISTANCE_TIME -> "TOTAL ${u.d(sum.distance).clean(2)} ${u.dUnit} // ${fmtDuration(sum.duration)}"
                    ExerciseType.TIME -> "TOTAL ${fmtDuration(sum.duration)}"
                }
                Text(line, style = T.tiny.copy(color = Y2K.Muted))
            }
        }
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

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel(title = "PERSONAL BESTS", code = "★") {
                when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> {
                        allSets.maxByOrNull { e1rm(it.weightKg, it.reps) }?.let {
                            RecordLine("EST. 1RM", "${u.w(e1rm(it.weightKg, it.reps)).clean(1)} ${u.wUnit}", "${formatSet(it, ex.type, u)} // ${shortDay(it.epochDay)}")
                        }
                        allSets.filter { it.reps > 0 }.maxByOrNull { it.weightKg }?.let {
                            RecordLine("MAX WEIGHT", "${u.w(it.weightKg).clean()} ${u.wUnit}", "${formatSet(it, ex.type, u)} // ${shortDay(it.epochDay)}")
                        }
                        allSets.maxByOrNull { it.reps }?.let {
                            RecordLine("MAX REPS", "${it.reps}", "${formatSet(it, ex.type, u)} // ${shortDay(it.epochDay)}")
                        }
                        byDay.maxByOrNull { e -> e.value.sumOf { it.weightKg * it.reps } }?.let { e ->
                            RecordLine("BEST SESSION VOLUME", "${compact(u.w(e.value.sumOf { it.weightKg * it.reps }))} ${u.wUnit}", "${e.value.size} SETS // ${shortDay(e.key)}")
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
                            RecordLine("BEST PACE", fmtDuration(u.pace(it.durationSec / it.distanceKm).toInt()) + "/" + u.dUnit, "${formatSet(it, ex.type, u)} // ${shortDay(it.epochDay)}")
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
                Panel(title = "REP MAXES", code = "1–12RM") {
                    repMaxes(allSets).forEach { (n, s) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${n}RM", style = T.label.copy(color = Y2K.Blue), modifier = Modifier.width(56.dp))
                            Text(s?.let { "${u.w(it.weightKg).clean()} ${u.wUnit}" } ?: "—", style = T.bodyBold, modifier = Modifier.weight(1f))
                            Text(s?.let { "× ${it.reps} // ${shortDay(it.epochDay)}" } ?: "", style = T.tiny)
                        }
                        HLine()
                    }
                }
            }
        }
        item {
            Panel(title = "LIFETIME TOTALS", code = "Σ", accent = Y2K.Pink) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("SESSIONS", sum.sessions.toString(), Modifier.weight(1f))
                    StatTile("SETS", sum.sets.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (ex.type) {
                        ExerciseType.WEIGHT_REPS -> {
                            StatTile("REPS", sum.reps.toString(), Modifier.weight(1f))
                            StatTile("VOLUME", "${compact(u.w(sum.volume))} ${u.wUnit}", Modifier.weight(1f))
                        }
                        ExerciseType.REPS -> StatTile("REPS", sum.reps.toString(), Modifier.weight(1f))
                        ExerciseType.DISTANCE_TIME -> {
                            StatTile("DISTANCE", "${u.d(sum.distance).clean(1)} ${u.dUnit}", Modifier.weight(1f))
                            StatTile("TIME", fmtDuration(sum.duration), Modifier.weight(1f))
                        }
                        ExerciseType.TIME -> StatTile("TIME", fmtDuration(sum.duration), Modifier.weight(1f))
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
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = T.label)
            Text(detail, style = T.tiny)
        }
        Text(value, style = T.num.copy(fontSize = 18.sp, color = Y2K.Blue))
    }
    HLine()
}
