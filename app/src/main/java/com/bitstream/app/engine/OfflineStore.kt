package com.bitstream.app.engine

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.lagradost.cloudstream3.app
import java.io.File
import java.util.concurrent.Executors

/**
 * Offline playback store built on media3's download machinery.
 *
 * One [SimpleCache] is shared by the downloader and the player, so content saved
 * through [enqueue] is served from disk the next time the same URL is played,
 * with no network round trip. Downloads survive app restarts (WorkManager style
 * resume through media3's [DownloadManager]).
 */
object OfflineStore {
    const val DOWNLOAD_NOTIFICATION_ID = 0x1E9E

    /**
     * Application stop reason for a download paused from the Downloads tab.
     * media3 only defines [Download.STOP_REASON_NONE]; the rest are the app's.
     */
    private const val STOP_REASON_PAUSED = 1

    @Volatile private var cacheInstance: SimpleCache? = null
    @Volatile private var managerInstance: DownloadManager? = null
    @Volatile private var cacheDataSourceFactory: CacheDataSource.Factory? = null
    @Volatile private var databaseInstance: StandaloneDatabaseProvider? = null

    private val lock = Any()

    private val retryExecutor by lazy { Executors.newSingleThreadExecutor() }

    /** Cache directory lives in app storage so it is not pruned by "clear cache". */
    fun cacheDir(context: Context): File =
        File(context.filesDir, "offline").apply { mkdirs() }

    /**
     * One database helper for both the cache and the download index. Two helpers
     * on the same exoplayer database can race on schema setup when a download and
     * a playback start together.
     */
    private fun database(context: Context): StandaloneDatabaseProvider {
        databaseInstance?.let { return it }
        synchronized(lock) {
            databaseInstance?.let { return it }
            return StandaloneDatabaseProvider(context).also { databaseInstance = it }
        }
    }

    fun cache(context: Context): SimpleCache {
        cacheInstance?.let { return it }
        synchronized(lock) {
            cacheInstance?.let { return it }
            val instance = SimpleCache(
                cacheDir(context),
                NoOpCacheEvictor(),
                database(context)
            )
            cacheInstance = instance
            return instance
        }
    }

