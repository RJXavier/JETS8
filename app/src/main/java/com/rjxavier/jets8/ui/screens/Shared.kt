package com.rjxavier.jets8.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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
import com.rjxavier.jets8.Jets8App
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.charts.ChartSeries
import com.rjxavier.jets8.ui.charts.LineChart
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onColor
import java.time.LocalDate
import kotlin.math.abs

val LocalUnits = staticCompositionLocalOf { Units(false) }

@Composable
fun rememberApp(): Jets8App {
    val ctx = LocalContext.current
    return remember(ctx) { ctx.applicationContext as Jets8App }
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

/** Whole-percent change for headline cells ("+12%"), green when better, red when worse. */
fun shortDelta(cur: Double, prev: Double, lowerIsBetter: Boolean = false): Pair<String, Color> {
    if (prev <= 0.0) return if (cur > 0) "NEW" to Punk.Pink else "—" to Punk.Faint
    val p = (cur - prev) / prev * 100
    val r = kotlin.math.round(p).toInt()
    if (r == 0) return "±0%" to Punk.Ink
    val good = if (lowerIsBetter) p < 0 else p > 0
    return (if (r > 0) "+$r%" else "−${-r}%") to (if (good) Punk.Green else Punk.Red)
}

enum class Range(val label: String, val long: String, val days: Int?) {
    M1("1M", "1 MONTH", 30), M3("3M", "3 MONTHS", 91), M6("6M", "6 MONTHS", 182), Y1("1Y", "1 YEAR", 365), ALL("ALL", "ALL TIME", null);

    fun includes(day: Long, today: Long): Boolean = days == null || day > today - days
}

private val JP_DAYS = listOf("月", "火", "水", "木", "金", "土", "日")

/** Kanji weekday, e.g. "日曜日". */
fun jpWeekday(day: Long): String = JP_DAYS[LocalDate.ofEpochDay(day).dayOfWeek.value - 1] + "曜日"

/** Short type tag for lists: "w×r", "reps", "dist", "time". */
fun typeTag(t: ExerciseType): String = when (t) {
    ExerciseType.WEIGHT_REPS -> "w×r"
    ExerciseType.REPS -> "reps"
    ExerciseType.DISTANCE_TIME -> "dist"
    ExerciseType.TIME -> "time"
}

/**
 * One logged set, laid out in columns (weight · reps · 1RM · ★) so a list scans in one glance.
 * [isBest] marks the exercise's all-time best set: it gets the ★ and, for weight × reps, its e1RM.
 * A hairline separates it from the row above unless it's [first].
 */
@Composable
fun SetRow(
    s: WorkoutSet,
    type: ExerciseType,
    u: Units,
    isBest: Boolean,
    first: Boolean = false,
    selected: Boolean = false,
    dim: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    if (!first) Hairline()
    val c = if (dim) Punk.Muted else Punk.Ink
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(Punk.Yellow.copy(alpha = if (Punk.isNight) 0.22f else 0.45f)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (type == ExerciseType.WEIGHT_REPS) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    Text(u.w(s.weightKg).clean(), style = T.bodyBold.copy(color = c))
                    Text(" ${u.wUnit}", style = T.tiny.copy(color = Punk.Faint))
                }
                Text("× ${s.reps}", style = T.bodyBold.copy(color = c), modifier = Modifier.width(60.dp))
            } else {
                Text(formatSet(s, type, u), style = T.bodyBold.copy(color = c), modifier = Modifier.weight(1f))
            }
            Box(Modifier.width(46.dp), contentAlignment = Alignment.CenterEnd) {
                if (isBest && type == ExerciseType.WEIGHT_REPS && s.reps > 1) {
                    Text(u.w(e1rm(s.weightKg, s.reps)).clean(1), style = T.tiny.copy(color = Punk.Faint))
                }
            }
            Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterEnd) { if (isBest) Star() }
        }
        if (s.note.isNotBlank()) Text("» " + s.note, style = T.tiny, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Picker that opens a dialog, with a coloured swatch showing which series it drives. */
@Composable
fun SelectorBox(label: String, value: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().inked().height(Ctl.Height).clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(color, 12.dp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(label.uppercase(), style = T.caps)
            Text(value, style = T.bodyBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("▾", style = T.head)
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
        PunkField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = "⌕ search")
        Spacer(Modifier.height(10.dp))
        if (list.isEmpty()) EmptyLine("No matching exercises with logged sets.")
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            items(list, key = { it.id }) { ex ->
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(ex.id) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(ex.name, style = T.bodyBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${counts[ex.id] ?: 0} sets", style = T.tiny.copy(color = Punk.Faint))
                    }
                    Hairline()
                }
            }
        }
    }
}

