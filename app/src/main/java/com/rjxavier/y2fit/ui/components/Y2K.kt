package com.rjxavier.y2fit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rjxavier.y2fit.ui.theme.ControlShape
import com.rjxavier.y2fit.ui.theme.PanelShape
import com.rjxavier.y2fit.ui.theme.PillShape
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.Y2K

// ───────────────────────── decorative modifiers

/** Pastel holographic backdrop: soft pink, cyan and lavender blooms over a sky-to-lilac wash. */
fun Modifier.holoBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFEAF6FF), Color(0xFFF6ECFF))))
    val r = size.maxDimension
    fun bloom(c: Color, x: Float, y: Float, radius: Float) {
        val center = Offset(size.width * x, size.height * y)
        drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), center, radius), radius, center)
    }
    bloom(Color(0x99FFD6F5), 0.12f, 0.08f, r * 0.45f)
    bloom(Color(0x99B8F3FF), 0.92f, 0.32f, r * 0.5f)
    bloom(Color(0x88D9C8FF), 0.4f, 0.98f, r * 0.55f)
}

/** Small sparkle brackets (kept from the HUD version, now used for "selected" outlines). */
fun Modifier.hudCorners(color: Color = Y2K.Blue, length: Dp = 10.dp, stroke: Dp = 1.5.dp): Modifier =
    drawWithContent {
        drawContent()
        val l = length.toPx()
        val s = stroke.toPx()
        drawLine(color, Offset(0f, s / 2), Offset(l, s / 2), s)
        drawLine(color, Offset(s / 2, 0f), Offset(s / 2, l), s)
        drawLine(color, Offset(size.width - l, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
        drawLine(color, Offset(size.width - s / 2, size.height - l), Offset(size.width - s / 2, size.height), s)
    }

/** White specular highlight across the top half — the "candy" gloss on bubble controls. */
fun Modifier.glossHighlight(alpha: Float = 0.55f): Modifier = drawWithContent {
    drawContent()
    val inset = size.height * 0.08f
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f)),
            startY = inset, endY = size.height * 0.5f,
        ),
        topLeft = Offset(size.width * 0.06f, inset),
        size = Size(size.width * 0.88f, size.height * 0.42f),
        cornerRadius = CornerRadius(size.height / 2, size.height / 2),
    )
}

// ───────────────────────── small pieces

/** Glossy glass orb — the Y2K bullet point. */
@Composable
fun Orb(color: Color = Y2K.Aqua, size: Dp = 14.dp) {
    Box(
        Modifier.size(size).drawBehind {
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White, lerp(color, Color.White, 0.3f), color, lerp(color, Color.Black, 0.55f)),
                    center = Offset(this.size.width * 0.32f, this.size.height * 0.3f),
                    radius = this.size.minDimension * 0.75f,
                ),
            )
        },
    )
}

@Composable
fun HLine(color: Color = Y2K.Line) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(color.copy(alpha = 0.6f)))
}

// ───────────────────────── layout pieces

/** Frosted-glass card with a white rim and a soft blue drop shadow. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    code: String? = null,
    accent: Color = Y2K.Blue,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(8.dp, PanelShape, ambientColor = Y2K.Blue, spotColor = Y2K.Blue.copy(alpha = 0.5f))
            .clip(PanelShape)
            .background(Y2K.GlassBrush)
            .background(Color.White.copy(alpha = 0.35f))
            .border(1.dp, Color.White, PanelShape)
            .padding(14.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Orb(accent, 12.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    title.uppercase(), style = T.title.copy(color = lerp(accent, Y2K.Violet, 0.35f), fontSize = 12.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (code != null) Text(code.uppercase(), style = T.tiny)
            }
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

@Composable
private fun BarSurface(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(4.dp, ambientColor = Y2K.Blue, spotColor = Y2K.Blue.copy(alpha = 0.4f))
            .background(Y2K.BarBrush),
    ) {
        content()
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White))
    }
}

/** Chrome title bar shown on the main tabs. */
@Composable
fun AppTitleBar(section: String, code: String) {
    BarSurface {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Y2Fit",
                style = T.logo.copy(
                    fontSize = 30.sp,
                    letterSpacing = 2.sp,
                    shadow = Shadow(Y2K.Cyan.copy(alpha = 0.55f), Offset(0f, 2f), 10f),
                ),
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(section.uppercase(), style = T.label.copy(color = Y2K.Ink))
                Text("✦ $code // OFFLINE", style = T.tiny)
            }
        }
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
    BarSurface {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                SquareBtn("‹", size = 36.dp, onClick = onBack)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                if (subtitle != null) Text(subtitle.uppercase(), style = T.tiny.copy(color = Y2K.Muted), maxLines = 1)
                Text(title.uppercase(), style = T.logo.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
        }
    }
}

/** Pill-shaped segmented tabs. */
@Composable
fun TabStrip(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEachIndexed { i, t ->
            val sel = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(PillShape)
                    .background(if (sel) Y2K.gloss(Y2K.Pink) else SolidColor(Color.White.copy(alpha = 0.7f)))
                    .border(1.dp, if (sel) Y2K.Pink else Y2K.Line, PillShape)
                    .then(if (sel) Modifier.glossHighlight(0.45f) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(t, style = T.label.copy(color = if (sel) Y2K.Snow else Y2K.Muted, fontSize = 12.sp), maxLines = 1)
            }
        }
    }
}

// ───────────────────────── controls

enum class BtnStyle { PRIMARY, DANGER, GHOST }

