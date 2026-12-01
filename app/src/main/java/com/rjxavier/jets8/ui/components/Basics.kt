package com.rjxavier.jets8.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** A label sticker. Sleek version: no tilt unless asked. */
@Composable
fun Sticker(
    text: String,
    bg: Color,
    modifier: Modifier = Modifier,
    fg: Color = onColor(bg),
    tilt: Float = 0f,
    style: TextStyle = T.chip,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier
            .rotate(tilt)
            .background(bg)
            .border(1.5.dp, Punk.Ink)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) { Text(text, style = style.copy(color = fg), maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** Small square swatch, used for category colours. */
@Composable
fun Dot(color: Color, size: Dp = 9.dp) {
    Box(Modifier.size(size).background(color).border(1.5.dp, Punk.Ink))
}

/** The all-time-best marker: a red star. */
@Composable
fun Star(size: Int = 14) {
    Text(
        "★",
        style = T.head.copy(color = Punk.Red, fontSize = size.sp, shadow = Shadow(Punk.Black.copy(alpha = 0.6f), Offset(1f, 1f), 0f)),
        modifier = Modifier.semantics { contentDescription = "All-time best" },
    )
}

/** Letter-spaced section caption above a card, with optional trailing text. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null, color: Color = Punk.Muted, onTrailing: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = T.caps.copy(color = color).onPage(), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Text(
                trailing, style = T.tiny.copy(color = Punk.Muted).onPage(),
                modifier = if (onTrailing != null) Modifier.clickable(onClick = onTrailing) else Modifier,
            )
        }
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

/** Whole-screen "nothing here yet" message with a red sticker title. */
@Composable
fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Sticker(title.uppercase(), Punk.Red, style = T.head)
        Spacer(Modifier.height(12.dp))
        Text(message, style = T.label.onPage(), textAlign = TextAlign.Center)
    }
}
