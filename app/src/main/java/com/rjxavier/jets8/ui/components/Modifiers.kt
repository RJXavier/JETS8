package com.rjxavier.jets8.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import kotlin.math.roundToInt

/** Paper with a fine halftone dot pattern. Drawn as one tiled shader, so it's cheap. */
fun Modifier.halftone(paper: Color = Punk.Paper, dot: Color = Punk.Ink.copy(alpha = 0.10f), spacing: Dp = 6.dp): Modifier =
    drawWithCache {
        val n = spacing.toPx().roundToInt().coerceAtLeast(3)
        val tile = ImageBitmap(n, n)
        Canvas(tile).drawCircle(Offset(n / 2f, n / 2f), 1.dp.toPx(), Paint().apply { color = dot; isAntiAlias = true })
        val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        onDrawBehind {
            drawRect(paper)
            drawRect(brush)
        }
    }

/** Diagonal yellow/black hazard tape. */
fun Modifier.hazard(a: Color = Punk.Yellow, b: Color = Punk.Black, stripe: Dp = 7.dp, phase: () -> Float = { 0f }): Modifier = drawBehind {
    drawRect(a)
    val s = stripe.toPx()
    val h = size.height
    clipRect {
        // [phase] (0..1) shifts the stripes by up to one period, so animating it makes them crawl.
        var x = -h - s * 2 + phase() * s * 2
        while (x < size.width + h) {
            val p = Path().apply {
                moveTo(x, 0f); lineTo(x + s, 0f); lineTo(x + s + h, h); lineTo(x + h, h); close()
            }
            drawPath(p, b)
            x += s * 2
        }
    }
}

/**
 * Cel-shaded surface: flat fill, ink outline and a small hard offset shadow (no blur).
 * Reserves [offset] of space on the end/bottom so the shadow never gets clipped.
 */
fun Modifier.inked(
    fill: Color = Punk.Card,
    shadow: Color = Punk.Shadow,
    offset: Dp = 4.dp,
    border: Dp = 2.dp,
    shape: Shape = RectangleShape,
    outline: Color = Punk.Ink,
): Modifier = this
    .padding(end = offset, bottom = offset)
    .drawBehind {
        val o = offset.toPx()
        val path = shape.createOutline(size, layoutDirection, this)
        if (o > 0f) translate(o, o) { drawOutline(path, shadow) }
        drawOutline(path, fill)
    }
    .border(border, outline, shape)

/** Dashed ink outline with no fill, used for collapsed cards. */
fun Modifier.dashedBorder(width: Dp = 1.5.dp, color: Color = Punk.Ink.copy(alpha = 0.5f)): Modifier = drawBehind {
    val w = width.toPx()
    drawRect(
        color, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))),
    )
}

/** Black LED board surface (black in both day and night). */
fun Modifier.ledBoard(): Modifier = background(Punk.LedBg).border(1.5.dp, Punk.Ink)

/**
 * A slanted red underline under the selected tab, chip or nav item. [progress] (0..1) grows it
 * out from the centre, so selection changes can animate.
 */
fun Modifier.slantUnderline(progress: Float, color: Color = Punk.Red): Modifier = drawBehind {
    if (progress <= 0f) return@drawBehind
    val h = 3.dp.toPx()
    val s = 3.dp.toPx()
    val w = size.width * progress
    val x0 = (size.width - w) / 2
    val p = Path().apply {
        moveTo(x0 + s, size.height - h); lineTo(x0 + w, size.height - h)
        lineTo(x0 + w - s, size.height); lineTo(x0, size.height); close()
    }
    drawPath(p, color)
}

/** Animated 0..1 progress for [slantUnderline]. */
@Composable
fun underlineProgress(selected: Boolean): Float =
    animateFloatAsState(if (selected) 1f else 0f, Motion.short(), label = "underline").value
