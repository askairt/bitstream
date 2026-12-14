package com.bitstream.app.ui.screens.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bitstream.app.engine.Updater
import com.bitstream.app.ui.components.BitstreamMark
import com.bitstream.app.ui.components.GlassDialog
import com.bitstream.app.ui.components.GlassDialogButton
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

/**
 * In-app update prompt, styled to match the rest of Bitstream (Ink surfaces,
 * the app mark and a cyan primary action) instead of the stock Material dialog.
 *
 * The release notes are parsed into headings, bullets and paragraphs: the GitHub
 * body is markdown, and rendering it as one block of text made a wall of hyphens
 * that was hard to scan.
 *
 * @param progress 0..1 while downloading, or null when idle.
 * @param permissionNeeded when true the primary action opens the install
 *   permission settings instead of starting the download.
 */
@Composable
fun UpdateDialog(
    info: Updater.UpdateInfo,
    progress: Float?,
    permissionNeeded: Boolean,
    onUpdate: () -> Unit,
    onSkip: () -> Unit,
    onCancel: () -> Unit,
    onLater: () -> Unit
) {
    val s = LocalStrings.current
    val downloading = progress != null
    val notes = info.notes.trim()
    // Landscape (the popup can appear over the player) is short, so the notes
    // region scales with the screen instead of forcing a fixed 280dp.
    val notesMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.40f).dp
        .coerceIn(140.dp, 300.dp)

    GlassDialog(
        onDismiss = { if (!downloading) onLater() },
        dismissOnOutsideClick = !downloading
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BitstreamMark(size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.updateAvailable,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "v${info.version}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BitCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (notes.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(SmoothCornerShape(18.dp), tint = Ink)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = s.whatsNew,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.weight(1f))
                        if (info.apkSize > 0) {
                            Text(
                                text = info.sizeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = CloudMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ReleaseNotes(
                        notes = notes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = notesMaxHeight)
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else if (info.apkSize > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = info.sizeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted
                )
            }

            if (permissionNeeded) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = s.installPermission,
                    style = MaterialTheme.typography.bodySmall,
                    color = BitCyan
                )
            }

            if (downloading) {
                Spacer(Modifier.height(18.dp))
                LinearProgressIndicator(
                    progress = { progress ?: 0f },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    color = BitCyan,
                    trackColor = InkSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${s.downloadingUpdate} ${((progress ?: 0f) * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted
                )
            }

            Spacer(Modifier.height(20.dp))
            GlassDialogButton(
                label = if (downloading) s.downloadingUpdate else s.updateNow,
                onClick = onUpdate,
                primary = true,
                enabled = !downloading
            )

            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Pressable(onClick = if (downloading) onCancel else onSkip) {
                    Text(
                        text = if (downloading) s.cancel else s.updateSkip,
                        style = MaterialTheme.typography.labelLarge,
                        color = CloudMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Renders a markdown-ish release body as a readable list instead of one long
 * string: `#` headings, `-`/`*` bullets with a cyan marker, and plain lines as
 * paragraphs. Blank lines become a small gap.
 */
@Composable
private fun ReleaseNotes(notes: String, modifier: Modifier = Modifier) {
    val lines = remember(notes) { parseNotes(notes) }
    Column(modifier = modifier) {
        lines.forEach { line ->
            when (line.kind) {
                NoteKind.Heading -> {
                    if (line.spaceBefore) Spacer(Modifier.height(10.dp))
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                NoteKind.Bullet -> {
                    Row(modifier = Modifier.padding(top = 1.dp, bottom = 1.dp)) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp, end = 10.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(BitCyan.copy(alpha = 0.75f))
                        )
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudMuted
                        )
                    }
                }
                NoteKind.Body -> Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
                NoteKind.Gap -> Spacer(Modifier.height(7.dp))
            }
        }
    }
}

private enum class NoteKind { Heading, Bullet, Body, Gap }

private data class NoteLine(
    val kind: NoteKind,
    val text: String = "",
    val spaceBefore: Boolean = false
)

private fun parseNotes(raw: String): List<NoteLine> {
    val out = mutableListOf<NoteLine>()
    var sawContent = false
    raw.lines().forEach { line ->
        val text = line.trim()
        when {
            text.isEmpty() -> {
                if (sawContent && out.lastOrNull()?.kind != NoteKind.Gap) {
                    out.add(NoteLine(NoteKind.Gap))
                }
            }
            text.startsWith("#") -> {
                val heading = cleanNoteText(text.trimStart('#').trim())
                if (heading.isNotEmpty()) {
                    out.add(NoteLine(NoteKind.Heading, heading, spaceBefore = sawContent))
                    sawContent = true
                }
            }
            text.startsWith("- ") || text.startsWith("* ") || text.startsWith("• ") -> {
                out.add(NoteLine(NoteKind.Bullet, cleanNoteText(text.drop(2).trim())))
                sawContent = true
            }
            else -> {
                out.add(NoteLine(NoteKind.Body, cleanNoteText(text)))
                sawContent = true
            }
        }
    }
    while (out.lastOrNull()?.kind == NoteKind.Gap) out.removeAt(out.size - 1)
    return out
}

/** Drops the inline markdown that would otherwise show up as literal symbols. */
private fun cleanNoteText(text: String): String =
    text.replace("**", "").replace("__", "").replace("`", "")

/** Small, consistent notice used for "up to date" and error feedback. */
@Composable
fun UpdateNoticeDialog(
    title: String,
    message: String,
    action: String,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = CloudMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            GlassDialogButton(label = action, onClick = onDismiss, primary = true)
        }
    }
}