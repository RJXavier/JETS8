package com.rjxavier.jets8.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.data.BodyWeight
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.charts.ChartSeries
import com.rjxavier.jets8.ui.charts.LineChart
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.BodyViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage
import kotlinx.coroutines.delay
import kotlin.math.abs

internal const val CM_PER_IN = 2.54

/**
 * Body: trend weight, goal and pace, BMI and weekly averages. The weight bar shows only until
 * today's weight is in; after that today is a line at the top you can edit, and any other day
 * is edited from its week.
 */
@Composable
fun BodyScreen() {
    val vm = appViewModel { BodyViewModel(it.repo) }
    // Follow "today" past midnight.
    var t by remember { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); t = today() } }

    val app = rememberApp()
    val setupDone by app.prefs.bodySetup.collectAsState()
    val loaded by vm.entries.collectAsState()
    // Leave the steps only once today's weigh-in is in, so the weight bar doesn't flash up and fold away.
    var finishing by remember { mutableStateOf(false) }
    LaunchedEffect(finishing, loaded) { if (finishing && loaded?.any { it.epochDay == t } == true) app.prefs.setBodySetup(true) }
    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "BODY")
        // Wait for the entries before choosing, so the steps can start from the last weight.
        if (loaded != null) AnimatedContent(
            setupDone,
            transitionSpec = { (fadeIn(Motion.short()) + slideInHorizontally(Motion.short()) { it / 4 }).togetherWith(fadeOut(Motion.quick())) },
            modifier = Modifier.weight(1f),
            label = "bodySetup",
        ) { done ->
            if (done) WeightTab(vm, t)
            else BodySetup(loaded?.lastOrNull()?.weightKg) { kg, cm, goalKg ->
                vm.save(t, kg)
                app.prefs.setHeightCm(cm)
                app.prefs.setGoalKg(goalKg)
                finishing = true
            }
        }
    }
}

/**
 * First visit to Body: today's weight, height, then goal weight, one step at a time. Weight is
 * saved as today's weigh-in; height and goal stay editable in the PROFILE card.
 */
