package com.rjxavier.jets8.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.delay

// ───────────────────────── haptics

/** Small, permission-free taps through the view's haptic feedback. */
class Haptics(private val view: View) {
    /** Stepper clicks and other light touches. */
    fun tick() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    /** A set saved or a change confirmed. */
    fun confirm() {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
        )
    }

    /** Something big: a new all-time best, or a delete. */
    fun heavy() { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

// ───────────────────────── undo

/** One "X DELETED · UNDO" message. [id] makes repeated messages with the same text restart the timer. */
class UndoMessage(val text: String, val onUndo: () -> Unit, val id: Long = System.nanoTime())

/** App-wide holder for the undo bar; screens call [show] after deleting something. */
class UndoState {
    var current by mutableStateOf<UndoMessage?>(null)
        private set

    fun show(text: String, onUndo: () -> Unit) { current = UndoMessage(text, onUndo) }
    fun dismiss(msg: UndoMessage) { if (current === msg) current = null }
}

val LocalUndo = staticCompositionLocalOf { UndoState() }

/**
 * Black bar that slides up from the bottom for a few seconds after a delete, with an UNDO
 * action. Deleting is instant; this is the safety net instead of an "are you sure?" dialog.
 */
@Composable
fun UndoBar(state: UndoState) {
    val haptics = rememberHaptics()
    val msg = state.current
    // Keep showing the last message while the bar slides away.
    var last by remember { mutableStateOf<UndoMessage?>(null) }
    LaunchedEffect(msg) {
        if (msg != null) {
            last = msg
            delay(4_500)
            state.dismiss(msg)
        }
    }
    AnimatedVisibility(
        visible = msg != null,
        enter = slideInVertically(Motion.medium()) { it } + fadeIn(Motion.medium()),
        exit = slideOutVertically(Motion.short()) { it } + fadeOut(Motion.short()),
    ) {
        val shown = msg ?: last ?: return@AnimatedVisibility
        Column(Modifier.fillMaxWidth().background(Punk.Black)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(shown.text.uppercase(), style = T.caps.copy(color = Punk.White), modifier = Modifier.weight(1f))
                TextAction("UNDO", {
                    haptics.confirm()
                    shown.onUndo()
                    state.dismiss(shown)
                }, style = T.chip, color = Punk.Yellow)
            }
        }
    }
}
