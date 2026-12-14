package com.bitstream.app.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bitstream.app.ui.theme.BitMagenta
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A row that slides left to reveal a delete action. The action fires when the
 * drag passes a share of the revealed width, and a haptic tick marks the exact
 * crossing so the commit point can be felt, not guessed.
 *
 * The offset is a plain float that the drag writes directly; only the settle is
 * animated. Animating each drag frame through a coroutine made the drag lag.
 *
 * The caller is expected to bring the row back if the removal is undone; the
 * offset is per-composition, so a re-added row starts closed again.
 */
@Composable
fun SwipeToRemove(
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val revealPx = with(density) { RevealWidth.toPx() }
    val commitPx = revealPx * 0.55f

    var dx by remember { mutableFloatStateOf(0f) }
    var armed by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    fun settle(target: Float, then: (() -> Unit)? = null) {
        scope.launch {
            animate(dx, target, animationSpec = tween(150)) { value, _ -> dx = value }
            then?.invoke()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .onSizeChanged { widthPx = it.width.toFloat() }
    ) {
        // The action lives behind the content and is only uncovered by the slide.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(BitMagenta),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .width(RevealWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✕",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(dx.roundToInt(), 0) }
                .draggable(
                    state = rememberDraggableState { delta ->
                        val target = (dx + delta).coerceIn(-revealPx, 0f)
                        dx = target
                        val nowArmed = target <= -commitPx
                        if (nowArmed != armed) {
                            armed = nowArmed
                            if (nowArmed) haptics.play(Haptic.Tick)
                        }
                    },
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        val commit = armed
                        armed = false
                        if (commit) {
                            settle(-widthPx) { onRemove() }
                        } else {
                            settle(0f)
                        }
                    }
                )
        ) {
            content()
        }
    }
}

private val RevealWidth = 96.dp
