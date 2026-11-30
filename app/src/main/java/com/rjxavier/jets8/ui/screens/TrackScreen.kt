package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.timer.RestTimer
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun TrackScreen(exerciseId: Long, day: Long, onBack: () -> Unit) {
    val app = rememberApp()
    // (loaded, exercise): a deleted exercise loads as null and must not read as "still loading".
    val exState by remember(exerciseId) { app.repo.exercise(exerciseId).map { true to it } }.collectAsState(initial = false to null)
    val allSets by remember(exerciseId) { app.repo.setsForExercise(exerciseId) }.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val (loaded, ex) = exState
    // Each tab keeps its own saved state, so typed inputs survive a trip to HISTORY and back.
    val tabStates = rememberSaveableStateHolder()
    val catName = categories.firstOrNull { it.id == ex?.categoryId }?.name ?: ""

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = ex?.name ?: if (loaded) "EXERCISE NOT FOUND" else "LOADING…",
            subtitle = if (ex != null) "$catName · ${dayLabel(day)}" else dayLabel(day), onBack = onBack,
            below = { UnderlineTabs(listOf("TRACK", "HISTORY", "GRAPH", "RECORDS"), tab) { tab = it } },
        )
        if (ex != null) {
            Crossfade(targetState = tab, animationSpec = tween(160), label = "tab") { t ->
                tabStates.SaveableStateProvider(t) {
                when (t) {
                    0 -> TrackTab(ex, day, allSets)
                    1 -> HistoryTab(ex, allSets)
                    2 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
                        ExerciseProgressChart(ex, allSets)
                    }
                    else -> RecordsTab(ex, allSets)
                }
                }
            }
        } else if (loaded) {
            EmptyState("NOT FOUND", "This exercise was deleted. Go back to pick another.")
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

    val weightStepper: @Composable (Modifier) -> Unit = { m ->
        Stepper(
            "WEIGHT · ${u.wUnit}", weight, { weight = it.decimalInput() },
            onMinus = { weight = ((weight.toDoubleOrNull() ?: 0.0) - step).coerceAtLeast(0.0).clean() },
            onPlus = { weight = ((weight.toDoubleOrNull() ?: 0.0) + step).clean() },
            modifier = m,
        )
    }
    val repsStepper: @Composable (Modifier) -> Unit = { m ->
        Stepper(
            "REPS", reps, { reps = it.filter(Char::isDigit) },
            onMinus = { reps = ((reps.toIntOrNull() ?: 0) - 1).coerceAtLeast(0).toString() },
            onPlus = { reps = ((reps.toIntOrNull() ?: 0) + 1).toString() },
            modifier = m, keyboardType = KeyboardType.Number,
        )
    }

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Column {
                if (editing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                        Sticker("EDITING", Punk.Yellow)
                        Spacer(Modifier.width(8.dp))
                        Text(formatSet(editing, ex.type, u), style = T.label)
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
                            modifier = Modifier.weight(1f),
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
                            scope.launch { app.repo.deleteSet(editing) }
                            stopEditing()
                        }, Modifier.weight(1f), BtnStyle.SECONDARY)
                        PunkButton("CANCEL", { stopEditing() }, Modifier.weight(1f), BtnStyle.SECONDARY)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PunkButton("SAVE SET", { save() }, Modifier.weight(1f))
                        if (!showNote && note.isBlank()) {
                            TextAction("+ note", { showNote = true }, style = T.label.copy(textDecoration = TextDecoration.Underline))
                        }
                    }
                }
            }
        }
        item {
            Column {
                SectionLabel("SESSION · ${shortDay(day)}", Modifier.padding(top = 8.dp))
                PunkCard {
                    if (todays.isEmpty()) {
                        Text("No sets yet.", style = T.label, modifier = Modifier.padding(vertical = 6.dp))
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
        Text("TIME · MIN : SEC", style = T.caps)
        Spacer(Modifier.height(3.dp))
        Row(Modifier.fillMaxWidth().inked(fill = Punk.Ink).height(Ctl.Height), verticalAlignment = Alignment.CenterVertically) {
            PunkField(mins, { onMins(it.filter(Char::isDigit).take(4)) }, Modifier.weight(1f).fillMaxHeight(), "MM", KeyboardType.Number, center = true, led = true, big = true)
            Text(":", style = T.led.copy(fontSize = 24.sp))
            PunkField(
                secs, { v -> onSecs(v.filter(Char::isDigit).take(2).let { if ((it.toIntOrNull() ?: 0) > 59) "59" else it }) },
                Modifier.weight(1f).fillMaxHeight(), "SS", KeyboardType.Number, center = true, led = true, big = true,
            )
        }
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
    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(byDay, key = { it.key }) { entry ->
            Column {
                val sum = summarize(entry.value)
                val totals = when (ex.type) {
                    ExerciseType.WEIGHT_REPS -> "${compact(u.w(sum.volume))} ${u.wUnit} · e1RM ${u.w(sum.best1rm).clean(1)}"
                    ExerciseType.REPS -> "${sum.reps} reps"
                    ExerciseType.DISTANCE_TIME -> "${u.d(sum.distance).clean(2)} ${u.dUnit} · ${fmtDuration(sum.duration)}"
                    ExerciseType.TIME -> fmtDuration(sum.duration)
                }
                SectionLabel(dayLabel(entry.key), trailing = totals, color = Punk.Ink)
                PunkCard {
                    entry.value.forEachIndexed { i, s -> SetRow(s, ex.type, u, isBest = s.id == bestId, first = i == 0) }
                }
            }
        }
        item { Hint("★ all-time best set", Modifier.padding(vertical = 8.dp)) }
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

    // Each best: label, value, detail.
    val bests = buildList {
        when (ex.type) {
            ExerciseType.WEIGHT_REPS -> {
                allSets.maxByOrNull { e1rm(it.weightKg, it.reps) }?.let {
                    add(Triple("EST. 1RM", "${u.w(e1rm(it.weightKg, it.reps)).clean(1)} ${u.wUnit}", "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}"))
                }
                allSets.filter { it.reps > 0 }.maxByOrNull { it.weightKg }?.let {
                    add(Triple("MAX WEIGHT", "${u.w(it.weightKg).clean()} ${u.wUnit}", "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}"))
                }
                allSets.maxByOrNull { it.reps }?.let {
                    add(Triple("MAX REPS", "${it.reps}", "${formatSet(it, ex.type, u)} · ${shortDay(it.epochDay)}"))
                }
                byDay.maxByOrNull { e -> e.value.sumOf { it.weightKg * it.reps } }?.let { e ->
                    add(Triple("BEST SESSION", "${compact(u.w(e.value.sumOf { it.weightKg * it.reps }))} ${u.wUnit}", "${e.value.size} sets · ${shortDay(e.key)}"))
                }
            }
            ExerciseType.REPS -> {
                allSets.maxByOrNull { it.reps }?.let { add(Triple("MAX REPS (SET)", "${it.reps}", shortDay(it.epochDay))) }
                byDay.maxByOrNull { e -> e.value.sumOf { it.reps } }?.let { e ->
                    add(Triple("MOST REPS (SESSION)", "${e.value.sumOf { it.reps }}", shortDay(e.key)))
                }
            }
            ExerciseType.DISTANCE_TIME -> {
                allSets.maxByOrNull { it.distanceKm }?.let { add(Triple("LONGEST DISTANCE", "${u.d(it.distanceKm).clean(2)} ${u.dUnit}", shortDay(it.epochDay))) }
                allSets.maxByOrNull { it.durationSec }?.let { add(Triple("LONGEST TIME", fmtDuration(it.durationSec), shortDay(it.epochDay))) }
                allSets.filter { it.distanceKm > 0 && it.durationSec > 0 }.minByOrNull { it.durationSec / it.distanceKm }?.let {
                    add(Triple("BEST PACE", fmtDuration(u.pace(it.durationSec / it.distanceKm).toInt()) + "/" + u.dUnit, shortDay(it.epochDay)))
                }
            }
            ExerciseType.TIME -> {
                allSets.maxByOrNull { it.durationSec }?.let { add(Triple("LONGEST", fmtDuration(it.durationSec), shortDay(it.epochDay))) }
            }
        }
    }

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(bests.chunked(2)) { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (label, value, detail) ->
                    Column(Modifier.weight(1f).fillMaxHeight().inked().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(label, style = T.caps)
                        Text(value, style = T.display.copy(fontSize = 20.sp), maxLines = 1)
                        Text(detail, style = T.tiny.copy(color = Punk.Faint), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (ex.type == ExerciseType.WEIGHT_REPS) {
            item {
                Column {
                    SectionLabel("REP MAXES · ${u.wUnit}", Modifier.padding(top = 4.dp))
                    PunkCard {
                        repMaxes(allSets).chunked(6).forEachIndexed { row, chunk ->
                            if (row > 0) Hairline()
                            Row(Modifier.padding(vertical = 6.dp)) {
                                chunk.forEach { (n, s) ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("$n", style = T.tiny.copy(color = Punk.Faint))
                                        Text(s?.let { u.w(it.weightKg).clean(1) } ?: "—", style = T.bodyBold.copy(fontSize = 13.sp, color = if (s == null) Punk.Faint else Punk.Ink), textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Column {
                SectionLabel("LIFETIME", Modifier.padding(top = 4.dp))
                val parts = buildList {
                    add("${sum.sessions} sessions")
                    add("${sum.sets} sets")
                    when (ex.type) {
                        ExerciseType.WEIGHT_REPS -> { add("${sum.reps} reps"); add("${compact(u.w(sum.volume))} ${u.wUnit}") }
                        ExerciseType.REPS -> add("${sum.reps} reps")
                        ExerciseType.DISTANCE_TIME -> { add("${u.d(sum.distance).clean(1)} ${u.dUnit}"); add(fmtDuration(sum.duration)) }
                        ExerciseType.TIME -> add(fmtDuration(sum.duration))
                    }
                }
                LedStrip(parts.joinToString(" · "), Modifier.fillMaxWidth(), fontSize = 14)
                Text("first logged ${dayLabel(allSets.first().epochDay)}", style = T.tiny.copy(color = Punk.Muted).onPage(), modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
