package com.bitstream.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bitstream.app.ui.glass.GlassSurface
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.Motion
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.launch

/**
 * A centered popup drawn on the app's liquid-glass surface (translucent tint,
 * top sheen, glass rim and a soft shadow) over a dimmed scrim. Used for every
 * confirmation and input dialog, so they match the rest of the UI instead of
 * the stock Material dialog.
 */
@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnOutsideClick: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    // One value drives the scrim and the card, so they arrive and leave together.
    // Dismissal is intercepted to let it play out: the window used to vanish the
    // frame the scrim was tapped.
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, Motion.settle())
            onDismiss()
        }
    }

    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.settle()) }

    Dialog(
        onDismissRequest = { if (dismissOnOutsideClick) close() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Drawn, not composed: the scrim follows the animation without
                // recomposing the dialog every frame.
                .drawBehind {
                    drawRect(
                        Color.Black.copy(alpha = 0.55f * progress.value.coerceIn(0f, 1f))
                    )
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .then(
                    if (dismissOnOutsideClick) {
                        Modifier.pointerInput(Unit) { detectTapGestures { close() } }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                shape = SmoothCornerShape(28.dp),
                elevation = 28.dp,
                modifier = modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 400.dp)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        alpha = p
                        // A touch of lift, so the popup reads as arriving over the
                        // page instead of being pasted on top of it.
                        scaleX = 0.94f + 0.06f * p
                        scaleY = 0.94f + 0.06f * p
                    }
                    // Swallow taps inside the card so only the scrim dismisses.
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Action pill for a [GlassDialog]. A filled cyan pill for the confirm action, a
 * muted glass pill for dismiss. Shows a spinner instead of the label when busy.
 */
@Composable
fun GlassDialogButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    busy: Boolean = false
) {
    Pressable(
        onClick = { if (enabled && !busy) onClick() },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(
                    RoundedCornerShape(50),
                    tint = if (primary && enabled) {
                        BitCyan.copy(alpha = 0.92f)
                    } else {
                        InkSurfaceVariant.copy(alpha = 0.7f)
                    }
                )
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = if (primary) Ink else BitCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = label,
                    color = when {
                        !enabled -> CloudFaint
                        primary -> Ink
                        else -> Color.White
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/** A title for a [GlassDialog], kept next to the buttons for one shared rhythm. */
@Composable
fun GlassDialogTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold
    )
}

/** A one-line input drawn as a glass field, for dialogs that ask for text. */
@Composable
fun GlassDialogField(
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(14.dp), tint = Ink)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = CloudMuted, style = MaterialTheme.typography.bodyLarge)
        }
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = Color.White,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(BitCyan),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Row helper so the two dialog actions line up across every popup. */
@Composable
fun GlassDialogActions(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

/**
 * Shared confirmation for a destructive action (clear, remove, uninstall).
 * Keeping one component means the copy, button order and weight match everywhere.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    GlassDialog(onDismiss = onCancel) {
        GlassDialogTitle(title)
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )
        Spacer(Modifier.height(20.dp))
        GlassDialogActions {
            GlassDialogButton(
                label = cancelLabel,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
            GlassDialogButton(
                label = confirmLabel,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                primary = true
            )
        }
    }
}
