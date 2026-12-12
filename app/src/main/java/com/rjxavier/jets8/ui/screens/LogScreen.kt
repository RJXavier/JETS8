package com.rjxavier.jets8.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.data.working
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.foundation.layout.size
import com.rjxavier.jets8.ui.state.LogViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor
import com.rjxavier.jets8.ui.theme.onPage
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LogScreen(
    day: Long,
    onDayChange: (Long) -> Unit,
    onAdd: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onOpenCalendar: () -> Unit,
    onRoutines: () -> Unit,
) {
    val vm = appViewModel { LogViewModel(it.repo) }
    val ctx = LocalContext.current
    val undo = LocalUndo.current
    val haptics = rememberHaptics()
    val dayLog by remember(day) { vm.day(day) }.collectAsState(null)

    var naming by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    var copyingToToday by remember { mutableStateOf(false) }
    val t = today()
    val isToday = day >= t
    // Keyed by today, so after midnight it counts the new day.
    val todaysSets by remember(t) { vm.setsOn(t) }.collectAsState(0)
    val hasSets = dayLog?.sets?.isNotEmpty() == true || dayLog?.planned?.isNotEmpty() == true

    // Swiping pages between workout days, skipping rest days; the open day is always a page,
    // and so is today, so the arrows and the calendar can still land on any day.
    val trained by remember { vm.trainedDays }.collectAsState(null)
    val pages = remember(trained, day, t) { (trained.orEmpty().filter { it <= t } + day + t).distinct().sorted() }
    val pager = rememberPagerState(initialPage = pages.indexOf(day).coerceAtLeast(0)) { pages.size }
    LaunchedEffect(day, pages) {
        val i = pages.indexOf(day)
        if (i < 0 || pages.getOrNull(pager.currentPage) == day) return@LaunchedEffect
        if (abs(pager.currentPage - i) == 1) pager.animateScrollToPage(i, animationSpec = Motion.glide()) else pager.scrollToPage(i)
    }
    // If a day-change slide is cut off (a restarted effect, a stray touch), the pager would sit
    // between two days until the next touch, so finish the move onto the nearer page.
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress }.collect { moving ->
            if (!moving && abs(pager.currentPageOffsetFraction) > 0.001f) pager.animateScrollToPage(pager.currentPage, animationSpec = Motion.glide())
        }
    }
    val latestPages by rememberUpdatedState(pages)
    val latestDay by rememberUpdatedState(day)
    // Only a page the user swiped to changes the day; restored or programmatic scrolls don't.
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    var swiped by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) swiped = true }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { p ->
            if (!swiped) return@collect
            swiped = false
            latestPages.getOrNull(p)?.let { if (it != latestDay) onDayChange(it) }
        }
    }

    // The big date shrinks into the header over the first 64dp of scrolling, and the street
    // print behind drifts up at 0.4x (capped, so its bottom edge stays behind the tab bar).
    val density = LocalDensity.current
    val collapseRange = with(density) { 64.dp.toPx() }
    val parallaxCap = with(density) { 120.dp.toPx() }
    var scrolled by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(day) { scrolled = 0f; StreetParallax.scrolled = 0f }
    DisposableEffect(Unit) { onDispose { StreetParallax.scrolled = 0f } }
    val scrollWatch = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) {
                    scrolled = (scrolled - consumed.y).coerceAtLeast(0f)
                    StreetParallax.scrolled = scrolled.coerceAtMost(parallaxCap)
                }
                return Offset.Zero
            }
        }
    }
    val expanded = { 1f - (scrolled / collapseRange).coerceIn(0f, 1f) }

    Column(Modifier.fillMaxSize()) {
        AppHeader(section = "LOG") {
            HeaderNav(
                kicker = relativeDay(day),
                title = headerDay(day),
                onPrev = { onDayChange(day - 1) },
                onNext = { if (day < t) onDayChange(day + 1) },
                nextEnabled = !isToday,
                kickerColor = if (isToday) Punk.RedText else Punk.Blue,
                prevLabel = "Previous day",
                nextLabel = "Next day",
                onTitleClick = onOpenCalendar,
                onTitleLongClick = { onDayChange(t) },
                titleContent = {
                    SlidingTitle(
                        headerDay(day), day,
                        Modifier.layout { m, c ->
                            // Laid out at its scaled height, so the header itself shrinks as it collapses.
                            val p = m.measure(c)
                            val sc = 1f + 0.45f * expanded()
                            layout(p.width, (p.height * sc).roundToInt()) {
                                p.placeWithLayer(0, 0) { scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(0.5f, 0f) }
                            }
                        },
                    )
                },
            )
        }

        // Each workout day is its own page; the neighbours slide in under the thumb.
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).nestedScroll(scrollWatch),
            key = { pages.getOrElse(it) { -it.toLong() } },
            pageSpacing = 8.dp,
        ) { i ->
            val d = pages.getOrElse(i) { day }
            DayPage(
                modifier = Modifier.graphicsLayer {
                    val off = abs((pager.currentPage - i) + pager.currentPageOffsetFraction).coerceAtMost(1f)
                    alpha = 1f - 0.35f * off
                    scaleX = 1f - 0.04f * off
                    scaleY = 1f - 0.04f * off
                },
                day = d,
                vm = vm,
                onAdd = onAdd,
                onCopy = { copying = true },
                onToday = { onDayChange(t) },
                onName = { naming = true },
                onOpenExercise = onOpenExercise,
                onRoutines = onRoutines,
                onStopRoutine = { vm.stopRoutine(d) },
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
                PunkButton("▶", onRoutines, Modifier.widthIn(min = Ctl.Height + 2.dp), BtnStyle.SECONDARY, description = "Routines", caption = "Routine")
                Spacer(Modifier.width(8.dp))
                // On a past day (e.g. opened from the calendar) the useful copy is "repeat this workout today".
                if (isToday) PunkButton("⧉", { copying = true }, Modifier.widthIn(min = Ctl.Height + 2.dp), BtnStyle.SECONDARY, description = "Copy a past workout", caption = "Copy")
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

/**
 * The header's day title. When the day changes the letters swap one after another, 30 ms apart,
 * rolling in from the side the day moved towards.
 */
@Composable
private fun SlidingTitle(text: String, day: Long, modifier: Modifier = Modifier) {
    var last by remember { mutableLongStateOf(day) }
    val dir = if (day >= last) 1 else -1
    SideEffect { last = day }
    val shown = text.uppercase()
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        shown.forEachIndexed { i, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    (slideInVertically(tween(Motion.SHORT, delayMillis = i * 30, easing = Motion.Ease)) { it / 2 * dir } + fadeIn(tween(Motion.SHORT, delayMillis = i * 30)))
                        .togetherWith(slideOutVertically(tween(Motion.QUICK, delayMillis = i * 30)) { -it / 2 * dir } + fadeOut(tween(Motion.QUICK, delayMillis = i * 30)))
                        .using(SizeTransform(clip = false))
                },
                label = "dayLetter$i",
            ) { c -> Text(c.toString(), style = T.navTitle, maxLines = 1) }
        }
    }
}

