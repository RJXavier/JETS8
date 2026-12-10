package com.rjxavier.jets8.ui.screens

import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Alignment
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.domain.clean
import com.rjxavier.jets8.domain.fmtDuration
import com.rjxavier.jets8.domain.parseHms
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.SettingsViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage
import java.time.LocalDate

private const val REST_MIN = 5
private const val REST_MAX = 600
private val REST_PRESETS = listOf(60, 90, 120)

@Composable
fun SettingsScreen(onBackground: () -> Unit) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val lb by app.prefs.weightLb.collectAsState()
    val mi by app.prefs.distanceMi.collectAsState()
    val inch by app.prefs.heightIn.collectAsState()
    val step by app.prefs.weightStep.collectAsState()
    val rest by app.prefs.restSeconds.collectAsState()
    val autoRest by app.prefs.autoRest.collectAsState()
    val vm = appViewModel { SettingsViewModel(it.repo) }
    val setCount by vm.setCount.collectAsState()
    val exerciseCount by vm.exerciseCount.collectAsState()
    val bodyCount by vm.bodyCount.collectAsState()
    val theme by app.prefs.theme.collectAsState()
    val backdrop = Backdrop.of(app.prefs.backdrop.collectAsState().value)
    var confirmWipe by remember { mutableStateOf(false) }
    // CUSTOM stays selected once chosen, even if the value happens to match a preset.
    var custom by remember { mutableStateOf(rest !in REST_PRESETS) }

    val exportWorkouts = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.run({ app.repo.exportWorkouts(ctx, uri) }, { "EXPORTED $it SETS" }, "EXPORT FAILED") { ctx.toast(it) }
    }
    val exportBody = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.run({ app.repo.exportBody(ctx, uri) }, { "EXPORTED $it ENTRIES" }, "EXPORT FAILED") { ctx.toast(it) }
    }
    val exportRoutines = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.run({ app.repo.exportRoutines(ctx, uri) }, { "EXPORTED $it ROUTINES" }, "EXPORT FAILED") { ctx.toast(it) }
    }
    val importCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.run({ app.repo.importCsv(ctx, uri) }, { it }, "IMPORT FAILED") { ctx.toast(it) }
    }

    val steps = listOf(0.5, 1.0, 1.25, 2.5, 5.0)

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "SYSTEM", jp = "設定")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Page.Margin)) {
            SectionLabel("LOOK")
            PunkCard {
                ToggleRow("Theme", listOf("AUTO", "DAY", "NIGHT"), theme) { t -> ThemeReveal.run { app.prefs.setTheme(t) } }
                Text("AUTO follows your phone's dark mode.", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 6.dp))
                Hairline()
                BackdropRow(backdrop, onBackground)
            }

            SectionLabel("UNITS", Modifier.padding(top = 10.dp))
            PunkCard {
                ToggleRow("Weight", listOf("KG", "LB"), if (lb) 1 else 0) { app.prefs.setWeightLb(it == 1) }
                Hairline()
                ToggleRow("Distance & speed", listOf("KM · KM/H", "MI · MPH"), if (mi) 1 else 0) { app.prefs.setDistanceMi(it == 1) }
                Hairline()
                ToggleRow("Height", listOf("CM", "IN"), if (inch) 1 else 0) { app.prefs.setHeightIn(it == 1) }
                Hairline()
                ToggleRow("Weight step · ${if (lb) "lb" else "kg"}", steps.map { it.clean() }, steps.indexOf(step).coerceAtLeast(0)) { app.prefs.setWeightStep(steps[it]) }
                Text("Data is stored in metric and converted for display.", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 6.dp))
            }

            SectionLabel("REST TIMER", Modifier.padding(top = 10.dp))
            PunkCard {
                KeyValueRow("Length") { LedStrip(fmtDuration(rest), fontSize = 16) }
                Segmented(
                    REST_PRESETS.map { fmtDuration(it) } + "CUSTOM",
                    if (custom) REST_PRESETS.size else REST_PRESETS.indexOf(rest).coerceAtLeast(0),
                    Modifier.fillMaxWidth(),
                    // CUSTOM gets twice the room of each preset.
                    weights = REST_PRESETS.map { 1f } + 2f,
                ) { i ->
                    if (i == REST_PRESETS.size) custom = true
                    else { custom = false; app.prefs.setRestSeconds(REST_PRESETS[i]) }
                }
                if (custom) {
                    Spacer(Modifier.height(10.dp))
                    RestStepper(rest) { app.prefs.setRestSeconds(it) }
                    Text("−/+ steps 15 s, or type any time from 0:05 to 10:00.", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(4.dp))
                Hairline()
                ToggleRow("Auto-start after a set", listOf("ON", "OFF"), if (autoRest) 0 else 1) { app.prefs.setAutoRest(it == 0) }
            }

            SectionLabel("DATA", Modifier.padding(top = 10.dp))
            // What's stored, as LED counters.
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LedChip("$setCount SETS")
                LedChip("$exerciseCount EXERCISES")
                LedChip("$bodyCount BODY")
            }
            PunkCard {
                KeyValueRow("Export workouts", onClick = { exportWorkouts.launch("jets8_workouts_${LocalDate.now()}.csv") }) { CsvTag(Glyph.EXPORT) }
                Hairline()
                KeyValueRow("Export body weight", onClick = { exportBody.launch("jets8_bodyweight_${LocalDate.now()}.csv") }) { CsvTag(Glyph.EXPORT) }
                Hairline()
                KeyValueRow("Export routines", onClick = { exportRoutines.launch("jets8_routines_${LocalDate.now()}.csv") }) { CsvTag(Glyph.EXPORT) }
                Hairline()
                KeyValueRow("Import CSV", onClick = { importCsv.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }) { CsvTag(Glyph.IMPORT) }
            }
            Spacer(Modifier.height(12.dp))
            PunkButton("WIPE ALL LOGS", { confirmWipe = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)

            Row(Modifier.padding(top = 18.dp, bottom = 8.dp)) {
                Logo(fontSize = 12)
                Spacer(Modifier.width(10.dp))
                Text(
                    "The only gym tracker you'll need. Designed & created by Raj Xavier Rozario.",
                    style = T.tiny.copy(color = Punk.Muted).onPage(),
                )
            }
        }
    }

    if (confirmWipe) {
        ConfirmDialog(
            title = "WIPE ALL LOGS",
            message = "Permanently delete every logged set and body-weight entry? Exercises and routines are kept. Export a backup first — this cannot be undone.",
            confirmText = "WIPE",
            onConfirm = {
                vm.run({ app.repo.wipeLogs() }, { "LOGS WIPED" }, "WIPE FAILED") { ctx.toast(it) }
                confirmWipe = false
            },
            onDismiss = { confirmWipe = false },
        )
    }
}

