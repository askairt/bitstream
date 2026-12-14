package com.bitstream.app.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.ui.glass.effects.blur
import com.bitstream.app.ui.glass.highlight.Highlight
import com.bitstream.app.ui.glass.shadow.Shadow

/** The dark, translucent tint shared by every glass surface in the app. */
val GlassTint: Color = Color(0xFF0B0D12).copy(alpha = 0.42f)

/** Top rim light and its faint fade, for the frosted edge. */
private val GlassRim: Color = Color.White.copy(alpha = 0.16f)
private val GlassRimFaint: Color = Color.White.copy(alpha = 0.02f)
private val GlassSheen: Color = Color.White.copy(alpha = 0.06f)

/**
 * A frosted-glass background for any surface: translucent tint, a soft top
 * sheen and a glass rim. Cheap (no backdrop sampling), so it can be applied to
 * list rows and cards everywhere.
 */
fun Modifier.glassSurface(
    shape: Shape,
    tint: Color = GlassTint,
    rim: Boolean = true
): Modifier =
    this
        .clip(shape)
        .background(tint)
        .background(Brush.verticalGradient(listOf(GlassSheen, Color.Transparent)))
        .then(
            if (rim) {
                Modifier.border(1.dp, Brush.verticalGradient(listOf(GlassRim, GlassRimFaint)), shape)
            } else {
                Modifier
            }
        )

/**
 * A reusable liquid-glass surface.
 *
 * When a [backdrop] is provided and RenderEffect is available (Android 12+), it
 * draws a real blurred, refracted sample of the content behind it with a glass
 * rim and a soft shadow, exactly like the navigation bar. Everywhere else it
 * falls back to a frosted look (translucent tint, top sheen and a rim) so the
 * whole app shares one visual language instead of the effect living only in the
 * bottom bar.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    tint: Color = GlassTint,
    backdrop: Backdrop? = null,
    blurRadius: Dp = 24.dp,
    backdropScale: Float = 0.7f,
    rim: Boolean = true,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val glassOn = remember(backdrop, InterfacePrefs.revision) {
        backdrop != null && GlassPolicy.effectsEnabled(context)
    }
    val surface = if (backdrop != null && glassOn) {
        val density = LocalDensity.current
        // The layer is recorded downscaled, so the blur radius is scaled to match.
        val blurPx = with(density) { blurRadius.toPx() * backdropScale }
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = { blur(blurPx) },
            highlight = { Highlight.Default },
            shadow = { Shadow.Default },
            onDrawSurface = { drawRect(tint, size = size) },
            backdropScale = backdropScale
        )
    } else {
        Modifier
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false) else Modifier)
            .clip(shape)
            .background(tint)
            .background(Brush.verticalGradient(listOf(GlassSheen, Color.Transparent)))
            .then(
                if (rim) Modifier.border(1.dp, Brush.verticalGradient(listOf(GlassRim, GlassRimFaint)), shape)
                else Modifier
            )
    }
    Box(modifier = modifier.then(surface), content = content)
}
