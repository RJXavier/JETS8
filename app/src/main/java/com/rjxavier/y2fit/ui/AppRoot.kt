package com.rjxavier.y2fit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.rjxavier.y2fit.domain.Units
import com.rjxavier.y2fit.domain.fmtDuration
import com.rjxavier.y2fit.domain.today
import com.rjxavier.y2fit.timer.RestTimer
import com.rjxavier.y2fit.ui.components.HLine
import com.rjxavier.y2fit.ui.components.FloatingBubbles
import com.rjxavier.y2fit.ui.components.Orb
import com.rjxavier.y2fit.ui.components.SplashScreen
import com.rjxavier.y2fit.ui.components.glossHighlight
import com.rjxavier.y2fit.ui.components.holoBackground
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.rjxavier.y2fit.ui.theme.PillShape
import com.rjxavier.y2fit.ui.screens.*
import com.rjxavier.y2fit.ui.theme.ControlShape
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K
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
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBottom = Tab.entries.any { it.route == route }

    fun goTab(t: Tab) = nav.navigateTab(t.route)

    CompositionLocalProvider(LocalUnits provides units) {
        Box(
            Modifier
                .fillMaxSize()
                .holoBackground(),
        ) {
            FloatingBubbles()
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
    Column(Modifier.fillMaxWidth().background(Y2K.BarBrush)) {
        HLine(Color.White)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Tab.entries.forEach { t ->
                val sel = route == t.route
                Box(
                    Modifier
                        .weight(1f)
                        .clip(PillShape)
                        .then(
                            if (sel) Modifier.background(Y2K.gloss(Y2K.Aqua)).border(1.dp, Color(0xFF0B4FB8), PillShape).glossHighlight(0.5f)
                            else Modifier,
                        )
                        .clickable { onSelect(t) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        t.label,
                        style = if (sel) T.button.copy(fontSize = 11.sp) else T.title.copy(fontSize = 11.sp, color = Y2K.Muted),
                    )
                }
            }
        }
    }
}

/** Dark "LCD" capsule with glowing digits and a holographic progress bar. */
@Composable
private fun RestTimerBar() {
    val remaining by RestTimer.remaining.collectAsState()
    val total by RestTimer.total.collectAsState()
    val ctx = LocalContext.current
    val r = remaining ?: return
    val urgent = r <= 5
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(10.dp, PillShape, ambientColor = Y2K.Violet, spotColor = Y2K.Violet)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1A2A6C), Color(0xFF3A1C71), Y2K.Night)))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Orb(if (urgent) Y2K.PinkGlow else Y2K.Cyan, 14.dp)
            Spacer(Modifier.width(8.dp))
            Text("REST", style = T.title.copy(color = Y2K.Cyan, fontSize = 11.sp))
            Spacer(Modifier.width(10.dp))
            Text(
                fmtDuration(r),
                style = T.num.copy(
                    fontSize = 24.sp,
                    color = if (urgent) Y2K.PinkGlow else Color(0xFFC6F7FF),
                    shadow = Shadow(if (urgent) Y2K.PinkGlow else Y2K.Cyan, Offset.Zero, 12f),
                ),
            )
            Spacer(Modifier.weight(1f))
            MiniBtn("−15") { RestTimer.add(ctx, -15) }
            Spacer(Modifier.width(6.dp))
            MiniBtn("+15") { RestTimer.add(ctx, 15) }
            Spacer(Modifier.width(6.dp))
            MiniBtn("SKIP", pink = true) { RestTimer.stop() }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(PillShape).background(Color.White.copy(alpha = 0.15f))) {
            Box(
                Modifier
                    .fillMaxWidth((r.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(PillShape)
                    .background(Y2K.HoloBrush),
            )
        }
    }
}

@Composable
private fun MiniBtn(text: String, pink: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(PillShape)
            .background(if (pink) Y2K.gloss(Y2K.Pink) else Y2K.gloss(Color(0xFF4A5AA8)))
            .border(1.dp, Color.White.copy(alpha = 0.35f), PillShape)
            .glossHighlight(0.35f)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(text, style = T.button.copy(fontSize = 10.sp)) }
}
