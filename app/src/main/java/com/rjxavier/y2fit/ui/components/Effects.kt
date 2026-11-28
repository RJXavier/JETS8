@file:OptIn(ExperimentalTextApi::class)

package com.rjxavier.y2fit.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

// ───────────────────────── drawing helpers

/** A polished chrome sphere with an iridescent rim and a specular highlight. */
fun DrawScope.drawChromeBubble(center: Offset, radius: Float, alpha: Float = 1f) {
    drawCircle(
        Brush.radialGradient(
            0f to Color.White,
            0.35f to Color(0xFFE6ECF5),
            0.7f to Color(0xFFA9B6C8),
            0.9f to Color(0xFF6E7F99),
            1f to Color(0xFFC9D6E8),
            center = Offset(center.x - radius * 0.35f, center.y - radius * 0.4f),
            radius = radius * 1.45f,
        ),
        radius, center, alpha = alpha,
    )
    drawCircle(
        Brush.sweepGradient(Y2K.Holo + Y2K.Holo.first(), center),
        radius - 1.5f, center, alpha = alpha * 0.55f, style = Stroke(width = radius * 0.06f),
    )
    drawOval(
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0f)),
            startY = center.y - radius * 0.85f, endY = center.y - radius * 0.15f,
        ),
        topLeft = Offset(center.x - radius * 0.62f, center.y - radius * 0.85f),
        size = Size(radius * 0.9f, radius * 0.6f),
        alpha = alpha,
    )
}

/** A clear soap-style glass bubble (used for the rising bubbles on the splash). */
private fun DrawScope.drawGlassBubble(center: Offset, radius: Float) {
    drawCircle(Y2K.Cyan.copy(alpha = 0.12f), radius, center)
    drawCircle(Brush.sweepGradient(Y2K.Holo + Y2K.Holo.first(), center), radius, center, alpha = 0.6f, style = Stroke(1.5f))
    drawCircle(Color.White.copy(alpha = 0.85f), radius * 0.22f, Offset(center.x - radius * 0.4f, center.y - radius * 0.4f))
}

/** The big glossy aqua orb on the splash screen. */
private fun DrawScope.drawAquaOrb() {
    val r = size.minDimension / 2
    val c = Offset(size.width / 2, size.height / 2)
    drawCircle(Brush.radialGradient(listOf(Y2K.Cyan.copy(alpha = 0.45f), Color.Transparent), c, r * 1.45f), r * 1.45f, c)
    drawCircle(
        Brush.radialGradient(
            0f to Color.White,
            0.25f to Color(0xFFA6F0FF),
            0.55f to Y2K.Aqua,
            0.85f to Y2K.Blue,
            1f to Color(0xFF012A7A),
            center = Offset(c.x - r * 0.3f, c.y - r * 0.35f),
            radius = r * 1.3f,
        ),
        r, c,
    )
    drawCircle(Brush.sweepGradient(Y2K.Holo + Y2K.Holo.first(), c), r - 2f, c, alpha = 0.75f, style = Stroke(r * 0.05f))
    drawOval(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0f)), startY = c.y - r * 0.9f, endY = c.y - r * 0.1f),
        topLeft = Offset(c.x - r * 0.6f, c.y - r * 0.88f),
        size = Size(r * 1.05f, r * 0.62f),
    )
    drawCircle(Color.White.copy(alpha = 0.7f), r * 0.07f, Offset(c.x + r * 0.45f, c.y + r * 0.5f))
}

// ───────────────────────── background bubbles

/**
 * Minimal ambient animation: three chrome bubbles drifting slowly in figure-eights.
 * The animated value is only read inside the draw phase, so this redraws without recomposing.
 */
@Composable
fun FloatingBubbles(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "bubbles")
    val t = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(26_000, easing = LinearEasing)), label = "t")
    Canvas(modifier.fillMaxSize()) {
        val a = (t.value * 2 * PI).toFloat()
        val m = size.minDimension
        fun bubble(bx: Float, by: Float, r: Float, ax: Float, ay: Float, phase: Float, alpha: Float) {
            val c = Offset(
                size.width * bx + sin(a + phase) * size.width * ax,
                size.height * by + sin(2 * a + phase) * size.height * ay,
            )
            drawChromeBubble(c, m * r, alpha)
        }
        bubble(0.86f, 0.2f, 0.2f, 0.05f, 0.03f, 0f, 0.5f)
        bubble(0.1f, 0.6f, 0.11f, 0.04f, 0.04f, 2.1f, 0.45f)
        bubble(0.7f, 0.86f, 0.06f, 0.06f, 0.02f, 4.2f, 0.5f)
    }
}

// ───────────────────────── splash

private data class Riser(val x: Float, val size: Float, val speed: Float, val seed: Float)

private val Risers = listOf(
    Riser(0.08f, 10f, 1.0f, 0.1f), Riser(0.2f, 6f, 1.4f, 0.55f), Riser(0.33f, 14f, 0.8f, 0.3f),
    Riser(0.5f, 8f, 1.2f, 0.8f), Riser(0.64f, 12f, 0.9f, 0.05f), Riser(0.77f, 7f, 1.5f, 0.42f),
    Riser(0.9f, 11f, 1.1f, 0.68f), Riser(0.42f, 5f, 1.7f, 0.92f),
)

/**
 * Animated Frutiger-Aero splash: the aqua orb bounces in on a spring, "Y2Fit" fades in
 * and a chrome shine sweeps across it while glass bubbles rise, then the screen fades away.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val orbScale = remember { Animatable(0.2f) }
    val textAlpha = remember { Animatable(0f) }
    val shine = remember { Animatable(-1f) }
    val exit = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch { orbScale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 140f)) }
        delay(350)
        launch { textAlpha.animateTo(1f, tween(600)) }
        delay(250)
        shine.animateTo(2f, tween(1000, easing = FastOutSlowInEasing))
        delay(300)
        exit.animateTo(0f, tween(450))
        onFinished()
    }

    val inf = rememberInfiniteTransition(label = "splash")
    val bob = inf.animateFloat(-6f, 6f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val rise = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "rise")

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exit.value }
            .holoBackground()
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            Risers.forEach { b ->
                val r = b.size.dp.toPx()
                val p = (rise.value * b.speed + b.seed) % 1f
                val y = size.height + r - p * (size.height + r * 2)
                val x = size.width * b.x + sin(p * 6f + b.seed * 10f) * 12.dp.toPx()
                drawGlassBubble(Offset(x, y), r)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(
                Modifier
                    .size(150.dp)
                    .graphicsLayer {
                        scaleX = orbScale.value
                        scaleY = orbScale.value
                        translationY = bob.value.dp.toPx()
                    },
            ) { drawAquaOrb() }
            Spacer(Modifier.height(30.dp))
            val sweep = shine.value * 500f
            Text(
                "Y2Fit",
                style = T.logo.copy(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF2B3F60), Color(0xFF8AA0BD), Color.White, Color(0xFF8AA0BD), Color(0xFF2B3F60)),
                        start = Offset(sweep - 260f, 0f),
                        end = Offset(sweep + 260f, 60f),
                    ),
                    fontSize = 50.sp,
                    shadow = Shadow(Y2K.Cyan.copy(alpha = 0.6f), Offset(0f, 3f), 14f),
                ),
                modifier = Modifier.alpha(textAlpha.value),
            )
            Spacer(Modifier.height(6.dp))
            Text("✦ OFFLINE GYM TRACKER ✦", style = T.label.copy(color = Y2K.Muted), modifier = Modifier.alpha(textAlpha.value))
        }
    }
}
