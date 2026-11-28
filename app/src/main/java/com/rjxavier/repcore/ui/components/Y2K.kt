package com.rjxavier.repcore.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rjxavier.repcore.ui.theme.CutShape
import com.rjxavier.repcore.ui.theme.SmallCut
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K

// ───────────────────────── decorative modifiers

/** HUD-style L brackets on top-left and bottom-right corners. */
fun Modifier.hudCorners(color: Color = Y2K.Yellow, length: Dp = 10.dp, stroke: Dp = 1.5.dp): Modifier =
    drawWithContent {
        drawContent()
        val l = length.toPx()
        val s = stroke.toPx()
        drawLine(color, Offset(0f, s / 2), Offset(l, s / 2), s)
        drawLine(color, Offset(s / 2, 0f), Offset(s / 2, l), s)
        drawLine(color, Offset(size.width - l, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
        drawLine(color, Offset(size.width - s / 2, size.height - l), Offset(size.width - s / 2, size.height), s)
    }

/** Faint CRT scanlines over everything. */
fun Modifier.scanlines(alpha: Float = 0.10f): Modifier = drawWithContent {
    drawContent()
    val step = 3.dp.toPx()
    var y = 0f
    val c = Color.Black.copy(alpha = alpha)
    while (y < size.height) {
        drawLine(c, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
}

/** Faint blueprint grid behind content. */
fun Modifier.gridBackground(color: Color = Y2K.Yellow.copy(alpha = 0.035f), step: Dp = 28.dp): Modifier =
    drawBehind {
        val s = step.toPx()
        var x = 0f
        while (x < size.width) { drawLine(color, Offset(x, 0f), Offset(x, size.height), 1f); x += s }
        var y = 0f
        while (y < size.height) { drawLine(color, Offset(0f, y), Offset(size.width, y), 1f); y += s }
    }

// ───────────────────────── layout pieces

@Composable
fun HLine(color: Color = Y2K.Line) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    code: String? = null,
    accent: Color = Y2K.Yellow,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CutShape)
            .background(Y2K.Panel)
            .border(1.dp, Y2K.Line, CutShape)
            .hudCorners(accent)
            .padding(14.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(accent))
                Spacer(Modifier.width(8.dp))
                Text(
                    title.uppercase(), style = T.label.copy(color = accent),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (code != null) Text(code.uppercase(), style = T.tiny)
            }
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

/** Title bar shown on the main tabs. */
@Composable
fun AppTitleBar(section: String, code: String) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("◢◤", style = T.title.copy(color = Y2K.Yellow))
            Spacer(Modifier.width(8.dp))
            Text("REPCORE", style = T.title.copy(letterSpacing = 4.sp))
            Text("//2K", style = T.label.copy(color = Y2K.Red))
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(section.uppercase(), style = T.label.copy(color = Y2K.White))
                Text("SYS.$code ● LOCAL", style = T.tiny)
            }
        }
        HLine()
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
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                SquareBtn("◀", onClick = onBack)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                if (subtitle != null) Text(subtitle.uppercase(), style = T.tiny.copy(color = Y2K.Dim), maxLines = 1)
                Text(title.uppercase(), style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
        }
        HLine()
    }
}

@Composable
fun TabStrip(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Y2K.Panel)) {
        tabs.forEachIndexed { i, t ->
            val sel = i == selected
            Column(
                Modifier.weight(1f).clickable { onSelect(i) }.padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(t, style = T.label.copy(color = if (sel) Y2K.Yellow else Y2K.Dim, fontSize = 10.sp))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(if (sel) Y2K.Yellow else Y2K.Line))
            }
        }
    }
}

// ───────────────────────── controls

enum class BtnStyle { PRIMARY, DANGER, GHOST }

@Composable
fun Y2KButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.PRIMARY,
    enabled: Boolean = true,
) {
    val bg = when (style) { BtnStyle.PRIMARY -> Y2K.Yellow; else -> Color.Transparent }
    val fg = when (style) { BtnStyle.PRIMARY -> Y2K.Black; BtnStyle.DANGER -> Y2K.Red; BtnStyle.GHOST -> Y2K.White }
    val br = when (style) { BtnStyle.PRIMARY -> Y2K.Yellow; BtnStyle.DANGER -> Y2K.Red; BtnStyle.GHOST -> Y2K.LineHi }
    val a = if (enabled) 1f else 0.35f
    Box(
        modifier
            .clip(SmallCut)
            .background(bg.copy(alpha = bg.alpha * a))
            .border(1.dp, br.copy(alpha = a), SmallCut)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = T.button.copy(color = fg.copy(alpha = a)), maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
fun SquareBtn(text: String, enabled: Boolean = true, size: Dp = 40.dp, color: Color = Y2K.Yellow, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .border(1.dp, if (enabled) Y2K.LineHi else Y2K.Line, SmallCut)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = T.bodyBold.copy(color = if (enabled) color else Y2K.Faint))
    }
}

@Composable
fun Y2KChip(text: String, selected: Boolean, onClick: () -> Unit, color: Color = Y2K.Yellow) {
    Box(
        Modifier
            .clip(SmallCut)
            .background(if (selected) color.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected) color else Y2K.Line, SmallCut)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(text, style = T.label.copy(color = if (selected) color else Y2K.Dim, fontSize = 10.sp))
    }
}

@Composable
fun ChipRow(options: List<String>, selected: Int, color: Color = Y2K.Yellow, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { i, o -> Y2KChip(o, i == selected, { onSelect(i) }, color) }
    }
}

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
        color = Y2K.White,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(Y2K.Yellow),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Y2K.Black, SmallCut)
                    .border(1.dp, Y2K.Line, SmallCut)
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
            SquareBtn("−", size = 50.dp, onClick = onMinus)
            Y2KField(
                value, onValueChange,
                Modifier.weight(1f).padding(horizontal = 8.dp),
                placeholder = "0", keyboardType = keyboardType, center = true, big = true,
            )
            SquareBtn("+", size = 50.dp, onClick = onPlus)
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    subColor: Color = Y2K.Dim,
    valueColor: Color = Y2K.White,
) {
    Column(modifier.border(1.dp, Y2K.Line, SmallCut).padding(10.dp)) {
        Text(label.uppercase(), style = T.tiny.copy(color = Y2K.Dim), maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = T.num.copy(fontSize = 17.sp, color = valueColor), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = T.tiny.copy(color = subColor), maxLines = 1)
    }
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("▚▞▚", style = T.display.copy(color = Y2K.YellowDim))
        Spacer(Modifier.height(12.dp))
        Text(title.uppercase(), style = T.title.copy(color = Y2K.Yellow))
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
    accent: Color = Y2K.Yellow,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CutShape)
                .background(Y2K.Panel)
                .border(1.dp, accent.copy(alpha = 0.6f), CutShape)
                .hudCorners(accent)
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(18.dp),
        ) {
            Text("◢ " + title.uppercase(), style = T.title.copy(color = accent, fontSize = 15.sp))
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
    Y2KDialog(title, onDismiss, accent = Y2K.Red) {
        Text(message, style = T.body.copy(color = Y2K.Dim))
        Spacer(Modifier.height(18.dp))
        Row {
            Y2KButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.GHOST)
            Spacer(Modifier.width(8.dp))
            Y2KButton(confirmText, onConfirm, Modifier.weight(1f), BtnStyle.DANGER)
        }
    }
}
