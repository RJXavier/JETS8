package com.rjxavier.jets8.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.rjxavier.jets8.ui.theme.Motion
import kotlin.math.hypot
import kotlin.math.max

/**
 * Theme changes as a circular reveal: the old screen is kept as a picture and a growing circle,
 * centred where the theme toggle was tapped, cuts it away to show the new theme underneath.
 */
object ThemeReveal {
    internal var request by mutableIntStateOf(0)
    internal var pending: (() -> Unit)? = null
    internal var touch = Offset.Unspecified

    /** Runs [change] (the theme switch) behind a reveal from the last touch point. */
    fun run(change: () -> Unit) { pending = change; request++ }
}

/** Put on the app's root: records it each frame, notes touches, and draws the reveal. */
@Composable
fun Modifier.themeReveal(): Modifier {
    val layer = rememberGraphicsLayer()
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val radius = remember { Animatable(0f) }
    var size by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val request = ThemeReveal.request
    LaunchedEffect(request) {
        val change = ThemeReveal.pending ?: return@LaunchedEffect
        ThemeReveal.pending = null
        // Picture of the screen as it is now, in the old theme.
        old = runCatching { layer.toImageBitmap() }.getOrNull()
        origin = ThemeReveal.touch.takeIf { it.isSpecified } ?: Offset(size.width / 2, size.height / 2)
        val far = max(
            max(hypot(origin.x, origin.y), hypot(size.width - origin.x, origin.y)),
            max(hypot(origin.x, size.height - origin.y), hypot(size.width - origin.x, size.height - origin.y)),
        )
        radius.snapTo(0f)
        change()
        radius.animateTo(far, tween(Motion.LONG + 150, easing = Motion.Ease))
        old = null
    }
    return this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    e.changes.firstOrNull()?.let { ThemeReveal.touch = it.position }
                }
            }
        }
        .drawWithContent {
            size = this.size
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            val picture = old ?: return@drawWithContent
            val hole = Path().apply { addOval(androidx.compose.ui.geometry.Rect(origin, radius.value)) }
            clipPath(hole, ClipOp.Difference) { drawImage(picture) }
        }
}
