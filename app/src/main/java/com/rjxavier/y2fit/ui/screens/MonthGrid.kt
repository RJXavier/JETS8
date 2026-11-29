package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.domain.today
import com.rjxavier.y2fit.ui.components.IconBtn
import com.rjxavier.y2fit.ui.theme.BlobShape
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val JP_MONTHS = listOf("一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月")

/**
 * Monday-first month grid under a station-sign style month header. Trained days are red marker
 * blobs, today has a yellow ring, the selected day an ink ring. Future days can't be picked,
 * and you can't page past the current month.
 */
@Composable
fun MonthGrid(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    trained: Set<Long>,
    selectedDay: Long?,
    onPick: (Long) -> Unit,
    canPick: (Long) -> Boolean = { true },
) {
    val t = today()
    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(t))
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = (offset + days + 6) / 7

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBtn("‹") { onMonthChange(month.minusMonths(1)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(JP_MONTHS[month.monthValue - 1], style = T.jp.copy(color = Punk.Red, fontSize = 12.sp))
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                    style = T.head,
                )
            }
            IconBtn("›", enabled = month < thisMonth) { onMonthChange(month.plusMonths(1)) }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU").forEach {
                Text(it, style = T.chip.copy(color = Punk.Muted), textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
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
            .alpha(if (enabled) 1f else 0.35f)
            .then(if (isSelected) Modifier.border(2.5.dp, Punk.Ink, CircleShape) else Modifier)
            .padding(3.dp)
            .then(if (isToday) Modifier.border(3.dp, Punk.Yellow, CircleShape).padding(1.dp) else Modifier)
            .then(if (trained) Modifier.background(Punk.Red, BlobShape).border(2.dp, Punk.Ink, BlobShape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            dayNum.toString(),
            style = (if (trained) T.chip else T.body).copy(fontSize = 13.sp, color = if (trained) Punk.White else Punk.Ink),
        )
    }
}
