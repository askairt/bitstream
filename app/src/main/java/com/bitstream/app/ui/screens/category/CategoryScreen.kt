package com.bitstream.app.ui.screens.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitstream.app.engine.LiveResult
import com.bitstream.app.engine.loadSectionPage
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.RemotePosterCard
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.rememberPosterMinWidth
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * "See all" grid for a home section. Loads the next pages of the provider's main
 * page as the user scrolls (CloudStream-style pagination).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    apiName: String,
    requestIndex: Int,
    sourceName: String,
    title: String,
    onBack: () -> Unit,
    onOpenLive: (String, String) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<LiveResult>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) }
    var hasNext by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    // Pull-to-refresh restarts pagination from page one.
    var reload by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    // Bumped on every reset so a cancelled in-flight page cannot clear the flag
    // that the new load owns, or overwrite the fresh list.
    var generation by remember { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState()

    suspend fun loadPage(gen: Int) {
        try {
            val nextPage = page + 1
            val (more, hasMore) = loadSectionPage(apiName, requestIndex, sourceName, nextPage)
            if (gen != generation) return
            if (more.isNotEmpty()) {
                items = (items + more).distinctBy { it.apiName + "|" + it.url }
                page = nextPage
            }
            hasNext = hasMore && more.isNotEmpty()
        } finally {
            // A superseded load must not clear the new load's loading flag.
            if (gen == generation) loading = false
        }
    }

    suspend fun loadNext() {
        if (loading || !hasNext) return
        loading = true
        loadPage(generation)
    }

    LaunchedEffect(apiName, requestIndex, sourceName, reload) {
        generation++
        val gen = generation
        items = emptyList()
        page = 0
        hasNext = true
        loading = true
        loadPage(gen)
        refreshing = false
    }

    // Load the next page when the last row comes into view.
    LaunchedEffect(gridState, items.size, hasNext) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { last ->
                if (last >= 0 && hasNext && last >= items.size - 5) loadNext()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Pressable(onClick = onBack) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(InkSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "‹",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            FitTitle(
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                minFontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = apiName,
                color = CloudMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                reload++
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = rememberPosterMinWidth()),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, item -> item.apiName + "|" + item.url }
                ) { index, item ->
                    Pressable(onClick = { onOpenLive(item.apiName, item.url) }) {
                        RemotePosterCard(
                            title = item.name,
                            subtitle = item.apiName,
                            posterUrl = item.posterUrl,
                            index = index,
                            fillWidth = true,
                            rating = item.rating
                        )
                    }
                }
                if (loading) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = BitCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else if (!hasNext && items.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = s.noPlayableLink,
                                color = CloudMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
