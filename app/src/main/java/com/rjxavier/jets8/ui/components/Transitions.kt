package com.rjxavier.jets8.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk

/** The shared-element layout around the screens, and the current screen's own enter/exit scope. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalScreenScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
private val CardBounds = BoundsTransform { _: Rect, _: Rect -> spring(0.9f, 380f) }

/** The key that ties an exercise's card on the Log to its Track screen. */
fun exerciseCardKey(exerciseId: Long) = "exercise-card-$exerciseId"

/**
 * Container transform: an element marked with the same [key] on two screens grows from one to
 * the other when you navigate, instead of the new screen sliding over. Going back (including
 * dragging the back gesture) shrinks it into place again. Does nothing outside a transition.
 *
 * [solid] paints a screen-coloured container while the bounds move, so the growing card reads
 * as one surface; it clears once the screen has arrived, so the street print shows again.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedContainer(key: Any, solid: Boolean = false): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    val fill = if (solid) {
        val a by screen.transition.animateFloat(
            // Solid while the bounds move, then cleared so the street print shows through.
            { tween(Motion.SHORT, delayMillis = if (targetState == EnterExitState.Visible) Motion.MEDIUM else 0, easing = Motion.Ease) },
            label = "container",
        ) { if (it == EnterExitState.Visible) 0f else 1f }
        val c = Punk.Screen
        Modifier.drawBehind { if (a > 0f) drawRect(c.copy(alpha = a)) }
    } else Modifier
    return with(shared) {
        this@sharedContainer.sharedBounds(
            rememberSharedContentState(key),
            screen,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.quick()),
            boundsTransform = CardBounds,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        ).clipToBounds().then(fill)
    }
}
