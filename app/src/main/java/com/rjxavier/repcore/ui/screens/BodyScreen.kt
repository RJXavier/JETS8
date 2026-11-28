package com.rjxavier.repcore.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.repcore.data.BodyWeight
import com.rjxavier.repcore.domain.*
import com.rjxavier.repcore.ui.charts.ChartSeries
import com.rjxavier.repcore.ui.charts.LineChart
import com.rjxavier.repcore.ui.components.*
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import kotlinx.coroutines.launch

@Composable
fun BodyScreen() {
    val app = rememberApp()
    val u = LocalUnits.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries by app.repo.bodyWeights.collectAsState(initial = emptyList())

    var day by rememberSaveable { mutableLongStateOf(today()) }
    var input by rememberSaveable { mutableStateOf("") }
    var primed by rememberSaveable { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(Range.M3) }
    var toDelete by remember { mutableStateOf<BodyWeight?>(null) }

    LaunchedEffect(entries) {
        if (!primed && entries.isNotEmpty()) {
            input = u.w(entries.last().weightKg).clean(1)
            primed = true
        }
    }

    val t = today()
    val shown = remember(entries, range) { entries.filter { range.includes(it.epochDay, t) } }
    val history = remember(entries) { entries.reversed() }

    Column(Modifier.fillMaxSize()) {
        AppTitleBar("BODY METRICS", "04")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Panel(title = "LOG BODY WEIGHT", code = "BW") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SquareBtn("◀") { day -= 1 }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(relativeDay(day), style = T.tiny.copy(color = Y2K.Yellow))
                            Text(dayLabel(day), style = T.bodyBold, textAlign = TextAlign.Center)
                        }
                        SquareBtn("▶", enabled = day < t) { day += 1 }
                    }
                    Spacer(Modifier.height(12.dp))
                    Stepper(
                        "WEIGHT (${u.wUnit})", input, { input = it.decimalInput() },
                        onMinus = { input = ((input.toDoubleOrNull() ?: 0.0) - 0.1).coerceAtLeast(0.0).clean(1) },
                        onPlus = { input = ((input.toDoubleOrNull() ?: 0.0) + 0.1).clean(1) },
                    )
                    Spacer(Modifier.height(12.dp))
                    Y2KButton("SAVE ENTRY", {
                        val v = input.toDoubleOrNull()
                        if (v == null || v <= 0) ctx.toast("ENTER A WEIGHT")
                        else scope.launch {
                            app.repo.saveBodyWeight(day, u.toKg(v))
                            ctx.toast("SAVED ${v.clean(1)} ${u.wUnit}")
                        }
                    }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text("ONE ENTRY PER DAY — SAVING AGAIN OVERWRITES", style = T.tiny)
                }
            }

            if (entries.isNotEmpty()) {
                item {
                    val latest = entries.last()
                    val base = entries.lastOrNull { it.epochDay <= t - 30 } ?: entries.first()
                    val change = u.w(latest.weightKg) - u.w(base.weightKg)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("CURRENT", "${u.w(latest.weightKg).clean(1)}", Modifier.weight(1f), sub = u.wUnit.uppercase(), valueColor = Y2K.Yellow)
                        StatTile("30D Δ", signed(change), Modifier.weight(1f), sub = u.wUnit.uppercase())
                        StatTile("LOW", "${u.w(entries.minOf { it.weightKg }).clean(1)}", Modifier.weight(1f), sub = u.wUnit.uppercase())
                        StatTile("HIGH", "${u.w(entries.maxOf { it.weightKg }).clean(1)}", Modifier.weight(1f), sub = u.wUnit.uppercase())
                    }
                }
                item {
                    Panel(title = "TREND", code = range.label) {
                        ChipRow(Range.entries.map { it.label }, range.ordinal, color = Y2K.Red) { range = Range.entries[it] }
                        Spacer(Modifier.height(14.dp))
                        LineChart(
                            series = listOf(ChartSeries(shown.map { it.epochDay.toDouble() to it.weightKg }, Y2K.Yellow, "BODY WEIGHT")),
                            xLabel = { shortDay(it.toLong()) },
                            yLabel = { u.w(it).clean(1) },
                            readout = { _, p -> "${shortDay(p.first.toLong())} // ${u.w(p.second).clean(1)} ${u.wUnit}" },
                        )
                        if (shown.size >= 2) {
                            Spacer(Modifier.height(8.dp))
                            val diff = u.w(shown.last().weightKg) - u.w(shown.first().weightKg)
                            Text("CHANGE OVER RANGE: ${signed(diff)} ${u.wUnit}", style = T.label)
                        }
                    }
                }
                item { Text("◢ HISTORY // ${entries.size} ENTRIES", style = T.label.copy(color = Y2K.Yellow)) }
                items(history, key = { it.id }) { e ->
                    val idx = entries.indexOf(e)
                    val prev = if (idx > 0) entries[idx - 1] else null
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(dayLabel(e.epochDay), style = T.label, modifier = Modifier.weight(1f))
                        Text("${u.w(e.weightKg).clean(1)} ${u.wUnit}", style = T.bodyBold)
                        Text(
                            prev?.let { signed(u.w(e.weightKg) - u.w(it.weightKg)) } ?: "",
                            style = T.tiny, modifier = Modifier.width(56.dp), textAlign = TextAlign.End,
                        )
                        Text(
                            "  ✕", style = T.bodyBold.copy(color = Y2K.Red),
                            modifier = Modifier.clickable { toDelete = e }.padding(4.dp),
                        )
                    }
                    HLine()
                }
            } else {
                item { EmptyState("NO ENTRIES", "Log your body weight to see a trend line.") }
            }
        }
    }

    toDelete?.let { e ->
        ConfirmDialog(
            title = "DELETE ENTRY",
            message = "Delete body weight entry for ${dayLabel(e.epochDay)}?",
            onConfirm = { scope.launch { app.repo.deleteBodyWeight(e) }; toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}
