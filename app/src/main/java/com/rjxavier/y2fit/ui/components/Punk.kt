package com.rjxavier.y2fit.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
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
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.SlantShape
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.onColor
import kotlin.math.roundToInt

// ───────────────────────── textures

/** Cream paper with a fine halftone dot pattern. Drawn as one tiled shader, so it's cheap. */
fun Modifier.halftone(paper: Color = Punk.Paper, dot: Color = Punk.Ink.copy(alpha = 0.13f), spacing: Dp = 7.dp): Modifier =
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
fun Modifier.hazard(a: Color = Punk.Yellow, b: Color = Punk.Ink, stripe: Dp = 8.dp): Modifier = drawBehind {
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
 * Cel-shaded surface: flat fill, thick ink outline and a hard offset shadow (no blur).
 * Reserves [offset] of space on the end/bottom so the shadow never gets clipped.
 */
fun Modifier.inked(
    fill: Color = Punk.Card,
    shadow: Color = Punk.Ink,
    offset: Dp = 3.dp,
    border: Dp = 2.5.dp,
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

/** Black LED board surface. */
fun Modifier.ledBoard(): Modifier = background(Punk.Ink).border(2.5.dp, Punk.Ink)

// ───────────────────────── small pieces

@Composable
fun DashLine(modifier: Modifier = Modifier, color: Color = Punk.Ink.copy(alpha = 0.35f)) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(color, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
    }
}

/** Solid ink rule, used under title bars. */
@Composable
fun InkLine(thickness: Dp = 2.5.dp) {
    Box(Modifier.fillMaxWidth().height(thickness).background(Punk.Ink))
}

/** A tilted sticker label. */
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
            .border(2.dp, Punk.Ink)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) { Text(text, style = style.copy(color = fg), maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** The all-time-best marker: a red ink-outlined star. */
@Composable
fun Star(size: Int = 16) {
    Text("★", style = T.head.copy(color = Punk.Red, fontSize = size.sp, shadow = Shadow(Punk.Ink, Offset(1.5f, 1.5f), 0f)))
}

// ───────────────────────── layout pieces

/** White sticker-bomb card: ink outline, hard shadow, optional tilt and tape strip. */
@Composable
fun PunkCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    tilt: Float = 0f,
    tape: Boolean = false,
    dim: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth().rotate(tilt)) {
        Column(Modifier.fillMaxWidth().inked(fill = if (dim) Punk.PaperDim else Punk.Card).padding(12.dp)) {
            if (title != null || trailing != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title?.uppercase().orEmpty(), style = T.title,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    trailing?.invoke(this)
                }
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
        if (tape) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).rotate(-6f)
                    .size(width = 52.dp, height = 14.dp).background(Punk.Yellow.copy(alpha = 0.7f)),
            )
        }
    }
}

/** Title bar on the main tabs: the Y2FIT logo sticker, the section name and a Japanese tag. */
@Composable
fun TitleBar(section: String, jp: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Logo()
            Spacer(Modifier.weight(1f))
            Text(section.uppercase(), style = T.title)
            Spacer(Modifier.width(8.dp))
            Sticker(jp, Punk.Yellow, tilt = 4f, style = T.jp.copy(fontSize = 12.sp))
        }
        InkLine()
    }
}

@Composable
fun Logo(fontSize: Int = 20) {
    Box(Modifier.rotate(-3f).background(Punk.Ink).padding(horizontal = 7.dp)) {
        Text("Y2FIT", style = T.display.copy(color = Punk.Paper, fontSize = fontSize.sp))
    }
}