@Composable
private fun BodySetup(lastKg: Double?, onDone: (kg: Double, cm: Double, goalKg: Double?) -> Unit) {
    val u = LocalUnits.current
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var weight by rememberSaveable { mutableStateOf(lastKg?.let { u.w(it).clean(1) }.orEmpty()) }
    var height by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("") }
    BackHandler(step > 0) { step-- }
    fun cm() = height.toDoubleOrNull()?.let { if (u.inch) it * CM_PER_IN else it }
    // A body weight in kg, or null when it's blank or no person could weigh it.
    fun kg(v: String) = v.toDoubleOrNull()?.let { u.toKg(it) }?.takeIf { it in 20.0..400.0 }
    fun next(skipGoal: Boolean = false) {
        when (step) {
            0 -> if (kg(weight) == null) ctx.toast("ENTER YOUR WEIGHT") else step = 1
            1 -> if (cm()?.takeIf { it in 50.0..272.0 } == null) ctx.toast("ENTER YOUR HEIGHT") else {
                if (goal.isEmpty()) goal = weight
                step = 2
            }
            else -> {
                val g = if (skipGoal) null else kg(goal)
                if (!skipGoal && g == null) { ctx.toast("ENTER A GOAL OR SKIP"); return }
                val w = kg(weight); val h = cm()
                if (w == null || h == null) step = 0 else onDone(w, h, g)
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(Page.Margin)) {
        Text("SET UP BODY · STEP ${step + 1} OF 3", style = T.caps.onPage())
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                val fill by animateColorAsState(if (i <= step) Punk.Ink else Punk.Card, Motion.short(), label = "setupStep")
                Box(Modifier.weight(1f).height(8.dp).background(fill).border(1.5.dp, Punk.Ink))
            }
        }
        AnimatedContent(
            step,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.short()) { it / 3 * dir } + fadeIn(Motion.short()))
                    .togetherWith(slideOutHorizontally(Motion.quick()) { -it / 3 * dir } + fadeOut(Motion.quick()))
            },
            label = "setupPage",
        ) { s ->
            val (title, note) = when (s) {
                0 -> "YOUR WEIGHT" to "What does the scale say today? This becomes your first weigh-in."
                1 -> "YOUR HEIGHT" to "Used for your BMI and healthy weight range."
                else -> "GOAL WEIGHT" to "Drawn on your trend, with the date you're on pace to reach it. You can skip this."
            }
            PunkCard(title = title) {
                // Two lines on every step, so the buttons below don't jump between steps.
                Text(note, style = T.body, minLines = 2, modifier = Modifier.padding(bottom = 10.dp))
                when (s) {
                    0 -> Stepper(
                        "WEIGHT · ${u.wUnit.uppercase()}", weight, { weight = it.decimalInput() },
                        // Blank starts from 70 kg, not 0, so the keys are usable without typing.
                        onMinus = { weight = ((weight.toDoubleOrNull() ?: u.w(70.0)) - 0.1).coerceAtLeast(0.0).clean(1) },
                        onPlus = { weight = ((weight.toDoubleOrNull() ?: u.w(70.0)) + 0.1).clean(1) },
                        placeholder = "—",
                        spokenName = "body weight",
                    )
                    1 -> Stepper(
                        if (u.inch) "HEIGHT · IN" else "HEIGHT · CM", height, { height = it.decimalInput() },
                        onMinus = { height = ((height.toDoubleOrNull() ?: if (u.inch) 67.0 else 170.0) - 1).coerceAtLeast(0.0).clean(1) },
                        onPlus = { height = ((height.toDoubleOrNull() ?: if (u.inch) 67.0 else 170.0) + 1).clean(1) },
                        placeholder = "—",
                        spokenName = "height",
                    )
                    else -> Stepper(
                        "GOAL · ${u.wUnit.uppercase()}", goal, { goal = it.decimalInput() },
                        onMinus = { goal = ((goal.toDoubleOrNull() ?: 0.0) - 0.5).coerceAtLeast(0.0).clean(1) },
                        onPlus = { goal = ((goal.toDoubleOrNull() ?: 0.0) + 0.5).clean(1) },
                        spokenName = "goal weight",
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) PunkButton("BACK", { step-- }, Modifier.weight(1f), BtnStyle.SECONDARY)
            else Spacer(Modifier.weight(1f))
            PunkButton(if (step == 2) "FINISH" else "NEXT", { next() }, Modifier.weight(1f))
        }
        if (step == 2) TextAction("SKIP GOAL", { next(skipGoal = true) }, color = Punk.Ink, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
    }
}

@Composable
private fun BodyList(content: LazyListScope.() -> Unit, modifier: Modifier = Modifier) =
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
        verticalArrangement = Arrangement.spacedBy(Page.Gap),
        content = content,
    )

// ───────────────────────── WEIGHT

