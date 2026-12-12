package com.rjxavier.jets8

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.rjxavier.jets8.ui.AppRoot
import com.rjxavier.jets8.ui.theme.Jets8Theme
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.ThemeMode
import com.rjxavier.jets8.ui.components.Backdrop
import com.rjxavier.jets8.ui.components.Wall

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as Jets8App
        // Launcher shortcut: open the exercise picker for today. Only on a fresh start, not on rotation.
        val addExercise = savedInstanceState == null && intent?.action == ACTION_ADD_EXERCISE
        // Paint the splash wall while the first frame is still coming up; the shortcut skips the splash.
        if (savedInstanceState == null && !addExercise) lifecycleScope.launch { Wall.splash() }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val theme by app.prefs.theme.collectAsState()
            val backdrop by app.prefs.backdrop.collectAsState()
            val hideInRecents by app.prefs.hideInRecents.collectAsState()
            // Blank thumbnail in recent apps, and no screenshots, while the setting is on.
            LaunchedEffect(hideInRecents) {
                if (hideInRecents) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            Backdrop.current = Backdrop.of(backdrop)
            Jets8Theme(ThemeMode.entries[theme.coerceIn(0, ThemeMode.entries.lastIndex)]) {
                // Status and navigation bar icons follow the page: dark icons by day, light at night.
                val night = Punk.isNight
                LaunchedEffect(night) {
                    val bars = if (night) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                }
                AppRoot(openPicker = addExercise)
            }
        }
    }

    companion object {
        const val ACTION_ADD_EXERCISE = "com.rjxavier.jets8.ADD_EXERCISE"
    }
}
