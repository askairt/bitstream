package com.bitstream.app.engine

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.bitstream.app.security.TamperGuard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves playback links **incrementally** and shares one resolution session
 * per `provider + data` URL.
 *
 * Why: providers usually resolve a list of embed hosts sequentially, so waiting
 * for the whole list is what makes "finding a link" feel slow. Here every link
 * is pushed into a [SharedFlow] as soon as its extractor finishes, so the UI can
 * show / auto-play the first working link while the rest keep loading.
 *
 * The flow keeps a replay buffer, which also lets us **prefetch** a resolution
 * when a detail page is opened: by the time the user taps Watch, the first links
 * are already available and playback starts instantly.
 *
 * Note: providers may invoke the link/subtitle callbacks from **multiple threads**
 * at once (parallel extractors), so results are kept in concurrent maps and
 * deduped with `putIfAbsent` instead of a plain `ArrayList`.
 */
object PlaybackResolver {
    private const val TTL_MS = 10 * 60 * 1000L
    private const val RESOLVE_TIMEOUT_MS = 60_000L

    /** Upper bound on cached sessions, so browsing does not accumulate links. */
    private const val MAX_SESSIONS = 24

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessions = ConcurrentHashMap<String, Session>()

    class Session internal constructor(
        private val linksMap: ConcurrentHashMap<String, ExtractorLink>,
        private val subsMap: ConcurrentHashMap<String, SubtitleFile>,
        val flow: SharedFlow<PlaybackEvent>,
        internal val job: Job,
        internal val at: Long
    ) {
        /** Snapshot of the links resolved so far (unique per URL, order not guaranteed). */
        val links: List<ExtractorLink> get() = linksMap.values.toList()

        /** Snapshot of the subtitles resolved so far (unique per URL). */
        val subs: List<SubtitleFile> get() = subsMap.values.toList()
    }

    private fun key(apiName: String, data: String) = "$apiName\u0000$data"

    /** A session that reports no links and is already finished. */
    private fun emptySession(): Session {
        val flow = MutableSharedFlow<PlaybackEvent>(replay = 1, extraBufferCapacity = 1)
        flow.tryEmit(PlaybackEvent.Done)
        return Session(
            ConcurrentHashMap(),
            ConcurrentHashMap(),
            flow,
            Job().apply { complete() },
            System.currentTimeMillis()
        )
    }

    /** Opens (or reuses) a resolution session. Never blocks; collection is by the caller. */
    fun session(apiName: String, data: String): Session {
        // Silent degrade: a tampered install still opens and browses, but never
        // resolves a playable link.
        if (TamperGuard.compromised) return emptySession()

        val key = key(apiName, data)
        val now = System.currentTimeMillis()
        prune(now)

        sessions[key]?.let { existing ->
            val fresh = now - existing.at < TTL_MS
            val running = !existing.job.isCompleted
            // Reuse a live session, or a finished one that actually found links.
            // A finished empty attempt is retried instead of cached.
            if (fresh && (running || existing.links.isNotEmpty())) return existing
            sessions.remove(key)
        }

        val cached = LinkCache.get(apiName, data)
        // tryEmit never suspends, so a full buffer would silently drop events.
        // Dropping the oldest keeps the newest (including the terminal Done).
        val flow = MutableSharedFlow<PlaybackEvent>(
            replay = 128,
            extraBufferCapacity = 64,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
        val linksMap = ConcurrentHashMap<String, ExtractorLink>()
        val subsMap = ConcurrentHashMap<String, SubtitleFile>()

        if (cached != null) {
            cached.links.forEach {
                linksMap[it.url] = it
                flow.tryEmit(PlaybackEvent.Link(it))
            }
            cached.subs.forEach {
                subsMap[it.url] = it
                flow.tryEmit(PlaybackEvent.Subtitle(it))
            }
            flow.tryEmit(PlaybackEvent.Done)
            val session = Session(linksMap, subsMap, flow, Job().apply { complete() }, now)
            return sessions.putIfAbsent(key, session) ?: session
        }

        val job = scope.launch {
            try {
                val api = APIHolder.getApiFromNameNull(apiName)
                    ?: return@launch
                withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
                    api.loadLinks(
                        data,
                        false,
                        // Dedupe like CloudStream: one entry per unique subtitle/link.
                        // putIfAbsent is atomic, so parallel extractors can't corrupt it.
                        { subtitle ->
                            // Providers may call this from their own threads with
                            // odd data; never let that crash the resolver.
                            runCatching {
                                if (subsMap.putIfAbsent(subtitle.url, subtitle) == null) {
                                    flow.tryEmit(PlaybackEvent.Subtitle(subtitle))
                                }
                            }
                        },
                        { link ->
                            runCatching {
                                if (linksMap.putIfAbsent(link.url, link) == null) {
                                    flow.tryEmit(PlaybackEvent.Link(link))
                                }
                            }
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Ignored: an empty result surfaces as "no playable link" in the UI.
            } finally {
                if (linksMap.isNotEmpty()) {
                    LinkCache.put(apiName, data, linksMap.values.toList(), subsMap.values.toList())
                }
                flow.tryEmit(PlaybackEvent.Done)
            }
        }

        val session = Session(linksMap, subsMap, flow, job, now)
        val existing = sessions.putIfAbsent(key, session)
        if (existing != null) {
            // Two callers raced; keep the first session and drop this job so the
            // resolution is not run twice.
            job.cancel()
            return existing
        }
        return session
    }

    /** Starts resolving in the background without a collector (warm start). */
    fun prefetch(apiName: String, data: String) {
        if (data.isBlank()) return
        session(apiName, data)
    }

    /** Snapshot of the links resolved so far for a session (deduped by URL). */
    fun currentLinks(apiName: String, data: String): List<ExtractorLink> =
        session(apiName, data).links.distinctBy { it.url }

    /** Suspends until the first playable link is available (or resolution ends). */
    suspend fun firstLink(
        apiName: String,
        data: String,
        timeoutMs: Long = 30_000L
    ): ExtractorLink? = withTimeoutOrNull(timeoutMs) {
        var found: ExtractorLink? = null
        session(apiName, data).flow
            .takeWhile { found == null && it !is PlaybackEvent.Done }
            .collect { event ->
                if (event is PlaybackEvent.Link) found = event.link
            }
        found
    }

    /** Discards the cached session and starts resolving again from scratch. */
    fun reload(apiName: String, data: String): Session {
        sessions.remove(key(apiName, data))?.job?.cancel()
        LinkCache.invalidate(apiName, data)
        return session(apiName, data)
    }

    /**
     * Drops finished sessions past their TTL, and caps the map so browsing many
     * titles cannot keep every resolved link alive for the whole process.
     *
     * Each session holds a replay buffer and every [ExtractorLink] the provider
     * returned, so without this the map only ever grew.
     */
    private fun prune(now: Long) {
        sessions.entries.removeAll { (_, session) ->
            session.job.isCompleted && now - session.at >= TTL_MS
        }
        if (sessions.size <= MAX_SESSIONS) return
        // Still too many (for example many live sessions): drop the oldest finished
        // ones first. A live session is never cancelled here, because a collector
        // may still be playing from it; dropping it from the map is enough.
        sessions.entries
            .sortedWith(compareBy({ it.value.job.isCompleted.not() }, { it.value.at }))
            .take(sessions.size - MAX_SESSIONS)
            .forEach { (k, _) -> sessions.remove(k) }
    }

    fun clear() {
        sessions.clear()
        LinkCache.clear()
    }
}
