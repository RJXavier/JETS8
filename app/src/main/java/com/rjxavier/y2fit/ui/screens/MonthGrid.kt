package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.domain.today
import com.rjxavier.y2fit.ui.components.HeaderNav
import com.rjxavier.y2fit.ui.components.inked
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val JP_MONTHS = listOf("一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月")

fun jpMonth(m: YearMonth): String = JP_MONTHS[m.monthValue - 1]

/** "NOVEMBER", or "NOVEMBER 2025" when it isn't the current year. */
fun monthTitle(m: YearMonth): String {
    val fmt = if (m.year == LocalDate.now().year) "MMMM" else "MMMM yyyy"
    return m.format(DateTimeFormatter.ofPattern(fmt, Locale.ENGLISH)).uppercase(Locale.ENGLISH)
}

/**
 * Monday-first month grid on a black panel, so the month stands out from the cream page.
 * Trained days are red squares, today has a yellow outline and the selected day a white one.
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
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = (offset + days + 6) / 7

    Column {
        if (showNav) {
            HeaderNav(
                kicker = jpMonth(month),
                title = monthTitle(month),
                onPrev = { onMonthChange(month.minusMonths(1)) },
                onNext = { onMonthChange(month.plusMonths(1)) },
                nextEnabled = month < thisMonth,
            )
            Spacer(Modifier.height(4.dp))
        }
        Column(Modifier.fillMaxWidth().inked(fill = Punk.Ink).padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, style = T.caps.copy(color = Punk.LedDim), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until 7) {
                        val dayNum = r * 7 + c - offset + 1
                        if (dayNum in 1..days) {
                            val epoch = month.atDay(dayNum).toEpochDay()
                            DayCell(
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
}

@Composable
private fun DayCell(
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
            .padding(2.dp)
            .alpha(if (enabled || trained) 1f else 0.4f)
            .then(if (trained) Modifier.background(Punk.Red) else Modifier)
            .then(
                when {
                    isSelected -> Modifier.border(2.dp, Punk.White)
                    isToday -> Modifier.border(2.dp, Punk.Yellow)
                    else -> Modifier
                },
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            dayNum.toString(),
            style = (if (trained) T.chip else T.body).copy(
                fontSize = 13.sp,
                color = when {
                    trained -> Punk.White
                    isToday -> Punk.Yellow
                    else -> Punk.LedDim
                },
            ),
        )
    }
}
