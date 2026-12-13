package com.bitstream.app.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bitstream.app.ui.components.PickerBadge
import com.bitstream.app.ui.components.PickerRow
import com.bitstream.app.ui.components.PickerSectionLabel
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant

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
    val panelWidth = (LocalConfiguration.current.screenWidthDp * 0.34f).coerceIn(220f, 340f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pressable(onClick = onClose) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "‹",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = s.subtitles,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    val sub = activeName ?: if (offSelected) s.subtitlesOff else null
                    if (sub != null) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CloudMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxSize()) {
                // Left: actions, always reachable without scrolling.
                Column(
                    modifier = Modifier
                        .width(panelWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    PickerSectionLabel(s.extra.pickerOnline)
                    Spacer(Modifier.height(8.dp))
                    PickerRow(title = s.extra.subtitleImportLink, showChevron = true, onClick = onImportLink)
                    Spacer(Modifier.height(8.dp))
                    PickerRow(title = s.extra.subtitleImportFile, showChevron = true, onClick = onImportFile)
                    Spacer(Modifier.height(8.dp))
                    PickerRow(title = s.downloadSubtitles, showChevron = true, onClick = onDownload)
                    Spacer(Modifier.height(18.dp))
                    PickerRow(title = s.subtitleStyle, showChevron = true, onClick = onStyle)
                    if (canSync) {
                        Spacer(Modifier.height(8.dp))
                        PickerRow(title = s.subtitleSync, showChevron = true, onClick = onSync)
                    }
                    Spacer(Modifier.height(24.dp))
                }
                Spacer(Modifier.width(16.dp))
                // Right: the track list.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    PickerSectionLabel(s.extra.pickerTracks)
                    Spacer(Modifier.height(8.dp))
                    PickerRow(title = s.subtitlesOff, selected = offSelected, onClick = onSelectOff)
                    tracks.forEach { track ->
                        Spacer(Modifier.height(8.dp))
                        PickerRow(
                            title = track.label,
                            subtitle = track.kind,
                            selected = track.selected,
                            leading = { PickerBadge(text = track.badge, accent = track.selected) },
                            onClick = { onSelectTrack(track) }
                        )
                    }
                    if (tracks.isEmpty()) {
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
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}