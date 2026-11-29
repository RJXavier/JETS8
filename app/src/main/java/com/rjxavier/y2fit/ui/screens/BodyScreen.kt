package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.data.BodyWeight
import com.rjxavier.y2fit.domain.*
import com.rjxavier.y2fit.ui.charts.ChartSeries
import com.rjxavier.y2fit.ui.charts.LineChart
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import kotlinx.coroutines.launch

private const val CM_PER_IN = 2.54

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
        TitleBar("BODY METRICS", "体重")
        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                PunkCard(title = "LOG BODY WEIGHT", tape = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBtn("‹") { day -= 1 }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(relativeDay(day), style = T.tiny.copy(color = Punk.Red))
                            Text(dayLabel(day), style = T.title, textAlign = TextAlign.Center)
                        }
                        IconBtn("›", enabled = day < t) { day += 1 }
                    }
                    Spacer(Modifier.height(10.dp))
                    Stepper(
                        "WEIGHT (${u.wUnit})", input, { input = it.decimalInput() },
                        onMinus = { input = ((input.toDoubleOrNull() ?: 0.0) - 0.1).coerceAtLeast(0.0).clean(1) },
                        onPlus = { input = ((input.toDoubleOrNull() ?: 0.0) + 0.1).clean(1) },
                    )
                    Spacer(Modifier.height(10.dp))
                    PunkButton("SAVE ENTRY", {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LedTile("CURRENT", u.w(latest.weightKg).clean(1), Modifier.weight(1f), sub = u.wUnit.uppercase())
                        LedTile("30D Δ", signed(change), Modifier.weight(1f), sub = u.wUnit.uppercase())
                        LedTile("LOW", u.w(entries.minOf { it.weightKg }).clean(1), Modifier.weight(1f), sub = u.wUnit.uppercase())
                        LedTile("HIGH", u.w(entries.maxOf { it.weightKg }).clean(1), Modifier.weight(1f), sub = u.wUnit.uppercase())
                    }
                }
            }
            item { BmiCard(latestKg = entries.lastOrNull()?.weightKg) }

            if (entries.isNotEmpty()) {
                item {
                    PunkCard(title = "TREND") {
                        ChipRow(Range.entries.map { it.label }, range.ordinal, red = true) { range = Range.entries[it] }
                        Spacer(Modifier.height(12.dp))
                        LineChart(
                            series = listOf(ChartSeries(shown.map { it.epochDay.toDouble() to it.weightKg }, Punk.Led, "BODY WEIGHT")),
                            xLabel = { shortDay(it.toLong()) },
                            yLabel = { u.w(it).clean(1) },
                            readout = { _, p -> "${shortDay(p.first.toLong())} · ${u.w(p.second).clean(1)} ${u.wUnit}" },
                        )
                        if (shown.size >= 2) {
                            Spacer(Modifier.height(8.dp))
                            val diff = u.w(shown.last().weightKg) - u.w(shown.first().weightKg)
                            Text("CHANGE OVER RANGE: ${signed(diff)} ${u.wUnit}", style = T.label)
                        }
                    }
                }
                item {
                    PunkCard(title = "HISTORY · ${entries.size} ENTRIES") {
                        history.forEachIndexed { i, e ->
                            val prev = history.getOrNull(i + 1)
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(dayLabel(e.epochDay), style = T.label, modifier = Modifier.weight(1f))
                                Text("${u.w(e.weightKg).clean(1)} ${u.wUnit}", style = T.bodyBold)
                                val d = prev?.let { u.w(e.weightKg) - u.w(it.weightKg) }
                                Text(
                                    d?.let { signed(it) } ?: "",
                                    style = T.tiny.copy(color = if (d != null && d < 0) Punk.Red else Punk.Muted),
                                    modifier = Modifier.width(52.dp), textAlign = TextAlign.End,
                                )
                                Text(
                                    "  ✕", style = T.head.copy(color = Punk.Red, fontSize = 14.sp),
                                    modifier = Modifier.clickable { toDelete = e }.padding(4.dp),
                                )
                            }
                            DashLine()
                        }
                    }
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

/**
 * BMI from the latest logged weight and a saved height. Height is stored in cm and shown in
 * inches when imperial units are on.
 */
@Composable
private fun BmiCard(latestKg: Double?) {
    val app = rememberApp()
    val u = LocalUnits.current
    val heightCm by app.prefs.heightCm.collectAsState()
    fun shown(cm: Double) = if (cm <= 0) "" else if (u.imperial) (cm / CM_PER_IN).clean(1) else cm.clean(1)
    var text by remember(u.imperial) { mutableStateOf(shown(heightCm)) }

    fun commit(v: String) {
        text = v
        val n = v.toDoubleOrNull() ?: return
        val cm = if (u.imperial) n * CM_PER_IN else n
        if (cm in 50.0..272.0) app.prefs.setHeightCm(cm)
    }

    val value = latestKg?.let { bmi(it, heightCm) }

    PunkCard(title = "BMI", trailing = { Text("USES YOUR LATEST WEIGHT", style = T.tiny) }) {
        Stepper(
            if (u.imperial) "HEIGHT (IN)" else "HEIGHT (CM)", text, { commit(it.decimalInput()) },
            onMinus = { commit(((text.toDoubleOrNull() ?: 0.0) - 1).coerceAtLeast(0.0).clean(1)) },
            onPlus = { commit(((text.toDoubleOrNull() ?: if (u.imperial) 66.0 else 170.0) + 1).clean(1)) },
        )
        Spacer(Modifier.height(12.dp))
        when {
            latestKg == null -> Text("LOG A BODY WEIGHT TO SEE YOUR BMI.", style = T.label)
            value == null -> Text("ENTER YOUR HEIGHT TO SEE YOUR BMI.", style = T.label)
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.inked(fill = Punk.Ink, shadow = Punk.Red).padding(horizontal = 12.dp)) {
                        Text(value.clean(1), style = T.led.copy(fontSize = 32.sp))
                    }
                    Spacer(Modifier.width(14.dp))
                    val cat = bmiCategory(value)
                    val c = when (cat) {
                        "UNDERWEIGHT" -> Punk.Blue
                        "HEALTHY" -> Punk.Yellow
                        "OVERWEIGHT" -> Punk.Orange
                        else -> Punk.Red
                    }
                    Sticker(cat, c, tilt = -4f, style = T.title)
                }
                Spacer(Modifier.height(14.dp))
                BmiScale(value)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("BMI is a rough guide; it doesn't account for muscle.", style = T.tiny)
    }
}

/** Four-band BMI scale (10–40) with a marker at [value]. */
@Composable
private fun BmiScale(value: Double) {
    val lo = 10.0
    val hi = 40.0
    val frac = ((value - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
    Box(Modifier.fillMaxWidth().height(24.dp)) {
        Row(Modifier.fillMaxWidth().height(14.dp).align(Alignment.Center).border(2.dp, Punk.Ink)) {
            Box(Modifier.weight(8.5f).fillMaxHeight().background(Punk.Blue))
            Box(Modifier.weight(6.5f).fillMaxHeight().background(Punk.Yellow))
            Box(Modifier.weight(5f).fillMaxHeight().background(Punk.Orange))
            Box(Modifier.weight(10f).fillMaxHeight().background(Punk.Red))
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Box(Modifier.offset(x = maxWidth * frac - 2.dp).width(4.dp).fillMaxHeight().background(Punk.Ink))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text("<18.5", style = T.tiny, modifier = Modifier.weight(8.5f))
        Text("18.5–25", style = T.tiny, modifier = Modifier.weight(6.5f))
        Text("25–30", style = T.tiny, modifier = Modifier.weight(5f))
        Text("30+", style = T.tiny, modifier = Modifier.weight(10f))
    }
}
