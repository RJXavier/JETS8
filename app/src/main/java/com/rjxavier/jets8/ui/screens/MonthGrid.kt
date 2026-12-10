package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.ui.components.HeaderNav
import com.rjxavier.jets8.ui.components.dashedBorder
import com.rjxavier.jets8.ui.components.inked
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.delay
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
    /** The colour key under the grid; the Calendar tab, seen every day, leaves it out. */
    showLegend: Boolean = true,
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
        // Straight on the paper: each day is its own small tile, so no card around them.
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(bottom = 6.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                    Text(d, style = T.caps.copy(color = if (i >= 5) Punk.Red else Punk.Muted), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            // Months slide in from the side you paged towards.
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(Motion.glide()) { it / 4 * dir } + fadeIn(Motion.medium()))
                        .togetherWith(slideOutHorizontally(Motion.short()) { -it / 4 * dir } + fadeOut(Motion.short()))
                },
                label = "month",
            ) { m ->
                val offset = m.atDay(1).dayOfWeek.value - 1
                val days = m.lengthOfMonth()
                // Trained days stamp in one after another as the month arrives.
                val stampOrder = remember(m, trained) {
                    (1..days).map { m.atDay(it).toEpochDay() }.filter { it in trained }.withIndex().associate { (i, e) -> e to i }
                }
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
                                        stamp = stampOrder[epoch] ?: -1,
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
            if (showLegend) Spacer(Modifier.height(6.dp))
            if (showLegend) Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendKey(Modifier.background(Punk.Red).border(1.5.dp, Punk.Ink), "trained")
                LegendKey(Modifier.background(Punk.Yellow).border(1.5.dp, Punk.Ink), "today")
                LegendKey(Modifier.dashedBorder(1.dp, Punk.Ink.copy(alpha = 0.5f)), "ahead")
                if (selectedDay != null) LegendKey(Modifier.border(1.5.dp, Punk.Ink), "selected")
            }
        }
    }
}

@Composable
private fun LegendKey(swatch: Modifier, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).then(swatch))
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
    /** Order among the month's trained days for the stamp-in, or -1 for no stamp. */
    stamp: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    // Keyed on whether it stamps, so days that load in (or get trained) after the grid still stamp.
    val stamping = stamp >= 0
    val hit = remember(stamping) { Animatable(if (stamping) 0f else 1f) }
    if (stamping) LaunchedEffect(Unit) { delay(Motion.stagger(stamp).toLong()); hit.animateTo(1f, Motion.pop()) }
    // One rule for today: yellow means today. Untrained, the cell is yellow; trained, it stays a
    // red sticker with a yellow band along its foot. No looping animation.
    Box(
        modifier
            .aspectRatio(1f)
            .graphicsLayer {
                // Stamp: from 1.6x with a slight twist down to its place.
                val v = hit.value
                val sc = 1.6f - 0.6f * v
                scaleX = sc; scaleY = sc
                rotationZ = (1f - v) * -8f
                alpha = v.coerceIn(0f, 1f)
            }
            .padding(2.5.dp)
            .then(
                when {
                    // Trained: a red sticker with an ink edge and a small hard shadow.
                    trained -> Modifier.inked(fill = Punk.Red, offset = 2.dp, border = if (isSelected) 3.dp else 2.dp)
                    isToday -> Modifier.background(Punk.Yellow).border(if (isSelected) 3.dp else 2.dp, Punk.Ink)
                    // Days ahead: dashed and empty.
                    !enabled -> Modifier.dashedBorder(color = Punk.Ink.copy(alpha = 0.3f))
                    else -> Modifier.background(Punk.Card).border(if (isSelected) 2.5.dp else 1.5.dp, if (isSelected) Punk.Ink else Punk.Ink.copy(alpha = 0.18f))
                },
            )
            .then(
                if (trained && isToday) Modifier.drawBehind {
                    val h = size.height * 0.22f
                    drawRect(Punk.Yellow, Offset(0f, size.height - h), Size(size.width, h))
                } else Modifier,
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
                    !enabled -> Punk.Muted
                    else -> Punk.Ink
                },
            ),
        )
    }
}
