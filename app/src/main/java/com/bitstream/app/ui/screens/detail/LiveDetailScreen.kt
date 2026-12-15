package com.bitstream.app.ui.screens.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.bitstream.app.R
import com.bitstream.app.data.EpisodeProgressStore
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.data.EpisodeRef
import com.bitstream.app.data.PlayRequest
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.data.WatchStore
import com.bitstream.app.data.WatchlistEntry
import com.bitstream.app.data.WatchlistStore
import com.bitstream.app.data.encodeEpisodes
import com.bitstream.app.engine.PlaybackEvent
import com.bitstream.app.engine.PlaybackResolver
import com.bitstream.app.engine.Performance
import com.bitstream.app.engine.PosterPalette
import com.bitstream.app.engine.TmdbMeta
import com.bitstream.app.engine.encodeHeaders
import com.bitstream.app.engine.encodeSubtitles
import com.bitstream.app.engine.declaredQualityLabel
import com.bitstream.app.engine.linkHeight
import com.bitstream.app.engine.loadLive
import com.bitstream.app.engine.rating10
import com.bitstream.app.engine.watchKey
import com.bitstream.app.ui.components.Chip
import com.bitstream.app.ui.components.GhostButton
import com.bitstream.app.ui.components.GlassButton
import com.bitstream.app.ui.components.PickerBadge
import com.bitstream.app.ui.components.PickerOverlayLazy
import com.bitstream.app.ui.components.PickerRow
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.Haptic
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.components.rememberHaptics
import com.bitstream.app.ui.components.RemotePosterCard
import com.bitstream.app.ui.components.SectionHeader
import com.bitstream.app.ui.components.ShimmerDetail
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.Motion
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.BitViolet
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Actor
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorLink
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDetailScreen(
    apiName: String,
    url: String,
    onBack: () -> Unit,
    onOpenDetail: (String, String) -> Unit,
    onPlay: (PlayRequest) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var reload by remember { mutableStateOf(0) }
    val state by produceState<DetailState>(DetailState.Loading, apiName, url, reload) {
        value = DetailState.Loading
        val loaded = loadLive(apiName, url)
        value = if (loaded == null) DetailState.Error else DetailState.Ready(loaded)
    }

    if (state is DetailState.Loading) {
        Box(Modifier.fillMaxSize().background(Ink)) { ShimmerDetail() }
        return
    }
    if (state is DetailState.Error) {
        DetailError(onBack = onBack, onRetry = { reload++ })
        return
    }
    val response = (state as DetailState.Ready).data
    val interfaceRevision = InterfacePrefs.revision
    val showCast = remember(interfaceRevision) { InterfacePrefs.showCast(context) }
    val showSimilar = remember(interfaceRevision) { InterfacePrefs.showSimilar(context) }
    val haptics = rememberHaptics()

    var status by remember { mutableStateOf("") }
    var resolving by remember { mutableStateOf(false) }
    var sheetLinks by remember { mutableStateOf<List<ExtractorLink>>(emptyList()) }
    var sheetSubs by remember { mutableStateOf<List<SubtitleFile>>(emptyList()) }
    var sheetTitle by remember { mutableStateOf("") }
    var sheetData by remember { mutableStateOf("") }
    var showSheet by remember { mutableStateOf(false) }
    var inList by remember(response.url) {
        mutableStateOf(WatchlistStore.contains(context, response.url))
    }
    var resolveJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    val episodes: List<Episode> = when (response) {
        is TvSeriesLoadResponse -> response.episodes
        is AnimeLoadResponse -> response.episodes.values.flatten()
        else -> emptyList()
    }
    val movieData = (response as? MovieLoadResponse)?.dataUrl

    // Global "continue watching": the detail page is history-aware, so a title
    // you already started resumes here instead of only from Home.
    val watchKeyValue = watchKey(apiName, response.name)
    val watchRevision = WatchStore.revision
    val savedWatch = remember(watchRevision, watchKeyValue) {
        WatchStore.get(context, watchKeyValue)
    }
    val episodeProgressRevision = EpisodeProgressStore.revision
    val episodeProgressByData = remember(episodeProgressRevision, watchKeyValue) {
        EpisodeProgressStore.forSeries(context, watchKeyValue)
    }
    val resumeEntry = savedWatch?.takeIf { it.positionMs >= 10_000 && !it.isFinished }
    val resumeEpisode = resumeEntry?.let { entry ->
        if (episodes.isEmpty()) null
        else episodes.getOrNull(entry.episodeIndex)
            ?: episodes.firstOrNull { e ->
                entry.episode != null && e.season == entry.season && e.episode == entry.episode
            }
    }
    // Enrich with TMDB (episode stills + cast) when the provider omits them,
    // like CloudStream does with its bundled meta provider.
    var enrichment by remember(response.url) { mutableStateOf(TmdbMeta.Enrichment()) }
    LaunchedEffect(response.url) {
        val needActors = response.actors.isNullOrEmpty()
        val needStills = episodes.any { it.posterUrl.isNullOrBlank() }
        if (!needActors && !needStills) return@LaunchedEffect
        enrichment = TmdbMeta.enrich(
            title = response.name,
            year = response.year,
            isTv = episodes.isNotEmpty(),
            seasons = episodes.mapNotNull { it.season }.distinct().sorted()
        )
    }

    // Group episodes per season (sorted) so multi-season shows stay organised.
    val seasonGroups = remember(episodes) {
        episodes.groupBy { it.season ?: 1 }
            .toSortedMap()
            .map { (season, list) -> season to list.sortedBy { it.episode ?: Int.MAX_VALUE } }
    }
    var selectedSeason by remember(response.url) {
        mutableIntStateOf(resumeEpisode?.season ?: seasonGroups.firstOrNull()?.first ?: 1)
    }
    val currentEpisodes = seasonGroups.firstOrNull { it.first == selectedSeason }?.second
        ?: seasonGroups.firstOrNull()?.second
        ?: emptyList()
    // Stripping every episode's HTML runs a regex, and the whole list is composed
    // eagerly, so do it once per season rather than on each recomposition.
    val episodeDescriptions = remember(currentEpisodes) {
        currentEpisodes.map { ep ->
            ep.description?.let { stripHtml(it) }?.takeIf { it.isNotBlank() }
        }
    }

    fun playLink(link: ExtractorLink, title: String, subs: List<SubtitleFile>, data: String) {
        val epIndex = episodes.indexOfFirst { it.data == data }
        val current = episodes.getOrNull(epIndex)
        val epList = episodes.map { e ->
            EpisodeRef(e.name ?: "Episode ${e.episode ?: 0}", e.data, e.season, e.episode)
        }
        onPlay(
            PlayRequest(
                title = title,
                url = link.url,
                referer = link.referer,
                headers = encodeHeaders(link.getAllHeaders()),
                subtitles = encodeSubtitles(subs),
                key = watchKey(apiName, title),
                posterUrl = response.posterUrl,
                apiName = apiName,
                source = link.source,
                type = when {
                    link.isM3u8 -> "M3U8"
                    link.isDash -> "DASH"
                    else -> "VIDEO"
                },
                resolveData = data,
                detailUrl = response.url,
                episodes = encodeEpisodes(epList),
                episodeIndex = if (epIndex >= 0) epIndex else 0,
                season = current?.season,
                episode = current?.episode,
                year = response.year
            )
        )
    }

    fun resolve(data: String, title: String) {
        resolveJob?.cancel()
        resolving = true
        status = s.findingLink
        showSheet = false
        sheetLinks = emptyList()
        sheetSubs = emptyList()
        sheetTitle = title
        sheetData = data

        val autoPlay = SettingsPrefs.autoPlay(context)
        val collected = mutableListOf<ExtractorLink>()
        val collectedSubs = mutableListOf<SubtitleFile>()
        var started = false
        var flowDone = false

        resolveJob = scope.launch {
            PlaybackResolver.session(apiName, data).flow
                .takeWhile { it !is PlaybackEvent.Done }
                .collect { event ->
                    when (event) {
                        is PlaybackEvent.Link -> {
                            if (collected.none { it.url == event.link.url }) {
                                collected.add(event.link)
                                sheetLinks = collected.toList()
                                if (!started) {
                                    // First working link: surface it immediately.
                                    started = true
                                    resolving = false
                                    status = ""
                                    if (autoPlay) {
                                        val link = event.link
                                        // Wait briefly for subtitles, but start as soon
                                        // as resolution finishes so playback stays fast.
                                        launch {
                                            withTimeoutOrNull(1_200) {
                                                while (collectedSubs.isEmpty() && !flowDone) {
                                                    delay(100)
                                                }
                                            }
                                            playLink(link, title, collectedSubs.toList(), data)
                                        }
                                    } else {
                                        showSheet = true
                                    }
                                }
                            }
                        }
                        is PlaybackEvent.Subtitle -> {
                            if (collectedSubs.none { it.url == event.file.url }) {
                                collectedSubs.add(event.file)
                                sheetSubs = collectedSubs.toList()
                            }
                        }
                        PlaybackEvent.Done -> Unit
                    }
                }
            flowDone = true
            resolving = false
            status = if (collected.isEmpty()) s.noPlayableLink else ""
        }
    }

    // Warm-start resolution as soon as the detail page opens, so tapping Watch
    // (or an episode) has the first links ready.
    LaunchedEffect(apiName, url) {
        val data = movieData ?: episodes.firstOrNull()?.data ?: response.url
        if (!data.isNullOrBlank()) PlaybackResolver.prefetch(apiName, data)
    }

    // Take the hero accent from the artwork when possible, so the page picks up the
    // poster's own hue instead of a fixed colour per provider. The hue is folded
    // towards the dark ink, and the fallback is a dark grey, so the hero stays
    // dark enough for white text on every poster and on slow devices where the
    // palette download is skipped.
    val posterAccent by produceState<Int?>(
        initialValue = null,
        response.posterUrl,
        response.backgroundPosterUrl
    ) {
        value = if (Performance.isLowEndDevice(context)) {
            null
        } else {
            PosterPalette.accent(response.backgroundPosterUrl ?: response.posterUrl)
        }
    }
    val accent = posterAccent?.let { lerp(Ink, Color(it), 0.35f) }
        ?: listOf(Color(0xFF1E2129), Color(0xFF23262F), Color(0xFF2A2E3A))[apiName.hashCode().mod(3)]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF171B2C), accent.copy(alpha = 0.85f)),
                        start = Offset.Zero,
                        end = Offset.Infinite
                    )
                )
        ) {
            val image = response.backgroundPosterUrl ?: response.posterUrl
            if (!image.isNullOrBlank()) {
                AsyncImage(
                    model = image,
                    contentDescription = response.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x66000000), Color.Transparent, Ink)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .systemBarsPadding()
                    .padding(start = 16.dp, top = 8.dp)
                    .size(40.dp)
                    .glassSurface(RoundedCornerShape(50), tint = Color(0x66000000))
                    .clickable { onBack() }
                    .semantics { contentDescription = s.back },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "‹", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = response.name,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip(apiName)
                response.year?.let { Chip(it.toString()) }
                response.type?.name?.let { Chip(it) }
                response.score?.let { Chip("★ ${it.toInt(100)}") }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = "▶  " + if (resumeEntry != null) s.extra.resumeBtn else s.btnWatch,
                    modifier = Modifier.weight(1f)
                ) {
                    val entry = resumeEntry
                    if (entry != null) {
                        // Resume straight from the saved position, like Home's
                        // continue-watching, instead of asking for a source again.
                        onPlay(entry.toPlayRequest())
                    } else {
                        val data = movieData
                            ?: episodes.firstOrNull()?.data
                            ?: response.url
                        resolve(data, response.name)
                    }
                }
                CircleIconButton(
                    icon = if (inList) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                    tint = if (inList) BitCyan else MaterialTheme.colorScheme.onSurface,
                    contentDescription = if (inList) s.extra.removeFromList else s.addToList
                ) {
                    inList = WatchlistStore.toggle(
                        context,
                        WatchlistEntry(
                            key = response.url,
                            title = response.name,
                            url = response.url,
                            posterUrl = response.posterUrl,
                            apiName = apiName,
                            type = response.type?.name,
                            addedAt = System.currentTimeMillis()
                        )
                    )
                }
                CircleIconButton(
                    icon = R.drawable.ic_share,
                    contentDescription = s.btnShare
                ) {
                    val link = "bitstream://detail?api=${android.net.Uri.encode(apiName)}" +
                        "&url=${android.net.Uri.encode(response.url)}"
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, "${response.name}\n$link")
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, s.btnShare))
                }
            }
            if (resumeEntry != null) {
                Spacer(Modifier.height(10.dp))
                val remainingMin = ((resumeEntry.remainingMs + 59_999L) / 60_000L).toInt()
                val resumeSeason = resumeEpisode?.season
                val resumeNumber = resumeEpisode?.episode
                val hint = if (resumeSeason != null && resumeNumber != null) {
                    "${s.extra.episodeLabel(resumeSeason, resumeNumber)} · " +
                        s.resumeLeft(remainingMin)
                } else {
                    s.resumeLeft(remainingMin)
                }
                Text(
                    text = hint,
                    color = CloudMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (resolving || status.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (resolving) {
                        CircularProgressIndicator(
                            color = BitCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (resolving) s.findingLink else status,
                        color = BitCyan,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            response.plot?.takeIf { it.isNotBlank() }?.let { plot ->
                Spacer(Modifier.height(20.dp))
                SectionHeader(title = s.synopsis)
                Spacer(Modifier.height(8.dp))
                Text(text = plot, style = MaterialTheme.typography.bodyLarge, color = CloudMuted)
            }

            // Cast first, so series (with long episode lists) show it up top.
            val actors = response.actors?.takeIf { it.isNotEmpty() } ?: enrichment.actors
            if (showCast && actors.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                SectionHeader(title = s.cast)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    actors.forEach { data ->
                        CastItem(actor = data.actor, role = data.roleString)
                    }
                }
            }

            if (episodes.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                SectionHeader(title = s.episodes, action = s.totalEpisodes(episodes.size))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.extra.episodeLongPressHint,
                    color = CloudMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                if (seasonGroups.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        seasonGroups.forEach { (season, list) ->
                            SeasonChip(
                                label = "${s.season(season)} · ${list.size}",
                                selected = season == selectedSeason
                            ) { selectedSeason = season }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                currentEpisodes.forEachIndexed { i, episode ->
                    val savedProgress = episodeProgressByData[episode.data]
                    val isResumeEpisode = resumeEpisode != null && episode.data == resumeEpisode.data
                    val watched = savedProgress?.isFinished == true
                    val progress = if (watched) {
                        null
                    } else {
                        savedProgress?.fraction
                            ?: if (isResumeEpisode) resumeEntry?.progress else null
                    }
                    EpisodeRow(
                        number = episode.episode ?: (i + 1),
                        name = episode.name ?: "Episode ${i + 1}",
                        duration = formatRuntime(episode.runTime),
                        posterUrl = episode.posterUrl?.takeIf { it.isNotBlank() }
                            ?: enrichment.stills[(episode.season ?: 1) to (episode.episode ?: 0)],
                        description = episodeDescriptions.getOrNull(i),
                        progress = progress,
                        watched = watched,
                        onClick = { resolve(episode.data, response.name) },
                        onLongClick = {
                            // CloudStream lets you flip an episode's watched state;
                            // long-press is the least intrusive way to expose it here.
                            val key = EpisodeProgressStore.key(watchKeyValue, episode.data)
                            if (watched) {
                                haptics.play(Haptic.ToggleOff)
                                EpisodeProgressStore.clearEpisode(context, key)
                                NoticeBus.show(s.extra.markedUnwatched)
                            } else {
                                haptics.play(Haptic.ToggleOn)
                                EpisodeProgressStore.markWatched(context, key)
                                NoticeBus.show(s.extra.markedWatched)
                            }
                        }
                    )
                }
            }
            val similarItems = remember(response) {
                response.recommendations.orEmpty()
                    .filter { it.url.isNotBlank() && it.name.isNotBlank() }
                    .distinctBy { it.apiName + "|" + it.url }
                    .take(20)
            }
            if (showSimilar && similarItems.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                SectionHeader(title = s.similar)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    similarItems.forEachIndexed { i, item ->
                        Pressable(onClick = { onOpenDetail(item.apiName, item.url) }) {
                            RemotePosterCard(
                                title = item.name,
                                subtitle = item.apiName,
                                posterUrl = item.posterUrl,
                                index = i,
                                width = 132.dp,
                                rating = item.rating10()
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showSheet) {
        // Ranked once per list: linkHeight runs a regex, and sortedByDescending
        // would call it on every comparison otherwise.
        val rankedLinks = remember(sheetLinks) {
            sheetLinks
                .map { it to linkHeight(it) }
                .sortedByDescending { it.second }
                .map { it.first }
        }
        PickerOverlayLazy(
            title = s.source,
            subtitle = sheetTitle.takeIf { it.isNotBlank() },
            onClose = { showSheet = false }
        ) {
            if (sheetLinks.isEmpty() && resolving) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = BitCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            s.findingLink,
                            color = CloudMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            // Best resolution first, same order and labels as the player's source
            // picker. Probing each manifest here made opening this sheet noticeably
            // heavier than the in-player one.
            items(rankedLinks, key = { it.url }) { link ->
                PickerRow(
                    title = link.name.ifBlank { link.source.ifBlank { "Source" } },
                    subtitle = link.source.takeIf { it.isNotBlank() },
                    leading = { PickerBadge(declaredQualityLabel(link), accent = false) },
                    showChevron = true
                ) {
                    showSheet = false
                    playLink(link, sheetTitle, sheetSubs, sheetData)
                }
                Spacer(Modifier.height(8.dp))
            }
            if (sheetLinks.isEmpty() && !resolving) {
                item {
                    Text(
                        s.noPlayableLink,
                        color = CloudMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

private sealed interface DetailState {
    data object Loading : DetailState
    data object Error : DetailState
    data class Ready(val data: LoadResponse) : DetailState
}

@Composable
private fun DetailError(onBack: () -> Unit, onRetry: () -> Unit) {
    val s = LocalStrings.current
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = s.errorLoading, color = CloudMuted, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(text = s.back) { onBack() }
                GhostButton(text = s.syncNow) { onRetry() }
            }
        }
    }
}

/** Episode descriptions are often HTML; show a readable single-line version. */
private val EpisodeHtmlTag = Regex("<[^>]+>")
private val EpisodeWhitespace = Regex("\\s+")

private fun stripHtml(text: String): String =
    text.replace(EpisodeHtmlTag, " ")
        .replace(EpisodeWhitespace, " ")
        .trim()

/** Episode runtime: providers give minutes (CloudStream multiplies by 60). */
private fun formatRuntime(minutes: Int?): String {
    if (minutes == null || minutes <= 0) return ""
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${minutes}m"
    }
}

@Composable
private fun SeasonChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan else InkSurfaceVariant,
        animationSpec = tween(Motion.Standard),
        label = "seasonBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Ink else CloudMuted,
        animationSpec = tween(Motion.Standard),
        label = "seasonFg"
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
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EpisodeRow(
    number: Int,
    name: String,
    duration: String,
    posterUrl: String?,
    description: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val watching = progress != null
    Pressable(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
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
                    .width(120.dp)
                    .height(68.dp)
                    .clip(SmoothCornerShape(12.dp))
                    .background(InkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val thumb = posterUrl?.takeIf { it.isNotBlank() }
                if (thumb != null) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(SmoothCornerShape(6.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "$number",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Text(
                        text = "$number",
                        color = BitCyan,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                FitTitle(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2
                )
                if (!description.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (watching) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(SmoothCornerShape(2.dp))
                            .background(Color(0x33FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress!!.coerceIn(0f, 1f))
                                .height(3.dp)
                                .background(BitCyan)
                        )
                    }
                }
                if (duration.isNotBlank()) {
                    if (watching) Spacer(Modifier.height(6.dp))
                    Text(text = duration, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)
                }
            }
            if (watched) {
                Text(
                    text = "✓",
                    color = BitCyan,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(text = "▶", color = if (watching) BitCyan else CloudMuted)
            }
        }
    }
}

@Composable
private fun CastItem(actor: Actor, role: String?) {
    Column(
        modifier = Modifier.width(86.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(50))
                .background(InkSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val image = actor.image?.takeIf { it.isNotBlank() }
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = actor.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = actor.name.trim().firstOrNull()?.uppercase() ?: "?",
                    color = BitCyan,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = actor.name,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (!role.isNullOrBlank()) {
            Text(
                text = role,
                color = CloudMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CircleIconButton(
    icon: Int,
    tint: Color = Color.White,
    contentDescription: String? = null,
    onClick: () -> Unit
) {
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .size(52.dp)
            .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}