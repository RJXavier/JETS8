package com.rjxavier.jets8.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's icons, drawn as thick square-capped ink lines on a 24-unit grid so they match the
 * cel-shaded borders, and look the same on every phone (font symbols like ✎ vary by maker).
 */
enum class Glyph { PLAY, COPY, EDIT, BACK, NEXT, CLOSE, DOWN, UP, SEARCH, PLUS, IMPORT, EXPORT, LOG, CAL, STATS, BODY, SYS }

/** The font symbols the app used before, mapped to their drawn icon. */
private val bySymbol = mapOf(
    "▶" to Glyph.PLAY, "⧉" to Glyph.COPY, "✎" to Glyph.EDIT,
    "‹" to Glyph.BACK, "›" to Glyph.NEXT, "✕" to Glyph.CLOSE,
    "▾" to Glyph.DOWN, "↓" to Glyph.DOWN, "↑" to Glyph.UP, "⌕" to Glyph.SEARCH, "+" to Glyph.PLUS,
)

fun glyphOf(symbol: String): Glyph? = bySymbol[symbol.trim()]

@Composable
fun InkIcon(glyph: Glyph, color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val u = this.size.minDimension / 24f
        val w = when (glyph) { Glyph.BACK, Glyph.NEXT, Glyph.DOWN, Glyph.UP -> 3.2f; else -> 2.4f } * u
        val line = Stroke(w, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        fun p(vararg pts: Float, close: Boolean = false) = Path().apply {
            moveTo(pts[0] * u, pts[1] * u)
            var i = 2
            while (i < pts.size) { lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }
            if (close) close()
        }
        fun DrawScope.ln(vararg pts: Float, close: Boolean = false) = drawPath(p(*pts, close = close), color, style = line)
        when (glyph) {
            Glyph.PLAY -> drawPath(p(7f, 4.5f, 19.5f, 12f, 7f, 19.5f, close = true), color)
            Glyph.COPY -> { ln(9f, 9f, 20f, 9f, 20f, 20f, 9f, 20f, close = true); ln(4f, 15f, 4f, 4f, 15f, 4f) }
            Glyph.EDIT -> { ln(4f, 20f, 5f, 15f, 15.5f, 4.5f, 19.5f, 8.5f, 9f, 19f, close = true); ln(13f, 7f, 17f, 11f) }
            Glyph.BACK -> ln(15f, 4.5f, 7.5f, 12f, 15f, 19.5f)
            Glyph.NEXT -> ln(9f, 4.5f, 16.5f, 12f, 9f, 19.5f)
            Glyph.CLOSE -> { ln(6f, 6f, 18f, 18f); ln(18f, 6f, 6f, 18f) }
            Glyph.DOWN -> ln(4.5f, 9f, 12f, 16.5f, 19.5f, 9f)
            Glyph.UP -> ln(4.5f, 15f, 12f, 7.5f, 19.5f, 15f)
            Glyph.SEARCH -> { drawCircle(color, 6f * u, Offset(10f * u, 10f * u), style = line); ln(14.5f, 14.5f, 20f, 20f) }
            Glyph.PLUS -> { ln(12f, 4.5f, 12f, 19.5f); ln(4.5f, 12f, 19.5f, 12f) }
            // Into the tray, and up out of it.
            Glyph.IMPORT -> { ln(12f, 3f, 12f, 14f); ln(7.5f, 9.5f, 12f, 14f, 16.5f, 9.5f); ln(4f, 15f, 4f, 20f, 20f, 20f, 20f, 15f) }
            Glyph.EXPORT -> { ln(12f, 15f, 12f, 4f); ln(7.5f, 8.5f, 12f, 4f, 16.5f, 8.5f); ln(4f, 15f, 4f, 20f, 20f, 20f, 20f, 15f) }
            // Tab icons, after Flaticon's Uicons set (gym, calendar, chart-histogram, muscle,
            // settings-sliders), redrawn in the app's square-capped ink.
            Glyph.LOG -> {
                ln(8f, 12f, 16f, 12f)
                ln(5f, 6.5f, 8f, 6.5f, 8f, 17.5f, 5f, 17.5f, close = true)
                ln(16f, 6.5f, 19f, 6.5f, 19f, 17.5f, 16f, 17.5f, close = true)
                ln(2.5f, 9.5f, 5f, 9.5f, 5f, 14.5f, 2.5f, 14.5f, close = true)
                ln(19f, 9.5f, 21.5f, 9.5f, 21.5f, 14.5f, 19f, 14.5f, close = true)
            }
            Glyph.CAL -> {
                ln(4f, 5.5f, 20f, 5.5f, 20f, 20f, 4f, 20f, close = true); ln(4f, 10f, 20f, 10f); ln(9f, 3f, 9f, 7f); ln(15f, 3f, 15f, 7f)
                for (x in listOf(8f, 12f, 16f)) for (y in listOf(13.5f, 16.8f)) drawRect(color, Offset((x - 1.1f) * u, (y - 1.1f) * u), Size(2.2f * u, 2.2f * u))
            }
            Glyph.STATS -> {
                ln(4f, 3.5f, 4f, 20f, 20.5f, 20f)
                ln(9f, 17f, 9f, 14f); ln(13.5f, 17f, 13.5f, 12f); ln(18f, 17f, 18f, 13f)
                ln(8f, 9f, 12f, 6f, 15f, 8f, 20f, 3.5f)
            }
            // A flexed arm: fist up top, forearm down to the elbow, biceps peaked over the upper arm.
            Glyph.BODY -> {
                drawPath(Path().apply {
                    moveTo(6f * u, 4f * u); lineTo(11f * u, 4f * u); lineTo(11f * u, 8f * u)
                    quadraticTo(9f * u, 10f * u, 9f * u, 13f * u)
                    cubicTo(10f * u, 8.5f * u, 17f * u, 8f * u, 19.5f * u, 12f * u)
                    lineTo(20f * u, 16.5f * u)
                    quadraticTo(20f * u, 20f * u, 16f * u, 20f * u)
                    lineTo(8f * u, 20f * u)
                    quadraticTo(4f * u, 20f * u, 4f * u, 16f * u)
                    lineTo(5f * u, 8f * u); close()
                }, color, style = line)
                drawPath(Path().apply { moveTo(12.5f * u, 15f * u); quadraticTo(14.5f * u, 13f * u, 16.5f * u, 14.5f * u) }, color, style = Stroke(w * 0.8f, cap = StrokeCap.Round))
            }
            // Three slider tracks with their knobs at different stops.
            Glyph.SYS -> {
                ln(4f, 6f, 20f, 6f); ln(4f, 12f, 20f, 12f); ln(4f, 18f, 20f, 18f)
                for ((x, y) in listOf(9f to 6f, 15.5f to 12f, 7.5f to 18f)) {
                    drawRect(color, Offset((x - 2.3f) * u, (y - 2.6f) * u), Size(4.6f * u, 5.2f * u))
                }
            }
        }
    }
}

