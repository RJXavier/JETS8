package com.rjxavier.jets8.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sqrt
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.rjxavier.jets8.R
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A one-off ring that runs out through the print from a point on screen (in root coordinates),
 * e.g. from SAVE SET when a set is saved. With animations off it never shows.
 */
object PrintRipple {
    var origin by mutableStateOf(Offset.Zero)
        private set
    var count by mutableIntStateOf(0)
        private set

    fun fire(at: Offset) { origin = at; count++ }
}

/** How far the current screen's list has scrolled, in px; the print drifts up at 0.4× of it. */
object StreetParallax {
    var scrolled by mutableFloatStateOf(0f)
}

/**
 * The street artwork printed as a faint two-colour halftone: a red plate for the image's tones
 * and an ink plate for its linework, offset half a cell like a screen print. The scene is about
 * twice the screen width; each tab shows its own [slice] (0 = left edge, 1 = right edge) and the
 * view pans along the street when the slice changes. The print fades out behind the top of the
 * screen so headers and summaries sit on clean paper.
 */
@Composable
fun StreetPrint(slice: Float?, modifier: Modifier = Modifier) {
    // Stay composed when a screen has no slice: fade out and hold the last position instead of
    // vanishing mid-transition, so coming back needs no reload and shows no blank frame.
    var lastSlice by remember { mutableFloatStateOf(slice ?: 0.5f) }
    if (slice != null) lastSlice = slice
    val pan by animateFloatAsState(lastSlice, Motion.long(), label = "street")
    val shown by animateFloatAsState(if (slice != null) 1f else 0f, Motion.short(), label = "streetAlpha")
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current.density
        val context = LocalContext.current
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        // Rendered at up to 2x so the dots stay crisp without a huge bitmap; drawn scaled to the screen.
        val renderScale = min(density, 2f)
        val renderWidth = (widthPx / density * renderScale).roundToInt()
        // At night the ink plate prints in cream, so the print is rebuilt for each theme.
        val night = Punk.isNight
        val ink = Punk.Ink
        val print by produceState(StreetPrintCache.peek(renderWidth, renderScale, night), renderWidth, renderScale, night) {
            value = StreetPrintCache.peek(renderWidth, renderScale, night)
                ?: withContext(Dispatchers.Default) { StreetPrintCache.get(context, renderWidth, renderScale, night, ink) }
        }
        val image = print ?: return@BoxWithConstraints
        val drawScale = density / renderScale
        val sceneW = (image.width * drawScale).roundToInt()
        val sceneH = (image.height * drawScale).roundToInt()
        PrintRippleLayer(renderScale = density)
        ComposeCanvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = shown
                    translationY = -0.4f * StreetParallax.scrolled
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Transparent, 0.38f to Color.Transparent, 0.7f to Color.Black),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            val left = -((sceneW - widthPx) * pan).roundToInt()
            val top = heightPx - sceneH
            drawImage(image, dstOffset = IntOffset(left, top), dstSize = IntSize(sceneW, sceneH))
        }
    }
}

/**
 * Draws the ripple: halftone dots on the print's own grid, swelling and turning orange where the
 * ring passes, over about a second and a half.
 */
@Composable
private fun PrintRippleLayer(renderScale: Float) {
    val count = PrintRipple.count
    var seen by remember { mutableIntStateOf(count) }
    val t = remember { Animatable(-1f) }
    LaunchedEffect(count) {
        if (count == seen) return@LaunchedEffect
        seen = count
        t.snapTo(0f)
        t.animateTo(1.6f, tween(1_500, easing = LinearEasing))
        t.snapTo(-1f)
    }
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    ComposeCanvas(Modifier.fillMaxSize().onGloballyPositioned { topLeft = it.positionInRoot() }) {
        val p = t.value
        if (p < 0f) return@ComposeCanvas
        val o = PrintRipple.origin - topLeft
        val cell = 4f * renderScale
        val radius = p * 300f * renderScale
        val band = 18f * renderScale
        val fade = ((1.6f - p) / 1.2f).coerceIn(0f, 1f)
        if (fade <= 0f) return@ComposeCanvas
        val rMax = 2.6f * renderScale
        // Only the cells near the ring are visited.
        val y0 = max(0f, o.y - radius - 3 * band); val y1 = min(size.height, o.y + radius + 3 * band)
        var y = floor(y0 / cell) * cell + cell / 2
        while (y < y1) {
            val dy = y - o.y
            var x = cell / 2
            while (x < size.width) {
                val dx = x - o.x
                val d = sqrt(dx * dx + dy * dy)
                val k = (d - radius) / band
                if (k > -3f && k < 3f) {
                    val ring = exp(-k * k)
                    if (ring > 0.05f) drawCircle(rippleColor(ring), radius = rMax * (0.4f + 0.6f * ring), center = Offset(x, y), alpha = 0.45f * ring * fade)
                }
                x += cell
            }
            y += cell
        }
    }
}

