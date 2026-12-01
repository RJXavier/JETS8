package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.ui.components.HeaderNav
import com.rjxavier.jets8.ui.components.inked
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPOKEN = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

private val JP_MONTHS = listOf("一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月")

fun jpMonth(m: YearMonth): String = JP_MONTHS[m.monthValue - 1]

/** "NOVEMBER", or "NOVEMBER 2025" when it isn't the current year. */
fun monthTitle(m: YearMonth): String {
    val fmt = if (m.year == LocalDate.now().year) "MMMM" else "MMMM yyyy"
    return m.format(DateTimeFormatter.ofPattern(fmt, Locale.ENGLISH)).uppercase(Locale.ENGLISH)
}

/**
 * Monday-first month grid on a white card, like the other cards. Trained days are red squares,
 * today is yellow (or red with a yellow edge if trained) and the selected day has an ink outline.
 * Future days can't be picked, and you can't page past the current month. [showNav] adds
 * its own ‹ month › row (the Calendar tab puts that in its header instead).
 */
@Composable
fun MonthGrid(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    trained: Set<Long>,
    selectedDay: Long?,
    onPick: (Long) -> Unit,
    canPick: (Long) -> Boolean = { true },
    showNav: Boolean = true,
) {
    val t = today()
    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(t))

    Column {
        if (showNav) {
            HeaderNav(
                kicker = jpMonth(month),
                title = monthTitle(month),
                onPrev = { onMonthChange(month.minusMonths(1)) },
                onNext = { onMonthChange(month.plusMonths(1)) },
                nextEnabled = month < thisMonth,
                prevLabel = "Previous month",
                nextLabel = "Next month",
            )
            Spacer(Modifier.height(4.dp))
        }
        Column(Modifier.fillMaxWidth().inked().padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row(Modifier.padding(bottom = 6.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                    Text(d, style = T.caps.copy(color = if (i >= 5) Punk.Red else Punk.Muted), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Punk.Hair))
            Spacer(Modifier.height(4.dp))
            // Months slide in from the side you paged towards.
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(Motion.medium()) { it / 4 * dir } + fadeIn(Motion.medium()))
                        .togetherWith(slideOutHorizontally(Motion.short()) { -it / 4 * dir } + fadeOut(Motion.short()))
                },
                label = "month",
            ) { m ->
                val offset = m.atDay(1).dayOfWeek.value - 1
                val days = m.lengthOfMonth()
                Column {
                    for (r in 0 until (offset + days + 6) / 7) {
                        Row {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - offset + 1
                                if (dayNum in 1..days) {
                                    val epoch = m.atDay(dayNum).toEpochDay()
                                    DayCell(
                                        date = m.atDay(dayNum),
                                        dayNum = dayNum,
                                        trained = epoch in trained,
                                        isToday = epoch == t,
                                        isSelected = epoch == selectedDay,
                                        enabled = epoch <= t && canPick(epoch),
                                        modifier = Modifier.weight(1f),
                                    ) { onPick(epoch) }
                                } else {
                                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                }
            }
            // Key for the colours, kept small at the foot of the card.
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendKey(Modifier.background(Punk.Red), "trained")
                LegendKey(Modifier.background(Punk.Yellow), "today")
                if (selectedDay != null) LegendKey(Modifier.border(1.5.dp, Punk.Ink), "selected")
            }
        }
    }
}

@Composable
private fun LegendKey(swatch: Modifier, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).then(swatch))
        Spacer(Modifier.width(5.dp))
        Text(label, style = T.tiny)
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    dayNum: Int,
    trained: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .aspectRatio(1f)
            .padding(2.5.dp)
            .alpha(if (enabled || trained) 1f else 0.35f)
            .background(
                when {
                    trained -> Punk.Red
                    isToday -> Punk.Yellow
                    else -> Punk.Card
                },
            )
            .then(
                when {
                    isSelected -> Modifier.border(2.5.dp, Punk.Ink)
                    isToday && trained -> Modifier.border(2.5.dp, Punk.Yellow)
                    else -> Modifier
                },
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = date.format(SPOKEN) + (if (trained) ", trained" else "") + (if (isToday) ", today" else "")
                if (isSelected) selected = true
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            dayNum.toString(),
            style = (if (trained) T.title else T.calDay).copy(
                color = when {
                    trained -> Punk.White
                    isToday -> Punk.Black
                    else -> Punk.Ink
                },
            ),
        )
    }
}
