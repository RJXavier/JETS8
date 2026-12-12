package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import com.rjxavier.jets8.ui.theme.Motion
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.dayLabel
import com.rjxavier.jets8.domain.shortDay
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.CopyViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import kotlinx.coroutines.flow.flowOf
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.Punk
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
        FieldLabel(dayLabel(day))
        PunkField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), placeholder = "Chest Day")
        Spacer(Modifier.height(14.dp))
        FieldLabel("QUICK PICKS")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NameSuggestions.forEach { s -> BoxChip(s.uppercase(), name.equals(s, ignoreCase = true), { name = s }) }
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopyWorkoutDialog(targetDay: Long, onDismiss: () -> Unit, onCopy: (fromDay: Long) -> Unit) {
    val vm = appViewModel { CopyViewModel(it.repo) }
    val exMap by vm.library.exercises.collectAsState()
    val nameMap by vm.names.collectAsState()
    val days by vm.days.collectAsState()
    val trained = remember(days, targetDay) { days.keys.filter { it != targetDay }.toHashSet() }
    val recent = remember(trained, targetDay) { trained.filter { it < targetDay }.sortedDescending().take(6) }

    var selected by remember { mutableStateOf<Long?>(null) }
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(targetDay))) }
    var gridOpen by remember { mutableStateOf(false) }

    // Default to the most recent earlier workout once data has loaded.
    LaunchedEffect(recent) {
        if (selected == null) recent.firstOrNull()?.let { d ->
            selected = d
            month = YearMonth.from(LocalDate.ofEpochDay(d))
        }
    }

    PunkDialog("COPY A WORKOUT", onDismiss) {
        FieldLabel("INTO ${dayLabel(targetDay)}")
        val already = days[targetDay] ?: 0
        if (already > 0) Callout("This day already has $already sets; copied sets are added on top.", Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        if (trained.isEmpty()) {
            EmptyLine("No other workouts logged yet.")
            Spacer(Modifier.height(14.dp))
            PunkButton("CLOSE", onDismiss, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
            return@PunkDialog
        }
        if (recent.isNotEmpty()) {
            FieldLabel("RECENT")
            // Recent workouts as boxed chips that wrap, so none hide off the edge.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recent.forEach { d ->
                    BoxChip(((nameMap[d]?.let { "$it · " } ?: "") + shortDay(d)).uppercase(), selected == d, {
                        selected = d
                        month = YearMonth.from(LocalDate.ofEpochDay(d))
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        // The full calendar is folded away; most copies come from the recent row.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FieldLabel("OR PICK ANY DAY", Modifier.weight(1f))
            FoldKey(gridOpen, { gridOpen = !gridOpen }, "calendar")
        }
        AnimatedVisibility(gridOpen, enter = expandVertically(Motion.medium()) + fadeIn(Motion.medium()), exit = shrinkVertically(Motion.short()) + fadeOut(Motion.short())) {
            MonthGrid(
                month = month,
                onMonthChange = { month = it },
                trained = trained,
                selectedDay = selected,
                onPick = { selected = it },
                canPick = { it in trained },
            )
        }
        Spacer(Modifier.height(12.dp))

        val sel = selected
        val sets by remember(sel) { sel?.let(vm::setsOn) ?: flowOf(emptyList()) }.collectAsState(emptyList())
        PunkCard(title = sel?.let { (nameMap[it] ?: "Unnamed workout") + " · " + shortDay(it) } ?: "Select a workout") {
            if (sets.isEmpty()) {
                EmptyLine("Pick a workout above to preview it.")
            } else {
                val perEx = sets.groupBy { it.exerciseId }.entries.toList()
                perEx.take(8).forEach { (exId, s) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            exMap[exId]?.name ?: "—", style = T.body,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text("${s.size} ${if (s.size == 1) "set" else "sets"}", style = T.tiny.copy(color = Punk.Muted))
                    }
                }
                if (perEx.size > 8) Text("+ ${perEx.size - 8} more", style = T.tiny)
                Spacer(Modifier.height(4.dp))
                LedChip("${perEx.size} EX · ${sets.size} SETS")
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
