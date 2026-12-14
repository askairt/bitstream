package com.bitstream.app.ui.screens.providers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitstream.app.data.SourcesPrefs
import com.bitstream.app.engine.AvailableProvider
import com.bitstream.app.engine.Engine
import com.bitstream.app.engine.HomeFeedCache
import com.bitstream.app.engine.PluginRemovalPrefs
import com.bitstream.app.engine.ProviderPrefs
import com.bitstream.app.engine.installProvider
import com.bitstream.app.engine.loadProviderCatalog
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.ConfirmDialog
import com.bitstream.app.ui.components.GlassDialog
import com.bitstream.app.ui.components.GlassDialogActions
import com.bitstream.app.ui.components.GlassDialogButton
import com.bitstream.app.ui.components.GlassDialogField
import com.bitstream.app.ui.components.GlassDialogTitle
import com.bitstream.app.ui.components.GlassSearchField
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.ShimmerProviderRows
import com.bitstream.app.ui.components.foldForSearch
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val TAB_PROVIDERS = 0
private const val TAB_EXTENSIONS = 1

private const val PROVIDER_SORT_NAME_ASC = 0
private const val PROVIDER_SORT_NAME_DESC = 1
private const val PROVIDER_SORT_ENABLED_FIRST = 2
private const val PROVIDER_SORT_DISABLED_FIRST = 3
private const val PROVIDER_SORT_EXTENSION = 4

private const val PROVIDER_FILTER_ALL = 0
private const val PROVIDER_FILTER_ENABLED = 1
private const val PROVIDER_FILTER_DISABLED = 2

private const val EXTENSION_SORT_NAME_ASC = 0
private const val EXTENSION_SORT_NAME_DESC = 1
private const val EXTENSION_SORT_UPDATES_FIRST = 2
private const val EXTENSION_SORT_INSTALLED_FIRST = 3
private const val EXTENSION_SORT_REPO = 4

private const val EXTENSION_FILTER_ALL = 0
private const val EXTENSION_FILTER_NOT_INSTALLED = 1
private const val EXTENSION_FILTER_UPDATES = 2

private data class InstalledPlugin(
    val path: String,
    val internalName: String,
    val version: Int
)

private sealed interface ProviderItem {
    data class Header(val label: String, val count: Int) : ProviderItem
    data class Row(val api: MainAPI) : ProviderItem
}

private enum class BulkTone { Primary, Secondary, Destructive }

