package com.rjxavier.repcore.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.repcore.R

/**
 * Full Y2K palette: chrome, frosted glass, aqua "bubble" blue, hot pink, holographic pastels.
 * Role names are kept short so screens read naturally (Y2K.Blue = primary accent, Y2K.Ink = text).
 */
object Y2K {
    // text
    val Ink = Color(0xFF0B1A3A)
    val Muted = Color(0xFF5B6A8A)
    val Faint = Color(0xFF8E9AB3)

    // accents
    val Blue = Color(0xFF0A63E0)
    val BlueDim = Color(0xFF9FC4F5)
    val Aqua = Color(0xFF33B6FF)
    val Cyan = Color(0xFF5EE7FF)
    val Pink = Color(0xFFD81B9A)
    val PinkGlow = Color(0xFFFF7AD9)
    val Violet = Color(0xFF3A2AA8)
    val Mint = Color(0xFF0A9A6A)

    // surfaces
    val Base = Color(0xFFEAF2FF)
    val Snow = Color(0xFFFFFFFF)
    val Track = Color(0xFFDCE4F0)
    val Line = Color(0xFFB9C6DA)
    val LineHi = Color(0xFF8392A8)
    val Night = Color(0xFF0B1236)
    val NightViolet = Color(0xFF24135E)
    val NightGrid = Color(0xFF3D4B9A)

    val Holo = listOf(Color(0xFFFF7AD9), Color(0xFFFFD36E), Color(0xFF7AFFC1), Color(0xFF6EC8FF), Color(0xFFB98CFF))

    /** Polished-chrome vertical gradient with the hard "horizon" in the middle. */
    val Chrome = Brush.verticalGradient(
        0f to Color(0xFFFFFFFF), 0.47f to Color(0xFF8AA0BD), 0.53f to Color(0xFF2B3F60), 1f to Color(0xFFC7D6EA),
    )
    val HoloBrush = Brush.horizontalGradient(Holo)
    val GlassBrush = Brush.verticalGradient(listOf(Color(0xE6FFFFFF), Color(0x80FFFFFF)))
    val TileBrush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFDFE8F3)))
    val BarBrush = Brush.verticalGradient(listOf(Color(0xF2FFFFFF), Color(0xB3AAC3E1)))
    val NightBrush = Brush.verticalGradient(listOf(Night, NightViolet))

    /** Glossy bubble gradient for a given hue (light top, hard mid-line, deep bottom). */
    fun gloss(c: Color): Brush = Brush.verticalGradient(
        0f to lerp(c, Color.White, 0.65f),
        0.46f to lerp(c, Color.White, 0.12f),
        0.54f to lerp(c, Color.Black, 0.18f),
        1f to lerp(c, Color.White, 0.25f),
    )

    val SilverGloss = Brush.verticalGradient(
        0f to Color(0xFFFFFFFF), 0.48f to Color(0xFFD7DEE8), 0.52f to Color(0xFFB3BFCE), 1f to Color(0xFFEEF2F7),
    )
}

private val Orbitron = FontFamily(
    Font(R.font.orbitron_medium, FontWeight.Medium),
    Font(R.font.orbitron_extrabold, FontWeight.ExtraBold),
)
private val Rajdhani = FontFamily(
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold),
)

private val glow = Shadow(color = Color(0x660A3C9A), offset = Offset(0f, 1.5f), blurRadius = 2f)

/** Orbitron for display/numbers, Rajdhani for everything you read. */
@OptIn(ExperimentalTextApi::class)
object T {
    val display = TextStyle(color = Y2K.Ink, fontFamily = Orbitron, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, letterSpacing = 1.sp)
    val logo = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, letterSpacing = 1.5.sp, brush = Y2K.Chrome)
    val title = TextStyle(color = Y2K.Ink, fontFamily = Orbitron, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, letterSpacing = 1.sp)
    val body = TextStyle(color = Y2K.Ink, fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    val bodyBold = TextStyle(color = Y2K.Ink, fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    val label = TextStyle(color = Y2K.Muted, fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.8.sp)
    val tiny = TextStyle(color = Y2K.Faint, fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.5.sp)
    val num = TextStyle(color = Y2K.Ink, fontFamily = Orbitron, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
    val button = TextStyle(color = Y2K.Snow, fontFamily = Orbitron, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.sp, shadow = glow)
    val holo = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 13.sp, brush = Y2K.HoloBrush)
}

/** Soft bubbly corners everywhere. */
val PanelShape = RoundedCornerShape(18.dp)
val ControlShape = RoundedCornerShape(12.dp)
val PillShape = RoundedCornerShape(50)

private val CatPalette = listOf(
    Color(0xFF0A63E0), Color(0xFFD81B9A), Color(0xFF6A3FD8), Color(0xFF0AA6B8),
    Color(0xFFE07A0A), Color(0xFF0A9A6A), Color(0xFF8A5CF0), Color(0xFF4A6A9A),
)

fun catColor(categoryId: Long): Color = CatPalette[((categoryId % CatPalette.size + CatPalette.size) % CatPalette.size).toInt()]

@Composable
fun RepTheme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Y2K.Blue, onPrimary = Y2K.Snow,
        secondary = Y2K.Pink, onSecondary = Y2K.Snow,
        background = Y2K.Base, onBackground = Y2K.Ink,
        surface = Y2K.Snow, onSurface = Y2K.Ink,
        surfaceVariant = Y2K.Track, onSurfaceVariant = Y2K.Muted,
        outline = Y2K.Line, error = Y2K.Pink,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides Y2K.Ink, content = content)
    }
}
