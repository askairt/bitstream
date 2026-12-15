package com.bitstream.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.Motion
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.launch

/**
 * The shared window and motion for the picker overlays: one opaque surface that
 * fades and lifts as a whole, and an exit that plays before the host is told to
 * drop it. The window used to appear with the page already hidden and vanish the
 * frame it was dismissed.
 *
 * [content] receives the close action so the header can play the same exit as
 * the back gesture.
 */
@Composable
private fun PickerFrame(
    onClose: () -> Unit,
    windowInsets: WindowInsets,
    content: @Composable (hide: () -> Unit) -> Unit
) {
    var closing by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun hide() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, Motion.settle())
            onClose()
        }
    }

    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.travel()) }

    Dialog(
        onDismissRequest = { hide() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    alpha = p
                    // The sheet pushes in from the same side, and by the same
                    // fraction, as a page change, so a picker and a pushed screen
                    // are the same movement.
                    translationX = size.width * (1f - p) / Motion.PageTravel
                    val scale = 0.96f + 0.04f * p
                    scaleX = scale
                    scaleY = scale
                }
                .background(Ink)
                .windowInsetsPadding(windowInsets)
        ) {
            content(::hide)
        }
    }
}

/**
 * Fullscreen picker overlay (CloudStream style), shared by the player (source,
 * subtitle, episode, quality, audio, speed, style) and the detail page (source),
 * so both stay visually identical.
 */
@Composable
fun PickerOverlay(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    content: @Composable () -> Unit
) {
    PickerFrame(onClose = onClose, windowInsets = windowInsets) { hide ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            PickerHeader(title, subtitle, hide)
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Lazy counterpart of [PickerOverlay] for lists that can run long, such as the
 * source picker. A plain [Column] composes and lays out every row the moment the
 * overlay opens, which is what made a long source list freeze on open; a
 * [LazyColumn] only builds the rows that are on screen and recycles as the list
 * scrolls. The header, background and entrance animation are identical, so the
 * two are interchangeable from the outside.
 */
@Composable
fun PickerOverlayLazy(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    content: LazyListScope.() -> Unit
) {
    PickerFrame(onClose = onClose, windowInsets = windowInsets) { hide ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            PickerHeader(title, subtitle, hide)
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                content()
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** The back button plus title/subtitle header shared by every picker overlay. */
@Composable
fun PickerHeader(title: String, subtitle: String?, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pressable(onClick = onClose) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "‹",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Fullscreen split picker: a fixed panel on the left for actions or groups, and a
 * scrollable list on the right. The single long column used to bury the actions
 * at the bottom of a scroll; here they are always reachable, and every picker
 * (subtitles, download, episodes) shares the header and the panel width.
 */
@Composable
fun PickerSplitOverlay(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    panelWidth: Dp = (LocalConfiguration.current.screenWidthDp * 0.34f).coerceIn(220f, 340f).dp,
    showPanel: Boolean = true,
    contentState: LazyListState = rememberLazyListState(),
    panel: LazyListScope.() -> Unit,
    content: LazyListScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(windowInsets)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            PickerHeader(title, subtitle, onClose)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().weight(1f)) {
                // Left: actions or groups, always reachable without scrolling.
                if (showPanel) {
                    LazyColumn(modifier = Modifier.width(panelWidth).fillMaxHeight()) {
                        panel()
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                    Spacer(Modifier.width(16.dp))
                }
                // Right: the list.
                LazyColumn(
                    state = contentState,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    content()
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

/** One row in a picker overlay (source, subtitle, episode, quality, ...). */
@Composable
fun PickerRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean = false,
    showChevron: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan.copy(alpha = 0.14f) else InkSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "optionBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) BitCyan else Color.White,
        animationSpec = tween(180),
        label = "optionFg"
    )
    val haptics = rememberHaptics()
    Pressable(onClick = {
        haptics.play(Haptic.Tap)
        onClick()
    }, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(16.dp), tint = bg)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                // A single layout with a faded trailing edge instead of FitTitle's
                // stepping auto-size: fitting a size does several text layouts per
                // row, and a long source list does that for every row on open.
                FadingText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = fg,
                    maxLines = 1
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = CloudMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "✓",
                    color = BitCyan,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (showChevron) {
                Spacer(Modifier.width(10.dp))
                Text(text = "›", color = CloudMuted, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
fun PickerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = CloudMuted
    )
}

/** Fixed-width badge used as a leading glyph (resolution or language). */
@Composable
fun PickerBadge(text: String?, accent: Boolean) {
    val has = !text.isNullOrBlank()
    val bg by animateColorAsState(
        targetValue = if (accent && has) BitCyan.copy(alpha = 0.16f) else InkSurfaceVariant,
        animationSpec = tween(180),
        label = "badgeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (accent && has) BitCyan else CloudMuted,
        animationSpec = tween(180),
        label = "badgeFg"
    )
    Box(
        modifier = Modifier
            .width(52.dp)
            .clip(SmoothCornerShape(11.dp))
            .background(bg)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text ?: "-",
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
