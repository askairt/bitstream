package com.bitstream.app.ui.screens.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.LoadResponse
import com.bitstream.app.R
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.data.AppInfo
import com.bitstream.app.data.PlayRequest
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.data.WatchEntry
import com.bitstream.app.data.WatchStore
import com.bitstream.app.data.WatchlistEntry
import com.bitstream.app.data.WatchlistStore
import com.bitstream.app.engine.Engine
import com.bitstream.app.engine.HomeFeedCache
import com.bitstream.app.engine.HomeSection
import com.bitstream.app.engine.ALL_PROVIDERS
import com.bitstream.app.engine.LiveResult
import com.bitstream.app.engine.ProviderPrefs
import com.bitstream.app.engine.homeProviders
import com.bitstream.app.engine.loadHomeFeed
import com.bitstream.app.engine.loadLive
import com.bitstream.app.ui.components.BitstreamMark
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.GhostButton
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.remainingLabel
import com.bitstream.app.ui.components.timeAgo
import com.bitstream.app.ui.components.RemotePosterCard
import com.bitstream.app.ui.components.SearchGlyph
import com.bitstream.app.ui.components.SectionHeader
import com.bitstream.app.ui.components.ShimmerHomeFeed
import com.bitstream.app.ui.components.TelegramPrompt
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.BitViolet
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private sealed interface FeedState {
    data object Loading : FeedState
    data object Empty : FeedState
    data class Ready(val sections: List<HomeSection>) : FeedState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLive: (String, String) -> Unit,
    onOpenSearch: () -> Unit,
    onResumePlay: (PlayRequest) -> Unit,
    onOpenCategory: (apiName: String, requestIndex: Int, sourceName: String, title: String) -> Unit,
    onSeeAllContinue: () -> Unit,
    onSeeAllList: () -> Unit
) {
    val engineState by Engine.state.collectAsState()
    val context = LocalContext.current
    var reload by remember { mutableStateOf(0) }
    // Drives the pull-to-refresh spinner. Set when a pull starts, cleared once
    // the feed has been rebuilt.
    var refreshing by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf(InterfacePrefs.homeProvider(context)) }

    val revision = WatchStore.revision
    val continueEntries = remember(revision) { WatchStore.continueWatching(context) }
    val interfaceRevision = InterfacePrefs.revision
    val showContinue = remember(interfaceRevision) { InterfacePrefs.showContinueWatching(context) }

    val providerVersion = ProviderPrefs.version
    val providers = remember(providerVersion, engineState.providers) { homeProviders() }
    // Drop a remembered provider that is no longer installed or enabled, but stay
    // put while the list is still empty during startup.
    LaunchedEffect(providers) {
        val selected = selectedProvider
        if (providers.isNotEmpty() && selected != null && selected !in providers) {
            selectedProvider = null
            InterfacePrefs.setHomeProvider(context, null)
        }
    }
    val feed by produceState<FeedState>(
        FeedState.Loading,
        engineState.providers,
        // Without this key, a sync that ends with zero providers left the state
        // at Loading forever and the retry button never appeared.
        engineState.syncing,
        reload,
        providerVersion,
        selectedProvider
    ) {
        if (engineState.providers <= 0) {
            value = if (engineState.syncing) FeedState.Loading else FeedState.Empty
            refreshing = false
            return@produceState
        }
        // Paint this provider's cache right away, and never keep the previous
        // provider's feed on screen after a switch. The read parses the whole feed
        // blob, so it goes off the main thread.
        val key = selectedProvider ?: ALL_PROVIDERS
        val cached = withContext(Dispatchers.IO) {
            HomeFeedCache.get(context, key)?.first
        }.orEmpty()
        value = if (cached.isEmpty()) FeedState.Loading else FeedState.Ready(cached)
        val sections = runCatching {
            // Refresh when the cache is older than the TTL or the user asked to
            // reload. The featured carousel is shuffled on every entry regardless,
            // so Home still looks different each visit without hammering every
            // provider on each tab switch.
            loadHomeFeed(context, provider = selectedProvider, force = reload > 0)
        }.getOrDefault(emptyList())
        value = if (sections.isEmpty()) FeedState.Empty else FeedState.Ready(sections)
        refreshing = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val readySections = (feed as? FeedState.Ready)?.sections
        TopBar(
            onOpenSearch = onOpenSearch,
            onRandom = {
                val pool = readySections?.flatMap { it.items }.orEmpty()
                pool.randomOrNull()?.let { onOpenLive(it.apiName, it.url) }
            },
            randomEnabled = !readySections.isNullOrEmpty()
        )

        if (providers.size > 1) {
            ProviderChips(
                providers = providers,
                selected = selectedProvider,
                onSelect = {
                    selectedProvider = it
                    InterfacePrefs.setHomeProvider(context, it)
                }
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
            when (val state = feed) {
                FeedState.Loading -> ShimmerHomeFeed()
                FeedState.Empty -> if (continueEntries.isEmpty() || !showContinue) {
                    EmptyFeed(onRetry = { reload++ })
                } else {
                    FeedContent(
                        emptyList(),
                        continueEntries,
                        onOpenLive,
                        onResumePlay,
                        onOpenCategory,
                        onSeeAllContinue,
                        onSeeAllList
                    )
                }
                is FeedState.Ready -> FeedContent(
                    state.sections,
                    continueEntries,
                    onOpenLive,
                    onResumePlay,
                    onOpenCategory,
                    onSeeAllContinue,
                    onSeeAllList
                )
            }
        }
    }
}

