package com.rjxavier.jets8.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class BtnStyle {
    PRIMARY, SECONDARY, DANGER,
    /** Yellow key with ink text, for small inline actions such as LOAD. */
    HIGHLIGHT,
}

/** Hides a glyph from screen readers and announces [description] instead, when one is given. */
private fun Modifier.describedAs(description: String?): Modifier =
    if (description == null) this else semantics { contentDescription = description }

/**
 * Cel-shaded button: red for the main action, white for secondary, and a hazard-edged
 * button for destructive actions. Pressing it pushes it down into its shadow.
 * Give [description] when [text] is only a symbol.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PunkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.PRIMARY,
    enabled: Boolean = true,
    description: String? = null,
    /** A short word under a symbol-only button, e.g. ROUTINE under ▶. */
    caption: String? = null,
    /** A shorter key (40dp) for header actions and inline actions inside a row. */
    compact: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val focused by src.collectIsFocusedAsState()
    val haptics = rememberHaptics()
    // Symbol-only buttons say their name when held.
    val glyphOnly = description != null && text.length <= 2
    var tip by remember { mutableStateOf(false) }
    // The button sinks into its shadow while pressed.
    val o by animateDpAsState(if (pressed || !enabled) 0.dp else 4.dp, Motion.quick(), label = "press")
    val ring = Punk.Focus
    val base = modifier
        .alpha(if (enabled) 1f else 0.45f)
        .padding(start = 4.dp - o, top = 4.dp - o)
        // There's no ripple, so keyboard and switch users get a blue ring instead.
        .drawWithContent {
            drawContent()
            if (focused) {
                val w = 3.dp.toPx()
                drawRect(ring, topLeft = Offset(-w, -w), size = Size(size.width + 2 * w, size.height + 2 * w), style = Stroke(w))
            }
        }
    val h = if (compact) 40.dp else Ctl.Height
    val click = Modifier.combinedClickable(
        src, indication = null, enabled = enabled, role = Role.Button, onClick = { haptics.tick(); onClick() },
        onLongClick = if (glyphOnly) ({ haptics.tick(); tip = true }) else null,
    ).describedAs(description)
    val label: @Composable (TextStyle) -> Unit = { s ->
        // Inside the button, so the popup is placed against it.
        if (tip && description != null) GlyphTip(description) { tip = false }
        val hide = if (description != null) Modifier.clearAndSetSemantics { } else Modifier
        val icon = if (caption != null) glyphOf(text) else null
        if (icon != null) {
            Column(hide, horizontalAlignment = Alignment.CenterHorizontally) {
                InkIcon(icon, s.color, 17.dp)
                Text(caption!!.uppercase(), style = T.micro.copy(color = s.color, letterSpacing = 0.6.sp), maxLines = 1)
            }
        } else GlyphText(text.uppercase(), s, hide, textAlign = TextAlign.Center)
    }
    if (style == BtnStyle.DANGER) {
        Column(base.inked(offset = o).then(click).height(h)) {
            Box(Modifier.fillMaxWidth().height(6.dp).hazard(stripe = 6.dp))
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { label(T.button.copy(color = Punk.RedText)) }
        }
        return
    }
    val fill = when (style) { BtnStyle.PRIMARY -> Punk.Red; BtnStyle.HIGHLIGHT -> Punk.Yellow; else -> Punk.Card }
    val fg = when (style) { BtnStyle.PRIMARY -> Punk.White; BtnStyle.HIGHLIGHT -> Punk.Black; else -> Punk.Ink }
    Box(
        base.inked(fill = fill, offset = o).then(click).height(h).padding(horizontal = if (compact) 10.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) { label(T.button.copy(color = fg)) }
}

/** A small black label above a symbol button, popped in for a moment while it's held. */
@Composable
private fun GlyphTip(text: String, onGone: () -> Unit) {
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val s = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        s.animateTo(1f, Motion.pop())
        delay(1_400)
        onGone()
    }
    val above = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                return IntOffset(x, anchorBounds.top - popupContentSize.height - gap)
            }
        }
    }
    Popup(popupPositionProvider = above, onDismissRequest = onGone) {
        Text(
            text.uppercase(),
            style = T.caps.copy(color = Punk.White),
            modifier = Modifier
                .graphicsLayer { scaleX = s.value; scaleY = s.value; transformOrigin = TransformOrigin(0.5f, 1f); alpha = ((s.value - 0.6f) / 0.4f).coerceIn(0f, 1f) }
                .background(Punk.Black)
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .clearAndSetSemantics { },
        )
    }
}

/**
 * The fold key on a card header: a yellow key with a drawn chevron that turns half a turn on
 * the pop spring. The touch target is the full 48dp even though the key is drawn smaller.
 */