@Composable
private fun WeightTab(vm: BodyViewModel, t: Long) {
    val app = rememberApp()
    val u = LocalUnits.current
    val undo = LocalUndo.current
    val haptics = rememberHaptics()
    val loaded by vm.entries.collectAsState()
    val entries = loaded.orEmpty()
    val goal by app.prefs.goalKg.collectAsState()
    val heightCm by app.prefs.heightCm.collectAsState()
    var range by rememberSaveable { mutableStateOf(Range.M3) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var goalOpen by remember { mutableStateOf(false) }
    var openWeek by rememberSaveable { mutableStateOf<Long?>(null) }

    val byDay = remember(entries) { entries.associateBy { it.epochDay } }
    val trend = remember(entries) { trendWeight(entries.map { it.epochDay to it.weightKg }) }
    val logged = byDay[t]
    val ctx = LocalContext.current
    // A weigh-in far from the trend waits here until the user saves it anyway or fixes it.
    var check by remember { mutableStateOf<Triple<Long, Double, String>?>(null) }
    fun commit(day: Long, kg: Double) {
        vm.save(day, kg); haptics.confirm(); editing = null
        ctx.toast("SAVED ${u.w(kg).clean(1)} ${u.wUnit}")
    }
    val save = { day: Long, kg: Double ->
        val near = trend.at(day) ?: trend.firstOrNull()?.second
        weighInWarning(kg, near, u)?.let { check = Triple(day, kg, it) } ?: commit(day, kg)
    }

    Column(Modifier.fillMaxSize()) {
        BodyList({
            if (logged != null) item(key = "today") {
                if (editing == t) WeightEditor(t, logged.weightKg, { save(t, it) }, { editing = null })
                else TodayLine(logged.weightKg) { editing = t }
            }
            if (entries.isEmpty()) {
                if (loaded != null) item { EmptyState("NO ENTRIES", "Weigh in below. A trend line, weekly averages and your goal pace build up from there.") }
                item(key = "profile") { ProfileCard() }
                return@BodyList
            }
            item(key = "tile") { WeightTile(trend, logged, goal, t) { goalOpen = true } }
            item(key = "bmi") { BmiCard(trend, heightCm, goal, t) }
            item(key = "trend") { TrendCard(entries, trend, goal, range, t) { range = it } }
            item(key = "weeks") {
                WeeksCard(byDay, goal, t, openWeek, { openWeek = if (openWeek == it) null else it }, editing, { editing = it }, { day, kg -> save(day, kg) }) { e ->
                    haptics.heavy()
                    vm.delete(e) { restore -> undo.show("Deleted ${shortDay(e.epochDay)} entry", restore) }
                }
            }
            item(key = "profile") { ProfileCard() }
        }, Modifier.weight(1f))

        // The bar is only needed until today is in; then it folds away and EDIT takes over.
        androidx.compose.animation.AnimatedVisibility(logged == null && loaded != null) {
            WeightBar(t, entries.lastOrNull()?.weightKg) { day, kg -> save(day, kg) }
        }
    }

    if (goalOpen) GoalDialog(goal, entries.lastOrNull()?.weightKg, { goalOpen = false }) { app.prefs.setGoalKg(it); goalOpen = false }
    check?.let { (day, kg, msg) ->
        ConfirmDialog("CHECK THIS WEIGHT", "$msg Save it anyway?", confirmText = "SAVE", onConfirm = { check = null; commit(day, kg) }, onDismiss = { check = null })
    }
}

/** Today's weight once logged: one line with an EDIT key. */
@Composable
private fun TodayLine(kg: Double, onEdit: () -> Unit) {
    val u = LocalUnits.current
    Row(Modifier.fillMaxWidth().inked().padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("TODAY · ${shortDay(today())}", style = T.caps.copy(color = Punk.Ink))
            Text("✓ logged", style = T.tiny.copy(color = Punk.GreenText, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        }
        LedChip(u.w(kg).clean(1), fontSize = 22)
        Text(" ${u.wUnit}", style = T.tiny)
        EditKey(onEdit, "Edit today's weight", label = "EDIT")
    }
}

/** A day's weight opened for editing in place: stepper, CANCEL and SAVE. */
@Composable
private fun WeightEditor(day: Long, kg: Double?, onSave: (Double) -> Unit, onCancel: () -> Unit) {
    val u = LocalUnits.current
    val ctx = LocalContext.current
    var text by rememberSaveable(day) { mutableStateOf(kg?.let { u.w(it).clean(1) }.orEmpty()) }
    Column(Modifier.fillMaxWidth().inked().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${relativeDay(day)} · ${shortDay(day)}", style = T.title, modifier = Modifier.weight(1f))
            if (kg != null) Text("was ${u.w(kg).clean(1)}", style = T.tiny)
        }
        Spacer(Modifier.height(8.dp))
        Stepper(
            "", text, { text = it.decimalInput() },
            onMinus = { text = ((text.toDoubleOrNull() ?: 0.0) - 0.1).coerceAtLeast(0.0).clean(1) },
            onPlus = { text = ((text.toDoubleOrNull() ?: 0.0) + 0.1).clean(1) },
            spokenName = "body weight",
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PunkButton("CANCEL", onCancel, Modifier.weight(1f), BtnStyle.SECONDARY)
            PunkButton("SAVE", {
                val v = text.toDoubleOrNull()
                if (v == null || v <= 0) ctx.toast("ENTER A WEIGHT") else onSave(u.toKg(v))
            }, Modifier.weight(1f))
        }
    }
}

/** The weight bar pinned above the tabs, until today's weight is saved. Arrows pick an earlier day. */
@Composable
private fun WeightBar(t: Long, lastKg: Double?, onSave: (Long, Double) -> Unit) {
    val u = LocalUnits.current
    val ctx = LocalContext.current
    var day by rememberSaveable { mutableLongStateOf(t) }
    LaunchedEffect(t) { if (day > t) day = t }
    var input by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(lastKg, u.lb) { if (input.isEmpty() && lastKg != null) input = u.w(lastKg).clean(1) }
    Column(Modifier.fillMaxWidth().background(Punk.Screen)) {
        InkLine()
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextAction("‹", { day -= 1 }, style = T.head, color = Punk.Ink, description = "Previous day")
            AnimatedContent(
                targetState = day,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(Motion.short()) { it / 3 * dir } + fadeIn(Motion.short()))
                        .togetherWith(slideOutHorizontally(Motion.quick()) { -it / 3 * dir } + fadeOut(Motion.quick()))
                },
                modifier = Modifier.weight(1f),
                label = "bodyDay",
            ) { d -> Text("${relativeDay(d)} · ${shortDay(d)}", style = T.caps.copy(color = Punk.Ink), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            TextAction("›", { if (day < t) day += 1 }, style = T.head, color = if (day < t) Punk.Ink else Punk.Quiet, description = "Next day")
        }
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Stepper(
                "", input, { input = it.decimalInput() },
                onMinus = { input = ((input.toDoubleOrNull() ?: 0.0) - 0.1).coerceAtLeast(0.0).clean(1) },
                onPlus = { input = ((input.toDoubleOrNull() ?: 0.0) + 0.1).clean(1) },
                modifier = Modifier.weight(1f),
                spokenName = "body weight",
            )
            Spacer(Modifier.width(8.dp))
            PunkButton("SAVE", {
                val v = input.toDoubleOrNull()
                if (v == null || v <= 0) ctx.toast("ENTER A WEIGHT")
                else { onSave(day, u.toKg(v)); day = t }
            }, Modifier.width(92.dp))
        }
    }
}

