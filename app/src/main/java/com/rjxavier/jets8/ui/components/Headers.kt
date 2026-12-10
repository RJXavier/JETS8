package com.rjxavier.jets8.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T

/**
 * Header band for the main tabs: textured paper with the JETS8 logo, the section name and
 * a Japanese label, optional extra content (date or month navigation), and a red rule.
 */
@Composable
fun AppHeader(section: String?, jp: String, content: (@Composable ColumnScope.() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().headerTexture()) {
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
            Text(jp, style = T.jpSmall, modifier = Modifier.clearAndSetSemantics { })
        }
        content?.invoke(this)
        InkLine(3.dp, Punk.Red)
    }
}

/** The JETS8 wordmark: page-coloured letters on an ink block. */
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
    kickerColor: Color = Punk.RedText,
    prevLabel: String = "Previous",
    nextLabel: String = "Next",
    onTitleClick: (() -> Unit)? = null,
    onTitleLongClick: (() -> Unit)? = null,
    titleContent: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Arrow("‹", prevLabel, true, onPrev)
        Column(
            Modifier.weight(1f).then(
                if (onTitleClick != null || onTitleLongClick != null)
                    Modifier.combinedClickable(onClick = { onTitleClick?.invoke() }, onLongClick = onTitleLongClick)
                else Modifier,
            ).padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Title first, its label under it in small red caps.
            if (titleContent != null) titleContent() else Text(title.uppercase(), style = T.navTitle, maxLines = 1)
            Text(kicker.uppercase(), style = T.caps.copy(color = kickerColor), maxLines = 1)
        }
        Arrow("›", nextLabel, nextEnabled, onNext)
    }
}

/** A 48dp ‹ or › button, announced by [label] rather than the glyph. */
@Composable
fun Arrow(glyph: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    // Off (e.g. no next month yet): a dashed key at 30%, so it reads as unavailable, not as text.
    Box(
        Modifier
            .size(Ctl.Height)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; if (!enabled) disabled() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(34.dp).alpha(if (enabled) 1f else 0.3f).then(if (enabled) Modifier else Modifier.dashedBorder(color = Punk.Ink)),
            contentAlignment = Alignment.Center,
        ) { glyphOf(glyph)?.let { InkIcon(it, Punk.Ink, 22.dp) } ?: Text(glyph, style = T.arrow, modifier = Modifier.clearAndSetSemantics { }) }
    }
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
    Column(Modifier.fillMaxWidth().headerTexture()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) Arrow("‹", "Back", true, onBack) else Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), style = T.head, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.ticker())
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
                    Modifier
                        .weight(1f)
                        .height(Ctl.Height)
                        .clickable(role = Role.Tab) { onSelect(i) }
                        .semantics { this.selected = i == selected },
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
