package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.domain.dayLabel
import com.rjxavier.y2fit.domain.shortDay
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Punk
import java.time.LocalDate
import java.time.YearMonth

private val NameSuggestions = listOf(
    "Chest Day", "Back Day", "Leg Day", "Shoulder Day", "Arm Day",
    "Chest & Tri Day", "Back & Bi Day", "Push", "Pull", "Upper Body",
    "Lower Body", "Full Body", "Cardio",
)

/** Name a day's whole session, e.g. "Chest & Tri Day". Saving a blank name clears it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NameWorkoutDialog(current: String, day: Long, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    PunkDialog("NAME WORKOUT", onDismiss) {
        Text(dayLabel(day), style = T.label)
        Spacer(Modifier.height(8.dp))
        PunkField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), placeholder = "Chest Day")
        Spacer(Modifier.height(12.dp))
        Text("QUICK PICKS", style = T.tiny)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NameSuggestions.forEach { s -> SlantTab(s.uppercase(), name.equals(s, ignoreCase = true), { name = s }) }
        }
        Spacer(Modifier.height(18.dp))
        Row {
            if (current.isNotBlank()) {
                PunkButton("CLEAR", { onSave("") }, Modifier.weight(1f), BtnStyle.SECONDARY)
                Spacer(Modifier.width(8.dp))
            } else {
                PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
                Spacer(Modifier.width(8.dp))
            }
            PunkButton("SAVE", { onSave(name) }, Modifier.weight(1f), enabled = name.isNotBlank())
        }
    }
}

/**
 * Pick any past workout on a calendar and copy all of its sets (and its name) onto [targetDay].
 */
@Composable
fun CopyWorkoutDialog(targetDay: Long, onDismiss: () -> Unit, onCopy: (fromDay: Long) -> Unit) {
    val app = rememberApp()
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val names by app.repo.workoutDays.collectAsState(initial = emptyList())
    val exMap = remember(exercises) { exercises.associateBy { it.id } }
    val nameMap = remember(names) { names.associate { it.epochDay to it.name } }
    val byDay = remember(allSets, targetDay) { allSets.filter { it.epochDay != targetDay }.groupBy { it.epochDay } }
    val trained = remember(byDay) { byDay.keys.toHashSet() }
    val recent = remember(byDay, targetDay) { byDay.keys.filter { it < targetDay }.sortedDescending().take(6) }

    var selected by remember { mutableStateOf<Long?>(null) }
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(targetDay))) }

    // Default to the most recent earlier workout once data has loaded.
    LaunchedEffect(recent) {
        if (selected == null) recent.firstOrNull()?.let { d ->
            selected = d
            month = YearMonth.from(LocalDate.ofEpochDay(d))
        }
    }

    PunkDialog("COPY A WORKOUT", onDismiss) {
        Text("INTO ${dayLabel(targetDay)}", style = T.label)
        Spacer(Modifier.height(10.dp))
        if (trained.isEmpty()) {
            Text("NO OTHER WORKOUTS LOGGED YET", style = T.label.copy(color = Punk.Faint))
            Spacer(Modifier.height(14.dp))
            PunkButton("CLOSE", onDismiss, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
            return@PunkDialog
        }
        if (recent.isNotEmpty()) {
            Text("RECENT", style = T.tiny)
            Spacer(Modifier.height(6.dp))
            ChipRow(
                options = recent.map { (nameMap[it] ?: shortDay(it)).uppercase() },
                selected = recent.indexOf(selected),
            ) { i ->
                selected = recent[i]
                month = YearMonth.from(LocalDate.ofEpochDay(recent[i]))
            }
            Spacer(Modifier.height(12.dp))
        }
        Text("OR PICK ANY DAY", style = T.tiny)
        Spacer(Modifier.height(6.dp))
        MonthGrid(
            month = month,
            onMonthChange = { month = it },
            trained = trained,
            selectedDay = selected,
            onPick = { selected = it },
            canPick = { it in trained },
        )
        Spacer(Modifier.height(12.dp))

        val sel = selected
        val sets = sel?.let { byDay[it] }.orEmpty()
        PunkCard(title = sel?.let { (nameMap[it] ?: "Unnamed workout") + " · " + shortDay(it) } ?: "Select a workout") {
            if (sets.isEmpty()) {
                Text("TAP A HIGHLIGHTED DAY", style = T.label.copy(color = Punk.Faint))
            } else {
                val perEx = sets.groupBy { it.exerciseId }.entries.toList()
                perEx.take(8).forEach { (exId, s) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (exMap[exId]?.name ?: "—").uppercase(), style = T.body,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text("× ${s.size}", style = T.label.copy(color = Punk.Red))
                    }
                }
                if (perEx.size > 8) Text("+ ${perEx.size - 8} MORE", style = T.tiny)
                Spacer(Modifier.height(4.dp))
                Text("${perEx.size} EXERCISES · ${sets.size} SETS", style = T.tiny)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row {
            PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton("COPY", { sel?.let(onCopy) }, Modifier.weight(1f), enabled = sets.isNotEmpty())
        }
    }
}