/**
 * One row of a comparison table. In the header row each cell's colour is a swatch (so yellow
 * and pink series keys stay readable on white); in other rows it's the text colour.
 */
@Composable
fun CompareRow(label: String, cells: List<Pair<String, Color>>, header: Boolean = false) {
    if (!header) Hairline()
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.label, modifier = Modifier.weight(1.15f), maxLines = 1)
        cells.forEach { (t, c) ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (header) Sticker(t, c, fg = onColor(c))
                else Text(t, style = T.cell.copy(color = if (c == Color.Unspecified) Punk.Ink else c), textAlign = TextAlign.End, maxLines = 1)
            }
        }
    }
}

/**
 * Headline-first progress view for one exercise (Track > Graph and Stats): the latest value
 * big, the change and best beside it, then metric chips, the LED chart and the range chips.
 */
@Composable
fun ExerciseProgressChart(ex: Exercise, sets: List<WorkoutSet>) {
    val u = LocalUnits.current
    val metrics = remember(ex.type) { metricsFor(ex.type) }
    var metric by remember(ex.id) { mutableStateOf(metrics.first()) }
    var range by rememberSaveable { mutableStateOf(Range.M3) }
    val t = today()
    val pts = remember(sets, metric, range) { dailySeries(sets.filter { range.includes(it.epochDay, t) }, metric) }

    Column(Modifier.fillMaxWidth()) {
        // Same three-column headline as the Stats overview: latest, change over the range, best.
        val first = pts.firstOrNull()?.second
        val last = pts.lastOrNull()?.second
        val (dt, dc) = if (first != null && last != null && pts.size >= 2) shortDelta(last, first, metric.lowerIsBetter) else "—" to Punk.Faint
        val best = bestOf(pts, metric)
        HeadlineStrip(
            HeadlineCell("LATEST", last?.let { metric.number(it, u) } ?: "—", metric.unit(u), metric.label.lowercase(), Punk.Muted),
            HeadlineCell("CHANGE", dt, range.long.lowercase(), first?.let { "from ${metric.number(it, u)}" } ?: "", valueColor = dc),
            HeadlineCell("BEST", best?.let { metric.number(it, u) } ?: "—", metric.unit(u), "${pts.size} sessions", Punk.Muted),
        )
        Spacer(Modifier.height(Page.Gap))
        PunkCard(title = "${metric.label} · ${range.long}") {
            ChipRow(metrics.map { it.label }, metrics.indexOf(metric)) { metric = metrics[it] }
            Spacer(Modifier.height(10.dp))
            LineChart(
                series = listOf(ChartSeries(pts.map { it.first.toDouble() to it.second }, Punk.Led, ex.name)),
                xLabel = { shortDay(it.toLong()) },
                yLabel = { metric.axis(it, u) },
                readout = { _, p -> "${shortDay(p.first.toLong())} · ${metric.display(p.second, u)}" },
            )
            Spacer(Modifier.height(10.dp))
            ChipRow(Range.entries.map { it.label }, range.ordinal) { range = Range.entries[it] }
            Spacer(Modifier.height(4.dp))
        }
    }
}
