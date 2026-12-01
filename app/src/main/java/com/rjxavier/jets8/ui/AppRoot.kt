package com.rjxavier.jets8.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.delay

private enum class Tab(val route: String, val label: String, val spoken: String) {
    LOG("log", "LOG", "Log"),
    CAL("calendar", "CAL", "Calendar"),
    STATS("progress", "STATS", "Stats"),
    BODY("body", "BODY", "Body"),
    SYS("settings", "SYS", "System"),
}

private fun isTab(route: String?) = Tab.entries.any { it.route == route }

/**
 * Navigation feel: tabs fade through each other with a slight settle; pushed screens (picker,
 * exercise) slide in from the right and back out the same way.
 */
private typealias Enter = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition
private typealias Exit = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition

private val enterAnim: Enter = {
    if (isTab(targetState.destination.route) && isTab(initialState.destination.route))
        fadeIn(Motion.medium()) + scaleIn(Motion.medium(), initialScale = 0.985f)
    else slideInHorizontally(Motion.medium()) { it / 4 } + fadeIn(Motion.medium())
}
private val exitAnim: Exit = {
    if (isTab(targetState.destination.route) && isTab(initialState.destination.route)) fadeOut(Motion.quick())
    else slideOutHorizontally(Motion.medium()) { -it / 10 } + fadeOut(Motion.short())
}
private val popEnterAnim: Enter = { slideInHorizontally(Motion.medium()) { -it / 10 } + fadeIn(Motion.medium()) }
private val popExitAnim: Exit = { slideOutHorizontally(Motion.medium()) { it / 4 } + fadeOut(Motion.short()) }

@Composable
fun AppRoot(openPicker: Boolean = false) {
    val app = rememberApp()
    val imperial by app.prefs.imperial.collectAsState()
    val units = remember(imperial) { Units(imperial) }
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
        Box(Modifier.fillMaxSize().background(Punk.Screen)) {
            // The faint street print sits behind everything at a fixed size, so it doesn't shift
            // when the rest bar or bottom bar comes and goes; it pans to each tab's slice.
            StreetPrint(streetSlice(route), Modifier.safeDrawingPadding())
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    NavHost(
                        navController = nav,
                        startDestination = Tab.LOG.route,
                        enterTransition = enterAnim,
                        exitTransition = exitAnim,
                        popEnterTransition = popEnterAnim,
                        popExitTransition = popExitAnim,
                    ) {
                        composable(Tab.LOG.route) {
                            LogScreen(
                                day = selectedDay,
                                onDayChange = { selectedDay = minOf(it, today()) },
                                onAdd = { nav.navigate("picker/$selectedDay") },
                                onOpenExercise = { id -> nav.navigate("track/$id/$selectedDay") },
                                onOpenCalendar = { goTab(Tab.CAL) },
                            )
                        }
                        composable(Tab.CAL.route) {
                            CalendarScreen(selectedDay = selectedDay, onPick = { selectedDay = minOf(it, today()); goTab(Tab.LOG) })
                        }
                        composable(Tab.STATS.route) { ProgressScreen() }
                        composable(Tab.BODY.route) { BodyScreen() }
                        composable(Tab.SYS.route) { SettingsScreen() }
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
                            "track/{exId}/{day}",
                            arguments = listOf(
                                navArgument("exId") { type = NavType.LongType },
                                navArgument("day") { type = NavType.LongType },
                            ),
                        ) { entry ->
                            TrackScreen(
                                exerciseId = entry.arguments?.getLong("exId") ?: -1L,
                                day = entry.arguments?.getLong("day") ?: today(),
                                onBack = { nav.popBackStack() },
                            )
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
                    BottomBar(route) { goTab(it) }
                }
            }
            if (showSplash) SplashScreen { showSplash = false }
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

@Composable
private fun BottomBar(route: String?, onSelect: (Tab) -> Unit) {
    // Remember the last tab, so the underline stays put while the bar slides away.
    var lastTab by remember { mutableStateOf(route) }
    val current = if (isTab(route)) route else lastTab
    SideEffect { lastTab = current }
    Column(Modifier.fillMaxWidth().background(Punk.Screen)) {
        InkLine()
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t ->
                val sel = current == t.route
                Box(
                    Modifier
                        .weight(1f)
                        .height(Ctl.Height + 8.dp)
                        .clickable(role = Role.Tab) { onSelect(t) }
                        .semantics { contentDescription = t.spoken; selected = sel },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.fillMaxHeight().slantUnderline(underlineProgress(sel)).padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(t.label, style = T.chip.copy(color = if (sel) Punk.Ink else Punk.Faint)) }
                }
            }
        }
    }
}

/** Slim LED rest bar: dot-matrix countdown, ±15s and skip, with a thin yellow progress line. */
@Composable
private fun RestTimerBar() {
    val remaining by RestTimer.remaining.collectAsState()
    val total by RestTimer.total.collectAsState()
    val ctx = LocalContext.current
    // Keep showing the last value while the bar slides away.
    var last by remember { mutableIntStateOf(0) }
    LaunchedEffect(remaining) { remaining?.let { last = it } }
    val r = remaining ?: last
    val progress by animateFloatAsState((r.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f), Motion.medium(), label = "rest")
    AnimatedVisibility(
        visible = remaining != null,
        enter = expandVertically(Motion.medium()) + fadeIn(Motion.medium()),
        exit = shrinkVertically(Motion.short()) + fadeOut(Motion.short()),
    ) {
        Column(Modifier.fillMaxWidth().background(Punk.Black)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("● REST", style = T.caps.copy(color = Punk.Red))
                Spacer(Modifier.width(12.dp))
                Text(
                    fmtDuration(r),
                    style = T.ledTimer.copy(color = if (r <= 5) Punk.LedRed else Punk.Led),
                    modifier = Modifier.semantics { contentDescription = "Rest, ${r / 60} minutes ${r % 60} seconds left" },
                )
                Spacer(Modifier.weight(1f))
                TimerBtn("−15", "Fifteen seconds less") { RestTimer.add(ctx, -15) }
                Spacer(Modifier.width(6.dp))
                TimerBtn("+15", "Fifteen seconds more") { RestTimer.add(ctx, 15) }
                Spacer(Modifier.width(6.dp))
                TimerBtn("SKIP", "Skip rest", red = true) { RestTimer.stop() }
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
