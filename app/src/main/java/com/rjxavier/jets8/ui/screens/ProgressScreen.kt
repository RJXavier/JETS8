package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.charts.BarChart
import com.rjxavier.jets8.ui.charts.ChartSeries
import com.rjxavier.jets8.ui.charts.LineChart
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.StatsData
import com.rjxavier.jets8.ui.state.StatsViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor
@Composable
fun ProgressScreen() {
    val vm = appViewModel { StatsViewModel(it.repo) }
    val u = LocalUnits.current
    val loaded by vm.data.collectAsState()
    val exMap by vm.library.exercises.collectAsState()
    val categories by vm.library.categories.collectAsState()
    val counts by vm.counts.collectAsState()
    val trained = remember(exMap, counts) {
        exMap.values.filter { (counts[it.id] ?: 0) > 0 }.sortedByDescending { counts[it.id] ?: 0 }
    }

    var mode by rememberSaveable { mutableIntStateOf(0) }
    var exA by rememberSaveable { mutableLongStateOf(-1L) }
    var exB by rememberSaveable { mutableLongStateOf(-1L) }
    var picking by remember { mutableIntStateOf(0) } // 0 = closed, 1 = A, 2 = B

    LaunchedEffect(trained) {
        if (exMap[exA] == null || counts[exA] == null) exA = trained.firstOrNull()?.id ?: -1L
        if (exMap[exB] == null || counts[exB] == null) exB = trained.firstOrNull { it.id != exA }?.id ?: -1L
    }

    var side by rememberSaveable { mutableIntStateOf(0) } // 0 = training, 1 = strength, 2 = cardio
    val a = exMap[exA]
    val b = exMap[exB]
    val setsA by remember(a?.id) { a?.let { vm.setsFor(it.id) } ?: flowOf(emptyList()) }.collectAsState(emptyList())
    val setsB by remember(b?.id) { b?.let { vm.setsFor(it.id) } ?: flowOf(emptyList()) }.collectAsState(emptyList())

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "STATS")
        val data = loaded ?: return@Column
        if (data.trainedDays.isEmpty()) {
            EmptyState("NO SIGNAL", "Log some workouts and your progress, comparisons and graphs will appear here.")
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
            verticalArrangement = Arrangement.spacedBy(Page.Gap),
        ) {
            item(key = "side") { Segmented(listOf("TRAINING", "STRENGTH", "CARDIO"), side) { side = it } }
            if (side == 2) {
                item(key = "cardio") { CardioPanel(data, exMap, categories) }
                return@LazyColumn
            }
            // TRAINING: how much and how often. STRENGTH: how strong, lift by lift.
            if (side == 0) {
                item(key = "overview") { OverviewPanel(data, u) }
                item(key = "weekly") { WeeklyPanel(data, u) }
                item(key = "split") { SplitPanel(data.recent, exMap, categories) }
                item(key = "muscles") { WeekMusclePanel(data.recent, exMap, categories) }
                return@LazyColumn
            }
            item(key = "strength") { StrengthPanel(data.recent, exMap) }
            run {
                item(key = "pickers") {
                    Column(Modifier.animateItem()) {
                        SectionLabel("EXERCISE ANALYSIS")
                        Segmented(listOf("SINGLE", "VS EXERCISE", "VS PERIOD"), mode) { mode = it }
                        Spacer(Modifier.height(Page.Gap))
                        SelectorBox(if (mode == 1) "EXERCISE A" else "EXERCISE", a?.name ?: "Select…", Punk.Led) { picking = 1 }
                        AnimatedVisibility(
                            visible = mode == 1,
                            enter = expandVertically(Motion.medium()) + fadeIn(Motion.medium()),
                            exit = shrinkVertically(Motion.short()) + fadeOut(Motion.short()),
                        ) {
                            Column {
                                Spacer(Modifier.height(6.dp))
                                SelectorBox("EXERCISE B", b?.name ?: "Select…", Punk.Pink) { picking = 2 }
                            }
                        }
                    }
                }
                if (a != null) {
                    item(key = "analysis") {
                        // Switching between SINGLE, VS EXERCISE and VS PERIOD cross-fades the card.
                        AnimatedContent(
                            targetState = mode,
                            transitionSpec = { fadeIn(Motion.medium()).togetherWith(fadeOut(Motion.quick())) },
                            modifier = Modifier.animateItem(),
                            label = "analysis",
                        ) { m ->
                            when (m) {
                                0 -> ExerciseProgressChart(a, setsA)
                                1 -> {
                                    if (b != null) VsExercisePanel(a, b, setsA, setsB)
                                    else PunkCard(title = "A VS B") { EmptyLine("Select a second exercise to compare.") }
                                }
                                else -> VsPeriodPanel(a, setsA)
                            }
                        }
                    }
                }
            }
            item(key = "year") { YearPanel(exMap) }
        }
    }

    if (picking != 0) {
        ExerciseSelectDialog(trained, counts, onDismiss = { picking = 0 }) { id ->
            if (picking == 1) exA = id else exB = id
            picking = 0
        }
    }
}

