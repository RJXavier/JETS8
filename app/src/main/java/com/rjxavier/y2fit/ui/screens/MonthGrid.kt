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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.domain.today
import com.rjxavier.y2fit.ui.components.SquareBtn
import com.rjxavier.y2fit.ui.components.glossHighlight
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Monday-first month grid with ‹ › navigation. Days after today can't be picked,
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
            SquareBtn("‹") { onMonthChange(month.minusMonths(1)) }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                style = T.title, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            SquareBtn("›", enabled = month < thisMonth) { onMonthChange(month.plusMonths(1)) }
        }
        Spacer(Modifier.height(14.dp))
        Row {
            listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU").forEach {
                Text(it, style = T.tiny.copy(color = Y2K.Muted), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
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
            .padding(2.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(if (trained) Y2K.gloss(Y2K.Aqua) else SolidColor(Color.White.copy(alpha = 0.55f)))
            .border(
                if (isToday || isSelected) 2.dp else 1.dp,
                if (isSelected) Y2K.Violet else if (isToday) Y2K.Pink else Color.White,
                CircleShape,
            )
            .then(if (trained) Modifier.glossHighlight(0.5f) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(dayNum.toString(), style = T.bodyBold.copy(fontSize = 13.sp, color = if (trained) Y2K.Snow else Y2K.Ink))
    }
}
