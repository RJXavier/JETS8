package com.rjxavier.jets8

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.rjxavier.jets8.ui.AppRoot
import com.rjxavier.jets8.ui.theme.Jets8Theme
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.ThemeMode
import com.rjxavier.jets8.ui.components.Backdrop

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as Jets8App
        // Launcher shortcut: open the exercise picker for today. Only on a fresh start, not on rotation.
        val addExercise = savedInstanceState == null && intent?.action == ACTION_ADD_EXERCISE
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val theme by app.prefs.theme.collectAsState()
            val backdrop by app.prefs.backdrop.collectAsState()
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
