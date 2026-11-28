package com.rjxavier.repcore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.rjxavier.repcore.domain.Units
import com.rjxavier.repcore.domain.fmtDuration
import com.rjxavier.repcore.domain.today
import com.rjxavier.repcore.timer.RestTimer
import com.rjxavier.repcore.ui.components.HLine
import com.rjxavier.repcore.ui.components.gridBackground
import com.rjxavier.repcore.ui.components.scanlines
import com.rjxavier.repcore.ui.screens.*
import com.rjxavier.repcore.ui.theme.SmallCut
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import androidx.compose.foundation.border

private enum class Tab(val route: String, val label: String, val code: String) {
    LOG("log", "LOG", "01"),
    CAL("calendar", "CAL", "02"),
    STATS("progress", "STATS", "03"),
    BODY("body", "BODY", "04"),
    SYS("settings", "SYS", "05"),
}

@Composable
fun AppRoot() {
    val app = rememberApp()
    val imperial by app.prefs.imperial.collectAsState()
    val units = remember(imperial) { Units(imperial) }
    val nav = rememberNavController()
    var selectedDay by rememberSaveable { mutableLongStateOf(today()) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBottom = Tab.entries.any { it.route == route }

    fun goTab(t: Tab) = nav.navigateTab(t.route)

    CompositionLocalProvider(LocalUnits provides units) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Y2K.Black)
                .gridBackground()
                .scanlines(),
        ) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    NavHost(navController = nav, startDestination = Tab.LOG.route) {
                        composable(Tab.LOG.route) {
                            LogScreen(
                                day = selectedDay,
                                onDayChange = { selectedDay = it },
                                onAdd = { nav.navigate("picker/$selectedDay") },
                                onOpenExercise = { id -> nav.navigate("track/$id/$selectedDay") },
                                onOpenCalendar = { goTab(Tab.CAL) },
                            )
                        }
                        composable(Tab.CAL.route) {
                            CalendarScreen(selectedDay = selectedDay, onPick = { selectedDay = it; goTab(Tab.LOG) })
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
    Column(Modifier.fillMaxWidth().background(Y2K.Panel)) {
        HLine(Y2K.LineHi)
        Row(Modifier.fillMaxWidth().height(58.dp)) {
            Tab.entries.forEach { t ->
                val sel = route == t.route
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSelect(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.width(26.dp).height(2.dp).background(if (sel) Y2K.Yellow else Color.Transparent))
                    Spacer(Modifier.height(6.dp))
                    Text(t.code, style = T.tiny.copy(color = if (sel) Y2K.Yellow else Y2K.Faint))
                    Text(t.label, style = T.label.copy(color = if (sel) Y2K.White else Y2K.Dim))
                }
            }
        }
    }
}

@Composable
private fun RestTimerBar() {
    val remaining by RestTimer.remaining.collectAsState()
    val total by RestTimer.total.collectAsState()
    val ctx = LocalContext.current
    val r = remaining ?: return
    val urgent = r <= 5
    Column(Modifier.fillMaxWidth().background(Y2K.Panel2)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(Y2K.Black)) {
            Box(
                Modifier
                    .fillMaxWidth((r.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(if (urgent) Y2K.Red else Y2K.Yellow),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("◢ REST", style = T.label.copy(color = Y2K.Yellow))
            Spacer(Modifier.width(12.dp))
            Text(fmtDuration(r), style = T.num.copy(color = if (urgent) Y2K.Red else Y2K.White))
            Spacer(Modifier.weight(1f))
            MiniBtn("−15") { RestTimer.add(ctx, -15) }
            Spacer(Modifier.width(6.dp))
            MiniBtn("+15") { RestTimer.add(ctx, 15) }
            Spacer(Modifier.width(6.dp))
            MiniBtn("SKIP") { RestTimer.stop() }
        }
    }
}

@Composable
private fun MiniBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier.border(1.dp, Y2K.LineHi, SmallCut).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(text, style = T.label.copy(color = Y2K.White, fontSize = 10.sp)) }
}
