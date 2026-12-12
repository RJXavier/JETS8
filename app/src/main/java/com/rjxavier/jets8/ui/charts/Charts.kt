package com.rjxavier.jets8.ui.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.components.Hints
import com.rjxavier.jets8.ui.components.Sticker
import com.rjxavier.jets8.ui.components.ledBoard
import com.rjxavier.jets8.ui.components.ticker
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.hypot
import kotlin.math.max

data class ChartSeries(val points: List<Pair<Double, Double>>, val color: Color, val label: String)

/**
 * Hand-drawn line chart on a black LED board (no chart library). The first series is a solid
 * yellow line with red square markers; others are dashed. Tap a point to inspect it.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    xLabel: (Double) -> String,
    yLabel: (Double) -> String,
    readout: (ChartSeries, Pair<Double, Double>) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val all = series.flatMap { it.points }
    if (all.isEmpty()) {
        Box(modifier.fillMaxWidth().height(height).ledBoard(), contentAlignment = Alignment.Center) {
            Text("NO SIGNAL — LOG MORE DATA", style = T.ledSmall)
        }
        return
    }

    var minX = all.minOf { it.first }
    var maxX = all.maxOf { it.first }
    if (maxX - minX < 1e-9) { minX -= 1.0; maxX += 1.0 }
    val rawMinY = all.minOf { it.second }
    val rawMaxY = all.maxOf { it.second }
    val spanY = rawMaxY - rawMinY
    val padY = if (spanY < 1e-9) max(1.0, abs(rawMaxY) * 0.1) else spanY * 0.12
    // Round the axis out to a "nice" step (1, 2, 2.5 or 5 × 10ⁿ) so the labels read 60, 65, 70
    // instead of 61.3, 64.9, 68.5.
    val lo = if (rawMinY >= 0 && rawMinY - padY < 0) 0.0 else rawMinY - padY
    val hi = rawMaxY + padY
    val step = niceStep((hi - lo) / 4.0)
    val minY = kotlin.math.floor(lo / step) * step
    val maxY = kotlin.math.ceil(hi / step) * step
    val ticks = ((maxY - minY) / step).roundToInt().coerceIn(1, 8)

    var selected by remember(series) { mutableStateOf<Pair<Int, Int>?>(null) }
    // The lines draw themselves in left to right whenever the data changes.
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(series) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, Motion.long())
    }
    val sel: Pair<ChartSeries, Pair<Double, Double>>? = selected?.let { (si, pi) ->
        series.getOrNull(si)?.let { s -> s.points.getOrNull(pi)?.let { p -> s to p } }
    }
    // The crosshair glides between points instead of jumping; kept in 0..1 chart space.
    val cross = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var crossShown by remember { mutableStateOf(false) }
    LaunchedEffect(sel) {
        val (_, p) = sel ?: run { crossShown = false; return@LaunchedEffect }
        val target = Offset(((p.first - minX) / (maxX - minX)).toFloat(), ((p.second - minY) / (maxY - minY)).toFloat())
        if (!crossShown) { cross.snapTo(target); crossShown = true } else cross.animateTo(target, spring(0.8f, 400f))
    }
    // The newest point breathes so the eye finds "now".
    val beat = rememberInfiniteTransition(label = "latest")
    val pulse by beat.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "pulse")
    val measurer = rememberTextMeasurer()
    val tagStyle = T.chip.copy(color = Punk.Black)

    val hintsDone by Hints.done.collectAsState()
    Column(modifier.fillMaxWidth()) {
        // The readout line: the picked point, or how to pick one until you've done it once. It
        // keeps its height either way so the chart doesn't jump when a point is picked.
        val hint = Hints.CHART !in hintsDone
        Row(Modifier.heightIn(min = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (sel != null || hint) Box(Modifier.size(8.dp).background(sel?.first?.color ?: Punk.Quiet).border(1.dp, Punk.Ink))
            Spacer(Modifier.width(6.dp))
            Text(
                sel?.let { readout(it.first, it.second) } ?: if (hint) "tap the chart to inspect a point" else "",
                style = T.label.copy(color = if (sel != null) Punk.Ink else Punk.Muted),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(height)) {
            Column(
                Modifier.width(44.dp).fillMaxHeight().padding(vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (i in ticks downTo 0) Text(yLabel(minY + step * i), style = T.tiny, maxLines = 1)
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .ledBoard()
                    .pointerInput(series, minX, maxX, minY, maxY) {
                        detectTapGestures { tap ->
                            val inset = 10.dp.toPx()
                            val w = size.width - inset * 2
                            val h = size.height - inset * 2
                            var best: Pair<Int, Int>? = null
                            var bestD = Float.MAX_VALUE
                            series.forEachIndexed { si, s ->
                                s.points.forEachIndexed { pi, p ->
                                    val x = inset + ((p.first - minX) / (maxX - minX) * w).toFloat()
                                    val y = inset + (h - (p.second - minY) / (maxY - minY) * h).toFloat()
                                    val d = hypot(x - tap.x, y - tap.y)
                                    if (d < bestD) { bestD = d; best = si to pi }
                                }
                            }
                            selected = if (bestD < 64.dp.toPx()) best else null
                            if (selected != null) Hints.used(Hints.CHART)
                        }
                    },
            ) {
                val inset = 10.dp.toPx()
                val w = size.width - inset * 2
                val h = size.height - inset * 2
                fun px(x: Double) = inset + ((x - minX) / (maxX - minX) * w).toFloat()
                fun py(y: Double) = inset + (h - (y - minY) / (maxY - minY) * h).toFloat()

                for (i in 0..4) {
                    val y = inset + h * i / 4f
                    drawLine(Punk.LedGrid, Offset(0f, y), Offset(size.width, y), 1f)
                }

                clipRect(right = size.width * reveal.value) {
                    series.forEachIndexed { si, s ->
                        if (s.points.isEmpty()) return@forEachIndexed
                        val line = Path()
                        s.points.forEachIndexed { i, p ->
                            if (i == 0) line.moveTo(px(p.first), py(p.second)) else line.lineTo(px(p.first), py(p.second))
                        }
                        val primary = si == 0
                        drawPath(
                            line, s.color,
                            style = Stroke(
                                width = (if (primary) 3.dp else 2.5.dp).toPx(),
                                cap = StrokeCap.Square, join = StrokeJoin.Bevel,
                                pathEffect = if (primary) null else PathEffect.dashPathEffect(floatArrayOf(14f, 9f)),
                            ),
                        )
                    }
                }
                // Points pop in as the line reaches them.
                series.forEachIndexed { si, s ->
                    val primary = si == 0
                    s.points.forEach { p ->
                        val x = px(p.first)
                        val local = ((reveal.value * size.width - x) / (24.dp.toPx())).coerceIn(0f, 1f)
                        if (local <= 0f) return@forEach
                        val r = 3.5.dp.toPx() * overshoot(local)
                        val tl = Offset(x - r, py(p.second) - r)
                        drawRect(if (primary) Punk.Red else Punk.Black, tl, Size(r * 2, r * 2))
                        drawRect(s.color, tl, Size(r * 2, r * 2), style = Stroke(1.5.dp.toPx()))
                    }
                }
                series.firstOrNull()?.points?.lastOrNull()?.takeIf { reveal.value >= 1f }?.let { p ->
                    val c = Offset(px(p.first), py(p.second))
                    val ring = 4.dp.toPx() + 10.dp.toPx() * pulse
                    drawRect(Punk.Red.copy(alpha = 0.8f * (1f - pulse)), Offset(c.x - ring, c.y - ring), Size(ring * 2, ring * 2), style = Stroke(1.5.dp.toPx()))
                }

                sel?.takeIf { crossShown }?.let { (s, p) ->
                    val x = inset + cross.value.x * w
                    val y = inset + (h - cross.value.y * h)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    drawLine(Punk.Ink, Offset(x, 0f), Offset(x, size.height), 2f, pathEffect = dash)
                    drawLine(Punk.Ink, Offset(0f, y), Offset(size.width, y), 2f, pathEffect = dash)
                    // The picked point: a yellow key with an ink edge, the same "selected" as everywhere.
                    val r = 7.dp.toPx()
                    drawRect(Punk.Yellow, Offset(x - r, y - r), Size(r * 2, r * 2))
                    drawRect(Punk.Ink, Offset(x - r, y - r), Size(r * 2, r * 2), style = Stroke(2.dp.toPx()))
                    // Value tag beside the point; it moves to the other side near the right edge.
                    val text = measurer.measure(yLabel(p.second), tagStyle)
                    val pad = 4.dp.toPx()
                    val tw = text.size.width + pad * 2
                    val th = text.size.height + pad
                    val tx = if (x + r + tw + 6.dp.toPx() > size.width) x - r - 6.dp.toPx() - tw else x + r + 6.dp.toPx()
                    val ty = (y - th - r).coerceIn(0f, size.height - th)
                    drawRect(Punk.Ink, Offset(tx + 2.dp.toPx(), ty + 2.dp.toPx()), Size(tw, th))
                    drawRect(Punk.Yellow, Offset(tx, ty), Size(tw, th))
                    drawRect(Punk.Ink, Offset(tx, ty), Size(tw, th), style = Stroke(1.5.dp.toPx()))
                    drawText(text, topLeft = Offset(tx + pad, ty + pad / 2))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 44.dp, top = 4.dp)) {
            Text(xLabel(minX), style = T.tiny)
            Spacer(Modifier.weight(1f))
            Text(xLabel((minX + maxX) / 2), style = T.tiny)
            Spacer(Modifier.weight(1f))
            Text(xLabel(maxX), style = T.tiny)
        }
        if (series.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                series.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 18.dp, height = 8.dp).background(s.color).border(1.5.dp, Punk.Ink))
                        Spacer(Modifier.width(6.dp))
                        Text(s.label.uppercase(), style = T.tiny.copy(color = Punk.Ink), maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Quiet bar chart: muted bars, the selected week in red. Bars rise left to right when the data
 * changes. Tapping a bar lifts it, dims the others and pins a yellow sticker with its value above.
 */