// ───────────────────────── overview

@Composable
private fun OverviewPanel(data: StatsData, u: Units) {
    val t = today()
    val all = data.recent
    val days = remember(all) { all.map { it.epochDay }.toHashSet() }
    val s30 = days.count { it > t - 30 }
    val p30 = days.count { it > t - 60 && it <= t - 30 }
    val last30 = all.filter { it.epochDay > t - 30 }
    val prev30 = all.filter { it.epochDay > t - 60 && it.epochDay <= t - 30 }
    val v30 = last30.sumOf { it.weightKg * it.reps }
    val vp = prev30.sumOf { it.weightKg * it.reps }
    val (d1, c1) = deltaText(s30.toDouble(), p30.toDouble())
    val (d2, c2) = deltaText(v30, vp)
    val (d3, c3) = deltaText(last30.size.toDouble(), prev30.size.toDouble())
    val streak = data.streak
    val streakNote = when {
        streak == 0 -> "—"
        streak >= data.bestStreak -> "best yet"
        else -> "best ${data.bestStreak}"
    }

    // One tile, split into sections: volume and sessions lead, the streak sits dark below.
    SectionedTile(
        listOf(
            listOf(
                TileCell("VOLUME · 30D", compact(u.w(v30)), u.wUnit, d2, c2, weight = 1.35f),
                TileCell("SESSIONS · 30D", "$s30", "", d1, c1),
            ),
            listOf(
                TileCell("STREAK", "$streak", if (streak == 1) "wk" else "wks", streakNote, dark = true),
                TileCell("SETS · 30D", "${last30.size}", "", d3, c3),
                TileCell("ALL TIME", "${data.trainedDays.size}", "days"),
            ),
        ),
    )
}

