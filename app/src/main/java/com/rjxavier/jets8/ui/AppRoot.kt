package com.rjxavier.jets8.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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
import com.rjxavier.jets8.ui.components.Ctl
import com.rjxavier.jets8.ui.components.InkLine
import com.rjxavier.jets8.ui.components.SplashScreen
import com.rjxavier.jets8.ui.components.StreetPrint
import com.rjxavier.jets8.ui.components.slantUnderline
import com.rjxavier.jets8.ui.components.streetSlice
import com.rjxavier.jets8.ui.components.underlineProgress
import com.rjxavier.jets8.ui.screens.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T

private enum class Tab(val route: String, val label: String) {
    LOG("log", "LOG"),
    CAL("calendar", "CAL"),
    STATS("progress", "STATS"),
    BODY("body", "BODY"),
    SYS("settings", "SYS"),
}

@Composable
fun AppRoot() {
    val app = rememberApp()
    val imperial by app.prefs.imperial.collectAsState()
    val units = remember(imperial) { Units(imperial) }
    val nav = rememberNavController()
    var selectedDay by rememberSaveable { mutableLongStateOf(today()) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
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
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBottom = Tab.entries.any { it.route == route }

    fun goTab(t: Tab) = nav.navigateTab(t.route)

    CompositionLocalProvider(LocalUnits provides units) {
        Box(Modifier.fillMaxSize().background(Punk.Screen)) {
            // The faint street print sits behind everything at a fixed size, so it doesn't shift
            // when the rest bar or bottom bar comes and goes; it pans to each tab's slice.
            StreetPrint(streetSlice(route), Modifier.safeDrawingPadding())
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    // Quick fades between screens; pushed screens also nudge in from the side.
                    NavHost(
                        navController = nav,
                        startDestination = Tab.LOG.route,
                        enterTransition = { fadeIn(tween(160)) + slideInHorizontally(tween(200)) { it / 12 } },
                        exitTransition = { fadeOut(tween(120)) },
                        popEnterTransition = { fadeIn(tween(160)) },
                        popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(180)) { it / 12 } },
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
                                onPick = { id ->
                                    nav.popBackStack()
                                    nav.navigate("track/$id/$day")
                                },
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
                RestTimerBar()
                if (showBottom) BottomBar(route) { goTab(it) }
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
    Column(Modifier.fillMaxWidth().background(Punk.Screen)) {
        InkLine()
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t ->
                val sel = route == t.route
                Box(Modifier.weight(1f).height(Ctl.Height + 8.dp).clickable { onSelect(t) }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxHeight().slantUnderline(underlineProgress(sel)).padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(t.label, style = T.chip.copy(fontSize = 12.sp, color = if (sel) Punk.Ink else Punk.Faint)) }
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
    val progress by animateFloatAsState((r.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f), tween(250), label = "rest")
    AnimatedVisibility(
        visible = remaining != null,
        enter = expandVertically(tween(180)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(160)) + fadeOut(tween(160)),
    ) {
        Column(Modifier.fillMaxWidth().background(Punk.Ink)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("● REST", style = T.caps.copy(color = Punk.Red))
                Spacer(Modifier.width(12.dp))
                Text(fmtDuration(r), style = T.led.copy(fontSize = 26.sp, letterSpacing = 3.sp, color = if (r <= 5) Punk.LedRed else Punk.Led))
                Spacer(Modifier.weight(1f))
                TimerBtn("−15") { RestTimer.add(ctx, -15) }
                Spacer(Modifier.width(6.dp))
                TimerBtn("+15") { RestTimer.add(ctx, 15) }
                Spacer(Modifier.width(6.dp))
                TimerBtn("SKIP", red = true) { RestTimer.stop() }
            }
            Box(Modifier.fillMaxWidth(progress).height(3.dp).background(Punk.Led))
        }
    }
}

@Composable
private fun TimerBtn(text: String, red: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .height(30.dp)
            .widthIn(min = 52.dp)
            .then(if (red) Modifier.background(Punk.Red) else Modifier.border(1.dp, Punk.Led.copy(alpha = 0.55f)))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.chip.copy(color = if (red) Punk.White else Punk.Led)) }
}
