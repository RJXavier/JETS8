package com.rjxavier.jets8.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.onColor
import kotlin.math.roundToInt

// ───────────────────────── textures

/** Cream paper with a fine halftone dot pattern. Drawn as one tiled shader, so it's cheap. */
fun Modifier.halftone(paper: Color = Punk.Paper, dot: Color = Punk.Ink.copy(alpha = 0.10f), spacing: Dp = 6.dp): Modifier =
    drawWithCache {
        val n = spacing.toPx().roundToInt().coerceAtLeast(3)
        val tile = ImageBitmap(n, n)
        androidx.compose.ui.graphics.Canvas(tile).drawCircle(
            Offset(n / 2f, n / 2f), 1.dp.toPx(), Paint().apply { color = dot; isAntiAlias = true },
        )
        val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        onDrawBehind {
            drawRect(paper)
            drawRect(brush)
        }
    }

/** Diagonal yellow/black hazard tape. */
fun Modifier.hazard(a: Color = Punk.Yellow, b: Color = Punk.Ink, stripe: Dp = 7.dp): Modifier = drawBehind {
    drawRect(a)
    val s = stripe.toPx()
    val h = size.height
    clipRect {
        var x = -h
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
    shadow: Color = Punk.Ink,
    offset: Dp = 2.dp,
    border: Dp = 1.5.dp,
    shape: Shape = RectangleShape,
): Modifier = this
    .padding(end = offset, bottom = offset)
    .drawBehind {
        val o = offset.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        if (o > 0f) translate(o, o) { drawOutline(outline, shadow) }
        drawOutline(outline, fill)
    }
    .border(border, Punk.Ink, shape)

/** Dashed ink outline with no fill, used for collapsed cards. */
fun Modifier.dashedBorder(width: Dp = 1.5.dp, color: Color = Punk.Ink.copy(alpha = 0.5f)): Modifier = drawBehind {
    val w = width.toPx()
    drawRect(color, topLeft = Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))))
}

/** Black LED board surface. */
fun Modifier.ledBoard(): Modifier = background(Punk.Ink).border(1.5.dp, Punk.Ink)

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
    animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "underline").value

// ───────────────────────── small pieces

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
    Text("★", style = T.head.copy(color = Punk.Red, fontSize = size.sp, shadow = Shadow(Punk.Ink.copy(alpha = 0.6f), Offset(1f, 1f), 0f)))
}

/** Letter-spaced section caption above a card, with optional trailing text. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null, color: Color = Punk.Faint, onTrailing: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = T.caps.copy(color = color), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Text(
                trailing, style = T.tiny.copy(color = Punk.Faint),
                modifier = if (onTrailing != null) Modifier.clickable(onClick = onTrailing) else Modifier,
            )
        }
    }
}

// ───────────────────────── layout pieces

/**
 * Sleek card: white, thin ink outline, 2dp hard shadow. An optional header row has a colour
 * swatch, the title and trailing content, with a hairline under it. [dashed] draws a quiet
 * dashed outline instead (used for collapsed cards).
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
    Column(modifier.fillMaxWidth().then(surface).animateContentSize(tween(180))) {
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

/**
 * Header band for the main tabs: halftone paper with the JETS8 logo, the section name and
 * a Japanese label, optional extra content (date or month navigation), and a red rule.
 */
@Composable
fun AppHeader(section: String?, jp: String, content: (@Composable ColumnScope.() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().halftone()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = if (content != null) 2.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Logo()
            Spacer(Modifier.weight(1f))
            if (section != null) {
                Text(section.uppercase(), style = T.title)
                Spacer(Modifier.width(6.dp))
            }
            Text(jp, style = T.jp.copy(color = Punk.Faint, fontSize = 12.sp))
        }
        content?.invoke(this)
        InkLine(3.dp, Punk.Red)
    }
}

@Composable
fun Logo(fontSize: Int = 15) {
    Box(Modifier.background(Punk.Ink).padding(horizontal = 6.dp)) {
        Text("JETS8", style = T.display.copy(color = Punk.Screen, fontSize = fontSize.sp))
    }
}

