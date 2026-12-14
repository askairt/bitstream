package com.bitstream.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.SubtitleAccountPrefs
import com.bitstream.app.data.SubtitleProviderPrefs
import com.bitstream.app.engine.AppLog
import com.bitstream.app.engine.OpenSubtitles
import com.bitstream.app.engine.OpenSubtitlesSource
import com.bitstream.app.engine.Subdl
import com.bitstream.app.engine.SubdlSource
import com.bitstream.app.engine.SubtitleAuthKind
import com.bitstream.app.engine.SubtitleSource
import com.bitstream.app.engine.SubtitleSources
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.GhostButton
import com.bitstream.app.ui.components.GlassButton
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.launch

/**
 * Online subtitle providers: one card per source, each with its own switch and,
 * where the provider needs one, its key or account. OpenSubtitles and SubDL carry
 * an account, SubSource and subtitles.website need nothing.
 */
@Composable
fun OnlineSubtitlesScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    var version by remember { mutableIntStateOf(0) }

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
            text = s.onlineSubtitles,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(s.extra2.subtitleProvidersHint, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)

        Spacer(Modifier.height(20.dp))
        SubtitleSources.all.forEach { provider ->
            ProviderCard(provider = provider, version = version, onChange = { version++ })
            Spacer(Modifier.height(16.dp))
        }
        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun ProviderCard(provider: SubtitleSource, version: Int, onChange: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val configured = remember(version) { provider.isConfigured(context) }
    var enabled by remember(version) {
        mutableStateOf(SubtitleProviderPrefs.isEnabled(context, provider.id))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when (provider.authKind) {
                        SubtitleAuthKind.FREE -> s.extra2.providerKeyless
                        SubtitleAuthKind.API_KEY -> s.extra2.providerNeedsKey
                        SubtitleAuthKind.ACCOUNT -> s.extra2.providerNeedsAccount
                    } + if (configured && provider.authKind != SubtitleAuthKind.FREE) {
                        " · ${s.extra2.providerConnected}"
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (configured) CloudMuted else CloudFaint
                )
            }
            BitToggle(
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    SubtitleProviderPrefs.setEnabled(context, provider.id, it)
                }
            )
        }

        Spacer(Modifier.height(14.dp))
        when (provider.id) {
            OpenSubtitlesSource.id -> OpenSubtitlesBody(version = version, onChange = onChange)
            SubdlSource.id -> SubdlBody(version = version, onChange = onChange)
            else -> Unit
        }
    }
}

@Composable
private fun OpenSubtitlesBody(version: Int, onChange: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var username by remember(version) { mutableStateOf(SubtitleAccountPrefs.username(context)) }
    var password by remember(version) { mutableStateOf(SubtitleAccountPrefs.password(context)) }
    var apiKey by remember(version) { mutableStateOf(SubtitleAccountPrefs.apiKey(context)) }
    var signedIn by remember(version) { mutableStateOf(SubtitleAccountPrefs.token(context) != null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun openKeyPage() {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(OpenSubtitlesSource.signupUrl))
            )
        }
    }

    fun signIn() {
        busy = true
        error = null
        scope.launch {
            val result = OpenSubtitles.login(apiKey.trim(), username.trim(), password)
            busy = false
            if (result.token == null) {
                AppLog.w("OpenSubtitles", "sign-in rejected: ${result.error}")
                error = result.error?.takeIf { it.isNotBlank() } ?: s.osLoginFailed
            } else {
                SubtitleAccountPrefs.saveCredentials(context, username.trim(), password)
                SubtitleAccountPrefs.saveToken(context, result.token)
                signedIn = true
                onChange()
            }
        }
    }

    if (signedIn) {
        StatusCard(
            signedIn = true,
            signedInLabel = s.osSignedIn,
            signedOutLabel = s.osNotSignedIn,
            account = username.trim().takeIf { it.isNotBlank() },
            accountLabel = s.extra.osSignedInAs
        )
        Spacer(Modifier.height(14.dp))
        GhostButton(text = s.osSignOut, modifier = Modifier.fillMaxWidth()) {
            SubtitleAccountPrefs.saveToken(context, null)
            signedIn = false
            onChange()
        }
    } else {
        LabeledField(
            label = s.osApiKey,
            value = apiKey,
            placeholder = s.osApiKey,
            hint = s.osApiKeyHint,
            onValueChange = {
                apiKey = it
                SubtitleAccountPrefs.saveApiKey(context, it)
                onChange()
            }
        )
        Spacer(Modifier.height(6.dp))
        TextLink("${s.extra2.providerGetKey} ›", onClick = ::openKeyPage)

        Spacer(Modifier.height(18.dp))
        Text(
            text = s.extra.osAccountSection,
            style = MaterialTheme.typography.titleSmall,
            color = CloudMuted,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        LabeledField(
            label = s.osUsername,
            value = username,
            placeholder = s.osUsername,
            onValueChange = { username = it }
        )
        Spacer(Modifier.height(12.dp))
        LabeledField(
            label = s.osPassword,
            value = password,
            placeholder = s.osPassword,
            isPassword = true,
            onValueChange = { password = it }
        )

        ErrorNote(error)
        Spacer(Modifier.height(16.dp))
        GlassButton(text = s.osSignIn, modifier = Modifier.fillMaxWidth(), busy = busy) { signIn() }
    }
}

