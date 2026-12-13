package com.bitstream.app.ui.screens.player

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** Items before the first language row: section label, spacer, Off row. */
private const val SUBTITLE_FIRST_GROUP_ITEM = 3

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
    // One row per language; duplicates open a nested list of sources instead of
    // repeating the same language a dozen times.
    val groups = remember(tracks) { tracks.groupBy { it.label } }
    var expandedLabel by remember(tracks) {
        mutableStateOf(
            groups.entries.firstOrNull { (_, list) ->
                list.size > 1 && list.any { it.selected }
            }?.key
        )
    }
    // Land the list on the language that is currently in use instead of the top.
    val listState = rememberLazyListState()
    val selectedGroupIndex = groups.entries.indexOfFirst { (_, list) -> list.any { it.selected } }
    LaunchedEffect(tracks, selectedGroupIndex) {
        if (selectedGroupIndex >= 0) {
            // Content: section label, spacer, Off row, then one item per language.
            val target = (SUBTITLE_FIRST_GROUP_ITEM + selectedGroupIndex - 1).coerceAtLeast(0)
            listState.scrollToItem(target)
        }
    }
    PickerSplitOverlay(
        title = s.subtitles,
        subtitle = activeName ?: if (offSelected) s.subtitlesOff else null,
        onClose = onClose,
        contentState = listState,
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
            groups.forEach { (label, variants) ->
                val expanded = variants.size > 1 && expandedLabel == label
                item {
                    Spacer(Modifier.height(8.dp))
                    if (variants.size == 1) {
                        val track = variants.first()
                        PickerRow(
                            title = track.label,
                            subtitle = subtitleSummary(track),
                            selected = track.selected,
                            leading = { PickerBadge(text = track.badge, accent = track.selected) },
                            onClick = { onSelectTrack(track) }
                        )
                    } else {
                        val active = variants.firstOrNull { it.selected }
                        PickerRow(
                            title = label,
                            subtitle = active?.let { subtitleSummary(it) }
                                ?: s.extra.subtitleVariants(variants.size),
                            selected = active != null,
                            showChevron = true,
                            leading = {
                                PickerBadge(text = variants.first().badge, accent = active != null)
                            },
                            onClick = { expandedLabel = if (expanded) null else label }
                        )
                    }
                }
                if (expanded) {
                    variants.forEach { track ->
                        item {
                            PickerRow(
                                title = "↳ " + (track.detail?.takeIf { it.isNotBlank() }
                                    ?: track.kind ?: track.label),
                                subtitle = track.kind?.takeIf { it.isNotBlank() },
                                selected = track.selected,
                                onClick = { onSelectTrack(track) }
                            )
                        }
                    }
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

/** Secondary line for a track: origin plus the source/format detail. */
private fun subtitleSummary(track: SubtitleTrack): String? =
    listOfNotNull(track.kind, track.detail)
        .joinToString(" · ")
        .takeIf { it.isNotBlank() }
