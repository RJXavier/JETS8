package com.rjxavier.jets8.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.rjxavier.jets8.R
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.domain.dayLabel
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor

private val Bounce = CubicBezierEasing(0.25f, 1.5f, 0.5f, 1f)
private val Shutter = CubicBezierEasing(0.7f, 0f, 0.2f, 1f)
private const val TAG = "GYM LOG"

/** Rubik Wet Paint, cut down to the five wordmark letters. */
private val WetPaint = FontFamily(Font(R.font.rubik_wet_paint))

/**
 * Launch intro: the graffiti wall in the TOXIC colourway fades up, J E T S drop in and the 8 spins
 * in last, the LED tag types out and the date fades up; then the whole
 * page lifts like a shutter to show the Log. A tap skips straight to the shutter. [days] is how
 * many days have a logged set.
 */
@Composable
fun SplashScreen(days: Int, onFinished: () -> Unit) {
    val reduce = rememberReduceMotion()
    // With animations off everything starts in place, so the very first frame already shows the mark.
    val start = if (reduce) 1f else 0f
    val wallIn = remember { Animatable(start) }
    val letters = remember { List(5) { Animatable(start) } }
    val type = remember { Animatable(start) }
    val date = remember { Animatable(start) }
    val shut = remember { Animatable(0f) }
    val all = listOf(wallIn, type, date) + letters
    val scope = rememberCoroutineScope()
    val timeline = remember { arrayOfNulls<Job>(1) }
    val skipped = remember { booleanArrayOf(false) }
    val wall by produceState<ImageBitmap?>(null) { value = Wall.splash() }
    suspend fun lift() {
        shut.animateTo(1f, tween(620, easing = Shutter))
        onFinished()
    }

    LaunchedEffect(Unit) { timeline[0] = scope.launch {
        if (reduce) {
            delay(1200)
        } else coroutineScope {
            launch { wallIn.animateTo(1f, tween(600, easing = Motion.Ease)) }
            letters.forEachIndexed { i, a ->
                launch { delay(420L + i * 70L + if (i == 4) 60 else 0); a.animateTo(1f, tween(if (i == 4) 550 else 460, easing = Bounce)) }
            }
            launch { delay(1300); type.animateTo(1f, tween(700)) }
            launch { delay(1900); date.animateTo(1f, tween(350, easing = Motion.Ease)) }
            delay(2750)
        }
        lift()
    } }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = -size.height * shut.value }
            .background(Wall.TOXIC[0])
            .drawBehind {
                // The wall fills the screen (cropped, never stretched) and settles in from a slight zoom.
                val img = wall ?: return@drawBehind
                val s = maxOf(size.width / img.width, size.height / img.height) * (1.08f - 0.08f * wallIn.value)
                val sw = (size.width / s).toInt().coerceAtMost(img.width)
                val sh = (size.height / s).toInt().coerceAtMost(img.height)
                drawImage(
                    img, IntOffset((img.width - sw) / 2, (img.height - sh) / 2), IntSize(sw, sh),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = wallIn.value,
                )
            }
            .pointerInput(Unit) {
                // A tap finishes every step at once and lifts the shutter.
                detectTapGestures {
                    if (!skipped[0]) {
                        skipped[0] = true
                        timeline[0]?.cancel()
                        scope.launch { all.forEach { a -> a.snapTo(1f) }; lift() }
                    }
                }
            }
            .semantics { contentDescription = "JETS8" },
    ) {
        // The page under the shutter is the app; give the lifting edge a hard ink line.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(Punk.Black))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            // Sized to fill the width; the letters' values are read while drawing, so only the canvas redraws.
            BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                Wordmark(maxWidth * 0.26f, progress = { letters[it].value })
            }
            Spacer(Modifier.height(20.dp))
            // Revealed by a stepped clip, so the chip never changes size while it types.
            Box(
                Modifier
                    .drawWithContent { clipRect(right = size.width * floor(type.value * 15f) / 15f) { this@drawWithContent.drawContent() } }
                    .background(Punk.LedBg)
                    .padding(horizontal = 12.dp, vertical = 3.dp),
            ) { Text(TAG, style = T.led.copy(fontSize = 16.sp), modifier = Modifier.clearAndSetSemantics { }) }
            Spacer(Modifier.height(12.dp))
            // On a cream chip so it reads on any part of the wall.
            Text(
                "${dayLabel(today())} · " + "DAY ${days.coerceAtLeast(1)}",
                style = T.caps.copy(letterSpacing = 3.sp, color = Punk.Black),
                modifier = Modifier
                    .graphicsLayer { alpha = date.value; translationY = (1f - date.value) * 6.dp.toPx() }
                    .background(Wall.TOXIC.last())
                    .border(2.dp, Punk.Black)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            // Keeps the block's optical centre a little above the screen's middle.
            Spacer(Modifier.height(40.dp))
        }
    }
}

