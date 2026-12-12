package com.rjxavier.jets8.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

// ───────────────────────── new all-time best

/** Fires the PR moment: the banner drops in from the top, and screens watching [count] pop. */
object PrMoment {
    var count by mutableIntStateOf(0)
        private set
    var text by mutableStateOf("")
        private set

    fun fire(message: String) { text = message; count++ }
}

/**
 * The PR banner: a yellow sticker that drops from the top with a bounce, stamps a star and
 * throws a ring of small stickers, then lifts away after a couple of seconds.
 */
@Composable
fun PrBanner(modifier: Modifier = Modifier) {
    val count = PrMoment.count
    var shownFor by remember { mutableIntStateOf(count) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(count) {
        if (count == shownFor) return@LaunchedEffect
        shownFor = count
        visible = true
        delay(2_400)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(Motion.pop()) { -it * 2 } + fadeIn(Motion.quick()),
        exit = slideOutVertically(Motion.short()) { -it * 2 } + fadeOut(Motion.short()),
    ) {
        val burst = remember { Animatable(0f) }
        val stamp = remember { Animatable(2.2f) }
        LaunchedEffect(Unit) {
            launch { stamp.animateTo(1f, Motion.pop()) }
            burst.animateTo(1f, tween(700, delayMillis = 120, easing = Motion.Ease))
        }
        Box(Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.Center) {
            // The ring of small stickers flying out from behind the banner.
            val colors = listOf(Punk.Red, Punk.Blue, Punk.Pink, Punk.Green, Punk.Red, Punk.Orange, Punk.Blue, Punk.Pink)
            colors.forEachIndexed { i, c ->
                val a = (i / colors.size.toFloat()) * 2f * PI.toFloat() + 0.3f
                Box(
                    Modifier
                        .graphicsLayer {
                            val d = burst.value * 90.dp.toPx()
                            translationX = cos(a) * d * 1.6f
                            translationY = sin(a) * d * 0.7f
                            rotationZ = burst.value * (if (i % 2 == 0) 90f else -90f)
                            alpha = 1f - burst.value
                        }
                        .size(8.dp)
                        .background(c)
                        .border(1.dp, Punk.Ink)
                        .clearAndSetSemantics { },
                )
            }
            Row(
                Modifier.inked(fill = Punk.Yellow).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.graphicsLayer { scaleX = stamp.value; scaleY = stamp.value; rotationZ = (stamp.value - 1f) * -20f }) { Star(18) }
                Text("  ${PrMoment.text}", style = T.button.copy(color = Punk.Black))
            }
        }
    }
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
        Column(Modifier.fillMaxWidth().background(Punk.LedBg)) {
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

/** Says [text] through TalkBack each time it changes, without drawing anything. */
@Composable
fun LiveAnnouncement(text: String) {
    Box(Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = text })
}
