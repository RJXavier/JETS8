package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.rjxavier.jets8.domain.dayLabel
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.TrackViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.T

/** One exercise on one day: TRACK, HISTORY, GRAPH and RECORDS tabs, plus ✎ to edit the exercise. */
@Composable
fun TrackScreen(exerciseId: Long, day: Long, onBack: () -> Unit) {
    val vm = appViewModel { TrackViewModel(it.repo, exerciseId) }
    val ctx = LocalContext.current
    val exState by vm.exercise.collectAsState()
    val allSets by vm.sets.collectAsState()
    val categories by vm.categories.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val (loaded, ex) = exState
    // Each tab keeps its own saved state, so typed inputs survive a trip to HISTORY and back.
    val tabStates = rememberSaveableStateHolder()
    val catName = categories.firstOrNull { it.id == ex?.categoryId }?.name ?: ""

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = ex?.name ?: if (loaded) "EXERCISE NOT FOUND" else "LOADING…",
            subtitle = if (ex != null) "$catName · ${dayLabel(day)}" else dayLabel(day), onBack = onBack,
            actions = { if (ex != null) TextAction("✎", { editing = true }, style = T.head, description = "Edit exercise") },
            below = { UnderlineTabs(listOf("TRACK", "HISTORY", "GRAPH", "RECORDS"), tab) { tab = it } },
        )
        if (ex != null) {
            // Tabs slide towards the side of the tab you picked.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(Motion.medium()) { it / 6 * dir } + fadeIn(Motion.medium()))
                        .togetherWith(slideOutHorizontally(Motion.short()) { -it / 6 * dir } + fadeOut(Motion.short()))
                },
                label = "tab",
            ) { t ->
                tabStates.SaveableStateProvider(t) {
                    when (t) {
                        0 -> TrackTab(ex, day, allSets, vm)
                        1 -> HistoryTab(ex, allSets)
                        2 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Page.Margin)) {
                            ExerciseProgressChart(ex, allSets)
                        }
                        else -> RecordsTab(ex, allSets)
                    }
                }
            }
        } else if (loaded) {
            EmptyState("NOT FOUND", "This exercise was deleted. Go back to pick another.")
        }
    }

    if (editing && ex != null) {
        ExerciseDialog(
            categories = categories,
            editing = ex,
            loggedSets = allSets.size,
            onDismiss = { editing = false },
            onSave = { name, catId, newCat, type ->
                vm.editor.update(ex, name, catId, newCat, type) { ok ->
                    if (ok) editing = false else ctx.toast("NAME ALREADY EXISTS")
                }
            },
            onDelete = {
                editing = false
                vm.editor.delete(ex)
                onBack()
            },
        )
    }
}
