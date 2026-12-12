package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage

// ───────────────────────── HISTORY

/**
 * Looking back at one exercise: the records as three numbers, one chart, then every session as a
 * line (tap to see its sets), the rep maxes and lifetime totals.
 */
@Composable
fun HistoryTab(ex: Exercise, allSets: List<WorkoutSet>) {
    val u = LocalUnits.current
    if (allSets.isEmpty()) {
        EmptyState("NO HISTORY", "Log a set to start building history.")
        return
    }
    val bestId = remember(allSets) { bestSetId(allSets, ex.type) }
    val byDay = remember(allSets) { allSets.groupBy { it.epochDay }.entries.sortedByDescending { it.key } }
    // A session is a PR if it beat every session before it.
    val prDays = remember(allSets, ex.type) {
        var best = Double.NEGATIVE_INFINITY
        byDay.reversed().mapNotNullTo(HashSet()) { e ->
            val top = e.value.maxOf { prKey(it, ex.type) }
            if (top > best + 1e-9) { val first = best == Double.NEGATIVE_INFINITY; best = top; if (first) null else e.key } else null
        }
    }
    val records = remember(allSets, ex.type, u) { bests(ex.type, allSets, u).take(3) }
    val weighIns = rememberApp().repo.bodyWeights.collectAsState(emptyList()).value
    // The best estimated 1RM against body weight that day, once there's a weigh-in to go on.
    val relative = remember(allSets, weighIns, ex.type) {
        if (ex.type != ExerciseType.WEIGHT_REPS) null
        else allSets.filter { it.reps > 0 }.maxByOrNull { e1rm(it.weightKg, it.reps) }?.let { s ->
            weightOn(s.epochDay, weighIns.map { it.epochDay to it.weightKg })?.let { bw -> e1rm(s.weightKg, s.reps) / bw }
        }
    }
    var open by rememberSaveable { mutableStateOf(setOf<Long>()) }
    var listOpen by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
        verticalArrangement = Arrangement.spacedBy(Page.Gap),
    ) {
        item(key = "records") {
            PunkCard(title = "RECORDS", trailing = { Text("all time", style = T.tiny) }) {
                Row(Modifier.height(IntrinsicSize.Min).padding(vertical = 4.dp)) {
                    records.forEachIndexed { i, c ->
                        if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Punk.Hair))
                        Column(Modifier.weight(1f).padding(horizontal = if (i == 0) 0.dp else 8.dp)) {
                            Text(c.label, style = T.micro, maxLines = 1)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(c.value, style = T.head.copy(fontSize = 18.sp), maxLines = 1)
                                Text(" ${c.unit.substringBefore(" ")}", style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(c.note.substringAfterLast(" · "), style = T.tiny, maxLines = 1)
                        }
                    }
                }
                relative?.let { Text("Est. 1RM is ${it.clean(2)}× your body weight", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 4.dp)) }
            }
        }
        item(key = "chart") { ExerciseProgressChart(ex, allSets, headline = false) }
        item(key = "sessions") {
            // Every session can be a long list, so it stays folded until asked for.
            PunkCard(title = "SESSIONS", trailing = {
                Text("${byDay.size}", style = T.tiny.copy(color = Punk.Muted))
                FoldKey(listOpen, { listOpen = !listOpen }, "sessions")
            }) {
                if (!listOpen) {
                    Text("latest ${shortDay(byDay.first().key)} · ${sessionLine(ex.type, byDay.first().value, u)}", style = T.tiny.copy(color = Punk.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    return@PunkCard
                }
                byDay.forEachIndexed { i, (day, sets) ->
                    if (i > 0) Hairline()
                    val expanded = day in open
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = if (expanded) "Hide sets" else "Show sets") { open = if (expanded) open - day else open + day }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(shortDay(day), style = T.title, modifier = Modifier.width(78.dp), maxLines = 1)
                        Text(sessionLine(ex.type, sets, u), style = T.cell, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (day in prDays) Star()
                        InkIcon(if (expanded) Glyph.UP else Glyph.DOWN, Punk.Muted, 16.dp)
                    }
                    if (expanded) {
                        val dayBest = bestSetId(sets, ex.type)
                        sets.forEachIndexed { j, s -> SetRow(s, ex.type, u, isBest = s.id == bestId, first = j == 0, bar = s.id == dayBest) }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
        if (ex.type == ExerciseType.WEIGHT_REPS) {
            item(key = "repmax") {
                Column {
                    SectionLabel("REP MAXES · ${u.wUnit}")
                    PunkCard {
                        // Rep counts you've done are measured; the rest are estimated and marked ~.
                        val all = repMaxes(allSets)
                        all.chunked(6).forEachIndexed { row, chunk ->
                            if (row > 0) Hairline()
                            Row(Modifier.padding(vertical = 6.dp)) {
                                chunk.forEach { m ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${m.reps}RM", style = T.tiny.copy(color = Punk.Muted))
                                        Text(
                                            (if (m.estimated) "~" else "") + u.w(m.weightKg).clean(if (m.estimated) 1 else 2),
                                            style = T.cell.copy(color = if (m.estimated) Punk.Muted else Punk.Ink), textAlign = TextAlign.Center, maxLines = 1,
                                        )
                                    }
                                }
                                repeat(6 - chunk.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        if (all.any { it.estimated }) Text("~ estimated from your best set", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
            }
        }
        item(key = "lifetime") {
            Column {
                val sum = summarize(allSets)
                SectionLabel("LIFETIME")
                val parts = buildList {
                    add("${sum.sessions} sessions")
                    add("${sum.sets} ${if (sum.sets == 1) "set" else "sets"}")
                    when (ex.type) {
                        ExerciseType.WEIGHT_REPS -> { add("${sum.reps} reps"); add("${compact(u.w(sum.volume))} ${u.wUnit}") }
                        ExerciseType.REPS -> add("${sum.reps} reps")
                        ExerciseType.DISTANCE_TIME -> { add("${u.d(sum.distance).clean(1)} ${u.dUnit}"); add(fmtDuration(sum.duration)) }
                        ExerciseType.TIME -> add(fmtDuration(sum.duration))
                    }
                    allSets.sumOf { it.calories }.takeIf { it > 0 }?.let { add("$it kcal") }
                }
                LedStrip(parts.joinToString(" · "), Modifier.fillMaxWidth(), fontSize = 14, ticker = true)
                Text("first logged ${dayLabel(allSets.first().epochDay)}", style = T.tiny.copy(color = Punk.Muted).onPage(), modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** One session in a line, e.g. "4 sets · top 141.25 × 5" or "5.6 km · 32:40". */
internal fun sessionLine(type: ExerciseType, sets: List<WorkoutSet>, u: Units): String {
    val sum = summarize(sets)
    return when (type) {
        ExerciseType.WEIGHT_REPS -> {
            val top = sets.maxWith(compareBy<WorkoutSet> { it.weightKg }.thenBy { it.reps })
            "${sets.size} sets · top ${u.w(top.weightKg).clean()} × ${top.reps}"
        }
        ExerciseType.REPS -> "${sets.size} sets · ${sum.reps} reps"
        ExerciseType.DISTANCE_TIME -> listOfNotNull(
            sum.distance.takeIf { it > 0 }?.let { "${u.d(it).clean(2)} ${u.dUnit}" },
            sum.duration.takeIf { it > 0 }?.let { fmtDuration(it) },
        ).joinToString(" · ")
        ExerciseType.TIME -> fmtDuration(sum.duration)
    }
}

/** Each personal best as a headline cell: label, number, unit, and the set and day it came from. */
private fun bests(type: ExerciseType, sets: List<WorkoutSet>, u: Units): List<HeadlineCell> = buildList {
    val byDay = sets.groupBy { it.epochDay }
    fun from(s: WorkoutSet) = "${formatSet(s, type, u)} · ${shortDay(s.epochDay)}"
    when (type) {
        ExerciseType.WEIGHT_REPS -> {
            sets.maxByOrNull { e1rm(it.weightKg, it.reps) }?.takeIf { it.reps > 0 }?.let {
                add(HeadlineCell("EST. 1RM", u.w(e1rm(it.weightKg, it.reps)).clean(1), u.wUnit, from(it)))
            }
            sets.filter { it.reps > 0 }.maxByOrNull { it.weightKg }?.let {
                add(HeadlineCell("MAX WEIGHT", u.w(it.weightKg).clean(), u.wUnit, from(it)))
            }
            byDay.maxByOrNull { e -> e.value.sumOf { it.weightKg * it.reps } }?.let { e ->
                add(HeadlineCell("BEST SESSION", compact(u.w(e.value.sumOf { it.weightKg * it.reps })), "${u.wUnit} volume", "${e.value.size} sets · ${shortDay(e.key)}"))
            }
        }
        ExerciseType.REPS -> {
            sets.maxByOrNull { it.reps }?.let { add(HeadlineCell("MAX REPS", "${it.reps}", "in one set", shortDay(it.epochDay))) }
            byDay.maxByOrNull { e -> e.value.sumOf { it.reps } }?.let { e ->
                add(HeadlineCell("MOST REPS", "${e.value.sumOf { it.reps }}", "in one session", shortDay(e.key)))
            }
        }
        ExerciseType.DISTANCE_TIME -> {
            sets.maxByOrNull { it.distanceKm }?.let { add(HeadlineCell("LONGEST", u.d(it.distanceKm).clean(2), u.dUnit, shortDay(it.epochDay))) }
            sets.maxByOrNull { it.durationSec }?.let { add(HeadlineCell("LONGEST TIME", fmtDuration(it.durationSec), "time", shortDay(it.epochDay))) }
            sets.paced().minByOrNull { it.durationSec / it.distanceKm }?.let {
                add(HeadlineCell("BEST PACE", fmtDuration(u.pace(it.durationSec / it.distanceKm).toInt()), "per ${u.dUnit}", shortDay(it.epochDay)))
            }
            sets.maxByOrNull { setSpeed(it) }?.takeIf { setSpeed(it) > 0 }?.let {
                add(HeadlineCell("TOP SPEED", u.d(setSpeed(it)).clean(1), "${u.sUnit}", shortDay(it.epochDay)))
            }
        }
        ExerciseType.TIME -> {
            sets.maxByOrNull { it.durationSec }?.let { add(HeadlineCell("LONGEST", fmtDuration(it.durationSec), "time", shortDay(it.epochDay))) }
        }
    }
}
