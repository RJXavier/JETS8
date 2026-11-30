package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage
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
    // Jump to the selected day's month whenever the day changes elsewhere (e.g. paging on Log).
    var monthFor by rememberSaveable { mutableLongStateOf(selectedDay) }
    if (monthFor != selectedDay) {
        monthFor = selectedDay
        monthStr = YearMonth.from(LocalDate.ofEpochDay(selectedDay)).toString()
    }
    val ym = YearMonth.parse(monthStr)
    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(today()))

    val monthStart = ym.atDay(1).toEpochDay()
    val monthEnd = ym.atEndOfMonth().toEpochDay()
    val monthDays = trainedSet.filter { it in monthStart..monthEnd }.sortedDescending()
    val yearStart = LocalDate.of(ym.year, 1, 1).toEpochDay()
    val yearEnd = LocalDate.of(ym.year, 12, 31).toEpochDay()
    val sessionsThisYear = trainedSet.count { it in yearStart..yearEnd }

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "CAL", jp = "カレンダー") {
            HeaderNav(
                kicker = "${jpMonth(ym)} · ${monthDays.size} sessions",
                title = monthTitle(ym),
                onPrev = { monthStr = ym.minusMonths(1).toString() },
                onNext = { monthStr = ym.plusMonths(1).toString() },
                nextEnabled = ym < thisMonth,
            )
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 12.dp)) {
            MonthGrid(
                month = ym,
                onMonthChange = { monthStr = it.toString() },
                trained = trainedSet,
                selectedDay = selectedDay,
                onPick = onPick,
                showNav = false,
            )
            Text(
                "$sessionsThisYear in ${ym.year} · ${trainedSet.size} all time",
                style = T.tiny.copy(color = Punk.Muted).onPage(), modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
            )
            SectionLabel("THIS MONTH")
            PunkCard {
                if (monthDays.isEmpty()) Text("No workouts logged this month.", style = T.label, modifier = Modifier.padding(vertical = 6.dp))
                monthDays.forEachIndexed { i, d ->
                    if (i > 0) Hairline()
                    val sets = byDay[d].orEmpty()
                    val exCount = sets.map { it.exerciseId }.distinct().size
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(d) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(LocalDate.ofEpochDay(d).dayOfMonth.toString(), style = T.head, modifier = Modifier.width(34.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                nameMap[d] ?: "Unnamed workout",
                                style = T.bodyBold.copy(color = if (nameMap[d] != null) Punk.Ink else Punk.Faint),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text("$exCount ${if (exCount == 1) "exercise" else "exercises"} · ${sets.size} sets", style = T.tiny.copy(color = Punk.Faint))
                        }
                        Text("›", style = T.head)
                    }
                }
            }
            Hint("tap a day to open its log", Modifier.padding(top = 10.dp))
        }
    }
}
