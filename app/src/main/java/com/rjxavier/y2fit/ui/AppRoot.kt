package com.rjxavier.y2fit.ui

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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rjxavier.y2fit.domain.Units
import com.rjxavier.y2fit.domain.fmtDuration
import com.rjxavier.y2fit.domain.today
import com.rjxavier.y2fit.timer.RestTimer
import com.rjxavier.y2fit.ui.components.InkLine
import com.rjxavier.y2fit.ui.components.SlantTab
import com.rjxavier.y2fit.ui.components.SplashScreen
import com.rjxavier.y2fit.ui.components.halftone
import com.rjxavier.y2fit.ui.components.hazard
import com.rjxavier.y2fit.ui.screens.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T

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
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBottom = Tab.entries.any { it.route == route }

    fun goTab(t: Tab) = nav.navigateTab(t.route)

    CompositionLocalProvider(LocalUnits provides units) {
        Box(Modifier.fillMaxSize().halftone()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    NavHost(navController = nav, startDestination = Tab.LOG.route) {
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
    Column(Modifier.fillMaxWidth().background(Punk.Paper)) {
        InkLine()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { t ->
                val sel = route == t.route
                if (sel) {
                    SlantTab(t.label, true, { onSelect(t) })
                } else {
                    Text(
                        t.label, style = T.chip.copy(fontSize = 12.sp),
                        modifier = Modifier.clickable { onSelect(t) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** LED rest board: dot-matrix countdown, ±15s and skip, and a hazard-tape progress bar. */
@Composable
private fun RestTimerBar() {
    val remaining by RestTimer.remaining.collectAsState()
    val total by RestTimer.total.collectAsState()
    val ctx = LocalContext.current
    val r = remaining ?: return
    val urgent = r <= 5
    Column(Modifier.fillMaxWidth().background(Punk.Ink).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("● REST", style = T.tiny.copy(color = Punk.Red, fontSize = 12.sp))
            Spacer(Modifier.width(12.dp))
            Text(fmtDuration(r), style = T.led.copy(fontSize = 30.sp, letterSpacing = 3.sp, color = if (urgent) Punk.LedRed else Punk.Led))
            Spacer(Modifier.weight(1f))
            TimerBtn("−15") { RestTimer.add(ctx, -15) }
            Spacer(Modifier.width(6.dp))
            TimerBtn("+15") { RestTimer.add(ctx, 15) }
            Spacer(Modifier.width(6.dp))
            TimerBtn("SKIP", red = true) { RestTimer.stop() }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).border(1.5.dp, Punk.Led)) {
            Box(
                Modifier
                    .fillMaxWidth((r.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .hazard(stripe = 5.dp),
            )
        }
    }
}

@Composable
private fun TimerBtn(text: String, red: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .then(if (red) Modifier.background(Punk.Red) else Modifier.border(1.5.dp, Punk.Led))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) { Text(text, style = T.chip.copy(color = if (red) Punk.White else Punk.Led)) }
}
