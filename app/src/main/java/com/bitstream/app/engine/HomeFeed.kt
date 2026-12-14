package com.bitstream.app.engine

import android.content.Context
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Cache key for the merged "all providers" feed. */
const val ALL_PROVIDERS = "__all__"

private const val MAX_MERGE_PROVIDERS = 6
private const val MAX_SECTIONS_PER_PROVIDER = 9
private const val MAX_TOTAL_SECTIONS = 30

data class HomeSection(
    val name: String,
    val items: List<LiveResult>,
    val horizontal: Boolean = false,
    /** Provider the section came from (provider picker + load more). */
    val provider: String = "",
    /** Section name before any provider prefix, used to match pages. */
    val sourceName: String = name,
    /** Index into the provider's `mainPage` requests, for loading more pages. */
    val requestIndex: Int = -1,
    /** Last loaded page. */
    val page: Int = 1,
    /** Whether the provider reports more pages. */
    val hasNext: Boolean = false
)

/** Disk cache for the home feed so the app opens instantly. */
object HomeFeedCache {
    private const val PREFS = "bitstream_cache"
    private const val KEY_FEEDS = "home_feeds"
    const val TTL_MS = 30 * 60 * 1000L // 30 minutes

    private val writeLock = Any()

    // Memoized peek so returning to Home does not re-parse the whole feed blob.
    @Volatile private var peekRaw: String? = null
    @Volatile private var peekSections: List<HomeSection>? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun readFeeds(ctx: Context): JSONObject? =
        prefs(ctx).getString(KEY_FEEDS, null)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun parseSections(arr: JSONArray?): List<HomeSection> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = (0 until itemsArr.length()).mapNotNull { j ->
                val io = itemsArr.optJSONObject(j) ?: return@mapNotNull null
                LiveResult(
                    name = io.optString("name"),
                    url = io.optString("url"),
                    apiName = io.optString("apiName"),
                    posterUrl = io.optString("posterUrl").ifBlank { null },
                    type = io.optString("type").ifBlank { null },
                    rating = io.optDouble("rating", -1.0).takeIf { it >= 0.1 }
                )
            }
            if (items.isEmpty()) null else HomeSection(
                name = o.optString("name"),
                items = items,
                horizontal = o.optBoolean("horizontal", false),
                provider = o.optString("provider"),
                sourceName = o.optString("sourceName").ifBlank { o.optString("name") },
                requestIndex = o.optInt("requestIndex", -1),
                page = o.optInt("page", 1),
                hasNext = o.optBoolean("hasNext", false)
            )
        }
    }

    private fun sectionToJson(sec: HomeSection): JSONObject {
        val items = JSONArray()
        sec.items.forEach { item ->
            items.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("url", item.url)
                    put("apiName", item.apiName)
                    put("posterUrl", item.posterUrl ?: "")
                    put("type", item.type ?: "")
                    if (item.rating != null) put("rating", item.rating)
                }
            )
        }
        return JSONObject().apply {
            put("name", sec.name)
            put("horizontal", sec.horizontal)
            put("provider", sec.provider)
            put("sourceName", sec.sourceName)
            put("requestIndex", sec.requestIndex)
            put("page", sec.page)
            put("hasNext", sec.hasNext)
            put("items", items)
        }
    }

    /** Any cached feed, for an instant first paint before the network responds. */
    fun peek(ctx: Context): List<HomeSection>? = synchronized(writeLock) {
        val raw = prefs(ctx).getString(KEY_FEEDS, null) ?: return@synchronized null
        if (raw == peekRaw) return@synchronized peekSections
        val feeds = runCatching { JSONObject(raw) }.getOrNull() ?: return@synchronized null
        val obj = feeds.optJSONObject(ALL_PROVIDERS) ?: return@synchronized null
        val sections = parseSections(obj.optJSONArray("sections")).ifEmpty { null }
        peekRaw = raw
        peekSections = sections
        sections
    }

    fun get(ctx: Context, key: String): Pair<List<HomeSection>, Long>? = synchronized(writeLock) {
        val feeds = readFeeds(ctx) ?: return@synchronized null
        val obj = feeds.optJSONObject(key) ?: return@synchronized null
        val sections = parseSections(obj.optJSONArray("sections"))
        if (sections.isEmpty()) return@synchronized null
        sections to obj.optLong("at", 0L)
    }

    fun put(ctx: Context, key: String, sections: List<HomeSection>) {
        runCatching {
            // Every feed lives in one JSON blob, so two providers caching at the
            // same time used to overwrite each other's read-modify-write.
            synchronized(writeLock) {
                val feeds = readFeeds(ctx) ?: JSONObject()
                val arr = JSONArray()
                sections.forEach { arr.put(sectionToJson(it)) }
                feeds.put(
                    key,
                    JSONObject().apply {
                        put("at", System.currentTimeMillis())
                        put("sections", arr)
                    }
                )
                prefs(ctx).edit().putString(KEY_FEEDS, feeds.toString()).apply()
            }
        }
    }

    fun clear(ctx: Context) {
        synchronized(writeLock) {
            prefs(ctx).edit().remove(KEY_FEEDS).apply()
            peekRaw = null
            peekSections = null
        }
    }
}

