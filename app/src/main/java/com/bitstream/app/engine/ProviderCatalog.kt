package com.bitstream.app.engine

import android.content.Context
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.plugins.SitePlugin
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class AvailableProvider(
    val name: String,
    val internalName: String,
    val language: String?,
    val tvTypes: List<String>,
    val repoName: String,
    val repoUrl: String,
    val pluginUrl: String,
    val installed: Boolean,
    /** Version advertised by the repository. */
    val version: Int = 0,
    /** Version of the installed copy, or null when it is not installed. */
    val installedVersion: Int? = null
) {
    /** True when the repository has a newer build than the one on disk. */
    val updateAvailable: Boolean
        get() = installed && installedVersion != null && version > installedVersion
}

/** Fetches the full provider catalog from every configured repository. */
suspend fun loadProviderCatalog(context: Context): List<AvailableProvider> =
    withContext(Dispatchers.IO) {
        val repos = (RepositoryManager.getRepositories().toList() + RepositoryManager.FALLBACK_REPOSITORIES)
            .distinctBy { it.url }

        val result = mutableListOf<AvailableProvider>()
        repos.forEach { repo ->
            runCatching { RepositoryManager.getRepoPlugins(repo) }
                .getOrDefault(emptyList())
                .forEach { (repository, plugin) ->
                    if (plugin.internalName.isBlank() || plugin.url.isBlank()) return@forEach
                    val installed = PluginManager.getPluginPath(context, plugin.internalName, repository.url).exists()
                    result.add(
                        AvailableProvider(
                            name = plugin.name.ifBlank { plugin.internalName },
                            internalName = plugin.internalName,
                            language = plugin.language,
                            tvTypes = plugin.tvTypes ?: emptyList(),
                            repoName = repository.name,
                            repoUrl = repository.url,
                            pluginUrl = plugin.url,
                            installed = installed,
                            version = plugin.version,
                            installedVersion = PluginManager.installedVersion(
                                context,
                                plugin.internalName,
                                repository.url
                            )
                        )
                    )
                }
        }
        val network = result.distinctBy { it.internalName }.sortedBy { it.name.lowercase() }
        if (network.isNotEmpty()) network else loadSnapshot(context)
    }

/** Offline fallback catalog bundled in the APK, so "Available" is never empty. */
private fun loadSnapshot(context: Context): List<AvailableProvider> {
    val repo = RepositoryManager.FALLBACK_REPOSITORIES.first()
    val text = runCatching {
        context.assets.open("catalog/phisher.json").bufferedReader().use { it.readText() }
    }.getOrNull() ?: return emptyList()

    return runCatching {
        val arr = JSONArray(text)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val internalName = o.optString("internalName")
            val pluginUrl = o.optString("url")
            if (internalName.isBlank() || pluginUrl.isBlank()) return@mapNotNull null
            val tvTypes = o.optJSONArray("tvTypes")?.let { a ->
                (0 until a.length()).map { a.optString(it) }
            } ?: emptyList()
            AvailableProvider(
                name = o.optString("name").ifBlank { internalName },
                internalName = internalName,
                language = o.optString("language").ifBlank { null },
                tvTypes = tvTypes,
                repoName = repo.name,
                repoUrl = repo.url,
                pluginUrl = pluginUrl,
                installed = PluginManager.getPluginPath(context, internalName, repo.url).exists(),
                version = o.optInt("version", 0),
                installedVersion = PluginManager.installedVersion(context, internalName, repo.url)
            )
        }.distinctBy { it.internalName }.sortedBy { it.name.lowercase() }
    }.getOrDefault(emptyList())
}

suspend fun installProvider(context: Context, available: AvailableProvider): Boolean =
    withContext(Dispatchers.IO) {
        val plugin = SitePlugin(
            url = available.pluginUrl,
            internalName = available.internalName,
            name = available.name,
            language = available.language
        )
        val ok = PluginManager.install(
            context,
            plugin,
            RepositoryData(name = available.repoName, url = available.repoUrl),
            // Updating re-downloads the file on top of the installed copy.
            force = available.installed
        )
        // Installing from Available is an explicit choice, so stop treating the
        // plugin as removed and let the default set keep and update it again.
        if (ok) PluginRemovalPrefs.setRemoved(context, available.internalName, false)
        ok
    }