package com.rjxavier.jets8.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.scaleOut
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rjxavier.jets8.domain.Units
import com.rjxavier.jets8.domain.fmtDuration
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.timer.RestTimer
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.screens.*
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Tab(val route: String, val label: String, val spoken: String, val glyph: Glyph) {
    LOG("log", "LOG", "Log", Glyph.LOG),
    CAL("calendar", "CAL", "Calendar", Glyph.CAL),
    STATS("progress", "STATS", "Stats", Glyph.STATS),
    BODY("body", "BODY", "Body", Glyph.BODY),
    SYS("settings", "SYS", "System", Glyph.SYS),
}

private fun isTab(route: String?) = Tab.entries.any { it.route == route }

/**
 * Navigation feel: tabs fade through each other with a slight settle; pushed screens (picker,
 * exercise) slide in from the right and back out the same way.
 */
private typealias Enter = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition
private typealias Exit = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition

/** +1 when moving to a tab further right in the bar, -1 to the left, 0 when either isn't a tab. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabTravel(): Int {
    val from = Tab.entries.indexOfFirst { it.route == initialState.destination.route }
    val to = Tab.entries.indexOfFirst { it.route == targetState.destination.route }
    return if (from < 0 || to < 0) 0 else (to - from).coerceIn(-1, 1)
}

// Between tabs the content shifts about 16dp in the direction the underline travels.
private val enterAnim: Enter = {
    if (isTab(targetState.destination.route) && isTab(initialState.destination.route)) {
        val dir = tabTravel()
        fadeIn(Motion.medium()) + slideInHorizontally(Motion.glide()) { (it * 0.04f * dir).toInt() }
    } else slideInHorizontally(Motion.medium()) { it / 4 } + fadeIn(Motion.medium())
}
private val exitAnim: Exit = {
    if (isTab(targetState.destination.route) && isTab(initialState.destination.route)) {
        val dir = tabTravel()
        fadeOut(Motion.quick()) + slideOutHorizontally(Motion.short()) { -(it * 0.04f * dir).toInt() }
    } else slideOutHorizontally(Motion.medium()) { -it / 10 } + fadeOut(Motion.short())
}
// Back from a tab to Log moves like a tab switch, so the content follows the underline.
private val popEnterAnim: Enter = {
    if (isTab(targetState.destination.route) && isTab(initialState.destination.route)) enterAnim(this)
    else slideInHorizontally(Motion.medium()) { -it / 10 } + fadeIn(Motion.medium())
}
// Shrinks a little as it leaves, so dragging the back gesture previews the screen underneath.
private val popExitAnim: Exit = {
    if (isTab(targetState.destination.route) && isTab(initialState.destination.route)) exitAnim(this)
    else slideOutHorizontally(Motion.medium()) { it / 4 } + scaleOut(Motion.medium(), targetScale = 0.9f) + fadeOut(Motion.short())
}

// Log ↔ exercise: the card grows into the screen (see sharedContainer), so the screens only cross-fade.
private fun AnimatedContentTransitionScope<NavBackStackEntry>.logAndTrack() =
    initialState.destination.route == Tab.LOG.route && targetState.destination.route?.startsWith("track/") == true ||
        targetState.destination.route == Tab.LOG.route && initialState.destination.route?.startsWith("track/") == true

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppRoot(openPicker: Boolean = false) {
    val app = rememberApp()
    val lb by app.prefs.weightLb.collectAsState()
    val mi by app.prefs.distanceMi.collectAsState()
    val inch by app.prefs.heightIn.collectAsState()
    val units = remember(lb, mi, inch) { Units(lb, mi, inch) }
    val nav = rememberNavController()
    val undo = remember { UndoState() }
    var selectedDay by rememberSaveable { mutableLongStateOf(today()) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBottom = isTab(route)

    // Roll "today" over at midnight: if you were looking at today, follow it to the new day.
    var knownToday by rememberSaveable { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = today()
            if (now != knownToday) {
                if (selectedDay == knownToday) selectedDay = now
                knownToday = now
            }
            delay(30_000)
        }
    }
    // Launcher shortcut: go straight to the exercise picker for today.
    var shortcutHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openPicker) {
        if (openPicker && !shortcutHandled) {
            shortcutHandled = true
            showSplash = false
            nav.navigate("picker/${today()}")
        }
    }

    fun goTab(t: Tab) = nav.navigateTab(t.route)

    CompositionLocalProvider(LocalUnits provides units, LocalUndo provides undo) {
        Box(Modifier.fillMaxSize().themeReveal().background(Punk.Screen)) {
            // The page texture sits behind everything. The STREET option adds the faint
            // street print at a fixed size, so it doesn't shift when the rest bar or bottom bar
            // comes and goes; it pans to each tab's slice.
            Box(Modifier.fillMaxSize().pageTexture())
            if (Backdrop.current == Backdrop.STREET) StreetPrint(streetSlice(route), Modifier.safeDrawingPadding())
            // The status bar sits on the header band's texture, and the navigation bar on the
            // bottom bar's when that's showing, so the bands run to the screen edges.
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).headerTexture())
            if (showBottom) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).headerTexture(fadeUp = true).background(BarPlate))
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedScope provides this) {
                    NavHost(
                        navController = nav,
                        startDestination = Tab.LOG.route,
                        enterTransition = enterAnim,
                        exitTransition = exitAnim,
                        popEnterTransition = popEnterAnim,
                        popExitTransition = popExitAnim,
                    ) {
                        composable(
                            Tab.LOG.route,
                            exitTransition = { if (logAndTrack()) fadeOut(Motion.medium()) else exitAnim(this) },
                            popEnterTransition = { if (logAndTrack()) fadeIn(Motion.medium()) else popEnterAnim(this) },
                        ) {
                            CompositionLocalProvider(LocalScreenScope provides this) { LogScreen(
                                day = selectedDay,
                                onDayChange = { selectedDay = minOf(it, today()) },
                                onAdd = { nav.navigate("picker/$selectedDay") },
                                onOpenExercise = { id -> nav.navigate("track/$id/$selectedDay") },
                                onOpenCalendar = { goTab(Tab.CAL) },
                                onRoutines = { nav.navigate("routines/$selectedDay") },
                            ) }
                        }
                        composable(Tab.CAL.route) {
                            CalendarScreen(selectedDay = selectedDay, onPickDay = { selectedDay = minOf(it, today()); goTab(Tab.LOG) })
                        }
                        composable(Tab.STATS.route) { ProgressScreen() }
                        composable(Tab.BODY.route) { BodyScreen() }
                        composable(Tab.SYS.route) { SettingsScreen(onBackground = { nav.navigate("backdrop") }) }
                        composable("backdrop") { BackdropScreen(onBack = { nav.popBackStack() }) }
                        composable(
                            "picker/{day}",
                            arguments = listOf(navArgument("day") { type = NavType.LongType }),
                        ) { entry ->
                            val day = entry.arguments?.getLong("day") ?: today()
                            PickerScreen(
                                onBack = { nav.popBackStack() },
                                // Keep the picker under the exercise, so back returns to the list.
                                onPick = { id -> nav.navigate("track/$id/$day") },
                            )
                        }
                        composable(
                            "routines/{day}",
                            arguments = listOf(navArgument("day") { type = NavType.LongType }),
                        ) { entry ->
                            RoutinesScreen(
                                day = entry.arguments?.getLong("day") ?: today(),
                                onBack = { nav.popBackStack() },
                                // Only leave if this screen is still on top, so a double tap on START
                                // can't pop the Log underneath and leave a blank screen.
                                onStarted = { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack() },
                                onEdit = { id -> nav.navigate("routine/$id") },
                            )
                        }
                        composable(
                            "routine/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType }),
                        ) { entry ->
                            RoutineEditScreen(routineId = entry.arguments?.getLong("id") ?: -1L, onBack = { nav.popBackStack() })
                        }
                        composable(
                            "track/{exId}/{day}",
                            arguments = listOf(
                                navArgument("exId") { type = NavType.LongType },
                                navArgument("day") { type = NavType.LongType },
                            ),
                            enterTransition = { if (logAndTrack()) fadeIn(Motion.medium()) else enterAnim(this) },
                            popExitTransition = { if (logAndTrack()) fadeOut(Motion.medium()) else popExitAnim(this) },
                        ) { entry ->
                            CompositionLocalProvider(LocalScreenScope provides this) { TrackScreen(
                                exerciseId = entry.arguments?.getLong("exId") ?: -1L,
                                day = entry.arguments?.getLong("day") ?: today(),
                                onBack = { nav.popBackStack() },
                                // The next routine exercise replaces this one, so back still goes to the log.
                                onNext = { id ->
                                    val d = entry.arguments?.getLong("day") ?: today()
                                    nav.navigate("track/$id/$d") { popUpTo("track/{exId}/{day}") { inclusive = true } }
                                },
                            ) }
                        }
                    }
                    }
                    }
                }
                UndoBar(undo)
                RestTimerBar()
                AnimatedVisibility(
                    visible = showBottom,
                    enter = expandVertically(Motion.medium(), expandFrom = Alignment.Top) + fadeIn(Motion.medium()),
                    exit = shrinkVertically(Motion.short(), shrinkTowards = Alignment.Top) + fadeOut(Motion.short()),
                ) {
                    // The LOG tab always opens on today, so sets never land on a day you only browsed.
                    BottomBar(route) { if (it == Tab.LOG) selectedDay = today(); goTab(it) }
                }
            }
            PrBanner(Modifier.align(Alignment.TopCenter).safeDrawingPadding())
            if (showSplash) {
                val days by remember { app.repo.trainedDays }.collectAsState(emptyList())
                SplashScreen(days.size) { showSplash = false; com.rjxavier.jets8.ui.components.Wall.splashDone() }
            }
        }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The tab bar. One shared underline runs between tabs: its leading edge moves first and the
 * trailing edge follows a beat later, so it stretches towards the new tab and then catches up.
 */
