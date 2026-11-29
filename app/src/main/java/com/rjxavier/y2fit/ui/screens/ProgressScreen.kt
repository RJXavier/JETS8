package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.data.Category
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.data.WorkoutSet
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.ui.charts.BarChart
import com.rjxavier.y2fit.ui.charts.ChartSeries
import com.rjxavier.y2fit.ui.charts.LineChart
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.catColor

@Composable
fun ProgressScreen() {
    val app = rememberApp()
    val u = LocalUnits.current
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())
    val exMap = remember(exercises) { exercises.associateBy { it.id } }
    val setsByEx = remember(allSets) { allSets.groupBy { it.exerciseId } }
    val counts = remember(setsByEx) { setsByEx.mapValues { it.value.size } }
    val trained = remember(exercises, counts) {
        exercises.filter { (counts[it.id] ?: 0) > 0 }.sortedByDescending { counts[it.id] ?: 0 }
    }

    var mode by rememberSaveable { mutableIntStateOf(0) }
    var exA by rememberSaveable { mutableLongStateOf(-1L) }
    var exB by rememberSaveable { mutableLongStateOf(-1L) }
    var picking by remember { mutableIntStateOf(0) } // 0 = closed, 1 = A, 2 = B

    LaunchedEffect(trained) {
        if (exMap[exA] == null || counts[exA] == null) exA = trained.firstOrNull()?.id ?: -1L
        if (exMap[exB] == null || counts[exB] == null) exB = trained.firstOrNull { it.id != exA }?.id ?: -1L
    }

    Column(Modifier.fillMaxSize()) {
        TitleBar("ANALYTICS", "記録")
        if (allSets.isEmpty()) {
            EmptyState("NO SIGNAL", "Log some workouts and your progress, comparisons and graphs will appear here.")
            return@Column
        }
        val a = exMap[exA]
        val b = exMap[exB]
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { OverviewPanel(allSets, u) }
            item { WeeklyPanel(allSets, u) }
            item { SplitPanel(allSets, exMap, categories) }
            item {
                PunkCard(title = "EXERCISE ANALYSIS", tape = true) {
                    ChipRow(listOf("SINGLE", "VS EXERCISE", "VS PERIOD"), mode) { mode = it }
                    Spacer(Modifier.height(12.dp))
                    SelectorBox(if (mode == 1) "EXERCISE A" else "EXERCISE", a?.name ?: "SELECT…", Punk.Led) { picking = 1 }
                    if (mode == 1) {
                        Spacer(Modifier.height(8.dp))
                        SelectorBox("EXERCISE B", b?.name ?: "SELECT…", Punk.Pink) { picking = 2 }
                    }
                }
            }
            if (a != null) {
                item {
                    when (mode) {
                        0 -> ExerciseProgressChart(a, setsByEx[a.id].orEmpty())
                        1 -> {
                            if (b != null) VsExercisePanel(a, b, setsByEx[a.id].orEmpty(), setsByEx[b.id].orEmpty())
                            else Text("SELECT A SECOND EXERCISE", style = T.label)
                        }
                        else -> VsPeriodPanel(a, setsByEx[a.id].orEmpty())
                    }
                }
            }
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
private fun OverviewPanel(all: List<WorkoutSet>, u: Units) {
    val t = today()
    val days = remember(all) { all.map { it.epochDay }.toHashSet() }
    val s30 = days.count { it > t - 30 }
    val p30 = days.count { it > t - 60 && it <= t - 30 }
    val last30 = all.filter { it.epochDay > t - 30 }
    val prev30 = all.filter { it.epochDay > t - 60 && it.epochDay <= t - 30 }
    val v30 = last30.sumOf { it.weightKg * it.reps }
    val vp = prev30.sumOf { it.weightKg * it.reps }
    val streak = remember(days, t) {
        val weeks = days.map { weekStart(it) }.toHashSet()
        var w = weekStart(t)
        if (w !in weeks) w -= 7
        var n = 0
        while (w in weeks) { n++; w -= 7 }
        n
    }
    val (d1, c1) = deltaText(s30.toDouble(), p30.toDouble())
    val (d2, c2) = deltaText(v30, vp)
    val (d3, c3) = deltaText(last30.size.toDouble(), prev30.size.toDouble())

    PunkCard(title = "OVERVIEW") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LedTile("SESSIONS", "${days.size}", Modifier.weight(1f), sub = "ALL TIME")
            LedTile("LAST 30D", "$s30", Modifier.weight(1f), sub = d1, subColor = c1)
            LedTile("WK STREAK", "$streak", Modifier.weight(1f), sub = "WEEKS")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LedTile("30D VOLUME", "${compact(u.w(v30))} ${u.wUnit}", Modifier.weight(1f), sub = d2, subColor = c2)
            LedTile("30D SETS", "${last30.size}", Modifier.weight(1f), sub = d3, subColor = c3)
        }
    }
}

