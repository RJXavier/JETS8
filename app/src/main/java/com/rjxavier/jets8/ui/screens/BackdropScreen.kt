package com.rjxavier.jets8.ui.screens

import com.rjxavier.jets8.domain.dayLabel
import com.rjxavier.jets8.domain.today
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T

/**
 * Picking the background texture: a live half-size Log at the top, then the textures grouped as
 * PAPER, PATTERN and PRINT, two large tiles to a row. A pick applies at once.
 */
@Composable
fun BackdropScreen(onBack: () -> Unit) {
    val app = rememberApp()
    val current = Backdrop.of(app.prefs.backdrop.collectAsState().value)
    var family by rememberSaveable { mutableStateOf(current.family) }
    val families = Backdrop.Family.entries

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("BACKGROUND", "背景 · ${Backdrop.entries.size} textures", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(Page.Margin)) {
                MiniLog(current)
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                    Text(current.label, style = T.navTitle)
                    Text("  ${current.jp}", style = T.jp.copy(color = Punk.Muted))
                }
                Text(current.blurb, style = T.tiny.copy(color = Punk.Muted))
            }
            UnderlineTabs(families.map { it.name }, families.indexOf(family)) { family = families[it] }
            InkLine()
            Column(Modifier.padding(Page.Margin), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Backdrop.entries.filter { it.family == family }.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { b -> BackdropTile(b, b == current, Modifier.weight(1f)) { app.prefs.setBackdrop(b.name) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The Log at about half size on [b]: header band with the date, red rule, two cards and the bar. */
@Composable
private fun MiniLog(b: Backdrop) {
    Column(Modifier.fillMaxWidth().inked(fill = Punk.Screen, offset = 4.dp).height(232.dp)) {
        Column(Modifier.fillMaxWidth().height(76.dp).headerTexture(b).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Box(Modifier.background(Punk.Ink).padding(horizontal = 4.dp)) { Text("JETS8", style = T.chip.copy(color = Punk.Screen)) }
            Text(dayLabel(today()).substringBeforeLast(' ').uppercase(), style = T.head.copy(fontSize = 20.sp), modifier = Modifier.align(Alignment.CenterHorizontally))
            Text("TODAY · " + jpWeekday(today()).take(1), style = T.micro.copy(color = Punk.RedText), modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(Punk.Red))
        Box(Modifier.weight(1f).fillMaxWidth().background(Punk.Screen).then(if (b == Backdrop.STREET) Modifier.halftone(Punk.Screen) else Modifier.pageTexture(b))) {
            Column(Modifier.padding(start = 12.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniCard(Color(0xFF13A05B), "HAMMER CURL", "12.5 kg × 7 ×3")
                MiniCard(Punk.Pink, "DEADLIFT", "141.25 kg × 5 ×3")
            }
        }
        Row(Modifier.fillMaxWidth().headerTexture(b, fadeUp = true)) {
            Column {
                InkLine()
                Row(Modifier.fillMaxWidth().height(24.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                    repeat(5) { i ->
                        if (i == 0) Box(Modifier.size(22.dp, 10.dp).background(Punk.Yellow).border(1.dp, Punk.Ink))
                        else Box(Modifier.size(20.dp, 5.dp).background(Punk.Ink.copy(alpha = 0.35f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCard(spine: Color, name: String, line: String) {
    Row(Modifier.fillMaxWidth().inked(fill = Punk.Card, offset = 3.dp).height(IntrinsicSize.Min)) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(spine))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(name, style = T.chip)
            Text(line, style = T.cell)
        }
    }
}

/** A large swatch (header band, rule, page) with the name, kanji and one line about it. */
@Composable
private fun BackdropTile(b: Backdrop, on: Boolean, modifier: Modifier, onPick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .inked(fill = Punk.Card, shadow = if (on) Punk.Red else Punk.Shadow, offset = if (on) 4.dp else 3.dp)
                .then(if (on) Modifier.border(3.dp, Punk.Ink) else Modifier)
                .clickable(role = Role.RadioButton, onClickLabel = "Use ${b.label} background", onClick = onPick)
                .semantics { selected = on },
        ) {
            Box(Modifier.fillMaxWidth().height(28.dp).headerTexture(b, preview = true))
            Box(Modifier.fillMaxWidth().height(2.dp).background(Punk.Red))
            Box(
                Modifier.fillMaxWidth().height(56.dp).background(Punk.Screen)
                    .then(if (b == Backdrop.STREET) Modifier.halftone(Punk.Screen) else Modifier.pageTexture(b, preview = true)),
            )
            Box(Modifier.fillMaxWidth().height(2.dp).background(Punk.Ink))
            Row(
                Modifier.fillMaxWidth().background(if (on) Punk.Sel else Color.Transparent).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(b.label, style = T.title.copy(color = if (on) Punk.OnSel else Punk.Ink), maxLines = 1, modifier = Modifier.weight(1f))
                Text(b.jp, style = T.jp.copy(fontSize = 12.sp, color = if (on) Punk.OnSel else Punk.Muted), maxLines = 1)
            }
            Text(b.blurb, style = T.tiny.copy(color = Punk.Muted), minLines = 2, maxLines = 2, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 8.dp))
        }
        if (on) Box(
            Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-8).dp).rotate(4f)
                .background(Punk.Yellow).border(1.5.dp, Punk.Ink).padding(horizontal = 5.dp),
        ) { Text("IN USE", style = T.chip.copy(color = Punk.Black)) }
    }
}
