package com.rjxavier.jets8.ui.components

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.rjxavier.jets8.R
import com.rjxavier.jets8.ui.theme.Punk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.concurrent.Executors

/**
 * The graffiti wall: eight photos of real walls (Unsplash) merged into one grey image and
 * recoloured here through gradient maps. The splash shows it in full colour; every background lays
 * a tint of it over its own pattern, stronger in the header band than on the page.
 */
object Wall {
    /** The splash colourway, dark to light. */
    val TOXIC = listOf(Color(0xFF16131F), Color(0xFF157A43), Color(0xFF1FA35B), Color(0xFFFFD400), Color(0xFFFBF6EC))

    private lateinit var res: Resources
    fun init(ctx: Context) { res = ctx.applicationContext.resources }

    private class Grey(val w: Int, val h: Int, val px: ByteArray)
    private var full: Grey? = null
    private var half: Grey? = null

    /**
     * Grey levels, decoded once. Background tints use a half-size copy (width a multiple of 4, so
     * alpha-only rows pack with no padding); they are faint and scaled up anyway.
     */
    @Synchronized
    private fun grey(small: Boolean): Grey {
        if (small) half?.let { return it }
        val b = BitmapFactory.decodeResource(res, R.drawable.graffiti_wall)
        val h = half ?: read(Bitmap.createScaledBitmap(b, b.width / 8 * 4, b.height / 2, true)).also { half = it }
        return if (small) h else (full ?: read(b).also { full = it })
    }

    private fun read(b: Bitmap): Grey {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return Grey(b.width, b.height, ByteArray(px.size) { (px[it] shr 16).toByte() })
    }

