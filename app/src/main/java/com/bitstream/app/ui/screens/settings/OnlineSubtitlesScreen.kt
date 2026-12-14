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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.bitstream.app.data.AppInfo
import com.bitstream.app.data.SubtitleAccountPrefs
import com.bitstream.app.engine.AppLog
import com.bitstream.app.engine.OpenSubtitles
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

@Composable
fun OnlineSubtitlesScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var username by remember { mutableStateOf(SubtitleAccountPrefs.username(context)) }
    var password by remember { mutableStateOf(SubtitleAccountPrefs.password(context)) }
    var apiKey by remember { mutableStateOf(SubtitleAccountPrefs.apiKey(context)) }
    var signedIn by remember { mutableStateOf(SubtitleAccountPrefs.token(context) != null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun openApiKeyPage() {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppInfo.OPENSUBTITLES_API_URL)))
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
            }
        }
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
        Text(s.osHint, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)

        // Status first, so the account state is obvious before any field.
        Spacer(Modifier.height(18.dp))
        StatusCard(
            signedIn = signedIn,
            signedInLabel = s.osSignedIn,
            signedOutLabel = s.osNotSignedIn,
            account = if (signedIn) username.trim().takeIf { it.isNotBlank() } else null,
            accountLabel = s.extra.osSignedInAs
        )

        if (signedIn) {
            Spacer(Modifier.height(18.dp))
            GhostButton(text = s.osSignOut, modifier = Modifier.fillMaxWidth()) {
                SubtitleAccountPrefs.saveToken(context, null)
                signedIn = false
            }
        } else {
            Spacer(Modifier.height(22.dp))
            LabeledField(
                label = s.osApiKey,
                value = apiKey,
                placeholder = s.osApiKey,
                hint = s.osApiKeyHint,
                onValueChange = {
                    apiKey = it
                    SubtitleAccountPrefs.saveApiKey(context, it)
                }
            )
            Spacer(Modifier.height(6.dp))
            Pressable(onClick = { openApiKeyPage() }) {
                Text(
                    text = "${s.extra.osGetApiKey} ›",
                    color = BitCyan,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(22.dp))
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

            if (error != null) {
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(SmoothCornerShape(14.dp), tint = MaterialTheme.colorScheme.error.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            GlassButton(
                text = s.osSignIn,
                modifier = Modifier.fillMaxWidth(),
                busy = busy
            ) { signIn() }
        }

        Spacer(Modifier.height(120.dp))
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
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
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
                Text(
                    text = accountLabel(account),
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted
                )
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = CloudMuted
        )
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
