package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.clean
import com.rjxavier.jets8.domain.compact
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
fun CalendarScreen(selectedDay: Long, onPickDay: (Long) -> Unit) {
    val onPick: (Long) -> Unit = { Hints.used(Hints.CAL_DAY); onPickDay(it) }
    val vm = appViewModel { CalendarViewModel(it.repo) }
    val loaded by vm.data.collectAsState()
    val days = loaded?.days.orEmpty()
    val names = loaded?.names.orEmpty()
    val exNames = loaded?.exercises.orEmpty()
    val trained = loaded?.trained.orEmpty()

    var monthStr by rememberSaveable { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(selectedDay)).toString()) }
    var listOpen by rememberSaveable { mutableStateOf(false) }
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
    val u = LocalUnits.current
    val monthVolume = monthDays.sumOf { loaded?.volume?.get(it) ?: 0.0 }
    val prevMonth = ym.minusMonths(1)
    // Mid-month, compare like with like: the same days of last month, not all of it.
    val partial = ym == thisMonth
    val upTo = if (partial) minOf(LocalDate.ofEpochDay(today()).dayOfMonth, prevMonth.lengthOfMonth()) else prevMonth.lengthOfMonth()
    val prevSessions = trained.count { it in prevMonth.atDay(1).toEpochDay()..prevMonth.atDay(upTo).toEpochDay() }
    val prevLabel = prevMonth.month.name.take(3).lowercase().let { if (partial) "1–$upTo $it" else it }
    val monthSets = monthDays.sumOf { days[it]?.first ?: 0 }
    val (sessDelta, sessColor) = shortDelta(monthDays.size.toDouble(), prevSessions.toDouble())

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "CALENDAR") {
            HeaderNav(
                kicker = "${ym.year}",
                title = monthName(ym),
                onPrev = { monthStr = ym.minusMonths(1).toString() },
                onNext = { monthStr = ym.plusMonths(1).toString() },
                nextEnabled = ym < thisMonth,
                prevLabel = "Previous month",
                nextLabel = "Next month",
            )
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Page.Margin)) {
            MonthGrid(
                month = ym,
                onMonthChange = { monthStr = it.toString() },
                trained = trained,
                selectedDay = selectedDay,
                onPick = onPick,
                showNav = false,
                showLegend = true,
            )
            Spacer(Modifier.height(Page.Gap))
            // This month, its sets and the year so far, as one tile in three sections.
            val note = prevSessions > 0 || monthDays.isNotEmpty()
            SectionedTile(
                listOf(
                    listOf(
                        TileCell("SESSIONS", "${monthDays.size}", "", if (note) "$sessDelta vs $prevLabel" else "this month", if (note) sessColor else Color.Unspecified, weight = 1.3f),
                        TileCell("SETS", "$monthSets", "", if (monthDays.isNotEmpty()) "${(monthSets.toDouble() / monthDays.size).clean(1)} / session" else "this month"),
                        TileCell("LIFTED", compact(u.w(monthVolume)), u.wUnit, "this month"),
                    ),
                ),
                Modifier.flipIn(100),
            )
            Spacer(Modifier.height(Page.Gap))
            // The last 7 days of this month (ending today for the current one), folded until asked for.
            val end = minOf(today(), ym.atEndOfMonth().toEpochDay())
            val recent = monthDays.filter { it in end - 6..end }
            // The list follows the grid: it fades across when the month changes.
            AnimatedContent(
                targetState = ym to recent,
                transitionSpec = { fadeIn(Motion.medium()).togetherWith(fadeOut(Motion.quick())) },
                contentKey = { it.first },
                label = "monthList",
            ) { (_, list) ->
                PunkCard(
                    title = "LAST 7 DAYS",
                    trailing = {
                        Text("${list.size} ${if (list.size == 1) "session" else "sessions"}", style = T.tiny.copy(color = Punk.Muted))
                        FoldKey(listOpen, { listOpen = !listOpen }, "recent sessions")
                    },
                ) {
                    if (!listOpen) {
                        // Folded: just the days, newest first.
                        Text(
                            if (list.isEmpty()) "no workouts" else list.sortedDescending().joinToString(" · ") { d -> LocalDate.ofEpochDay(d).let { "${it.dayOfWeek.name.take(3)} ${it.dayOfMonth}" } },
                            style = T.tiny.copy(color = Punk.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        return@PunkCard
                    }
                    if (list.isEmpty()) EmptyLine("No workouts in these 7 days.")
                    list.forEachIndexed { i, d ->
                        if (i > 0) Hairline()
                        val (setCount, exCount) = days[d] ?: (0 to 0)
                        val date = LocalDate.ofEpochDay(d)
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(d) }.padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Date block: day number over its weekday, in a fixed column so the names line up.
                            Text(
                                date.dayOfMonth.toString(), style = T.display.copy(color = Punk.RedText),
                                textAlign = TextAlign.Center, modifier = Modifier.width(40.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                // No name: say what was trained instead of "unnamed".
                                val title = names[d] ?: exNames[d]?.let { l -> l.first() + if (l.size > 1) " +${l.size - 1}" else "" } ?: "workout"
                                Text(
                                    date.dayOfWeek.name.take(3) + " · " + title.uppercase(),
                                    style = T.title.copy(color = Punk.Ink),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text("$exCount ${if (exCount == 1) "exercise" else "exercises"} · $setCount ${if (setCount == 1) "set" else "sets"}", style = T.tiny.copy(color = Punk.Muted))
                            }
                            Spacer(Modifier.width(8.dp))
                            InkIcon(Glyph.NEXT, Punk.Ink, 18.dp)
                        }
                    }
                }
            }
            OnceHint(Hints.CAL_DAY, "tap a day to open its log", Modifier.padding(top = 10.dp))
        }
    }
}
