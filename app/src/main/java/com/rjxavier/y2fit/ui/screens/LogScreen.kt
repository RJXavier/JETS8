package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.ui.theme.PillShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K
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
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())
    val exMap = remember(exercises) { exercises.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }
    val grouped = remember(sets) { sets.groupBy { it.exerciseId }.entries.toList() }
    var toClear by remember { mutableStateOf<Exercise?>(null) }
    val workoutDay by remember(day) { app.repo.workoutDay(day) }.collectAsState(initial = null)
    val workoutName = workoutDay?.name.orEmpty()
    var naming by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    var copyingToToday by remember { mutableStateOf(false) }
    val isToday = day >= today()

    Column(Modifier.fillMaxSize()) {
        AppTitleBar("TRAINING LOG", "01")

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SquareBtn("‹") { onDayChange(day - 1) }
            Column(
                Modifier.weight(1f).combinedClickable(onClick = onOpenCalendar, onLongClick = { onDayChange(today()) }),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(relativeDay(day), style = T.label.copy(color = if (day == today()) Y2K.Blue else Y2K.Pink))
                Text(dayLabel(day), style = T.title, textAlign = TextAlign.Center)
            }
            SquareBtn("›", enabled = !isToday) { if (day < today()) onDayChange(day + 1) }
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (workoutName.isNotBlank()) {
                Row(
                    Modifier.clip(PillShape).background(Y2K.TileBrush).border(1.dp, Color.White, PillShape)
                        .clickable { naming = true }.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Orb(Y2K.PinkGlow, 12.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(workoutName.uppercase(), style = T.holo.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                    Text("✎", style = T.label)
                }
            } else {
                Y2KChip("✎ NAME THIS WORKOUT", selected = false, onClick = { naming = true })
            }
        }
        if (!isToday) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Y2KChip("⟲ JUMP TO TODAY", selected = false, onClick = { onDayChange(today()) })
            }
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val volume = sets.sumOf { it.weightKg * it.reps }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("EXERCISES", grouped.size.toString(), Modifier.weight(1f))
                    StatTile("SETS", sets.size.toString(), Modifier.weight(1f))
                    StatTile("VOLUME", "${compact(u.w(volume))} ${u.wUnit}", Modifier.weight(1f), valueColor = Y2K.Blue)
                }
            }
            if (sets.isEmpty()) {
                item {
                    Panel(title = "EMPTY LOG // NO DATA", code = "00") {
                        Text("Nothing logged for this day yet.", style = T.body.copy(color = Y2K.Muted))
                        Spacer(Modifier.height(14.dp))
                        Y2KButton("+ ADD EXERCISE", onAdd, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Y2KButton(
                            "⧉ COPY A WORKOUT",
                            onClick = { copying = true },
                            modifier = Modifier.fillMaxWidth(),
                            style = BtnStyle.GHOST,
                        )
                    }
                }
            }
            items(grouped, key = { it.key }) { entry ->
                val ex = exMap[entry.key]
                val cat = ex?.let { catMap[it.categoryId] }
                val accent = cat?.let { catColor(it.id) } ?: Y2K.Blue
                Box(
                    Modifier.combinedClickable(
                        onClick = { onOpenExercise(entry.key) },
                        onLongClick = { toClear = ex },
                    ),
                ) {
                    Panel(title = ex?.name ?: "…", code = cat?.name ?: "", accent = accent) {
                        val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                        entry.value.forEachIndexed { i, s -> SetRow(i + 1, s, type, u, isPr = false) }
                        if (type == ExerciseType.WEIGHT_REPS) {
                            Spacer(Modifier.height(4.dp))
                            HLine()
                            Spacer(Modifier.height(6.dp))
                            val vol = entry.value.sumOf { it.weightKg * it.reps }
                            val best = entry.value.maxOfOrNull { e1rm(it.weightKg, it.reps) } ?: 0.0
                            Text(
                                "VOL ${compact(u.w(vol))} ${u.wUnit}  //  TOP E1RM ${u.w(best).clean(1)} ${u.wUnit}",
                                style = T.tiny.copy(color = Y2K.Muted),
                            )
                        }
                    }
                }
            }
            if (sets.isNotEmpty()) {
                item {
                    Text(
                        "TAP A CARD TO EDIT // HOLD TO REMOVE",
                        style = T.tiny, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (sets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Y2KButton("+ ADD EXERCISE", onAdd, Modifier.weight(2f))
                Spacer(Modifier.width(8.dp))
                // On a past day (e.g. opened from the calendar) the useful copy is "repeat this workout today".
                if (isToday) Y2KButton("⧉ COPY", { copying = true }, Modifier.weight(1f), BtnStyle.GHOST)
                else Y2KButton("⧉ TO TODAY", { copyingToToday = true }, Modifier.weight(1f), BtnStyle.GHOST)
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
