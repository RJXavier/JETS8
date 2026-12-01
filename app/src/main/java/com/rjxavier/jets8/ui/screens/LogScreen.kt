package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.LogViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor

@Composable
fun LogScreen(
    day: Long,
    onDayChange: (Long) -> Unit,
    onAdd: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val vm = appViewModel { LogViewModel(it.repo) }
    val ctx = LocalContext.current
    val undo = LocalUndo.current
    val haptics = rememberHaptics()
    val dayLog by remember(day) { vm.day(day) }.collectAsState(null)
    val todaysSets by remember { vm.setsOn(today()) }.collectAsState(0)

    var naming by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    var copyingToToday by remember { mutableStateOf(false) }
    val t = today()
    val isToday = day >= t
    val hasSets = dayLog?.sets?.isNotEmpty() == true

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "LOG", jp = "筋トレ") {
            HeaderNav(
                kicker = "${relativeDay(day)} · ${jpWeekday(day)}",
                title = headerDay(day),
                onPrev = { onDayChange(day - 1) },
                onNext = { if (day < t) onDayChange(day + 1) },
                nextEnabled = !isToday,
                kickerColor = if (isToday) Punk.Red else Punk.Blue,
                prevLabel = "Previous day",
                nextLabel = "Next day",
                onTitleClick = onOpenCalendar,
                onTitleLongClick = { onDayChange(t) },
                titleContent = { SlidingTitle(headerDay(day), day) },
            )
        }

        // Each day is its own page: paging to an earlier day slides the old page out to the right.
        AnimatedContent(
            targetState = day,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.medium()) { it / 5 * dir } + fadeIn(Motion.medium()))
                    .togetherWith(slideOutHorizontally(Motion.short()) { -it / 5 * dir } + fadeOut(Motion.short()))
            },
            modifier = Modifier.weight(1f),
            label = "day",
        ) { d ->
            DayPage(
                day = d,
                vm = vm,
                onAdd = onAdd,
                onCopy = { copying = true },
                onToday = { onDayChange(t) },
                onName = { naming = true },
                onOpenExercise = onOpenExercise,
                onClear = { ex ->
                    haptics.heavy()
                    vm.clearExercise(d, ex.id) { restore -> undo.show("Removed ${ex.name} from ${shortDay(d)}", restore) }
                },
            )
        }

        AnimatedVisibility(
            visible = hasSets,
            enter = expandVertically(Motion.medium()) + fadeIn(Motion.medium()),
            exit = shrinkVertically(Motion.short()) + fadeOut(Motion.short()),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Page.Margin, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                PunkButton("+ ADD EXERCISE", onAdd, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                // On a past day (e.g. opened from the calendar) the useful copy is "repeat this workout today".
                if (isToday) PunkButton("⧉", { copying = true }, Modifier.width(Ctl.Height + 2.dp), BtnStyle.SECONDARY, description = "Copy a past workout")
                else PunkButton("⧉ TO TODAY", { copyingToToday = true }, style = BtnStyle.SECONDARY, description = "Copy this workout to today")
            }
        }
    }

    val workoutName = dayLog?.name.orEmpty()
    if (naming) {
        NameWorkoutDialog(
            current = workoutName,
            day = day,
            onDismiss = { naming = false },
            onSave = { n -> vm.rename(day, n); naming = false },
        )
    }
    if (copying) {
        CopyWorkoutDialog(
            targetDay = day,
            onDismiss = { copying = false },
            onCopy = { from ->
                copying = false
                vm.copy(from, day) { n ->
                    if (n > 0) haptics.confirm()
                    ctx.toast(if (n == 0) "NOTHING TO COPY" else "COPIED $n SETS FROM ${shortDay(from)}")
                }
            },
        )
    }
    if (copyingToToday) {
        val label = workoutName.ifBlank { shortDay(day) }
        val count = dayLog?.sets?.size ?: 0
        ConfirmDialog(
            title = "COPY TO TODAY",
            message = "Copy $count sets from $label into today's log?" +
                if (todaysSets > 0) " Today already has $todaysSets sets; these are added on top." else "",
            confirmText = "COPY",
            onConfirm = {
                copyingToToday = false
                vm.copy(day, today()) { n ->
                    if (n > 0) haptics.confirm()
                    ctx.toast(if (n == 0) "NOTHING TO COPY" else "COPIED $n SETS TO TODAY")
                    if (n > 0) onDayChange(today())
                }
            },
            onDismiss = { copyingToToday = false },
        )
    }
}

/** The header's day title, sliding with the page when the day changes. */
@Composable
private fun SlidingTitle(text: String, day: Long) {
    AnimatedContent(
        targetState = day to text,
        transitionSpec = {
            val dir = if (targetState.first > initialState.first) 1 else -1
            (slideInVertically(Motion.medium()) { it / 2 * dir } + fadeIn(Motion.medium()))
                .togetherWith(slideOutVertically(Motion.quick()) { -it / 2 * dir } + fadeOut(Motion.quick()))
        },
        label = "dayTitle",
    ) { (_, s) -> Text(s.uppercase(), style = T.navTitle, maxLines = 1) }
}

