package com.bitstream.app.ui.screens.library

import androidx.annotation.DrawableRes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.bitstream.app.ui.components.ConfirmDialog
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.SearchGlyph
import com.bitstream.app.ui.components.remainingLabel
import com.bitstream.app.ui.components.timeAgo
import com.bitstream.app.ui.components.ProgressTrack
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.components.SwipeToRemove
import com.bitstream.app.ui.components.foldForSearch
import com.bitstream.app.ui.components.RemotePosterCard
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.BitStringsExtra
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.navigation.LibraryTabRequest
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.Motion
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.rememberPosterMinWidth
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    onResumePlay: (PlayRequest) -> Unit,
    onOpenLive: (String, String) -> Unit
) {
    val s = LocalStrings.current
    val extra = s.extra
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(LibraryTabRequest.consume()) }

    val watchRevision = WatchStore.revision
    val continueEntries = remember(watchRevision) { WatchStore.continueWatching(context) }

    val listRevision = WatchlistStore.revision
    val listEntries = remember(listRevision) { WatchlistStore.all(context) }

    // Search + sort for the saved-list tab. "Last watched" needs the watch store,
    // so it is keyed on that revision too and rebuilt when either store changes.
    var listQuery by remember { mutableStateOf("") }
    var listSort by remember { mutableIntStateOf(0) }
    // WatchStore keys by "provider|title", WatchlistEntry by the detail URL, so a
    // direct key join never matched and "Last watched" was a no-op. Match on the
    // title instead, the same way continue watching de-duplicates titles.
    val watchUpdatedAt = remember(watchRevision, listRevision) {
        WatchStore.all(context).associate { it.title.trim().lowercase() to it.updatedAt }
    }
    val visibleList = remember(listEntries, listQuery, listSort, watchUpdatedAt) {
        val q = foldForSearch(listQuery)
        val filtered = if (q.isBlank()) {
            listEntries
        } else {
            listEntries.filter {
                foldForSearch(it.title).contains(q) || foldForSearch(it.apiName.orEmpty()).contains(q)
            }
        }
        when (listSort) {
            1 -> filtered.sortedBy { it.title.lowercase() }
            2 -> filtered.sortedByDescending { watchUpdatedAt[it.title.trim().lowercase()] ?: 0L }
            else -> filtered
        }
    }

    // Downloads refresh every second while the tab is shown; the byte delta
    // between samples gives the live download speed.
    var downloads by remember { mutableStateOf<List<OfflineStore.DownloadRow>>(emptyList()) }
    var freeBytes by remember { mutableStateOf(0L) }
    var confirmRemoveDownload by remember { mutableStateOf<OfflineStore.DownloadRow?>(null) }
    var confirmRemoveFinished by remember { mutableStateOf(false) }
    // Multi-select for the saved list: tap cards to pick, then remove together.
    var selecting by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmRemoveSelected by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        selecting = false
        selectedKeys = emptySet()
    }
    var downloadSpeeds by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    // Poll on every tab: the header count and the Downloads badge read this list,
    // and refreshing only on tab 2 left them stale while a download finished.
    LaunchedEffect(tab) {
        // The download index and the cache live on disk, so every read runs off
        // the main thread; the first is done here for an immediate first paint.
        val initial = withContext(Dispatchers.IO) { OfflineStore.listDownloads(context) }
        downloads = initial
        var prevBytes = initial.associate { it.url to it.bytesDownloaded }
        var prevTime = System.currentTimeMillis()
        while (true) {
            // Tick every second only while the Downloads tab is open or a transfer
            // is live. Otherwise back off so an idle Library is not polled hard.
            val busy = tab == 2 || downloads.any {
                it.state == Download.STATE_DOWNLOADING ||
                    it.state == Download.STATE_QUEUED ||
                    it.state == Download.STATE_STOPPED
            }
            delay(if (busy) 1_000 else 5_000)
            val now = withContext(Dispatchers.IO) { OfflineStore.listDownloads(context) }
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
                freeBytes = withContext(Dispatchers.IO) {
                    runCatching {
                        android.os.StatFs(OfflineStore.cacheDir(context).path).availableBytes
                    }.getOrDefault(0L)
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
                        val remove = {
                            WatchStore.remove(context, entry.key)
                            NoticeBus.show(extra.removedFromContinue, extra.undo) {
                                WatchStore.save(context, entry)
                            }
                        }
                        SwipeToRemove(onRemove = remove) {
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
                                onRemove = remove
                            )
                        }
                    }
                }
            }
        } else if (tab == 1) {
            if (listEntries.isEmpty()) {
                EmptyState(R.drawable.ic_bookmark, s.libraryEmptyList)
            } else {
                LibraryToolbar(
                    query = listQuery,
                    onQueryChange = { listQuery = it },
                    sort = listSort,
                    onSortChange = { listSort = it },
                    extra = extra,
                    selecting = selecting,
                    selectedCount = selectedKeys.size,
                    allSelected = visibleList.isNotEmpty() &&
                        visibleList.all { it.key in selectedKeys },
                    onSelect = { selecting = true },
                    onToggleSelectAll = {
                        selectedKeys = if (visibleList.isNotEmpty() &&
                            visibleList.all { it.key in selectedKeys }
                        ) {
                            emptySet()
                        } else {
                            visibleList.map { it.key }.toSet()
                        }
                    },
                    onRemoveSelected = { confirmRemoveSelected = true },
                    onDone = {
                        selecting = false
                        selectedKeys = emptySet()
                    },
                    doneLabel = s.done
                )
                Spacer(Modifier.height(12.dp))
                if (visibleList.isEmpty()) {
                    EmptyState(R.drawable.ic_bookmark, extra.libraryNoMatch)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = rememberPosterMinWidth()),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        gridItemsIndexed(visibleList, key = { _, e -> e.key }) { i, entry ->
                            ListCard(
                                entry = entry,
                                index = i,
                                extra = extra,
                                selecting = selecting,
                                selected = entry.key in selectedKeys,
                                onOpen = {
                                    if (selecting) {
                                        selectedKeys = if (entry.key in selectedKeys) {
                                            selectedKeys - entry.key
                                        } else {
                                            selectedKeys + entry.key
                                        }
                                    } else {
                                        entry.apiName?.let { onOpenLive(it, entry.url) }
                                    }
                                },
                                onRemove = {
                                    WatchlistStore.remove(context, entry.key)
                                    NoticeBus.show(extra.removedFromList, extra.undo) {
                                        WatchlistStore.add(context, entry)
                                    }
                                }
                            )
                        }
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append(extra.downloadsStorage(formatBytes(context, used)))
                                    if (freeBytes > 0) {
                                        append(" · ")
                                        append(extra.storageFree(formatBytes(context, freeBytes)))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = CloudMuted,
                                modifier = Modifier.weight(1f)
                            )
                            if (downloads.any { it.state == Download.STATE_COMPLETED }) {
                                Pressable(onClick = { confirmRemoveFinished = true }) {
                                    Text(
                                        text = extra.removeFinished,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BitCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    itemsIndexed(downloads, key = { _, d -> d.url }) { _, row ->
                        DownloadRow(
                            row = row,
                            extra = extra,
                            speed = downloadSpeeds[row.url] ?: 0L,
                            onPause = { OfflineStore.pause(context, row.url) },
                            onResume = { OfflineStore.resume(context, row.url) },
                            onRetry = { OfflineStore.retry(context, row.url) },
                            onRemove = { confirmRemoveDownload = row }
                        )
                    }
                }
            }
        }
    }

    confirmRemoveDownload?.let { row ->
        ConfirmDialog(
            title = row.title,
            message = extra.removeDownloadConfirm,
            confirmLabel = extra.downloadsRemove,
            cancelLabel = s.cancel,
            onConfirm = {
                OfflineStore.remove(context, row.url)
                downloads = downloads.filterNot { it.url == row.url }
                confirmRemoveDownload = null
            },
            onCancel = { confirmRemoveDownload = null }
        )
    }

    if (confirmRemoveSelected) {
        val chosen = listEntries.filter { it.key in selectedKeys }
        ConfirmDialog(
            title = extra.removeSelected(chosen.size),
            message = extra.removeSelectedConfirm,
            confirmLabel = extra.downloadsRemove,
            cancelLabel = s.cancel,
            onConfirm = {
                chosen.forEach { WatchlistStore.remove(context, it.key) }
                selecting = false
                selectedKeys = emptySet()
                confirmRemoveSelected = false
                NoticeBus.show(extra.removedFromList, extra.undo) {
                    chosen.forEach { WatchlistStore.add(context, it) }
                }
            },
            onCancel = { confirmRemoveSelected = false }
        )
    }

    if (confirmRemoveFinished) {
        ConfirmDialog(
            title = extra.removeFinished,
            message = extra.removeFinishedConfirm,
            confirmLabel = extra.downloadsRemove,
            cancelLabel = s.cancel,
            onConfirm = {
                downloads.filter { it.state == Download.STATE_COMPLETED }
                    .forEach { OfflineStore.remove(context, it.url) }
                downloads = downloads.filterNot { it.state == Download.STATE_COMPLETED }
                confirmRemoveFinished = false
            },
            onCancel = { confirmRemoveFinished = false }
        )
    }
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
        animationSpec = tween(Motion.Standard),
        label = "segBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Ink else CloudMuted,
        animationSpec = tween(Motion.Standard),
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
private fun LibraryToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    sort: Int,
    onSortChange: (Int) -> Unit,
    extra: BitStringsExtra,
    selecting: Boolean,
    selectedCount: Int,
    allSelected: Boolean,
    onSelect: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onRemoveSelected: () -> Unit,
    onDone: () -> Unit,
    doneLabel: String
) {
    val focusManager = LocalFocusManager.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SmoothCornerShape(18.dp))
                .background(InkSurfaceVariant)
                .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchGlyph(size = 20.dp, color = CloudMuted)
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = extra.librarySearchHint,
                        color = CloudFaint,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(BitCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Pressable(
                    onClick = {
                        onQueryChange("")
                        focusManager.clearFocus()
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(InkSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "✕", color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selecting) {
                SortChip(extra.selectAll, allSelected) { onToggleSelectAll() }
                SortChip(extra.removeSelected(selectedCount), selectedCount > 0) {
                    if (selectedCount > 0) onRemoveSelected()
                }
                SortChip(doneLabel, false) { onDone() }
            } else {
                SortChip(extra.librarySortRecent, sort == 0) { onSortChange(0) }
                SortChip(extra.librarySortTitle, sort == 1) { onSortChange(1) }
                SortChip(extra.librarySortWatched, sort == 2) { onSortChange(2) }
                SortChip(extra.selectItems, false) { onSelect() }
            }
        }
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan else InkSurfaceVariant,
        animationSpec = tween(Motion.Standard),
        label = "sortBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Ink else CloudMuted,
        animationSpec = tween(Motion.Standard),
        label = "sortFg"
    )
    Pressable(onClick = onClick) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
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
private fun RemoveButton(
    onClick: () -> Unit,
    desc: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(50))
            .background(InkSurfaceVariant)
            .semantics { contentDescription = desc }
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
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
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
            .clip(SmoothCornerShape(18.dp))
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
        val actionIcon = when (row.state) {
            Download.STATE_DOWNLOADING, Download.STATE_QUEUED -> R.drawable.ic_player_pause
            Download.STATE_STOPPED -> R.drawable.ic_player_play
            Download.STATE_FAILED -> R.drawable.ic_player_replay
            else -> 0
        }
        val actionDesc = when (row.state) {
            Download.STATE_STOPPED -> extra.downloadResume
            Download.STATE_FAILED -> extra.downloadRetry
            else -> extra.downloadPause
        }
        if (actionIcon != 0) {
            RowIconButton(actionIcon, actionDesc) {
                when (row.state) {
                    Download.STATE_STOPPED -> onResume()
                    Download.STATE_FAILED -> onRetry()
                    else -> onPause()
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        RemoveButton(onRemove, extra.remove)
    }
}

/** A small circular icon action, matched to [RemoveButton] in the same row. */
@Composable
private fun RowIconButton(@DrawableRes icon: Int, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(50))
            .background(InkSurfaceVariant)
            .semantics { contentDescription = desc }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = CloudMuted,
            modifier = Modifier.size(16.dp)
        )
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
                .clip(SmoothCornerShape(18.dp))
                .background(InkSurface)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(2f / 3f)
                    .clip(SmoothCornerShape(14.dp))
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
            RemoveButton(onRemove, extra.remove)
        }
    }
}

@Composable
private fun ListCard(
    entry: WatchlistEntry,
    index: Int,
    extra: BitStringsExtra,
    selecting: Boolean,
    selected: Boolean,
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
        if (selecting && selected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(SmoothCornerShape(18.dp))
                    .background(BitCyan.copy(alpha = 0.18f))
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
        if (selecting) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) BitCyan else Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Text(
                        text = "✓",
                        color = Ink,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            RemoveButton(onRemove, extra.remove, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}

/** Short human size such as "12 MB"; used by the Downloads rows. */
private fun formatBytes(context: android.content.Context, bytes: Long): String =
    android.text.format.Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0L))
