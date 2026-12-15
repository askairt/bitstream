package com.bitstream.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.ui.glass.GlassPolicy
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.Motion
import com.bitstream.app.ui.theme.SmoothCornerShape

/** Wraps content with a subtle press-scale micro-interaction. */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.96f,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = Motion.press(),
        label = "pressScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = Motion.fade(Motion.Fast),
        label = "pressAlpha"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = pressAlpha
            }
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        // The scale and the alpha are the feedback. A ripple on
                        // top of them reads as Android and doubles the animation
                        // the touch starts.
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick
                    )
                }
            )
    ) {
        content()
    }
}

/** Animated shimmer placeholder, or a flat block when effects are reduced. */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp
) {
    val context = LocalContext.current
    val animate = remember(InterfacePrefs.revision) { GlassPolicy.effectsEnabled(context) }
    if (!animate) {
        Box(
            modifier = modifier
                .clip(SmoothCornerShape(corner))
                .background(InkSurfaceVariant)
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    // The animated value is read inside drawBehind, so the box redraws instead of
    // recomposing on every frame. With dozens of placeholder boxes on screen that
    // is the difference between a smooth and a stuttering first paint.
    val x = transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )
    Box(
        modifier = modifier
            .clip(SmoothCornerShape(corner))
            .drawBehind {
                val sweep = x.value
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(InkSurface, InkSurfaceVariant, InkSurface),
                        start = Offset(sweep - 400f, 0f),
                        end = Offset(sweep, 0f)
                    )
                )
            }
    )
}

@Composable
fun ShimmerPosterCard(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            corner = 18.dp
        )
        Spacer(Modifier.height(8.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(14.dp), corner = 6.dp)
        Spacer(Modifier.height(6.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f).height(11.dp), corner = 6.dp)
    }
}

