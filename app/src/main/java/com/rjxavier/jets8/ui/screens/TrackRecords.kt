package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

/** Every session for one exercise, newest first, with each day's totals in its label. */
@Composable
fun HistoryTab(ex: Exercise, allSets: List<WorkoutSet>) {
    val u = LocalUnits.current
    val bestId = remember(allSets) { bestSetId(allSets, ex.type) }
    val byDay = remember(allSets) { allSets.groupBy { it.epochDay }.entries.sortedByDescending { it.key } }
    if (byDay.isEmpty()) {
        EmptyState("NO HISTORY", "Log a set to start building history.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
        verticalArrangement = Arrangement.spacedBy(Page.Gap),
    ) {
        items(byDay, key = { it.key }) { entry ->
            Column(Modifier.animateItem()) {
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

/** Personal bests as headline cards (two per row), the rep-max table and lifetime totals. */
@Composable
fun RecordsTab(ex: Exercise, allSets: List<WorkoutSet>) {
    val u = LocalUnits.current
    if (allSets.isEmpty()) {
        EmptyState("NO RECORDS", "Personal bests appear here once you log sets.")
        return
    }
    val sum = remember(allSets) { summarize(allSets) }
    val bests = remember(allSets, ex.type, u) { bests(ex.type, allSets, u) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
        verticalArrangement = Arrangement.spacedBy(Page.Gap),
    ) {
        // Same headline card as Stats: each record is a column, two to a card.
        items(bests.chunked(2)) { pair ->
            if (pair.size == 2) HeadlineStrip(pair[0], pair[1])
            else Row { HeadlineStrip(pair[0], modifier = Modifier.weight(1f)); Spacer(Modifier.weight(1f)) }
        }
        if (ex.type == ExerciseType.WEIGHT_REPS) {
            item {
                Column {
                    SectionLabel("REP MAXES · ${u.wUnit}")
                    PunkCard {
                        repMaxes(allSets).chunked(6).forEachIndexed { row, chunk ->
                            if (row > 0) Hairline()
                            Row(Modifier.padding(vertical = 6.dp)) {
                                chunk.forEach { (n, s) ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("$n", style = T.tiny.copy(color = Punk.Faint))
                                        Text(
                                            s?.let { u.w(it.weightKg).clean(1) } ?: "—",
                                            style = T.cell.copy(color = if (s == null) Punk.Faint else Punk.Ink),
                                            textAlign = TextAlign.Center,
                                        )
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
                SectionLabel("LIFETIME")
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

/** Each personal best as a headline cell: label, number, unit, and the set and day it came from. */
private fun bests(type: ExerciseType, sets: List<WorkoutSet>, u: Units): List<HeadlineCell> = buildList {
    val byDay = sets.groupBy { it.epochDay }
    fun from(s: WorkoutSet) = "${formatSet(s, type, u)} · ${shortDay(s.epochDay)}"
    when (type) {
        ExerciseType.WEIGHT_REPS -> {
            sets.maxByOrNull { e1rm(it.weightKg, it.reps) }?.let {
                add(HeadlineCell("EST. 1RM", u.w(e1rm(it.weightKg, it.reps)).clean(1), u.wUnit, from(it)))
            }
            sets.filter { it.reps > 0 }.maxByOrNull { it.weightKg }?.let {
                add(HeadlineCell("MAX WEIGHT", u.w(it.weightKg).clean(), u.wUnit, from(it)))
            }
            sets.maxByOrNull { it.reps }?.let { add(HeadlineCell("MAX REPS", "${it.reps}", "reps", from(it))) }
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
            sets.filter { it.distanceKm > 0 && it.durationSec > 0 }.minByOrNull { it.durationSec / it.distanceKm }?.let {
                add(HeadlineCell("BEST PACE", fmtDuration(u.pace(it.durationSec / it.distanceKm).toInt()), "per ${u.dUnit}", shortDay(it.epochDay)))
            }
        }
        ExerciseType.TIME -> {
            sets.maxByOrNull { it.durationSec }?.let { add(HeadlineCell("LONGEST", fmtDuration(it.durationSec), "time", shortDay(it.epochDay))) }
        }
    }
}
