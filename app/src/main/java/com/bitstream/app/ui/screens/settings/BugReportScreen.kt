package com.bitstream.app.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.AppInfo
import com.bitstream.app.engine.AppLog
import com.bitstream.app.engine.CrashLog
import com.bitstream.app.engine.DeviceInfo
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant

@Composable
fun BugReportScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var description by remember { mutableStateOf("") }
    var includeLogs by remember { mutableStateOf(true) }

    val revision = AppLog.revision
    val logText = remember(revision) { AppLog.text(300) }
    val crash = remember(revision) { CrashLog.read(context) }

    fun buildReport(): String = buildString {
        append(description.trim().ifBlank { "(no description)" })
        append("\n\n--- device ---\n")
        append(DeviceInfo.summary(context))
        if (includeLogs) {
            append("\n\n--- app log ---\n")
            append(logText.ifBlank { "(empty)" })
            if (crash != null) {
                append("\n\n--- last crash ---\n")
                append(crash.take(6000))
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
        BackPill(label = "‹ ${s.back}", onClick = onBack)
        Spacer(Modifier.height(20.dp))
        Text(
            text = s.reportBug,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(s.bugReportHint, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)

        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(InkSurface)
                .padding(14.dp)
        ) {
            if (description.isEmpty()) {
                Text(
                    text = s.bugReportPlaceholder,
                    color = CloudMuted,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            BasicTextField(
                value = description,
                onValueChange = { description = it },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize
                ),
                cursorBrush = SolidColor(BitCyan),
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(InkSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.bugReportIncludeLogs,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            BitToggle(checked = includeLogs, onCheckedChange = { includeLogs = it })
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = s.bugReportPreview,
            color = CloudMuted,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(InkSurfaceVariant)
                .padding(14.dp)
        ) {
            Text(
                text = buildReport(),
                color = CloudMuted,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionPill(s.copy) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("bug report", buildReport()))
                NoticeBus.show(s.done)
            }
            ActionPill(s.btnShare) {
                share(context, "Bitstream bug report", buildReport())
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionPill(s.openGithub) {
                val body = buildReport()
                val title = description.lineSequence()
                    .firstOrNull { it.isNotBlank() }
                    ?.take(80)
                    ?: "Bug report"
                val url = "${AppInfo.GITHUB_REPO_URL}/issues/new" +
                    "?title=${Uri.encode(title)}&body=${Uri.encode(body)}"
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        }

        Spacer(Modifier.height(120.dp))
    }
}
