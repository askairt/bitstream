package com.bitstream.app.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitstream.app.data.TraktPrefs
import com.bitstream.app.engine.Trakt
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.GhostButton
import com.bitstream.app.ui.components.GlassButton
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.components.SectionLabel
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tracker accounts that keep watch history in sync. Today that is Trakt; the
 * screen is named "Connections" because AniList slots in beside it later.
 */
@Composable
fun ConnectionsScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var signedIn by remember { mutableStateOf(TraktPrefs.isSignedIn(context)) }
    var name by remember { mutableStateOf(TraktPrefs.displayName(context)) }
    var scrobble by remember { mutableStateOf(TraktPrefs.scrobbleEnabled(context)) }
    var device by remember { mutableStateOf<Trakt.DeviceCode?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    fun connect() {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            val code = runCatching { Trakt.requestDeviceCode() }.getOrNull()
            busy = false
            if (code == null) {
                status = s.extra2.traktError
            } else {
                device = code
                status = s.extra2.traktWaiting
            }
        }
    }

    // Poll only while a device code is on screen. Leaving the screen cancels it.
    LaunchedEffect(device?.deviceCode) {
        val code = device ?: return@LaunchedEffect
        val deadline = System.currentTimeMillis() + code.expiresIn * 1000L
        var interval = code.interval.coerceAtLeast(5)
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            when (val result = Trakt.pollDeviceToken(code.deviceCode)) {
                is Trakt.PollResult.Success -> {
                    TraktPrefs.saveTokens(
                        context,
                        result.tokens.accessToken,
                        result.tokens.refreshToken,
                        result.tokens.expiresAt
                    )
                    Trakt.fetchUser(context)
                    signedIn = true
                    name = TraktPrefs.displayName(context)
                    device = null
                    status = ""
                    return@LaunchedEffect
                }
                Trakt.PollResult.Pending -> Unit
                Trakt.PollResult.SlowDown -> interval += 2
                Trakt.PollResult.Expired -> {
                    status = s.extra2.traktExpired
                    device = null
                    return@LaunchedEffect
                }
                Trakt.PollResult.Denied -> {
                    status = s.extra2.traktDenied
                    device = null
                    return@LaunchedEffect
                }
                Trakt.PollResult.Invalid,
                Trakt.PollResult.AlreadyUsed,
                Trakt.PollResult.Error -> {
                    status = s.extra2.traktError
                    device = null
                    return@LaunchedEffect
                }
            }
        }
        status = s.extra2.traktExpired
        device = null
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
        BackPill(label = "‹ ${s.back}", onClick = onBack)
        Spacer(Modifier.height(20.dp))
        Text(
            text = s.extra2.connectionsTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = s.extra2.connectionsDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )

        Spacer(Modifier.height(22.dp))
        SectionLabel(s.extra2.traktTitle)

        if (!Trakt.isConfigured) {
            Card {
                Text(
                    text = s.extra2.traktNotConfigured,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudMuted
                )
            }
            Spacer(Modifier.height(120.dp))
            return@Column
        }

        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = s.extra2.traktTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (signedIn && name.isNotBlank()) {
                            s.extra2.traktSignedInAs(name)
                        } else {
                            s.extra2.traktDesc
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (signedIn) BitCyan else CloudMuted
                    )
                }
            }

            if (signedIn) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = s.extra2.traktScrobble,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = s.extra2.traktScrobbleDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudMuted
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    BitToggle(
                        checked = scrobble,
                        onCheckedChange = {
                            scrobble = it
                            TraktPrefs.setScrobbleEnabled(context, it)
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (signedIn) {
            GhostButton(text = s.extra2.traktDisconnect) {
                scope.launch {
                    Trakt.signOut(context)
                    signedIn = false
                    name = ""
                    scrobble = true
                    status = ""
                }
            }
        } else if (device == null) {
            GlassButton(
                text = s.extra2.traktConnect,
                busy = busy,
                onClick = { connect() }
            )
        }

        if (device != null) {
            Spacer(Modifier.height(16.dp))
            Card {
                Text(
                    text = s.extra2.traktCodeHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = device?.userCode.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 4.sp
                    ),
                    color = BitCyan,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton(text = s.extra2.traktCopyCode) {
                        val code = device?.userCode ?: return@GhostButton
                        val clipboard = context.getSystemService(
                            Context.CLIPBOARD_SERVICE
                        ) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Trakt", code))
                        NoticeBus.show(s.extra2.traktCopied)
                    }
                    GhostButton(text = s.extra2.traktOpenActivate) {
                        openUrl(device?.verificationUrl ?: "https://trakt.tv/activate")
                    }
                }
                if (status.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudMuted
                    )
                }
            }
        } else if (status.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = CloudMuted
            )
        }

        Spacer(Modifier.height(120.dp))
    }
}

/** A plain glass card with the screen's standard padding. */
@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(16.dp)
    ) {
        content()
    }
}