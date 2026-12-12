package com.bitstream.app.ui.screens.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.bitstream.app.data.PlayRequest
import com.bitstream.app.data.WatchEntry
import com.bitstream.app.data.WatchStore
import com.bitstream.app.data.WatchlistEntry
import com.bitstream.app.data.WatchlistStore
import com.bitstream.app.engine.OfflineStore
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.RemotePosterCard
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.rememberPosterMinWidth
import androidx.media3.exoplayer.offline.Download
import kotlinx.coroutines.delay

@Composable
fun LibraryScreen(
    onResumePlay: (PlayRequest) -> Unit,
    onOpenLive: (String, String) -> Unit
) {
    val s = LocalStrings.current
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
    LaunchedEffect(tab) {
        if (tab == 2) {
            var prevBytes = OfflineStore.listDownloads(context)
                .associate { it.url to it.bytesDownloaded }
            var prevTime = System.currentTimeMillis()
            while (true) {
                delay(1_000)
                val now = OfflineStore.listDownloads(context)
                val time = System.currentTimeMillis()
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
                downloads = now
                prevBytes = now.associate { it.url to it.bytesDownloaded }
                prevTime = time
            }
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
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SegmentTab(s.libraryContinue, tab == 0) { tab = 0 }
            SegmentTab(s.libraryList, tab == 1) { tab = 1 }
            SegmentTab(s.extra.downloadsTitle, tab == 2) { tab = 2 }
        }
        Spacer(Modifier.height(14.dp))

        if (tab == 0) {
            if (continueEntries.isEmpty()) {
                EmptyState(s.libraryEmptyContinue)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(continueEntries) { i, entry ->
                        ContinueRow(
                            entry = entry,
                            index = i,
                            removeLabel = s.libraryRemove,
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
                EmptyState(s.libraryEmptyList)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = rememberPosterMinWidth()),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    gridItemsIndexed(listEntries) { i, entry ->
                        ListCard(
                            entry = entry,
                            index = i,
                            onOpen = { entry.apiName?.let { onOpenLive(it, entry.url) } },
                            onRemove = { WatchlistStore.remove(context, entry.key) }
                        )
                    }
                }
            }
        } else {
            if (downloads.isEmpty()) {
                EmptyState(s.extra.downloadsEmpty)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(downloads.size, key = { downloads[it].url }) { i ->
                        val row = downloads[i]
                        DownloadRow(
                            title = row.title,
                            percent = row.percent,
                            done = row.state == Download.STATE_COMPLETED,
                            bytesDownloaded = row.bytesDownloaded,
                            totalBytes = row.totalBytes,
                            speed = downloadSpeeds[row.url] ?: 0L,
                            removeLabel = s.extra.downloadsRemove,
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

@Composable
private fun SegmentTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan else InkSurfaceVariant,
        label = "segBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Ink else CloudMuted,
        label = "segFg"
    )
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            color = CloudMuted,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 40.dp)
        )
    }
}

/** One row in the Downloads tab: title, progress bar or "done", size and speed. */
@Composable
private fun DownloadRow(
    title: String,
    percent: Int,
    done: Boolean,
    bytesDownloaded: Long,
    totalBytes: Long,
    speed: Long,
    removeLabel: String,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val downloaded = formatBytes(context, bytesDownloaded)
    val totalLabel = if (totalBytes > 0) formatBytes(context, totalBytes) else null
    val sizeText = if (totalLabel != null) "$downloaded / $totalLabel" else downloaded
    val speedText = if (!done && speed > 0) " · ${formatBytes(context, speed)}/s" else ""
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            if (done) {
                Text(
                    text = "✓ $sizeText",
                    color = BitCyan,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                ProgressTrack(progress = percent / 100f)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$sizeText · $percent%$speedText",
                    style = MaterialTheme.typography.labelSmall,
                    color = CloudMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Pressable(onClick = onRemove) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(50))
                    .background(InkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✕", color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Short human size such as "12 MB"; used by the Downloads rows. */
private fun formatBytes(context: android.content.Context, bytes: Long): String =
    android.text.format.Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0L))

@Composable
private fun ContinueRow(
    entry: WatchEntry,
    index: Int,
    removeLabel: String,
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
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                FitTitle(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2
                )
                if (!entry.apiName.isNullOrBlank()) {
                    Text(
                        text = entry.apiName,
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                ProgressTrack(entry.progress)
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(50))
                    .background(InkSurfaceVariant)
                    .clickableNoRipple(onRemove),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✕", color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ProgressTrack(progress: Float) {
    com.bitstream.app.ui.components.ProgressTrack(progress = progress)
}
@Composable
private fun ListCard(
    entry: WatchlistEntry,
    index: Int,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    Box {
        Pressable(onClick = onOpen) {
            RemotePosterCard(
                title = entry.title,
                subtitle = entry.apiName.orEmpty(),
                posterUrl = entry.posterUrl,
                index = index,
                fillWidth = true
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(26.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x99000000))
                .clickableNoRipple(onRemove),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "✕", color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Small clickable overlay helper for remove buttons on top of cards. */
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)
