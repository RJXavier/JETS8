package com.rjxavier.jets8.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import com.rjxavier.jets8.ui.theme.Punk
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import java.util.concurrent.Executors

/**
 * The background texture behind every screen and in the header bands. WASHI is the default;
 * the rest are picked in SYS. STREET keeps the old street-art halftone.
 */
enum class Backdrop(val label: String, val family: Family, val blurb: String) {
    WASHI("WASHI", Family.PAPER, "Long faint fibres, no motif. The default."),
    SEIGAIHA("SEIGAIHA", Family.PATTERN, "Sea waves: calm, lasting luck."),
    RISO("RISO", Family.PRINT, "Red and indigo, off register."),
    ASANOHA("ASANOHA", Family.PATTERN, "Hemp leaf: grows fast and straight."),
    KIKKO("KIKKŌ", Family.PATTERN, "Tortoise shell: long life."),
    SHIPPO("SHIPPŌ", Family.PATTERN, "Linked circles, an endless chain."),
    YAGASURI("YAGASURI", Family.PATTERN, "Arrow feathers, in the header only."),
    TONER("TONER", Family.PAPER, "Crisp photocopier specks."),
    SUMI("SUMI", Family.PAPER, "Soft ink clouds. Best at night."),
    HALFTONE("HALFTONE", Family.PRINT, "Dots fading toward the red rule."),
    STREET("STREET", Family.PRINT, "Street-art print behind every screen.");

    enum class Family { PAPER, PATTERN, PRINT }

    companion object {
        fun of(name: String?): Backdrop = entries.firstOrNull { it.name == name } ?: WASHI

        /** The texture in use; set from the saved setting at start and when it changes. */
        var current by mutableStateOf(WASHI)
    }
}

/**
 * Header band: paper plus the backdrop's header texture. [preview] draws coarser tiles, for the
 * small swatches in SYS.
 */
fun Modifier.headerTexture(backdrop: Backdrop = Backdrop.current, preview: Boolean = false, fadeUp: Boolean = false): Modifier = drawWithCache {
    val paper = Punk.Paper
    val layers = Textures.layers(backdrop, header = true, preview = preview, density = density)
    val fade = backdrop == Backdrop.HALFTONE
    onDrawBehind {
        drawRect(paper)
        layers?.forEach { drawRect(it) }
        // Halftone thins out toward the red rule, so the date sits on dots and the rule on paper.
        // [fadeUp] is for the bottom bar, whose rule is on top.
        if (fade) drawRect(
            if (fadeUp) Brush.verticalGradient(0.05f to paper, 1f to paper.copy(alpha = 0f))
            else Brush.verticalGradient(0f to paper.copy(alpha = 0f), 0.95f to paper),
        )
    }
}.wall(backdrop, header = true)

/**
 * Page texture, drawn over the screen colour, with a faint wash of the graffiti wall. For STREET
 * only the wall is drawn (the street print is a separate layer) so callers can stack both.
 */
fun Modifier.pageTexture(backdrop: Backdrop = Backdrop.current, preview: Boolean = false): Modifier = drawWithCache {
    val layers = Textures.layers(backdrop, header = false, preview = preview, density = density)
    onDrawBehind { layers?.forEach { drawRect(it) } }
}.wall(backdrop, header = false)

/**
 * Builds each texture as a few small tiles and repeats them, so a full screen costs one shader
 * per layer. Tiles are drawn on a background thread: until one is ready its surface shows plain
 * paper, then it redraws. The most recent tiles are kept, so switching tabs or themes back and
 * forth doesn't rebuild them.
 */
private object Textures {
    private data class Key(val b: Backdrop, val header: Boolean, val night: Boolean, val density: Float, val preview: Boolean)

