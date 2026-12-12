package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.data.working
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import java.time.LocalDate

/**
 * Your strongest lifts over the last 90 days by estimated 1RM, each against your body weight
 * at the time, so getting lighter and staying as strong shows as progress too.
 */
@Composable
fun StrengthPanel(recent: List<WorkoutSet>, exMap: Map<Long, Exercise>) {
    val u = LocalUnits.current
    val weighIns = rememberApp().repo.bodyWeights.collectAsState(emptyList()).value
    val w = remember(weighIns) { weighIns.map { it.epochDay to it.weightKg } }
    val top = remember(recent, exMap) {
        recent.filter { exMap[it.exerciseId]?.type == ExerciseType.WEIGHT_REPS && it.reps > 0 && it.weightKg > 0 }
            .groupBy { it.exerciseId }
            .map { (id, s) -> id to s.maxBy { e1rm(it.weightKg, it.reps) } }
            .sortedByDescending { (_, s) -> e1rm(s.weightKg, s.reps) }
            .take(5)
    }
    if (top.isEmpty()) return
    PunkCard(title = "STRENGTH", trailing = { Text("est. 1RM · 90 days", style = T.tiny.copy(color = Punk.Muted)) }) {
        top.forEachIndexed { i, (id, s) ->
            if (i > 0) Hairline()
            val max = e1rm(s.weightKg, s.reps)
            val bw = weightOn(s.epochDay, w)
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(exMap[id]?.name ?: "…", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("${u.w(max).clean(1)} ${u.wUnit}", style = T.bodyBold)
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                    if (bw != null) Text("${(max / bw).clean(2)}× bw", style = T.tiny.copy(color = Punk.Ink))
                }
            }
        }
        if (w.isEmpty()) Text("Weigh in on BODY to see each lift against your body weight.", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 4.dp))
    }
}

/**
 * A year at a glance: sessions, sets and tonnage, the most-trained lift and the biggest
 * estimated-1RM gains, with lifetime totals underneath. Arrows step through the years logged.
 */
@Composable
fun YearPanel(exMap: Map<Long, Exercise>) {
    val u = LocalUnits.current
    val all = rememberApp().repo.allSets.collectAsState(emptyList()).value
    val work = remember(all) { all.working() }
    val years = remember(work) { work.map { LocalDate.ofEpochDay(it.epochDay).year }.distinct().sorted() }
    if (years.isEmpty()) return
    var year by rememberSaveable { mutableIntStateOf(years.last()) }
    if (year !in years) year = years.last()
    val sets = remember(work, year) { work.filter { LocalDate.ofEpochDay(it.epochDay).year == year } }
    val sum = remember(sets) { summarize(sets) }
    val gains = remember(sets) { e1rmGains(sets).filter { exMap[it.exerciseId]?.type == ExerciseType.WEIGHT_REPS }.take(3) }
    val most = remember(sets) {
        sets.groupBy { it.exerciseId }.maxByOrNull { (_, s) -> s.map { it.epochDay }.distinct().size }
            ?.let { (id, s) -> id to s.map { it.epochDay }.distinct().size }
    }
    val i = years.indexOf(year)

    PunkCard(title = "YEAR · $year", trailing = if (years.size < 2) null else { {
        TextAction("‹", { if (i > 0) year = years[i - 1] }, style = T.head, color = if (i > 0) Punk.Ink else Punk.Quiet, description = "Previous year")
        TextAction("›", { if (i < years.lastIndex) year = years[i + 1] }, style = T.head, color = if (i < years.lastIndex) Punk.Ink else Punk.Quiet, description = "Next year")
    } }) {
        LedStrip(listOf("${sum.sessions} SESSIONS", "${sum.sets} SETS", "${compact(u.w(sum.volume))} ${u.wUnit}"), Modifier.padding(vertical = 6.dp))
        most?.let { (id, n) ->
            Text("Most trained: ${exMap[id]?.name ?: "…"} · $n sessions", style = T.label, modifier = Modifier.padding(vertical = 4.dp))
        }
        if (gains.isNotEmpty()) {
            Text("BIGGEST GAINS IN $year · EST. 1RM", style = T.micro.copy(color = Punk.Muted), modifier = Modifier.padding(top = 6.dp))
            gains.forEach { g ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(exMap[g.exerciseId]?.name ?: "…", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${u.w(g.fromKg).clean(0)} → ${u.w(g.toKg).clean(0)} ${u.wUnit}", style = T.tiny.copy(color = Punk.Muted))
                    Spacer(Modifier.width(8.dp))
                    if (g.ratio >= 0.005) DeltaSticker("+${(g.ratio * 100).clean(0)}%", Punk.Green) else Text("±0", style = T.tiny)
                }
            }
        }
        val life = remember(work) { summarize(work) }
        // With one year logged the year already is all time.
        if (years.size > 1) Text(
            "All time: ${life.sessions} sessions · ${life.sets} sets · ${compact(u.w(life.volume))} ${u.wUnit} lifted",
            style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
    }
}