@Composable
private fun ProviderChips(
    providers: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ProviderChip(label = s.all, selected = selected == null) { onSelect(null) }
        providers.forEach { name ->
            ProviderChip(label = name, selected = selected == name) { onSelect(name) }
        }
    }
}

@Composable
private fun ProviderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) BitCyan else InkSurfaceVariant)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                color = if (selected) Ink else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TopBar(
    onOpenSearch: () -> Unit,
    onRandom: () -> Unit,
    randomEnabled: Boolean
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BitstreamMark(size = 34.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            text = s.appName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.weight(1f))
        if (randomEnabled) {
            // CloudStream's random button: open one item from the current feed.
            Pressable(
                onClick = onRandom,
                modifier = Modifier.semantics { contentDescription = s.extra.randomPick }
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(InkSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shuffle),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        Pressable(
            onClick = onOpenSearch,
            modifier = Modifier.semantics { contentDescription = s.searchTitle }
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(50))
                    .background(InkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                SearchGlyph(size = 20.dp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun FeedContent(
    sections: List<HomeSection>,
    continueEntries: List<WatchEntry>,
    onOpenLive: (String, String) -> Unit,
    onResumePlay: (PlayRequest) -> Unit,
    onOpenCategory: (apiName: String, requestIndex: Int, sourceName: String, title: String) -> Unit,
    onSeeAllContinue: () -> Unit,
    onSeeAllList: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val interfaceRevision = InterfacePrefs.revision
    val showContinue = remember(interfaceRevision) { InterfacePrefs.showContinueWatching(context) }
    val showMyList = remember(interfaceRevision) { InterfacePrefs.showMyList(context) }
    // One-time invitation to the Telegram community. Dismissing it is persisted.
    var showTelegram by remember { mutableStateOf(!SettingsPrefs.telegramPromptSeen(context)) }

    fun openCommunity(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        SettingsPrefs.setTelegramPromptSeen(context, true)
        showTelegram = false
    }
    val listRevision = WatchlistStore.revision
    val savedEntries = remember(listRevision) { WatchlistStore.all(context).take(20) }
    val featured = remember(sections) {
        sections.flatMap { it.items }
            .distinctBy { it.apiName + "|" + it.url }
            // Shuffle so the carousel is not always the same handful of posters,
            // and keep a larger pool to page through (CloudStream shuffles too).
            .shuffled()
            .take(12)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        if (featured.isNotEmpty()) {
            item { HomeHero(featured, onOpenLive) }
        }

        if (showTelegram) {
            item {
                TelegramPrompt(
                    onChannel = { openCommunity(AppInfo.TELEGRAM_CHANNEL_URL) },
                    onSupport = { openCommunity(AppInfo.TELEGRAM_SUPPORT_URL) },
                    onDismiss = {
                        SettingsPrefs.setTelegramPromptSeen(context, true)
                        showTelegram = false
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }

        if (showContinue && continueEntries.isNotEmpty()) {
            item {
                SectionHeader(
                    title = s.homeContinue,
                    action = s.seeAll,
                    onAction = onSeeAllContinue,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp)
                        .fillMaxWidth()
                )
            }
            item {
                LazyRow(
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(continueEntries) { i, entry ->
                        val extra = s.extra
                        val episode = if (entry.season != null && entry.episode != null) {
                            extra.episodeLabel(entry.season, entry.episode)
                        } else {
                            null
                        }
                        val left = remainingLabel(extra, entry.remainingMs)
                        val hasDuration = entry.durationMs > 0
                        Pressable(onClick = {
                            val api = entry.apiName
                            val detail = entry.detailUrl
                            // Legacy/partial entries can't list sources: reopen the
                            // detail page so links and subtitles resolve fresh.
                            if (entry.resolveData.isNullOrBlank() &&
                                !api.isNullOrBlank() && !detail.isNullOrBlank()
                            ) {
                                onOpenLive(api, detail)
                            } else {
                                onResumePlay(entry.toPlayRequest())
                            }
                        }) {
                            RemotePosterCard(
                                title = entry.title,
                                subtitle = "",
                                posterUrl = entry.posterUrl,
                                index = i,
                                width = 146.dp,
                                // A stream without a duration used to draw an empty
                                // 0% track, which reads as a broken bar.
                                progress = entry.progress.takeIf { hasDuration },
                                footer = {
                                    Text(
                                        text = listOfNotNull(episode, left)
                                            .joinToString(" · ")
                                            .ifBlank { entry.apiName.orEmpty() },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CloudMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    if (hasDuration) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${(entry.progress * 100).roundToInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BitCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "  ·  ${timeAgo(extra, entry.updatedAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CloudMuted
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = timeAgo(extra, entry.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CloudMuted
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showMyList && savedEntries.isNotEmpty()) {
            item {
                SectionHeader(
                    title = s.libraryList,
                    action = s.seeAll,
                    onAction = onSeeAllList,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp)
                        .fillMaxWidth()
                )
            }
            item {
                LazyRow(
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(savedEntries) { index, entry ->
                        Pressable(onClick = {
                            entry.apiName?.let { onOpenLive(it, entry.url) }
                        }) {
                            RemotePosterCard(
                                title = entry.title,
                                subtitle = entry.apiName.orEmpty(),
                                posterUrl = entry.posterUrl,
                                index = index,
                                width = 132.dp
                            )
                        }
                    }
                }
            }
        }

        sections.forEach { section ->
            item {
                val canExpand = section.requestIndex >= 0 && section.provider.isNotBlank()
                SectionHeader(
                    title = section.name,
                    action = if (canExpand) s.seeAll else null,
                    onAction = if (canExpand) {
                        {
                            onOpenCategory(
                                section.provider,
                                section.requestIndex,
                                section.sourceName,
                                section.name
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp)
                        .fillMaxWidth()
                )
            }
            item {
                LazyRow(
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(section.items) { i, item ->
                        Pressable(onClick = { onOpenLive(item.apiName, item.url) }) {
                            RemotePosterCard(
                                title = item.name,
                                subtitle = item.apiName,
                                posterUrl = item.posterUrl,
                                index = i,
                                width = if (section.horizontal) 200.dp else 132.dp,
                                rating = item.rating
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Auto-advancing featured carousel: the "hero" at the top of Home. */
@Composable
private fun HomeHero(items: List<LiveResult>, onOpenLive: (String, String) -> Unit) {
    val s = LocalStrings.current
    val count = items.size
    // A very large virtual page count makes the carousel loop forever: swiping
    // past the last item wraps to the first and the auto-rotate keeps going. The
    // real item is looked up with a modulo, and the start sits near the middle so
    // there is room to swipe both ways.
    val initialPage = remember(count) {
        if (count > 1) Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2) % count else 0
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { Int.MAX_VALUE })
    val context = LocalContext.current
    val heroRevision = InterfacePrefs.revision
    val autoRotate = remember(heroRevision) { InterfacePrefs.heroAutoRotate(context) }

    // The banner looks best with the detail art: search results only carry a
    // poster, which a wide banner would crop badly. Loading the detail (like
    // CloudStream's banner) also brings the logo and the tags.
    var details by remember(items) { mutableStateOf<Map<String, LoadResponse>>(emptyMap()) }
    // Load the visible slide and its neighbours, then more as the user swipes,
    // instead of firing a detail request for every slide up front.
    LaunchedEffect(items, pagerState.currentPage) {
        val n = items.size
        if (n == 0) return@LaunchedEffect
        val wanted = listOf(
            pagerState.currentPage - 1,
            pagerState.currentPage,
            pagerState.currentPage + 1
        ).map { Math.floorMod(it, n) }.distinct()
        coroutineScope {
            wanted.map { i ->
                async {
                    val item = items[i]
                    // Key by provider too: two providers can expose the same URL,
                    // and a URL-only key showed one banner's art on the other.
                    val key = "${item.apiName}|${item.url}"
                    if (details.containsKey(key)) return@async
                    val res = runCatching { loadLive(item.apiName, item.url) }.getOrNull()
                    if (res != null) details = details + (key to res)
                }
            }.awaitAll()
        }
    }

    val current = items[Math.floorMod(pagerState.currentPage, count)]
    var saved by remember(current.url) {
        mutableStateOf(WatchlistStore.contains(context, current.url))
    }

    LaunchedEffect(count, autoRotate) {
        if (autoRotate && count > 1) {
            while (true) {
                delay(6_500)
                if (pagerState.isScrollInProgress) continue
                try {
                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                } catch (c: CancellationException) {
                    // A user drag cancels the animation. Only stop rotating when
                    // this coroutine itself was cancelled, not on a drag.
                    currentCoroutineContext().ensureActive()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp)
        ) { page ->
            // Depth: the focused card is full size and opaque, the neighbours
            // shrink and fade, so the row reads as layered. The pager reads live
            // inside graphicsLayer (draw phase), not in the page body, so swiping
            // does not recompose the slide and its two images every frame.
            val item = items[Math.floorMod(page, count)]
            HeroSlide(
                item = item,
                details = details["${item.apiName}|${item.url}"],
                modifier = Modifier.graphicsLayer {
                    val distance = (
                        (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        ).absoluteValue.coerceIn(0f, 1f)
                    val depth = 1f - distance
                    val scale = lerp(0.86f, 1f, depth)
                    scaleX = scale
                    scaleY = scale
                    alpha = lerp(0.5f, 1f, depth)
                }
            )
        }

        // Actions for the visible banner, fixed like CloudStream's holder so they
        // do not move while the banner swipes.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Pressable(
                onClick = {
                    saved = WatchlistStore.toggle(
                        context,
                        WatchlistEntry(
                            key = current.url,
                            title = current.name,
                            url = current.url,
                            posterUrl = current.posterUrl,
                            apiName = current.apiName,
                            type = current.type,
                            addedAt = System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x33FFFFFF))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
                        ),
                        contentDescription = s.addToList,
                        tint = if (saved) BitCyan else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Pressable(
                onClick = { onOpenLive(current.apiName, current.url) },
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_player_play),
                        contentDescription = null,
                        tint = Ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = s.watch,
                        color = Ink,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSlide(
    item: LiveResult,
    details: LoadResponse?,
    modifier: Modifier = Modifier
) {
    val banner = details?.backgroundPosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUrl
    val logo = details?.logoUrl?.takeIf { it.isNotBlank() }
    val tags = details?.tags?.filter { it.isNotBlank() }?.take(3).orEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(SmoothCornerShape(26.dp))
            .background(Ink)
    ) {
        if (!banner.isNullOrBlank()) {
            AsyncImage(
                model = banner,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // CloudStream-style shadows: a short one at the top for the chips and a
        // taller one at the bottom for the logo, title and tags.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassChip(item.apiName)
            item.type?.takeIf { it.isNotBlank() }?.let { GlassChip(it) }
        }

        // Centered block: the provider's logo when there is one (the title image
        // CloudStream shows), otherwise the title text, plus the tags.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 86.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (logo != null) {
                AsyncImage(
                    model = logo,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .heightIn(max = 64.dp)
                        .widthIn(max = 240.dp)
                )
            } else {
                Text(
                    text = item.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tags.joinToString(" • "),
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun GlassChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x3DFFFFFF))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptyFeed(onRetry: () -> Unit) {
    val s = LocalStrings.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = s.emptyHome, color = CloudMuted, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(14.dp))
            GhostButton(text = s.syncNow) { onRetry() }
        }
    }
}