/** Each letter's lift, tilt and size in ems, so the word sits like a hand-painted piece. */
private val Pose = listOf(Triple(-0.15f, 6f, 1f), Triple(0.1f, -8f, 0.9f), Triple(-0.06f, 4f, 1f), Triple(0.13f, -6f, 0.92f), Triple(-0.1f, 2f, 1.22f))

/**
 * The JETS8 wordmark at [em] letter size, about 3.75 em wide and 1.55 em tall. Drawn in layers
 * across the whole word (white halo and its drop, pink 3D edge, ink outline, yellow fill), so where
 * letters overlap the halo merges into one outline instead of cutting into the neighbouring letter.
 * [progress] gives each letter's drop-in (0 to 1, may overshoot); the splash animates it.
 */
@Composable
fun Wordmark(em: Dp, modifier: Modifier = Modifier, progress: (Int) -> Float = { 1f }) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val emPx = with(density) { em.toPx() }
    val style = TextStyle(fontFamily = WetPaint, fontSize = with(density) { em.toSp() }, lineHeight = with(density) { em.toSp() })
    val glyphs = remember(emPx) { "JETS8".map { measurer.measure(it.toString(), style) } }
    val halo = Stroke(emPx * 0.3f, join = StrokeJoin.Round)
    val line = Stroke(emPx * 0.11f, join = StrokeJoin.Round)
    val drop = Offset(emPx * 0.08f, emPx * 0.11f)
    val layers = listOf(
        Triple(Punk.White, Fill, drop), Triple(Punk.White, halo, drop), Triple(Punk.White, halo, Offset.Zero),
        Triple(Punk.Black, line, drop), Triple(Punk.Pink, Fill, drop), Triple(Punk.Black, line, Offset.Zero),
        Triple(Punk.Yellow, Fill, Offset.Zero),
    )
    val gap = -emPx * 0.08f
    val dp1 = with(density) { 1.dp.toPx() }
    // The big 8 grows about its centre and overhangs on the right; widen the count so the word still centres.
    val width = glyphs.sumOf { it.size.width.toDouble() }.toFloat() + gap * 4 + glyphs[4].size.width * (Pose[4].third - 1f)
    Canvas(modifier.size(em * 3.75f, em * 1.55f)) {
        withTransform({ translate(center.x, center.y); rotate(-7f, Offset.Zero) }) {
            drawContext.canvas.skew(-0.16f, 0f)
            for ((color, styleOf, shift) in layers) {
                var x = -width / 2
                glyphs.forEachIndexed { i, g ->
                    val v = progress(i)
                    val p = v.coerceIn(0f, 1.2f)
                    val (lift, tilt, scale) = Pose[i]
                    val pivot = Offset(g.size.width / 2f, g.size.height / 2f)
                    withTransform({
                        translate(x + shift.x, -g.size.height / 2f + lift * emPx + shift.y + (1f - p) * -(if (i == 4) 100 else 80) * dp1)
                        rotate(tilt + if (i == 4) (1f - p) * -200f else 0f, pivot)
                        scale(scale, scale, pivot)
                    }) { drawText(g, color, alpha = (v * 2f).coerceIn(0f, 1f), drawStyle = styleOf) }
                    x += g.size.width + gap
                }
            }
        }
    }
}