/** The current background as a swatch and its name; opens the Background screen. */
@Composable
private fun BackdropRow(b: Backdrop, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Change background", onClick = onOpen)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.size(46.dp).border(2.dp, Punk.Ink)) {
            Box(Modifier.fillMaxWidth().height(15.dp).headerTexture(b, preview = true))
            Box(Modifier.fillMaxWidth().height(2.dp).background(Punk.Red))
            Box(Modifier.fillMaxWidth().weight(1f).background(Punk.Screen).then(if (b == Backdrop.STREET) Modifier.halftone(Punk.Screen) else Modifier.pageTexture(b, preview = true)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Background", style = T.body)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(b.label, style = T.head)
                Text("  ${b.jp}", style = T.jp.copy(color = Punk.Muted))
            }
        }
        InkIcon(Glyph.NEXT, Punk.Ink, 22.dp)
    }
}

/** − [m:ss LED] + for a custom rest length. Typing accepts "2:15", "135" (seconds) and so on. */
@Composable
private fun RestStepper(seconds: Int, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(fmtDuration(seconds)) }
    LaunchedEffect(seconds) { if (parseHms(text) != seconds) text = fmtDuration(seconds) }

    fun set(v: Int) {
        val c = v.coerceIn(REST_MIN, REST_MAX)
        text = fmtDuration(c)
        onChange(c)
    }

    Stepper(
        "CUSTOM LENGTH · M:SS", text,
        { v ->
            text = v.filter { it.isDigit() || it == ':' }.take(5)
            val s = parseHms(text)
            if (s in REST_MIN..REST_MAX) onChange(s)
        },
        onMinus = { set(seconds - 15) },
        onPlus = { set(seconds + 15) },
        keyboardType = KeyboardType.Number,
        placeholder = "0:00",
    )
}

/** The trailing end of a CSV row: a small ".CSV" stamp, the in/out icon and the go chevron. */
@Composable
private fun CsvTag(glyph: Glyph) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.rotate(-4f).border(1.5.dp, Punk.Ink).padding(horizontal = 4.dp)) { Text(".CSV", style = T.chip) }
        Spacer(Modifier.width(8.dp))
        InkIcon(glyph, Punk.Ink, 18.dp)
        InkIcon(Glyph.NEXT, Punk.Ink, 18.dp)
    }
}
