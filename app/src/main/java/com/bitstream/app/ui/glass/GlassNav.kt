package com.bitstream.app.ui.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.R
import com.bitstream.app.ui.components.BitTab
import com.bitstream.app.ui.components.Haptic
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.rememberHaptics
import com.bitstream.app.ui.glass.backdrops.LayerBackdrop
import com.bitstream.app.ui.glass.backdrops.layerBackdrop
import com.bitstream.app.ui.glass.backdrops.rememberLayerBackdrop
import com.bitstream.app.ui.glass.drawBackdrop
import com.bitstream.app.ui.glass.effects.blur
import com.bitstream.app.ui.glass.effects.lens
import com.bitstream.app.ui.glass.effects.vibrancy
import com.bitstream.app.ui.glass.highlight.Highlight
import com.bitstream.app.ui.glass.isRenderEffectSupported
import com.bitstream.app.ui.glass.shadow.Shadow

/** Remembers the app-content backdrop that glass surfaces sample behind them. */
@Composable
fun rememberAppBackdrop(): LayerBackdrop = rememberLayerBackdrop()

/** Marks a composable's subtree as the source content the glass samples. */
fun Modifier.appBackdrop(backdrop: LayerBackdrop): Modifier =
    if (isRenderEffectSupported()) layerBackdrop(backdrop) else this

/** The glass tint is shared with every other glass surface (see GlassSurface.kt). */
private val GlassIndicator = Color.White.copy(alpha = 0.16f)
private val GlassSolidFallback = Color(0xF212141A)

/**
 * The nav pill's glass, matched to BitChord's (and Echo's GlassEffectConfig,
 * which itself matches Apple): an 8dp blur, a lens of 24dp height and amount,
 * the backdrop sampled at a third, and a 0xFF121212 tint at 40%. The bar bends
 * the page behind it much less than a large blur would, and reads as glass from
 * the refraction and the rim rather than from the tint.
 */
private val GlassNavTint = Color(0xFF121212).copy(alpha = 0.40f)

/**
 * Floating liquid-glass navigation pill.
 *
 * When RenderEffect is available (Android 12+) the bar draws a real blurred,
 * refracted sample of the page content behind it, with a directional glass rim
 * and a soft shadow (Kyant0/backdrop). On older devices it falls back to a
 * solid translucent surface so the labels stay legible.
 */
@Composable
fun BitGlassNavigationBar(
    backdrop: LayerBackdrop,
    active: BitTab,
    homeLabel: String,
    searchLabel: String,
    libraryLabel: String,
    sourcesLabel: String,
    settingsLabel: String,
    modifier: Modifier = Modifier,
    onSelect: (BitTab) -> Unit
) {
    val shape = remember { RoundedCornerShape(percent = 50) }
    val density = LocalDensity.current
    // Process the sampled page at a third, exactly like BitChord: nine times
    // fewer pixels through the colour matrix, the blur and the lens shader, and
    // the blur hides the upscale. Pixel-sized effect params scale with it so the
    // on-screen blur and lens stay the same.
    val backdropScale = 0.33f
    val blurPx = with(density) { 8.dp.toPx() } * backdropScale
    val lensHeightPx = with(density) { 24.dp.toPx() } * backdropScale
    val lensAmountPx = with(density) { 24.dp.toPx() } * backdropScale

    val glassModifier = if (isRenderEffectSupported()) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                // Vibrancy keeps the blurred page colourful instead of grey mush,
                // which is what makes the surface read as glass over posters.
                vibrancy()
                blur(blurPx)
                // Refraction so the bar bends the content behind it. Depth and
                // chromatic aberration add the liquid edge (Android 13+; the
                // effect no-ops below that).
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    chromaticAberration = true
                )
            },
            highlight = { Highlight.Default },
            shadow = { Shadow.Default },
            backdropScale = backdropScale,
            onDrawSurface = {
                drawRect(color = GlassNavTint, size = size)
            }
        )
    } else {
        Modifier
            .clip(shape)
            .background(GlassSolidFallback)
    }

    val items = listOf(
        Triple(BitTab.Home, homeLabel, R.drawable.ic_nav_home),
        Triple(BitTab.Search, searchLabel, R.drawable.ic_nav_search),
        Triple(BitTab.Library, libraryLabel, R.drawable.ic_nav_library),
        Triple(BitTab.Sources, sourcesLabel, R.drawable.ic_nav_sources),
        Triple(BitTab.Settings, settingsLabel, R.drawable.ic_nav_settings)
    )

    Box(modifier = modifier.then(glassModifier)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, label, icon) ->
                GlassNavItem(
                    icon = icon,
                    label = label,
                    selected = active == tab
                ) { onSelect(tab) }
            }
        }
    }
}

@Composable
private fun GlassNavItem(icon: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val color by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
        label = "glassNavColor"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) GlassIndicator else Color.Transparent,
        label = "glassNavBg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.94f,
        label = "glassNavScale"
    )

    Pressable(onClick = {
        haptics.play(Haptic.Select)
        onClick()
    }) {
        Row(
            modifier = Modifier
                .scale(scale)
                .clip(RoundedCornerShape(percent = 50))
                .background(bg)
                .padding(horizontal = if (selected) 15.dp else 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(22.dp)
            )
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = label,
                        color = color,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
