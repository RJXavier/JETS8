package com.rjxavier.jets8.ui.screens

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
import com.rjxavier.jets8.domain.bmi
import com.rjxavier.jets8.domain.STEP_MAX
import com.rjxavier.jets8.domain.STEP_MIN
import com.rjxavier.jets8.domain.clean
import com.rjxavier.jets8.domain.customStep
import com.rjxavier.jets8.domain.fmtDuration
import com.rjxavier.jets8.domain.parseHms
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.SettingsViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onPage
import com.rjxavier.jets8.data.CsvIO
import java.time.LocalDate
import kotlinx.coroutines.launch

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
    var customStep by remember { mutableStateOf(step !in STEP_PRESETS) }

    val exportWorkouts = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.run({ app.repo.exportWorkouts(ctx, uri) }, { "EXPORTED $it SETS" }, "EXPORT FAILED") { ctx.toast(it) }
    }
    val exportBody = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.run({ app.repo.exportBody(ctx, uri) }, { "EXPORTED $it ENTRIES" }, "EXPORT FAILED") { ctx.toast(it) }
    }
    val exportRoutines = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.run({ app.repo.exportRoutines(ctx, uri) }, { "EXPORTED $it ROUTINES" }, "EXPORT FAILED") { ctx.toast(it) }
    }
    // Import reads the file first and asks before anything is added.
    var pendingImport by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()
    val importCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { app.repo.readCsv(ctx, uri) }
                .onSuccess { text -> CsvIO.preview(text)?.let { pendingImport = text to it } ?: ctx.toast("NOT A JETS8 CSV") }
                .onFailure { ctx.toast("IMPORT FAILED: ${it.message}") }
        }
    }
    val hideInRecents by app.prefs.hideInRecents.collectAsState()
    val cloudBackup by app.prefs.cloudBackup.collectAsState()

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "SYSTEM")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Page.Margin)) {
            SectionLabel("LOOK")
            PunkCard {
                InlineToggle("Theme", listOf("AUTO", "DAY", "NIGHT"), theme, 210.dp) { t -> ThemeReveal.run { app.prefs.setTheme(t) } }
                Hairline()
                BackdropRow(backdrop, onBackground)
            }

            SectionLabel("UNITS", Modifier.padding(top = 10.dp))
            PunkCard {
                InlineToggle("Weight", listOf("KG", "LB"), if (lb) 1 else 0) { app.prefs.setWeightLb(it == 1) }
                Hairline()
                InlineToggle("Distance", listOf("KM", "MI"), if (mi) 1 else 0) { app.prefs.setDistanceMi(it == 1) }
                Hairline()
                InlineToggle("Height", listOf("CM", "IN"), if (inch) 1 else 0) { app.prefs.setHeightIn(it == 1) }
                Hairline()
                Text("Weight step · ${if (lb) "lb" else "kg"}", style = T.body, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                Segmented(
                    STEP_PRESETS.map { it.clean() } + "CUSTOM",
                    if (customStep) STEP_PRESETS.size else STEP_PRESETS.indexOf(step).coerceAtLeast(0),
                    Modifier.fillMaxWidth(),
                    weights = STEP_PRESETS.map { 1f } + 2f,
                ) { i ->
                    if (i == STEP_PRESETS.size) customStep = true
                    else { customStep = false; app.prefs.setWeightStep(STEP_PRESETS[i]) }
                }
                if (customStep) {
                    Spacer(Modifier.height(10.dp))
                    StepStepper(step, lb) { app.prefs.setWeightStep(it) }
                }
                Spacer(Modifier.height(8.dp))
            }

            SectionLabel("REST TIMER", Modifier.padding(top = 10.dp))
            PunkCard {
                Spacer(Modifier.height(8.dp))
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
                }
                Spacer(Modifier.height(8.dp))
                Hairline()
                InlineToggle("Auto-start after a set", listOf("ON", "OFF"), if (autoRest) 0 else 1) { app.prefs.setAutoRest(it == 0) }
            }

            SectionLabel("PRIVACY", Modifier.padding(top = 10.dp))
            PunkCard {
                InlineToggle("Hide in recent apps", listOf("ON", "OFF"), if (hideInRecents) 0 else 1) { app.prefs.setHideInRecents(it == 0) }
                Hairline()
                InlineToggle("Google cloud backup", listOf("ON", "OFF"), if (cloudBackup) 0 else 1) { app.prefs.setCloudBackup(it == 0) }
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
            Spacer(Modifier.height(10.dp))
            PunkButton("WIPE ALL LOGS", { confirmWipe = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)

            Row(Modifier.padding(top = 14.dp, bottom = 8.dp)) {
                Logo(13.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "JETS8™ is a focused, training log for your lifts." + "© 2026 Raj Xavier Rozario. All rights reserved.",
                    style = T.tiny.copy(color = Punk.Muted).onPage(),
                )
            }
        }
    }

    pendingImport?.let { (text, what) ->
        ConfirmDialog(
            title = "IMPORT CSV",
            message = "Add $what from this file? Anything you already have is skipped.",
            confirmText = "IMPORT",
            onConfirm = {
                pendingImport = null
                vm.run({ app.repo.importCsv(text) }, { it }, "IMPORT FAILED") { ctx.toast(it) }
            },
            onDismiss = { pendingImport = null },
        )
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

/** One-line setting: label on the left, a compact switch on the right. */
@Composable
private fun InlineToggle(label: String, options: List<String>, selected: Int, width: androidx.compose.ui.unit.Dp = 132.dp, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, modifier = Modifier.weight(1f))
        Segmented(options, selected, Modifier.width(width), onSelect = onSelect)
    }
}