@Composable
private fun SubdlBody(version: Int, onChange: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var connected by remember(version) {
        mutableStateOf(SubtitleProviderPrefs.value(context, SubdlSource.id, "api_key").isNotBlank())
    }
    var email by remember(version) { mutableStateOf(SubtitleProviderPrefs.value(context, SubdlSource.id, "email")) }
    var password by remember { mutableStateOf(SubtitleProviderPrefs.value(context, SubdlSource.id, "password")) }
    var apiKey by remember(version) { mutableStateOf(SubtitleProviderPrefs.value(context, SubdlSource.id, "api_key")) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun openKeyPage() {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SubdlSource.signupUrl)))
        }
    }

    fun signIn() {
        busy = true
        error = null
        scope.launch {
            val result = Subdl.login(email.trim(), password)
            busy = false
            if (result.apiKey == null) {
                error = result.error?.takeIf { it.isNotBlank() } ?: s.osLoginFailed
            } else {
                SubtitleProviderPrefs.put(context, SubdlSource.id, "email", email)
                SubtitleProviderPrefs.put(context, SubdlSource.id, "password", password)
                SubtitleProviderPrefs.put(context, SubdlSource.id, "api_key", result.apiKey)
                apiKey = result.apiKey
                connected = true
                onChange()
            }
        }
    }

    Text(s.extra2.subdlHint, style = MaterialTheme.typography.bodySmall, color = CloudMuted)

    if (connected) {
        Spacer(Modifier.height(14.dp))
        StatusCard(
            signedIn = true,
            signedInLabel = s.extra2.providerConnected,
            signedOutLabel = s.extra2.providerNotConnected,
            account = email.trim().takeIf { it.isNotBlank() },
            accountLabel = s.extra.osSignedInAs
        )
        Spacer(Modifier.height(14.dp))
        GhostButton(text = s.osSignOut, modifier = Modifier.fillMaxWidth()) {
            SubtitleProviderPrefs.clear(context, SubdlSource.id)
            connected = false
            apiKey = ""
            onChange()
        }
    } else {
        Spacer(Modifier.height(16.dp))
        LabeledField(
            label = s.extra2.subdlEmail,
            value = email,
            placeholder = s.extra2.subdlEmail,
            onValueChange = { email = it }
        )
        Spacer(Modifier.height(12.dp))
        LabeledField(
            label = s.osPassword,
            value = password,
            placeholder = s.osPassword,
            isPassword = true,
            onValueChange = { password = it }
        )

        ErrorNote(error)
        Spacer(Modifier.height(16.dp))
        GlassButton(text = s.osSignIn, modifier = Modifier.fillMaxWidth(), busy = busy) { signIn() }

        Spacer(Modifier.height(20.dp))
        LabeledField(
            label = s.osApiKey,
            value = apiKey,
            placeholder = s.osApiKey,
            onValueChange = { value ->
                apiKey = value
                SubtitleProviderPrefs.put(context, SubdlSource.id, "api_key", value)
                connected = value.isNotBlank()
                onChange()
            }
        )
        Spacer(Modifier.height(6.dp))
        TextLink("${s.extra2.providerGetKey} ›", onClick = ::openKeyPage)
    }
}

@Composable
private fun ErrorNote(error: String?) {
    if (error == null) return
    Spacer(Modifier.height(14.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                SmoothCornerShape(14.dp),
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TextLink(text: String, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Text(
            text = text,
            color = BitCyan,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StatusCard(
    signedIn: Boolean,
    signedInLabel: String,
    signedOutLabel: String,
    account: String?,
    accountLabel: (String) -> String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurfaceVariant)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(50))
                .background(if (signedIn) BitCyan else CloudMuted)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (signedIn) signedInLabel else signedOutLabel,
                style = MaterialTheme.typography.titleMedium,
                color = if (signedIn) BitCyan else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            if (account != null) {
                Text(accountLabel(account), style = MaterialTheme.typography.bodySmall, color = CloudMuted)
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    placeholder: String,
    hint: String? = null,
    isPassword: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = CloudMuted)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(14.dp), tint = InkSurfaceVariant)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (value.isEmpty()) {
                Text(placeholder, color = CloudFaint, style = MaterialTheme.typography.bodyLarge)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize
                ),
                cursorBrush = SolidColor(BitCyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = CloudMuted)
        }
    }
}