@Composable
private fun WeeklyPanel(all: List<WorkoutSet>, u: Units) {
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val t = today()
    val weeks = remember(t) { val cur = weekStart(t); (11 downTo 0).map { cur - it * 7L } }
    val byWeek = remember(all) { all.groupBy { weekStart(it.epochDay) } }
    val values = weeks.map { w ->
        val s = byWeek[w].orEmpty()
        when (metric) {
            0 -> u.w(s.sumOf { it.weightKg * it.reps })
            1 -> s.map { it.epochDay }.distinct().size.toDouble()
            else -> s.size.toDouble()
        }
    }
    PunkCard(title = "WEEKLY OUTPUT") {
        ChipRow(listOf("VOLUME", "SESSIONS", "SETS"), metric) { metric = it }
        Spacer(Modifier.height(12.dp))
        BarChart(
            values = values,
            labels = weeks.map { "WK " + shortDay(it) },
            valueLabel = { if (metric == 0) "${compact(it)} ${u.wUnit}" else it.clean(0) },
        )
    }
}

@Composable
private fun SplitPanel(all: List<WorkoutSet>, exMap: Map<Long, Exercise>, categories: List<Category>) {
    val t = today()
    val split = remember(all, exMap) {
        all.filter { it.epochDay > t - 30 }
            .groupBy { exMap[it.exerciseId]?.categoryId ?: -1L }
            .mapValues { it.value.size }
            .entries.sortedByDescending { it.value }
    }
    val total = split.sumOf { it.value }.coerceAtLeast(1)
    PunkCard(title = "TRAINING SPLIT · LAST 30 DAYS") {
        if (split.isEmpty()) Text("NO SETS IN THE LAST 30 DAYS", style = T.label.copy(color = Punk.Faint))
        split.forEach { e ->
            val name = categories.firstOrNull { it.id == e.key }?.name ?: "OTHER"
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name.uppercase(), style = T.label, modifier = Modifier.width(92.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f).height(12.dp).background(Punk.Card).border(1.5.dp, Punk.Ink)) {
                    Box(Modifier.fillMaxWidth(e.value / total.toFloat()).fillMaxHeight().background(catColor(e.key)).border(1.5.dp, Punk.Ink))
                }
                Text("${e.value}", style = T.label.copy(color = Punk.Ink), modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
            }
        }
    }
}

// ───────────────────────── comparisons

@Composable
private fun VsExercisePanel(a: Exercise, b: Exercise, setsA: List<WorkoutSet>, setsB: List<WorkoutSet>) {
    val u = LocalUnits.current
    val common = remember(a.type, b.type) { metricsFor(a.type).filter { it in metricsFor(b.type) } }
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

    PunkCard(title = "A VS B · ${metric.label}") {
        ChipRow(common.map { it.label }, common.indexOf(metric)) { metric = common[it] }
        Spacer(Modifier.height(8.dp))
        ChipRow(Range.entries.map { it.label }, range.ordinal, red = true) { range = Range.entries[it] }
        Spacer(Modifier.height(14.dp))
        LineChart(
            series = listOf(
                ChartSeries(pa.map { it.first.toDouble() to it.second }, Punk.Led, a.name),
                ChartSeries(pb.map { it.first.toDouble() to it.second }, Punk.Pink, b.name),
            ),
            xLabel = { shortDay(it.toLong()) },
            yLabel = { metric.axis(it, u) },
            readout = { s, p -> "${s.label.uppercase()} ${shortDay(p.first.toLong())} // ${metric.display(p.second, u)}" },
        )
        Spacer(Modifier.height(12.dp))
        CompareRow("", listOf("A" to Punk.Led, "B" to Punk.Pink), header = true)
        CompareRow("SESSIONS", listOf("${pa.size}" to Punk.Ink, "${pb.size}" to Punk.Ink))
        CompareRow("SETS", listOf("${fa.size}" to Punk.Ink, "${fb.size}" to Punk.Ink))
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
    val metrics = remember(ex.type) { metricsFor(ex.type) }
    var metric by remember(ex.id) { mutableStateOf(metrics.first()) }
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

    PunkCard(title = "PERIOD VS PERIOD") {
        ChipRow(options.map { "${it}W" }, options.indexOf(weeks), red = true) { weeks = options[it] }
        Spacer(Modifier.height(8.dp))
        ChipRow(metrics.map { it.label }, metrics.indexOf(metric)) { metric = metrics[it] }
        Spacer(Modifier.height(14.dp))
        LineChart(
            series = listOf(
                ChartSeries(pc, Punk.Led, "THIS ${weeks}W"),
                ChartSeries(pp, Punk.Pink, "PREV ${weeks}W"),
            ),
            xLabel = { "D${it.toInt() + 1}" },
            yLabel = { metric.axis(it, u) },
            readout = { s, p -> "${s.label} · DAY ${p.first.toInt() + 1} // ${metric.display(p.second, u)}" },
        )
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
                PeriodRow("BEST E1RM", sc.best1rm, sp.best1rm, { u.w(it).clean(1) })
            }
            ExerciseType.REPS -> {
                PeriodRow("REPS", sc.reps.toDouble(), sp.reps.toDouble(), { it.clean(0) })
                PeriodRow("MAX REPS", sc.maxReps.toDouble(), sp.maxReps.toDouble(), { it.clean(0) })
            }
            ExerciseType.DISTANCE_TIME -> {
                PeriodRow("DISTANCE", sc.distance, sp.distance, { u.d(it).clean(1) })
                PeriodRow("TIME", sc.duration.toDouble(), sp.duration.toDouble(), { fmtDuration(it.toInt()) })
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
