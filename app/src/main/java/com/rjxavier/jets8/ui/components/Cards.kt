package com.rjxavier.jets8.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T

/**
 * Sleek card: white (or dark at night), thin ink outline, 2dp hard shadow. An optional header
 * row has a colour swatch, the title and trailing content, with a hairline under it. [dashed]
 * draws a quiet dashed outline instead (used for collapsed cards).
 */
@Composable
fun PunkCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    dot: Color? = null,
    dim: Boolean = false,
    dashed: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = when {
        dashed -> Modifier.padding(end = 2.dp, bottom = 2.dp).dashedBorder()
        else -> Modifier.inked(fill = if (dim) Punk.PaperDim else Punk.Card, offset = if (dim) 0.dp else 2.dp)
    }
    Column(modifier.fillMaxWidth().then(surface).animateContentSize(Motion.short())) {
        if (title != null || trailing != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (dot != null) { Dot(dot); Spacer(Modifier.width(8.dp)) }
                Text(
                    title?.uppercase().orEmpty(), style = T.title.copy(color = if (dashed) Punk.Muted else Punk.Ink),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                trailing?.invoke(this)
            }
            if (!dashed) Hairline()
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { content() }
    }
}

/** One column of a [HeadlineStrip]: caption, big number, unit, and a small coloured note. */
data class HeadlineCell(
    val label: String,
    val value: String,
    val unit: String,
    val note: String = "",
    val noteColor: Color = Color.Unspecified,
    val valueColor: Color = Color.Unspecified,
)

/**
 * The headline card used at the top of Stats, Body, Calendar, Records and the exercise graphs:
 * equal columns on one card, split by hairlines, so the numbers line up and have room to
 * breathe. Numbers roll up into place when they change.
 */
@Composable
fun HeadlineStrip(vararg cells: HeadlineCell, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().inked().height(IntrinsicSize.Min)) {
        cells.forEachIndexed { i, c ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Punk.Hair))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp)) {
                Text(c.label, style = T.caps, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                AnimatedContent(
                    targetState = c.value,
                    transitionSpec = {
                        (slideInVertically(Motion.medium()) { it / 2 } + fadeIn(Motion.medium()))
                            .togetherWith(slideOutVertically(Motion.quick()) { -it / 2 } + fadeOut(Motion.quick()))
                    },
                    label = "headline",
                ) { v ->
                    val color = if (c.valueColor == Color.Unspecified) Punk.Ink else c.valueColor
                    Text(v, style = T.headline.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(c.unit, style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.note.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    val color = if (c.noteColor == Color.Unspecified) Punk.Muted else c.noteColor
                    Text(c.note, style = T.tiny.copy(color = color, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
