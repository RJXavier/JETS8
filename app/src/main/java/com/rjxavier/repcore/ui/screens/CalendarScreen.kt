package com.rjxavier.repcore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.repcore.domain.today
import com.rjxavier.repcore.ui.components.*
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen(selectedDay: Long, onPick: (Long) -> Unit) {
    val app = rememberApp()
    val trained by app.repo.trainedDays.collectAsState(initial = emptyList())
    val trainedSet = remember(trained) { trained.toHashSet() }
    var monthStr by rememberSaveable { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(selectedDay)).toString()) }
    val ym = YearMonth.parse(monthStr)
    val t = today()

    val first = ym.atDay(1)
    val offset = first.dayOfWeek.value - 1 // Monday-first
    val days = ym.lengthOfMonth()
    val rows = (offset + days + 6) / 7
    val monthStart = first.toEpochDay()
    val monthEnd = ym.atEndOfMonth().toEpochDay()
    val sessionsThisMonth = trained.count { it in monthStart..monthEnd }
    val yearStart = LocalDate.of(ym.year, 1, 1).toEpochDay()
    val yearEnd = LocalDate.of(ym.year, 12, 31).toEpochDay()
    val sessionsThisYear = trained.count { it in yearStart..yearEnd }

    Column(Modifier.fillMaxSize()) {
        AppTitleBar("CALENDAR", "02")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Panel(title = "MONTH VIEW", code = ym.year.toString()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SquareBtn("‹") { monthStr = ym.minusMonths(1).toString() }
                    Text(
                        ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                        style = T.title, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    SquareBtn("›") { monthStr = ym.plusMonths(1).toString() }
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
                                val epoch = ym.atDay(dayNum).toEpochDay()
                                DayCell(
                                    dayNum = dayNum,
                                    trained = epoch in trainedSet,
                                    isToday = epoch == t,
                                    isSelected = epoch == selectedDay,
                                    modifier = Modifier.weight(1f),
                                ) { onPick(epoch) }
                            } else {
                                Spacer(Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }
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
                StatTile("THIS MONTH", "$sessionsThisMonth", Modifier.weight(1f), sub = "SESSIONS", valueColor = Y2K.Blue)
                StatTile("${ym.year}", "$sessionsThisYear", Modifier.weight(1f), sub = "SESSIONS")
                StatTile("ALL TIME", "${trained.size}", Modifier.weight(1f), sub = "SESSIONS")
            }
            Spacer(Modifier.height(12.dp))
            Text("TAP A DAY TO OPEN ITS LOG", style = T.tiny, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DayCell(
    dayNum: Int,
    trained: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(CircleShape)
            .background(if (trained) Y2K.gloss(Y2K.Aqua) else SolidColor(Color.White.copy(alpha = 0.55f)))
            .border(if (isToday || isSelected) 2.dp else 1.dp, if (isToday) Y2K.Pink else if (isSelected) Y2K.Violet else Color.White, CircleShape)
            .then(if (trained) Modifier.glossHighlight(0.5f) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(dayNum.toString(), style = T.bodyBold.copy(fontSize = 13.sp, color = if (trained) Y2K.Snow else Y2K.Ink))
    }
}
