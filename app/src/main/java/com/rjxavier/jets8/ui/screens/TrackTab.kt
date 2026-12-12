package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.data.working
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.timer.RestTimer
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.TrackViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage

/** Logging sets: steppers for the exercise's type, today's session, and the previous one to copy from. */
@Composable
fun TrackTab(ex: Exercise, day: Long, allSets: List<WorkoutSet>, vm: TrackViewModel, categoryName: String, onNext: (Long) -> Unit) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val u = LocalUnits.current
    val undo = LocalUndo.current
    val haptics = rememberHaptics()
    var spoken by remember { mutableStateOf("") }
    // Centre of SAVE SET on screen, where the print's ripple starts.
    var saveAt by remember { mutableStateOf(Offset.Zero) }
    val step by app.prefs.weightStep.collectAsState()
    val restSec by app.prefs.restSeconds.collectAsState()
    val autoRest by app.prefs.autoRest.collectAsState()
    val target by vm.target.collectAsState()
    val next by vm.next.collectAsState()
    val exMap by vm.library.exercises.collectAsState()
    val categories by vm.categories.collectAsState()
    val cardio = remember(ex, categories) { isCardio(ex.type, categories.firstOrNull { it.id == ex.categoryId }?.name) }
    // Which machine settings this cardio takes: incline for treadmills, damper for rowers and ergs.
    val hasIncline = cardio && takesIncline(ex.name)
    val hasDamper = cardio && takesDamper(ex.name)

    val todays = remember(allSets, day) { allSets.filter { it.epochDay == day } }
    // Warm-ups are shown in today's list but never scored: records, suggestions and last time skip them.
    val working = remember(allSets) { allSets.working() }
    val todayWorking = todays.count { !it.warmup }
    val bestId = remember(working) { bestSetId(working, ex.type) }
    val prevSets = remember(working, day) {
        val d = working.lastOrNull { it.epochDay < day }?.epochDay
        if (d == null) emptyList() else working.filter { it.epochDay == d }
    }
    val supersetNext by vm.supersetNext.collectAsState()
    val previous by vm.previous.collectAsState()

    var weight by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    var dist by rememberSaveable { mutableStateOf("") }
    var mins by rememberSaveable { mutableStateOf("") }
    var secs by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var speed by rememberSaveable { mutableStateOf("") }
    var incline by rememberSaveable { mutableStateOf("") }
    var damper by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var warm by rememberSaveable { mutableStateOf(false) }
    var showNote by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableLongStateOf(-1L) }
    var primed by rememberSaveable { mutableStateOf(false) }
    // The session's set ids just before the last save: anything not in it is the new set.
    var beforeSave by remember { mutableStateOf<Set<Long>?>(null) }
    // Typed numbers are in the unit shown; if the unit changes in Settings, convert them so a
    // save doesn't read 80 kg as 80 lb.
    var inputLb by rememberSaveable { mutableStateOf(u.lb) }
    var inputMi by rememberSaveable { mutableStateOf(u.mi) }
    LaunchedEffect(u.lb, u.mi) {
        if (inputLb != u.lb || inputMi != u.mi) {
            val old = Units(inputLb, inputMi, u.inch)
            weight.toDoubleOrNull()?.let { weight = u.w(old.toKg(it)).clean() }
            dist.toDoubleOrNull()?.let { dist = u.d(old.toKm(it)).clean() }
            speed.toDoubleOrNull()?.let { speed = u.d(old.toKm(it)).clean(1) }
            inputLb = u.lb
            inputMi = u.mi
        }
    }

    // Bumped whenever values are loaded into the inputs, so the steppers roll them in.
    var loads by remember { mutableIntStateOf(0) }
    fun fill(s: WorkoutSet) {
        loads++
        weight = if (s.weightKg > 0) u.w(s.weightKg).clean() else ""
        reps = if (s.reps > 0) s.reps.toString() else ""
        dist = if (s.distanceKm > 0) u.d(s.distanceKm).clean() else ""
        mins = if (s.durationSec > 0) (s.durationSec / 60).toString() else ""
        secs = if (s.durationSec > 0) (s.durationSec % 60).toString() else ""
        kcal = if (s.calories > 0) s.calories.toString() else ""
        speed = if (s.speed > 0) u.d(s.speed).clean(1) else ""
        incline = if (s.incline > 0) s.incline.clean(1) else ""
        damper = if (s.damper > 0) s.damper.toString() else ""
        warm = s.warmup
    }

    fun fill(g: Suggestion) {
        loads++
        if (g.weightKg > 0) weight = u.w(g.weightKg).clean()
        if (g.reps > 0) reps = g.reps.toString()
        if (g.distanceKm > 0) dist = u.d(g.distanceKm).clean()
        if (g.durationSec > 0) { mins = (g.durationSec / 60).toString(); secs = (g.durationSec % 60).toString() }
    }

    val suggestion = remember(prevSets, ex.type, step, u.lb, target) {
        suggestNext(prevSets, ex.type, u.toKg(step), target?.reps, target?.topReps)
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
            durationSec = if (ex.type.isTimed) dur else 0,
            calories = if (cardio) kcal.toIntOrNull() ?: 0 else 0,
            speed = if (cardio) speed.toDoubleOrNull()?.let { u.toKm(it) }?.coerceIn(0.0, 100.0) ?: 0.0 else 0.0,
            incline = if (hasIncline) incline.toDoubleOrNull()?.coerceIn(0.0, 40.0) ?: 0.0 else 0.0,
            damper = if (hasDamper) damper.toIntOrNull()?.coerceIn(0, 10) ?: 0 else 0,
            note = note.trim(),
            warmup = warm && ex.type == ExerciseType.WEIGHT_REPS,
        )
    }

    val editing = todays.firstOrNull { it.id == editingId }

    fun stopEditing() { editingId = -1L; note = ""; showNote = false }

    // A set that looks like a typo waits here until the user saves it anyway or goes back to fix it.
    var check by remember { mutableStateOf<String?>(null) }

    fun save(force: Boolean = false) {
        val s = build(editing)
        if (day > today()) { ctx.toast("YOU CAN'T LOG FUTURE WORKOUTS"); return }
        if (s == null) { ctx.toast("ENTER A VALUE FIRST"); return }
        if (!force) setWarning(s, ex.type, working, u)?.let { check = it; return }
        if (editing != null) {
            vm.update(s)
            haptics.confirm()
            stopEditing()
        } else {
            val prevBest = working.maxOfOrNull { prKey(it, ex.type) } ?: 0.0
            beforeSave = todays.mapTo(HashSet()) { it.id }
            val n = todays.size + 1
            // A run or a bike ride isn't followed by a rest between sets, and nor is the first
            // half of a superset: the rest comes after its partner.
            val rests = autoRest && !cardio && !supersetNext && day == today()
            vm.add(s) { takeBack ->
                undo.show("Set $n saved") {
                    takeBack()
                    if (rests) RestTimer.stop()
                    spoken = "Set $n removed"
                }
            }
            note = ""
            showNote = false
            PrintRipple.fire(saveAt)
            val pr = !s.warmup && prKey(s, ex.type) > prevBest + 1e-9
            if (pr) {
                haptics.heavy()
                PrMoment.fire("NEW ALL-TIME BEST")
            } else haptics.confirm()
            spoken = "Set $n saved, ${formatSet(s, ex.type, u)}" + if (pr) ", new all-time best" else ""
            if (rests) { RestTimer.start(ctx, restSec); Hints.used(Hints.AUTO_REST) }
        }
    }

    check?.let { msg ->
        ConfirmDialog("CHECK THIS SET", "$msg Save it anyway?", confirmText = "SAVE", onConfirm = { check = null; save(force = true) }, onDismiss = { check = null })
    }

    val weightStepper: @Composable (Modifier) -> Unit = { m ->
        Stepper(
            "WEIGHT · ${u.wUnit}", weight, { weight = it.decimalInput() },
            onMinus = { weight = ((weight.toDoubleOrNull() ?: 0.0) - step).coerceAtLeast(0.0).clean() },
            onPlus = { weight = ((weight.toDoubleOrNull() ?: 0.0) + step).clean() },
            modifier = m, onPage = true, rollKey = loads,
        )
    }
    val repsStepper: @Composable (Modifier) -> Unit = { m ->
        Stepper(
            "REPS", reps, { reps = it.filter(Char::isDigit) },
            onMinus = { reps = ((reps.toIntOrNull() ?: 0) - 1).coerceAtLeast(0).toString() },
            onPlus = { reps = ((reps.toIntOrNull() ?: 0) + 1).toString() },
            modifier = m, keyboardType = KeyboardType.Number, onPage = true, rollKey = loads,
        )
    }

    // TalkBack hears what saving or undoing did; the node shows nothing.
    Box {
        LiveAnnouncement(spoken)
    LazyColumn(contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin), verticalArrangement = Arrangement.spacedBy(Page.Gap)) {
        if (editing == null && (suggestion != null || target != null)) {
            item {
                SuggestionCard(ex.type, suggestion, todayWorking, target?.sets) { suggestion?.let { fill(it) } }
            }
        }
        // Target sets done: offer the routine's next exercise.
        val t = target
        val n = next
        if (editing == null && t != null && n != null && todayWorking >= t.sets) {
            item(key = "next") {
                PunkButton("NEXT: ${exMap[n.exerciseId]?.name?.uppercase() ?: "…"} ›", { onNext(n.exerciseId) }, Modifier.fillMaxWidth().animateItem())
            }
        }
        // Superset with whatever was logged just before: its rest timer then waits for this one.
        val p = previous
        val prevEx = p?.first?.takeIf { it != ex.id }?.let { exMap[it] }
        if (editing == null && !cardio && prevEx != null) {
            item(key = "superset") {
                val on = p.second
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Switch, onClickLabel = if (on) "Stop the superset" else "Superset with ${prevEx.name}") { haptics.tick(); vm.setSuperset(!on) }
                        .semantics { stateDescription = if (on) "on" else "off" }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(18.dp).border(1.5.dp, Punk.Ink).background(if (on) Punk.Yellow else Punk.Card), contentAlignment = Alignment.Center) {
                        if (on) Text("✓", style = T.chip.copy(color = Punk.Black))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Superset with ${prevEx.name}", style = T.label.onPage(), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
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
                if (cardio) {
                    // Speed as set on the machine; left blank, it's worked out from distance and time.
                    val kmh = speedKmh(u.toKm(dist.toDoubleOrNull() ?: 0.0), (mins.toIntOrNull() ?: 0) * 60 + (secs.toIntOrNull() ?: 0))
                    val speedStep = 0.5
                    val extras = buildList<@Composable (Modifier) -> Unit> {
                        add { m ->
                            Stepper(
                                "SPEED · ${u.sUnit}", speed, { speed = it.decimalInput().take(5) },
                                onMinus = { speed = ((speed.toDoubleOrNull() ?: u.d(kmh)) - speedStep).coerceAtLeast(0.0).clean(1) },
                                onPlus = { speed = ((speed.toDoubleOrNull() ?: u.d(kmh)) + speedStep).clean(1) },
                                modifier = m, placeholder = if (kmh > 0) u.d(kmh).clean(1) else "—", onPage = true,
                                spokenName = "speed",
                            )
                        }
                        if (hasIncline) add { m ->
                            Stepper(
                                "INCLINE · %", incline, { incline = it.decimalInput().take(4) },
                                onMinus = { incline = ((incline.toDoubleOrNull() ?: 0.0) - 0.5).coerceAtLeast(0.0).clean(1) },
                                onPlus = { incline = ((incline.toDoubleOrNull() ?: 0.0) + 0.5).coerceAtMost(40.0).clean(1) },
                                modifier = m, placeholder = "—", onPage = true,
                                spokenName = "incline",
                            )
                        }
                        if (hasDamper) add { m ->
                            Stepper(
                                "DAMPER · 1–10", damper, { damper = it.filter(Char::isDigit).take(2) },
                                onMinus = { damper = ((damper.toIntOrNull() ?: 1) - 1).coerceIn(1, 10).toString() },
                                onPlus = { damper = ((damper.toIntOrNull() ?: 4) + 1).coerceIn(1, 10).toString() },
                                modifier = m, keyboardType = KeyboardType.Number, placeholder = "—", onPage = true,
                                spokenName = "damper",
                            )
                        }
                        add { m ->
                            Stepper(
                                "KCAL · OPTIONAL", kcal, { kcal = it.filter(Char::isDigit).take(5) },
                                onMinus = { kcal = ((kcal.toIntOrNull() ?: 0) - 10).coerceAtLeast(0).toString() },
                                onPlus = { kcal = ((kcal.toIntOrNull() ?: 0) + 10).toString() },
                                modifier = m, keyboardType = KeyboardType.Number, placeholder = "—", onPage = true,
                                spokenName = "calories",
                            )
                        }
                    }
                    extras.chunked(2).forEach { pair ->
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { it(Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    // Pace and speed as you type, worked out from distance and time.
                    if (kmh > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Readout("PACE", "${fmtDuration(u.pace(3600.0 / kmh).toInt())} /${u.dUnit}", Modifier.weight(1f))
                            Readout("SPEED", "${u.d(kmh).clean(1)} ${u.sUnit}", Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (showNote || note.isNotBlank()) {
                    PunkField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "note (optional)")
                    Spacer(Modifier.height(10.dp))
                }
                if (editing != null) {
                    // One clear primary, a hazard-striped delete, and cancel as a plain text action.
                    PunkButton("UPDATE SET", { save() }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PunkButton("DELETE", {
                            haptics.heavy()
                            vm.delete(editing) { restore -> undo.show("Deleted ${formatSet(editing, ex.type, u)}", restore) }
                            stopEditing()
                        }, Modifier.weight(1f), BtnStyle.DANGER)
                        Spacer(Modifier.width(8.dp))
                        TextAction("CANCEL", { stopEditing() }, style = T.chip.copy(textDecoration = TextDecoration.Underline), color = Punk.Ink, description = "Stop editing")
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PunkButton(if (warm) "SAVE WARM-UP" else "SAVE SET", { save() }, Modifier.weight(1f).onGloballyPositioned { saveAt = it.boundsInRoot().center })
                        if (ex.type == ExerciseType.WEIGHT_REPS) WarmupKey(warm) { warm = !warm }
                        if (!showNote && note.isBlank()) {
                            EditKey({ showNote = true }, "Add a note", label = "NOTE")
                        }
                    }
                    // Manual rest start: greyed out while saving a set starts it for you. Only
                    // today: nobody rests between sets they're filling in after the fact.
                    val auto = autoRest && !cardio && !supersetNext
                    if (day == today()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PunkButton(
                            "START REST · ${fmtDuration(restSec)}", { haptics.confirm(); RestTimer.start(ctx, restSec) },
                            Modifier.weight(1f), BtnStyle.SECONDARY, enabled = !auto,
                            description = if (auto) "Rest starts by itself after each set" else "Start the rest timer",
                        )
                    }
                    // Explained until the first auto rest has run; after that you've seen it work.
                    if (auto) OnceHint(Hints.AUTO_REST, "Rest starts by itself after each set. Turn off auto-start in SYS to start it yourself.", Modifier.padding(top = 4.dp))
                    else if (supersetNext && autoRest && !cardio) Text("Superset: rest starts after the next exercise.", style = T.tiny.onPage(), modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        item {
            Column {
                // The session's totals sit in an LED chip beside its label.
                val sum = summarize(todays)
                val totals = when {
                    todays.isEmpty() -> null
                    ex.type == ExerciseType.WEIGHT_REPS -> "${compact(u.w(sum.volume))} ${u.wUnit} · ${sum.reps} reps"
                    cardio -> listOfNotNull(
                        sum.distance.takeIf { it > 0 }?.let { "${u.d(it).clean(2)} ${u.dUnit}" },
                        sum.duration.takeIf { it > 0 }?.let { fmtDuration(it) },
                        todays.sumOf { it.calories }.takeIf { it > 0 }?.let { "$it kcal" },
                    ).joinToString(" · ").ifEmpty { null }
                    else -> null
                }
                SectionLabel("SESSION · ${shortDay(day)}", led = totals)
                PunkCard(Modifier.popOn(PrMoment.count)) {
                    if (todays.isEmpty()) {
                        EmptyLine("No sets logged yet.")
                    } else {
                        val fresh = beforeSave?.let { b -> todays.mapNotNullTo(HashSet()) { it.id.takeIf { id -> id !in b } } }.orEmpty()
                        val labels = setLabels(todays)
                        todays.forEachIndexed { i, s ->
                            key(s.id) {
                                SwipeToDelete({
                                    if (editingId == s.id) stopEditing()
                                    vm.delete(s) { restore -> undo.show("Deleted ${formatSet(s, ex.type, u)}", restore) }
                                }) {
                                    SetRow(
                                        s, ex.type, u,
                                        isBest = s.id == bestId,
                                        first = i == 0,
                                        selected = s.id == editingId,
                                        fresh = s.id in fresh,
                                        label = labels[i],
                                        onClick = {
                                            Hints.used(Hints.EDIT_SET)
                                            if (editingId == s.id) stopEditing()
                                            else { editingId = s.id; fill(s); note = s.note; showNote = s.note.isNotBlank() }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                if (todays.isNotEmpty()) OnceHint(Hints.EDIT_SET, "tap a set to edit it · swipe to delete", Modifier.padding(top = 6.dp))
            }
        }
        if (prevSets.isNotEmpty()) {
            item {
                Column {
                    SectionLabel("LAST TIME · ${shortDay(prevSets.first().epochDay)}", trailing = "tap a set to copy ↑")
                    PunkCard(dim = true) {
                        prevSets.forEachIndexed { i, s -> SetRow(s, ex.type, u, isBest = s.id == bestId, first = i == 0, dim = true, label = "${i + 1}", onClick = { fill(s) }) }
                    }
                }
            }
        }
        item(key = "muscles") { ExerciseMusclePanel(ex, categoryName) }
    }
    }
}

/** W: the next set saves as a warm-up. Yellow when on. */
@Composable
private fun WarmupKey(on: Boolean, onToggle: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        Modifier
            .padding(start = 8.dp)
            .size(Ctl.Height)
            .clickable(role = Role.Switch, onClickLabel = if (on) "Save as a working set" else "Save as a warm-up") { haptics.tick(); onToggle() }
            .semantics { contentDescription = "Warm-up"; stateDescription = if (on) "on" else "off" }
            .inked(fill = if (on) Punk.Yellow else Punk.Card, shadow = if (on) Punk.Ink else Punk.Sel, offset = 2.dp, border = 1.5.dp),
        contentAlignment = Alignment.Center,
    ) { Text("W", style = T.button.copy(color = if (on) Punk.Black else Punk.Ink), modifier = Modifier.clearAndSetSemantics { }) }
}

/** A small LED panel: caption over a value, e.g. PACE 5:50 /km. */
@Composable
private fun Readout(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(Punk.LedBg).border(1.5.dp, Punk.Ink).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(label, style = T.micro.copy(color = Punk.Led.copy(alpha = 0.7f)))
        Text(value, style = T.ledField, maxLines = 1)
    }
}

@Composable
private fun TimeInputs(mins: String, secs: String, onMins: (String) -> Unit, onSecs: (String) -> Unit, modifier: Modifier) {
    Column(modifier) {
        FieldLabel("TIME · MIN : SEC", onPage = true)
        Row(Modifier.fillMaxWidth().inked(fill = Punk.LedBg).height(Ctl.Height), verticalAlignment = Alignment.CenterVertically) {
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

/** One line above the inputs: what to try next, sets done against the routine, and LOAD. */
@Composable
private fun SuggestionCard(type: ExerciseType, s: Suggestion?, doneSets: Int, targetSets: Int?, onLoad: () -> Unit) {
    val u = LocalUnits.current
    PunkCard(dim = true) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = Ctl.Height)) {
            Sticker("NEXT", Punk.Ink, fg = Punk.Paper)
            Spacer(Modifier.width(10.dp))
            Text(s?.let { suggestionText(it, type, u) } ?: "—", style = T.bodyBold, modifier = Modifier.weight(1f))
            if (targetSets != null) {
                Text("$doneSets/$targetSets sets", style = T.tiny.copy(color = if (doneSets >= targetSets) Punk.GreenText else Punk.Muted), modifier = Modifier.padding(end = 8.dp))
            }
            if (s != null) PunkButton("LOAD", onLoad, style = BtnStyle.HIGHLIGHT, compact = true, description = "Load the suggestion into the inputs")
        }
    }
}

private fun suggestionText(s: Suggestion, type: ExerciseType, u: Units): String = when (type) {
    ExerciseType.WEIGHT_REPS -> "${u.w(s.weightKg).clean()} ${u.wUnit} × ${s.reps}"
    ExerciseType.REPS -> "${s.reps} reps"
    ExerciseType.DISTANCE_TIME -> listOfNotNull(
        s.distanceKm.takeIf { it > 0 }?.let { "${u.d(it).clean(2)} ${u.dUnit}" },
        s.durationSec.takeIf { it > 0 }?.let { "in ${fmtDuration(it)}" },
    ).joinToString(" ")
    ExerciseType.TIME -> fmtDuration(s.durationSec)
}