/** One day's list: the workout name, its exercise cards, or the empty card. */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DayPage(
    modifier: Modifier = Modifier,
    day: Long,
    vm: LogViewModel,
    onAdd: () -> Unit,
    onCopy: () -> Unit,
    onToday: () -> Unit,
    onName: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onRoutines: () -> Unit,
    onStopRoutine: () -> Unit,
    onClear: (Exercise) -> Unit,
) {
    val u = LocalUnits.current
    val log by remember(day) { vm.day(day) }.collectAsState(null)
    val exMap by vm.library.exercises.collectAsState()
    val categories by vm.library.categories.collectAsState()
    val catMap = remember(categories) { categories.associateBy(Category::id) }
    var collapsed by rememberSaveable(day) { mutableStateOf(setOf<Long>()) }
    val nextUp by remember(day) { vm.nextRoutine(day) }.collectAsState(null)
    val isToday = day >= today()
    val data = log
    // Sets added while this day is open drop in with a flash; the ones already there don't.
    val arrivals = rememberArrivals(data?.sets?.map { it.id }.orEmpty(), ready = data != null)

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
        verticalArrangement = Arrangement.spacedBy(Page.Gap),
    ) {
        item(key = "top") {
            Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Name this workout", onClick = onName).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val name = data?.name.orEmpty()
                    if (name.isNotBlank()) {
                        Text(name.uppercase(), style = T.head, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).ticker())
                        Spacer(Modifier.width(8.dp))
                        PencilBadge()
                    } else {
                        // An empty name reads as a field waiting to be filled, not a stray caption.
                        Row(
                            Modifier.dashedBorder(color = Punk.Muted).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PencilBadge()
                            Spacer(Modifier.width(6.dp))
                            Text("Name this workout", style = T.label.copy(color = Punk.Ink))
                        }
                    }
                }
                if (!isToday) TextAction("⟲ TODAY", onToday, style = T.chip, color = Punk.Blue, description = "Go to today")
            }
            // The day's totals as one slim LED strip under the name, split into sections.
            if (data != null && data.sets.isNotEmpty()) {
                // Warm-ups are logged but don't count towards sets or volume.
                val work = data.sets.working()
                val volume = work.sumOf { it.weightKg * it.reps }
                val cardioMin = data.sets.filter { s -> exMap[s.exerciseId]?.let { isCardio(it.type, catMap[it.categoryId]?.name) } == true }.sumOf { it.durationSec }.let { (it / 60.0).roundToInt() }
                LedStrip(
                    listOfNotNull(
                        "${data.grouped.size} EX",
                        "${work.size} SETS",
                        if (volume > 0) "${compact(u.w(volume))} ${u.wUnit}" else null,
                        data.minutes?.let { "$it MIN" },
                        if (cardioMin > 0) "$cardioMin MIN CARDIO" else null,
                    ),
                    Modifier.padding(top = 8.dp),
                )
            }
            }
        }
        if (data != null && data.planned.isNotEmpty()) {
            item(key = "routine") {
                val done = data.planned.size - data.todo.size
                Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    Sticker("▶ ROUTINE", Punk.Yellow)
                    Spacer(Modifier.width(8.dp))
                    Text("$done of ${data.planned.size} exercises started", style = T.tiny.copy(color = Punk.Muted).onPage(), modifier = Modifier.weight(1f))
                    TextAction("✕ STOP", onStopRoutine, style = T.chip, description = "Stop following this routine")
                }
            }
        }
        if (data != null && data.sets.isEmpty() && data.planned.isEmpty()) {
            item(key = "empty") {
                PunkCard(Modifier.animateItem(), title = "Nothing logged yet") {
                    Text("Add an exercise, start a routine, or copy a past workout into this day.", style = T.label)
                    Spacer(Modifier.height(10.dp))
                    nextUp?.let { r ->
                        // Next in the rotation: the routine done longest ago of those used lately.
                        PunkButton("▶ NEXT UP: ${r.name.uppercase()}", { vm.startRoutine(day, r.id) }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                    }
                    PunkButton("+ ADD EXERCISE", onAdd, Modifier.fillMaxWidth(), if (nextUp != null) BtnStyle.SECONDARY else BtnStyle.PRIMARY)
                    Spacer(Modifier.height(6.dp))
                    PunkButton(if (nextUp != null) "▶ OTHER ROUTINES" else "▶ START A ROUTINE", onRoutines, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                    Spacer(Modifier.height(6.dp))
                    PunkButton("⧉ COPY A WORKOUT", onCopy, Modifier.fillMaxWidth(), BtnStyle.SECONDARY)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
        if (data != null) {
            // Cardio sits after the lifts, under its own label, one line per machine.
            fun cardioOf(id: Long) = exMap[id]?.let { isCardio(it.type, catMap[it.categoryId]?.name) } == true
            val ordered = data.grouped.sortedBy { cardioOf(it.first) }
            val firstCardio = ordered.firstOrNull { cardioOf(it.first) }?.first
            items(ordered, key = { it.first }) { (exId, sets) ->
                val ex = exMap[exId]
                val cat = ex?.let { catMap[it.categoryId] }
                val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                val cardio = cardioOf(exId)
                Column(Modifier.animateItem()) {
                // Joined to the card above: a yellow tab bridges the gap between the two.
                if (exId in data.linked && !cardio) Row(Modifier.padding(start = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(4.dp).height(14.dp).background(Punk.Yellow).border(1.dp, Punk.Ink))
                    Spacer(Modifier.width(6.dp))
                    Text("SUPERSET", style = T.chip.copy(color = Punk.Ink).onPage())
                }
                if (exId == firstCardio) {
                    val mins = ordered.filter { cardioOf(it.first) }.sumOf { g -> g.second.sumOf { it.durationSec } }.let { (it / 60.0).roundToInt() }
                    SectionLabel("CARDIO", trailing = if (mins > 0) "$mins min" else null)
                }
                val isCollapsed = exId in collapsed
                val plan = data.planned.firstOrNull { it.exerciseId == exId }
                Box(
                    Modifier
                        .sharedContainer(exerciseCardKey(exId))
                        .combinedClickable(onClick = { Hints.used(Hints.LOG_CARD); onOpenExercise(exId) }, onLongClick = { Hints.used(Hints.LOG_CARD); ex?.let(onClear) })
                        .semantics { if (ex != null) onLongClick(label = "Remove from this day") { onClear(ex); true } },
                ) {
                    PunkCard(
                        title = ex?.name ?: "…",
                        spine = cat?.let { catColor(it.id) },
                        subtitle = cat?.name?.lowercase(),
                        trailing = {
                            Text(
                                sets.count { !it.warmup }.let { n -> plan?.let { "$n/${it.sets} sets" } ?: "$n ${if (n == 1) "set" else "sets"}" },
                                style = T.tiny.copy(color = Punk.Muted), maxLines = 1,
                            )
                            FoldKey(!isCollapsed, { collapsed = if (isCollapsed) collapsed - exId else collapsed + exId }, ex?.name.orEmpty())
                        },
                    ) {
                        if (cardio) {
                            CardioLine(sets, u)
                        } else if (isCollapsed) {
                            // Folded: each set as a small chip, the record set in yellow.
                            FlowRow(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                sets.forEach { s -> SetChip(formatSet(s, type, u), best = s.id in data.bestIds) }
                            }
                        } else {
                            val labels = setLabels(sets)
                            sets.forEachIndexed { i, s ->
                                key(s.id) { SetRow(s, type, u, isBest = s.id in data.bestIds, first = i == 0, fresh = s.id in arrivals, label = labels[i]) }
                            }
                        }
                        // With one card the strip above already says the same total.
                        if (ordered.size > 1) SetsFooter(sets, type, u)
                    }
                }
                }
            }
            items(data.todo, key = { "todo${it.id}" }) { p ->
                val ex = exMap[p.exerciseId]
                Box(Modifier.animateItem().clickable(role = Role.Button, onClickLabel = "Log ${ex?.name}") { onOpenExercise(p.exerciseId) }) {
                    PunkCard(
                        title = ex?.name ?: "…",
                        spine = ex?.let { catColor(it.categoryId) },
                        dashed = true,
                        trailing = { Text("TO DO · ${targetText(p, ex?.type)}", style = T.tiny.copy(color = Punk.Muted), maxLines = 1) },
                    ) {
                        // What to beat: the last session of this exercise, before the first set.
                        data.lastTime[p.exerciseId]?.takeIf { it.isNotEmpty() && ex != null }?.let { last ->
                            Text("last ${shortDay(last.first().epochDay).lowercase()} · ${sessionLine(ex!!.type, last, u)}", style = T.tiny.copy(color = Punk.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
            }
            if (data.sets.isNotEmpty()) {
                item(key = "hint") { OnceHint(Hints.LOG_CARD, "tap a card to edit · hold to remove · yellow key folds", Modifier.animateItem()) }
            }
        }
    }
}

/** "SUN 29 NOV", with the year added when it isn't this year. */
private fun headerDay(day: Long): String {
    val label = dayLabel(day)
    return if (java.time.LocalDate.ofEpochDay(day).year == java.time.LocalDate.now().year) label.substringBeforeLast(' ') else label
}

/** A cardio exercise on the Log: its total time as an LED odometer, then distance, pace and extras. */
@Composable
private fun CardioLine(sets: List<WorkoutSet>, u: Units) {
    val sum = summarize(sets)
    val pace = if (sum.distance > 0 && sum.duration > 0) "${fmtDuration(u.pace(sum.duration / sum.distance).toInt())} /${u.dUnit}" else null
    val line = listOfNotNull(
        sum.distance.takeIf { it > 0 }?.let { "${u.d(it).clean(2)} ${u.dUnit}" },
        pace,
        sets.size.takeIf { it > 1 }?.let { "$it bouts" },
    ).joinToString(" · ")
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.background(Punk.LedBg).border(1.5.dp, Punk.Ink).padding(horizontal = 8.dp, vertical = 2.dp)) {
            Text(if (sum.duration > 0) fmtDuration(sum.duration) else "—", style = T.ledField)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (line.isNotEmpty()) Text(line, style = T.bodyBold, maxLines = 1)
            sets.lastOrNull()?.let { cardioExtras(it, u) }?.takeIf { it.isNotEmpty() }?.let { Text(it, style = T.tiny) }
        }
    }
}

/** The yellow pencil key beside the workout name, matching the edit keys elsewhere. */
@Composable
private fun PencilBadge() {
    Box(Modifier.inked(fill = Punk.Yellow, shadow = Punk.Ink, offset = 2.dp, border = 1.5.dp).size(24.dp), contentAlignment = Alignment.Center) {
        InkIcon(Glyph.EDIT, Punk.Black, 14.dp)
    }
}
