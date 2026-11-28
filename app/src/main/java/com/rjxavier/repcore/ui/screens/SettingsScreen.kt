package com.rjxavier.repcore.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rjxavier.repcore.domain.clean
import com.rjxavier.repcore.domain.fmtDuration
import com.rjxavier.repcore.ui.components.*
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import kotlinx.coroutines.launch
import java.time.LocalDate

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
    val rests = listOf(30, 60, 90, 120, 180, 240, 300)

    Column(Modifier.fillMaxSize()) {
        AppTitleBar("SYSTEM CONFIG", "05")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel(title = "UNITS", code = "U") {
                ChipRow(listOf("METRIC // KG · KM", "IMPERIAL // LB · MI"), if (imperial) 1 else 0) { app.prefs.setImperial(it == 1) }
                Spacer(Modifier.height(6.dp))
                Text("DATA IS STORED IN METRIC AND CONVERTED FOR DISPLAY — SWITCH ANY TIME.", style = T.tiny)
            }
            Panel(title = "WEIGHT INCREMENT", code = "+/−") {
                ChipRow(steps.map { it.clean() }, steps.indexOf(step).coerceAtLeast(0)) { app.prefs.setWeightStep(steps[it]) }
            }
            Panel(title = "REST TIMER", code = "T") {
                ChipRow(rests.map { fmtDuration(it) }, rests.indexOf(rest).coerceAtLeast(0)) { app.prefs.setRestSeconds(rests[it]) }
                Spacer(Modifier.height(10.dp))
                Text("AUTO-START AFTER SAVING A SET", style = T.label)
                Spacer(Modifier.height(6.dp))
                ChipRow(listOf("ON", "OFF"), if (autoRest) 0 else 1) { app.prefs.setAutoRest(it == 0) }
            }
            Panel(title = "DATA // BACKUP", code = "CSV", accent = Y2K.Pink) {
                Text("${allSets.size} SETS · ${exercises.size} EXERCISES · ${body.size} BODY ENTRIES", style = T.label.copy(color = Y2K.Ink))
                Spacer(Modifier.height(12.dp))
                Y2KButton("EXPORT WORKOUTS (.CSV)", { exportWorkouts.launch("repcore_workouts_${LocalDate.now()}.csv") }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Y2KButton("EXPORT BODY WEIGHT (.CSV)", { exportBody.launch("repcore_bodyweight_${LocalDate.now()}.csv") }, Modifier.fillMaxWidth(), BtnStyle.GHOST)
                Spacer(Modifier.height(8.dp))
                Y2KButton("IMPORT CSV", { importCsv.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }, Modifier.fillMaxWidth(), BtnStyle.GHOST)
                Spacer(Modifier.height(6.dp))
                Text("IMPORT ACCEPTS REPCORE EXPORTS AND FITNOTES CSV EXPORTS.", style = T.tiny)
                Spacer(Modifier.height(14.dp))
                Y2KButton("WIPE ALL LOGS", { confirmWipe = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)
            }
            Panel(title = "ABOUT", code = "v1.0", accent = Y2K.Muted) {
                Text("REPCORE//2K", style = T.title.copy(color = Y2K.Blue))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Fully offline gym tracker. No account, no sign-in, no ads, no network permission. " +
                        "Everything lives in a local database on this device — back it up with CSV export.",
                    style = T.body.copy(color = Y2K.Muted),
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