/** The BMI scale's ends and band edges: under 18.5, healthy to 25, over to 30, then obese. */
private const val BMI_LO = 15.0
private const val BMI_HI = 35.0
private val BMI_EDGES = listOf(18.5, 25.0, 30.0)

private fun bmiColor(b: Double): Color = when {
    b < 18.5 -> Punk.Blue
    b < 25.0 -> Punk.Green
    b < 30.0 -> Punk.Yellow
    else -> Punk.Red
}

/**
 * BMI from trend weight (so one heavy day doesn't flip the band), on a coloured scale with
 * where you were three months ago and where your goal lands, then the healthy weight range for
 * your height. Needs height from the PROFILE card.
 */
@Composable
private fun BmiCard(trend: List<Pair<Long, Double>>, heightCm: Double, goal: Double?, t: Long) {
    val u = LocalUnits.current
    val now = trend.last().second
    val b = bmi(now, heightCm)
    PunkCard(title = "BMI", trailing = { Text("height-corrected", style = T.tiny) }) {
        if (b == null) {
            EmptyLine("Set your height in PROFILE below to see your BMI.")
            return@PunkCard
        }
        val then = trend.at(t - 90)?.takeIf { trend.first().first <= t - 90 }?.let { bmi(it, heightCm) }
        val atGoal = goal?.let { bmi(it, heightCm) }
        Row(Modifier.padding(top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(b.clean(1), style = T.display.copy(fontSize = 34.sp))
            Spacer(Modifier.width(10.dp))
            Sticker(bmiCategory(b), bmiColor(b))
            Spacer(Modifier.weight(1f))
            classicBmi(now, heightCm)?.let { Text("classic ${it.clean(1)}", style = T.tiny) }
        }
        BmiScale(b, then, atGoal)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ScaleKey("now") { drawPath(markerDown(size.width / 2, size.height, size.width), Punk.Ink) }
            if (then != null) ScaleKey("3 months ago") { drawPath(markerDown(size.width / 2, size.height, size.width), Punk.Ink, style = Stroke(1.5.dp.toPx())) }
            if (atGoal != null) ScaleKey("goal") { drawPath(markerUp(size.width / 2, 0f, size.width), Punk.Ink) }
        }
        Hairline(Modifier.padding(vertical = 10.dp))
        val (lo, hi) = healthyRange(heightCm)
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("HEALTHY WEIGHT", style = T.micro)
                Text("${u.w(lo).clean(0)}–${u.w(hi).clean(0)} ${u.wUnit}", style = T.bodyBold)
            }
            Column(Modifier.weight(1f)) {
                Text("AT GOAL", style = T.micro)
                Text(atGoal?.let { "${it.clean(1)} · ${bmiCategory(it).lowercase()}" } ?: "no goal set", style = T.bodyBold)
            }
        }
    }
}

