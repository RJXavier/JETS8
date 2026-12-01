package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.clean
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.CalendarViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(selectedDay: Long, onPick: (Long) -> Unit) {
    val vm = appViewModel { CalendarViewModel(it.repo) }
    val loaded by vm.data.collectAsState()
    val days = loaded?.days.orEmpty()
    val names = loaded?.names.orEmpty()
    val trained = loaded?.trained.orEmpty()

    var monthStr by rememberSaveable { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(selectedDay)).toString()) }
    // Jump to the selected day's month whenever the day changes elsewhere (e.g. paging on Log).
    var monthFor by rememberSaveable { mutableLongStateOf(selectedDay) }
    if (monthFor != selectedDay) {
        monthFor = selectedDay
        monthStr = YearMonth.from(LocalDate.ofEpochDay(selectedDay)).toString()
    }
    val ym = YearMonth.parse(monthStr)
    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(today()))

    val monthDays = remember(trained, ym) {
        val range = ym.atDay(1).toEpochDay()..ym.atEndOfMonth().toEpochDay()
        trained.filter { it in range }.sortedDescending()
    }
    val yearRange = LocalDate.of(ym.year, 1, 1).toEpochDay()..LocalDate.of(ym.year, 12, 31).toEpochDay()
    val sessionsThisYear = trained.count { it in yearRange }
    val prevMonth = ym.minusMonths(1)
    val prevSessions = trained.count { it in prevMonth.atDay(1).toEpochDay()..prevMonth.atEndOfMonth().toEpochDay() }
    val monthSets = monthDays.sumOf { days[it]?.first ?: 0 }
    val (sessDelta, sessColor) = shortDelta(monthDays.size.toDouble(), prevSessions.toDouble())

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "CALENDAR", jp = "カレンダー") {
            HeaderNav(
                // The title already carries the year for other years, so only this year's kicker names it.
                kicker = if (ym.year == thisMonth.year) "${jpMonth(ym)} · ${ym.year}" else jpMonth(ym),
                title = monthTitle(ym),
                onPrev = { monthStr = ym.minusMonths(1).toString() },
                onNext = { monthStr = ym.plusMonths(1).toString() },
                nextEnabled = ym < thisMonth,
                prevLabel = "Previous month",
                nextLabel = "Next month",
            )
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Page.Margin)) {
            // Same headline card as Stats and Body: this month, its sets, and the year so far.
            HeadlineStrip(
                HeadlineCell(
                    "SESSIONS", "${monthDays.size}", "this month",
                    if (prevSessions > 0 || monthDays.isNotEmpty()) "$sessDelta vs ${prevMonth.month.name.take(3).lowercase()}" else "", sessColor,
                ),
                HeadlineCell(
                    "SETS", "$monthSets", "this month",
                    if (monthDays.isNotEmpty()) "${(monthSets.toDouble() / monthDays.size).clean(1)} per session" else "",
                ),
                HeadlineCell("YEAR", "$sessionsThisYear", "sessions in ${ym.year}", "${trained.size} all time"),
            )
            Spacer(Modifier.height(Page.Gap))
            MonthGrid(
                month = ym,
                onMonthChange = { monthStr = it.toString() },
                trained = trained,
                selectedDay = selectedDay,
                onPick = onPick,
                showNav = false,
            )
            Spacer(Modifier.height(Page.Gap))
            SectionLabel("SESSIONS · ${monthTitle(ym)}")
            // The list follows the grid: it fades across when the month changes.
            AnimatedContent(
                targetState = ym to monthDays,
                transitionSpec = { fadeIn(Motion.medium()).togetherWith(fadeOut(Motion.quick())) },
                contentKey = { it.first },
                label = "monthList",
            ) { (_, list) ->
                PunkCard {
                    if (list.isEmpty()) EmptyLine("No workouts logged this month.")
                    list.forEachIndexed { i, d ->
                        if (i > 0) Hairline()
                        val (setCount, exCount) = days[d] ?: (0 to 0)
                        val date = LocalDate.ofEpochDay(d)
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(d) }.padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Date block: day number over its weekday, in a fixed column so the names line up.
                            Column(Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(date.dayOfMonth.toString(), style = T.dayNum)
                                Text(date.dayOfWeek.name.take(3), style = T.micro)
                            }
                            Spacer(Modifier.width(12.dp))
                            Box(Modifier.width(1.dp).height(30.dp).background(Punk.Hair))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    names[d] ?: "Unnamed workout",
                                    style = T.bodyBold.copy(color = if (names[d] != null) Punk.Ink else Punk.Faint),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text("$exCount ${if (exCount == 1) "exercise" else "exercises"} · $setCount sets", style = T.tiny)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("›", style = T.head.copy(color = Punk.Faint), modifier = Modifier.clearAndSetSemantics { })
                        }
                    }
                }
            }
            Hint("tap a day to open its log", Modifier.padding(top = 10.dp))
        }
    }
}
