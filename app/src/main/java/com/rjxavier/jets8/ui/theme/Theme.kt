package com.rjxavier.jets8.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.R

/** The colours that change between day and night; the sticker colours stay the same in both. */
class Palette(
    val paper: Color,
    val paperDim: Color,
    val screen: Color,
    val hair: Color,
    val quiet: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val blue: Color,
    /** Fill and text of a selected segment or boxed chip. */
    val sel: Color,
    val onSel: Color,
    val dark: Boolean,
)

private val DayPalette = Palette(
    paper = Color(0xFFEFE9DC),
    paperDim = Color(0xFFF7F4EE),
    screen = Color(0xFFF2EEE6),
    hair = Color(0x14111111),
    quiet = Color(0xFFD3CCBF),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF111111),
    muted = Color(0xFF5C574E),
    faint = Color(0xFF6F6A60),
    blue = Color(0xFF1F5BFF),
    sel = Color(0xFF111111),
    onSel = Color(0xFFFFD400),
    dark = false,
)

/** Night: black paper and cream ink, so the cards read like inverted stickers. */
private val NightPalette = Palette(
    paper = Color(0xFF1B1A18),
    paperDim = Color(0xFF1F1E1B),
    screen = Color(0xFF141312),
    hair = Color(0x1FEFE9DC),
    quiet = Color(0xFF3A3733),
    card = Color(0xFF22201D),
    ink = Color(0xFFEFE9DC),
    muted = Color(0xFFB3AC9F),
    faint = Color(0xFF948D80),
    blue = Color(0xFF6E96FF),
    sel = Color(0xFFFFD400),
    onSel = Color(0xFF111111),
    dark = true,
)

private var palette by mutableStateOf(DayPalette)

/**
 * Shibuya punk / sticker-bomb palette: cream paper, black ink, signal red and safety yellow,
 * with blue and pink as secondary sticker colours. LED boards are black with yellow digits in
 * both themes. Reading a colour here inside a composable follows the day/night switch.
 */
object Punk {
    // paper & ink (change at night)
    val Paper get() = palette.paper
    val PaperDim get() = palette.paperDim
    /** Plain screen background; the halftone paper is kept for header bands. */
    val Screen get() = palette.screen
    /** Hairline between rows inside a card. */
    val Hair get() = palette.hair
    /** Unselected bars and other quiet fills. */
    val Quiet get() = palette.quiet
    val Card get() = palette.card
    val Ink get() = palette.ink
    val Muted get() = palette.muted
    val Faint get() = palette.faint
    val Blue get() = palette.blue
    val Sel get() = palette.sel
    val OnSel get() = palette.onSel
    val isNight get() = palette.dark

    // fixed
    val White = Color(0xFFFFFFFF)
    /** Always black: LED boards, hazard tape and text on light stickers. */
    val Black = Color(0xFF111111)

    // stickers
    val Red = Color(0xFFE10600)
    val Yellow = Color(0xFFFFD400)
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

/**
 * Every text style in the app. Dela Gothic One for headings and buttons, Space Mono for
 * reading, DotGothic16 for LED boards. Screens pick a style here instead of setting sizes.
 */
object T {
    // headings (Dela)
    val display get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 22.sp)
    /** Big numbers in headline cards. */
    val headline get() = display
    /** Month or day title in a header band. */
    val navTitle get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 19.sp)
    /** ‹ › arrows. */
    val arrow get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 20.sp)
    /** Day number in a list's date block. */
    val dayNum get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 18.sp)
    val head get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 16.sp)
    /** Fold arrows and small glyph buttons. */
    val glyph get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 15.sp)
    val title get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 13.sp)
    val button get() = TextStyle(color = Punk.White, fontFamily = Dela, fontSize = 13.sp, letterSpacing = 0.5.sp)
    val chip get() = TextStyle(color = Punk.Ink, fontFamily = Dela, fontSize = 11.sp)

    // reading (Space Mono)
    val body get() = TextStyle(color = Punk.Ink, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 14.sp)
    val bodyBold get() = TextStyle(color = Punk.Ink, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    /** Numbers in tables and compare rows. */
    val cell get() = TextStyle(color = Punk.Ink, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    /** Day numbers in the month grid. */
    val calDay get() = TextStyle(color = Punk.Ink, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 13.sp)
    val label get() = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 12.sp)
    /** Small letter-spaced caption used for section labels. */
    val caps get() = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.4.sp)
    /** Tiny caption under a date block. */
    val micro get() = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 1.sp)
    val tiny get() = TextStyle(color = Punk.Muted, fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 11.sp)

    // LED boards (DotGothic16)
    val led get() = TextStyle(color = Punk.Led, fontFamily = Dot, fontSize = 24.sp, letterSpacing = 1.sp)
    /** Number inputs on LED steppers. */
    val ledInput get() = led.copy(fontSize = 26.sp)
    /** The rest timer countdown. */
    val ledTimer get() = led.copy(fontSize = 26.sp, letterSpacing = 3.sp)
    /** Small LED captions, e.g. an empty chart. */
    val ledSmall get() = led.copy(fontSize = 14.sp)
    /** Smaller LED field text. */
    val ledField get() = led.copy(fontSize = 20.sp)
    val jp get() = TextStyle(color = Punk.Ink, fontFamily = Dot, fontSize = 13.sp)
    /** The splash screen's wordmark and tag. */
    val splashLogo get() = TextStyle(color = Punk.Paper, fontFamily = Dela, fontSize = 54.sp)
    val splashTag get() = jp.copy(color = Punk.Black, fontSize = 15.sp)
    /** Japanese label in a header band. */
    val jpSmall get() = jp.copy(color = Punk.Faint, fontSize = 12.sp)
}

