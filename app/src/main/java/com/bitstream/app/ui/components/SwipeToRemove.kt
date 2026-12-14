package com.bitstream.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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

    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var armed by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(0) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .onSizeChanged { widthPx = it.width }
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
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(revealPx, commitPx) {
                    detectHorizontalDragGestures(
                        onDragCancel = {
                            armed = false
                            scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                        },
                        onDragEnd = {
                            val commit = armed
                            armed = false
                            scope.launch {
                                if (commit) {
                                    offsetX.animateTo(-widthPx.toFloat(), tween(150))
                                    onRemove()
                                } else {
                                    offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val target = (offsetX.value + dragAmount).coerceIn(-revealPx, 0f)
                            scope.launch { offsetX.snapTo(target) }
                            val nowArmed = target <= -commitPx
                            if (nowArmed != armed) {
                                armed = nowArmed
                                if (nowArmed) haptics.play(Haptic.Tick)
                            }
                        }
                    )
                }
        ) {
            content()
        }
    }
}

private val RevealWidth = 96.dp
