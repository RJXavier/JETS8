package com.rjxavier.jets8.ui.screens

import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.charts.BarChart
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.StatsData
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import java.time.LocalDate

/** The Stats page's CARDIO side: this week's minutes, the month's distance goal, 12 weeks, the month and pace by machine. */
@Composable
fun CardioPanel(data: StatsData, exMap: Map<Long, Exercise>, categories: List<Category>) {
    val u = LocalUnits.current
    val app = rememberApp()
    val goal by app.prefs.cardioGoalKm.collectAsState()
    var editGoal by remember { mutableStateOf(false) }
    val t = today()
    val cardio = remember(data, exMap, categories) {
        val names = categories.associate { it.id to it.name }
        val ids = exMap.values.filter { isCardio(it.type, names[it.categoryId]) }.map { it.id }.toHashSet()
        // An impossible speed is a typo: leave it out of minutes, distance and the goal, not just pace.
        data.recent.filter { it.exerciseId in ids && !it.tooFast() }
    }
    if (cardio.isEmpty()) {
        PunkCard(title = "NO CARDIO YET") { EmptyLine("Log a run, ride or row and its minutes, distance and pace show up here.") }
        return
    }
    val wk = weekStart(t)
    val thisWeek = cardio.filter { it.epochDay >= wk }
    val lastWeek = cardio.filter { it.epochDay >= wk - 7 && it.epochDay < wk }
    // Rounded, not floored, so the tile agrees with the weekly chart's label.
    val mins = (thisWeek.sumOf { it.durationSec } / 60.0).roundToInt()
    val (dMin, cMin) = deltaText(mins.toDouble(), lastWeek.sumOf { it.durationSec } / 60.0)
    val sessions = thisWeek.map { it.epochDay }.distinct().size
    val (dSes, cSes) = deltaText(sessions.toDouble(), lastWeek.map { it.epochDay }.distinct().size.toDouble())
    val month = LocalDate.ofEpochDay(t).withDayOfMonth(1).toEpochDay()
    val monthKm = cardio.filter { it.epochDay >= month }.sumOf { it.distanceKm }

    Column(verticalArrangement = Arrangement.spacedBy(Page.Gap)) {
        val km = thisWeek.sumOf { it.distanceKm }
        val timed = thisWeek.paced()
        val pace = if (timed.isEmpty()) "—" else fmtDuration(u.pace(timed.sumOf { it.durationSec } / timed.sumOf { it.distanceKm }).toInt())
        val monthName = LocalDate.ofEpochDay(t).month.name.take(3)
        val g = goal?.let { u.d(it) }
        // Same tile as the lifts side: the week leads, the month's distance goal sits dark below.
        SectionedTile(
            listOf(
                listOf(
                    TileCell("MIN · THIS WEEK", "$mins", "min", if (mins == 0 && thisWeek.isNotEmpty()) "no time logged" else "$dMin vs last", if (mins == 0 && thisWeek.isNotEmpty()) Punk.Muted else cMin, weight = 1.35f),
                    TileCell("SESSIONS · WK", "$sessions", "", dSes, cSes),
                ),
                listOf(
                    TileCell(
                        if (g != null) "$monthName GOAL" else "$monthName · ${u.dUnit.uppercase()}", u.d(monthKm).clean(1), if (g != null) "/ ${g.clean(0)} ${u.dUnit}" else u.dUnit,
                        if (g == null) "tap to set" else "", dark = true, weight = 1.3f,
                        progress = g?.takeIf { it > 0 }?.let { (u.d(monthKm) / it).toFloat() },
                        onClickLabel = "Set distance goal", onClick = { editGoal = true },
                    ),
                    TileCell("${u.dUnit.uppercase()} · WK", u.d(km).clean(1)),
                    TileCell("PACE /${u.dUnit.uppercase()}", pace),
                    TileCell("KCAL", "${thisWeek.sumOf { it.calories }}"),
                ),
            ),
        )
        CardioWeekly(cardio, t)
        MonthGrid(cardio, t)
        PaceByMachine(cardio, exMap)
    }

    if (editGoal) GoalDialog(goal?.let { u.d(it) }, u.dUnit, onDismiss = { editGoal = false }) { v ->
        app.prefs.setCardioGoalKm(v?.let { u.toKm(it) })
        editGoal = false
    }
}

