package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.domain.dayLabel
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.BlobShape
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(selectedDay: Long, onPick: (Long) -> Unit) {
    val app = rememberApp()
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val names by app.repo.workoutDays.collectAsState(initial = emptyList())
    val byDay = remember(allSets) { allSets.groupBy { it.epochDay } }
    val trainedSet = remember(byDay) { byDay.keys.toHashSet() }
    val nameMap = remember(names) { names.associate { it.epochDay to it.name } }
    var monthStr by rememberSaveable { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(selectedDay)).toString()) }
    val ym = YearMonth.parse(monthStr)

    val monthStart = ym.atDay(1).toEpochDay()
    val monthEnd = ym.atEndOfMonth().toEpochDay()
    val monthDays = trainedSet.filter { it in monthStart..monthEnd }.sortedDescending()
    val yearStart = LocalDate.of(ym.year, 1, 1).toEpochDay()
    val yearEnd = LocalDate.of(ym.year, 12, 31).toEpochDay()
    val sessionsThisYear = trainedSet.count { it in yearStart..yearEnd }

    Column(Modifier.fillMaxSize()) {
        TitleBar("CALENDAR", "カレンダー")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth().inked()) {
                Box(Modifier.fillMaxWidth().height(6.dp).background(Punk.Red))
                Column(Modifier.padding(10.dp)) {
                    MonthGrid(
                        month = ym,
                        onMonthChange = { monthStr = it.toString() },
                        trained = trainedSet,
                        selectedDay = selectedDay,
                        onPick = onPick,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(Punk.Red, BlobShape).border(1.5.dp, Punk.Ink, BlobShape))
                        Text(" TRAINED   ", style = T.tiny)
                        Box(Modifier.size(12.dp).border(3.dp, Punk.Yellow, CircleShape))
                        Text(" TODAY   ", style = T.tiny)
                        Box(Modifier.size(12.dp).border(2.dp, Punk.Ink, CircleShape))
                        Text(" SELECTED", style = T.tiny)
                    }
                }
                Box(Modifier.fillMaxWidth().height(6.dp).background(Punk.Red))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LedTile("THIS MONTH", "${monthDays.size}", Modifier.weight(1f), sub = "SESSIONS")
                LedTile("${ym.year}", "$sessionsThisYear", Modifier.weight(1f), sub = "SESSIONS")
                LedTile("ALL TIME", "${trainedSet.size}", Modifier.weight(1f), sub = "SESSIONS")
            }
            PunkCard(title = "WORKOUTS THIS MONTH", tape = true) {
                if (monthDays.isEmpty()) Text("NO WORKOUTS LOGGED THIS MONTH", style = T.label.copy(color = Punk.Faint))
                monthDays.forEach { d ->
                    val sets = byDay[d].orEmpty()
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(d) }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (nameMap[d] ?: "Unnamed workout").uppercase(),
                                style = T.title.copy(color = if (nameMap[d] != null) Punk.Red else Punk.Faint),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${dayLabel(d)} · ${sets.map { it.exerciseId }.distinct().size} EXERCISES · ${sets.size} SETS",
                                style = T.tiny,
                            )
                        }
                        Text("›", style = T.head)
                    }
                    DashLine()
                }
            }
            Hint("TAP A DAY TO OPEN ITS LOG")
        }
    }
}