/** "‹  kicker / TITLE  ›" navigation used in header bands for the day or the month. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderNav(
    kicker: String,
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    nextEnabled: Boolean = true,
    kickerColor: Color = Punk.Red,
    onTitleClick: (() -> Unit)? = null,
    onTitleLongClick: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Arrow("‹", true, onPrev)
        Column(
            Modifier.weight(1f).then(
                if (onTitleClick != null || onTitleLongClick != null)
                    Modifier.combinedClickable(onClick = { onTitleClick?.invoke() }, onLongClick = onTitleLongClick)
                else Modifier,
            ).padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(kicker.uppercase(), style = T.caps.copy(color = kickerColor), maxLines = 1)
            Text(title.uppercase(), style = T.display.copy(fontSize = 19.sp), maxLines = 1)
        }
        Arrow("›", nextEnabled, onNext)
    }
}

@Composable
private fun Arrow(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(Ctl.Height).alpha(if (enabled) 1f else 0.25f).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.display.copy(fontSize = 20.sp)) }
}

/** Header for pushed (non-tab) screens, with optional underline tabs. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().background(Punk.Screen)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) Arrow("‹", true, onBack) else Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), style = T.head, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle.uppercase(), style = T.caps, maxLines = 1)
            }
            actions()
        }
        below?.invoke(this)
        InkLine()
    }
}

/** Equal-width text tabs with a slanted red underline on the selected one. */
@Composable
fun UnderlineTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Hairline()
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, t ->
                Box(
                    Modifier.weight(1f).height(Ctl.Height).clickable { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.fillMaxHeight().slantUnderline(underlineProgress(i == selected)).padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(t, style = T.chip.copy(color = if (i == selected) Punk.Ink else Punk.Faint), maxLines = 1) }
                }
            }
        }
    }
}

// ───────────────────────── controls

/** Standard control sizes, so every interactive box lines up. */
object Ctl {
    /** Buttons, steppers, text fields and header arrows. */
    val Height = 48.dp
    /** Segmented toggles, choice chips and text chips. */
    val Small = 36.dp
    /** The − and + keys on a stepper. */
    val Key = 44.dp
}

enum class BtnStyle { PRIMARY, SECONDARY, DANGER }

/**
 * Cel-shaded button: red for the main action, white for secondary, and a hazard-edged
 * white button for destructive actions. Pressing it pushes it down into its shadow.
 */
@Composable
fun PunkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.PRIMARY,
    enabled: Boolean = true,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    // The button sinks into its shadow while pressed.
    val o by animateDpAsState(if (pressed || !enabled) 0.dp else 2.dp, tween(70), label = "press")
    val base = modifier
        .alpha(if (enabled) 1f else 0.45f)
        .padding(start = 2.dp - o, top = 2.dp - o)
    val click = Modifier.clickable(src, indication = null, enabled = enabled, onClick = onClick)
    if (style == BtnStyle.DANGER) {
        Column(base.inked(offset = o).then(click).height(Ctl.Height)) {
            Box(Modifier.fillMaxWidth().height(6.dp).hazard(stripe = 6.dp))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(text.uppercase(), style = T.button.copy(color = Punk.Red), maxLines = 1)
            }
        }
        return
    }
    val fill = if (style == BtnStyle.PRIMARY) Punk.Red else Punk.Card
    val fg = if (style == BtnStyle.PRIMARY) Punk.White else Punk.Ink
    Box(
        base.inked(fill = fill, offset = o).then(click).height(Ctl.Height).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = T.button.copy(color = fg), maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Plain text action (no box), e.g. "+ note" or a header "+". */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: TextStyle = T.label, color: Color = Punk.Muted) {
    Box(
        modifier.heightIn(min = Ctl.Height).clickable(onClick = onClick).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = style.copy(color = color)) }
}

/** Horizontally scrolling text chips; the selected one gets the slanted red underline. */
@Composable
fun ChipRow(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEachIndexed { i, o ->
            Box(
                Modifier
                    .height(Ctl.Small)
                    .clickable { onSelect(i) }
                    .slantUnderline(underlineProgress(i == selected))
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.chip.copy(color = if (i == selected) Punk.Ink else Punk.Faint), maxLines = 1) }
        }
    }
}

/** Boxed choice chip for pickers in dialogs. Selected is black with yellow text (or [selBg]). */
@Composable
fun BoxChip(text: String, selected: Boolean, onClick: () -> Unit, selBg: Color = Punk.Ink, selFg: Color = Punk.Yellow) {
    Box(
        Modifier
            .height(Ctl.Small)
            .widthIn(min = 56.dp)
            .background(if (selected) selBg else Punk.Card)
            .border(1.5.dp, Punk.Ink)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.chip.copy(color = if (selected) selFg else Punk.Ink), maxLines = 1) }
}

