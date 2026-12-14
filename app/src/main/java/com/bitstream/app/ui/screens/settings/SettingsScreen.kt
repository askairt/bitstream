package com.bitstream.app.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.bitstream.app.BuildConfig
import com.bitstream.app.data.AppInfo
import com.bitstream.app.data.EpisodeProgressStore
import com.bitstream.app.data.RecentSearches
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.data.WatchStore
import com.bitstream.app.data.WatchlistStore
import com.bitstream.app.engine.EpisodeCheckScheduler
import com.bitstream.app.engine.HomeFeedCache
import com.bitstream.app.engine.PlaybackResolver
import com.bitstream.app.engine.UpdateBus
import com.bitstream.app.ui.components.GlassSearchField
import com.bitstream.app.ui.components.CommunityCard
import com.bitstream.app.ui.components.foldForSearch
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.BitstreamMark
import com.bitstream.app.ui.components.GlassDialog
import com.bitstream.app.ui.components.GlassDialogActions
import com.bitstream.app.ui.components.GlassDialogButton
import com.bitstream.app.ui.components.GlassDialogTitle
import com.bitstream.app.ui.components.NoticeBus
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.RowDivider
import com.bitstream.app.ui.components.SettingsGroup
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun SettingsScreen(
    onOpenProviders: () -> Unit,
    onOpenPlayerSettings: () -> Unit,
    onOpenSubtitleSettings: () -> Unit,
    onOpenOnlineSubtitles: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenConnections: () -> Unit,
    onOpenInterface: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenBugReport: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cacheLabel by remember { mutableStateOf("") }
    var cacheRev by remember { mutableIntStateOf(0) }
    var episodeNotif by remember { mutableStateOf(SettingsPrefs.episodeNotifications(context)) }
    var hapticsOn by remember { mutableStateOf(SettingsPrefs.haptics(context)) }
    // Risky actions ask for confirmation first.
    var confirmTitle by remember { mutableStateOf<String?>(null) }
    var confirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Shown when the user turns on episode alerts but the runtime permission is
    // denied: without it, Android drops every notification silently.
    var showNotifHelp by remember { mutableStateOf(false) }
    // Settings search: hides the groups and the banner that do not match.
    var query by remember { mutableStateOf("") }
    // Android 13+ requires an explicit grant, and the toggle used to schedule the
    // worker without ever asking. Requesting here keeps the promise the toggle makes.
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (!granted) showNotifHelp = true }
    // Episode checks run through WorkManager; some OEM skins delay that unless the
    // app is exempt from battery optimization. The row only shows while it is not.
    var batteryExempt by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { batteryExempt = isIgnoringBatteryOptimizations(context) }
    LaunchedEffect(cacheRev) {
        val bytes = withContext(Dispatchers.IO) { dirSize(context.cacheDir) }
        cacheLabel = formatBytes(bytes)
    }

    fun toast(message: String) {
        NoticeBus.show(message)
    }

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = s.settingsTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))
        val searching = query.isNotBlank()
        fun hit(vararg texts: String) =
            !searching || texts.any { foldForSearch(it).contains(foldForSearch(query)) }
        val playbackVisible = hit(
            s.sectionPlayback, s.sourceProvider, s.sourceProviderDesc,
            s.player, s.playerDesc, s.subtitleSettings, s.subtitleSettingsDesc,
            s.onlineSubtitles, s.onlineSubtitlesDesc
        )
        val appVisible = hit(
            s.sectionApp, s.extra.appLanguage, s.extra.appLanguageDesc,
            s.extra.network, s.extra.networkDesc,
            s.extra.interfaceSettings, s.extra.interfaceDesc,
            s.extra2.connectionsTitle, s.extra2.traktTitle, s.extra2.traktDesc,
            s.extra.haptics, s.extra.hapticsDesc,
            s.extra.episodeNotifications, s.extra.episodeNotificationsDesc,
            s.extra.batteryTitle, s.extra.batteryDesc,
            s.checkUpdates, s.checkUpdatesDesc
        )
        val dataVisible = hit(
            s.dataStorage, s.extra.backupTitle, s.extra.backupDesc,
            s.clearWatchHistory, s.clearWatchHistoryDesc,
            s.clearSearches, s.clearSearchesDesc,
            s.clearCache, s.clearCacheDesc,
            s.clearMyList, s.clearMyListDesc
        )
        val debugVisible = hit(
            s.sectionDebug, s.settingsLogs, s.settingsLogsDesc,
            s.reportBug, s.reportBugDesc
        )
        GlassSearchField(
            value = query,
            placeholder = s.extra.settingsSearch,
            onChange = { query = it }
        )

        if (!searching) {
            Spacer(Modifier.height(16.dp))
            AboutCard(onOpenAbout)

            Spacer(Modifier.height(12.dp))
            CommunityCard(
                onChannel = { openUrl(AppInfo.TELEGRAM_CHANNEL_URL) },
                onSupport = { openUrl(AppInfo.TELEGRAM_SUPPORT_URL) }
            )

            Spacer(Modifier.height(12.dp))
            Pressable(
                onClick = { openUrl(AppInfo.SOCIALBUZZ_URL) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = s.extra.support,
                            style = MaterialTheme.typography.titleMedium,
                            color = BitCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = s.extra.supportDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudMuted,
                            maxLines = 2
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "›",
                        color = Color(0xFF5F6675),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        }

        if (playbackVisible) {
            Spacer(Modifier.height(24.dp))
            SettingsGroup(s.sectionPlayback) {
                SettingsRow(s.sourceProvider, s.sourceProviderDesc, onOpenProviders)
                RowDivider()
                SettingsRow(s.player, s.playerDesc, onOpenPlayerSettings)
                RowDivider()
                SettingsRow(s.subtitleSettings, s.subtitleSettingsDesc, onOpenSubtitleSettings)
                RowDivider()
                SettingsRow(s.onlineSubtitles, s.onlineSubtitlesDesc, onOpenOnlineSubtitles)
            }
        }

        if (appVisible) {
            Spacer(Modifier.height(18.dp))
            SettingsGroup(s.sectionApp) {
                SettingsRow(s.extra.appLanguage, s.extra.appLanguageDesc, onOpenLanguage)
                RowDivider()
                SettingsRow(s.extra.network, s.extra.networkDesc, onOpenNetwork)
                RowDivider()
                SettingsRow(s.extra.interfaceSettings, s.extra.interfaceDesc, onOpenInterface)
                RowDivider()
                SettingsRow(s.extra2.traktTitle, s.extra2.traktDesc, onOpenConnections)
                RowDivider()
                NotificationToggle(
                    title = s.extra.haptics,
                    desc = s.extra.hapticsDesc,
                    checked = hapticsOn,
                    onChange = {
                        hapticsOn = it
                        SettingsPrefs.setHaptics(context, it)
                    }
                )
                RowDivider()
                NotificationToggle(
                    title = s.extra.episodeNotifications,
                    desc = s.extra.episodeNotificationsDesc,
                    checked = episodeNotif,
                    onChange = {
                        episodeNotif = it
                        SettingsPrefs.setEpisodeNotifications(context, it)
                        if (it) {
                            EpisodeCheckScheduler.schedule(context)
                            if (needsNotificationPermission(context)) {
                                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            EpisodeCheckScheduler.cancel(context)
                        }
                    }
                )
                if (!batteryExempt) {
                    RowDivider()
                    SettingsRow(s.extra.batteryTitle, s.extra.batteryDesc) {
                        // Some TV/OEM builds do not expose the direct request screen.
                        // Fall back to the battery optimization list instead of crashing.
                        val ok = runCatching {
                            batteryLauncher.launch(batteryOptimizationIntent(context))
                        }.isSuccess
                        if (!ok) {
                            runCatching {
                                batteryLauncher.launch(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                )
                            }
                        }
                    }
                }
                RowDivider()
                SettingsRow(s.checkUpdates, s.checkUpdatesDesc) { UpdateBus.requestCheck() }
            }
        }

        if (dataVisible) {
            Spacer(Modifier.height(18.dp))
            SettingsGroup(s.dataStorage) {
                SettingsRow(s.extra.backupTitle, s.extra.backupDesc, onOpenBackup)
                RowDivider()
                SettingsRow(s.clearWatchHistory, s.clearWatchHistoryDesc) {
                    confirmTitle = s.clearWatchHistory
                    confirmAction = {
                        WatchStore.clear(context)
                        EpisodeProgressStore.clear(context)
                        toast(s.done)
                    }
                }
                RowDivider()
                SettingsRow(s.clearSearches, s.clearSearchesDesc) {
                    confirmTitle = s.clearSearches
                    confirmAction = {
                        RecentSearches.clear(context)
                        toast(s.done)
                    }
                }
                RowDivider()
                SettingsRow(
                    s.clearCache,
                    if (cacheLabel.isBlank()) s.clearCacheDesc
                    else "${s.clearCacheDesc} · ${s.cacheUsage(cacheLabel)}"
                ) {
                    confirmTitle = s.clearCache
                    confirmAction = {
                        HomeFeedCache.clear(context)
                        PlaybackResolver.clear()
                        // The size shown above covers the whole cache dir, so clear the
                        // image cache and side-loaded subtitles too or it barely drops.
                        // Clearing touches disk, so keep it off the main thread.
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val loader = coil3.SingletonImageLoader.get(context)
                                    loader.memoryCache?.clear()
                                    loader.diskCache?.clear()
                                }
                                runCatching {
                                    com.bitstream.app.engine.SubtitleFiles.dir(context)
                                        .listFiles()?.forEach { it.delete() }
                                }
                            }
                            toast(s.done)
                            cacheRev++
                        }
                    }
                }
                RowDivider()
                SettingsRow(s.clearMyList, s.clearMyListDesc) {
                    confirmTitle = s.clearMyList
                    confirmAction = {
                        WatchlistStore.all(context).forEach { WatchlistStore.remove(context, it.key) }
                        toast(s.done)
                    }
                }
            }
        }

        if (debugVisible) {
            Spacer(Modifier.height(18.dp))
            SettingsGroup(s.sectionDebug) {
                SettingsRow(s.settingsLogs, s.settingsLogsDesc, onOpenLogs)
                RowDivider()
                SettingsRow(s.reportBug, s.reportBugDesc, onOpenBugReport)
            }
        }

        if (searching && !playbackVisible && !appVisible && !dataVisible && !debugVisible) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = s.noResults(query),
                color = CloudMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(120.dp))
    }

    if (confirmTitle != null) {
        GlassDialog(
            onDismiss = {
                confirmTitle = null
                confirmAction = null
            }
        ) {
            GlassDialogTitle(confirmTitle.orEmpty())
            Spacer(Modifier.height(10.dp))
            Text(s.confirmUndo, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)
            Spacer(Modifier.height(20.dp))
            GlassDialogActions {
                GlassDialogButton(
                    label = s.cancel,
                    onClick = {
                        confirmTitle = null
                        confirmAction = null
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassDialogButton(
                    label = s.confirm,
                    onClick = {
                        confirmAction?.invoke()
                        confirmTitle = null
                        confirmAction = null
                    },
                    modifier = Modifier.weight(1f),
                    primary = true
                )
            }
        }
    }

    if (showNotifHelp) {
        GlassDialog(onDismiss = { showNotifHelp = false }) {
            GlassDialogTitle(s.extra.notifHelpTitle)
            Spacer(Modifier.height(10.dp))
            Text(
                s.extra.notifHelpDesc,
                style = MaterialTheme.typography.bodyMedium,
                color = CloudMuted
            )
            Spacer(Modifier.height(20.dp))
            GlassDialogActions {
                GlassDialogButton(
                    label = s.close,
                    onClick = { showNotifHelp = false },
                    modifier = Modifier.weight(1f)
                )
                GlassDialogButton(
                    label = s.extra.notifOpenSettings,
                    onClick = {
                        showNotifHelp = false
                        openNotificationSettings(context)
                    },
                    modifier = Modifier.weight(1f),
                    primary = true
                )
            }
        }
    }
}

/** Compact app banner opening the About screen. */
@Composable
private fun AboutCard(onOpenAbout: () -> Unit) {
    val s = LocalStrings.current
    Pressable(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BitstreamMark(size = 42.dp)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = s.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BitCyan
                )
            }
            Text(text = "›", color = Color(0xFF5F6675), style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** A small letter-spaced label over one grouped card of rows. */
@Composable
private fun SettingsRow(title: String, subtitle: String, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(text = "›", color = Color(0xFF5F6675), style = MaterialTheme.typography.titleLarge)
        }
    }
}


/** Total size of a directory tree, used for the "cache" figure in Data & storage. */
private fun dirSize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return runCatching {
        dir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
    }.getOrDefault(0L)
}

/** A settings row that ends in an on/off toggle instead of a chevron. */
@Composable
private fun NotificationToggle(
    title: String,
    desc: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = CloudMuted,
                maxLines = 2
            )
        }
        Spacer(Modifier.width(10.dp))
        BitToggle(checked = checked, onCheckedChange = onChange)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

/** True when this device needs a runtime notification grant and does not have it. */
private fun needsNotificationPermission(ctx: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/** Pre-Android 6 has no battery optimization, so the app counts as exempt. */
private fun isIgnoringBatteryOptimizations(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
    val power = ctx.getSystemService(PowerManager::class.java) ?: return true
    return power.isIgnoringBatteryOptimizations(ctx.packageName)
}

private fun batteryOptimizationIntent(ctx: Context): Intent =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${ctx.packageName}"))

private fun openNotificationSettings(ctx: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
}
