package com.rjxavier.y2fit.ui.charts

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.y2fit.ui.components.ledBoard
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import kotlin.math.abs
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
            Text("NO SIGNAL — LOG MORE DATA", style = T.led.copy(fontSize = 14.sp))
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
    val minY = if (rawMinY >= 0 && rawMinY - padY < 0) 0.0 else rawMinY - padY
    val maxY = rawMaxY + padY

    var selected by remember(series) { mutableStateOf<Pair<Int, Int>?>(null) }
    val sel: Pair<ChartSeries, Pair<Double, Double>>? = selected?.let { (si, pi) ->
        series.getOrNull(si)?.let { s -> s.points.getOrNull(pi)?.let { p -> s to p } }
    }

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(sel?.first?.color ?: Punk.Faint).border(1.dp, Punk.Ink))
            Spacer(Modifier.width(6.dp))
            Text(
                sel?.let { readout(it.first, it.second) } ?: "TAP THE CHART TO INSPECT POINTS",
                style = T.label.copy(color = if (sel != null) Punk.Ink else Punk.Faint),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(height)) {
            Column(
                Modifier.width(44.dp).fillMaxHeight().padding(vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (i in 4 downTo 0) Text(yLabel(minY + (maxY - minY) * i / 4.0), style = T.tiny, maxLines = 1)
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
                    val r = 3.5.dp.toPx()
                    s.points.forEach { p ->
                        val tl = Offset(px(p.first) - r, py(p.second) - r)
                        drawRect(if (primary) Punk.Red else Punk.Ink, tl, Size(r * 2, r * 2))
                        drawRect(s.color, tl, Size(r * 2, r * 2), style = Stroke(1.5.dp.toPx()))
                    }
                }

                sel?.let { (s, p) ->
                    val x = px(p.first)
                    val y = py(p.second)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    drawLine(Punk.Red, Offset(x, 0f), Offset(x, size.height), 2f, pathEffect = dash)
                    drawLine(Punk.Red, Offset(0f, y), Offset(size.width, y), 2f, pathEffect = dash)
                    val r = 6.dp.toPx()
                    drawRect(Punk.Red, Offset(x - r, y - r), Size(r * 2, r * 2))
                    drawRect(s.color, Offset(x - r, y - r), Size(r * 2, r * 2), style = Stroke(2.dp.toPx()))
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

/** Inked bar chart: black bars with outlines, the selected week in red. Tap a bar to read it. */
@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
) {
    if (values.isEmpty()) return
    var selected by remember(values) { mutableIntStateOf(values.lastIndex) }
    val maxV = (values.maxOrNull() ?: 0.0).coerceAtLeast(1e-9)
    Column(modifier.fillMaxWidth()) {
        Text(
            "${labels.getOrElse(selected) { "" }} · ${valueLabel(values.getOrElse(selected) { 0.0 })}",
            style = T.bodyBold.copy(fontSize = 13.sp),
        )
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(values) {
                    detectTapGestures { t ->
                        val slot = size.width / values.size.toFloat()
                        selected = (t.x / slot).toInt().coerceIn(0, values.lastIndex)
                    }
                },
        ) {
            val slot = size.width / values.size
            val bw = slot * 0.7f
            val stroke = 1.5.dp.toPx()
            values.forEachIndexed { i, v ->
                val bh = (v / maxV * (size.height - 6f)).toFloat()
                val left = i * slot + (slot - bw) / 2
                val isSel = i == selected
                if (bh > 0f) {
                    val top = size.height - bh
                    drawRect(if (isSel) Punk.Red else Punk.Ink, Offset(left, top), Size(bw, bh))
                    drawRect(Punk.Ink, Offset(left, top), Size(bw, bh), style = Stroke(stroke))
                } else if (isSel) {
                    drawRect(Punk.Red, Offset(left, size.height - 4f), Size(bw, 4f))
                }
            }
            drawLine(Punk.Ink, Offset(0f, size.height - 1.25.dp.toPx()), Offset(size.width, size.height - 1.25.dp.toPx()), 2.5.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(labels.firstOrNull().orEmpty(), style = T.tiny)
            Spacer(Modifier.weight(1f))
            Text(labels.lastOrNull().orEmpty(), style = T.tiny)
        }
    }
}

