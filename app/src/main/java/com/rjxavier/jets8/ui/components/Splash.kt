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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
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

private val Spring = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)
private val Bounce = CubicBezierEasing(0.25f, 1.5f, 0.5f, 1f)
private val Wipe = CubicBezierEasing(0.6f, 0f, 0.2f, 1f)
private val Shutter = CubicBezierEasing(0.7f, 0f, 0.2f, 1f)
private const val TAG = "GYM LOG · 筋トレ"

/**
 * Launch intro on the chosen background: the 筋 seal stamps down and its ink bleeds out, J E T S
 * drop in and the 8 spins in last, hazard tape wipes across, the LED tag types out and the date
 * fades up; then the whole page lifts like a shutter to show the Log. Everything sits on one
 * centre line. A tap skips straight to the shutter. [days] is how many days have a logged set.
 */
@Composable
fun SplashScreen(days: Int, onFinished: () -> Unit) {
    val seal = remember { Animatable(0f) }
    val ink = remember { Animatable(0f) }
    val letters = remember { List(5) { Animatable(0f) } }
    val tapeTop = remember { Animatable(0f) }
    val tapeBottom = remember { Animatable(0f) }
    val type = remember { Animatable(0f) }
    val date = remember { Animatable(0f) }
    val shut = remember { Animatable(0f) }
    val all = listOf(seal, ink, tapeTop, tapeBottom, type, date) + letters
    val reduce = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val timeline = remember { arrayOfNulls<Job>(1) }
    val skipped = remember { booleanArrayOf(false) }
    suspend fun lift() {
        shut.animateTo(1f, tween(620, easing = Shutter))
        onFinished()
    }

    LaunchedEffect(Unit) { timeline[0] = scope.launch {
        if (reduce) {
            all.forEach { it.snapTo(1f) }
            delay(600)
        } else coroutineScope {
            launch { delay(150); seal.animateTo(1f, tween(500, easing = Spring)) }
            launch { delay(420); ink.animateTo(1f, tween(700)) }
            letters.forEachIndexed { i, a ->
                launch { delay(620L + i * 70L + if (i == 4) 60 else 0); a.animateTo(1f, tween(if (i == 4) 550 else 460, easing = Bounce)) }
            }
            launch { delay(1200); tapeTop.animateTo(1f, tween(500, easing = Wipe)) }
            launch { delay(1260); tapeBottom.animateTo(1f, tween(500, easing = Wipe)) }
            launch { delay(1500); type.animateTo(1f, tween(700)) }
            launch { delay(2100); date.animateTo(1f, tween(350, easing = Motion.Ease)) }
            delay(2950)
        }
        lift()
    } }

    val density = LocalDensity.current
    val street = Backdrop.current == Backdrop.STREET
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = -size.height * shut.value }
            .background(Punk.Paper)
            .then(if (street) Modifier.halftone() else Modifier.pageTexture())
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
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(Punk.Ink))
        Tape(tapeTop.value, fromLeft = true, Modifier.align(Alignment.TopCenter).statusBarsPadding())
        Tape(tapeBottom.value, fromLeft = false, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Seal(seal.value, ink.value)
            Spacer(Modifier.height(30.dp))
            // The wordmark's 4dp red shadow falls right and down; shifting it 2dp left centres
            // letters and shadow together on the centre line.
            val shadow = with(density) { Offset(4.dp.toPx(), 4.dp.toPx()) }
            Row(Modifier.offset(x = (-2).dp).clearAndSetSemantics { }) {
                "JETS8".forEachIndexed { i, ch ->
                    val v = letters[i].value
                    Text(
                        ch.toString(),
                        style = T.display.copy(fontSize = 60.sp, shadow = Shadow(Punk.Red, shadow * v.coerceIn(0f, 1f))),
                        modifier = Modifier.graphicsLayer {
                            val p = v.coerceIn(0f, 1.2f)
                            alpha = (v * 2f).coerceIn(0f, 1f)
                            translationY = (1f - p) * -(if (i == 4) 100 else 80).dp.toPx()
                            if (i == 4) rotationZ = (1f - p) * -200f
                        },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            // Revealed by a stepped clip, so the chip never changes size while it types.
            Box(
                Modifier
                    .drawWithContent { clipRect(right = size.width * floor(type.value * 15f) / 15f) { this@drawWithContent.drawContent() } }
                    .background(Punk.LedBg)
                    .padding(horizontal = 12.dp, vertical = 3.dp),
            ) { Text(TAG, style = T.led.copy(fontSize = 16.sp), modifier = Modifier.clearAndSetSemantics { }) }
            Spacer(Modifier.height(14.dp))
            Text(
                "${dayLabel(today())} · " + if (days <= 1) "DAY 1 · 初日" else "DAY $days",
                style = T.caps.copy(letterSpacing = 3.sp),
                modifier = Modifier.graphicsLayer { alpha = date.value; translationY = (1f - date.value) * 6.dp.toPx() },
            )
            // Keeps the block's optical centre a little above the screen's middle.
            Spacer(Modifier.height(40.dp))
        }
    }
}

/** The red 筋 seal, tilted, with a cream inner rule; ink spreads from its centre as it lands. */
@Composable
private fun Seal(stamp: Float, ink: Float) {
    Box(
        Modifier
            .size(100.dp)
            .drawBehind {
                if (ink > 0f && ink < 1f) {
                    val r = size.minDimension / 2f * (0.1f + 2.8f * ink)
                    drawCircle(
                        Brush.radialGradient(listOf(Punk.Red.copy(alpha = 0.22f * (1f - ink)), Punk.Red.copy(alpha = 0f)), center, r),
                        r, center,
                    )
                }
            }
            .graphicsLayer {
                val s = 2.6f - 1.6f * stamp
                scaleX = s; scaleY = s
                alpha = (stamp * 1.8f).coerceIn(0f, 1f)
                rotationZ = -6f
            }
            .background(Punk.Red, RoundedCornerShape(10.dp))
            .padding(4.dp)
            .border(2.5.dp, Punk.Card, RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text("筋", style = T.display.copy(fontSize = 56.sp, color = Punk.Card), modifier = Modifier.offset(y = (-3).dp).clearAndSetSemantics { })
    }
}

/** A hazard-tape strip that wipes in from one side. */
@Composable
private fun Tape(progress: Float, fromLeft: Boolean, modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(26.dp)
            .clipToBounds()
            .drawWithContent {
                val w = size.width * progress
                if (fromLeft) clipRect(right = w) { this@drawWithContent.drawContent() }
                else clipRect(left = size.width - w) { this@drawWithContent.drawContent() }
            }
            .hazard()
            .border(2.dp, Punk.Ink),
    )
}