/** Enabled providers that expose a home page, alphabetically. */
fun homeProviders(): List<String> =
    APIHolder.apis.toList()
        .filter { it.mainPage.isNotEmpty() && ProviderPrefs.isEnabled(it.name) }
        .map { it.name }
        .distinct()
        .sorted()

private fun homeApis(): List<MainAPI> =
    APIHolder.apis.toList()
        .filter { it.mainPage.isNotEmpty() && ProviderPrefs.isEnabled(it.name) }
        .distinctBy { it.name }

private fun toLive(r: SearchResponse): LiveResult? {
    if (r.name.isBlank() || r.url.isBlank()) return null
    return LiveResult(
        name = r.name,
        url = r.url,
        apiName = r.apiName,
        posterUrl = r.posterUrl,
        type = r.type?.name,
        rating = r.rating10()
    )
}

/**
 * Loads the home feed for a provider, or the merged feed of several providers
 * when [provider] is null. Uses a disk cache so opening the app is instant.
 */
suspend fun loadHomeFeed(
    context: Context,
    provider: String? = null,
    force: Boolean = false
): List<HomeSection> = withContext(Dispatchers.IO) {
    val key = provider ?: ALL_PROVIDERS
    val now = System.currentTimeMillis()
    val cached = HomeFeedCache.get(context, key)
    if (!force && cached != null && now - cached.second < HomeFeedCache.TTL_MS) {
        return@withContext cached.first
    }
    val fresh = catchingCancellation { fetchHomeFeed(provider) }.getOrDefault(emptyList())
    if (fresh.isNotEmpty()) HomeFeedCache.put(context, key, fresh)
    fresh.ifEmpty { cached?.first ?: emptyList() }
}

private suspend fun fetchHomeFeed(provider: String?): List<HomeSection> = coroutineScope {
    val apis = homeApis()
    // Pick a different subset of providers on each refresh instead of always the
    // same alphabetically first four, so the home page changes between opens.
    val targets = if (provider == null) apis.shuffled().take(MAX_MERGE_PROVIDERS)
    else apis.filter { it.name == provider }
    if (targets.isEmpty()) return@coroutineScope emptyList()

    val results = targets.map { api ->
        async {
            api.name to runCatching { loadProviderSections(api) }.getOrDefault(emptyList())
        }
    }.awaitAll().filter { it.second.isNotEmpty() }

    when {
        results.isEmpty() -> emptyList()
        provider != null -> results.first().second
        results.size == 1 -> results.first().second
        else -> {
            // Interleave the providers round-robin (row 1 from each provider, then
            // row 2, ...) so the top of Home is not dominated by a single source.
            val prefixed = results.map { (name, sections) ->
                sections.map { it.copy(name = "$name · ${it.name}") }
            }
            interleaveSections(prefixed).take(MAX_TOTAL_SECTIONS)
        }
    }
}

/** Round-robins the per-provider section lists into one mixed list. */
private fun interleaveSections(perProvider: List<List<HomeSection>>): List<HomeSection> {
    if (perProvider.isEmpty()) return emptyList()
    val out = mutableListOf<HomeSection>()
    var index = 0
    while (true) {
        var added = false
        perProvider.forEach { sections ->
            sections.getOrNull(index)?.let { out.add(it); added = true }
        }
        if (!added) break
        index++
    }
    return out
}

private suspend fun loadProviderSections(api: MainAPI): List<HomeSection> = coroutineScope {
    val requests = api.mainPage
    val responses = requests.mapIndexed { index, mp ->
        async {
            index to withTimeoutOrNull(15_000) {
                runCatching {
                    api.getMainPage(1, MainPageRequest(mp.name, mp.data, mp.horizontalImages))
                }.getOrNull()
            }
        }
    }.awaitAll()

    responses.flatMap { (index, response) ->
        val hasNext = response?.hasNext == true
        response?.items?.mapNotNull { pageList ->
            val items = pageList.list.mapNotNull { toLive(it) }
            if (items.isEmpty()) null else HomeSection(
                name = pageList.name,
                items = items,
                horizontal = pageList.isHorizontalImages,
                provider = api.name,
                sourceName = pageList.name,
                requestIndex = index,
                page = 1,
                hasNext = hasNext
            )
        } ?: emptyList()
    }.take(MAX_SECTIONS_PER_PROVIDER)
}

/** Loads [page] of a section (page 2, 3, ...). Returns the items and hasNext. */
suspend fun loadSectionPage(
    provider: String,
    requestIndex: Int,
    sourceName: String,
    page: Int
): Pair<List<LiveResult>, Boolean> = withContext(Dispatchers.IO) {
    val api = APIHolder.getApiFromNameNull(provider) ?: return@withContext emptyList<LiveResult>() to false
    val request = api.mainPage.getOrNull(requestIndex)
        ?: return@withContext emptyList<LiveResult>() to false
    val response = runCatching {
        withTimeoutOrNull(20_000) {
            api.getMainPage(page, MainPageRequest(request.name, request.data, request.horizontalImages))
        }
    }.getOrNull() ?: return@withContext emptyList<LiveResult>() to false

    // Match the section that was paged. Falling back to the first section used to
    // append a completely different row ("Action" load-more pulling "Trending").
    // A single-section response is still accepted: some providers ignore the name.
    val list = response.items.firstOrNull { it.name == sourceName }
        ?: response.items.singleOrNull()
    val items = list?.list?.mapNotNull { toLive(it) } ?: emptyList()
    items to response.hasNext
}