    private val cache = object : LinkedHashMap<Key, List<Brush>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, List<Brush>>) = size > 30
    }
    private val pending = HashSet<Key>()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "textures").apply { isDaemon = true } }

    /** Bumped when a tile set finishes, so surfaces that drew without it redraw. */
    private var built by mutableIntStateOf(0)

    fun layers(b: Backdrop, header: Boolean, preview: Boolean, density: Float): List<Brush>? {
        built // read, so the caller's draw cache is invalidated when new tiles arrive
        val night = Punk.isNight
        val k = Key(b, header, night, density, preview)
        synchronized(this) {
            cache[k]?.let { return it }
            if (!pending.add(k)) return null
        }
        // Colours are read here, on the caller's thread, where the palette is current.
        val c = Ink(
            ink = Punk.Ink.toArgb(),
            red = Punk.Red.toArgb(),
            hi = Punk.Yellow.toArgb(),
            indigo = (if (night) Color(0xFF6E7BD6) else Color(0xFF26305E)).toArgb(),
            paper = Punk.Paper.toArgb(),
        )
        worker.execute {
            val brushes = build(b, header, c, density, preview)
            synchronized(this) { cache[k] = brushes; pending.remove(k) }
            built++
        }
        return null
    }

    private class Ink(val ink: Int, val red: Int, val hi: Int, val indigo: Int, val paper: Int)

    private fun build(b: Backdrop, header: Boolean, c: Ink, density: Float, preview: Boolean): List<Brush> {
        // Tiles are drawn at up to 2.5 px per dp (1.5 for previews) and scaled to the screen.
        val s = min(density, if (preview) 1.5f else 2.5f)
        val t = Tiles(s, density)
        return if (header) when (b) {
            Backdrop.WASHI -> listOf(t.fibre(c.ink, 0.7f, -0.48f, seed = 11), t.grain(c.ink))
            Backdrop.SEIGAIHA -> listOf(t.seigaiha(14f, c.hi, 0.45f, fill = c.paper), t.grain(c.ink))
            Backdrop.RISO -> listOf(t.seigaiha(14f, c.indigo, 0.14f, fill = c.paper), t.seigaiha(14f, c.red, 0.18f, offset = 2f), t.grain(c.ink, 1.3f))
            Backdrop.ASANOHA -> listOf(t.asanoha(26f, c.hi, 0.3f), t.grain(c.ink, 0.7f))
            Backdrop.KIKKO -> listOf(t.kikko(11f, c.red, 0.22f), t.grain(c.ink, 0.7f))
            Backdrop.SHIPPO -> listOf(t.shippo(10f, c.hi, 0.3f), t.grain(c.ink, 0.7f))
            Backdrop.YAGASURI -> listOf(t.tint(c.indigo, 0.10f), t.yagasuri(14f, c.red, 0.18f), t.grain(c.ink))
            Backdrop.TONER -> listOf(t.specks(c.ink, seed = 9), t.grain(c.ink))
            Backdrop.SUMI -> listOf(t.sumi(c.ink, 0.35f, -0.12f, cells = 4, seed = 8), t.grain(c.ink))
            Backdrop.HALFTONE -> listOf(t.dots(c.ink, 0.4f, 6f, 1.3f))
            Backdrop.STREET -> listOf(t.dots(c.ink, 0.10f, 6f, 1f))
        } else when (b) {
            Backdrop.WASHI -> listOf(t.fibre(c.ink, 0.6f, -0.42f, seed = 7), t.grain(c.ink, 0.8f))
            Backdrop.SEIGAIHA -> listOf(t.seigaiha(20f, c.ink, 0.05f), t.grain(c.ink))
            Backdrop.RISO -> listOf(t.seigaiha(20f, c.indigo, 0.05f), t.seigaiha(20f, c.red, 0.06f, offset = 2f), t.grain(c.ink, 1.2f))
            Backdrop.ASANOHA -> listOf(t.asanoha(36f, c.ink, 0.07f), t.grain(c.ink, 0.7f))
            Backdrop.KIKKO -> listOf(t.kikko(16f, c.ink, 0.06f), t.grain(c.ink, 0.7f))
            Backdrop.SHIPPO -> listOf(t.shippo(14f, c.ink, 0.06f), t.grain(c.ink, 0.7f))
            Backdrop.YAGASURI -> listOf(t.grain(c.ink, 0.9f))
            Backdrop.TONER -> listOf(t.specks(c.ink, seed = 5), t.grain(c.ink))
            Backdrop.SUMI -> listOf(t.sumi(c.ink, 0.3f, -0.1f, cells = 3, seed = 4), t.grain(c.ink, 0.8f))
            Backdrop.HALFTONE -> listOf(t.grain(c.ink, 0.9f))
            Backdrop.STREET -> emptyList()
        }
    }
}

/** Draws one tile at [s] px per dp; the brush scales it to the screen's [density]. */
private class Tiles(val s: Float, val density: Float) {
    private fun px(dp: Float) = (dp * s).roundToInt().coerceAtLeast(2)

