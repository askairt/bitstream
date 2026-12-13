package com.bitstream.app.engine

import android.content.Context
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class EngineState(
    val syncing: Boolean = false,
    val plugins: Int = 0,
    val providers: Int = 0,
    val message: String = "Not synced yet",
    val logs: List<String> = emptyList()
)

/**
 * Orchestrates the extension engine.
 *
 * Caching strategy:
 *  - Bundled/installed plugins are loaded from disk on every launch (fast, local),
 *    so providers are available immediately.
 *  - The network sync (repository update) runs at most once per [SYNC_INTERVAL_MS],
 *    or when the user explicitly taps "Resync".
 */
object Engine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state

    private var started = false

    private const val PREFS = "bitstream_engine"
    private const val KEY_LAST_SYNC = "last_sync_ms"
    private const val KEY_DEFAULTS_VERSION = "defaults_version"
    private const val DEFAULTS_VERSION = 3
    private const val SYNC_INTERVAL_MS = 24 * 60 * 60 * 1000L // 24 hours

    private data class Bundled(val internalName: String, val asset: String, val repoUrl: String)

    private val BUNDLED = listOf(
        Bundled(
            internalName = "MegaProvider",
            asset = "MegaProvider.cs3",
            repoUrl = RepositoryManager.PREBUILT_REPOSITORIES.first().url
        ),
        Bundled(
            internalName = "StreamPlay",
            asset = "StreamPlay.cs3",
            repoUrl = RepositoryManager.FALLBACK_REPOSITORIES.first().url
        )
    )

    /**
 * Auto-installed from the planted megarepo so the user only has to pick which
 * providers to use (toggle on/off). The rest are available in the catalog.
 */
    private val DEFAULT_PROVIDERS = listOf(
        "MegaProvider",
        // Multi / movies & series
        "StreamPlay",
        "SuperStream",
        "Cinefreak",
        "Goojara",
        "HDhub4u",
        "MoviesDrive",
        "VegaMovies",
        "MovieBoxProvider",
        "UHDmoviesProvider",
        "YTS",
        // Indonesia / Asian
        "IdlixProvider",
        "LayarKacaProvider",
        "Pencurimovie",
        "Pmsm",
        "KisskhProvider",
        // Anime
        "Anichi",
        "AnimePahe",
        "HiAnime",
        "Kickassanime"
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun start(context: Context) {
        RepositoryManager.init(context)
        if (started) return
        started = true
        scope.launch {
            // Delete the update APK that installed the running version (and stale
            // downloads), so app storage does not keep every update package.
            Updater.cleanupDownloaded(context.applicationContext)
            // A failed subtitle download used to be saved as a file anyway, and
            // the player then disabled that track on every playback.
            SubtitleFiles.sanitizeCache(context.applicationContext)
            sync(context.applicationContext, force = false)
        }
    }

    /** Force a repository update (also clears the cached home feed). */
    fun resync(context: Context) {
        HomeFeedCache.clear(context)
        scope.launch { sync(context.applicationContext, force = true) }
    }

    /**
     * Force a repository update and suspend until it finishes. Used by buttons
     * that show a spinner, so the UI can report the real result instead of
     * racing the fire-and-forget [resync].
     */
    suspend fun resyncAndWait(context: Context) {
        HomeFeedCache.clear(context)
        sync(context.applicationContext, force = true)
    }

    /** Append a line to the in-app engine log (also used by the player). */
    fun note(text: String) = log(text)

    private fun log(text: String) {
        _state.value = _state.value.copy(logs = (_state.value.logs + text).takeLast(40))
        AppLog.i("Engine", text)
    }

    private val syncMutex = Mutex()
    private suspend fun sync(context: Context, force: Boolean) = syncMutex.withLock {
        _state.value = EngineState(syncing = true, message = "Loading plugins…")
        try {
            // Fast, local path: bundled + installed plugins.
            installBundled(context)
            PluginManager.loadAllInstalled(context)
            // Extensions subscribe to this hook once their load() ran, but the
            // host never fired it, so their post-load setup was skipped.
            runCatching {
                withContext(Dispatchers.Main) {
                    com.lagradost.cloudstream3.MainActivity.afterPluginsLoadedEvent(true)
                }
            }
            val localProviders = APIHolder.apis.size
            log("Local load: ${PluginManager.plugins.size} plugins, $localProviders providers")
            _state.value = _state.value.copy(
                syncing = false,
                plugins = PluginManager.plugins.size,
                providers = localProviders,
                message = if (localProviders > 0) "$localProviders providers active" else "No providers"
            )

            // Network path is throttled.
            val last = prefs(context).getLong(KEY_LAST_SYNC, 0L)
            val storedDefaults = prefs(context).getInt(KEY_DEFAULTS_VERSION, 0)
            val due = force ||
                storedDefaults != DEFAULTS_VERSION ||
                System.currentTimeMillis() - last > SYNC_INTERVAL_MS
            if (!due) {
                log("Network sync skipped (cached)")
                return
            }

            _state.value = _state.value.copy(syncing = true, message = "Updating sources…")
            installDefaults(context)
            PluginManager.loadAllInstalled(context)
            prefs(context).edit()
                .putLong(KEY_LAST_SYNC, System.currentTimeMillis())
                .putInt(KEY_DEFAULTS_VERSION, DEFAULTS_VERSION)
                .apply()

            val providers = APIHolder.apis.size
            log("Providers registered: $providers")
            _state.value = _state.value.copy(
                syncing = false,
                plugins = PluginManager.plugins.size,
                providers = providers,
                message = if (providers > 0) "$providers providers active" else "No providers"
            )
        } catch (t: Throwable) {
            log("ERROR: ${t.message}")
            _state.value = _state.value.copy(
                syncing = false,
                plugins = PluginManager.plugins.size,
                providers = APIHolder.apis.size,
                message = "Failed: ${t.message}"
            )
        }
    }

    private suspend fun installBundled(context: Context) = withContext(Dispatchers.IO) {
        val removed = PluginRemovalPrefs.removed(context)
        BUNDLED.forEach { bundled ->
            if (bundled.internalName in removed) {
                log("Bundled ${bundled.internalName}: skipped (uninstalled)")
                return@forEach
            }
            try {
                val target = PluginManager.getPluginPath(context, bundled.internalName, bundled.repoUrl)
                if (!target.exists()) {
                    target.parentFile?.mkdirs()
                    context.assets.open("plugins/${bundled.asset}").use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                val ok = PluginManager.loadPlugin(context, target, bundled.internalName, null)
                if (ok) {
                    log("Bundled ${bundled.internalName}: loaded")
                } else {
                    log("Bundled ${bundled.internalName}: FAILED")
                    PluginManager.lastError?.let { err ->
                        log(err.lineSequence().take(16).joinToString("\n"))
                    }
                }
            } catch (t: Throwable) {
                log("Bundled ${bundled.internalName} error: ${t.message}")
            }
        }
    }

    /** Fetches every configured repo once, then installs the default provider set. */
private suspend fun installDefaults(context: Context) {
        val repos = (RepositoryManager.getRepositories().toList() + RepositoryManager.FALLBACK_REPOSITORIES)
            .distinctBy { it.url }

        val allPlugins = repos.flatMap { repo ->
            runCatching { RepositoryManager.getRepoPlugins(repo) }.getOrDefault(emptyList())
        }.distinctBy { it.second.internalName.lowercase() }

        val byName = allPlugins.groupBy { it.second.internalName.lowercase() }

        DEFAULT_PROVIDERS.forEach { name ->
            if (PluginRemovalPrefs.isRemoved(context, name)) {
                log("Install $name: skipped (uninstalled)")
                return@forEach
            }
            val entry = byName[name.lowercase()]?.firstOrNull { it.second.url.isNotBlank() }
            if (entry == null) {
                log("Install $name: not found")
                return@forEach
            }
            val ok = PluginManager.install(context, entry.second, entry.first)
            log("Install $name: ${if (ok) "ok" else "failed"}")
            delay(250)
        }
    }
}