package com.rjxavier.repcore.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.rjxavier.repcore.ui.theme.ControlShape
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class ChartSeries(val points: List<Pair<Double, Double>>, val color: Color, val label: String)

/**
 * Hand-drawn line chart (no chart library — keeps the app tiny and fully offline).
 * Supports multiple overlaid series and tap-to-inspect with a crosshair.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    xLabel: (Double) -> String,
    yLabel: (Double) -> String,
    readout: (ChartSeries, Pair<Double, Double>) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 210.dp,
    fillFirst: Boolean = true,
) {
    val all = series.flatMap { it.points }
    if (all.isEmpty()) {
        Box(
            modifier.fillMaxWidth().height(height).clip(ControlShape).background(Y2K.NightBrush),
            contentAlignment = Alignment.Center,
        ) { Text("✦ NO SIGNAL — LOG MORE DATA ✦", style = T.label.copy(color = Y2K.Cyan)) }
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
            Box(Modifier.size(6.dp).background(sel?.first?.color ?: Y2K.Faint))
            Spacer(Modifier.width(6.dp))
            Text(
                sel?.let { readout(it.first, it.second) } ?: "TAP CHART TO INSPECT",
                style = T.label.copy(color = if (sel != null) Y2K.Ink else Y2K.Faint),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(height)) {
            Column(
                Modifier.width(46.dp).fillMaxHeight().padding(vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (i in 4 downTo 0) Text(yLabel(minY + (maxY - minY) * i / 4.0), style = T.tiny, maxLines = 1)
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(ControlShape)
                    .background(Y2K.NightBrush)
                    .pointerInput(series, minX, maxX, minY, maxY) {
                        detectTapGestures { tap ->
                            val inset = 8.dp.toPx()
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
                val inset = 8.dp.toPx()
                val w = size.width - inset * 2
                val h = size.height - inset * 2
                fun px(x: Double) = inset + ((x - minX) / (maxX - minX) * w).toFloat()
                fun py(y: Double) = inset + (h - (y - minY) / (maxY - minY) * h).toFloat()

                val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                for (i in 0..4) {
                    val y = inset + h * i / 4f
                    drawLine(Y2K.NightGrid, Offset(0f, y), Offset(size.width, y), 1f, pathEffect = dash)
                }
                for (i in 1..3) {
                    val x = inset + w * i / 4f
                    drawLine(Y2K.NightGrid.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), 1f, pathEffect = dash)
                }

                series.forEachIndexed { si, s ->
                    if (s.points.isEmpty()) return@forEachIndexed
                    val line = Path()
                    s.points.forEachIndexed { i, p ->
                        val x = px(p.first)
                        val y = py(p.second)
                        if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
                    }
                    val c = onNight(s.color)
                    val primary = si == 0
                    if (fillFirst && primary && s.points.size > 1) {
                        val area = Path().apply {
                            addPath(line)
                            lineTo(px(s.points.last().first), inset + h)
                            lineTo(px(s.points.first().first), inset + h)
                            close()
                        }
                        drawPath(
                            area,
                            Brush.verticalGradient(listOf(Y2K.Cyan.copy(alpha = 0.45f), Color.Transparent), startY = inset, endY = inset + h),
                        )
                    }
                    if (primary) {
                        drawPath(line, Y2K.HoloBrush, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    } else {
                        drawPath(
                            line, c,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))),
                        )
                    }
                    val r = 3.dp.toPx()
                    s.points.forEach { p ->
                        val ctr = Offset(px(p.first), py(p.second))
                        drawCircle(c.copy(alpha = 0.25f), r * 2f, ctr)
                        drawCircle(Color.White, r, ctr)
                        drawCircle(if (primary) Y2K.Cyan else c, r, ctr, style = Stroke(1.5.dp.toPx()))
                    }
                }

                sel?.let { (s, p) ->
                    val x = px(p.first)
                    val y = py(p.second)
                    val c = Color.White.copy(alpha = 0.55f)
                    drawLine(c, Offset(x, 0f), Offset(x, size.height), 1f)
                    drawLine(c, Offset(0f, y), Offset(size.width, y), 1f)
                    val r = 6.dp.toPx()
                    drawCircle(Y2K.Cyan.copy(alpha = 0.35f), r * 2f, Offset(x, y))
                    drawCircle(onNight(s.color), r, Offset(x, y))
                    drawCircle(Color.White, r, Offset(x, y), style = Stroke(2.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 46.dp, top = 4.dp)) {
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
                        Box(
                            Modifier.size(width = 16.dp, height = 4.dp).clip(ControlShape)
                                .then(if (s == series.first()) Modifier.background(Y2K.HoloBrush) else Modifier.background(s.color)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(s.label.uppercase(), style = T.tiny.copy(color = Y2K.Muted), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Simple vertical bar chart with tap-to-select. */
@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 130.dp,
    color: Color = Y2K.Blue,
) {
    if (values.isEmpty()) return
    var selected by remember(values) { mutableIntStateOf(values.lastIndex) }
    val maxV = (values.maxOrNull() ?: 0.0).coerceAtLeast(1e-9)
    Column(modifier.fillMaxWidth()) {
        Text(
            "${labels.getOrElse(selected) { "" }} // ${valueLabel(values.getOrElse(selected) { 0.0 })}",
            style = T.label.copy(color = Y2K.Ink),
        )
        Spacer(Modifier.height(8.dp))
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
            val bw = slot * 0.62f
            drawLine(Y2K.LineHi, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
            values.forEachIndexed { i, v ->
                val bh = (v / maxV * (size.height - 4f)).toFloat()
                val left = i * slot + (slot - bw) / 2
                val isSel = i == selected
                if (bh > 0f) {
                    val top = size.height - bh
                    val brush = if (isSel) Brush.verticalGradient(listOf(Y2K.PinkGlow, Y2K.Pink), startY = top, endY = size.height)
                    else Brush.verticalGradient(listOf(Y2K.Cyan, color), startY = top, endY = size.height)
                    drawRoundRect(brush, Offset(left, top), Size(bw, bh), CornerRadius(bw / 2, bw / 2), alpha = if (isSel) 1f else 0.7f)
                    drawRoundRect(Color.White.copy(alpha = 0.5f), Offset(left + bw * 0.2f, top + 2f), Size(bw * 0.25f, (bh - 4f).coerceAtLeast(0f)), CornerRadius(bw, bw))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(labels.firstOrNull().orEmpty(), style = T.tiny)
            Spacer(Modifier.weight(1f))
            Text(labels.lastOrNull().orEmpty(), style = T.tiny)
        }
    }
}

/** Brighter variants of accents so they glow on the night chart well. */
private fun onNight(c: Color): Color = when (c) {
    Y2K.Pink -> Y2K.PinkGlow
    Y2K.Blue -> Y2K.Cyan
    else -> c
}
