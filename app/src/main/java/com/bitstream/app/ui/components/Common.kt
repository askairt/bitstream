package com.bitstream.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import java.util.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.R
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.BitMagenta
import com.bitstream.app.ui.theme.BitViolet
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

// Neutral placeholder gradients for posters that have not loaded yet. They used
// to carry the brand colours, which made a slow or failed poster stand out as a
// blue or violet card against the monochrome UI.
private val PosterGradients = listOf(
    listOf(Color(0xFF1A1D26), Color(0xFF2A2E3A)),
    listOf(Color(0xFF14161C), Color(0xFF23262F)),
    listOf(Color(0xFF1E2129), Color(0xFF31353F)),
    listOf(Color(0xFF171A21), Color(0xFF272B34)),
    listOf(Color(0xFF20232B), Color(0xFF343844)),
    listOf(Color(0xFF181B22), Color(0xFF282C36))
)

/**
 * The primary call to action as a liquid-glass pill: a translucent, tinted
 * surface with a sheen and a rim, so the main buttons (watch / continue) share
 * the app's glass language instead of an opaque gradient.
 */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White.copy(alpha = 0.92f),
    busy: Boolean = false,
    onClick: () -> Unit
) {
    Pressable(
        onClick = { if (!busy) onClick() },
        modifier = modifier.glassSurface(RoundedCornerShape(50), tint = tint)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = Ink,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = text,
                    color = Ink,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Pressable(
        onClick = onClick,
        modifier = modifier.glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun Chip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(InkSurfaceVariant)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FadingText(
            text = title,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (action != null) {
            if (onAction != null) {
                Pressable(onClick = onAction) {
                    Text(
                        text = action,
                        color = BitCyan,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Text(
                    text = action,
                    color = BitCyan,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/** Simple divider-ish spacer element kept here to avoid repetition. */

/**
 * Text whose trailing edge fades out when it overflows, instead of ending in a
 * hard ellipsis. The fade only appears when the text actually runs past its
 * bounds, so short titles are drawn untouched.
 *
 * The fade is painted with [BlendMode.DstOut] inside an offscreen layer: it
 * erases the glyph pixels rather than covering them with a rectangle, so it sits
 * correctly on any background (poster art, glass, plain black) with no colour
 * guessing.
 */
@Composable
fun FadingText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    minLines: Int = 1,
    fadeWidth: Dp = 22.dp,
    autoSize: TextAutoSize? = null
) {
    var overflow by remember { mutableStateOf(false) }
    val fadePx = with(LocalDensity.current) { fadeWidth.toPx() }
    Text(
        text = text,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (overflow && fadePx > 0f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                            startX = (size.width - fadePx).coerceAtLeast(0f),
                            endX = size.width
                        ),
                        blendMode = BlendMode.DstOut
                    )
                }
            },
        color = color,
        style = style,
        fontWeight = fontWeight,
        maxLines = maxLines,
        minLines = minLines,
        overflow = TextOverflow.Clip,
        autoSize = autoSize,
        onTextLayout = { overflow = it.hasVisualOverflow }
    )
}

/**
 * A title that shows its full text when it fits and shrinks the font (down to
 * [minFontSize]) instead of truncating when it does not. It always reserves
 * [maxLines] lines, so cards in a row or grid stay aligned. Whatever still
 * overflows at the smallest size fades out at the trailing edge.
 */
@Composable
fun FitTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight? = null,
    maxLines: Int = 2,
    maxFontSize: TextUnit = 15.sp,
    minFontSize: TextUnit = 11.sp
) {
    val maxSize = if (style.fontSize.isSpecified) style.fontSize else maxFontSize
    FadingText(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        fontWeight = fontWeight,
        maxLines = maxLines,
        minLines = maxLines,
        autoSize = TextAutoSize.StepBased(
            minFontSize = minFontSize,
            maxFontSize = maxSize,
            stepSize = 0.5.sp
        )
    )
}

/** Poster card that loads a remote image (provider result), with a gradient fallback. */
@Composable
fun RemotePosterCard(
    title: String,
    subtitle: String,
    posterUrl: String?,
    index: Int,
    modifier: Modifier = Modifier,
    width: Dp = 132.dp,
    fillWidth: Boolean = false,
    progress: Float? = null,
    /** Score out of 10, shown as a small pill on the poster, or null. */
    rating: Double? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val interfaceRevision = InterfacePrefs.revision
    val showTitle = remember(interfaceRevision) { InterfacePrefs.showPosterTitle(context) }
    val showProvider = remember(interfaceRevision) { InterfacePrefs.showPosterProvider(context) }
    val showRating = remember(interfaceRevision) { InterfacePrefs.showPosterRating(context) }
    val colors = PosterGradients[index % PosterGradients.size]
    Column(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(width))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(SmoothCornerShape(18.dp))
                .background(
                    Brush.linearGradient(colors = colors, start = Offset.Zero, end = Offset.Infinite)
                )
        ) {
            if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0x99000000))
                        )
                    )
            )
            if (rating != null && showRating) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", rating),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_star),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            if (progress != null) {
                // Floating play badge: this card is a resume point, not a browse row.
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .glassSurface(RoundedCornerShape(50), tint = Color(0x59000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_player_play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                // Inset and rounded: at the very edge the poster's corner radius used
                // to clip the track, so a low progress could disappear entirely.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x7A000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(BitCyan)
                    )
                }
            }
        }
        if (showTitle) {
            FitTitle(
                text = title,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2
            )
        }
        if (showProvider && subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = CloudMuted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (footer != null) {
            Spacer(Modifier.height(5.dp))
            footer()
        }
    }
}