/** Joined segmented toggle, e.g. KG | LB. It fills the width it's given; every segment is the same size. */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().height(Ctl.Small).border(1.5.dp, Punk.Ink)) {
        options.forEachIndexed { i, o ->
            if (i > 0) Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (i == selected) Punk.Ink else Punk.Card)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.chip.copy(color = if (i == selected) Punk.Yellow else Punk.Ink), maxLines = 1) }
        }
    }
}

/** Underlined text field (search, names), or a boxed black LED field for numbers. */
@Composable
fun PunkField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    center: Boolean = false,
    led: Boolean = false,
    big: Boolean = false,
) {
    val style = (if (led) T.led.copy(fontSize = if (big) 26.sp else 20.sp) else T.body).copy(
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(if (led) Punk.Led else Punk.Red),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (led) Modifier.fillMaxHeight().background(Punk.Ink).padding(horizontal = 6.dp)
                        else Modifier.heightIn(min = Ctl.Height).drawBehind {
                            val w = 1.5.dp.toPx()
                            drawLine(Punk.Ink, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
                        },
                    ),
                contentAlignment = if (center) Alignment.Center else Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = if (led) Punk.Led.copy(alpha = 0.35f) else Punk.Faint))
                inner()
            }
        },
    )
}

/** Compact LED stepper: a small caption, then [− | value | +] in one framed bar. */
@Composable
fun Stepper(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    placeholder: String = "0",
) {
    Column(modifier) {
        if (label.isNotEmpty()) {
            Text(label.uppercase(), style = T.caps)
            Spacer(Modifier.height(3.dp))
        }
        Row(Modifier.fillMaxWidth().inked(fill = Punk.Ink).height(Ctl.Height)) {
            StepKey("−", onMinus)
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            PunkField(
                value, onValueChange, Modifier.weight(1f).fillMaxHeight(),
                placeholder = placeholder, keyboardType = keyboardType, center = true, led = true, big = true,
            )
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            StepKey("+", onPlus)
        }
    }
}

@Composable
private fun StepKey(text: String, onClick: () -> Unit) {
    Box(
        Modifier.width(Ctl.Key).fillMaxHeight().background(Punk.Card).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.head) }
}

/** One-line black LED strip, e.g. "2 EX · 5 SETS · 770 KG". */
@Composable
fun LedStrip(text: String, modifier: Modifier = Modifier, fontSize: Int = 15) {
    Box(modifier.background(Punk.Ink).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(text.uppercase(), style = T.led.copy(fontSize = fontSize.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Plain headline number with a caption above and an optional coloured line below. */
@Composable
fun BigStat(label: String, value: String, modifier: Modifier = Modifier, sub: String? = null, subColor: Color = Punk.Faint, size: Int = 22) {
    Column(modifier) {
        Text(label.uppercase(), style = T.caps, maxLines = 1)
        Text(value, style = T.display.copy(fontSize = size.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = T.tiny.copy(color = subColor), maxLines = 1)
    }
}

/** Two-column settings-style row: label on the left, control on the right. */
@Composable
fun KeyValueRow(label: String, onClick: (() -> Unit)? = null, value: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Ctl.Height).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = T.body, modifier = Modifier.weight(1f))
        value()
    }
}

/** A setting with its label on top and a full-width segmented toggle underneath. */
@Composable
fun ToggleRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, style = T.body)
        Spacer(Modifier.height(6.dp))
        Segmented(options, selected, onSelect = onSelect)
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.tiny.copy(color = Punk.Faint), modifier = modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Sticker(title.uppercase(), Punk.Red, style = T.head)
        Spacer(Modifier.height(12.dp))
        Text(message, style = T.label, textAlign = TextAlign.Center)
    }
}

// ───────────────────────── dialogs

@Composable
fun PunkDialog(
    title: String,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().inked(fill = Punk.Screen, offset = 4.dp)) {
            Column(Modifier.fillMaxWidth().halftone().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(title.uppercase(), style = T.head)
            }
            InkLine(3.dp, Punk.Red)
            Column(
                Modifier
                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(16.dp),
            ) { content() }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "DELETE",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PunkDialog(title, onDismiss) {
        Text(message, style = T.body)
        Spacer(Modifier.height(18.dp))
        Row {
            PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton(confirmText, onConfirm, Modifier.weight(1f))
        }
    }
}
