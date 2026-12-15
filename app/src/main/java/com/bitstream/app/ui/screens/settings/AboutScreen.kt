package com.bitstream.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.bitstream.app.BuildConfig
import com.bitstream.app.data.AppInfo
import com.bitstream.app.ui.components.BitstreamMark
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.CommunityCard
import com.bitstream.app.ui.glass.GlassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.BitViolet
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

@Composable
fun AboutScreen(onBack: () -> Unit, onReplayOnboarding: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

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
                    .clip(RoundedCornerShape(50))
                    .background(InkSurfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "‹ ${s.back}",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BitstreamMark(size = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = s.appName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BitCyan
                )
                Text(
                    text = s.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudMuted
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(s.openRepository) { openUrl(AppInfo.GITHUB_REPO_URL) }
            PillButton(s.shareApp) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Bitstream · ${AppInfo.GITHUB_REPO_URL}")
                }
                context.startActivity(Intent.createChooser(intent, s.shareApp))
            }
        }

        Spacer(Modifier.height(18.dp))
        CommunityCard(
            onChannel = { openUrl(AppInfo.TELEGRAM_CHANNEL_URL) },
            onSupport = { openUrl(AppInfo.TELEGRAM_SUPPORT_URL) }
        )

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(s.replayOnboarding) { onReplayOnboarding() }
        }

        Spacer(Modifier.height(20.dp))
        SupportCard { openUrl(AppInfo.SOCIALBUZZ_URL) }

        Spacer(Modifier.height(20.dp))
        DeveloperCard { openUrl(AppInfo.GITHUB_USER_URL) }

        Spacer(Modifier.height(20.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SmoothCornerShape(18.dp))
                .background(InkSurface)
                .padding(16.dp)
        ) {
            Text(
                text = s.builtWith,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            CreditLine("Kotlin + Jetpack Compose")
            CreditLine("AndroidX Media3 (ExoPlayer)")
            CreditLine("CloudStream extension API")
            CreditLine("Kyant0/backdrop (Apache-2.0)")
            CreditLine("Ivorisnoob/smoothmotion-android (Apache-2.0)")
        }

        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SmoothCornerShape(18.dp))
                .background(InkSurface)
                .padding(16.dp)
        ) {
            Text(
                text = s.credits,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            CreditLine(s.creditCloudstream)
            CreditLine(s.creditBackdrop)
            CreditLine(s.creditProviders)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = s.disclaimer,
            style = MaterialTheme.typography.bodySmall,
            color = CloudFaint,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(Modifier.height(120.dp))
    }
}

/** Free, ad-free app: a prominent way to support the project. */
@Composable
internal fun SupportCard(onSupport: () -> Unit) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SmoothCornerShape(18.dp))
            .background(InkSurface)
            .padding(16.dp)
    ) {
        Text(
            text = s.extra.support,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = s.extra.supportDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )
        Spacer(Modifier.height(14.dp))
        Pressable(onClick = onSupport) {
            GlassSurface(
                shape = RoundedCornerShape(50),
                tint = Color.White.copy(alpha = 0.14f),
                elevation = 6.dp
            ) {
                Text(
                    text = "♥  ${s.extra.support}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp)
                )
            }
        }
    }
}

@Composable
internal fun DeveloperCard(onOpenProfile: () -> Unit) {
    val s = LocalStrings.current
    Pressable(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SmoothCornerShape(18.dp))
                .background(InkSurface)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(BitBlue, BitViolet, BitCyan)))
            ) {
                AsyncImage(
                    model = AppInfo.AVATAR_URL,
                    contentDescription = AppInfo.DEVELOPER,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = s.developedBy,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted
                )
                Text(
                    text = AppInfo.DEVELOPER,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = s.viewProfile,
                    style = MaterialTheme.typography.bodySmall,
                    color = BitCyan
                )
            }
            Text(text = "›", color = Color(0xFF5F6675), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
internal fun CreditLine(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(BitCyan)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )
    }
}

@Composable
internal fun PillButton(text: String, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(InkSurfaceVariant)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