    /**
     * Data source factory that reads and writes through [cache]. The player uses
     * this so a URL that was downloaded plays from disk; the downloader uses it
     * too, which is how saved files land in the same store.
     */
    fun cacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        cacheDataSourceFactory?.let { return it }
        synchronized(lock) {
            cacheDataSourceFactory?.let { return it }
            val upstream = OkHttpDataSource.Factory(app.baseClient)
                .setUserAgent("Bitstream v1.0")
            val factory = CacheDataSource.Factory()
                .setCache(cache(context))
                .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context, upstream))
            cacheDataSourceFactory = factory
            return factory
        }
    }

    /**
     * A read-through cache factory for the player: cached bytes come from disk,
     * everything else goes to the network and is not written back. The downloader
     * is the only writer, so plain streaming never fills the offline store.
     */
    fun readThroughFactory(
        context: Context,
        upstream: androidx.media3.datasource.DataSource.Factory
    ): CacheDataSource.Factory =
        CacheDataSource.Factory()
            .setCache(cache(context))
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(upstream)

    /**
     * The download manager. Created lazily so the app can start without touching
     * the offline store; media3 persists its index in the same database.
     */
    fun manager(context: Context): DownloadManager {
        managerInstance?.let { return it }
        synchronized(lock) {
            managerInstance?.let { return it }
            val instance = DownloadManager(
                context,
                database(context),
                cache(context),
                cacheDataSourceFactory(context),
                Executors.newSingleThreadExecutor()
            )
            managerInstance = instance
            return instance
        }
    }

    /** Cache key used for a media URL (also the download request id). */
    fun cacheKey(url: String): String = url

    /** True when media3 reports the URL as fully downloaded. */
    fun isDownloaded(context: Context, url: String): Boolean {
        return runCatching {
            val download = manager(context).getDownloadIndex().getDownload(cacheKey(url))
            download != null && download.state == Download.STATE_COMPLETED
        }.getOrDefault(false)
    }

    /**
     * Registers a listener that reports (state, percent) whenever the download
     * for [url] changes. The returned listener must be passed to [unobserve]
     * when the caller no longer wants updates.
     */
    fun observe(
        context: Context,
        url: String,
        onChange: (state: Int, percent: Int) -> Unit
    ): DownloadManager.Listener {
        val manager = manager(context)
        val listener = object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                exception: Exception?
            ) {
                if (download.request.id == cacheKey(url)) {
                    onChange(download.state, download.percentDownloaded.toInt().coerceIn(0, 100))
                }
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                if (download.request.id == cacheKey(url)) {
                    onChange(Download.STATE_STOPPED, 0)
                }
            }
        }
        manager.addListener(listener)
        return listener
    }

    fun unobserve(context: Context, listener: DownloadManager.Listener) {
        runCatching { manager(context).removeListener(listener) }
    }

    /** Enqueues (or resumes) a download for the URL. [title] rides in the request
     *  payload so the Downloads tab can show what the row is about. */
    fun enqueue(context: Context, url: String, mimeType: String?, title: String? = null) {
        val request = DownloadRequest.Builder(cacheKey(url), Uri.parse(url))
            .apply {
                mimeType?.takeIf { it.isNotBlank() }?.let { setMimeType(it) }
                title?.takeIf { it.isNotBlank() }?.let { setData(it.toByteArray(Charsets.UTF_8)) }
            }
            .build()
        // DownloadService handles the add itself (its onStartCommand calls
        // addDownload), so registering here as well replaced the entry a second
        // time and could reset a download that had already started. If the
        // foreground service cannot start, register the request directly so it is
        // not lost; the service picks it up on the next run.
        runCatching {
            DownloadService.sendAddDownload(
                context, OfflineDownloadService::class.java, request, true
            )
        }.onFailure {
            runCatching { manager(context).addDownload(request) }
        }
    }

    fun remove(context: Context, url: String) {
        // The service removes through the manager; calling the manager here too
        // logged "Failed to remove nonexistent download" on the second pass. Only
        // fall back to the direct call when the service cannot be started.
        val started = runCatching {
            DownloadService.sendRemoveDownload(
                context, OfflineDownloadService::class.java, cacheKey(url), false
            )
        }.isSuccess
        if (!started) runCatching { manager(context).removeDownload(cacheKey(url)) }
    }

    /** Pauses an in-flight download (DOWNLOADING / QUEUED). */
    fun pause(context: Context, url: String) {
        runCatching { manager(context).setStopReason(cacheKey(url), STOP_REASON_PAUSED) }
    }

    /** Resumes a download paused by [pause]. */
    fun resume(context: Context, url: String) {
        runCatching { manager(context).setStopReason(cacheKey(url), Download.STOP_REASON_NONE) }
    }

    /**
     * Restarts a failed transfer, whose partial data is unusable, by re-adding
     * its original request. The database work runs on a private thread so the
     * caller stays off the main thread.
     */
    fun retry(context: Context, url: String) {
        runCatching {
            retryExecutor.execute {
                runCatching {
                    val mgr = manager(context)
                    val request = mgr.downloadIndex.getDownload(cacheKey(url))?.request
                        ?: return@runCatching
                    runCatching { mgr.removeDownload(cacheKey(url)) }
                    mgr.addDownload(request)
                }
            }
        }
    }

    /** A finished or in-flight download row for the Downloads tab. */
    data class DownloadRow(
        val url: String,
        val title: String,
        val state: Int,
        val percent: Int,
        val bytesDownloaded: Long,
        val totalBytes: Long
    )

    /** Live list of every download, most recent first. */
    fun listDownloads(context: Context): List<DownloadRow> = runCatching {
        val index = manager(context).getDownloadIndex()
        val out = mutableListOf<DownloadRow>()
        index.getDownloads().use { cursor ->
            while (cursor.moveToNext()) {
                val d = cursor.download
                val title = d.request.data?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() }
                    ?: d.request.uri.lastPathSegment ?: d.request.id
                out.add(
                    DownloadRow(
                        url = d.request.id,
                        title = title,
                        state = d.state,
                        percent = (d.percentDownloaded.coerceIn(0f, 100f)).toInt(),
                        bytesDownloaded = d.bytesDownloaded.coerceAtLeast(0L),
                        totalBytes = d.contentLength.coerceAtLeast(0L)
                    )
                )
            }
        }
        out.sortedByDescending { it.percent == 100 }
    }.getOrDefault(emptyList())

    /** media3 MIME type for a provider link type ("M3U8" / "DASH" / other). */
    fun mimeForType(type: String?): String? = when (type) {
        "M3U8" -> MimeTypes.APPLICATION_M3U8
        "DASH" -> MimeTypes.APPLICATION_MPD
        else -> null
    }
}
