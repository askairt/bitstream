package com.bitstream.app.ui.screens.player

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bitstream.app.ui.components.PickerBadge
import com.bitstream.app.ui.components.PickerRow
import com.bitstream.app.ui.components.PickerSectionLabel
import com.bitstream.app.ui.components.PickerSplitOverlay
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted

/** One selectable subtitle track in the picker. */
@Immutable
data class SubtitleTrack(
    val key: String,
    val label: String,
    val lang: String? = null,
    /** "Embedded", "Downloaded", "External", or null. */
    val kind: String? = null,
    /** Flag or language code shown in the leading badge. */
    val badge: String? = null,
    /** Extra distinguishing text: source host, file format, or a variant index. */
    val detail: String? = null,
    val selected: Boolean = false
)

/**
 * Subtitle picker laid out left/right like the sync screen: the actions (add
 * from a link, import a file, download, style, sync) sit in a fixed panel on the
 * left, and the list of tracks fills the right, so the actions never need a
 * scroll to be reached.
 */
@Composable
fun SubtitlePickerOverlay(
    activeName: String?,
    offSelected: Boolean,
    tracks: List<SubtitleTrack>,
    loading: Boolean,
    canSync: Boolean,
    onSelectOff: () -> Unit,
    onSelectTrack: (SubtitleTrack) -> Unit,
    onStyle: () -> Unit,
    onSync: () -> Unit,
    onImportLink: () -> Unit,
    onImportFile: () -> Unit,
    onDownload: () -> Unit,
    onClose: () -> Unit
) {
    val s = LocalStrings.current
    PickerSplitOverlay(
        title = s.subtitles,
        subtitle = activeName ?: if (offSelected) s.subtitlesOff else null,
        onClose = onClose,
        panel = {
            item { PickerSectionLabel(s.extra.pickerOnline) }
            item { Spacer(Modifier.height(8.dp)) }
            item { PickerRow(title = s.extra.subtitleImportLink, showChevron = true, onClick = onImportLink) }
            item { Spacer(Modifier.height(8.dp)) }
            item { PickerRow(title = s.extra.subtitleImportFile, showChevron = true, onClick = onImportFile) }
            item { Spacer(Modifier.height(8.dp)) }
            item { PickerRow(title = s.downloadSubtitles, showChevron = true, onClick = onDownload) }
            item { Spacer(Modifier.height(18.dp)) }
            item { PickerRow(title = s.subtitleStyle, showChevron = true, onClick = onStyle) }
            if (canSync) {
                item { Spacer(Modifier.height(8.dp)) }
                item { PickerRow(title = s.subtitleSync, showChevron = true, onClick = onSync) }
            }
        },
        content = {
            item { PickerSectionLabel(s.extra.pickerTracks) }
            item { Spacer(Modifier.height(8.dp)) }
            item { PickerRow(title = s.subtitlesOff, selected = offSelected, onClick = onSelectOff) }
            tracks.forEach { track ->
                item {
                    Spacer(Modifier.height(8.dp))
                    PickerRow(
                        title = track.label,
                        subtitle = listOfNotNull(track.kind, track.detail)
                            .joinToString(" · ")
                            .takeIf { it.isNotBlank() },
                        selected = track.selected,
                        leading = { PickerBadge(text = track.badge, accent = track.selected) },
                        onClick = { onSelectTrack(track) }
                    )
                }
            }
            if (tracks.isEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    if (loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = BitCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = s.loading,
                                color = CloudMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        Text(
                            text = s.noSubtitles,
                            color = CloudMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    )
}
