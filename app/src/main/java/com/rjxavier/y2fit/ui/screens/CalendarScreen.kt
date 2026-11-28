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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.domain.dayLabel
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K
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
        AppTitleBar("CALENDAR", "02")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Panel(title = "MONTH VIEW", code = ym.year.toString()) {
                MonthGrid(
                    month = ym,
                    onMonthChange = { monthStr = it.toString() },
                    trained = trainedSet,
                    selectedDay = selectedDay,
                    onPick = onPick,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Y2K.Aqua))
                    Text(" TRAINED   ", style = T.tiny)
                    Box(Modifier.size(10.dp).border(1.5.dp, Y2K.Pink, CircleShape))
                    Text(" TODAY   ", style = T.tiny)
                    Box(Modifier.size(10.dp).border(1.5.dp, Y2K.Violet, CircleShape))
                    Text(" SELECTED", style = T.tiny)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("THIS MONTH", "${monthDays.size}", Modifier.weight(1f), sub = "SESSIONS", valueColor = Y2K.Blue)
                StatTile("${ym.year}", "$sessionsThisYear", Modifier.weight(1f), sub = "SESSIONS")
                StatTile("ALL TIME", "${trainedSet.size}", Modifier.weight(1f), sub = "SESSIONS")
            }
            Spacer(Modifier.height(12.dp))
            Panel(title = "WORKOUTS THIS MONTH", code = "${monthDays.size}") {
                if (monthDays.isEmpty()) Text("NO WORKOUTS LOGGED THIS MONTH", style = T.label.copy(color = Y2K.Faint))
                monthDays.forEach { d ->
                    val sets = byDay[d].orEmpty()
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(d) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Orb(Y2K.Aqua, 10.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                (nameMap[d] ?: "Unnamed workout").uppercase(),
                                style = if (nameMap[d] != null) T.bodyBold else T.bodyBold.copy(color = Y2K.Faint),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${dayLabel(d)} · ${sets.map { it.exerciseId }.distinct().size} EXERCISES · ${sets.size} SETS",
                                style = T.tiny,
                            )
                        }
                        Text("›", style = T.title.copy(color = Y2K.Blue))
                    }
                    HLine()
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("TAP A DAY TO OPEN ITS LOG", style = T.tiny, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}