/** A triangle pointing down onto the bar, its tip at ([x], [tipY]). */
private fun markerDown(x: Float, tipY: Float, w: Float) = Path().apply {
    moveTo(x, tipY); lineTo(x - w / 2, tipY - w * 0.8f); lineTo(x + w / 2, tipY - w * 0.8f); close()
}

/** A triangle pointing up at the bar, its tip at ([x], [tipY]). */
private fun markerUp(x: Float, tipY: Float, w: Float) = Path().apply {
    moveTo(x, tipY); lineTo(x - w / 2, tipY + w * 0.8f); lineTo(x + w / 2, tipY + w * 0.8f); close()
}

@Composable
private fun ScaleKey(label: String, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp, 9.dp), onDraw = draw)
        Spacer(Modifier.width(5.dp))
        Text(label, style = T.tiny)
    }
}

/**
 * The BMI bands as one bar from 15 to 35: blue, green, yellow, red. A solid marker above shows
 * now, a hollow one where you were three months ago, and one below where your goal lands.
 */
@Composable
private fun BmiScale(now: Double, then: Double?, goal: Double?) {
    val ink = Punk.Ink
    val card = Punk.Card
    fun f(v: Double) = ((v.coerceIn(BMI_LO, BMI_HI) - BMI_LO) / (BMI_HI - BMI_LO)).toFloat()
    val spoken = "BMI ${now.clean(1)}, ${bmiCategory(now).lowercase()}" +
        (then?.let { ", ${it.clean(1)} three months ago" } ?: "") + (goal?.let { ", ${it.clean(1)} at goal" } ?: "")
    Column(Modifier.fillMaxWidth().semantics { contentDescription = spoken }) {
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
            val m = 12.dp.toPx() // marker width
            // Room for two markers stacked above the bar, for when then and now nearly meet.
            val top = m * 1.6f + 4.dp.toPx()
            val barH = 18.dp.toPx()
            val bands = listOf(BMI_LO) + BMI_EDGES + BMI_HI
            for (i in 0 until bands.size - 1) {
                val x0 = size.width * f(bands[i]); val x1 = size.width * f(bands[i + 1])
                drawRect(bmiColor((bands[i] + bands[i + 1]) / 2), Offset(x0, top), androidx.compose.ui.geometry.Size(x1 - x0, barH))
                if (i > 0) drawLine(ink, Offset(x0, top), Offset(x0, top + barH), 1.5.dp.toPx())
            }
            drawRect(ink, Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, barH), style = Stroke(1.5.dp.toPx()))
            // Now: a marker above and a line through the bar, haloed so it reads on every colour.
            val x = size.width * f(now)
            then?.let {
                val tx = size.width * f(it)
                val tip = if (abs(tx - x) < m) top - m * 0.8f - 4.dp.toPx() else top - 2.dp.toPx()
                drawPath(markerDown(tx, tip, m), ink, style = Stroke(1.5.dp.toPx()))
            }
            drawLine(card, Offset(x, top), Offset(x, top + barH), 5.dp.toPx())
            drawLine(ink, Offset(x, top), Offset(x, top + barH), 2.5.dp.toPx())
            drawPath(markerDown(x, top - 2.dp.toPx(), m), ink)
            goal?.let { drawPath(markerUp(size.width * f(it), top + barH + 2.dp.toPx(), m), ink) }
        }
        // The band edges under the bar, each centred on its line.
        BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp)) {
            for (e in BMI_EDGES) Text(
                e.clean(1), style = T.tiny, textAlign = TextAlign.Center,
                modifier = Modifier.width(32.dp).offset(x = maxWidth * f(e) - 16.dp),
            )
        }
    }
}

