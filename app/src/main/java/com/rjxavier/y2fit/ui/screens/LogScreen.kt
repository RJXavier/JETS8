package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.catColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogScreen(
    day: Long,
    onDayChange: (Long) -> Unit,
    onAdd: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val app = rememberApp()
    val u = LocalUnits.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val sets by remember(day) { app.repo.setsOnDay(day) }.collectAsState(initial = emptyList())
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())
    val exMap = remember(exercises) { exercises.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }
    val grouped = remember(sets) { sets.groupBy { it.exerciseId }.entries.toList() }
    // The ★ goes on each exercise's single all-time best set.
    val bestIds = remember(allSets, exMap) {
        allSets.groupBy { it.exerciseId }.mapNotNull { (id, s) ->
            exMap[id]?.let { ex -> bestSetId(s, ex.type) }
        }.toHashSet()
    }
    var toClear by remember { mutableStateOf<Exercise?>(null) }
    val workoutDay by remember(day) { app.repo.workoutDay(day) }.collectAsState(initial = null)
    val workoutName = workoutDay?.name.orEmpty()
    var naming by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    var copyingToToday by remember { mutableStateOf(false) }
    var collapsed by rememberSaveable(day) { mutableStateOf(setOf<Long>()) }
    val t = today()
    val isToday = day >= t

    Column(Modifier.fillMaxSize()) {
        TitleBar("TRAINING LOG", "筋トレ")

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                StationSign(
                    kicker = "${jpWeekday(day)} · ${relativeDay(day)}",
                    title = dayLabel(day),
                    prevLabel = stopLabel(day - 1),
                    nextLabel = if (isToday) "" else stopLabel(day + 1),
                    onPrev = { onDayChange(day - 1) },
                    onNext = { if (day < t) onDayChange(day + 1) },
                    nextEnabled = !isToday,
                    kickerColor = if (isToday) Punk.Red else Punk.Blue,
                    onTitleClick = onOpenCalendar,
                    onTitleLongClick = { onDayChange(t) },
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (workoutName.isNotBlank()) {
                        Sticker("${workoutName.uppercase()} ✎", Punk.Yellow, tilt = -2f, style = T.head, onClick = { naming = true })
                    } else {
                        Sticker("✎ NAME THIS WORKOUT", Punk.Card, tilt = -1f, onClick = { naming = true })
                    }
                    if (!isToday) {
                        Spacer(Modifier.width(10.dp))
                        Sticker("⟲ JUMP TO TODAY", Punk.Blue, tilt = 2f, onClick = { onDayChange(t) })
                    }
                }
            }
            item {
                val volume = sets.sumOf { it.weightKg * it.reps }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedTile("EXERCISES", grouped.size.toString(), Modifier.weight(1f))
                    LedTile("SETS", sets.size.toString(), Modifier.weight(1f))
                    LedTile("VOLUME", "${compact(u.w(volume))} ${u.wUnit}", Modifier.weight(1f))
                }
            }
            if (sets.isEmpty()) {
                item {
                    PunkCard(title = "NOTHING LOGGED YET", tape = true) {
                        Text("Nothing logged for this day yet.", style = T.body.copy(color = Punk.Muted))
                        Spacer(Modifier.height(12.dp))
                        PunkButton("+ ADD EXERCISE", onAdd, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        PunkButton("⧉ COPY A WORKOUT", { copying = true }, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                    }
                }
            }
            items(grouped, key = { it.key }) { entry ->
                val exId = entry.key
                val ex = exMap[exId]
                val cat = ex?.let { catMap[it.categoryId] }
                val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                val isCollapsed = exId in collapsed
                val index = grouped.indexOf(entry)
                Box(Modifier.combinedClickable(onClick = { onOpenExercise(exId) }, onLongClick = { toClear = ex })) {
                    PunkCard(
                        title = ex?.name ?: "…",
                        tilt = if (index % 2 == 0) -0.6f else 0.5f,
                        tape = index == 0,
                        dim = isCollapsed,
                        trailing = {
                            if (cat != null) Sticker(cat.name.uppercase(), catColor(cat.id), tilt = if (index % 2 == 0) 4f else -4f)
                            Text(
                                if (isCollapsed) "▸" else "▾",
                                style = T.head.copy(fontSize = 18.sp),
                                modifier = Modifier
                                    .clickable { collapsed = if (isCollapsed) collapsed - exId else collapsed + exId }
                                    .padding(start = 10.dp, end = 2.dp),
                            )
                        },
                    ) {
                        if (isCollapsed) {
                            val top = entry.value.maxByOrNull { prKey(it, type) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${entry.value.size} SETS" + (top?.let { " · TOP ${formatSet(it, type, u)}" } ?: ""),
                                    style = T.label, modifier = Modifier.weight(1f),
                                )
                                if (entry.value.any { it.id in bestIds }) Star()
                            }
                        } else {
                            entry.value.forEach { s -> SetRow(s, type, u, isBest = s.id in bestIds) }
                        }
                    }
                }
            }
            if (sets.isNotEmpty()) {
                item { Hint("TAP ▾ TO COLLAPSE · TAP A CARD TO EDIT · HOLD TO REMOVE") }
            }
        }
        if (sets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                PunkButton("+ ADD EXERCISE", onAdd, Modifier.weight(2f))
                Spacer(Modifier.width(8.dp))
                // On a past day (e.g. opened from the calendar) the useful copy is "repeat this workout today".
                if (isToday) PunkButton("⧉ COPY", { copying = true }, Modifier.weight(1f), BtnStyle.SECONDARY)
                else PunkButton("⧉ TO TODAY", { copyingToToday = true }, Modifier.weight(1f), BtnStyle.SECONDARY)
            }
        }
    }

    if (naming) {
        NameWorkoutDialog(
            current = workoutName,
            day = day,
            onDismiss = { naming = false },
            onSave = { n -> scope.launch { app.repo.setWorkoutName(day, n) }; naming = false },
        )
    }
    if (copying) {
        CopyWorkoutDialog(
            targetDay = day,
            onDismiss = { copying = false },
            onCopy = { from ->
                copying = false
                scope.launch {
                    val n = app.repo.copyWorkout(from, day)
                    ctx.toast(if (n == 0) "NOTHING TO COPY" else "COPIED $n SETS FROM ${shortDay(from)}")
                }
            },
        )
    }
    if (copyingToToday) {
        val label = workoutName.ifBlank { shortDay(day) }
        ConfirmDialog(
            title = "COPY TO TODAY",
            message = "Copy ${sets.size} sets from $label into today's log?",
            confirmText = "COPY",
            onConfirm = {
                copyingToToday = false
                scope.launch {
                    val n = app.repo.copyWorkout(day, today())
                    ctx.toast(if (n == 0) "NOTHING TO COPY" else "COPIED $n SETS TO TODAY")
                    if (n > 0) onDayChange(today())
                }
            },
            onDismiss = { copyingToToday = false },
        )
    }

    toClear?.let { ex ->
        ConfirmDialog(
            title = "REMOVE FROM DAY",
            message = "Delete all ${ex.name} sets logged on ${dayLabel(day)}?",
            onConfirm = { scope.launch { app.repo.deleteSetsFor(day, ex.id) }; toClear = null },
            onDismiss = { toClear = null },
        )
    }
}
