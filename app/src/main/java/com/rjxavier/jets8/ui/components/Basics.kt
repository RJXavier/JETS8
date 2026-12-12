package com.rjxavier.jets8.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onColor
import com.rjxavier.jets8.ui.theme.onPage

/** Page layout: one side margin and one gap between cards, on every screen. */
object Page {
    val Margin = 12.dp
    val Gap = 10.dp
}

/** Standard control sizes, so every interactive box lines up. */
object Ctl {
    /** Buttons, steppers, text fields and header arrows. */
    val Height = 48.dp
    /** Segmented toggles, choice chips, text chips and the rest-bar buttons. */
    val Small = 36.dp
    /** The − and + keys on a stepper. */
    val Key = 44.dp
}

/** Hairline between rows inside a card. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Punk.Hair))
}

@Composable
fun InkLine(thickness: Dp = 1.5.dp, color: Color = Punk.Ink) {
    Box(Modifier.fillMaxWidth().height(thickness).background(color))
}

/** A label sticker. */
@Composable
fun Sticker(
    text: String,
    bg: Color,
    modifier: Modifier = Modifier,
    fg: Color = onColor(bg),
    style: TextStyle = T.chip,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier
            .background(bg)
            .border(1.5.dp, Punk.Ink)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) { GlyphText(text, style.copy(color = fg), overflow = TextOverflow.Ellipsis) }
}

/** Small square swatch, used for category colours. */
@Composable
fun Dot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).background(color).border(1.5.dp, Punk.Ink))
}

/**
 * The all-time-best marker: a small red PR sticker. [stamp] slaps it down oversized and turned
 * when the record is set, then it settles level.
 */
@Composable
fun Star(size: Int = 14, stamp: Boolean = false) {
    val scale = remember { Animatable(if (stamp) 1.8f else 1f) }
    if (stamp) LaunchedEffect(Unit) { scale.animateTo(1f, Motion.pop()) }
    Box(
        Modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value; rotationZ = (scale.value - 1f) * -16f }
            .background(Punk.Red)
            .border(1.5.dp, Punk.Ink)
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = "Personal record" },
    ) { Text("PR", style = T.chip.copy(color = Punk.White, fontSize = (size * 0.68f).sp), modifier = Modifier.clearAndSetSemantics { }) }
}

/** A small black LED chip for totals, e.g. "2800 KG · 20 REPS". Rolls changed digits. */
@Composable
fun LedChip(text: String, modifier: Modifier = Modifier, fontSize: Int = 12) {
    // At night black-on-black loses the chip, so it gets a cream edge.
    Box(modifier.background(Punk.LedBg).then(if (Punk.isNight) Modifier.border(1.dp, Punk.Ink.copy(alpha = 0.6f)) else Modifier).padding(horizontal = 6.dp, vertical = 1.dp)) {
        RollingText(text.uppercase(), T.led.copy(fontSize = fontSize.sp))
    }
}

/** Several LED readouts as one slim full-width strip, split by thin rules. */
@Composable
fun LedStrip(parts: List<String>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).background(Punk.LedBg)
            .then(if (Punk.isNight) Modifier.border(1.dp, Punk.Ink.copy(alpha = 0.6f)) else Modifier)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        parts.forEachIndexed { i, p ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 5.dp).background(Punk.Yellow.copy(alpha = 0.3f)))
            // Sections share the strip by text length, so "3 MIN CARDIO" gets more room than "4 EX".
            Box(Modifier.weight(p.length.coerceAtLeast(4).toFloat()).padding(horizontal = 4.dp, vertical = 3.dp), contentAlignment = Alignment.Center) {
                RollingText(p.uppercase(), T.led.copy(fontSize = 13.sp), Modifier.ticker())
            }
        }
    }
}

/**
 * A change beside its number, built like the tiles around it: a flat ink-edged chip with a
 * coloured arrow key (green better, red worse) and the figure in ink. [color] is the fill.
 */
