package com.rjxavier.y2fit.ui.screens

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
import com.rjxavier.y2fit.domain.clean
import com.rjxavier.y2fit.domain.fmtDuration
import com.rjxavier.y2fit.domain.parseHms
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val REST_MIN = 5
private const val REST_MAX = 600
private val REST_PRESETS = listOf(60, 90, 120, 180)

@Composable
fun SettingsScreen() {
    val app = rememberApp()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val imperial by app.prefs.imperial.collectAsState()
    val step by app.prefs.weightStep.collectAsState()
    val rest by app.prefs.restSeconds.collectAsState()
    val autoRest by app.prefs.autoRest.collectAsState()
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val body by app.repo.bodyWeights.collectAsState(initial = emptyList())
    var confirmWipe by remember { mutableStateOf(false) }
    // CUSTOM stays selected once chosen, even if the value happens to match a preset.
    var custom by remember { mutableStateOf(rest !in REST_PRESETS) }

    val exportWorkouts = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            runCatching { app.repo.exportWorkouts(ctx, uri) }
                .onSuccess { ctx.toast("EXPORTED $it SETS") }
                .onFailure { ctx.toast("EXPORT FAILED: ${it.message}") }
        }
    }
    val exportBody = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            runCatching { app.repo.exportBody(ctx, uri) }
                .onSuccess { ctx.toast("EXPORTED $it ENTRIES") }
                .onFailure { ctx.toast("EXPORT FAILED: ${it.message}") }
        }
    }
    val importCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { app.repo.importCsv(ctx, uri) }
                .onSuccess { ctx.toast(it) }
                .onFailure { ctx.toast("IMPORT FAILED: ${it.message}") }
        }
    }

    val steps = listOf(0.5, 1.0, 1.25, 2.5, 5.0)

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "SETTINGS", jp = "設定")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp)) {
            SectionLabel("UNITS")
            PunkCard {
                KeyValueRow("Units") {
                    Segmented(listOf("KG · KM", "LB · MI"), if (imperial) 1 else 0) { app.prefs.setImperial(it == 1) }
                }
                Hairline()
                KeyValueRow("Weight step") {
                    Segmented(steps.map { it.clean() }, steps.indexOf(step).coerceAtLeast(0)) { app.prefs.setWeightStep(steps[it]) }
                }
                Text("Data is stored in metric and converted for display.", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.padding(bottom = 6.dp))
            }

            SectionLabel("REST TIMER", Modifier.padding(top = 10.dp))
            PunkCard {
                KeyValueRow("Length") { LedStrip(fmtDuration(rest), fontSize = 16) }
                Segmented(
                    REST_PRESETS.map { fmtDuration(it) } + "CUSTOM",
                    if (custom) REST_PRESETS.size else REST_PRESETS.indexOf(rest).coerceAtLeast(0),
                    Modifier.fillMaxWidth(),
                ) { i ->
                    if (i == REST_PRESETS.size) custom = true
                    else { custom = false; app.prefs.setRestSeconds(REST_PRESETS[i]) }
                }
                if (custom) {
                    Spacer(Modifier.height(10.dp))
                    RestStepper(rest) { app.prefs.setRestSeconds(it) }
                    Text("−/+ steps 15 s, or type any time from 0:05 to 10:00.", style = T.tiny.copy(color = Punk.Faint), modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(4.dp))
                Hairline()
                KeyValueRow("Auto-start after a set") {
                    Segmented(listOf("ON", "OFF"), if (autoRest) 0 else 1) { app.prefs.setAutoRest(it == 0) }
                }
            }

            SectionLabel("DATA · ${allSets.size} SETS · ${exercises.size} EXERCISES · ${body.size} BODY", Modifier.padding(top = 10.dp))
            PunkCard {
                KeyValueRow("Export workouts", onClick = { exportWorkouts.launch("y2fit_workouts_${LocalDate.now()}.csv") }) {
                    Text(".csv ›", style = T.tiny.copy(color = Punk.Faint))
                }
                Hairline()
                KeyValueRow("Export body weight", onClick = { exportBody.launch("y2fit_bodyweight_${LocalDate.now()}.csv") }) {
                    Text(".csv ›", style = T.tiny.copy(color = Punk.Faint))
                }
                Hairline()
                KeyValueRow("Import CSV", onClick = { importCsv.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }) {
                    Text("Y2Fit or FitNotes ›", style = T.tiny.copy(color = Punk.Faint))
                }
            }
            Spacer(Modifier.height(12.dp))
            PunkButton("WIPE ALL LOGS", { confirmWipe = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)

            Row(Modifier.padding(top = 18.dp, bottom = 8.dp)) {
                Logo(fontSize = 12)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Fully offline gym tracker. No account, no sign-in, no ads, no network permission. " +
                        "Everything lives on this device — back it up with CSV export.",
                    style = T.tiny.copy(color = Punk.Faint),
                )
            }
        }
    }

    if (confirmWipe) {
        ConfirmDialog(
            title = "WIPE ALL LOGS",
            message = "Permanently delete every logged set and body-weight entry? Exercises are kept. Export a backup first — this cannot be undone.",
            confirmText = "WIPE",
            onConfirm = {
                scope.launch { app.repo.wipeLogs(); ctx.toast("LOGS WIPED") }
                confirmWipe = false
            },
            onDismiss = { confirmWipe = false },
        )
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
