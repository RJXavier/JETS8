package com.rjxavier.repcore.ui.screens

import androidx.compose.foundation.background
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
import com.rjxavier.repcore.data.Category
import com.rjxavier.repcore.data.Exercise
import com.rjxavier.repcore.data.ExerciseType
import com.rjxavier.repcore.data.WorkoutSet
import com.rjxavier.repcore.domain.*
import com.rjxavier.repcore.ui.charts.BarChart
import com.rjxavier.repcore.ui.charts.ChartSeries
import com.rjxavier.repcore.ui.charts.LineChart
import com.rjxavier.repcore.ui.components.*
import com.rjxavier.repcore.ui.theme.ControlShape
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import com.rjxavier.repcore.ui.theme.catColor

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
        AppTitleBar("ANALYTICS", "03")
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
                Panel(title = "EXERCISE ANALYSIS", code = "CMP") {
                    ChipRow(listOf("SINGLE", "VS EXERCISE", "VS PERIOD"), mode) { mode = it }
                    Spacer(Modifier.height(12.dp))
                    SelectorBox(if (mode == 1) "EXERCISE A" else "EXERCISE", a?.name ?: "SELECT…", Y2K.Blue) { picking = 1 }
                    if (mode == 1) {
                        Spacer(Modifier.height(8.dp))
                        SelectorBox("EXERCISE B", b?.name ?: "SELECT…", Y2K.Pink) { picking = 2 }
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

    Panel(title = "OVERVIEW", code = "Σ // VS PRIOR 30D") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("SESSIONS", "${days.size}", Modifier.weight(1f), sub = "ALL TIME")
            StatTile("LAST 30D", "$s30", Modifier.weight(1f), sub = d1, subColor = c1, valueColor = Y2K.Blue)
            StatTile("WK STREAK", "$streak", Modifier.weight(1f), sub = "WEEKS", valueColor = if (streak > 0) Y2K.Blue else Y2K.Ink)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("30D VOLUME", "${compact(u.w(v30))} ${u.wUnit}", Modifier.weight(1f), sub = d2, subColor = c2)
            StatTile("30D SETS", "${last30.size}", Modifier.weight(1f), sub = d3, subColor = c3)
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
    Panel(title = "WEEKLY OUTPUT", code = "12W") {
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
    Panel(title = "TRAINING SPLIT", code = "SETS // 30D") {
        if (split.isEmpty()) Text("NO SETS IN THE LAST 30 DAYS", style = T.label.copy(color = Y2K.Faint))
        split.forEach { e ->
            val name = categories.firstOrNull { it.id == e.key }?.name ?: "OTHER"
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name.uppercase(), style = T.label, modifier = Modifier.width(92.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f).height(10.dp).clip(ControlShape).background(Y2K.Track)) {
                    Box(Modifier.fillMaxWidth(e.value / total.toFloat()).fillMaxHeight().clip(ControlShape).background(catColor(e.key)))
                }
                Text("${e.value}", style = T.label.copy(color = Y2K.Ink), modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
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
        Panel(title = "INCOMPATIBLE SIGNALS", accent = Y2K.Pink) {
            Text("${a.name} and ${b.name} track different kinds of data (${a.type.label} vs ${b.type.label}), so they can't share a chart.", style = T.body.copy(color = Y2K.Muted))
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

    Panel(title = "A vs B // ${metric.label}", code = range.label) {
        ChipRow(common.map { it.label }, common.indexOf(metric)) { metric = common[it] }
        Spacer(Modifier.height(8.dp))
        ChipRow(Range.entries.map { it.label }, range.ordinal, color = Y2K.Pink) { range = Range.entries[it] }
        Spacer(Modifier.height(14.dp))
        LineChart(
            series = listOf(
                ChartSeries(pa.map { it.first.toDouble() to it.second }, Y2K.Blue, a.name),
                ChartSeries(pb.map { it.first.toDouble() to it.second }, Y2K.Pink, b.name),
            ),
            xLabel = { shortDay(it.toLong()) },
            yLabel = { metric.axis(it, u) },
            readout = { s, p -> "${s.label.uppercase()} ${shortDay(p.first.toLong())} // ${metric.display(p.second, u)}" },
            fillFirst = false,
        )
        Spacer(Modifier.height(12.dp))
        CompareRow("", listOf("A" to Y2K.Blue, "B" to Y2K.Pink), header = true)
        CompareRow("SESSIONS", listOf("${pa.size}" to Y2K.Ink, "${pb.size}" to Y2K.Ink))
        CompareRow("SETS", listOf("${fa.size}" to Y2K.Ink, "${fb.size}" to Y2K.Ink))
        CompareRow(
            "BEST",
            listOf(
                (bestOf(pa, metric)?.let { metric.display(it, u) } ?: "—") to Y2K.Blue,
                (bestOf(pb, metric)?.let { metric.display(it, u) } ?: "—") to Y2K.Pink,
            ),
        )
        CompareRow(
            "LATEST",
            listOf(
                (pa.lastOrNull()?.let { metric.display(it.second, u) } ?: "—") to Y2K.Ink,
                (pb.lastOrNull()?.let { metric.display(it.second, u) } ?: "—") to Y2K.Ink,
            ),
        )
        CompareRow(
            "CHANGE",
            listOf(
                if (pa.size >= 2) deltaText(pa.last().second, pa.first().second, metric.lowerIsBetter) else "—" to Y2K.Faint,
                if (pb.size >= 2) deltaText(pb.last().second, pb.first().second, metric.lowerIsBetter) else "—" to Y2K.Faint,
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

    Panel(title = "PERIOD vs PERIOD", code = "${weeks}W") {
        ChipRow(options.map { "${it}W" }, options.indexOf(weeks), color = Y2K.Pink) { weeks = options[it] }
        Spacer(Modifier.height(8.dp))
        ChipRow(metrics.map { it.label }, metrics.indexOf(metric)) { metric = metrics[it] }
        Spacer(Modifier.height(14.dp))
        LineChart(
            series = listOf(
                ChartSeries(pc, Y2K.Blue, "THIS ${weeks}W"),
                ChartSeries(pp, Y2K.Pink, "PREV ${weeks}W"),
            ),
            xLabel = { "D${it.toInt() + 1}" },
            yLabel = { metric.axis(it, u) },
            readout = { s, p -> "${s.label} · DAY ${p.first.toInt() + 1} // ${metric.display(p.second, u)}" },
            fillFirst = false,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "${shortDay(curStart)}–${shortDay(t)}  vs  ${shortDay(prevStart)}–${shortDay(curStart - 1)}",
            style = T.tiny,
        )
        Spacer(Modifier.height(10.dp))

        CompareRow("", listOf("THIS" to Y2K.Blue, "PREV" to Y2K.Pink, "Δ" to Y2K.Muted), header = true)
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
    CompareRow(label, listOf(fmt(c) to Y2K.Blue, fmt(p) to Y2K.Pink, deltaText(c, p)))
}
