package com.bitstream.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bitstream.app.R
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.SmoothCornerShape

/**
 * The permanent community card: the Telegram channel for release news and the
 * support group for help. One card, so the two links always sit together and the
 * copy stays consistent wherever it appears.
 */
@Composable
fun CommunityCard(
    onChannel: () -> Unit,
    onSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                tint = BitCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = s.extra2.telegramTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
        CommunityRow(
            title = s.extra2.telegramChannel,
            description = s.extra2.telegramChannelDesc,
            accent = true,
            onClick = onChannel
        )
        RowDivider()
        CommunityRow(
            title = s.extra2.telegramSupport,
            description = s.extra2.telegramSupportDesc,
            accent = false,
            onClick = onSupport
        )
    }
}

@Composable
private fun CommunityRow(
    title: String,
    description: String,
    accent: Boolean,
    onClick: () -> Unit
) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                tint = if (accent) BitCyan else CloudMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "›",
                color = CloudFaint,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

/**
 * A one-time invitation shown on Home after the user has settled in. Dismissing
 * it is remembered so it never nags; the links stay available in Settings.
 */
@Composable
fun TelegramPrompt(
    onChannel: () -> Unit,
    onSupport: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                tint = BitCyan,
                modifier = Modifier.size(20.dp).padding(top = 1.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = s.extra2.telegramPromptTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = s.extra2.telegramPromptDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted
                )
            }
            Pressable(onClick = onDismiss) {
                Text(
                    text = "✕",
                    color = CloudFaint,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 10.dp, top = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
            GlassButton(text = s.extra2.telegramJoin, onClick = onChannel)
            GhostButton(text = s.extra2.telegramSupport, onClick = onSupport)
        }
    }
}