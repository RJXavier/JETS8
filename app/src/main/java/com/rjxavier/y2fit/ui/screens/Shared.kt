package com.rjxavier.y2fit.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.Y2FitApp
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.data.WorkoutSet
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.ui.charts.ChartSeries
import com.rjxavier.y2fit.ui.charts.LineChart
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.onColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

val LocalUnits = staticCompositionLocalOf { Units(false) }

@Composable
fun rememberApp(): Y2FitApp {
    val ctx = LocalContext.current
    return remember(ctx) { ctx.applicationContext as Y2FitApp }
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

/** Normalises numeric input: comma → dot, digits and a single dot only. */
fun String.decimalInput(): String {
    val s = replace(',', '.').filter { it.isDigit() || it == '.' }
    val i = s.indexOf('.')
    return if (i < 0) s else s.substring(0, i + 1) + s.substring(i + 1).replace(".", "")
}

/** "▲ 12.5%" in green when it's an improvement, "▼ 3%" in red when it isn't. */
fun deltaText(cur: Double, prev: Double, lowerIsBetter: Boolean = false): Pair<String, Color> {
    if (prev <= 0.0) return if (cur > 0) "NEW" to Punk.Pink else "—" to Punk.Faint
    val p = (cur - prev) / prev * 100
    if (abs(p) < 0.05) return "± 0%" to Punk.Muted
    val good = if (lowerIsBetter) p < 0 else p > 0
    val arrow = if (p > 0) "▲" else "▼"
    return "$arrow ${abs(p).clean(1)}%" to (if (good) Punk.Green else Punk.Red)
}

enum class Range(val label: String, val days: Int?) {
    M1("1M", 30), M3("3M", 91), M6("6M", 182), Y1("1Y", 365), ALL("ALL", null);

    fun includes(day: Long, today: Long): Boolean = days == null || day > today - days
}

private val JP_DAYS = listOf("月", "火", "水", "木", "金", "土", "日")
private val SIDE_FMT = DateTimeFormatter.ofPattern("EEE dd", Locale.ENGLISH)

/** Station-sign side label for a neighbouring day, e.g. "土 SAT 28". */
fun stopLabel(day: Long): String {
    val d = LocalDate.ofEpochDay(day)
    return JP_DAYS[d.dayOfWeek.value - 1] + "\n" + d.format(SIDE_FMT).uppercase(Locale.ENGLISH)
}

/** Kanji weekday for the station-sign kicker, e.g. "日曜日". */
fun jpWeekday(day: Long): String = JP_DAYS[LocalDate.ofEpochDay(day).dayOfWeek.value - 1] + "曜日"

/**
 * One logged set. [isBest] marks the exercise's all-time best set: it gets the ★ and,
 * for weight × reps, its estimated 1RM. Other rows show just the set.
 */
@Composable
fun SetRow(
    s: WorkoutSet,
    type: ExerciseType,
    u: Units,
    isBest: Boolean,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(Punk.Yellow.copy(alpha = 0.45f)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(formatSet(s, type, u), style = T.bodyBold)
                if (s.note.isNotBlank()) Text("» " + s.note, style = T.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (isBest) {
                if (type == ExerciseType.WEIGHT_REPS && s.reps > 1) {
                    Text("1RM≈${u.w(e1rm(s.weightKg, s.reps)).clean(1)}", style = T.tiny)
                    Spacer(Modifier.width(6.dp))
                }
                Star()
            }
        }
        DashLine()
    }
}

/** Card-style picker that opens a dialog, with a coloured bar showing which series it drives. */
@Composable
fun SelectorBox(label: String, value: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Punk.Card).border(2.5.dp, Punk.Ink).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(10.dp).height(48.dp).background(color))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label.uppercase(), style = T.tiny)
            Text(value.uppercase(), style = T.bodyBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("▾", style = T.head, modifier = Modifier.padding(end = 10.dp))
    }
}

@Composable
fun ExerciseSelectDialog(
    exercises: List<Exercise>,
    counts: Map<Long, Int>,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val list = remember(exercises, q) { exercises.filter { it.name.contains(q.trim(), ignoreCase = true) } }
    PunkDialog("SELECT EXERCISE", onDismiss, scrollable = false) {
        PunkField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = "SEARCH…")
        Spacer(Modifier.height(10.dp))
        if (list.isEmpty()) Text("NO MATCHES — LOG SOME SETS FIRST", style = T.label)
        LazyColumn(Modifier.heightIn(max = 380.dp).background(Punk.Card).border(2.5.dp, Punk.Ink)) {
            items(list, key = { it.id }) { ex ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSelect(ex.id) }.padding(horizontal = 10.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(ex.name.uppercase(), style = T.body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${counts[ex.id] ?: 0} SETS", style = T.tiny)
                }
                DashLine()
            }
        }
    }
}

/**
 * One row of a comparison table. In the header row, each cell's colour is a sticker background
 * (so yellow and pink series keys stay readable on white); in other rows it's the text colour.
 */
@Composable
fun CompareRow(label: String, cells: List<Pair<String, Color>>, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.label, modifier = Modifier.weight(1.15f), maxLines = 1)
        cells.forEach { (t, c) ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (header) Sticker(t, c, fg = onColor(c))
                else Text(t, style = T.bodyBold.copy(fontSize = T.label.fontSize, color = c), textAlign = TextAlign.End, maxLines = 1)
            }
        }
    }
    if (!header) DashLine()
}

/** Metric + range selectable progress chart for one exercise (used on Track > Graph and Stats). */
@Composable
fun ExerciseProgressChart(ex: Exercise, sets: List<WorkoutSet>) {
    val u = LocalUnits.current
    val metrics = remember(ex.type) { metricsFor(ex.type) }
    var metric by remember(ex.id) { mutableStateOf(metrics.first()) }
    var range by rememberSaveable { mutableStateOf(Range.M3) }
    val t = today()
    val pts = remember(sets, metric, range) { dailySeries(sets.filter { range.includes(it.epochDay, t) }, metric) }

    PunkCard(title = "PROGRESS · ${metric.label}") {
        ChipRow(metrics.map { it.label }, metrics.indexOf(metric)) { metric = metrics[it] }
        Spacer(Modifier.height(6.dp))
        ChipRow(Range.entries.map { it.label }, range.ordinal, red = true) { range = Range.entries[it] }
        Spacer(Modifier.height(12.dp))
        LineChart(
            series = listOf(ChartSeries(pts.map { it.first.toDouble() to it.second }, Punk.Led, ex.name)),
            xLabel = { shortDay(it.toLong()) },
            yLabel = { metric.axis(it, u) },
            readout = { _, p -> "${shortDay(p.first.toLong())} · ${metric.display(p.second, u)}" },
        )
        if (pts.size >= 2) {
            val first = pts.first().second
            val last = pts.last().second
            val best = bestOf(pts, metric) ?: last
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LedTile("START", metric.display(first, u), Modifier.weight(1f))
                LedTile("LATEST", metric.display(last, u), Modifier.weight(1f))
                LedTile("BEST", metric.display(best, u), Modifier.weight(1f), shadow = Punk.Blue)
            }
            Spacer(Modifier.height(8.dp))
            val (dt, dc) = deltaText(last, first, metric.lowerIsBetter)
            Text("CHANGE OVER RANGE: $dt · ${pts.size} SESSIONS", style = T.label.copy(color = dc))
        }
    }
}
