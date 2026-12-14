package com.bitstream.app.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.SmoothCornerShape

/**
 * A one-time card that teaches the player's gestures on the first launch. It
 * dismisses by its button or on a timer, and is never shown again after that.
 */
@Composable
fun PlayerGestureHints(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val hints = listOf(
        s.extra.gestureHintDoubleTap,
        s.extra.gestureHintVertical,
        s.extra.gestureHintHorizontal,
        s.extra.gestureHintLongPress
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(22.dp), tint = Color(0xF20B0D12))
            .padding(20.dp)
    ) {
        Text(
            text = s.extra.gestureHintsTitle,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        hints.forEach { hint ->
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(vertical = 3.dp)
            ) {
                Text(text = "•", color = BitCyan, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(10.dp))
                Text(text = hint, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(16.dp))
        Pressable(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Box(
                modifier = Modifier
                    .background(BitCyan, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(
                    text = s.extra.gestureHintsGotIt,
                    color = Ink,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}