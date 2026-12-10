package com.rjxavier.jets8.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/*
 * Small motion pieces shared by the screens: rolling digits, count-up numbers, the yellow flash
 * and drop of a new row. All of them run on Compose animations, so they follow the system's
 * "Remove animations" setting (the animator scale) and land straight on their end state there.
 */

/**
 * Text whose characters roll like an LED counter when they change: [up] rolls new characters in
 * from below (a value going up), otherwise from above.
 */
@Composable
fun RollingText(text: String, style: TextStyle, modifier: Modifier = Modifier, up: Boolean = true) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { i, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    val dir = if (up) 1 else -1
                    (slideInVertically(Motion.slap()) { it * dir } + fadeIn(Motion.quick()))
                        .togetherWith(slideOutVertically(Motion.short()) { -it * dir } + fadeOut(Motion.quick()))
                        .using(SizeTransform(clip = true))
                },
                label = "roll$i",
            ) { c -> Text(c.toString(), style = style, maxLines = 1) }
        }
    }
}

private val NUMBER = Regex("""^(\D*?)(\d[\d,]*(?:\.\d+)?)(.*)$""")

/**
 * A number that counts up from zero the first time it shows, over [Motion.COUNT_UP] ms, then
 * shows later values straight away. Works on formatted text such as "12.4k" or "3,250":
 * the first number in it counts, the rest stays as it is.
 */
@Composable
fun countUp(value: String, delayMs: Int = 0): String {
    val m = remember(value) { NUMBER.find(value) } ?: return value
    val (prefix, num, suffix) = m.destructured
    val target = num.replace(",", "").toDoubleOrNull() ?: return value
    val decimals = num.substringAfter('.', "").length
    val grouped = ',' in num
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        progress.animateTo(1f, tween(Motion.COUNT_UP, easing = Motion.Ease))
    }
    if (progress.value >= 1f) return value
    val shown = target * progress.value
    val body = if (grouped) String.format(Locale.US, "%,.${decimals}f", shown) else String.format(Locale.US, "%.${decimals}f", shown)
    return prefix + body + suffix
}

/**
 * Tells which of [ids] arrived after the list first loaded ([ready]), so only rows added while the
 * screen is open play their entrance; rows already there on arrival don't.
 */
@Composable
fun rememberArrivals(ids: Collection<Long>, ready: Boolean): Set<Long> {
    val seen = remember { Baseline() }
    if (seen.ids == null && ready) seen.ids = ids.toHashSet()
    val base = seen.ids ?: return emptySet()
    return ids.filterTo(HashSet()) { it !in base }
}

private class Baseline { var ids: Set<Long>? = null }

/**
 * A new row's entrance: it drops in from above with a small overshoot and a yellow flash that
 * fades behind it. Plays once, when the row first appears with [fresh] set.
 */
fun Modifier.arrival(fresh: Boolean): Modifier = if (!fresh) this else composed {
    val drop = with(LocalDensity.current) { 14.dp.toPx() }
    val y = remember { Animatable(-drop) }
    val flash = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { y.animateTo(0f, Motion.slap()) }
        flash.animateTo(0f, tween(900, delayMillis = 150))
    }
    val yellow = Punk.Yellow
    val strength = if (Punk.isNight) 0.35f else 0.75f
    graphicsLayer { translationY = y.value }
        .drawBehind { drawRect(yellow.copy(alpha = strength * flash.value)) }
}

/** A one-shot "pop" for when something important changes: scales past 1 and settles back. */
fun Modifier.popOn(key: Any?, amount: Float = 0.04f): Modifier = composed {
    val s = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) { first = false; return@LaunchedEffect }
        s.snapTo(1f + amount)
        s.animateTo(1f, Motion.pop())
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** A card flipping down into place from its top edge, [delayMs] after it first shows. */
fun Modifier.flipIn(delayMs: Int = 0): Modifier = composed {
    val angle = remember { Animatable(-90f) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); angle.animateTo(0f, Motion.slap()) }
    graphicsLayer {
        rotationX = angle.value
        transformOrigin = TransformOrigin(0.5f, 0f)
        cameraDistance = 12f * density
    }
}