/**
 * Text that may start or end with one of the old symbols ("▶ START", "NEXT: SQUAT ›", "✎"):
 * the symbol is drawn as an [InkIcon] sized to the text, the words stay as text.
 */
@Composable
fun GlyphText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
) {
    val lead = text.substringBefore(' ').let { glyphOf(it) }?.takeIf { text.isNotBlank() }
    val trail = if (lead == null && text.contains(' ')) glyphOf(text.substringAfterLast(' ')) else null
    val whole = if (!text.contains(' ')) glyphOf(text) else null
    val px = with(LocalDensity.current) { style.fontSize.toDp() }
    val iconSize = px * 1.05f
    val color = style.color
    when {
        whole != null -> InkIcon(whole, color, px * 1.3f, modifier)
        lead == null && trail == null -> Text(text, style = style, modifier = modifier, maxLines = maxLines, overflow = overflow, textAlign = textAlign)
        else -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            if (lead != null) { InkIcon(lead, color, iconSize); Spacer(Modifier.width(iconSize * 0.45f)) }
            val words = if (lead != null) text.substringAfter(' ').trimStart() else text.substringBeforeLast(' ').trimEnd()
            Text(words, style = style, maxLines = maxLines, overflow = overflow, modifier = Modifier.weight(1f, fill = false))
            if (trail != null) { Spacer(Modifier.width(iconSize * 0.4f)); InkIcon(trail, color, iconSize) }
        }
    }
}
