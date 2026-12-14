package com.bitstream.app.ui.screens.providers

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bitstream.app.engine.AvailableProvider
import com.bitstream.app.engine.Engine
import com.bitstream.app.engine.HomeFeedCache
import com.bitstream.app.engine.PluginRemovalPrefs
import com.bitstream.app.engine.ProviderPrefs
import com.bitstream.app.engine.installProvider
import com.bitstream.app.engine.loadProviderCatalog
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.ConfirmDialog
import com.bitstream.app.ui.components.GlassDialog
import com.bitstream.app.ui.components.GlassDialogActions
import com.bitstream.app.ui.components.GlassDialogButton
import com.bitstream.app.ui.components.GlassDialogField
import com.bitstream.app.ui.components.GlassDialogTitle
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.SectionLabel
import com.bitstream.app.ui.components.ShimmerProviderRows
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.foldForSearch
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val TAB_INSTALLED = 0
private const val TAB_AVAILABLE = 1

@Composable
fun ProvidersScreen(onBack: () -> Unit, showBack: Boolean = true) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val providerVersion = ProviderPrefs.version

    var tab by remember { mutableIntStateOf(TAB_INSTALLED) }
    var query by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    var catalog by remember { mutableStateOf<List<AvailableProvider>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf<String?>(null) }
    var showAddRepo by remember { mutableStateOf(false) }
    var showRepos by remember { mutableStateOf(false) }
    var reloading by remember { mutableStateOf(false) }
    var confirmUninstall by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tab, version) {
        if (tab == TAB_AVAILABLE) {
            loading = true
            catalog = runCatching { loadProviderCatalog(context) }.getOrDefault(emptyList())
            loading = false
        }
    }

    val apis = remember(providerVersion, version) {
        APIHolder.apis.toList().distinctBy { it.name }.sortedBy { it.name }
    }
    val installedPlugins = remember(version) { PluginManager.plugins.entries.toList() }
    val enabledCount = apis.count { ProviderPrefs.isEnabled(it.name, context) }

    val filteredApis = remember(apis, query, providerVersion) {
        val q = foldForSearch(query)
        if (q.isBlank()) apis
        else apis.filter {
            foldForSearch(it.name).contains(q) || foldForSearch(it.mainUrl).contains(q)
        }
    }
    val filteredCatalog = remember(catalog, query) {
        val q = foldForSearch(query)
        if (q.isBlank()) catalog
        else catalog.filter {
            foldForSearch(it.name).contains(q) ||
                foldForSearch(it.internalName).contains(q) ||
                foldForSearch(it.language.orEmpty()).contains(q) ||
                foldForSearch(it.repoName).contains(q)
        }
    }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp)
    ) {
        item {
            if (showBack) {
                BackPill(label = "‹ ${s.back}", onClick = onBack)
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = s.providersTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(s.providersHint, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            SegmentedTabs(
                installedLabel = withCount(s.installed, apis.size),
                availableLabel = withCount(s.available, catalog.size),
                selected = tab,
                onSelect = {
                    tab = it
                    query = ""
                }
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(s.addRepository, Modifier.weight(1f)) { showAddRepo = true }
                    PillButton(s.extra.manageRepos, Modifier.weight(1f)) { showRepos = true }
                }
                PillButton(s.reloadPlugins, Modifier.fillMaxWidth(), loading = reloading) { reload() }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (tab == TAB_AVAILABLE) {
            item {
                SearchField(query, s.searchProviders) { query = it }
                Spacer(Modifier.height(12.dp))
            }
            when {
                loading -> item { ShimmerProviderRows(count = 7) }
                filteredCatalog.isEmpty() -> item {
                    EmptyNote(
                        text = if (catalog.isEmpty()) s.preparingProviders else s.extra.availableEmpty
                    )
                }
                else -> items(filteredCatalog, key = { it.internalName }) { provider ->
                    AvailableCard(
                        provider = provider,
                        installing = installing == provider.internalName,
                        installLabel = s.install,
                        installedLabel = s.installed,
                        updateLabel = s.extra.providerUpdate
                    ) {
                        if ((!provider.installed || provider.updateAvailable) && installing == null) {
                            installing = provider.internalName
                            scope.launch {
                                installProvider(context, provider)
                                installing = null
                                version++
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        } else {
            item {
                SummaryRow(
                    text = s.extra.providersCount(apis.size, enabledCount),
                    showBulk = apis.isNotEmpty(),
                    enableAllLabel = s.extra.enableAll,
                    disableAllLabel = s.extra.disableAll,
                    onEnableAll = {
                        apis.forEach { ProviderPrefs.setEnabled(it.name, true, context) }
                        HomeFeedCache.clear(context)
                    },
                    onDisableAll = {
                        apis.forEach { ProviderPrefs.setEnabled(it.name, false, context) }
                        HomeFeedCache.clear(context)
                    }
                )
                Spacer(Modifier.height(10.dp))
                if (apis.size > 6) {
                    SearchField(query, s.extra.filterProviders) { query = it }
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (apis.isEmpty()) {
                item { EmptyNote(text = s.extra.noProvidersYet) }
            } else if (filteredApis.isEmpty()) {
                item { EmptyNote(text = s.extra.availableEmpty) }
            } else {
                items(filteredApis, key = { it.name }) { api ->
                    // Multi-source extensions set mainUrl to the literal "NONE".
                    // Showing that reads like a broken link, so use a label instead.
                    val site = api.mainUrl.takeIf {
                        it.startsWith("http://") || it.startsWith("https://")
                    } ?: s.extra.providerNoSite
                    ProviderCard(
                        name = api.name,
                        url = site,
                        enabled = ProviderPrefs.isEnabled(api.name, context)
                    ) { on ->
                        ProviderPrefs.setEnabled(api.name, on, context)
                        HomeFeedCache.clear(context)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionLabel("${s.installedPlugins} (${installedPlugins.size})")
                Spacer(Modifier.height(4.dp))
            }
            items(installedPlugins, key = { it.key }) { entry ->
                val path = entry.key
                // The file name carries a hashCode suffix (e.g. MegaProvider.-123),
                // so show the manifest name instead.
                val displayName = PluginManager.internalNameFor(path)
                    ?: path.substringAfterLast('/').removeSuffix(".cs3")
                PluginCard(
                    name = displayName,
                    uninstallLabel = s.uninstall
                ) {
                    confirmUninstall = path
                }
                Spacer(Modifier.height(8.dp))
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
            onChanged = {
                version++
                HomeFeedCache.clear(context)
                Engine.resync(context)
            }
        )
    }

    confirmUninstall?.let { path ->
        val name = PluginManager.internalNameFor(path)
            ?: path.substringAfterLast('/').removeSuffix(".cs3")
        ConfirmDialog(
            title = s.uninstall,
            message = s.extra.uninstallConfirm(name),
            confirmLabel = s.uninstall,
            cancelLabel = s.cancel,
            onConfirm = {
                // Remember the removal by manifest name, otherwise the engine's
                // auto-install of the bundled and default set re-adds the file.
                PluginManager.internalNameFor(path)?.let { internal ->
                    PluginRemovalPrefs.setRemoved(context, internal, true)
                }
                PluginManager.uninstallByPath(path)
                HomeFeedCache.clear(context)
                version++
                confirmUninstall = null
            },
            onCancel = { confirmUninstall = null }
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
        TabSegment(installedLabel, selected == TAB_INSTALLED, Modifier.weight(1f)) { onSelect(TAB_INSTALLED) }
        TabSegment(availableLabel, selected == TAB_AVAILABLE, Modifier.weight(1f)) { onSelect(TAB_AVAILABLE) }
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
                .padding(horizontal = 12.dp, vertical = 11.dp),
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
private fun SummaryRow(
    text: String,
    showBulk: Boolean,
    enableAllLabel: String,
    disableAllLabel: String,
    onEnableAll: () -> Unit,
    onDisableAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
        if (showBulk) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TinyAction(enableAllLabel) { onEnableAll() }
                TinyAction(disableAllLabel) { onDisableAll() }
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
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ProviderCard(name: String, url: String, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = CloudMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        BitToggle(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun PluginCard(name: String, uninstallLabel: String, onUninstall: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Pressable(onClick = onUninstall) {
            Box(
                modifier = Modifier
                    .glassSurface(RoundedCornerShape(50), tint = InkSurfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(uninstallLabel, color = CloudMuted, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun AvailableCard(
    provider: AvailableProvider,
    installing: Boolean,
    installLabel: String,
    installedLabel: String,
    updateLabel: String,
    onInstall: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = provider.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    provider.language?.uppercase(),
                    provider.tvTypes.take(3).joinToString(", ").takeIf { it.isNotBlank() },
                    provider.repoName
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = CloudMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        if (!provider.installed) {
            Pressable(onClick = onInstall) {
                Box(
                    modifier = Modifier
                        .glassSurface(RoundedCornerShape(50), tint = BitCyan.copy(alpha = 0.22f))
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    if (installing) {
                        CircularProgressIndicator(color = BitCyan, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text(installLabel, color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else if (provider.updateAvailable) {
            Pressable(onClick = onInstall) {
                Box(
                    modifier = Modifier
                        .glassSurface(RoundedCornerShape(50), tint = BitCyan.copy(alpha = 0.22f))
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    if (installing) {
                        CircularProgressIndicator(color = BitCyan, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text(updateLabel, color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Text(
                text = installedLabel,
                color = BitCyan,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ManageRepositoriesDialog(onDismiss: () -> Unit, onChanged: () -> Unit) {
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
                Text(s.extra.reposEmpty, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    repos.forEach { repo ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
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
                                    Text("✕", color = CloudMuted, style = MaterialTheme.typography.bodySmall)
                                }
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
}

@Composable
private fun EmptyNote(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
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
                                    name = name.ifBlank { repo.name.ifBlank { normalized } },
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

@Composable
private fun SearchField(query: String, placeholder: String, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SmoothCornerShape(18.dp))
            .background(InkSurfaceVariant)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, color = CloudFaint, style = MaterialTheme.typography.bodyLarge)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize
                ),
                cursorBrush = SolidColor(BitCyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