/** The current background as a swatch and its name; opens the Background screen. */
@Composable
private fun BackdropRow(b: Backdrop, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Change background", onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.size(40.dp).border(2.dp, Punk.Ink)) {
            Box(Modifier.fillMaxWidth().height(15.dp).headerTexture(b, preview = true))
            Box(Modifier.fillMaxWidth().height(2.dp).background(Punk.Red))
            Box(Modifier.fillMaxWidth().weight(1f).background(Punk.Screen).then(if (b == Backdrop.STREET) Modifier.halftone(Punk.Screen) else Modifier.pageTexture(b, preview = true)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Background", style = T.body)
            Text(b.label, style = T.head)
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

private val STEP_PRESETS = listOf(0.5, 1.0, 1.25, 2.5, 5.0)

/** − [step] + for a custom weight step; −/+ move by 0.25, typing takes any step in [STEP_MIN]..[STEP_MAX]. */
@Composable
private fun StepStepper(step: Double, lb: Boolean, onChange: (Double) -> Unit) {
    var text by remember { mutableStateOf(step.clean()) }
    fun set(v: Double) {
        val c = customStep(v)
        text = c.clean()
        onChange(c)
    }
    Stepper(
        "CUSTOM STEP · ${if (lb) "LB" else "KG"}", text,
        { v ->
            text = v.decimalInput().take(5)
            text.toDoubleOrNull()?.takeIf { it in STEP_MIN..STEP_MAX }?.let { onChange(customStep(it)) }
        },
        onMinus = { set(step - 0.25) },
        onPlus = { set(step + 0.25) },
        placeholder = "0",
    )
}

/** The trailing end of a CSV row: a small ".CSV" stamp, the in/out icon and the go chevron. */
@Composable
private fun CsvTag(glyph: Glyph) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.border(1.5.dp, Punk.Ink).padding(horizontal = 4.dp)) { Text(".CSV", style = T.chip) }
        Spacer(Modifier.width(8.dp))
        InkIcon(glyph, Punk.Ink, 18.dp)
        InkIcon(Glyph.NEXT, Punk.Ink, 18.dp)
    }
}
