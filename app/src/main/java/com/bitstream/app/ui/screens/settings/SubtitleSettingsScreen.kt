package com.bitstream.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.engine.SubtitlePrefs
import com.bitstream.app.engine.SubtitleStyle
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.SubtitleStyleEditor
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

@Composable
fun SubtitleSettingsScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var style by remember { mutableStateOf(SubtitlePrefs.style(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Pressable(onClick = onBack) {
            Box(
                modifier = Modifier
                    .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "‹ ${s.back}",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = s.subtitleSettings,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = s.subtitleSettingsDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )
        Spacer(Modifier.height(16.dp))

        SubtitlePreview(style)
        Spacer(Modifier.height(16.dp))

        SubtitleStyleEditor(
            style = style,
            onStyleChange = {
                style = it
                SubtitlePrefs.saveStyle(context, it)
            }
        )

        Spacer(Modifier.height(24.dp))
        Text(
            text = buildString {
                append(s.brand)
                append(" • ")
                append(s.subtitleSettings)
            },
            style = MaterialTheme.typography.bodySmall,
            color = BitCyan
        )
        Spacer(Modifier.height(120.dp))
    }
}

/**
 * Live preview of the current subtitle style over a video-ish backdrop, so the
 * size, colour, outline, background and capitalisation are visible while editing.
 */
@Composable
private fun SubtitlePreview(style: SubtitleStyle) {
    val sample = LocalStrings.current.extra.subtitlePreviewSample
    val shown = if (style.uppercase) sample.uppercase() else sample
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(SmoothCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF232A40), Color(0xFF0B0D12)))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = shown,
            textAlign = TextAlign.Center,
            style = TextStyle(
                color = Color(style.textColor),
                fontSize = style.fontSizeSp.sp,
                fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                shadow = if (style.outline) {
                    Shadow(color = Color.Black, offset = Offset.Zero, blurRadius = 8f)
                } else {
                    null
                }
            ),
            modifier = if (style.background) {
                Modifier
                    .clip(SmoothCornerShape(6.dp))
                    .background(Color(0xB3000000))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            } else {
                Modifier.padding(horizontal = 12.dp)
            }
        )
    }
}