private val RippleOrange = Color(0xFFFF7A00)
private fun rippleColor(ring: Float) = lerp(Punk.Red, RippleOrange, ring)

/** Builds the halftone once per width and keeps it, so tabs and recompositions reuse it. */
private object StreetPrintCache {
    private const val CELL_DP = 4f
    private const val R_MIN_DP = 0.45f
    private const val R_MAX_DP = 2f
    private const val ALPHA = 0.09f
    private const val SCENE_WIDTHS = 2.1f   // scene width as a multiple of the screen width

    private const val NIGHT_ALPHA = 0.12f

    private var key: Triple<Int, Float, Boolean>? = null
    private var cached: ImageBitmap? = null

    @Synchronized
    fun peek(screenWidthPx: Int, scale: Float, night: Boolean): ImageBitmap? =
        cached?.takeIf { key == Triple(screenWidthPx, scale, night) }

    @Synchronized
    fun get(context: Context, screenWidthPx: Int, scale: Float, night: Boolean, ink: Color): ImageBitmap {
        val k = Triple(screenWidthPx, scale, night)
        cached?.let { if (key == k) return it }
        return render(context, screenWidthPx, scale, if (night) NIGHT_ALPHA else ALPHA, ink).also { key = k; cached = it }
    }

    private fun render(context: Context, screenWidthPx: Int, scale: Float, alpha: Float, inkColor: Color): ImageBitmap {
        val src = BitmapFactory.decodeResource(context.resources, R.drawable.street_art, BitmapFactory.Options().apply { inSampleSize = 2 })
        val sw = src.width
        val sh = src.height
        val pixels = IntArray(sw * sh).also { src.getPixels(it, 0, sw, 0, 0, sw, sh) }
        src.recycle()

        val w = (screenWidthPx * SCENE_WIDTHS).roundToInt()
        val h = (w.toFloat() * sh / sw).roundToInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cell = CELL_DP * scale
        val rMin = R_MIN_DP * scale
        val rMax = R_MAX_DP * scale

        fun pixel(x: Float, y: Float): Int {
            val px = (x / w * sw).toInt().coerceIn(0, sw - 1)
            val py = (y / h * sh).toInt().coerceIn(0, sh - 1)
            return pixels[py * sw + px]
        }
        // Red plate: luminance, so the image's tones (sky, walls, shadows) print as red.
        fun tone(c: Int): Float {
            val l = (0.299f * (c shr 16 and 0xFF) + 0.587f * (c shr 8 and 0xFF) + 0.114f * (c and 0xFF)) / 255f
            return ((0.8f - l) / 0.75f).coerceIn(0f, 1f)
        }
        // Ink plate: the brightest channel, so only black outlines and deep shadows print.
        fun ink(c: Int): Float {
            val v = max(max(c shr 16 and 0xFF, c shr 8 and 0xFF), c and 0xFF) / 255f
            return ((0.74f - v) / 0.5f).coerceIn(0f, 1f)
        }

        fun plate(color: Color, offset: Float, value: (Int) -> Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = android.graphics.Color.argb((alpha * 255).roundToInt(), (color.red * 255).roundToInt(), (color.green * 255).roundToInt(), (color.blue * 255).roundToInt())
            }
            var y = offset + cell / 2
            while (y < h) {
                var x = offset + cell / 2
                while (x < w) {
                    val d = value(pixel(x, y))
                    if (d >= 0.08f) canvas.drawCircle(x, y, rMin + (rMax - rMin) * d, paint)
                    x += cell
                }
                y += cell
            }
        }
        plate(Punk.Red, 0f, ::tone)
        plate(inkColor, cell / 2, ::ink)
        return out.asImageBitmap()
    }
}

/** Which slice of the street each screen shows; null keeps the screen on plain paper. */
fun streetSlice(route: String?): Float? = when {
    route == null -> null
    route == "log" -> 0.5f
    route.startsWith("track") -> 0.15f
    route == "calendar" -> 0.32f
    route == "progress" -> 0.68f
    route == "body" -> 0.85f
    route == "settings" -> 1f
    else -> null
}
