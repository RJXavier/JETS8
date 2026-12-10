package com.rjxavier.jets8.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.ui.theme.Motion
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import kotlinx.coroutines.launch

/**
 * A row you can swipe left to delete: it follows your finger over a red DELETE strip, and let
 * go past about halfway (or flicked) it slides off and [onDelete] runs. Short of that it springs
 * back. Screen readers get a "Delete" action instead of the gesture.
 */
@Composable
fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val delete by rememberUpdatedState(onDelete)
    val x = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(0) }
    var armed by remember { mutableIntStateOf(0) }
    fun gone() = scope.launch {
        x.animateTo(-width.toFloat() * 1.1f, Motion.short())
        delete()
    }
    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { width = it.width }
            .semantics { customActions = listOf(CustomAccessibilityAction("Delete") { haptics.heavy(); delete(); true }) },
    ) {
        if (x.value < 0f) {
            Box(Modifier.matchParentSize().background(Punk.Red).padding(end = 12.dp).clearAndSetSemantics { }, contentAlignment = Alignment.CenterEnd) {
                Text("DELETE", style = T.chip.copy(color = Punk.White))
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = x.value }
                .background(Punk.Card)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { d ->
                        scope.launch { x.snapTo((x.value + d).coerceIn(-width.toFloat(), 0f)) }
                        // One tick as it crosses the point where letting go deletes.
                        val past = if (-x.value > width * 0.45f) 1 else 0
                        if (past != armed) { armed = past; if (past == 1) haptics.tick() }
                    },
                    onDragStopped = { v ->
                        if (-x.value > width * 0.45f || v < -2_000f) { haptics.heavy(); gone() }
                        else scope.launch { x.animateTo(0f, Motion.slap()) }
                        armed = 0
                    },
                ),
        ) { content() }
    }
}