@Composable
fun ProvidersScreen(onBack: () -> Unit, showBack: Boolean = true) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val providerVersion = ProviderPrefs.version
    val listState = rememberLazyListState()

    var tab by remember { mutableIntStateOf(TAB_PROVIDERS) }
    var query by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    var catalog by remember { mutableStateOf<List<AvailableProvider>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf<String?>(null) }
    var updatingAll by remember { mutableStateOf(false) }
    var showAddRepo by remember { mutableStateOf(false) }
    var showRepos by remember { mutableStateOf(false) }
    var reloading by remember { mutableStateOf(false) }
    var pendingUninstall by remember { mutableStateOf<List<String>>(emptyList()) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSort by remember { mutableStateOf(false) }

    var providerSort by remember { mutableIntStateOf(SourcesPrefs.providerSort(context)) }
    var providerFilter by remember { mutableIntStateOf(SourcesPrefs.providerFilter(context)) }
    var extensionSort by remember { mutableIntStateOf(SourcesPrefs.extensionSort(context)) }
    var extensionFilter by remember { mutableIntStateOf(SourcesPrefs.extensionFilter(context)) }

    fun clearSelection() {
        selecting = false
        selected = emptySet()
    }

    LaunchedEffect(tab, version) {
        if (tab == TAB_EXTENSIONS) {
            loading = true
            catalog = runCatching { loadProviderCatalog(context) }.getOrDefault(emptyList())
            loading = false
        }
    }

    // Each tab is its own list; start it at the top instead of keeping the
    // previous tab's scroll offset.
    LaunchedEffect(tab) {
        listState.scrollToItem(0)
    }

    val disabledSet = remember(providerVersion) { ProviderPrefs.disabled(context) }
    val apis = remember(providerVersion, version) {
        APIHolder.apis.toList().distinctBy { it.name }.sortedBy { it.name.lowercase() }
    }
    val enabledSet = remember(apis, disabledSet) {
        apis.map { it.name }.filter { it !in disabledSet }.toSet()
    }
    val pluginNames = remember(version) {
        PluginManager.getPluginsOnline()
            .map { it.filePath to it.internalName }
            .toMap()
    }
    val installedPlugins = remember(version) {
        PluginManager.getPluginsOnline()
            .map { InstalledPlugin(it.filePath, it.internalName, it.version) }
            .distinctBy { it.path }
            .sortedBy { it.internalName.lowercase() }
    }
    val providerCounts = remember(apis) {
        apis.groupingBy { it.sourcePlugin.orEmpty() }.eachCount()
    }
    val builtInLabel = s.extra2.builtInProvider

    val providerItems = remember(
        apis, enabledSet, pluginNames, providerSort, providerFilter, query, builtInLabel
    ) {
        val q = foldForSearch(query)
        val filtered = apis.filter { api ->
            val matchesFilter = when (providerFilter) {
                PROVIDER_FILTER_ENABLED -> api.name in enabledSet
                PROVIDER_FILTER_DISABLED -> api.name !in enabledSet
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                foldForSearch(api.name).contains(q) ||
                foldForSearch(api.mainUrl).contains(q) ||
                foldForSearch(api.sourcePlugin?.let { pluginNames[it] }.orEmpty()).contains(q)
            matchesFilter && matchesQuery
        }
        val sorted = when (providerSort) {
            PROVIDER_SORT_NAME_DESC -> filtered.sortedByDescending { it.name.lowercase() }
            PROVIDER_SORT_ENABLED_FIRST -> filtered.sortedWith(
                compareByDescending<MainAPI> { it.name in enabledSet }
                    .thenBy { it.name.lowercase() }
            )
            PROVIDER_SORT_DISABLED_FIRST -> filtered.sortedWith(
                compareBy<MainAPI> { it.name in enabledSet }
                    .thenBy { it.name.lowercase() }
            )
            PROVIDER_SORT_EXTENSION -> filtered.sortedWith(
                compareBy<MainAPI> {
                    (it.sourcePlugin?.let { path -> pluginNames[path] } ?: builtInLabel)
                        .lowercase()
                }.thenBy { it.name.lowercase() }
            )
            else -> filtered.sortedBy { it.name.lowercase() }
        }
        if (providerSort != PROVIDER_SORT_EXTENSION) {
            sorted.map<MainAPI, ProviderItem> { ProviderItem.Row(it) }
        } else {
            buildList<ProviderItem> {
                var index = 0
                while (index < sorted.size) {
                    val label = sorted[index].sourcePlugin?.let { pluginNames[it] }
                        ?: builtInLabel
                    var end = index
                    while (end < sorted.size &&
                        (sorted[end].sourcePlugin?.let { pluginNames[it] } ?: builtInLabel) == label
                    ) {
                        end++
                    }
                    add(ProviderItem.Header(label, end - index))
                    for (i in index until end) add(ProviderItem.Row(sorted[i]))
                    index = end
                }
            }
        }
    }

    val visibleProviderNames = remember(providerItems) {
        providerItems.filterIsInstance<ProviderItem.Row>().map { it.api.name }.toSet()
    }

    val installedSorted = remember(installedPlugins, query, extensionSort) {
        val q = foldForSearch(query)
        val filtered = if (q.isBlank()) installedPlugins
        else installedPlugins.filter { foldForSearch(it.internalName).contains(q) }
        when (extensionSort) {
            EXTENSION_SORT_NAME_DESC -> filtered.sortedByDescending { it.internalName.lowercase() }
            else -> filtered.sortedBy { it.internalName.lowercase() }
        }
    }

    val availableItems = remember(catalog, extensionFilter, query, extensionSort) {
        val q = foldForSearch(query)
        val filtered = catalog.filter { provider ->
            val matchesFilter = when (extensionFilter) {
                EXTENSION_FILTER_NOT_INSTALLED -> !provider.installed
                EXTENSION_FILTER_UPDATES -> provider.updateAvailable
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                foldForSearch(provider.name).contains(q) ||
                foldForSearch(provider.internalName).contains(q) ||
                foldForSearch(provider.language.orEmpty()).contains(q) ||
                foldForSearch(provider.repoName).contains(q)
            matchesFilter && matchesQuery
        }
        when (extensionSort) {
            EXTENSION_SORT_NAME_DESC -> filtered.sortedByDescending { it.name.lowercase() }
            EXTENSION_SORT_UPDATES_FIRST -> filtered.sortedWith(
                compareByDescending<AvailableProvider> { it.updateAvailable }
                    .thenByDescending { it.installed }
                    .thenBy { it.name.lowercase() }
            )
            EXTENSION_SORT_INSTALLED_FIRST -> filtered.sortedWith(
                compareByDescending<AvailableProvider> { it.installed }
                    .thenBy { it.name.lowercase() }
            )
            EXTENSION_SORT_REPO -> filtered.sortedWith(
                compareBy<AvailableProvider> { it.repoName.lowercase() }
                    .thenBy { it.name.lowercase() }
            )
            else -> filtered.sortedBy { it.name.lowercase() }
        }
    }
    val updateCount = remember(catalog) { catalog.count { it.updateAvailable } }

    fun reload() {
        if (reloading) return
        reloading = true
        scope.launch {
            runCatching { Engine.resyncAndWait(context) }
            version++
            reloading = false
            NoticeBus.show(s.extra.reloadDone)
        }
    }

    fun setEnabledBulk(names: Collection<String>, enabled: Boolean) {
        if (names.isEmpty()) return
        ProviderPrefs.setEnabledAll(names, enabled, context)
        HomeFeedCache.clear(context)
        clearSelection()
    }

    fun uninstall(paths: List<String>) {
        if (paths.isEmpty()) return
        paths.forEach { path ->
            val name = pluginNames[path]
                ?: path.substringAfterLast('/').removeSuffix(".cs3")
            PluginRemovalPrefs.setRemoved(context, name, true)
            PluginManager.uninstallByPath(path)
        }
        HomeFeedCache.clear(context)
        version++
        clearSelection()
    }

    fun updateAll() {
        if (updatingAll) return
        val pending = catalog.filter { it.updateAvailable }
        if (pending.isEmpty()) return
        updatingAll = true
        scope.launch {
            pending.forEach { installProvider(context, it) }
            updatingAll = false
            version++
            NoticeBus.show(s.done)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp)
    ) {
        item(key = "header") {
            if (showBack) {
                BackPill(label = "‹ ${s.back}", onClick = onBack)
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = s.extra2.extensionsTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.extra2.extensionsHint,
                color = CloudMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(14.dp))
            val extensionCount = if (catalog.isNotEmpty()) catalog.size else installedPlugins.size
            SegmentedTabs(
                installedLabel = withCount(s.extra2.tabProviders, apis.size),
                availableLabel = withCount(s.extra2.tabExtensions, extensionCount),
                selected = tab,
                onSelect = {
                    if (it != tab) {
                        tab = it
                        query = ""
                        clearSelection()
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(s.extra.manageRepos, Modifier.weight(1f)) { showRepos = true }
                PillButton(s.reloadPlugins, Modifier.weight(1f), loading = reloading) { reload() }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (tab == TAB_PROVIDERS) {
            item(key = "provider-controls") {
                if (selecting) {
                    SelectionBar(
                        count = selected.size,
                        allSelected = visibleProviderNames.isNotEmpty() &&
                            selected.containsAll(visibleProviderNames),
                        primaryLabel = s.extra2.enableSelected(selected.size),
                        primaryTone = BulkTone.Primary,
                        secondaryLabel = s.extra2.disableSelected(selected.size),
                        secondaryTone = BulkTone.Secondary,
                        onToggleAll = {
                            selected = if (visibleProviderNames.isNotEmpty() &&
                                selected.containsAll(visibleProviderNames)
                            ) {
                                emptySet()
                            } else {
                                visibleProviderNames
                            }
                        },
                        onPrimary = { setEnabledBulk(selected, true) },
                        onSecondary = { setEnabledBulk(selected, false) },
                        onCancel = { clearSelection() }
                    )
                } else {
                    ProviderSummary(
                        text = s.extra.providersCount(apis.size, enabledSet.size),
                        selectLabel = s.extra2.select,
                        canSelect = apis.isNotEmpty()
                    ) { selecting = true }
                    Spacer(Modifier.height(10.dp))
                    SourceToolbar(
                        query = query,
                        placeholder = s.extra.filterProviders,
                        onQuery = { query = it },
                        sortLabel = s.extra2.sortTitle,
                        onSort = { showSort = true }
                    )
                    Spacer(Modifier.height(10.dp))
                    FilterChips(
                        labels = listOf(
                            s.extra2.filterAll,
                            s.extra2.filterEnabled,
                            s.extra2.filterDisabled
                        ),
                        selected = providerFilter,
                        onSelect = {
                            providerFilter = it
                            SourcesPrefs.setProviderFilter(context, it)
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }

            when {
                apis.isEmpty() -> item(key = "providers-empty") {
                    EmptyAction(
                        text = s.extra2.noProvidersHint,
                        actionLabel = s.extra2.tabExtensions
                    ) {
                        tab = TAB_EXTENSIONS
                        query = ""
                    }
                }
                providerItems.isEmpty() -> item(key = "providers-no-match") {
                    EmptyAction(
                        text = s.extra2.noMatches,
                        actionLabel = s.extra2.clearFilter
                    ) {
                        query = ""
                        providerFilter = PROVIDER_FILTER_ALL
                        SourcesPrefs.setProviderFilter(context, PROVIDER_FILTER_ALL)
                    }
                }
                else -> itemsIndexed(
                    providerItems,
                    key = { index, item ->
                        when (item) {
                            is ProviderItem.Header -> "h:$index:${item.label}"
                            is ProviderItem.Row -> "p:${item.api.name}"
                        }
                    }
                ) { _, item ->
                    when (item) {
                        is ProviderItem.Header -> GroupHeader(item.label, item.count)
                        is ProviderItem.Row -> {
                            val api = item.api
                            val subtitle = api.sourcePlugin?.let { pluginNames[it] }
                                ?: api.mainUrl.takeIf {
                                    it.startsWith("http://") || it.startsWith("https://")
                                }
                                ?: s.extra.providerNoSite
                            ProviderRow(
                                name = api.name,
                                subtitle = subtitle,
                                enabled = api.name in enabledSet,
                                selecting = selecting,
                                selected = api.name in selected,
                                onToggleEnabled = { on ->
                                    ProviderPrefs.setEnabled(api.name, on, context)
                                    HomeFeedCache.clear(context)
                                },
                                onClick = {
                                    if (selecting) {
                                        selected = if (api.name in selected) {
                                            selected - api.name
                                        } else {
                                            selected + api.name
                                        }
                                    } else {
                                        ProviderPrefs.setEnabled(
                                            api.name,
                                            api.name !in enabledSet,
                                            context
                                        )
                                        HomeFeedCache.clear(context)
                                    }
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        } else {
            item(key = "extension-controls") {
                if (selecting) {
                    SelectionBar(
                        count = selected.size,
                        allSelected = installedSorted.isNotEmpty() &&
                            selected.containsAll(installedSorted.map { it.path }),
                        primaryLabel = s.extra2.uninstallSelected(selected.size),
                        primaryTone = BulkTone.Destructive,
                        secondaryLabel = null,
                        onToggleAll = {
                            val paths = installedSorted.map { it.path }.toSet()
                            selected = if (paths.isNotEmpty() && selected.containsAll(paths)) {
                                emptySet()
                            } else {
                                paths
                            }
                        },
                        onPrimary = { pendingUninstall = selected.toList() },
                        onSecondary = null,
                        onCancel = { clearSelection() }
                    )
                } else {
                    SourceToolbar(
                        query = query,
                        placeholder = s.extra2.searchExtensions,
                        onQuery = { query = it },
                        sortLabel = s.extra2.sortTitle,
                        onSort = { showSort = true }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            FilterChips(
                                labels = listOf(
                                    s.extra2.filterAll,
                                    s.extra2.filterNotInstalled,
                                    s.extra2.filterUpdates
                                ),
                                selected = extensionFilter,
                                onSelect = {
                                    extensionFilter = it
                                    SourcesPrefs.setExtensionFilter(context, it)
                                }
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (installedPlugins.isNotEmpty()) {
                            TinyAction(s.extra2.select) {
                                extensionFilter = EXTENSION_FILTER_ALL
                                SourcesPrefs.setExtensionFilter(context, EXTENSION_FILTER_ALL)
                                query = ""
                                selecting = true
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            if (!selecting && extensionFilter == EXTENSION_FILTER_ALL) {
                item(key = "installed-header") {
                    SectionHeader(
                        title = withCount(s.extra2.installedExtensions, installedSorted.size),
                        actionLabel = if (updateCount > 0) {
                            s.extra2.updateAll(updateCount)
                        } else {
                            null
                        },
                        actionBusy = updatingAll,
                        onAction = { updateAll() }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (installedSorted.isEmpty()) {
                    item(key = "installed-empty") {
                        EmptyAction(text = s.extra2.noInstalledExtensions)
                    }
                } else {
                    items(installedSorted, key = { "i:${it.path}" }) { plugin ->
                        val count = providerCounts[plugin.path] ?: 0
                        val subtitle = buildList {
                            if (plugin.version > 0) add(s.extra2.extensionVersion(plugin.version))
                            add(
                                if (count > 0) s.extra2.extensionProviderCount(count)
                                else s.extra2.extensionNoProviders
                            )
                        }.joinToString(" · ")
                        InstalledRow(
                            name = plugin.internalName,
                            subtitle = subtitle,
                            selecting = false,
                            selected = false,
                            uninstallLabel = s.uninstall,
                            onUninstall = { pendingUninstall = listOf(plugin.path) },
                            onClick = {}
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            if (selecting) {
                item(key = "installed-select-header") {
                    SectionHeader(
                        title = withCount(s.extra2.installedExtensions, installedSorted.size),
                        actionLabel = null,
                        actionBusy = false,
                        onAction = {}
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (installedSorted.isEmpty()) {
                    item(key = "installed-select-empty") {
                        EmptyAction(text = s.extra2.noInstalledExtensions)
                    }
                } else {
                    items(installedSorted, key = { "s:${it.path}" }) { plugin ->
                        val count = providerCounts[plugin.path] ?: 0
                        val subtitle = buildList {
                            if (plugin.version > 0) add(s.extra2.extensionVersion(plugin.version))
                            add(
                                if (count > 0) s.extra2.extensionProviderCount(count)
                                else s.extra2.extensionNoProviders
                            )
                        }.joinToString(" · ")
                        InstalledRow(
                            name = plugin.internalName,
                            subtitle = subtitle,
                            selecting = true,
                            selected = plugin.path in selected,
                            uninstallLabel = s.uninstall,
                            onUninstall = {},
                            onClick = {
                                selected = if (plugin.path in selected) {
                                    selected - plugin.path
                                } else {
                                    selected + plugin.path
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            if (!selecting) {
                item(key = "available-header") {
                    Spacer(Modifier.height(18.dp))
                    SectionHeader(
                        title = withCount(s.extra2.availableExtensions, availableItems.size),
                        actionLabel = null,
                        actionBusy = false,
                        onAction = {}
                    )
                    Spacer(Modifier.height(8.dp))
                }
                when {
                    loading -> item(key = "available-loading") {
                        ShimmerProviderRows(count = 7)
                    }
                    availableItems.isEmpty() -> item(key = "available-empty") {
                        EmptyAction(
                            text = if (catalog.isEmpty()) s.extra2.noExtensionsHint
                            else s.extra2.noMatches,
                            actionLabel = if (catalog.isEmpty()) s.addRepository
                            else s.extra2.clearFilter
                        ) {
                            if (catalog.isEmpty()) {
                                showAddRepo = true
                            } else {
                                query = ""
                                extensionFilter = EXTENSION_FILTER_ALL
                                SourcesPrefs.setExtensionFilter(context, EXTENSION_FILTER_ALL)
                            }
                        }
                    }
                    else -> items(availableItems, key = { "a:${it.internalName}" }) { provider ->
                        AvailableRow(
                            name = provider.name,
                            subtitle = listOfNotNull(
                                provider.language?.uppercase(),
                                provider.tvTypes.take(3).joinToString(", ")
                                    .takeIf { it.isNotBlank() },
                                provider.repoName
                            ).joinToString(" • "),
                            installed = provider.installed,
                            updateAvailable = provider.updateAvailable,
                            installing = installing == provider.internalName,
                            installLabel = s.install,
                            installedLabel = s.installed,
                            updateLabel = s.extra.providerUpdate,
                            onInstall = {
                                if (installing == null) {
                                    installing = provider.internalName
                                    scope.launch {
                                        installProvider(context, provider)
                                        installing = null
                                        version++
                                    }
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (showAddRepo) {
        AddRepositoryDialog(
            onDismiss = { showAddRepo = false },
            onAdded = {
                showAddRepo = false
                version++
                HomeFeedCache.clear(context)
                Engine.resync(context)
            }
        )
    }

    if (showRepos) {
        ManageRepositoriesDialog(
            onDismiss = { showRepos = false },
            onAdd = {
                showRepos = false
                showAddRepo = true
            },
            onChanged = {
                version++
                HomeFeedCache.clear(context)
                Engine.resync(context)
            }
        )
    }

    if (showSort) {
        val options = if (tab == TAB_PROVIDERS) {
            listOf(
                s.extra2.sortNameAsc,
                s.extra2.sortNameDesc,
                s.extra2.sortEnabledFirst,
                s.extra2.sortDisabledFirst,
                s.extra2.sortByExtension
            )
        } else {
            listOf(
                s.extra2.sortNameAsc,
                s.extra2.sortNameDesc,
                s.extra2.sortUpdatesFirst,
                s.extra2.sortInstalledFirst,
                s.extra2.sortByRepo
            )
        }
        SortDialog(
            title = s.extra2.sortTitle,
            options = options,
            selected = if (tab == TAB_PROVIDERS) providerSort else extensionSort,
            onSelect = {
                if (tab == TAB_PROVIDERS) {
                    providerSort = it
                    SourcesPrefs.setProviderSort(context, it)
                } else {
                    extensionSort = it
                    SourcesPrefs.setExtensionSort(context, it)
                }
                showSort = false
            },
            onDismiss = { showSort = false }
        )
    }

    if (pendingUninstall.isNotEmpty()) {
        val paths = pendingUninstall
        val singleName = if (paths.size == 1) {
            pluginNames[paths.first()]
                ?: paths.first().substringAfterLast('/').removeSuffix(".cs3")
        } else {
            null
        }
        ConfirmDialog(
            title = s.uninstall,
            message = if (singleName != null) {
                s.extra.uninstallConfirm(singleName)
            } else {
                s.extra2.uninstallSelectedConfirm(paths.size)
            },
            confirmLabel = s.uninstall,
            cancelLabel = s.cancel,
            onConfirm = {
                uninstall(paths)
                pendingUninstall = emptyList()
            },
            onCancel = { pendingUninstall = emptyList() }
        )
    }
}

private fun withCount(label: String, count: Int): String =
    if (count > 0) "$label ($count)" else label

@Composable
private fun SegmentedTabs(
    installedLabel: String,
    availableLabel: String,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(50), tint = InkSurface)
            .padding(4.dp)
    ) {
        TabSegment(installedLabel, selected == TAB_PROVIDERS, Modifier.weight(1f)) {
            onSelect(TAB_PROVIDERS)
        }
        TabSegment(availableLabel, selected == TAB_EXTENSIONS, Modifier.weight(1f)) {
            onSelect(TAB_EXTENSIONS)
        }
    }
}

@Composable
private fun TabSegment(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(if (selected) BitCyan else Color.Transparent)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) Ink else CloudMuted,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Pressable(onClick = { if (!loading) onClick() }, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
                .alpha(if (loading) 0.7f else 1f)
                .padding(horizontal = 10.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = BitCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    label,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProviderSummary(
    text: String,
    selectLabel: String,
    canSelect: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = CloudMuted,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        if (canSelect) TinyAction(selectLabel, onSelect)
    }
}

@Composable
private fun SourceToolbar(
    query: String,
    placeholder: String,
    onQuery: (String) -> Unit,
    sortLabel: String,
    onSort: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlassSearchField(
            value = query,
            placeholder = placeholder,
            onChange = onQuery,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Pressable(onClick = onSort) {
            Box(
                modifier = Modifier
                    .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "⇅ $sortLabel",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FilterChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            Pressable(onClick = { onSelect(index) }) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (index == selected) BitCyan else InkSurfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (index == selected) Ink else CloudMuted,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (index == selected) FontWeight.SemiBold
                        else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    allSelected: Boolean,
    primaryLabel: String,
    primaryTone: BulkTone,
    secondaryLabel: String?,
    secondaryTone: BulkTone = BulkTone.Secondary,
    onToggleAll: () -> Unit,
    onPrimary: () -> Unit,
    onSecondary: (() -> Unit)?,
    onCancel: () -> Unit
) {
    val s = LocalStrings.current
    val enabled = count > 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = s.extra2.selectedCount(count),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TinyAction(if (allSelected) s.extra2.clearSelection else s.extra2.selectAll) {
                onToggleAll()
            }
            Spacer(Modifier.width(14.dp))
            TinyAction(s.cancel, onCancel)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BulkButton(
                label = primaryLabel,
                tone = primaryTone,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                onClick = onPrimary
            )
            if (secondaryLabel != null && onSecondary != null) {
                BulkButton(
                    label = secondaryLabel,
                    tone = secondaryTone,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    onClick = onSecondary
                )
            }
        }
    }
}

@Composable
private fun BulkButton(
    label: String,
    tone: BulkTone,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val background = when (tone) {
        BulkTone.Primary -> BitCyan
        BulkTone.Secondary, BulkTone.Destructive -> InkSurfaceVariant
    }
    val textColor = when (tone) {
        BulkTone.Primary -> Ink
        BulkTone.Secondary -> MaterialTheme.colorScheme.onSurface
        BulkTone.Destructive -> MaterialTheme.colorScheme.error
    }
    Pressable(onClick = { if (enabled) onClick() }, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(RoundedCornerShape(50), tint = background)
                .alpha(if (enabled) 1f else 0.45f)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = textColor,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    actionBusy: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CloudMuted,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null) {
            if (actionBusy) {
                CircularProgressIndicator(
                    color = BitCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                TinyAction(actionLabel, onAction)
            }
        }
    }
}

@Composable
private fun TinyAction(label: String, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Text(
            text = label,
            color = BitCyan,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProviderRow(
    name: String,
    subtitle: String,
    enabled: Boolean,
    selecting: Boolean,
    selected: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(16.dp), tint = InkSurface)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selecting) {
                SelectDot(selected)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selecting) {
                Spacer(Modifier.width(12.dp))
                BitToggle(checked = enabled, onCheckedChange = onToggleEnabled)
            }
        }
    }
}

@Composable
private fun InstalledRow(
    name: String,
    subtitle: String,
    selecting: Boolean,
    selected: Boolean,
    uninstallLabel: String,
    onUninstall: () -> Unit,
    onClick: () -> Unit
) {
    val rowModifier = Modifier
        .fillMaxWidth()
        .glassSurface(SmoothCornerShape(16.dp), tint = InkSurface)
        .padding(horizontal = 14.dp, vertical = 11.dp)

    if (selecting) {
        Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                SelectDot(selected)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Pressable(onClick = onUninstall) {
                Box(
                    modifier = Modifier
                        .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = uninstallLabel,
                        color = CloudMuted,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun AvailableRow(
    name: String,
    subtitle: String,
    installed: Boolean,
    updateAvailable: Boolean,
    installing: Boolean,
    installLabel: String,
    installedLabel: String,
    updateLabel: String,
    onInstall: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(16.dp), tint = InkSurface)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CloudMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        when {
            !installed -> ActionPill(installLabel, installing, onInstall)
            updateAvailable -> ActionPill(updateLabel, installing, onInstall)
            else -> Text(
                text = installedLabel,
                color = BitCyan,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ActionPill(label: String, busy: Boolean, onClick: () -> Unit) {
    Pressable(onClick = { if (!busy) onClick() }) {
        Box(
            modifier = Modifier
                .glassSurface(RoundedCornerShape(50), tint = BitCyan.copy(alpha = 0.92f))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = Ink,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = label,
                    color = Ink,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun GroupHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            color = CloudMuted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$count",
            color = CloudMuted,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun SelectDot(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) BitCyan else Color.Transparent)
            .border(1.5.dp, if (selected) BitCyan else CloudMuted, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Text(
                text = "✓",
                color = Ink,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyAction(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            TinyAction(actionLabel, onAction)
        }
    }
}

@Composable
private fun SortDialog(
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    GlassDialog(onDismiss = onDismiss, dismissOnOutsideClick = true) {
        GlassDialogTitle(title)
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
        ) {
            options.forEachIndexed { index, label ->
                Pressable(onClick = { onSelect(index) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            color = if (index == selected) BitCyan
                            else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (index == selected) {
                            Text(
                                text = "✓",
                                color = BitCyan,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        GlassDialogActions {
            GlassDialogButton(
                label = s.close,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                primary = true
            )
        }
    }
}

@Composable
private fun ManageRepositoriesDialog(
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onChanged: () -> Unit
) {
    val s = LocalStrings.current
    var repos by remember { mutableStateOf(RepositoryManager.userRepositories()) }
    var pendingRemove by remember { mutableStateOf<RepositoryData?>(null) }

    val removing = pendingRemove
    if (removing != null) {
        ConfirmDialog(
            title = removing.name.ifBlank { removing.url },
            message = s.extra.removeRepoConfirm,
            confirmLabel = s.libraryRemove,
            cancelLabel = s.cancel,
            onConfirm = {
                RepositoryManager.removeRepository(removing.url)
                repos = RepositoryManager.userRepositories()
                pendingRemove = null
                onChanged()
            },
            onCancel = { pendingRemove = null }
        )
    } else {
        GlassDialog(onDismiss = onDismiss, dismissOnOutsideClick = true) {
            GlassDialogTitle(s.extra.manageRepos)
            Spacer(Modifier.height(14.dp))
            if (repos.isEmpty()) {
                Text(
                    s.extra.reposEmpty,
                    color = CloudMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    repos.forEach { repo ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = repo.name.ifBlank { repo.url },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = repo.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CloudMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Pressable(onClick = { pendingRemove = repo }) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(InkSurfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "✕",
                                        color = CloudMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            GlassDialogActions {
                GlassDialogButton(
                    label = s.addRepository,
                    onClick = onAdd,
                    modifier = Modifier.weight(1f)
                )
                GlassDialogButton(
                    label = s.close,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    primary = true
                )
            }
        }
    }
}

@Composable
private fun AddRepositoryDialog(onDismiss: () -> Unit, onAdded: () -> Unit) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var addJob by remember { mutableStateOf<Job?>(null) }

    // Resolving a repo URL can hang on a slow network. Closing the dialog cancels
    // the lookup instead of trapping the user behind a disabled Close button.
    val cancelAndDismiss = {
        addJob?.cancel()
        addJob = null
        onDismiss()
    }

    GlassDialog(
        onDismiss = cancelAndDismiss,
        dismissOnOutsideClick = true
    ) {
        GlassDialogTitle(s.addRepository)
        Spacer(Modifier.height(16.dp))
        GlassDialogField(value = url, placeholder = s.repoUrl) { url = it }
        Spacer(Modifier.height(10.dp))
        GlassDialogField(value = name, placeholder = s.repoName) { name = it }
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = error!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(20.dp))
        GlassDialogActions {
            GlassDialogButton(
                label = s.close,
                onClick = cancelAndDismiss,
                modifier = Modifier.weight(1f),
                enabled = true
            )
            GlassDialogButton(
                label = s.add,
                onClick = {
                    busy = true
                    error = null
                    addJob = scope.launch {
                        val resolved = runCatching {
                            RepositoryManager.resolveRepository(url)
                        }.getOrNull()
                        busy = false
                        addJob = null
                        if (resolved == null) {
                            error = s.invalidRepo
                        } else {
                            val (normalized, repo) = resolved
                            RepositoryManager.addRepository(
                                RepositoryData(
                                    iconUrl = repo.iconUrl,
                                    name = name.ifBlank {
                                        repo.name.ifBlank { normalized }
                                    },
                                    url = normalized,
                                    description = repo.description
                                )
                            )
                            onAdded()
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                primary = true,
                enabled = url.isNotBlank(),
                busy = busy
            )
        }
    }
}