@Composable
fun FoldKey(open: Boolean, onToggle: () -> Unit, what: String = "") {
    val haptics = rememberHaptics()
    val turn by animateFloatAsState(if (open) 180f else 0f, Motion.pop(), label = "fold")
    Box(
        Modifier
            .size(Ctl.Height)
            .clickable(role = Role.Button) { haptics.tick(); onToggle() }
            .semantics {
                contentDescription = (if (open) "Fold" else "Unfold") + if (what.isNotEmpty()) " $what" else ""
                stateDescription = if (open) "Open" else "Folded"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(30.dp).background(Punk.Yellow).border(1.5.dp, Punk.Ink).graphicsLayer { rotationZ = turn },
            contentAlignment = Alignment.Center,
        ) { InkIcon(Glyph.DOWN, Punk.Black, 16.dp) }
    }
}

/** Plain text action (no box), e.g. "+ note" or a header "+". Give [description] for symbols. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = T.label,
    color: Color = Punk.Muted,
    description: String? = null,
) {
    Box(
        modifier.heightIn(min = Ctl.Height).clickable(role = Role.Button, onClick = onClick).describedAs(description).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlyphText(text, style.copy(color = color), if (description != null) Modifier.clearAndSetSemantics { } else Modifier)
    }
}

/**
 * Horizontally scrolling text chips; the selected one gets the slanted red underline. When the
 * row is wider than its room, the trailing edge fades out (so a cut-off word reads as "more")
 * and the selected chip is scrolled into view.
 */
@Composable
fun ChipRow(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val scroll = rememberScrollState()
    val lefts = remember(options) { IntArray(options.size) }
    val widths = remember(options) { IntArray(options.size) }
    var room by remember { mutableIntStateOf(0) }
    LaunchedEffect(selected, room, scroll.maxValue) {
        if (selected !in options.indices || room <= 0 || scroll.maxValue == 0) return@LaunchedEffect
        val l = lefts[selected]; val r = l + widths[selected]
        val pad = room / 5
        when {
            l < scroll.value -> scroll.animateScrollTo((l - pad).coerceAtLeast(0))
            r > scroll.value + room -> scroll.animateScrollTo((r - room + pad).coerceAtMost(scroll.maxValue))
        }
    }
    val fadeW = with(LocalDensity.current) { 28.dp.toPx() }
    Row(
        modifier
            .fillMaxWidth()
            .onSizeChanged { room = it.width }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Fade whichever edge still has chips hidden behind it.
                if (scroll.value < scroll.maxValue) drawRect(
                    Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fadeW, endX = size.width),
                    topLeft = Offset(size.width - fadeW, 0f), size = Size(fadeW, size.height), blendMode = BlendMode.DstIn,
                )
                if (scroll.value > 0) drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = fadeW),
                    size = Size(fadeW, size.height), blendMode = BlendMode.DstIn,
                )
            }
            .horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEachIndexed { i, o ->
            val color by animateColorAsState(if (i == selected) Punk.Ink else Punk.Faint, Motion.short(), label = "chip")
            Box(
                Modifier
                    .height(Ctl.Small)
                    .onGloballyPositioned { c -> lefts[i] = c.positionInParent().x.toInt(); widths[i] = c.size.width }
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .semantics { this.selected = i == selected }
                    .slantUnderline(underlineProgress(i == selected))
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.chip.copy(color = color), maxLines = 1) }
        }
    }
}

/**
 * Boxed choice chip for pickers in dialogs. Selected is always ink with yellow text, like every
 * other choice; [swatch] puts a category colour square inside the chip instead of filling it.
 */
@Composable
fun BoxChip(text: String, selected: Boolean, onClick: () -> Unit, swatch: Color? = null, dashed: Boolean = false) {
    val selBg = Punk.Sel
    val selFg = Punk.OnSel
    val bg by animateColorAsState(if (selected) selBg else Punk.Card, Motion.quick(), label = "boxChip")
    Box(
        Modifier
            .height(Ctl.Small)
            .widthIn(min = 56.dp)
            .then(if (dashed) Modifier.dashedBorder(color = Punk.Ink) else Modifier.background(bg).border(1.5.dp, Punk.Ink))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (swatch != null) {
                Box(Modifier.size(9.dp).background(swatch).border(1.dp, if (selected) selFg else Punk.Ink))
                Spacer(Modifier.width(6.dp))
            }
            GlyphText(text, T.chip.copy(color = if (selected) selFg else Punk.Ink))
        }
    }
}

/**
 * Joined segmented toggle, e.g. KG | LB. It fills the width it's given; segments are equal
 * unless [weights] gives some a bigger share (e.g. a wider CUSTOM).
 */
