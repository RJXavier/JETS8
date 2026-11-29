package com.rjxavier.y2fit.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.domain.clean
import com.rjxavier.y2fit.domain.fmtDuration
import com.rjxavier.y2fit.domain.parseHms
import com.rjxavier.y2fit.ui.components.*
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
        TitleBar("SYSTEM CONFIG", "設定")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PunkCard(title = "UNITS", tape = true) {
                ChipRow(listOf("METRIC · KG · KM", "IMPERIAL · LB · MI"), if (imperial) 1 else 0) { app.prefs.setImperial(it == 1) }
                Spacer(Modifier.height(6.dp))
                Text("DATA IS STORED IN METRIC AND CONVERTED FOR DISPLAY — SWITCH ANY TIME.", style = T.tiny)
                Spacer(Modifier.height(12.dp))
                Text("WEIGHT INCREMENT", style = T.tiny)
                Spacer(Modifier.height(4.dp))
                ChipRow(steps.map { it.clean() }, steps.indexOf(step).coerceAtLeast(0)) { app.prefs.setWeightStep(steps[it]) }
            }
            PunkCard(title = "REST TIMER") {
                val options = REST_PRESETS.map { fmtDuration(it) } + "CUSTOM"
                val sel = if (custom) options.lastIndex else REST_PRESETS.indexOf(rest).coerceAtLeast(0)
                ChipRow(options, sel) { i ->
                    if (i == options.lastIndex) custom = true
                    else { custom = false; app.prefs.setRestSeconds(REST_PRESETS[i]) }
                }
                if (custom) {
                    Spacer(Modifier.height(10.dp))
                    RestStepper(rest) { app.prefs.setRestSeconds(it) }
                    Text("−/+ STEP BY 15 S, OR TYPE ANY TIME FROM 0:05 TO 10:00.", style = T.tiny)
                }
                Spacer(Modifier.height(12.dp))
                Text("AUTO-START AFTER SAVING A SET", style = T.tiny)
                Spacer(Modifier.height(4.dp))
                ChipRow(listOf("ON", "OFF"), if (autoRest) 0 else 1) { app.prefs.setAutoRest(it == 0) }
            }
            PunkCard(title = "DATA · BACKUP") {
                Text("${allSets.size} SETS · ${exercises.size} EXERCISES · ${body.size} BODY ENTRIES", style = T.bodyBold.copy(fontSize = T.label.fontSize))
                Spacer(Modifier.height(10.dp))
                PunkButton("EXPORT WORKOUTS (.CSV)", { exportWorkouts.launch("y2fit_workouts_${LocalDate.now()}.csv") }, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                Spacer(Modifier.height(6.dp))
                PunkButton("EXPORT BODY WEIGHT (.CSV)", { exportBody.launch("y2fit_bodyweight_${LocalDate.now()}.csv") }, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                Spacer(Modifier.height(6.dp))
                PunkButton("IMPORT CSV", { importCsv.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                Spacer(Modifier.height(4.dp))
                Text("IMPORT ACCEPTS Y2FIT EXPORTS AND FITNOTES CSV EXPORTS.", style = T.tiny)
                Spacer(Modifier.height(12.dp))
                PunkButton("WIPE ALL LOGS", { confirmWipe = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)
            }
            PunkCard(title = "ABOUT", trailing = { Logo(fontSize = 13) }) {
                Text(
                    "Fully offline gym tracker. No account, no sign-in, no ads, no network permission. " +
                        "Everything lives in a local database on this device — back it up with CSV export.",
                    style = T.label,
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

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBtn("−") { set(seconds - 15) }
        PunkField(
            text,
            { v ->
                text = v.filter { it.isDigit() || it == ':' }.take(5)
                val s = parseHms(text)
                if (s in REST_MIN..REST_MAX) onChange(s)
            },
            Modifier.weight(1f).padding(horizontal = 6.dp),
            placeholder = "0:00", keyboardType = KeyboardType.Number, center = true, led = true, big = true,
        )
        IconBtn("+") { set(seconds + 15) }
    }
}