/** Trend weight, this week's change, the goal and when the trend reaches it. */
@Composable
private fun WeightTile(trend: List<Pair<Long, Double>>, logged: BodyWeight?, goal: Double?, t: Long, onGoal: () -> Unit) {
    val u = LocalUnits.current
    val now = trend.last().second
    val week = now - (trend.at(t - 7) ?: trend.first().second)
    val pace = weeklyPace(trend, t)
    // Green when the week moved towards the goal, red when away; plain without a goal.
    val toward = goal?.takeIf { abs(week) >= 0.05 }?.let { (it - now) * week > 0 }
    val days = goal?.let { daysToGoal(now, it, pace) }
    val start = trend.at(t - 90) ?: trend.first().second
    // How much of the gap three months ago has closed. Drifting further away than you started
    // empties the bar, so it agrees with the "to go" under it.
    val progress = goal?.let { g ->
        val gap = abs(now - g)
        val base = maxOf(abs(start - g), gap)
        if (base < 0.05) 1f else (1 - gap / base).toFloat()
    }
    // One row: trend, this week, goal. The goal note carries the projected date when there is one.
    SectionedTile(listOf(listOf(
        TileCell("TREND", u.w(now).clean(1), u.wUnit, if (logged != null) "scale ${u.w(logged.weightKg).clean(1)}" else "weigh in", weight = 1.15f, dark = true),
        TileCell("WEEK", if (abs(week) < 0.05) "±0" else signed(u.w(now) - u.w(now - week)), u.wUnit, when (toward) { true -> "toward"; false -> "away"; null -> "vs 7 days" },
            when (toward) { true -> Punk.GreenText; false -> Punk.RedText; null -> Punk.Muted }),
        if (goal == null) TileCell("GOAL", "—", "", "tap to set", onClickLabel = "Set goal", onClick = onGoal)
        else TileCell(
            "GOAL", u.w(goal).clean(1), u.wUnit,
            when { abs(now - goal) < 0.05 || days == 0L -> "reached ✓"; days != null -> "by ${shortDay(t + days).lowercase()}"; else -> "${abs(u.w(now) - u.w(goal)).clean(1)} to go" },
            progress = progress, onClickLabel = "Change goal", onClick = onGoal,
        ),
    )))
}

@Composable
private fun TrendCard(entries: List<BodyWeight>, trend: List<Pair<Long, Double>>, goal: Double?, range: Range, t: Long, onRange: (Range) -> Unit) {
    val u = LocalUnits.current
    val shown = entries.filter { range.includes(it.epochDay, t) }
    val tr = trend.filter { range.includes(it.first, t) }
    PunkCard(title = "TREND", trailing = {
        Box(Modifier.weight(2f)) { ChipRow(Range.entries.map { it.label }, range.ordinal) { onRange(Range.entries[it]) } }
    }) {
        val from = (shown.firstOrNull()?.epochDay ?: t).toDouble()
        val series = buildList {
            // Plotted in the shown unit, so the axis ticks land on round lb or kg.
            add(ChartSeries(shown.map { it.epochDay.toDouble() to u.w(it.weightKg) }, Punk.Quiet, "SCALE"))
            add(ChartSeries(tr.map { it.first.toDouble() to u.w(it.second) }, Punk.Led, "TREND"))
            if (goal != null) add(ChartSeries(listOf(from to u.w(goal), t.toDouble() to u.w(goal)), Punk.Green, "GOAL"))
        }
        LineChart(
            series = series,
            xLabel = { shortDay(it.toLong()) },
            yLabel = { it.clean(1) },
            readout = { s, p -> "${s.label} · ${shortDay(p.first.toLong())} · ${p.second.clean(1)} ${u.wUnit}" },
            height = 150.dp,
        )
        if (tr.size >= 2) LedChip("TREND ${signed(u.w(tr.last().second) - u.w(tr.first().second))} ${u.wUnit} · ${range.label}", Modifier.padding(vertical = 6.dp))
    }
}

/** Monday of [day]'s week. Epoch day 0 was a Thursday. */
private fun weekStart(day: Long) = day - Math.floorMod(day + 3, 7L)

/**
 * Weekly averages, newest first. Open a week to see its days: edit or delete any of them,
 * or add a day that was missed.
 */
