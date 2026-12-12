package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.rjxavier.jets8.data.working
import com.rjxavier.jets8.domain.dayLabel
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.TrackViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
/** One exercise on one day: TRACK and HISTORY tabs, plus ✎ to edit the exercise. */
@Composable
fun TrackScreen(exerciseId: Long, day: Long, onBack: () -> Unit, onNext: (Long) -> Unit) {
    val vm = appViewModel { TrackViewModel(it.repo, exerciseId, day) }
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

    // Grows out of the exercise's card on the Log, and shrinks back into it on back.
    Column(Modifier.fillMaxSize().sharedContainer(exerciseCardKey(exerciseId), solid = true)) {
        ScreenHeader(
            title = ex?.name ?: if (loaded) "EXERCISE NOT FOUND" else "LOADING…",
            subtitle = if (ex != null) "$catName · ${dayLabel(day)}" else dayLabel(day), onBack = onBack,
            actions = { if (ex != null) EditKey({ editing = true }, "Edit exercise") },
            below = { UnderlineTabs(listOf("TRACK", "HISTORY"), tab.coerceAtMost(1)) { tab = it } },
        )
        if (ex != null) {
            // Tabs slide towards the side of the tab you picked.
            AnimatedContent(
                targetState = tab.coerceAtMost(1),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(Motion.medium()) { it / 6 * dir } + fadeIn(Motion.medium()))
                        .togetherWith(slideOutHorizontally(Motion.short()) { -it / 6 * dir } + fadeOut(Motion.short()))
                },
                label = "tab",
            ) { t ->
                tabStates.SaveableStateProvider(t) {
                    when (t) {
                        0 -> TrackTab(ex, day, allSets, vm, catName, onNext)
                        else -> HistoryTab(ex, remember(allSets) { allSets.working() })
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
