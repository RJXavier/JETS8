package com.rjxavier.jets8.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.delay

/**
 * Launch splash: the JETS8 logo slams onto the halftone paper like a sticker,
 * the 筋トレ tag pops on, then everything fades. Hazard tape runs across top and bottom.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logo = remember { Animatable(2.6f) }
    val tag = remember { Animatable(0f) }
    val exit = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        logo.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 520f))
        tag.animateTo(1f, tween(160))
        delay(500)
        exit.animateTo(0f, tween(260))
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exit.value }
            .halftone()
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth().height(26.dp).hazard().border(1.5.dp, Punk.Ink))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .graphicsLayer {
                        scaleX = logo.value
                        scaleY = logo.value
                        rotationZ = -4f
                    }
                    .inked(fill = Punk.Ink, shadow = Punk.Red, offset = 6.dp)
                    .padding(horizontal = 18.dp, vertical = 4.dp),
            ) { Text("JETS8", style = T.display.copy(color = Punk.Paper, fontSize = 54.sp)) }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .graphicsLayer {
                        alpha = tag.value
                        val s = 0.6f + 0.4f * tag.value
                        scaleX = s
                        scaleY = s
                        rotationZ = 5f
                    }
                    .background(Punk.Yellow)
                    .border(1.5.dp, Punk.Ink)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            ) { Text("筋トレ · GYM LOG", style = T.jp.copy(fontSize = 15.sp)) }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().fillMaxWidth().height(26.dp).hazard().border(1.5.dp, Punk.Ink))
    }
}
