package com.bitstream.app.ui.screens.settings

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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.NetworkPrefs
import com.bitstream.app.engine.Network
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.SectionLabel
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

private val DNS_LABELS = listOf(
    "Off", "Google", "Cloudflare", "AdGuard", "DNS.WATCH", "Quad9", "DNS.SB", "Canadian Shield"
)

@Composable
fun NetworkSettingsScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current

    var dns by remember { mutableIntStateOf(NetworkPrefs.dnsProvider(context)) }
    var proxyEnabled by remember { mutableStateOf(NetworkPrefs.proxyEnabled(context)) }
    var proxyType by remember { mutableIntStateOf(NetworkPrefs.proxyType(context)) }
    var host by remember { mutableStateOf(NetworkPrefs.proxyHost(context)) }
    var port by remember { mutableStateOf(NetworkPrefs.proxyPort(context).toString()) }

    // Rebuild the shared clients when leaving, so host/port edits do not fire a
    // rebuild per keystroke.
    DisposableEffect(Unit) {
        onDispose { Network.apply(context) }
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
            text = s.extra.network,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(s.extra.networkDesc, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)

        Spacer(Modifier.height(22.dp))
        SectionLabel(s.extra.dnsOverHttps)
        DNS_LABELS.forEachIndexed { index, label ->
            ChoiceRow(
                label = if (index == 0) s.extra.dnsOff else label,
                selected = dns == index
            ) {
                dns = index
                NetworkPrefs.setDnsProvider(context, index)
                Network.apply(context)
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(s.extra.proxy)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = s.extra.proxy,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(s.extra.proxyDesc, style = MaterialTheme.typography.bodySmall, color = CloudMuted)
            }
            Spacer(Modifier.width(12.dp))
            BitToggle(
                checked = proxyEnabled,
                onCheckedChange = {
                    proxyEnabled = it
                    NetworkPrefs.setProxyEnabled(context, it)
                    Network.apply(context)
                }
            )
        }

        if (proxyEnabled) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TypeChip(s.extra.proxyTypeHttp, proxyType == NetworkPrefs.PROXY_HTTP, Modifier.weight(1f)) {
                    proxyType = NetworkPrefs.PROXY_HTTP
                    NetworkPrefs.setProxy(context, proxyType, host, port.toIntOrNull() ?: 8080)
                    Network.apply(context)
                }
                TypeChip(s.extra.proxyTypeSocks, proxyType == NetworkPrefs.PROXY_SOCKS, Modifier.weight(1f)) {
                    proxyType = NetworkPrefs.PROXY_SOCKS
                    NetworkPrefs.setProxy(context, proxyType, host, port.toIntOrNull() ?: 8080)
                    Network.apply(context)
                }
            }
            Spacer(Modifier.height(10.dp))
            LabeledField(s.extra.proxyHost, host, "127.0.0.1") {
                host = it
                NetworkPrefs.setProxy(context, proxyType, it, port.toIntOrNull() ?: 8080)
            }
            Spacer(Modifier.height(10.dp))
            LabeledField(s.extra.proxyPort, port, "8080", numeric = true) {
                port = it.filter { c -> c.isDigit() }.take(5)
                NetworkPrefs.setProxy(context, proxyType, host, port.toIntOrNull() ?: 8080)
            }
        }

        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(16.dp), tint = InkSurface)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selected) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleMedium,
                    color = BitCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TypeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(14.dp), tint = if (selected) BitCyan.copy(alpha = 0.24f) else InkSurface)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) BitCyan else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    placeholder: String,
    numeric: Boolean = false,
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize
                ),
                cursorBrush = SolidColor(BitCyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