@Composable
private fun GoalDialog(current: Double?, unit: String, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var v by remember { mutableStateOf(current?.clean(0) ?: "50") }
    PunkDialog("MONTHLY DISTANCE GOAL", onDismiss) {
        Stepper(
            "GOAL · $unit", v, { v = it.decimalInput().take(5) },
            onMinus = { v = ((v.toDoubleOrNull() ?: 0.0) - 5).coerceAtLeast(5.0).clean(0) },
            onPlus = { v = ((v.toDoubleOrNull() ?: 0.0) + 5).clean(0) },
        )
        Spacer(Modifier.height(16.dp))
        Row {
            PunkButton("NO GOAL", { onSave(null) }, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton("SAVE", { onSave(v.toDoubleOrNull()?.takeIf { it > 0 }) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CardioWeekly(cardio: List<WorkoutSet>, t: Long) {
    val u = LocalUnits.current
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val weeks = remember(t) { val cur = weekStart(t); (11 downTo 0).map { cur - it * 7L } }
    val byWeek = remember(cardio) { cardio.groupBy { weekStart(it.epochDay) } }
    val values = weeks.map { w ->
        val s = byWeek[w].orEmpty()
        when (metric) {
            0 -> s.sumOf { it.durationSec } / 60.0
            1 -> u.d(s.sumOf { it.distanceKm })
            else -> s.sumOf { it.calories }.toDouble()
        }
    }
    PunkCard(title = "WEEKLY · 12 WEEKS") {
        Spacer(Modifier.height(4.dp))
        BarChart(
            values = values,
            labels = weeks.map { "wk " + shortDay(it).lowercase() },
            valueLabel = { when (metric) { 0 -> "${it.clean(0)} min"; 1 -> "${it.clean(1)} ${u.dUnit}"; else -> "${it.clean(0)} kcal" } },
        )
        Spacer(Modifier.height(8.dp))
        Segmented(listOf("MIN", u.dUnit.uppercase(), "KCAL"), metric) { metric = it }
        Spacer(Modifier.height(6.dp))
    }
}

/** This month, Monday first: each day shaded by its cardio minutes. */
@Composable
private fun MonthGrid(cardio: List<WorkoutSet>, t: Long) {
    val first = LocalDate.ofEpochDay(t).withDayOfMonth(1)
    val start = first.toEpochDay()
    val len = first.lengthOfMonth()
    val lead = first.dayOfWeek.value - 1
    val mins = remember(cardio) { cardio.groupBy { it.epochDay }.mapValues { e -> (e.value.sumOf { it.durationSec } / 60.0).roundToInt() } }
    val active = (0 until len).count { mins.containsKey(start + it) }
    PunkCard(title = first.month.name, trailing = { Text("$active ${if (active == 1) "session" else "sessions"}", style = T.tiny) }) {
        Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, style = T.chip.copy(color = Punk.Muted), textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) } }
        Spacer(Modifier.height(4.dp))
        (0 until (lead + len + 6) / 7).forEach { r ->
            Row(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { c ->
                    val i = r * 7 + c - lead
                    val day = start + i
                    val m = mins[day] ?: 0
                    val inMonth = i in 0 until len
                    val shade = when { m >= 50 -> 1f; m >= 35 -> 0.6f; m > 0 -> 0.28f; else -> 0f }
                    Box(
                        Modifier.weight(1f).aspectRatio(1.4f)
                            .then(
                                if (!inMonth) Modifier
                                else if (day > t) Modifier.dashedBorder(1.dp)
                                else Modifier.background(if (shade > 0) Punk.Red.copy(alpha = shade) else Punk.PaperDim).border(1.5.dp, Punk.Ink),
                            )
                            .then(if (day == t) Modifier.padding(3.dp).border(2.dp, Punk.Yellow) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (inMonth) Text("${i + 1}", style = T.micro.copy(color = if (shade >= 1f) Punk.White else if (day > t) Punk.Faint else Punk.Ink))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text("min  ", style = T.tiny)
            listOf(0.28f, 0.6f, 1f).forEach { Box(Modifier.padding(start = 3.dp).size(12.dp).background(Punk.Red.copy(alpha = it)).border(1.dp, Punk.Ink)) }
            Text("  50+", style = T.tiny)
        }
    }
}

/** Each machine's last six sessions as a small line (up = faster) and its latest pace. */
@Composable
private fun PaceByMachine(cardio: List<WorkoutSet>, exMap: Map<Long, Exercise>) {
    val u = LocalUnits.current
    val machines = remember(cardio) {
        cardio.groupBy { it.exerciseId }.entries
            .sortedByDescending { e -> e.value.maxOf { it.epochDay } }
            .take(4)
            .map { e -> e.key to e.value.groupBy { it.epochDay }.toSortedMap().values.toList().takeLast(6) }
    }
    PunkCard(title = "PACE BY MACHINE", trailing = { Text("last 6", style = T.tiny) }) {
        machines.forEachIndexed { i, (id, sessions) ->
            if (i > 0) Hairline()
            // Pace (seconds per unit, lower is faster) when every session has distance and time;
            // else minutes, or distance for runs logged without a time.
            val paced = sessions.map { it.paced() }
            val distance = paced.all { it.isNotEmpty() }
            val timed = sessions.all { s -> s.sumOf { it.durationSec } > 0 }
            val vals = sessions.map { s ->
                when {
                    distance -> paced[sessions.indexOf(s)].let { p -> u.pace(p.sumOf { it.durationSec } / p.sumOf { it.distanceKm }) }
                    timed -> s.sumOf { it.durationSec } / 60.0
                    else -> u.d(s.sumOf { it.distanceKm })
                }
            }
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(exMap[id]?.name?.uppercase() ?: "…", style = T.chip, maxLines = 2, modifier = Modifier.width(96.dp))
                val ink = Punk.Ink
                Canvas(Modifier.weight(1f).height(30.dp).padding(horizontal = 8.dp).clearAndSetSemantics { }) {
                    if (vals.size < 2) return@Canvas
                    val lo = vals.min(); val hi = vals.max(); val span = (hi - lo).takeIf { it > 0 } ?: 1.0
                    val pts = vals.mapIndexed { j, v ->
                        val f = ((v - lo) / span).toFloat()
                        Offset(size.width * j / (vals.size - 1), size.height * (if (distance) f else 1f - f))
                    }
                    pts.zipWithNext { a, b -> drawLine(ink, a, b, 2.dp.toPx()) }
                    pts.forEachIndexed { j, p ->
                        val s = 6.dp.toPx()
                        drawRect(if (j == pts.lastIndex) Punk.Yellow else ink, Offset(p.x - s / 2, p.y - s / 2), Size(s, s))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (distance) fmtDuration(vals.last().toInt()) else vals.last().clean(if (timed) 0 else 1), style = T.bodyBold)
                    Text(if (distance) "/${u.dUnit}" else if (timed) "min" else u.dUnit, style = T.tiny)
                }
            }
        }
    }
}