/** One day's list: the workout name, its exercise cards, or the empty card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayPage(
    day: Long,
    vm: LogViewModel,
    onAdd: () -> Unit,
    onCopy: () -> Unit,
    onToday: () -> Unit,
    onName: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onClear: (Exercise) -> Unit,
) {
    val u = LocalUnits.current
    val log by remember(day) { vm.day(day) }.collectAsState(null)
    val exMap by vm.library.exercises.collectAsState()
    val categories by vm.library.categories.collectAsState()
    val catMap = remember(categories) { categories.associateBy(Category::id) }
    var collapsed by rememberSaveable(day) { mutableStateOf(setOf<Long>()) }
    val isToday = day >= today()
    val data = log

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
        verticalArrangement = Arrangement.spacedBy(Page.Gap),
    ) {
        item(key = "top") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Name this workout", onClick = onName).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val name = data?.name.orEmpty()
                    if (name.isNotBlank()) {
                        Text(name.uppercase(), style = T.head, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Text("  ✎", style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.clearAndSetSemantics { })
                    } else {
                        Text("✎ Name this workout", style = T.label.copy(color = Punk.Muted))
                    }
                }
                if (!isToday) TextAction("⟲ TODAY", onToday, style = T.chip, color = Punk.Blue, description = "Go to today")
                if (data != null && data.sets.isNotEmpty()) {
                    val volume = data.sets.sumOf { it.weightKg * it.reps }
                    LedStrip("${data.grouped.size} EX · ${data.sets.size} SETS · ${compact(u.w(volume))} ${u.wUnit}", fontSize = 13)
                }
            }
        }
        if (data != null && data.sets.isEmpty()) {
            item(key = "empty") {
                PunkCard(Modifier.animateItem(), title = "Nothing logged yet") {
                    Text("Add an exercise, or copy a past workout into this day.", style = T.label)
                    Spacer(Modifier.height(10.dp))
                    PunkButton("+ ADD EXERCISE", onAdd, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    PunkButton("⧉ COPY A WORKOUT", onCopy, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
        if (data != null) {
            items(data.grouped, key = { it.first }) { (exId, sets) ->
                val ex = exMap[exId]
                val cat = ex?.let { catMap[it.categoryId] }
                val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                val isCollapsed = exId in collapsed
                Box(
                    Modifier
                        .animateItem()
                        .combinedClickable(onClick = { onOpenExercise(exId) }, onLongClick = { ex?.let(onClear) })
                        .semantics { if (ex != null) onLongClick(label = "Remove from this day") { onClear(ex); true } },
                ) {
                    PunkCard(
                        title = ex?.name ?: "…",
                        dot = cat?.let { catColor(it.id) },
                        dashed = isCollapsed,
                        trailing = {
                            Text(
                                if (isCollapsed) {
                                    val top = sets.maxByOrNull { prKey(it, type) }
                                    "${sets.size} sets" + (top?.let { " · ${formatSet(it, type, u)}" } ?: "")
                                } else cat?.name?.uppercase().orEmpty(),
                                style = T.tiny.copy(color = Punk.Faint), maxLines = 1,
                            )
                            if (isCollapsed && sets.any { it.id in data.bestIds }) { Spacer(Modifier.width(4.dp)); Star(12) }
                            val turn by animateFloatAsState(if (isCollapsed) -90f else 0f, Motion.short(), label = "fold")
                            Box(
                                Modifier
                                    .size(Ctl.Small)
                                    .clickable(role = Role.Button) { collapsed = if (isCollapsed) collapsed - exId else collapsed + exId }
                                    .semantics { contentDescription = if (isCollapsed) "Expand" else "Collapse" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("▾", style = T.glyph, modifier = Modifier.graphicsLayer { rotationZ = turn }.clearAndSetSemantics { })
                            }
                        },
                    ) {
                        if (!isCollapsed) {
                            sets.forEachIndexed { i, s -> SetRow(s, type, u, isBest = s.id in data.bestIds, first = i == 0) }
                        }
                    }
                }
            }
            if (data.sets.isNotEmpty()) {
                item(key = "hint") { Hint("tap a card to edit · hold to remove · ▾ to fold", Modifier.animateItem()) }
            }
        }
    }
}

/** "SUN 29 NOV", with the year added when it isn't this year. */
private fun headerDay(day: Long): String {
    val label = dayLabel(day)
    return if (java.time.LocalDate.ofEpochDay(day).year == java.time.LocalDate.now().year) label.substringBeforeLast(' ') else label
}