@Composable
fun DeltaSticker(text: String, color: Color, modifier: Modifier = Modifier) {
    if (color == Color.Unspecified || color == Punk.Muted || color == Punk.Ink || color == Punk.Faint) {
        Text(text, style = T.tiny.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), modifier = modifier)
        return
    }
    // The bright category green fails AA under white (3.3:1), so "better" uses the deep green.
    val fill = if (color == Punk.Green) Color(0xFF157A43) else color
    val t = text.trim()
    val up = when { t.startsWith("▲") || t.startsWith("+") -> true; t.startsWith("▼") || t.startsWith("-") || t.startsWith("−") -> false; else -> null }
    val figure = if (up != null) t.drop(1).trimStart() else t
    Row(
        modifier.height(IntrinsicSize.Min).background(Punk.Card).border(1.5.dp, Punk.Ink)
            .semantics(mergeDescendants = true) { contentDescription = (if (up == true) "up " else if (up == false) "down " else "") + figure },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (up != null) {
            Box(Modifier.fillMaxHeight().width(18.dp).background(fill), contentAlignment = Alignment.Center) {
                InkIcon(if (up) Glyph.UP else Glyph.DOWN, Punk.White, 11.dp)
            }
            Box(Modifier.fillMaxHeight().width(1.5.dp).background(Punk.Ink))
        }
        Text(figure, style = T.chip.copy(color = if (up == null) fill else Punk.Ink), maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp).clearAndSetSemantics { })
    }
}

/** A warning: a yellow callout with an ink border and a ! key. Red text stays for numbers that went down. */
@Composable
fun Callout(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().background(Punk.Yellow).border(1.5.dp, Punk.Ink).padding(8.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(18.dp).background(Punk.Black), contentAlignment = Alignment.Center) {
            Text("!", style = T.chip.copy(color = Punk.Yellow), modifier = Modifier.clearAndSetSemantics { })
        }
        Spacer(Modifier.width(8.dp))
        Text(text, style = T.label.copy(color = Punk.Black))
    }
}

/** A category's colour as a short upright bar, matching the spine on exercise cards. */
@Composable
fun CategoryBar(color: Color, height: Dp = 20.dp) {
    Box(Modifier.size(width = 6.dp, height = height).background(color).border(1.5.dp, Punk.Ink))
}

/** Letter-spaced section caption above a card, with optional trailing text. */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    color: Color = Punk.Muted,
    onTrailing: (() -> Unit)? = null,
    /** Totals shown as an LED chip on the right, e.g. "2800 KG · 20 REPS". */
    led: String? = null,
) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = T.caps.copy(color = color).onPage(), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Text(
                trailing, style = T.tiny.copy(color = Punk.Muted).onPage(),
                modifier = if (onTrailing != null) Modifier.clickable(onClick = onTrailing) else Modifier,
            )
        }
        if (led != null) LedChip(led)
    }
}

/** Caption above a field or group, always with the same gap below. Pass [onPage] when it sits on the page. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, onPage: Boolean = false) {
    Text(text.uppercase(), style = if (onPage) T.caps.onPage() else T.caps, modifier = modifier.padding(bottom = 6.dp))
}

/** The one-line "nothing here" message used inside cards. */
@Composable
fun EmptyLine(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.label, modifier = modifier.padding(vertical = 8.dp))
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.tiny.copy(color = Punk.Muted).onPage(), modifier = modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

/**
 * Help lines that disappear for good once you've done what they describe (tapped a set to edit
 * it, say). Kept in settings so they stay gone.
 */
object Hints {
    const val EDIT_SET = "edit_set"
    const val LOG_CARD = "log_card"
    const val CAL_DAY = "cal_day"
    const val CHART = "chart"
    const val AUTO_REST = "auto_rest"

    val done = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())
    private var persist: (Set<String>) -> Unit = {}

    fun bind(initial: Set<String>, save: (Set<String>) -> Unit) { done.value = initial; persist = save }

    /** Marks [id] as learned; its hint won't show again. */
    fun used(id: String) {
        if (id in done.value) return
        done.value = done.value + id
        persist(done.value)
    }
}

/** [Hint] until [id] has been [Hints.used]. */
@Composable
fun OnceHint(id: String, text: String, modifier: Modifier = Modifier) {
    val done by Hints.done.collectAsState()
    if (id !in done) Hint(text, modifier)
}

/** Whole-screen "nothing here yet" message with a red sticker title. */
@Composable
fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Sticker(title.uppercase(), Punk.Red, style = T.head)
        Spacer(Modifier.height(12.dp))
        Text(message, style = T.label.onPage(), textAlign = TextAlign.Center)
    }
}