/** Shared animation timings and easing, so everything moves at the same pace. */
object Motion {
    /** Material's "emphasized" curve: quick to start, soft to land. */
    val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val PRESS = 70
    const val QUICK = 140
    const val SHORT = 200
    const val MEDIUM = 280
    const val LONG = 450

    fun <T> quick(): FiniteAnimationSpec<T> = tween(QUICK, easing = Ease)
    fun <T> short(): FiniteAnimationSpec<T> = tween(SHORT, easing = Ease)
    fun <T> medium(): FiniteAnimationSpec<T> = tween(MEDIUM, easing = Ease)
    fun <T> long(): FiniteAnimationSpec<T> = tween(LONG, easing = Ease)
}

/**
 * For text that sits straight on the page (not inside a card): a soft page-coloured edge keeps
 * it readable over the street print behind.
 */
fun TextStyle.onPage(): TextStyle = copy(shadow = Shadow(Punk.Screen, Offset.Zero, 12f))

private val CatPalette = listOf(
    Punk.Red, Color(0xFF1F5BFF), Punk.Pink, Punk.Yellow, Punk.Orange, Punk.Green, Punk.Violet, Color(0xFF8A8578),
)

fun catColor(categoryId: Long): Color = CatPalette[((categoryId % CatPalette.size + CatPalette.size) % CatPalette.size).toInt()]

/** Black or white, whichever reads better on a sticker of colour [c]. */
fun onColor(c: Color): Color = if (c.luminance() > 0.45f) Punk.Black else Punk.White

/** Day, night, or follow the phone. Stored as its ordinal. */
enum class ThemeMode { AUTO, DAY, NIGHT }

@Composable
fun Jets8Theme(mode: ThemeMode = ThemeMode.AUTO, content: @Composable () -> Unit) {
    val night = when (mode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
    }
    val p = if (night) NightPalette else DayPalette
    // Swap the palette before anything below reads it, so the first frame is already right.
    if (palette !== p) palette = p
    val scheme = if (night) {
        darkColorScheme(
            primary = Punk.Red, onPrimary = Punk.White, secondary = Punk.Yellow, onSecondary = Punk.Black,
            background = p.screen, onBackground = p.ink, surface = p.card, onSurface = p.ink,
            surfaceVariant = p.paperDim, onSurfaceVariant = p.muted, outline = p.ink, error = Punk.Red,
        )
    } else {
        lightColorScheme(
            primary = Punk.Red, onPrimary = Punk.White, secondary = Punk.Yellow, onSecondary = Punk.Black,
            background = p.screen, onBackground = p.ink, surface = p.card, onSurface = p.ink,
            surfaceVariant = p.paperDim, onSurfaceVariant = p.muted, outline = p.ink, error = Punk.Red,
        )
    }
    // Large system font sizes are honoured up to 1.3x; beyond that the fixed-width number
    // cells and LED boards would cut their values off.
    val d = LocalDensity.current
    val capped = Density(d.density, d.fontScale.coerceAtMost(1.3f))
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides p.ink, LocalDensity provides capped, content = content)
    }
}