@Composable
private fun WeeksCard(
    byDay: Map<Long, BodyWeight>,
    goal: Double?,
    t: Long,
    open: Long?,
    onOpen: (Long) -> Unit,
    editing: Long?,
    onEdit: (Long?) -> Unit,
    onSave: (Long, Double) -> Unit,
    onDelete: (BodyWeight) -> Unit,
) {
    val u = LocalUnits.current
    var shown by rememberSaveable { mutableIntStateOf(6) }
    val weeks = remember(byDay) { byDay.values.groupBy { weekStart(it.epochDay) }.toSortedMap(compareByDescending { it }).toList() }
    var folded by rememberSaveable { mutableStateOf(true) }
    PunkCard(title = "WEEKS", trailing = {
        if (!folded) Text("avg · change · weigh-ins", style = T.tiny.copy(color = Punk.Muted))
        FoldKey(!folded, { folded = !folded }, "weeks")
    }) {
        if (folded) {
            // Folded: this week in one line.
            val wk = weeks.firstOrNull()
            Text(
                if (wk == null) "no weigh-ins yet" else "WK ${shortDay(wk.first).lowercase()} · avg ${u.w(wk.second.map { it.weightKg }.average()).clean(1)} ${u.wUnit} · ${wk.second.size} weigh-in${if (wk.second.size == 1) "" else "s"} · ${weeks.size} week${if (weeks.size == 1) "" else "s"}",
                style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 4.dp),
            )
            return@PunkCard
        }
        weeks.take(shown).forEachIndexed { i, (start, days) ->
            if (i > 0) Hairline()
            val avg = days.map { it.weightKg }.average()
            val prev = weeks.getOrNull(i + 1)?.second?.map { it.weightKg }?.average()
            val isOpen = open == start
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (isOpen) "Close week" else "Open week") { onOpen(start) }.padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("WK ${shortDay(start)}", style = if (i == 0) T.bodyBold else T.body, modifier = Modifier.weight(1f))
                Text(u.w(avg).clean(1), style = T.bodyBold)
                Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) {
                    // Green when the week moved towards the goal, red when away; plain without one.
                    if (prev != null && abs(avg - prev) >= 0.05) DeltaSticker(
                        signed(u.w(avg) - u.w(prev)),
                        goal?.let { if ((it - prev) * (avg - prev) > 0) Punk.Green else Punk.Red } ?: Punk.Faint,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("●".repeat(days.size.coerceAtMost(7)) + "○".repeat((7 - days.size).coerceAtLeast(0)), style = T.tiny.copy(color = Punk.Ink))
                InkIcon(if (isOpen) Glyph.UP else Glyph.DOWN, Punk.Muted, 14.dp, Modifier.padding(start = 6.dp))
            }
            if (isOpen) WeekDays(start, byDay, t, editing, onEdit, onSave, onDelete)
        }
        if (weeks.size > shown) TextAction("SHOW MORE WEEKS", { shown += 8 }, color = Punk.Ink)
    }
}

/** A week's seven days (up to today): logged ones can be edited or deleted, missed ones added. */
@Composable
private fun WeekDays(
    start: Long, byDay: Map<Long, BodyWeight>, t: Long, editing: Long?,
    onEdit: (Long?) -> Unit, onSave: (Long, Double) -> Unit, onDelete: (BodyWeight) -> Unit,
) {
    val u = LocalUnits.current
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).background(Punk.PaperDim).dashedBorder().padding(horizontal = 8.dp)) {
        ((start + 6).coerceAtMost(t) downTo start).forEachIndexed { j, d ->
            if (j > 0) Hairline()
            val e = byDay[d]
            if (editing == d) {
                Box(Modifier.padding(vertical = 6.dp)) { WeightEditor(d, e?.weightKg, { onSave(d, it) }, { onEdit(null) }) }
                return@forEachIndexed
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(dayLabel(d), style = T.tiny.copy(color = if (e != null) Punk.Ink else Punk.Muted), modifier = Modifier.weight(1f))
                if (e != null) {
                    Text("${u.w(e.weightKg).clean(1)}", style = T.bodyBold)
                    EditKey({ onEdit(d) }, "Edit ${dayLabel(d)}")
                    Box(
                        Modifier.size(32.dp).clickable(role = Role.Button) { onDelete(e) }.semantics { contentDescription = "Delete ${dayLabel(d)} entry" },
                        contentAlignment = Alignment.Center,
                    ) { InkIcon(Glyph.CLOSE, Punk.Muted, 16.dp) }
                } else {
                    TextAction("+ ADD", { onEdit(d) }, color = Punk.Ink, description = "Add ${dayLabel(d)}")
                }
            }
        }
    }
}