@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    weights: List<Float>? = null,
    onSelect: (Int) -> Unit,
) {
    // The ink block slides between options instead of swapping, so the eye follows the change.
    val w = options.indices.map { weights?.getOrNull(it) ?: 1f }
    val total = w.sum()
    val starts = w.runningFold(0f) { acc, x -> acc + x }
    val left by animateFloatAsState(starts[selected.coerceIn(options.indices)] / total, Motion.pop(), label = "segL")
    val right by animateFloatAsState(starts[selected.coerceIn(options.indices) + 1] / total, Motion.pop(), label = "segR")
    val sel = Punk.Sel
    Row(
        modifier.fillMaxWidth().height(Ctl.Small).border(1.5.dp, Punk.Ink).background(Punk.Card).drawBehind {
            drawRect(sel, Offset(size.width * left, 0f), Size(size.width * (right - left), size.height))
        },
    ) {
        options.forEachIndexed { i, o ->
            if (i > 0) Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            val fg by animateColorAsState(if (i == selected) Punk.OnSel else Punk.Ink, Motion.quick(), label = "segment")
            Box(
                Modifier
                    .weight(w[i])
                    .fillMaxHeight()
                    .clickable(role = Role.RadioButton) { onSelect(i) }
                    .semantics { this.selected = i == selected },
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.chip.copy(color = fg), maxLines = 1) }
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
    description: String? = null,
    /** A boxed, ink-bordered field (e.g. search) instead of the underline. */
    boxed: Boolean = false,
    /** A drawn icon at the start, e.g. [Glyph.SEARCH]. */
    leading: Glyph? = null,
) {
    val base = (if (led) (if (big) T.ledInput else T.ledField) else T.body).copy(
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
    // LED digits shrink to fit, so a long number like 141.25 stays whole instead of scrolling.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var room by remember { mutableIntStateOf(0) }
    val style = if (!led || room <= 0 || value.isEmpty()) base else {
        val w = remember(value, base) { measurer.measure(value, base.copy(textAlign = TextAlign.Start), maxLines = 1).size.width }
        if (w <= room) base
        else base.copy(fontSize = (base.fontSize.value * room / w * 0.96f).coerceAtLeast(14f).sp)
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.describedAs(description).then(
            if (led) Modifier.onSizeChanged { room = it.width - with(density) { 12.dp.roundToPx() } } else Modifier,
        ),
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(if (led) Punk.Led else Punk.Red),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            val line = Punk.Ink
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (led) Modifier.fillMaxHeight().background(Punk.LedBg).padding(horizontal = 6.dp)
                        else if (boxed) Modifier.heightIn(min = Ctl.Height).background(Punk.Card).border(2.dp, Punk.Ink).padding(horizontal = 10.dp)
                        else Modifier.heightIn(min = Ctl.Height).drawBehind {
                            val w = 1.5.dp.toPx()
                            drawLine(line, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
                        },
                    ),
                contentAlignment = if (center) Alignment.Center else Alignment.CenterStart,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (leading != null) { InkIcon(leading, Punk.Ink, 18.dp); Spacer(Modifier.width(8.dp)) }
                    Box(Modifier.weight(1f), contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
                        if (value.isEmpty()) Text(placeholder, style = style.copy(color = if (led) Punk.Led.copy(alpha = 0.35f) else Punk.Faint))
                        inner()
                    }
                }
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
    onPage: Boolean = false,
    /** What a screen reader calls the value when there's no visible [label]. */
    spokenName: String = label,
    /** When this changes (e.g. a set was picked for editing), the value rolls in. */
    rollKey: Any? = null,
) {
    val haptics = rememberHaptics()
    val name = spokenName.ifEmpty { "value" }.lowercase()
    val scope = rememberCoroutineScope()
    // The LCD value slides in from the side it's stepping towards: down for −, up for +.
    val nudge = remember { Animatable(0f) }
    val rollPx = with(LocalDensity.current) { 12.dp.toPx() }
    fun step(dir: Int, action: () -> Unit) {
        action()
        scope.launch { nudge.snapTo(dir.toFloat()); nudge.animateTo(0f, Motion.slap()) }
    }
    var firstRoll by remember { mutableStateOf(true) }
    LaunchedEffect(rollKey) {
        if (firstRoll) { firstRoll = false; return@LaunchedEffect }
        nudge.snapTo(1f); nudge.animateTo(0f, Motion.slap())
    }
    Column(modifier) {
        if (label.isNotEmpty()) FieldLabel(label, onPage = onPage)
        Row(Modifier.fillMaxWidth().inked(fill = Punk.LedBg).height(Ctl.Height)) {
            StepKey("−", "Decrease $name", onTick = haptics::tick) { step(-1, onMinus) }
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            PunkField(
                value, onValueChange,
                Modifier.weight(1f).fillMaxHeight().clipToBounds().graphicsLayer {
                    translationY = -nudge.value * rollPx
                    alpha = 1f - abs(nudge.value) * 0.6f
                },
                placeholder = placeholder, keyboardType = keyboardType, center = true, led = true, big = true,
                description = spokenName.ifEmpty { null },
            )
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            StepKey("+", "Increase $name", onTick = haptics::tick) { step(1, onPlus) }
        }
    }
}

/**
 * A − or + key. It squashes under the thumb, and holding it repeats the step, starting at
 * 400 ms between steps and speeding up to 80 ms.
 */
@Composable
private fun StepKey(text: String, description: String, onTick: () -> Unit, onClick: () -> Unit) {
    val click by rememberUpdatedState(onClick)
    val tick by rememberUpdatedState(onTick)
    var pressed by remember { mutableStateOf(false) }
    val squash by animateFloatAsState(if (pressed) 1f else 0f, Motion.slap(), label = "squash")
    Box(
        Modifier
            .width(Ctl.Key)
            .fillMaxHeight()
            .background(Punk.Card)
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown()
                        pressed = true
                        tick(); click()
                        val repeat = launch {
                            var wait = 400L
                            delay(wait)
                            while (true) {
                                click()
                                wait = (wait * 0.75f).toLong().coerceAtLeast(80L)
                                delay(wait)
                            }
                        }
                        waitForUpOrCancellation()
                        repeat.cancel()
                        pressed = false
                    }
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = description
                onClick { tick(); click(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = T.head,
            modifier = Modifier
                .graphicsLayer { scaleX = 1f + squash * 0.18f; scaleY = 1f - squash * 0.22f }
                .clearAndSetSemantics { },
        )
    }
}

/** One-line black LED strip, e.g. "2 EX · 5 SETS · 770 KG". [roll] rolls changed digits like a counter. */
@Composable
fun LedStrip(text: String, modifier: Modifier = Modifier, fontSize: Int = 15, roll: Boolean = false, ticker: Boolean = false) {
    Box(modifier.background(Punk.LedBg).padding(horizontal = 8.dp, vertical = 2.dp)) {
        if (ticker && !rememberReduceMotion()) {
            // Runs right to left like a station board, only when it doesn't fit, and rests between
            // passes so it can be read.
            Text(
                text.uppercase(), style = T.led.copy(fontSize = fontSize.sp), maxLines = 1, softWrap = false,
                modifier = Modifier
                    .basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2000, initialDelayMillis = 1200, spacing = MarqueeSpacing(48.dp), velocity = 30.dp)
                    .clearAndSetSemantics { contentDescription = text },
            )
        } else if (roll) RollingText(text.uppercase(), T.led.copy(fontSize = fontSize.sp))
        else Text(text.uppercase(), style = T.led.copy(fontSize = fontSize.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Two-column settings-style row: label on the left, control on the right. */
@Composable
fun KeyValueRow(label: String, onClick: (() -> Unit)? = null, value: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Ctl.Height).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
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

/** True when the phone's animations are switched off (Settings › Accessibility › Remove animations). */
/**
 * One-line text that doesn't fit scrolls sideways like a station board, resting between passes.
 * Text that fits stays still; with reduced motion it falls back to the text's own ellipsis.
 */
@Composable
fun Modifier.ticker(): Modifier =
    if (rememberReduceMotion()) this
    else basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2000, initialDelayMillis = 1200, spacing = MarqueeSpacing(48.dp), velocity = 30.dp)

@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember(ctx) {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * The edit pencil as a yellow key with an ink edge and shadow, so editing is easy to spot.
 * With [label] it becomes a small yellow chip: pencil plus the word.
 */
@Composable
fun EditKey(onClick: () -> Unit, description: String, modifier: Modifier = Modifier, label: String? = null) {
    val haptics = rememberHaptics()
    Box(
        modifier
            .heightIn(min = Ctl.Height)
            .clickable(role = Role.Button, onClickLabel = description) { haptics.tick(); onClick() }
            .semantics { contentDescription = description }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .inked(fill = Punk.Yellow, shadow = Punk.Ink, offset = 2.dp, border = 1.5.dp)
                .then(if (label == null) Modifier.size(34.dp) else Modifier.height(32.dp).padding(horizontal = 9.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            InkIcon(Glyph.EDIT, Punk.Black, if (label == null) 18.dp else 15.dp)
            if (label != null) {
                Spacer(Modifier.width(5.dp))
                Text(label, style = T.chip.copy(color = Punk.Black), modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }
}