@Composable
private fun BottomBar(route: String?, onSelect: (Tab) -> Unit) {
    // Remember the last tab, so the underline stays put while the bar slides away.
    var lastTab by remember { mutableStateOf(route) }
    val current = if (isTab(route)) route else lastTab
    SideEffect { lastTab = current }
    val index = Tab.entries.indexOfFirst { it.route == current }.coerceAtLeast(0)
    // Each label's left and right edge in the row, measured once laid out.
    val edges = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val labels = remember { arrayOfNulls<LayoutCoordinates>(Tab.entries.size) }
    val rowRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // Parent and children report placement in either order, so both sides re-measure.
    fun measure() {
        val parent = rowRef[0]?.takeIf { it.isAttached } ?: return
        labels.forEachIndexed { i, c ->
            if (c != null && c.isAttached) parent.localBoundingBoxOf(c, clipBounds = false).let { edges[i] = it.left to it.right }
        }
    }
    val left = remember { Animatable(Float.NaN) }
    val right = remember { Animatable(Float.NaN) }
    val target = edges[index]
    LaunchedEffect(index, target) {
        val (l, r) = target ?: return@LaunchedEffect
        if (left.value.isNaN()) { left.snapTo(l); right.snapTo(r); return@LaunchedEffect }
        val toRight = l > left.value
        coroutineScope {
            launch { if (!toRight) left.animateTo(l, Motion.glide()) else { delay(60); left.animateTo(l, Motion.glide()) } }
            launch { if (toRight) right.animateTo(r, Motion.glide()) else { delay(60); right.animateTo(r, Motion.glide()) } }
        }
    }
    // Same paper and texture as the header bands, so the bar reads as part of the page's frame.
    Column(Modifier.fillMaxWidth().headerTexture(fadeUp = true).background(BarPlate)) {
        InkLine()
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .onPlaced { rowRef[0] = it; measure() }
                .drawBehind {
                    val l = left.value
                    val r = right.value
                    if (l.isNaN() || r <= l) return@drawBehind
                    val h = 3.dp.toPx()
                    val s = 3.dp.toPx()
                    val p = Path().apply {
                        moveTo(l + s, size.height - h); lineTo(r, size.height - h)
                        lineTo(r - s, size.height); lineTo(l, size.height); close()
                    }
                    drawPath(p, Punk.Red)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEachIndexed { i, t ->
                val sel = current == t.route
                Box(
                    Modifier
                        .weight(1f)
                        .height(Ctl.Height + 18.dp)
                        .clickable(role = Role.Tab) { onSelect(t) }
                        .semantics { contentDescription = t.spoken; selected = sel },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .fillMaxHeight()
                            .onPlaced { c -> labels[i] = c; measure() }
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        // Unpicked labels: a deeper grey by day (Muted dipped under 4.5:1 on dark textures),
                        // Muted at night, where it already clears it.
                        val idle = if (Punk.isNight) Punk.Muted else Color(0xFF3F3949)
                        val ink by animateColorAsState(if (sel) (if (Punk.isNight) Punk.Yellow else Punk.Ink) else idle, Motion.short(), label = "tabInk")
                        // The picked tab's icon sits on a small yellow sticker that pops in.
                        val on by animateFloatAsState(if (sel) 1f else 0f, Motion.pop(), label = "tabSticker")
                        val edge = Punk.Ink
                        Box(
                            Modifier
                                .size(40.dp, 26.dp)
                                .drawBehind {
                                    if (on <= 0.01f) return@drawBehind
                                    scale(0.6f + 0.4f * on) {
                                        val a = on.coerceIn(0f, 1f)
                                        drawRect(Punk.Yellow.copy(alpha = a))
                                        drawRect(edge.copy(alpha = a), style = Stroke(1.5.dp.toPx()))
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) { InkIcon(t.glyph, if (on > 0.5f) Punk.Black else ink, 18.dp) }
                        Spacer(Modifier.height(3.dp))
                        Text(t.label, style = T.chip.copy(color = ink))
                    }
                }
            }
        }
    }
}

/**
 * Slim LED rest bar: dot-matrix countdown, ±15s and skip, with a thin yellow progress line. It
 * glides up with a crawling hazard edge, pulses red in the last ten seconds, and when the rest
 * runs out it shakes and shows GO before sliding away.
 */
@Composable
private fun RestTimerBar() {
    val remaining by RestTimer.remaining.collectAsState()
    val total by RestTimer.total.collectAsState()
    val ctx = LocalContext.current
    // Keep showing the last value while the bar slides away.
    var last by remember { mutableIntStateOf(0) }
    var go by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(remaining) {
        val now = remaining
        // A new rest can cut the shake short: put the bar back in place.
        if (now != null) { last = now; go = false; shake.snapTo(0f); return@LaunchedEffect }
        // Ran out on its own (not skipped): shake, say GO, then let the bar go.
        if (last <= 1 && last > 0) {
            go = true
            last = 0
            for (x in listOf(10f, -8f, 6f, -4f, 0f)) shake.animateTo(x, tween(55))
            delay(900)
            go = false
        }
    }
    val r = remaining ?: last
    val progress by animateFloatAsState((r.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f), Motion.medium(), label = "rest")
    val urgent = (remaining != null && r <= 10) || go
    val urgency by animateFloatAsState(if (urgent) 1f else 0f, Motion.short(), label = "urgent")
    AnimatedVisibility(
        visible = remaining != null || go,
        enter = slideInVertically(Motion.glide()) { it } + expandVertically(Motion.glide(), expandFrom = Alignment.Top) + fadeIn(Motion.quick()),
        exit = slideOutVertically(Motion.short()) { it } + shrinkVertically(Motion.short()) + fadeOut(Motion.short()),
    ) {
        // Only runs while the bar is up; both are read at draw time, so they don't recompose.
        val loop = rememberInfiniteTransition(label = "rest")
        val crawl by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(600, easing = LinearEasing)), label = "crawl")
        val pulse by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "pulse")
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(Punk.Black)
                    // Red heartbeat under the bar in the last ten seconds.
                    drawRect(Punk.Red.copy(alpha = urgency * (0.18f + 0.22f * pulse)))
                },
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).hazard(stripe = 5.dp, phase = { crawl }))
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 4.dp).graphicsLayer { translationX = shake.value * density },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("● REST", style = T.caps.copy(color = Punk.Red))
                Spacer(Modifier.width(12.dp))
                Text(
                    if (go) "GO" else fmtDuration(r),
                    style = T.ledTimer.copy(color = if (go) Punk.Led else if (r <= 5) Punk.LedRed else Punk.Led),
                    modifier = Modifier.semantics { contentDescription = if (go) "Rest over" else "Rest, ${r / 60} minutes ${r % 60} seconds left" },
                )
                Spacer(Modifier.weight(1f))
                TimerBtn("−15", "Fifteen seconds less") { RestTimer.add(ctx, -15) }
                Spacer(Modifier.width(6.dp))
                TimerBtn("+15", "Fifteen seconds more") { RestTimer.add(ctx, 15) }
                Spacer(Modifier.width(6.dp))
                TimerBtn("SKIP", "Skip rest", red = true) { go = false; last = 0; RestTimer.stop() }
            }
            Box(Modifier.fillMaxWidth(progress).height(3.dp).background(Punk.Led))
        }
    }
}

@Composable
private fun TimerBtn(text: String, spoken: String, red: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .height(Ctl.Small)
            .widthIn(min = 52.dp)
            .then(if (red) Modifier.background(Punk.Red) else Modifier.border(1.dp, Punk.Led.copy(alpha = 0.55f)))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.chip.copy(color = if (red) Punk.White else Punk.Led)) }
}

/**
 * A paper plate over the bottom bar's texture, edge to edge: every background and the wall tint
 * stay as a hint, and the tab labels keep 4.5:1 even on the darkest (day) or brightest (night) patch.
 */
private val BarPlate get() = Punk.Paper.copy(alpha = 0.85f)