/** Height and goal weight, set in the first-visit steps and edited here: height gives BMI, the goal is drawn on the trend. */
@Composable
private fun ProfileCard() {
    val app = rememberApp()
    val u = LocalUnits.current
    val heightCm by app.prefs.heightCm.collectAsState()
    val goalKg by app.prefs.goalKg.collectAsState()
    val latest = app.repo.bodyWeights.collectAsState(emptyList()).value.lastOrNull()

    fun shownHeight(cm: Double) = if (cm <= 0) "" else if (u.inch) (cm / CM_PER_IN).clean(1) else cm.clean(1)
    var height by remember(u.inch) { mutableStateOf(shownHeight(heightCm)) }
    fun commitHeight(v: String) {
        height = v
        val n = v.toDoubleOrNull() ?: return
        val cm = if (u.inch) n * CM_PER_IN else n
        if (cm in 50.0..272.0) app.prefs.setHeightCm(cm)
    }
    fun stepHeight(dir: Int) {
        val base = if (heightCm > 0) heightCm else 170.0
        val cm = (base + dir * if (u.inch) CM_PER_IN else 1.0).coerceIn(50.0, 272.0)
        app.prefs.setHeightCm(cm)
        height = shownHeight(cm)
    }
    var goal by remember(u.lb) { mutableStateOf(goalKg?.let { u.w(it).clean(1) }.orEmpty()) }
    fun commitGoal(v: String) {
        goal = v
        val n = v.toDoubleOrNull()
        app.prefs.setGoalKg(n?.takeIf { it > 0 }?.let { u.toKg(it) })
    }

    PunkCard(title = "PROFILE") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper(
                if (u.inch) "HEIGHT · IN" else "HEIGHT · CM", height, { commitHeight(it.decimalInput()) },
                // Step the stored height by exactly one unit, so +1 then −1 in inches lands back where it was.
                onMinus = { stepHeight(-1) },
                onPlus = { stepHeight(1) },
                modifier = Modifier.weight(1f),
            )
            Stepper(
                "GOAL · ${u.wUnit.uppercase()}", goal, { commitGoal(it.decimalInput()) },
                onMinus = { commitGoal(((goal.toDoubleOrNull() ?: latest?.let { u.w(it.weightKg) } ?: 0.0) - 0.5).coerceAtLeast(0.0).clean(1)) },
                onPlus = { commitGoal(((goal.toDoubleOrNull() ?: latest?.let { u.w(it.weightKg) } ?: 0.0) + 0.5).clean(1)) },
                modifier = Modifier.weight(1f),
                placeholder = "—",
                spokenName = "goal weight",
            )
        }
    }
}

@Composable
private fun GoalDialog(goal: Double?, lastKg: Double?, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    val u = LocalUnits.current
    var text by remember { mutableStateOf((goal ?: lastKg)?.let { u.w(it).clean(1) }.orEmpty()) }
    PunkDialog("GOAL WEIGHT", onDismiss) {
        Stepper(
            "GOAL · ${u.wUnit.uppercase()}", text, { text = it.decimalInput() },
            onMinus = { text = ((text.toDoubleOrNull() ?: 0.0) - 0.5).coerceAtLeast(0.0).clean(1) },
            onPlus = { text = ((text.toDoubleOrNull() ?: 0.0) + 0.5).clean(1) },
        )
        Text("Drawn on the trend chart. ON PACE FOR uses your last four weeks of trend.", style = T.tiny, modifier = Modifier.padding(vertical = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PunkButton(if (goal != null) "NO GOAL" else "CANCEL", { if (goal != null) onSave(null) else onDismiss() }, Modifier.weight(1f), BtnStyle.SECONDARY)
            PunkButton("SAVE", { text.toDoubleOrNull()?.takeIf { it > 0 }?.let { onSave(u.toKg(it)) } }, Modifier.weight(1f))
        }
    }
}