@Composable
private fun WeeklyPanel(data: StatsData, u: Units) {
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val t = today()
    val weeks = remember(t) { val cur = weekStart(t); (11 downTo 0).map { cur - it * 7L } }
    val byWeek = data.byWeek
    val values = weeks.map { w ->
        val s = byWeek[w].orEmpty()
        when (metric) {
            0 -> u.w(s.sumOf { it.weightKg * it.reps })
            1 -> s.map { it.epochDay }.distinct().size.toDouble()
            else -> s.size.toDouble()
        }
    }
    PunkCard(title = "WEEKLY · 12 WEEKS") {
        Spacer(Modifier.height(4.dp))
        BarChart(
            values = values,
            labels = weeks.map { "wk " + shortDay(it).lowercase().replaceFirstChar { c -> c.uppercase() } },
            valueLabel = {
                when (metric) {
                    0 -> "${compact(it)} ${u.wUnit}"
                    else -> it.clean(0)
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        // The metric switch sits under the chart it drives; cardio has its own side of the page.
        Segmented(listOf("VOLUME", "SESSIONS", "SETS"), metric) { metric = it }
        Spacer(Modifier.height(6.dp))
    }
}

/** Sets per category over 30 days as one stacked bar with a legend. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitPanel(all: List<WorkoutSet>, exMap: Map<Long, Exercise>, categories: List<Category>) {
    val t = today()
    val split = remember(all, exMap) {
        all.filter { it.epochDay > t - 30 }
            .groupBy { exMap[it.exerciseId]?.categoryId ?: -1L }
            .mapValues { it.value.size }
            .entries.sortedByDescending { it.value }
    }
    PunkCard(title = "SPLIT · 30 DAYS", trailing = { Text(split.sumOf { it.value }.let { "$it ${if (it == 1) "set" else "sets"}" }, style = T.tiny.copy(color = Punk.Muted)) }) {
        if (split.isEmpty()) {
            EmptyLine("No sets logged in the last 30 days.")
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).height(20.dp).border(2.dp, Punk.Ink)) {
                // Segments sweep in one after another, 80 ms apart.
                split.forEachIndexed { i, e ->
                    val sweep = remember(split) { Animatable(0f) }
                    LaunchedEffect(split) { delay(i * 80L); sweep.animateTo(1f, Motion.glide()) }
                    Box(
                        Modifier
                            .weight(e.value.toFloat())
                            .fillMaxHeight()
                            .graphicsLayer { scaleX = sweep.value; transformOrigin = TransformOrigin(0f, 0.5f) }
                            .background(catColor(e.key)),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            // Two columns, counts on the right, so the numbers line up.
            split.chunked(2).forEach { pair ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    pair.forEachIndexed { j, e ->
                        if (j == 1) Spacer(Modifier.width(14.dp))
                        val name = categories.firstOrNull { it.id == e.key }?.name ?: "Other"
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            CategoryBar(catColor(e.key), 14.dp)
                            Text(" ${name.lowercase()}", style = T.tiny.copy(color = Punk.Ink), modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${e.value}", style = T.tiny.copy(color = Punk.Ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                        }
                    }
                    if (pair.size == 1) { Spacer(Modifier.width(14.dp)); Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

// ───────────────────────── comparisons

@Composable
private fun VsExercisePanel(a: Exercise, b: Exercise, setsA: List<WorkoutSet>, setsB: List<WorkoutSet>) {
    val u = LocalUnits.current
    val common = remember(a.type, b.type, setsA, setsB) { metricsFor(a.type, setsA).filter { it in metricsFor(b.type, setsB) } }
    if (common.isEmpty()) {
        PunkCard(title = "INCOMPATIBLE SIGNALS") {
            Text("${a.name} and ${b.name} track different kinds of data (${a.type.label} vs ${b.type.label}), so they can't share a chart.", style = T.body.copy(color = Punk.Muted))
        }
        return
    }
    var metric by remember(a.id, b.id) { mutableStateOf(common.first()) }
    var range by rememberSaveable { mutableStateOf(Range.M6) }
    val t = today()
    val fa = setsA.filter { range.includes(it.epochDay, t) }
    val fb = setsB.filter { range.includes(it.epochDay, t) }
    val pa = dailySeries(fa, metric)
    val pb = dailySeries(fb, metric)

    PunkCard(title = "A VS B · ${metric.label} · ${range.long}") {
        ChipRow(common.map { it.label }, common.indexOf(metric)) { metric = common[it] }
        Spacer(Modifier.height(10.dp))
        LineChart(
            series = listOf(
                ChartSeries(pa.map { it.first.toDouble() to it.second }, Punk.Led, a.name),
                ChartSeries(pb.map { it.first.toDouble() to it.second }, Punk.Pink, b.name),
            ),
            xLabel = { shortDay(it.toLong()) },
            yLabel = { metric.axis(it, u) },
            readout = { s, p -> "${s.label.uppercase()} ${shortDay(p.first.toLong())} // ${metric.display(p.second, u)}" },
        )
        Spacer(Modifier.height(10.dp))
        ChipRow(Range.entries.map { it.label }, range.ordinal) { range = Range.entries[it] }
        Spacer(Modifier.height(10.dp))
        CompareRow("", listOf("A" to Punk.Led, "B" to Punk.Pink), header = true)
        CompareRow("SESSIONS", listOf("${pa.size}" to Color.Unspecified, "${pb.size}" to Color.Unspecified))
        CompareRow("SETS", listOf("${fa.size}" to Color.Unspecified, "${fb.size}" to Color.Unspecified))
        CompareRow(
            "BEST",
            listOf(
                (bestOf(pa, metric)?.let { metric.display(it, u) } ?: "—") to Punk.Ink,
                (bestOf(pb, metric)?.let { metric.display(it, u) } ?: "—") to Punk.Ink,
            ),
        )
        CompareRow(
            "LATEST",
            listOf(
                (pa.lastOrNull()?.let { metric.display(it.second, u) } ?: "—") to Punk.Ink,
                (pb.lastOrNull()?.let { metric.display(it.second, u) } ?: "—") to Punk.Ink,
            ),
        )
        CompareRow(
            "CHANGE",
            listOf(
                if (pa.size >= 2) deltaText(pa.last().second, pa.first().second, metric.lowerIsBetter) else "—" to Punk.Faint,
                if (pb.size >= 2) deltaText(pb.last().second, pb.first().second, metric.lowerIsBetter) else "—" to Punk.Faint,
            ),
        )
    }
}

@Composable
private fun VsPeriodPanel(ex: Exercise, sets: List<WorkoutSet>) {
    val u = LocalUnits.current
    val metrics = remember(ex.type, sets) { metricsFor(ex.type, sets) }
    var metric by remember(ex.id, metrics) { mutableStateOf(metrics.first()) }
    var weeks by rememberSaveable { mutableIntStateOf(4) }
    val options = listOf(4, 8, 12, 26, 52)

    val t = today()
    val len = weeks * 7L
    val curStart = t - len + 1
    val prevStart = curStart - len
    val cur = sets.filter { it.epochDay in curStart..t }
    val prev = sets.filter { it.epochDay >= prevStart && it.epochDay < curStart }
    val pc = dailySeries(cur, metric).map { (it.first - curStart).toDouble() to it.second }
    val pp = dailySeries(prev, metric).map { (it.first - prevStart).toDouble() to it.second }
    val sc = summarize(cur)
    val sp = summarize(prev)

    PunkCard(title = "${metric.label} · ${weeks} WEEKS VS PREVIOUS") {
        ChipRow(metrics.map { it.label }, metrics.indexOf(metric)) { metric = metrics[it] }
        Spacer(Modifier.height(10.dp))
        LineChart(
            series = listOf(
                ChartSeries(pc, Punk.Led, "THIS ${weeks}W"),
                ChartSeries(pp, Punk.Pink, "PREV ${weeks}W"),
            ),
            xLabel = { "D${it.toInt() + 1}" },
            yLabel = { metric.axis(it, u) },
            readout = { s, p -> "${s.label} · DAY ${p.first.toInt() + 1} // ${metric.display(p.second, u)}" },
        )
        Spacer(Modifier.height(10.dp))
        ChipRow(options.map { "${it}W" }, options.indexOf(weeks)) { weeks = options[it] }
        Spacer(Modifier.height(6.dp))
        Text(
            "${shortDay(curStart)}–${shortDay(t)}  vs  ${shortDay(prevStart)}–${shortDay(curStart - 1)}",
            style = T.tiny,
        )
        Spacer(Modifier.height(10.dp))

        CompareRow("", listOf("THIS" to Punk.Led, "PREV" to Punk.Pink, "Δ" to Punk.Card), header = true)
        PeriodRow("SESSIONS", sc.sessions.toDouble(), sp.sessions.toDouble(), { it.clean(0) })
        PeriodRow("SETS", sc.sets.toDouble(), sp.sets.toDouble(), { it.clean(0) })
        when (ex.type) {
            ExerciseType.WEIGHT_REPS -> {
                PeriodRow("REPS", sc.reps.toDouble(), sp.reps.toDouble(), { it.clean(0) })
                PeriodRow("VOLUME", sc.volume, sp.volume, { compact(u.w(it)) })
                PeriodRow("MAX WT", sc.maxWeight, sp.maxWeight, { u.w(it).clean(1) })
            }
            ExerciseType.REPS -> {
                PeriodRow("REPS", sc.reps.toDouble(), sp.reps.toDouble(), { it.clean(0) })
                PeriodRow("MAX REPS", sc.maxReps.toDouble(), sp.maxReps.toDouble(), { it.clean(0) })
            }
            ExerciseType.DISTANCE_TIME -> {
                PeriodRow("DISTANCE", sc.distance, sp.distance, { u.d(it).clean(1) })
                PeriodRow("TIME", sc.duration.toDouble(), sp.duration.toDouble(), { fmtDuration(it.toInt()) })
                PeriodRow("SPEED", sessionSpeed(cur), sessionSpeed(prev), { u.d(it).clean(1) })
            }
            ExerciseType.TIME -> PeriodRow("TIME", sc.duration.toDouble(), sp.duration.toDouble(), { fmtDuration(it.toInt()) })
        }
        if (ex.type == ExerciseType.WEIGHT_REPS) {
            Spacer(Modifier.height(6.dp))
            Text("WEIGHTS IN ${u.wUnit.uppercase()}", style = T.tiny)
        }
    }
}

@Composable
private fun PeriodRow(label: String, c: Double, p: Double, fmt: (Double) -> String) {
    CompareRow(label, listOf(fmt(c) to Punk.Ink, fmt(p) to Punk.Muted, deltaText(c, p)))
}
