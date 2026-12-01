package com.rjxavier.jets8.ui.screens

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.charts.ChartSeries
import com.rjxavier.jets8.ui.charts.LineChart
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage
import com.rjxavier.jets8.ui.state.BodyViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import kotlinx.coroutines.delay

private const val CM_PER_IN = 2.54

@Composable
fun BodyScreen() {
    val app = rememberApp()
    val vm = appViewModel { BodyViewModel(it.repo) }
    val u = LocalUnits.current
    val ctx = LocalContext.current
    val undo = LocalUndo.current
    val haptics = rememberHaptics()
    val loaded by vm.entries.collectAsState()
    val entries = loaded.orEmpty()
    val heightCm by app.prefs.heightCm.collectAsState()

    var day by rememberSaveable { mutableLongStateOf(today()) }
    // Follow "today" past midnight if that's the day being entered.
    var knownToday by rememberSaveable { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = today()
            if (now != knownToday) { if (day == knownToday) day = now; knownToday = now }
            delay(30_000)
        }
    }
    var input by rememberSaveable { mutableStateOf("") }
    var primed by rememberSaveable { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(Range.M3) }

    // The typed number is in the unit shown; convert it if the unit changes in Settings.
    var inputImperial by rememberSaveable { mutableStateOf(u.imperial) }
    LaunchedEffect(u.imperial) {
        if (inputImperial != u.imperial) {
            input.toDoubleOrNull()?.let { input = u.w(Units(inputImperial).toKg(it)).clean(1) }
            inputImperial = u.imperial
        }
    }

    LaunchedEffect(entries) {
        if (!primed && entries.isNotEmpty()) {
            input = u.w(entries.last().weightKg).clean(1)
            primed = true
        }
    }

    val t = today()
    val shown = remember(entries, range) { entries.filter { range.includes(it.epochDay, t) } }
    val history = remember(entries) { entries.reversed() }
    val latest = entries.lastOrNull()
    val bmiValue = latest?.let { bmi(it.weightKg, heightCm) }

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "BODY", jp = "体重")
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
            verticalArrangement = Arrangement.spacedBy(Page.Gap),
        ) {
            if (latest != null) {
                item {
                    val base = entries.lastOrNull { it.epochDay <= t - 30 } ?: entries.first()
                    val change = u.w(latest.weightKg) - u.w(base.weightKg)
                    // Same three-column headline card as Stats: current, 30-day change, BMI.
                    Column {
                        HeadlineStrip(
                            HeadlineCell("CURRENT", u.w(latest.weightKg).clean(1), u.wUnit, shortDay(latest.epochDay).lowercase(), Punk.Muted),
                            HeadlineCell("30 DAYS", signed(change), u.wUnit, "from ${u.w(base.weightKg).clean(1)}", Punk.Muted),
                            HeadlineCell(
                                "BMI", bmiValue?.clean(1) ?: "—",
                                if (bmiValue != null) bmiCategory(bmiValue).lowercase() else "set height",
                                if (heightCm > 0) (if (u.imperial) "${(heightCm / CM_PER_IN).clean(1)} in" else "${heightCm.clean(0)} cm") else "",
                                Punk.Muted,
                            ),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "low ${u.w(entries.minOf { it.weightKg }).clean(1)} · high ${u.w(entries.maxOf { it.weightKg }).clean(1)} ${u.wUnit}",
                            style = T.tiny.copy(color = Punk.Muted).onPage(),
                        )
                    }
                }
                item {
                    PunkCard(title = "TREND", trailing = {
                        Box(Modifier.width(180.dp)) { ChipRow(Range.entries.map { it.label }, range.ordinal) { range = Range.entries[it] } }
                    }) {
                        Spacer(Modifier.height(4.dp))
                        LineChart(
                            series = listOf(ChartSeries(shown.map { it.epochDay.toDouble() to it.weightKg }, Punk.Led, "BODY WEIGHT")),
                            xLabel = { shortDay(it.toLong()) },
                            yLabel = { u.w(it).clean(1) },
                            readout = { _, p -> "${shortDay(p.first.toLong())} · ${u.w(p.second).clean(1)} ${u.wUnit}" },
                            height = 160.dp,
                        )
                        if (shown.size >= 2) {
                            val diff = u.w(shown.last().weightKg) - u.w(shown.first().weightKg)
                            Text("change over ${range.long.lowercase()}: ${signed(diff)} ${u.wUnit}", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
            }
            item { BmiCard(latest?.weightKg, heightCm) }
            if (entries.isNotEmpty()) {
                item {
                    Column {
                        SectionLabel("HISTORY · ${entries.size} entries")
                        PunkCard {
                            history.forEachIndexed { i, e ->
                                if (i > 0) Hairline()
                                val prev = history.getOrNull(i + 1)
                                val d = prev?.let { u.w(e.weightKg) - u.w(it.weightKg) }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(dayLabel(e.epochDay), style = T.tiny, modifier = Modifier.weight(1f))
                                    Text("${u.w(e.weightKg).clean(1)} ${u.wUnit}", style = T.bodyBold)
                                    Text(
                                        d?.let { signed(it) } ?: "",
                                        style = T.tiny.copy(color = Punk.Faint),
                                        modifier = Modifier.width(50.dp), textAlign = TextAlign.End,
                                    )
                                    Box(
                                        Modifier
                                            .size(Ctl.Height)
                                            .clickable(role = Role.Button) {
                                                haptics.heavy()
                                                vm.delete(e) { restore -> undo.show("Deleted ${shortDay(e.epochDay)} entry", restore) }
                                            }
                                            .semantics { contentDescription = "Delete ${dayLabel(e.epochDay)} entry" },
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        Text("✕", style = T.chip.copy(color = Punk.Faint), modifier = Modifier.padding(end = 2.dp).clearAndSetSemantics { })
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (loaded != null) {
                item { EmptyState("NO ENTRIES", "Log your body weight below to see a trend line.") }
            }
        }

        // Entry bar pinned at the bottom, where your thumb is.
        Column(Modifier.fillMaxWidth().background(Punk.Screen)) {
            InkLine()
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextAction("‹", { day -= 1 }, style = T.head, color = Punk.Ink, description = "Previous day")
                Text("${relativeDay(day)} · ${shortDay(day)}", style = T.caps.copy(color = Punk.Ink), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                TextAction("›", { if (day < t) day += 1 }, style = T.head, color = if (day < t) Punk.Ink else Punk.Quiet, description = "Next day")
            }
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Stepper(
                    "", input, { input = it.decimalInput() },
                    onMinus = { input = ((input.toDoubleOrNull() ?: 0.0) - 0.1).coerceAtLeast(0.0).clean(1) },
                    onPlus = { input = ((input.toDoubleOrNull() ?: 0.0) + 0.1).clean(1) },
                    modifier = Modifier.weight(1f),
                    spokenName = "body weight",
                )
                Spacer(Modifier.width(8.dp))
                PunkButton("SAVE", {
                    val v = input.toDoubleOrNull()
                    if (v == null || v <= 0) ctx.toast("ENTER A WEIGHT")
                    else {
                        vm.save(day, u.toKg(v))
                        haptics.confirm()
                        ctx.toast("SAVED ${v.clean(1)} ${u.wUnit}")
                    }
                }, Modifier.width(92.dp))
            }
            Text("one entry per day — saving again overwrites", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), textAlign = TextAlign.Center)
        }
    }

}

/**
 * BMI from the latest logged weight and a saved height (stored in cm, shown in inches for
 * imperial). Tap the header to edit the height; it opens automatically when none is set.
 */
@Composable
private fun BmiCard(latestKg: Double?, heightCm: Double) {
    val app = rememberApp()
    val u = LocalUnits.current
    fun shown(cm: Double) = if (cm <= 0) "" else if (u.imperial) (cm / CM_PER_IN).clean(1) else cm.clean(1)
    var editing by rememberSaveable { mutableStateOf(false) }
    var text by remember(u.imperial) { mutableStateOf(shown(heightCm)) }

    fun commit(v: String) {
        text = v
        val n = v.toDoubleOrNull() ?: return
        val cm = if (u.imperial) n * CM_PER_IN else n
        if (cm in 50.0..272.0) app.prefs.setHeightCm(cm)
    }

    val value = latestKg?.let { bmi(it, heightCm) }
    val heightLabel = if (heightCm <= 0) "set height" else if (u.imperial) "${(heightCm / CM_PER_IN).clean(1)} in" else "${heightCm.clean(0)} cm"

    PunkCard(title = "BMI", trailing = {
        TextAction("$heightLabel ✎", { editing = !editing }, style = T.tiny)
    }) {
        if (editing || heightCm <= 0) {
            Stepper(
                if (u.imperial) "HEIGHT · IN" else "HEIGHT · CM", text, { commit(it.decimalInput()) },
                onMinus = { commit(((text.toDoubleOrNull() ?: 0.0) - 1).coerceAtLeast(0.0).clean(1)) },
                onPlus = { commit(((text.toDoubleOrNull() ?: if (u.imperial) 66.0 else 170.0) + 1).clean(1)) },
            )
            Spacer(Modifier.height(8.dp))
        }
        when {
            latestKg == null -> Text("Log a body weight to see your BMI.", style = T.label, modifier = Modifier.padding(vertical = 4.dp))
            value == null -> Text("Enter your height to see your BMI.", style = T.label, modifier = Modifier.padding(vertical = 4.dp))
            else -> {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value.clean(1), style = T.headline)
                    Spacer(Modifier.width(8.dp))
                    Text(bmiCategory(value).lowercase(), style = T.label, modifier = Modifier.padding(bottom = 3.dp))
                }
                Spacer(Modifier.height(8.dp))
                BmiScale(value)
            }
        }
        Text("A rough guide; it doesn't account for muscle.", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
    }
}

/** Slim four-band BMI scale (10–40) with a marker at [value]. */
@Composable
private fun BmiScale(value: Double) {
    val frac = ((value - 10.0) / 30.0).coerceIn(0.0, 1.0).toFloat()
    Box(Modifier.fillMaxWidth().height(18.dp)) {
        Row(Modifier.fillMaxWidth().height(8.dp).align(Alignment.Center).border(1.5.dp, Punk.Ink)) {
            Box(Modifier.weight(8.5f).fillMaxHeight().background(Punk.Blue))
            Box(Modifier.weight(6.5f).fillMaxHeight().background(Punk.Yellow))
            Box(Modifier.weight(5f).fillMaxHeight().background(Punk.Orange))
            Box(Modifier.weight(10f).fillMaxHeight().background(Punk.Red))
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Box(Modifier.offset(x = maxWidth * frac - 1.5.dp).width(3.dp).fillMaxHeight().background(Punk.Ink))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text("under", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.weight(8.5f))
        Text("18.5", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.weight(6.5f))
        Text("25", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.weight(5f))
        Text("30+", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.weight(10f))
    }
}
