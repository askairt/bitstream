package com.bitstream.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.CloudWhite
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkOutline
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

/**
 * Shared building blocks for the settings-style screens.
 *
 * These were copy-pasted per screen (sometimes byte for byte), which is how the
 * settings pages drifted apart in radius, spacing and title style. They live here
 * so a change lands everywhere at once.
 */

/** Back affordance used at the top of every pushed settings screen. */
@Composable
fun BackPill(label: String, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/** Group heading above a settings card. */
@Composable
fun SettingsGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = CloudMuted,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

/**
 * Plain section heading used by the list-style screens (providers, sources).
 * Lighter than [SettingsGroupLabel], which sits above a card.
 */
@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = CloudMuted,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

/**
 * On/off switch used by every settings row.
 *
 * Deliberately monochrome: the app already uses cyan and gradients for actions
 * and progress, so colouring the switch as well made the settings pages noisy.
 * The state reads from the knob position and the track fill instead, which stays
 * legible in every theme.
 */
@Composable
fun BitToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 900f),
        label = "toggleKnob"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) CloudWhite.copy(alpha = 0.92f) else InkSurfaceVariant,
        animationSpec = tween(160),
        label = "toggleTrack"
    )
    val knobColor by animateColorAsState(
        targetValue = if (checked) Ink else CloudFaint,
        animationSpec = tween(160),
        label = "toggleKnobColor"
    )
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .border(
                width = 1.dp,
                color = if (checked) Color.Transparent else InkOutline,
                shape = RoundedCornerShape(50)
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onValueChange = {
                    haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff)
                    onCheckedChange(it)
                }
            )
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(knobColor)
        )
    }
}

/** A titled group of rows sharing one glass card. */
@Composable
fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        SettingsGroupLabel(title)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(20.dp), tint = InkSurface)
        ) {
            content()
        }
    }
}

/** Hairline between rows inside a [SettingsGroup]. */
@Composable
fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(Color(0x14FFFFFF))
    )
}

/**
 * Thin progress track used under posters, in continue-watching rows and on
 * episode lists. One implementation so the thickness and gradient match.
 */
@Composable
fun ProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
    thickness: androidx.compose.ui.unit.Dp = 4.dp,
    gradient: Boolean = true
) {
    val value = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .clip(RoundedCornerShape(50))
            .background(Color(0x33FFFFFF))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(value)
                .height(thickness)
                .clip(RoundedCornerShape(50))
                .background(
                    if (gradient) {
                        Brush.horizontalGradient(listOf(BitBlue, BitCyan))
                    } else {
                        Brush.horizontalGradient(listOf(BitCyan, BitCyan))
                    }
                )
        )
    }
}
