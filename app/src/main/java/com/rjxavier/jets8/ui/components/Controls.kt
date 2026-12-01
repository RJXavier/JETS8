package com.rjxavier.jets8.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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

enum class BtnStyle { PRIMARY, SECONDARY, DANGER }

/** Hides a glyph from screen readers and announces [description] instead, when one is given. */
private fun Modifier.describedAs(description: String?): Modifier =
    if (description == null) this else semantics { contentDescription = description }

/**
 * Cel-shaded button: red for the main action, white for secondary, and a hazard-edged
 * button for destructive actions. Pressing it pushes it down into its shadow.
 * Give [description] when [text] is only a symbol.
 */
@Composable
fun PunkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.PRIMARY,
    enabled: Boolean = true,
    description: String? = null,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    // The button sinks into its shadow while pressed.
    val o by animateDpAsState(if (pressed || !enabled) 0.dp else 2.dp, Motion.quick(), label = "press")
    val base = modifier
        .alpha(if (enabled) 1f else 0.45f)
        .padding(start = 2.dp - o, top = 2.dp - o)
    val click = Modifier.clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick).describedAs(description)
    val label: @Composable (TextStyle) -> Unit = { s ->
        Text(
            text.uppercase(), style = s, maxLines = 1, textAlign = TextAlign.Center,
            modifier = if (description != null) Modifier.clearAndSetSemantics { } else Modifier,
        )
    }
    if (style == BtnStyle.DANGER) {
        Column(base.inked(offset = o).then(click).height(Ctl.Height)) {
            Box(Modifier.fillMaxWidth().height(6.dp).hazard(stripe = 6.dp))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { label(T.button.copy(color = Punk.Red)) }
        }
        return
    }
    val fill = if (style == BtnStyle.PRIMARY) Punk.Red else Punk.Card
    val fg = if (style == BtnStyle.PRIMARY) Punk.White else Punk.Ink
    Box(
        base.inked(fill = fill, offset = o).then(click).height(Ctl.Height).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { label(T.button.copy(color = fg)) }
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
        Text(text, style = style.copy(color = color), modifier = if (description != null) Modifier.clearAndSetSemantics { } else Modifier)
    }
}

/** Horizontally scrolling text chips; the selected one gets the slanted red underline. */
@Composable
fun ChipRow(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEachIndexed { i, o ->
            val color by animateColorAsState(if (i == selected) Punk.Ink else Punk.Faint, Motion.short(), label = "chip")
            Box(
                Modifier
                    .height(Ctl.Small)
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .semantics { this.selected = i == selected }
                    .slantUnderline(underlineProgress(i == selected))
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.chip.copy(color = color), maxLines = 1) }
        }
    }
}

/** Boxed choice chip for pickers in dialogs. Selected is ink with yellow text (or [selBg]). */
@Composable
fun BoxChip(text: String, selected: Boolean, onClick: () -> Unit, selBg: Color = Punk.Sel, selFg: Color = Punk.OnSel) {
    val bg by animateColorAsState(if (selected) selBg else Punk.Card, Motion.quick(), label = "boxChip")
    Box(
        Modifier
            .height(Ctl.Small)
            .widthIn(min = 56.dp)
            .background(bg)
            .border(1.5.dp, Punk.Ink)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.chip.copy(color = if (selected) selFg else Punk.Ink), maxLines = 1) }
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
    Row(modifier.fillMaxWidth().height(Ctl.Small).border(1.5.dp, Punk.Ink)) {
        options.forEachIndexed { i, o ->
            if (i > 0) Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            val bg by animateColorAsState(if (i == selected) Punk.Sel else Punk.Card, Motion.quick(), label = "segment")
            Box(
                Modifier
                    .weight(weights?.getOrNull(i) ?: 1f)
                    .fillMaxHeight()
                    .background(bg)
                    .clickable(role = Role.RadioButton) { onSelect(i) }
                    .semantics { this.selected = i == selected },
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.chip.copy(color = if (i == selected) Punk.OnSel else Punk.Ink), maxLines = 1) }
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
) {
    val style = (if (led) (if (big) T.ledInput else T.ledField) else T.body).copy(
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.describedAs(description),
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
                        if (led) Modifier.fillMaxHeight().background(Punk.Black).padding(horizontal = 6.dp)
                        else Modifier.heightIn(min = Ctl.Height).drawBehind {
                            val w = 1.5.dp.toPx()
                            drawLine(line, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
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
    onPage: Boolean = false,
    /** What a screen reader calls the value when there's no visible [label]. */
    spokenName: String = label,
) {
    val haptics = rememberHaptics()
    val name = spokenName.ifEmpty { "value" }.lowercase()
    Column(modifier) {
        if (label.isNotEmpty()) FieldLabel(label, onPage = onPage)
        Row(Modifier.fillMaxWidth().inked(fill = Punk.Black).height(Ctl.Height)) {
            StepKey("−", "Decrease $name") { haptics.tick(); onMinus() }
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            PunkField(
                value, onValueChange, Modifier.weight(1f).fillMaxHeight(),
                placeholder = placeholder, keyboardType = keyboardType, center = true, led = true, big = true,
                description = spokenName.ifEmpty { null },
            )
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
            StepKey("+", "Increase $name") { haptics.tick(); onPlus() }
        }
    }
}

@Composable
private fun StepKey(text: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .width(Ctl.Key)
            .fillMaxHeight()
            .background(Punk.Card)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.head, modifier = Modifier.clearAndSetSemantics { }) }
}

/** One-line black LED strip, e.g. "2 EX · 5 SETS · 770 KG". */
@Composable
fun LedStrip(text: String, modifier: Modifier = Modifier, fontSize: Int = 15) {
    Box(modifier.background(Punk.Black).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(text.uppercase(), style = T.led.copy(fontSize = fontSize.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