/** Header for pushed (non-tab) screens. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconBtn("‹", onClick = onBack)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), style = T.head, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle.uppercase(), style = T.tiny, maxLines = 1)
            }
            actions()
        }
        InkLine()
    }
}

/**
 * Train-station sign: red bars top and bottom, the current stop big in the middle,
 * the previous and next stops on either side.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StationSign(
    kicker: String,
    title: String,
    prevLabel: String,
    nextLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    nextEnabled: Boolean = true,
    kickerColor: Color = Punk.Red,
    onTitleClick: (() -> Unit)? = null,
    onTitleLongClick: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().inked()) {
        Box(Modifier.fillMaxWidth().height(6.dp).background(Punk.Red))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SignStop("‹", prevLabel, true, onPrev, Alignment.Start)
            Column(
                Modifier.weight(1f).then(
                    if (onTitleClick != null || onTitleLongClick != null)
                        Modifier.combinedClickable(onClick = { onTitleClick?.invoke() }, onLongClick = onTitleLongClick)
                    else Modifier,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(kicker, style = T.jp.copy(color = kickerColor, fontSize = 12.sp), maxLines = 1)
                Text(title.uppercase(), style = T.display.copy(fontSize = 16.sp), textAlign = TextAlign.Center, maxLines = 1)
            }
            SignStop("›", nextLabel, nextEnabled, onNext, Alignment.End)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).background(Punk.Red))
    }
}

@Composable
private fun SignStop(arrow: String, label: String, enabled: Boolean, onClick: () -> Unit, align: Alignment.Horizontal) {
    Column(
        Modifier.width(54.dp).alpha(if (enabled) 1f else 0.3f).clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = align,
    ) {
        Text(arrow, style = T.display.copy(fontSize = 20.sp))
        Text(label, style = T.tiny, maxLines = 2, textAlign = if (align == Alignment.Start) TextAlign.Start else TextAlign.End)
    }
}

// ───────────────────────── controls

enum class BtnStyle { PRIMARY, SECONDARY, DANGER }

/**
 * Cel-shaded button: red for the main action, white for secondary, and hazard-taped for
 * destructive actions. Pressing it pushes it down into its shadow.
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
    val o = if (pressed || !enabled) 0.dp else 3.dp
    val base = modifier
        .alpha(if (enabled) 1f else 0.45f)
        .padding(start = 3.dp - o, top = 3.dp - o)
    val click = Modifier.clickable(src, indication = null, enabled = enabled, onClick = onClick)
    if (style == BtnStyle.DANGER) {
        Box(base.inked(fill = Punk.Yellow, offset = o).hazard().then(click).padding(5.dp)) {
            Box(Modifier.fillMaxWidth().background(Punk.Paper).padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                Text(text.uppercase(), style = T.button.copy(color = Punk.Red), maxLines = 1)
            }
        }
        return
    }
    val fill = if (style == BtnStyle.PRIMARY) Punk.Red else Punk.Card
    val fg = if (style == BtnStyle.PRIMARY) Punk.White else Punk.Ink
    Box(
        base.inked(fill = fill, offset = o).then(click).padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = T.button.copy(color = fg), maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Small square cel-shaded button for −, +, ‹ and ›. */
@Composable
fun IconBtn(text: String, enabled: Boolean = true, size: Dp = 38.dp, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val o = if (pressed || !enabled) 0.dp else 3.dp
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .padding(start = 3.dp - o, top = 3.dp - o)
            .size(size + o)
            .inked(offset = o)
            .clickable(src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.display.copy(fontSize = (size.value * 0.5f).sp)) }
}

/** Angled tab / chip. Selected is black with yellow text (or a custom colour pair). */
@Composable
fun SlantTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selBg: Color = Punk.Ink,
    selFg: Color = Punk.Yellow,
) {
    val shape = SlantShape(6.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) selBg else Punk.Card)
            .border(2.dp, Punk.Ink, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.chip.copy(color = if (selected) selFg else Punk.Ink), maxLines = 1) }
}

@Composable
fun TabStrip(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEachIndexed { i, t -> SlantTab(t, i == selected, { onSelect(i) }, Modifier.weight(1f)) }
    }
}

/** A scrollable row of angled chips. [red] marks range pickers (1M/3M/…). */
@Composable
fun ChipRow(options: List<String>, selected: Int, red: Boolean = false, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, o ->
            SlantTab(
                o, i == selected, { onSelect(i) },
                selBg = if (red) Punk.Red else Punk.Ink,
                selFg = if (red) Punk.White else Punk.Yellow,
            )
        }
    }
}

/** Text field: white with an ink outline, or a black LED board with yellow dot-matrix digits. */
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
    val style = (if (led) T.led.copy(fontSize = if (big) 28.sp else 20.sp) else T.body).copy(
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
                    .background(if (led) Punk.Ink else Punk.Card)
                    .border(2.5.dp, Punk.Ink)
                    .padding(horizontal = 10.dp, vertical = if (led) 2.dp else 9.dp),
                contentAlignment = if (center) Alignment.Center else Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = if (led) Punk.Led.copy(alpha = 0.35f) else Punk.Faint))
                inner()
            }
        },
    )
}

/** − [LED value] + control for weight, reps and other numbers. */
@Composable
fun Stepper(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    keyboardType: KeyboardType = KeyboardType.Decimal,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label.uppercase(), style = T.tiny)
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBtn("−", onClick = onMinus)
            PunkField(
                value, onValueChange,
                Modifier.weight(1f).padding(horizontal = 6.dp),
                placeholder = "0", keyboardType = keyboardType, center = true, led = true, big = true,
            )
            IconBtn("+", onClick = onPlus)
        }
    }
}

/** Stat readout on a black LED board with a red hard shadow. */
@Composable
fun LedTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    subColor: Color = Punk.LedDim,
    shadow: Color = Punk.Red,
) {
    Column(modifier.inked(fill = Punk.Ink, shadow = shadow).padding(horizontal = 8.dp, vertical = 5.dp)) {
        Text(label.uppercase(), style = T.tiny.copy(color = Punk.LedDim), maxLines = 1)
        Text(value, style = T.led.copy(fontSize = 19.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = T.tiny.copy(color = subColor), maxLines = 1)
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.tiny, modifier = modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Sticker(title.uppercase(), Punk.Red, tilt = -3f, style = T.head)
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
        Column(
            Modifier
                .fillMaxWidth()
                .inked(fill = Punk.Paper, offset = 5.dp)
                .halftone()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(16.dp),
        ) {
            Sticker(title.uppercase(), Punk.Ink, fg = Punk.Yellow, tilt = -2f, style = T.head)
            Spacer(Modifier.height(14.dp))
            content()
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