    private fun brush(bmp: Bitmap): Brush {
        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val k = density / s
        if (k != 1f) shader.setLocalMatrix(Matrix().apply { setScale(k, k) })
        return ShaderBrush(shader)
    }

    private fun withAlpha(color: Int, a: Float): Int =
        (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).roundToInt() shl 24)

    private fun stroke(color: Int, a: Float, widthDp: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = widthDp * s; this.color = withAlpha(color, a); strokeCap = Paint.Cap.ROUND
    }

    // ── noise ──

    /**
     * Tileable fractal value noise in 0..1, [cx] × [cy] cells across the tile at the first octave.
     * Each octave doubles the cells and halves the weight.
     */
    private fun noise(w: Int, h: Int, cx: Int, cy: Int, octaves: Int, seed: Int): FloatArray {
        val out = FloatArray(w * h)
        var amp = 1f; var total = 0f
        for (o in 0 until octaves) {
            val gx = cx shl o; val gy = cy shl o
            val r = Random(seed * 31 + o)
            val grid = FloatArray(gx * gy) { r.nextFloat() }
            for (y in 0 until h) {
                val fy = y.toFloat() / h * gy
                val y0 = floor(fy).toInt(); val ty = smooth(fy - y0)
                val r0 = (y0 % gy) * gx; val r1 = ((y0 + 1) % gy) * gx
                for (x in 0 until w) {
                    val fx = x.toFloat() / w * gx
                    val x0 = floor(fx).toInt(); val tx = smooth(fx - x0)
                    val a0 = x0 % gx; val a1 = (x0 + 1) % gx
                    val top = grid[r0 + a0] + (grid[r0 + a1] - grid[r0 + a0]) * tx
                    val bot = grid[r1 + a0] + (grid[r1 + a1] - grid[r1 + a0]) * tx
                    out[y * w + x] += (top + (bot - top) * ty) * amp
                }
            }
            total += amp; amp *= 0.5f
        }
        for (i in out.indices) out[i] /= total
        return out
    }

    private fun smooth(t: Float) = t * t * (3 - 2 * t)

    /** Noise mapped to alpha = a·n + b in [color]. */
    private fun noiseTile(sizeDp: Float, cx: Int, cy: Int, octaves: Int, a: Float, b: Float, color: Int, seed: Int): Brush {
        val n = px(sizeDp)
        val v = noise(n, n, cx, cy, octaves, seed)
        val pixels = IntArray(n * n) { withAlpha(color, a * v[it] + b) }
        return brush(Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888))
    }

    /** Fine paper grain, about one cell per 1.4dp. */
    fun grain(color: Int, k: Float = 1f): Brush {
        val n = px(96f)
        val v = noise(n, n, (n / (1.4f * s)).roundToInt().coerceAtLeast(8), (n / (1.4f * s)).roundToInt().coerceAtLeast(8), 1, 3)
        val pixels = IntArray(n * n) { val x = v[it]; withAlpha(color, 0.10f * k * x * x * x) }
        return brush(Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888))
    }

    /** Long, sparse fibres running sideways, like kozo paper held to the light. */
    fun fibre(color: Int, a: Float, b: Float, seed: Int) = noiseTile(160f, 2, 48, 2, a, b, color, seed)

    /** Large soft ink clouds. */
    fun sumi(color: Int, a: Float, b: Float, cells: Int, seed: Int) = noiseTile(200f, cells, cells, 3, a, b, color, seed)

    /** Sparse, hard toner specks: noise cut off at a high threshold. */
    fun specks(color: Int, seed: Int): Brush {
        val n = px(120f)
        val cells = (120f / 1.6f).roundToInt()
        val v = noise(n, n, cells, cells, 2, seed)
        val pixels = IntArray(n * n) { if (v[it] > 0.8f) withAlpha(color, 0.45f) else 0 }
        return brush(Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888))
    }

    // ── flat ──

    fun tint(color: Int, a: Float): Brush {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(withAlpha(color, a))
        return brush(bmp)
    }

    fun dots(color: Int, a: Float, spacingDp: Float, radiusDp: Float): Brush {
        val n = px(spacingDp)
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawCircle(n / 2f, n / 2f, radiusDp * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = withAlpha(color, a) })
        return brush(bmp)
    }

    // ── wagara ──

    /** Seigaiha waves: rows of overlapping scallops, each with four rings. */
    fun seigaiha(rDp: Float, color: Int, a: Float, fill: Int? = null, offset: Float = 0f): Brush {
        val r = rDp * s
        val w = px(2 * rDp); val h = px(rDp)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val line = stroke(color, a, 1f)
        val paint = fill?.let { Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = it } }
        val o = offset * s
        // Rows top to bottom so each lower scallop covers the one above it.
        for (row in -2..3) for (col in -1..2) {
            val x = col * w + (if (row % 2 != 0) w / 2f else 0f) + o
            val y = row * h / 2f + o
            paint?.let { cv.drawCircle(x, y, r, it) }
            for (k in floatArrayOf(1f, 0.75f, 0.5f, 0.25f)) cv.drawCircle(x, y, r * k - s / 2, line)
        }
        return brush(bmp)
    }

    /** Asanoha hemp leaf: a triangle lattice with each triangle split to its centre. */
    fun asanoha(sideDp: Float, color: Int, a: Float): Brush {
        val side = sideDp * s
        val th = side * sqrt(3f) / 2
        val w = side.roundToInt(); val h = (2 * th).roundToInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = stroke(color, a, 0.8f)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = cv.drawLine(x1, y1, x2, y2, p)
        for (r in -1..2) for (i in -2..2) {
            val x = i * side + (if (r % 2 != 0) side / 2 else 0f)
            val y = r * th
            val tris = listOf(
                floatArrayOf(x, y + th, x + side, y + th, x + side / 2, y),
                floatArrayOf(x + side / 2, y, x + 1.5f * side, y, x + side, y + th),
            )
            for (t in tris) {
                val cx = (t[0] + t[2] + t[4]) / 3; val cy = (t[1] + t[3] + t[5]) / 3
                line(t[0], t[1], t[2], t[3]); line(t[2], t[3], t[4], t[5]); line(t[4], t[5], t[0], t[1])
                for (k in 0..2) line(t[2 * k], t[2 * k + 1], cx, cy)
            }
        }
        return brush(bmp)
    }

    /** Kikkō: tortoise-shell hexagons drawn as a double line. */
    fun kikko(rDp: Float, color: Int, a: Float): Brush {
        val r = rDp * s
        val hh = sqrt(3f) * r
        val w = (3 * r).roundToInt(); val h = hh.roundToInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val outer = stroke(color, a, 1f); val inner = stroke(color, a, 0.7f)
        fun hex(cx: Float, cy: Float, rr: Float): Path = Path().apply {
            for (k in 0..5) {
                val ang = PI / 3 * k
                val x = cx + rr * cos(ang).toFloat(); val y = cy + rr * sin(ang).toFloat()
                if (k == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        for (i in -1..3) for (j in -1..2) {
            val cx = i * 1.5f * r
            val cy = j * hh + (if (i % 2 != 0) hh / 2 else 0f)
            cv.drawPath(hex(cx, cy, r), outer)
            cv.drawPath(hex(cx, cy, r * 0.72f), inner)
        }
        return brush(bmp)
    }

    /** Shippō: interlocking circles. */
    fun shippo(rDp: Float, color: Int, a: Float): Brush {
        val r = rDp * s
        val n = (2 * r).roundToInt()
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = stroke(color, a, 1f)
        for ((x, y) in listOf(0f to 0f, 2 * r to 0f, 0f to 2 * r, 2 * r to 2 * r, r to r)) cv.drawCircle(x, y, r, p)
        return brush(bmp)
    }

    /** Yagasuri: columns of arrow-feather chevrons, alternate columns half a step down. */
    fun yagasuri(cellDp: Float, color: Int, a: Float): Brush {
        val c = cellDp * s
        val n = (2 * c).roundToInt()
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = withAlpha(color, a) }
        fun feather(x: Float, y: Float) = cv.drawPath(Path().apply {
            moveTo(x, y); lineTo(x + c / 2, y + c / 2); lineTo(x + c, y); lineTo(x + c, y + c)
            lineTo(x + c / 2, y + 1.5f * c); lineTo(x, y + c); close()
        }, p)
        feather(0f, -c); feather(0f, c); feather(c, 0f); feather(c, -2 * c); feather(c, 2 * c)
        return brush(bmp)
    }
}