    /** Maps each grey level through [stops] (dark to light, alpha included). */
    private fun paint(g: Grey, stops: List<Color>): ImageBitmap {
        val lut = IntArray(256) { i ->
            val t = i / 255f * (stops.size - 1)
            val k = t.toInt().coerceAtMost(stops.size - 2)
            lerpArgb(stops[k], stops[k + 1], t - k)
        }
        val out = IntArray(g.px.size) { lut[g.px[it].toInt() and 0xFF] }
        return Bitmap.createBitmap(out, g.w, g.h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun lerpArgb(a: Color, b: Color, t: Float): Int =
        Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t).toArgb()

    private var splashImage: ImageBitmap? = null

    /** The full-size wall in the splash colourway, painted once. Null if it can't be loaded (low memory). */
    suspend fun splash(): ImageBitmap? = withContext(Dispatchers.Default) {
        // The wall is decoration: on failure the splash shows its plain backing colour instead.
        runCatching { synchronized(this@Wall) { splashImage ?: paint(grey(false), TOXIC).also { splashImage = it } } }.getOrNull()
    }

    /** Frees the splash image once the splash has gone; the backgrounds use their own copies. */
    fun splashDone() = synchronized(this) { splashImage = null; full = null }

    // ── Background tints ──

    /**
     * Coverage masks shared by every background: where the wall is dark, darkest, light and
     * lightest. Each background colours them as it draws, so eleven backgrounds cost four small
     * alpha-only images. STREET instead takes the splash colourway, painted in full.
     */
    private class Masks(val dark: ImageBitmap, val deep: ImageBitmap, val light: ImageBitmap, val bright: ImageBitmap, val streetHead: ImageBitmap, val streetPage: ImageBitmap)

    @Volatile private var masks: Masks? = null
    private var building = false
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "wall").apply { isDaemon = true } }

    /** Bumped when the masks are ready, so surfaces that drew without them redraw. */
    private var built by mutableIntStateOf(0)

    private fun masks(): Masks? {
        built // read, so the caller's draw is invalidated when the masks arrive
        masks?.let { return it }
        synchronized(this) {
            if (!building) {
                building = true
                worker.execute {
                    // On failure (low memory) the backgrounds simply go without the wall.
                    masks = runCatching { grey(true) }.mapCatching { g -> Masks(
                        mask(g) { 255 - it }, mask(g) { (255 - 2 * it).coerceAtLeast(0) },
                        mask(g) { it }, mask(g) { (2 * it - 255).coerceAtLeast(0) },
                        paint(g, TOXIC.map { it.copy(alpha = 0.6f) }), paint(g, TOXIC.map { it.copy(alpha = 0.15f) }),
                    ) }.getOrNull() ?: return@execute
                    built++
                }
            }
        }
        return null
    }

    private fun mask(g: Grey, f: (Int) -> Int): ImageBitmap {
        val b = Bitmap.createBitmap(g.w, g.h, Bitmap.Config.ALPHA_8)
        b.copyPixelsFromBuffer(ByteBuffer.wrap(ByteArray(g.px.size) { f(g.px[it].toInt() and 0xFF).toByte() }))
        return b.asImageBitmap()
    }

    /**
     * What [b] lays over its pattern: masks and the colour each prints in. Day: the dark paint shows
     * in the background's ink and light parts leave the paper alone. Night: the reverse, light paint
     * glows faintly. Two-tone backgrounds put the second ink in the deepest (or brightest) parts.
     */
    private fun layers(m: Masks, b: Backdrop, header: Boolean, night: Boolean): List<Pair<ImageBitmap, Color?>> {
        if (b == Backdrop.STREET) return listOf((if (header) m.streetHead else m.streetPage) to null)
        val inks = tint(b, header, night)
        val (wide, narrow) = if (night) m.light to m.bright else m.dark to m.deep
        return listOf(wide to inks[0]) + inks.drop(1).map { narrow to it }
    }

    /**
     * The inks [b] prints the wall in, alpha included: the first covers the wide (dark by day, light
     * at night) parts, a second the narrow extreme. Empty for STREET, which uses the full colourway.
     */
    internal fun tint(b: Backdrop, header: Boolean, night: Boolean): List<Color> {
        if (b == Backdrop.STREET) return emptyList()
        val red = if (night) Color(0xFFFF5A4F) else Punk.Red
        val indigo = if (night) Color(0xFF6E7BD6) else Color(0xFF26305E)
        val gold = if (night) Punk.Yellow else Color(0xFFC9A400)
        val grey = if (night) Color(0xFFCFC6D8) else Color(0xFF4A4550)
        val tones = when (b) {
            Backdrop.WASHI -> listOf(if (night) Color(0xFFB9A88A) else Color(0xFF8C7A5A))
            Backdrop.SEIGAIHA, Backdrop.ASANOHA, Backdrop.SHIPPO -> listOf(gold)
            Backdrop.RISO, Backdrop.YAGASURI -> listOf(indigo, red)
            Backdrop.KIKKO -> listOf(red)
            else -> listOf(grey)
        }
        // Lighter where red is in the mix, so the red TODAY and the red rule still read.
        val s = when {
            !header -> if (night) 0.09f else 0.2f
            night -> 0.3f
            red in tones -> 0.4f
            else -> 0.55f
        }
        return if (tones.size == 1) listOf(tones[0].copy(alpha = s))
        else listOf(tones[1].copy(alpha = s * 0.9f), tones[0].copy(alpha = s))
    }

    /**
     * Draws [b]'s wall tint pinned to the screen: [origin] is where the surface sits in the window
     * and [screenWidth] the window width, so a header and the page under it show one continuous
     * wall. Draws nothing until the masks are ready.
     */
    internal fun DrawScope.drawWall(b: Backdrop, header: Boolean, origin: Offset, screenWidth: Float) {
        val m = masks() ?: return
        for ((img, color) in layers(m, b, header, Punk.isNight)) {
            val bmp = img.asAndroidBitmap()
            val scale = screenWidth / bmp.width
            val shader = BitmapShader(bmp, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate(-origin.x, -origin.y) })
            drawRect(ShaderBrush(shader), colorFilter = color?.let { ColorFilter.tint(it, BlendMode.SrcIn) })
        }
    }
}

/** Lays [backdrop]'s wall tint over whatever this surface draws behind it, pinned to the screen. */
fun Modifier.wall(backdrop: Backdrop, header: Boolean): Modifier = this then WallElement(backdrop, header)

private data class WallElement(val backdrop: Backdrop, val header: Boolean) : ModifierNodeElement<WallNode>() {
    override fun create() = WallNode(backdrop, header)
    override fun update(node: WallNode) {
        node.backdrop = backdrop; node.header = header; node.invalidateDraw()
    }
}

private class WallNode(var backdrop: Backdrop, var header: Boolean) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var origin = Offset.Zero
    private var screenWidth = 0f

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val o = coordinates.positionInRoot()
        val w = coordinates.findRootCoordinates().size.width.toFloat()
        if (o != origin || w != screenWidth) { origin = o; screenWidth = w; invalidateDraw() }
    }

    override fun ContentDrawScope.draw() {
        if (screenWidth > 0f) with(Wall) { drawWall(backdrop, header, origin, screenWidth) }
        drawContent()
    }
}