@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
) {
    if (values.isEmpty()) return
    var selected by remember(values) { mutableIntStateOf(values.lastIndex) }
    var tapped by remember(values) { mutableStateOf(false) }
    var previous by remember(values) { mutableIntStateOf(-1) }
    // Bars rise one after another, 30 ms apart, whenever the data changes.
    val gap = 30
    val total = Motion.LONG + gap * (values.size - 1)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(values) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(total, easing = LinearEasing))
    }
    val focus = remember { Animatable(1f) }
    LaunchedEffect(selected, tapped) {
        if (!tapped) return@LaunchedEffect
        focus.snapTo(0f)
        focus.animateTo(1f, Motion.glide())
    }
    val dim by animateFloatAsState(if (tapped) 0.35f else 1f, Motion.short(), label = "dim")
    val maxV = (values.maxOrNull() ?: 0.0).coerceAtLeast(1e-9)
    val head = 30.dp
    val lift = 8.dp
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height + head)) {
            val slotW = maxWidth / values.size
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(values) {
                        detectTapGestures { t ->
                            val slot = size.width / values.size.toFloat()
                            val i = (t.x / slot).toInt().coerceIn(0, values.lastIndex)
                            if (tapped && i == selected) { tapped = false } else { previous = if (tapped) selected else -1; selected = i; tapped = true }
                        }
                    },
            ) {
                val top = head.toPx()
                val h = size.height - top
                val slot = size.width / values.size
                val bw = slot * 0.66f
                val liftPx = lift.toPx()
                values.forEachIndexed { i, v ->
                    val start = i * gap / total.toFloat()
                    val local = ((grow.value - start) * total / Motion.LONG).coerceIn(0f, 1f)
                    val bh = (v / maxV * (h - 4f) * Motion.Ease.transform(local)).toFloat().coerceAtLeast(2.dp.toPx())
                    val up = when {
                        !tapped -> 0f
                        i == selected -> liftPx * focus.value
                        i == previous -> liftPx * (1f - focus.value)
                        else -> 0f
                    }
                    val left = i * slot + (slot - bw) / 2
                    val base = if (i == selected) Punk.Red else if (v > 0) Punk.Ink else Punk.Quiet
                    drawRect(base.copy(alpha = if (i == selected) 1f else dim), Offset(left, size.height - bh - up), Size(bw, bh))
                    if (i == selected) {
                        // Yellow outline over an ink one, so the picked week stands off its neighbours.
                        val o = 2.dp.toPx()
                        drawRect(Punk.Ink, Offset(left - o, size.height - bh - up - o), Size(bw + o * 2, bh + o), style = Stroke(1.5.dp.toPx()))
                        drawRect(Punk.Yellow, Offset(left, size.height - bh - up), Size(bw, bh), style = Stroke(2.dp.toPx()))
                    }
                }
                drawLine(Punk.Ink, Offset(0f, size.height - 0.75.dp.toPx()), Offset(size.width, size.height - 0.75.dp.toPx()), 1.5.dp.toPx())
            }
            run {
                // The sticker pinned above the selected bar (this week until another is tapped),
                // kept inside the chart at the edges.
                val v = values.getOrElse(selected) { 0.0 }
                val barTop = head + height * (1f - (v / maxV).toFloat()) - (if (tapped) lift else 0.dp)
                key(selected) {
                    val pop = remember { Animatable(0.6f) }
                    LaunchedEffect(Unit) { pop.animateTo(1f, Motion.pop()) }
                    val center = slotW * (selected + 0.5f)
                    Sticker(
                        valueLabel(v), Punk.Yellow, fg = Punk.Black,
                        modifier = Modifier
                            .layout { m, c ->
                                val p = m.measure(c.copy(minWidth = 0))
                                layout(p.width, p.height) {
                                    val x = (center.roundToPx() - p.width / 2).coerceIn(0, (c.maxWidth - p.width).coerceAtLeast(0))
                                    val y = (barTop.roundToPx() - p.height - 4.dp.roundToPx()).coerceAtLeast(0)
                                    p.place(x, y)
                                }
                            }
                            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = TransformOrigin(0.5f, 1f) },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(
                // The value is on the sticker above the bar; the readout names the week.
                labels.getOrElse(selected) { "" },
                style = T.cell, maxLines = 1, modifier = Modifier.weight(1f).padding(end = 8.dp).ticker(),
            )
            Text("${labels.firstOrNull().orEmpty()} – ${labels.lastOrNull().orEmpty()}", style = T.tiny.copy(color = Punk.Muted), maxLines = 1)
        }
    }
}

/** 0..1 with a small overshoot past 1 before settling, for points popping in. */
private fun overshoot(t: Float): Float {
    val k = 2.2f
    val u = t - 1f
    return u * u * ((k + 1) * u + k) + 1f
}

/** The smallest of 1, 2, 2.5, 5 × 10ⁿ that is at least [raw]. */
internal fun niceStep(raw: Double): Double {
    if (raw <= 0 || raw.isNaN()) return 1.0
    val mag = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(raw)))
    return listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * mag >= raw - 1e-12 } * mag
}
