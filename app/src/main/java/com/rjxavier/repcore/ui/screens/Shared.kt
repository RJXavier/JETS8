package com.rjxavier.repcore.ui.screens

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.repcore.RepApp
import com.rjxavier.repcore.data.Exercise
import com.rjxavier.repcore.data.ExerciseType
import com.rjxavier.repcore.data.WorkoutSet
import com.rjxavier.repcore.domain.*
import com.rjxavier.repcore.ui.charts.ChartSeries
import com.rjxavier.repcore.ui.charts.LineChart
import com.rjxavier.repcore.ui.components.*
import com.rjxavier.repcore.ui.theme.ControlShape
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import kotlin.math.abs

val LocalUnits = staticCompositionLocalOf { Units(false) }

@Composable
fun rememberApp(): RepApp {
    val ctx = LocalContext.current
    return remember(ctx) { ctx.applicationContext as RepApp }
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

/** Normalises numeric input: comma → dot, digits and a single dot only. */
fun String.decimalInput(): String {
    val s = replace(',', '.').filter { it.isDigit() || it == '.' }
    val i = s.indexOf('.')
    return if (i < 0) s else s.substring(0, i + 1) + s.substring(i + 1).replace(".", "")
}

/** "▲ 12.5%" in yellow, "▼ 3%" in red. */
fun deltaText(cur: Double, prev: Double, lowerIsBetter: Boolean = false): Pair<String, Color> {
    if (prev <= 0.0) return if (cur > 0) "NEW" to Y2K.Blue else "—" to Y2K.Faint
    val p = (cur - prev) / prev * 100
    if (abs(p) < 0.05) return "± 0%" to Y2K.Muted
    val good = if (lowerIsBetter) p < 0 else p > 0
    val arrow = if (p > 0) "▲" else "▼"
    return "$arrow ${abs(p).clean(1)}%" to (if (good) Y2K.Mint else Y2K.Pink)
}

enum class Range(val label: String, val days: Int?) {
    M1("1M", 30), M3("3M", 91), M6("6M", 182), Y1("1Y", 365), ALL("ALL", null);

    fun includes(day: Long, today: Long): Boolean = days == null || day > today - days
}

@Composable
fun SetRow(
    index: Int,
    s: WorkoutSet,
    type: ExerciseType,
    u: Units,
    isPr: Boolean,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(Y2K.Pink.copy(alpha = 0.14f)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(index.toString().padStart(2, '0'), style = T.label.copy(color = Y2K.Faint), modifier = Modifier.width(30.dp))
        Column(Modifier.weight(1f)) {
            Text(formatSet(s, type, u), style = T.bodyBold)
            if (s.note.isNotBlank()) Text("» " + s.note, style = T.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (type == ExerciseType.WEIGHT_REPS && s.reps > 1) {
            Text("1RM≈${u.w(e1rm(s.weightKg, s.reps)).clean(1)}", style = T.tiny)
        }
        if (isPr) {
            Spacer(Modifier.width(8.dp))
            Text("★ PR", style = T.holo)
        }
    }
}

@Composable
fun SelectorBox(label: String, value: String, color: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(Y2K.TileBrush)
            .border(1.dp, color.copy(alpha = 0.6f), ControlShape)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(label.uppercase(), style = T.tiny.copy(color = color))
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value.uppercase(), style = T.bodyBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("▼", style = T.label.copy(color = color))
        }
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
    Y2KDialog("SELECT EXERCISE", onDismiss, scrollable = false) {
        Y2KField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = "SEARCH…")
        Spacer(Modifier.height(10.dp))
        if (list.isEmpty()) Text("NO MATCHES — LOG SOME SETS FIRST", style = T.label)
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            items(list, key = { it.id }) { ex ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSelect(ex.id) }.padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(ex.name.uppercase(), style = T.body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${counts[ex.id] ?: 0} SETS", style = T.tiny)
                }
                HLine()
            }
        }
    }
}

@Composable
fun CompareRow(label: String, cells: List<Pair<String, Color>>, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.label, modifier = Modifier.weight(1.15f), maxLines = 1)
        cells.forEach { (t, c) ->
            Text(
                t,
                style = (if (header) T.tiny else T.bodyBold.copy(fontSize = 12.sp)).copy(color = c),
                modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1,
            )
        }
    }
    HLine()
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

    Panel(title = "PROGRESS // ${metric.label}", code = range.label) {
        ChipRow(metrics.map { it.label }, metrics.indexOf(metric)) { metric = metrics[it] }
        Spacer(Modifier.height(8.dp))
        ChipRow(Range.entries.map { it.label }, range.ordinal, color = Y2K.Pink) { range = Range.entries[it] }
        Spacer(Modifier.height(14.dp))
        LineChart(
            series = listOf(ChartSeries(pts.map { it.first.toDouble() to it.second }, Y2K.Blue, ex.name)),
            xLabel = { shortDay(it.toLong()) },
            yLabel = { metric.axis(it, u) },
            readout = { _, p -> "${shortDay(p.first.toLong())} // ${metric.display(p.second, u)}" },
        )
        if (pts.size >= 2) {
            val first = pts.first().second
            val last = pts.last().second
            val best = bestOf(pts, metric) ?: last
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("START", metric.display(first, u), Modifier.weight(1f))
                StatTile("LATEST", metric.display(last, u), Modifier.weight(1f))
                StatTile("BEST", metric.display(best, u), Modifier.weight(1f), valueColor = Y2K.Blue)
            }
            Spacer(Modifier.height(8.dp))
            val (dt, dc) = deltaText(last, first, metric.lowerIsBetter)
            Text("CHANGE OVER RANGE: $dt  //  ${pts.size} SESSIONS", style = T.label.copy(color = dc))
        }
    }
}
