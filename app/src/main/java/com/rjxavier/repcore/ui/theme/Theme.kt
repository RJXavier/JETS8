package com.rjxavier.repcore.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Muted Y2K-futurism palette: off-black, bone white, mustard yellow, brick red. */
object Y2K {
    val Black = Color(0xFF0A0A0B)
    val Panel = Color(0xFF121214)
    val Panel2 = Color(0xFF1A1A1D)
    val Line = Color(0xFF2C2C31)
    val LineHi = Color(0xFF45454C)
    val White = Color(0xFFE6E3DC)
    val Dim = Color(0xFF8B8980)
    val Faint = Color(0xFF55544F)
    val Yellow = Color(0xFFC8A746)
    val YellowDim = Color(0xFF6E5E2C)
    val Red = Color(0xFFA9483E)
    val RedDim = Color(0xFF5A2B26)
}

/** Monospace type scale — terminal / HUD feel. */
object T {
    private val mono = FontFamily.Monospace
    val display = TextStyle(color = Y2K.White, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = 1.sp)
    val title = TextStyle(color = Y2K.White, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 2.sp)
    val body = TextStyle(color = Y2K.White, fontFamily = mono, fontSize = 14.sp)
    val bodyBold = TextStyle(color = Y2K.White, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    val label = TextStyle(color = Y2K.Dim, fontFamily = mono, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.5.sp)
    val tiny = TextStyle(color = Y2K.Faint, fontFamily = mono, fontSize = 9.sp, letterSpacing = 1.sp)
    val num = TextStyle(color = Y2K.White, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 22.sp)
    val button = TextStyle(color = Y2K.Black, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp)
}

/** Chamfered corners — the signature Y2K panel shape. */
val CutShape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
val SmallCut = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)

private val CatPalette = listOf(
    Y2K.Yellow, Y2K.Red, Color(0xFFB8B4A8), Color(0xFFB07A3A),
    Color(0xFF7E8A84), Color(0xFFD6CDB0), Color(0xFF8E4A5A), Color(0xFF9C8F5A),
)

fun catColor(categoryId: Long): Color = CatPalette[((categoryId % CatPalette.size + CatPalette.size) % CatPalette.size).toInt()]

@Composable
fun RepTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Y2K.Yellow, onPrimary = Y2K.Black,
        secondary = Y2K.Red, onSecondary = Y2K.White,
        background = Y2K.Black, onBackground = Y2K.White,
        surface = Y2K.Panel, onSurface = Y2K.White,
        surfaceVariant = Y2K.Panel2, onSurfaceVariant = Y2K.Dim,
        outline = Y2K.Line, error = Y2K.Red,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides Y2K.White, content = content)
    }
}