/** Glossy candy "bubble" button: aqua for primary, hot pink for danger, brushed silver for secondary. */
@Composable
fun Y2KButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.PRIMARY,
    enabled: Boolean = true,
) {
    val fill: Brush = when (style) {
        BtnStyle.PRIMARY -> Y2K.gloss(Y2K.Aqua)
        BtnStyle.DANGER -> Y2K.gloss(Y2K.Pink)
        BtnStyle.GHOST -> Y2K.SilverGloss
    }
    val rim = when (style) {
        BtnStyle.PRIMARY -> Color(0xFF0B4FB8)
        BtnStyle.DANGER -> Color(0xFFA3137A)
        BtnStyle.GHOST -> Y2K.LineHi
    }
    val textStyle = if (style == BtnStyle.GHOST) T.button.copy(color = Y2K.Ink, shadow = null) else T.button
    Box(
        modifier
            .shadow(if (enabled) 5.dp else 0.dp, PillShape, ambientColor = rim, spotColor = rim)
            .clip(PillShape)
            .background(fill, alpha = if (enabled) 1f else 0.4f)
            .border(1.dp, rim.copy(alpha = if (enabled) 1f else 0.4f), PillShape)
            .glossHighlight()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = textStyle, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Round brushed-metal button (−, +, back, arrows). */
@Composable
fun SquareBtn(text: String, enabled: Boolean = true, size: Dp = 40.dp, color: Color = Y2K.Ink, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .shadow(if (enabled) 3.dp else 0.dp, CircleShape)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color.White, Color(0xFFD3DBE6), Color(0xFF8F9DB2)),
                        center = Offset(this.size.width * 0.35f, this.size.height * 0.3f),
                        radius = this.size.minDimension * 0.8f,
                    ),
                )
            }
            .border(1.dp, Y2K.LineHi, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = T.num.copy(fontSize = (size.value * 0.45f).sp, color = if (enabled) color else Y2K.Faint))
    }
}

@Composable
fun Y2KChip(text: String, selected: Boolean, onClick: () -> Unit, color: Color = Y2K.Blue) {
    Box(
        Modifier
            .clip(PillShape)
            .background(if (selected) Y2K.gloss(color) else SolidColor(Color.White.copy(alpha = 0.7f)))
            .border(1.dp, if (selected) lerp(color, Color.Black, 0.2f) else Y2K.Line, PillShape)
            .then(if (selected) Modifier.glossHighlight(0.4f) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text, style = T.label.copy(color = if (selected) Y2K.Snow else Y2K.Muted, fontSize = 12.sp))
    }
}

@Composable
fun ChipRow(options: List<String>, selected: Int, color: Color = Y2K.Blue, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { i, o -> Y2KChip(o, i == selected, { onSelect(i) }, color) }
    }
}

/** Inset "LCD" text field. */
@Composable
fun Y2KField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    center: Boolean = false,
    big: Boolean = false,
) {
    val style = (if (big) T.num else T.body).copy(
        color = Y2K.Ink,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(Y2K.Blue),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(ControlShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFE6EDF7), Color.White)))
                    .border(1.dp, Color(0xFF9FB2CC), ControlShape)
                    .padding(horizontal = 12.dp, vertical = if (big) 8.dp else 11.dp),
                contentAlignment = if (center) Alignment.Center else Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = Y2K.Faint))
                inner()
            }
        },
    )
}

/** Big − [value] + control used for weight / reps entry. */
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
        Text(label.uppercase(), style = T.label)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SquareBtn("−", size = 48.dp, onClick = onMinus)
            Y2KField(
                value, onValueChange,
                Modifier.weight(1f).padding(horizontal = 10.dp),
                placeholder = "0", keyboardType = keyboardType, center = true, big = true,
            )
            SquareBtn("+", size = 48.dp, onClick = onPlus)
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    subColor: Color = Y2K.Muted,
    valueColor: Color = Y2K.Ink,
) {
    Column(
        modifier
            .shadow(3.dp, ControlShape, ambientColor = Y2K.Blue, spotColor = Y2K.Blue.copy(alpha = 0.4f))
            .clip(ControlShape)
            .background(Y2K.TileBrush)
            .border(1.dp, Color.White, ControlShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label.uppercase(), style = T.tiny.copy(color = Y2K.Muted), maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = T.num.copy(fontSize = 16.sp, color = valueColor), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = T.tiny.copy(color = subColor), maxLines = 1)
    }
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Orb(Y2K.Aqua, 44.dp)
        Spacer(Modifier.height(14.dp))
        Text("✦ ${title.uppercase()} ✦", style = T.logo.copy(fontSize = 16.sp))
        Spacer(Modifier.height(6.dp))
        Text(message, style = T.label, textAlign = TextAlign.Center)
    }
}

// ───────────────────────── dialogs

@Composable
fun Y2KDialog(
    title: String,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    accent: Color = Y2K.Blue,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(16.dp, PanelShape, ambientColor = accent, spotColor = accent)
                .clip(PanelShape)
                .holoBackground()
                .border(1.5.dp, Color.White, PanelShape)
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Orb(accent, 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(title.uppercase(), style = T.logo.copy(fontSize = 14.sp))
            }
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
    Y2KDialog(title, onDismiss, accent = Y2K.Pink) {
        Text(message, style = T.body.copy(color = Y2K.Muted))
        Spacer(Modifier.height(18.dp))
        Row {
            Y2KButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.GHOST)
            Spacer(Modifier.width(8.dp))
            Y2KButton(confirmText, onConfirm, Modifier.weight(1f), BtnStyle.DANGER)
        }
    }
}
