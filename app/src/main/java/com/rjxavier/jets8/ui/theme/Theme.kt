package com.rjxavier.jets8.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.R

/**
 * Shibuya punk / sticker-bomb palette: cream paper, black ink, signal red and safety yellow,
 * with blue and pink as secondary sticker colours. LED boards are black with yellow digits.
 */
object Punk {
    // paper & ink
    val Paper = Color(0xFFEFE9DC)
    val PaperDim = Color(0xFFF7F4EE)
    /** Plain screen background; the halftone paper is kept for header bands. */
    val Screen = Color(0xFFF2EEE6)
    /** Hairline between rows inside a card. */
    val Hair = Color(0x14111111)
    /** Unselected bars and other quiet fills. */
    val Quiet = Color(0xFFD3CCBF)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF111111)
    val Muted = Color(0xFF5C574E)
    val Faint = Color(0xFF7A756B)
    val White = Color(0xFFFFFFFF)

    // stickers
    val Red = Color(0xFFE10600)
    val Yellow = Color(0xFFFFD400)
    val Blue = Color(0xFF1F5BFF)
    val Pink = Color(0xFFFF2A8A)
    val Orange = Color(0xFFFF7A00)
    val Green = Color(0xFF1FA35B)
    val Violet = Color(0xFF6A3FD8)

    // LED boards
    val Led = Color(0xFFFFD400)
    val LedRed = Color(0xFFFF6A5E)
    val LedGrid = Color(0x33FFD400)
}

private val Dela = FontFamily(Font(R.font.dela_gothic_one))
private val Dot = FontFamily(Font(R.font.dotgothic16))
private val Mono = FontFamily(
    Font(R.font.space_mono, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold),
)

/** Dela Gothic One for headings and buttons, Space Mono for reading, DotGothic16 for LED boards. */
object T {
    val display = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 22.sp)
    val head = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 16.sp)
    val title = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 13.sp)
    val button = TextStyle(color = Punk.White, fontFamily = Dela, fontSize = 13.sp, letterSpacing = 0.5.sp)
    val chip = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 11.sp)
    val body = TextStyle(color = Punk.Ink, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 14.sp)
    val bodyBold = TextStyle(color = Punk.Ink, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    val label = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 12.sp)
    /** Small letter-spaced caption used for section labels. */
    val caps = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.4.sp)
    val tiny = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 11.sp)
    val led = TextStyle(color = Punk.Led, fontFamily = Dot, fontSize = 24.sp, letterSpacing = 1.sp)
    val jp = TextStyle(color = Punk.Ink, fontFamily = Dot, fontSize = 13.sp)
}

/**
 * For text that sits straight on the page (not inside a card): a soft paper-coloured edge keeps
 * it readable over the street print behind.
 */
fun TextStyle.onPage(): TextStyle = copy(shadow = Shadow(Punk.Screen, Offset.Zero, 12f))

private val CatPalette = listOf(
    Punk.Red, Punk.Blue, Punk.Pink, Punk.Yellow, Punk.Orange, Punk.Green, Punk.Violet, Punk.Ink,
)

fun catColor(categoryId: Long): Color = CatPalette[((categoryId % CatPalette.size + CatPalette.size) % CatPalette.size).toInt()]

/** Ink or white, whichever reads better on a sticker of colour [c]. */
fun onColor(c: Color): Color = if (c.luminance() > 0.45f) Punk.Ink else Punk.White

@Composable
fun Jets8Theme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Punk.Red, onPrimary = Punk.White,
        secondary = Punk.Yellow, onSecondary = Punk.Ink,
        background = Punk.Screen, onBackground = Punk.Ink,
        surface = Punk.Card, onSurface = Punk.Ink,
        surfaceVariant = Punk.PaperDim, onSurfaceVariant = Punk.Muted,
        outline = Punk.Ink, error = Punk.Red,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides Punk.Ink, content = content)
    }
}
