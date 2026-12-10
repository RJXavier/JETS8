package com.rjxavier.jets8.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.delay

/**
 * Sleek card: white (or dark at night), ink outline, hard shadow. An optional header row has a
 * colour swatch, the title and trailing content, with a hairline under it.
 * - [dashed]: a quiet dashed outline (to-do cards from a routine).
 * - [dim]: an "idea" card (suggested NEXT, previous session): dashed ink outline on the page,
 *   no shadow, so it reads as something you can take rather than something logged.
 * - [spine]: a category colour bar down the left edge instead of a dot.
 */
@Composable
fun PunkCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    dot: Color? = null,
    dim: Boolean = false,
    dashed: Boolean = false,
    spine: Color? = null,
    /** A small line under the title, e.g. the category name. */
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = when {
        dashed -> Modifier.padding(end = 4.dp, bottom = 4.dp).dashedBorder()
        dim -> Modifier.padding(end = 4.dp, bottom = 4.dp).background(Punk.PaperDim).dashedBorder(color = Punk.Ink)
        else -> Modifier.inked(fill = Punk.Card, offset = 4.dp)
    }
    Row(modifier.fillMaxWidth().then(surface).height(IntrinsicSize.Min)) {
        if (spine != null) Box(Modifier.width(7.dp).fillMaxHeight().background(spine).drawBehind {
            drawRect(Punk.Ink, androidx.compose.ui.geometry.Offset(size.width - 1.5.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(1.5.dp.toPx(), size.height))
        })
        Column(Modifier.weight(1f).animateContentSize(Motion.short())) {
            if (title != null || trailing != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (dot != null) { Dot(dot); Spacer(Modifier.width(8.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(
                            title?.uppercase().orEmpty(), style = T.title.copy(color = if (dashed) Punk.Muted else Punk.Ink),
                            // Long names wrap rather than scroll: a marquee here left a day's cards
                            // blank after a day change until the next touch.
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle != null) Text(subtitle, style = T.tiny.copy(color = Punk.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    trailing?.invoke(this)
                }
                if (!dashed && !dim) Hairline()
            }
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { content() }
        }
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

/** How a [HeadlineStrip] arrives: [COUNT] counts numbers up and pops the notes; [FLIP] flips tiles down one by one. */
enum class Entrance { NONE, COUNT, FLIP }

/**
 * The headline card used at the top of Stats, Body, Calendar, Records and the exercise graphs:
 * equal columns on one card, split by hairlines, so the numbers line up and have room to
 * breathe. Numbers roll up into place when they change.
 */
@Composable
fun HeadlineStrip(vararg cells: HeadlineCell, modifier: Modifier = Modifier, entrance: Entrance = Entrance.NONE) {
    Row(modifier.fillMaxWidth().inked().height(IntrinsicSize.Min)) {
        cells.forEachIndexed { i, c ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Punk.Hair))
            val flip = remember { Animatable(if (entrance == Entrance.FLIP) -90f else 0f) }
            if (entrance == Entrance.FLIP) LaunchedEffect(Unit) { delay(i * 100L); flip.animateTo(0f, Motion.slap()) }
            Column(
                Modifier
                    .weight(1f)
                    .graphicsLayer {
                        rotationX = flip.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        cameraDistance = 12f * density
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Text(c.label, style = T.caps, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                val color = if (c.valueColor == Color.Unspecified) Punk.Ink else c.valueColor
                if (entrance == Entrance.COUNT) {
                    Text(countUp(c.value, delayMs = i * Motion.STAGGER), style = T.headline.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    AnimatedContent(
                        targetState = c.value,
                        transitionSpec = {
                            (slideInVertically(Motion.medium()) { it / 2 } + fadeIn(Motion.medium()))
                                .togetherWith(slideOutVertically(Motion.quick()) { -it / 2 } + fadeOut(Motion.quick()))
                        },
                        label = "headline",
                    ) { v ->
                        Text(v, style = T.headline.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(c.unit, style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.note.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    val noteColor = if (c.noteColor == Color.Unspecified) Punk.Muted else c.noteColor
                    // With a count-up, the change note pops in once the number has landed.
                    val pop = remember { Animatable(if (entrance == Entrance.COUNT) 0f else 1f) }
                    if (entrance == Entrance.COUNT) LaunchedEffect(Unit) { delay(Motion.COUNT_UP.toLong() + i * Motion.STAGGER); pop.animateTo(1f, Motion.pop()) }
                    if (noteColor == Punk.GreenText || noteColor == Punk.RedText) DeltaSticker(
                        c.note, if (noteColor == Punk.GreenText) Punk.Green else Punk.Red,
                        Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f); transformOrigin = TransformOrigin(0f, 0.5f) },
                    ) else Text(
                        c.note, style = T.tiny.copy(color = noteColor, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f); transformOrigin = TransformOrigin(0f, 0.5f) },
                    )
                }
            }
        }
    }
}

/** One section of a [SectionedTile]. [progress] (0..1) draws a thin bar under the number. */
class TileCell(
    val label: String,
    val value: String,
    val unit: String = "",
    val note: String = "",
    val noteColor: Color = Color.Unspecified,
    val weight: Float = 1f,
    val dark: Boolean = false,
    val progress: Float? = null,
    val onClickLabel: String? = null,
    val onClick: (() -> Unit)? = null,
)

/**
 * Several numbers in one inked tile, split into sections by ink rules: each list in [rows] is a
 * row of sections. The first section of a multi-row tile is the lead and gets the biggest number.
 */
@Composable
fun SectionedTile(rows: List<List<TileCell>>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().inked()) {
        rows.forEachIndexed { r, row ->
            if (r > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(Punk.Ink))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.forEachIndexed { i, c ->
                    if (i > 0) Box(Modifier.width(2.dp).fillMaxHeight().background(Punk.Ink))
                    TileSection(c, lead = r == 0 && i == 0 && rows.size > 1, delayMs = (r * 2 + i) * Motion.STAGGER, Modifier.weight(c.weight).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun TileSection(c: TileCell, lead: Boolean, delayMs: Int, modifier: Modifier) {
    // Dark sections follow the streak tile: indigo with yellow by day, yellow with ink at night.
    val night = Punk.isNight
    val fill = if (c.dark) (if (night) Punk.Yellow else Punk.Sel) else Color.Transparent
    val fg = if (c.dark) (if (night) Punk.Black else Punk.Yellow) else Punk.Ink
    val sub = if (c.dark) (if (night) Color(0xFF3A3520) else Color(0xFFC9C2E6)) else Punk.Muted
    Column(
        modifier
            .background(fill)
            .then(if (c.onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = c.onClickLabel, onClick = c.onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(c.label, style = T.caps.copy(color = sub), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.ticker())
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            // A number never scrolls or clips: it steps down in size until it fits its section.
            var size by remember(c.value) { mutableStateOf(if (lead) 32f else 22f) }
            Text(
                countUp(c.value, delayMs = delayMs), style = T.headline.copy(color = fg, fontSize = size.sp), maxLines = 1, softWrap = false,
                onTextLayout = { if (it.hasVisualOverflow && size > 12f) size -= 2f },
            )
            if (c.unit.isNotEmpty()) Text(" ${c.unit}", style = T.tiny.copy(color = sub), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = if (lead) 6.dp else 3.dp))
        }
        if (c.progress != null) {
            Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(6.dp).background(sub.copy(alpha = 0.35f))) {
                Box(Modifier.fillMaxWidth(c.progress.coerceIn(0f, 1f)).fillMaxHeight().background(if (c.dark) fg else Punk.Red))
            }
        }
        if (c.note.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            if (!c.dark && (c.noteColor == Punk.GreenText || c.noteColor == Punk.RedText)) {
                DeltaSticker(c.note, if (c.noteColor == Punk.GreenText) Punk.Green else Punk.Red)
            } else {
                Text(c.note, style = T.tiny.copy(color = if (c.noteColor == Color.Unspecified || c.dark) sub else c.noteColor, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.ticker())
            }
        }
    }
}
