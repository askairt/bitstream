package com.bitstream.app.ui.screens.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import coil3.compose.AsyncImage
import com.bitstream.app.R
import com.bitstream.app.data.PlayRequest
import com.bitstream.app.data.WatchEntry
import com.bitstream.app.data.WatchStore
import com.bitstream.app.data.WatchlistEntry
import com.bitstream.app.data.WatchlistStore
import com.bitstream.app.engine.OfflineStore
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.ProgressTrack
import com.bitstream.app.ui.components.RemotePosterCard
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.BitStringsExtra
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.rememberPosterMinWidth
import kotlinx.coroutines.delay

@Composable
fun LibraryScreen(
    onResumePlay: (PlayRequest) -> Unit,
    onOpenLive: (String, String) -> Unit
) {
    val s = LocalStrings.current
    val extra = s.extra
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }

    val watchRevision = WatchStore.revision
    val continueEntries = remember(watchRevision) { WatchStore.continueWatching(context) }

    val listRevision = WatchlistStore.revision
    val listEntries = remember(listRevision) { WatchlistStore.all(context) }

    // Downloads refresh every second while the tab is shown; the byte delta
    // between samples gives the live download speed.
    var downloads by remember { mutableStateOf(OfflineStore.listDownloads(context)) }
    var downloadSpeeds by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    // Poll on every tab: the header count and the Downloads badge read this list,
    // and refreshing only on tab 2 left them stale while a download finished.
    LaunchedEffect(tab) {
        var prevBytes = OfflineStore.listDownloads(context)
            .associate { it.url to it.bytesDownloaded }
        var prevTime = System.currentTimeMillis()
        while (true) {
            delay(1_000)
            val now = OfflineStore.listDownloads(context)
            val time = System.currentTimeMillis()
            if (tab == 2) {
                val seconds = ((time - prevTime).coerceAtLeast(1)) / 1000.0
                downloadSpeeds = buildMap {
                    now.forEach { row ->
                        val before = prevBytes[row.url]
                        if (before != null && row.state == Download.STATE_DOWNLOADING &&
                            row.bytesDownloaded >= before
                        ) {
                            put(row.url, ((row.bytesDownloaded - before) / seconds).toLong())
                        }
                    }
                }
            }
            downloads = now
            prevBytes = now.associate { it.url to it.bytesDownloaded }
            prevTime = time
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
    ) {
        Text(
            text = s.libraryTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = extra.libraryStats(continueEntries.size, listEntries.size, downloads.size),
            style = MaterialTheme.typography.bodySmall,
            color = CloudMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SegmentTab(s.libraryContinue, continueEntries.size, tab == 0) { tab = 0 }
            SegmentTab(s.libraryList, listEntries.size, tab == 1) { tab = 1 }
            SegmentTab(extra.downloadsTitle, downloads.size, tab == 2) { tab = 2 }
        }
        Spacer(Modifier.height(14.dp))

        if (tab == 0) {
            if (continueEntries.isEmpty()) {
                EmptyState(R.drawable.ic_player_play, s.libraryEmptyContinue)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(continueEntries, key = { _, e -> e.key }) { _, entry ->
                        ContinueRow(
                            entry = entry,
                            extra = extra,
                            onResume = {
                                val api = entry.apiName
                                val detail = entry.detailUrl
                                if (entry.resolveData.isNullOrBlank() &&
                                    !api.isNullOrBlank() && !detail.isNullOrBlank()
                                ) {
                                    onOpenLive(api, detail)
                                } else {
                                    onResumePlay(entry.toPlayRequest())
                                }
                            },
                            onRemove = { WatchStore.remove(context, entry.key) }
                        )
                    }
                }
            }
        } else if (tab == 1) {
            if (listEntries.isEmpty()) {
                EmptyState(R.drawable.ic_bookmark, s.libraryEmptyList)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = rememberPosterMinWidth()),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    gridItemsIndexed(listEntries, key = { _, e -> e.key }) { i, entry ->
                        ListCard(
                            entry = entry,
                            index = i,
                            extra = extra,
                            onOpen = { entry.apiName?.let { onOpenLive(it, entry.url) } },
                            onRemove = { WatchlistStore.remove(context, entry.key) }
                        )
                    }
                }
            }
        } else {
            if (downloads.isEmpty()) {
                EmptyState(R.drawable.ic_player_download, extra.downloadsEmpty)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        val used = downloads.sumOf {
                            (if (it.totalBytes > 0) it.totalBytes else it.bytesDownloaded)
                        }
                        Text(
                            text = extra.downloadsStorage(formatBytes(context, used)),
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudMuted
                        )
                    }
                    itemsIndexed(downloads, key = { _, d -> d.url }) { _, row ->
                        DownloadRow(
                            row = row,
                            extra = extra,
                            speed = downloadSpeeds[row.url] ?: 0L,
                            onRemove = {
                                OfflineStore.remove(context, row.url)
                                downloads = OfflineStore.listDownloads(context)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** "12m ago" / "3h ago" / "5d ago", used by the continue watching rows. */
private fun timeAgo(extra: BitStringsExtra, ms: Long): String {
    val minutes = ((System.currentTimeMillis() - ms).coerceAtLeast(0L)) / 60_000
    return when {
        minutes < 1 -> extra.timeAgoNow
        minutes < 60 -> extra.timeAgoMinutes(minutes.toInt())
        minutes < 60 * 24 -> extra.timeAgoHours((minutes / 60).toInt())
        else -> extra.timeAgoDays((minutes / (60 * 24)).toInt())
    }
}

/** "45m left" / "2h left", or null when the position is unknown. */
private fun remainingLabel(extra: BitStringsExtra, ms: Long): String? {
    if (ms <= 0L) return null
    val minutes = (ms + 59_999L) / 60_000L
    return if (minutes < 60) extra.timeMinutesLeft(minutes.toInt())
    else extra.timeHoursLeft((minutes / 60L).toInt())
}

private fun downloadStateLabel(extra: BitStringsExtra, state: Int): String = when (state) {
    Download.STATE_COMPLETED -> extra.downloadStateDone
    Download.STATE_QUEUED -> extra.downloadStateQueued
    Download.STATE_STOPPED -> extra.downloadStatePaused
    Download.STATE_FAILED -> extra.downloadStateFailed
    else -> extra.downloadStateDownloading
}

@Composable
private fun SegmentTab(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan else InkSurfaceVariant,
        label = "segBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Ink else CloudMuted,
        label = "segFg"
    )
    Pressable(onClick = onClick) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
            if (count > 0) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = count.toString(),
                    color = if (selected) Ink.copy(alpha = 0.65f) else CloudMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EmptyState(icon: Int, message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = CloudMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = message,
                color = CloudMuted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(50))
            .background(InkSurfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "✕", color = CloudMuted, style = MaterialTheme.typography.bodySmall)
    }
}

/** One row in the Downloads tab: state, progress, size and speed. */
@Composable
private fun DownloadRow(
    row: OfflineStore.DownloadRow,
    extra: BitStringsExtra,
    speed: Long,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val done = row.state == Download.STATE_COMPLETED
    val failed = row.state == Download.STATE_FAILED
    val active = row.state == Download.STATE_DOWNLOADING ||
        row.state == Download.STATE_QUEUED ||
        row.state == Download.STATE_STOPPED

    val downloaded = formatBytes(context, row.bytesDownloaded)
    val totalLabel = if (row.totalBytes > 0) formatBytes(context, row.totalBytes) else null
    val sizeText = if (totalLabel != null) "$downloaded / $totalLabel" else downloaded
    val speedText = if (row.state == Download.STATE_DOWNLOADING && speed > 0) {
        " · ${formatBytes(context, speed)}/s"
    } else {
        ""
    }
    val sizeLine = buildString {
        append(sizeText)
        if (active) append(" · ${row.percent}%")
        append(speedText)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(InkSurface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StateChip(
                    label = downloadStateLabel(extra, row.state),
                    done = done,
                    failed = failed
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = sizeLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = CloudMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (active) {
                Spacer(Modifier.height(9.dp))
                ProgressTrack(progress = row.percent / 100f)
            }
        }
        Spacer(Modifier.width(12.dp))
        RemoveButton(onRemove)
    }
}

@Composable
private fun StateChip(label: String, done: Boolean, failed: Boolean) {
    val tint = when {
        done -> BitCyan
        failed -> Color(0xFFE2574C)
        else -> CloudMuted
    }
    Text(
        text = label,
        color = tint,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

@Composable
private fun ContinueRow(
    entry: WatchEntry,
    extra: BitStringsExtra,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    Pressable(onClick = onResume, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(InkSurface)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(InkSurfaceVariant, BitBlue.copy(alpha = 0.35f))
                        )
                    )
            ) {
                if (!entry.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = entry.posterUrl,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_player_play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                FitTitle(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2
                )
                val meta = listOfNotNull(
                    entry.apiName?.takeIf { it.isNotBlank() },
                    if (entry.season != null && entry.episode != null) {
                        extra.episodeLabel(entry.season, entry.episode)
                    } else {
                        null
                    },
                    timeAgo(extra, entry.updatedAt)
                ).joinToString(" · ")
                Spacer(Modifier.height(3.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(9.dp))
                ProgressTrack(entry.progress)
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${(entry.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = BitCyan,
                        fontWeight = FontWeight.Bold
                    )
                    remainingLabel(extra, entry.remainingMs)?.let { left ->
                        Text(
                            text = "  ·  $left",
                            style = MaterialTheme.typography.labelSmall,
                            color = CloudMuted
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            RemoveButton(onRemove)
        }
    }
}

@Composable
private fun ListCard(
    entry: WatchlistEntry,
    index: Int,
    extra: BitStringsExtra,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    Box {
        Pressable(onClick = onOpen) {
            RemotePosterCard(
                title = entry.title,
                subtitle = listOfNotNull(
                    entry.apiName?.takeIf { it.isNotBlank() },
                    timeAgo(extra, entry.addedAt)
                ).joinToString(" · "),
                posterUrl = entry.posterUrl,
                index = index,
                fillWidth = true
            )
        }
        entry.type?.takeIf { it.isNotBlank() }?.let { type ->
            Text(
                text = type.uppercase(),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x99000000))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        RemoveButton(onRemove, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
    }
}

/** Short human size such as "12 MB"; used by the Downloads rows. */
private fun formatBytes(context: android.content.Context, bytes: Long): String =
    android.text.format.Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0L))
