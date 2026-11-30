package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor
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

    // Null until the day's sets arrive, so the empty card doesn't flash on every day change.
    val loadedSets by remember(day) { app.repo.setsOnDay(day) }.collectAsState(initial = null)
    val sets = loadedSets.orEmpty()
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
        AppHeader(section = "LOG", jp = "筋トレ") {
            HeaderNav(
                kicker = "${relativeDay(day)} · ${jpWeekday(day)}",
                title = headerDay(day),
                onPrev = { onDayChange(day - 1) },
                onNext = { if (day < t) onDayChange(day + 1) },
                nextEnabled = !isToday,
                kickerColor = if (isToday) Punk.Red else Punk.Blue,
                onTitleClick = onOpenCalendar,
                onTitleLongClick = { onDayChange(t) },
            )
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable { naming = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (workoutName.isNotBlank()) {
                            Text(workoutName.uppercase(), style = T.head, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text("  ✎", style = T.tiny.copy(color = Punk.Faint))
                        } else {
                            Text("✎ Name this workout", style = T.label.copy(color = Punk.Faint))
                        }
                    }
                    if (!isToday) {
                        TextAction("⟲ TODAY", { onDayChange(t) }, style = T.chip, color = Punk.Blue)
                    }
                    if (sets.isNotEmpty()) {
                        val volume = sets.sumOf { it.weightKg * it.reps }
                        LedStrip("${grouped.size} EX · ${sets.size} SETS · ${compact(u.w(volume))} ${u.wUnit}", fontSize = 13)
                    }
                }
            }
            if (loadedSets?.isEmpty() == true) {
                item {
                    PunkCard(title = "Nothing logged yet") {
                        Text("Add an exercise, or copy a past workout into this day.", style = T.label)
                        Spacer(Modifier.height(10.dp))
                        PunkButton("+ ADD EXERCISE", onAdd, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        PunkButton("⧉ COPY A WORKOUT", { copying = true }, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            items(grouped, key = { it.key }) { entry ->
                val exId = entry.key
                val ex = exMap[exId]
                val cat = ex?.let { catMap[it.categoryId] }
                val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                val isCollapsed = exId in collapsed
                Box(Modifier.combinedClickable(onClick = { onOpenExercise(exId) }, onLongClick = { toClear = ex })) {
                    PunkCard(
                        title = ex?.name ?: "…",
                        dot = cat?.let { catColor(it.id) },
                        dashed = isCollapsed,
                        trailing = {
                            Text(
                                if (isCollapsed) {
                                    val top = entry.value.maxByOrNull { prKey(it, type) }
                                    "${entry.value.size} sets" + (top?.let { " · ${formatSet(it, type, u)}" } ?: "")
                                } else cat?.name?.uppercase().orEmpty(),
                                style = T.tiny.copy(color = Punk.Faint), maxLines = 1,
                            )
                            if (isCollapsed && entry.value.any { it.id in bestIds }) { Spacer(Modifier.width(4.dp)); Star(12) }
                            val turn by animateFloatAsState(if (isCollapsed) -90f else 0f, tween(180), label = "fold")
                            Text(
                                "▾",
                                style = T.head.copy(fontSize = 15.sp),
                                modifier = Modifier
                                    .clickable { collapsed = if (isCollapsed) collapsed - exId else collapsed + exId }
                                    .padding(start = 10.dp, end = 2.dp)
                                    .graphicsLayer { rotationZ = turn },
                            )
                        },
                    ) {
                        if (!isCollapsed) {
                            entry.value.forEachIndexed { i, s -> SetRow(s, type, u, isBest = s.id in bestIds, first = i == 0) }
                        }
                    }
                }
            }
            if (sets.isNotEmpty()) {
                item { Hint("tap a card to edit · hold to remove · ▾ to fold") }
            }
        }
        if (sets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                PunkButton("+ ADD EXERCISE", onAdd, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                // On a past day (e.g. opened from the calendar) the useful copy is "repeat this workout today".
                if (isToday) PunkButton("⧉", { copying = true }, Modifier.width(Ctl.Height + 2.dp), BtnStyle.SECONDARY)
                else PunkButton("⧉ TO TODAY", { copyingToToday = true }, style = BtnStyle.SECONDARY)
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
        val alreadyToday = allSets.count { it.epochDay == today() }
        ConfirmDialog(
            title = "COPY TO TODAY",
            message = "Copy ${sets.size} sets from $label into today's log?" +
                if (alreadyToday > 0) " Today already has $alreadyToday sets; these are added on top." else "",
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

/** "SUN 29 NOV", with the year added when it isn't this year. */
private fun headerDay(day: Long): String {
    val label = dayLabel(day)
    return if (java.time.LocalDate.ofEpochDay(day).year == java.time.LocalDate.now().year) label.substringBeforeLast(' ') else label
}
