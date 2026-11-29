package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.ui.components.HeaderNav
import com.rjxavier.jets8.ui.components.inked
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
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
            )
            Spacer(Modifier.height(4.dp))
        }
        Column(Modifier.fillMaxWidth().inked().padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, style = T.caps, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            // Cross-fade when paging between months.
            Crossfade(targetState = month, animationSpec = tween(180), label = "month") { m ->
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
                    isSelected -> Modifier.border(2.dp, Punk.Ink)
                    isToday && trained -> Modifier.border(2.5.dp, Punk.Yellow)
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
                color = if (trained) Punk.White else Punk.Ink,
            ),
        )
    }
}
