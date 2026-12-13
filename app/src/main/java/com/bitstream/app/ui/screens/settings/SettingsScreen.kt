package com.bitstream.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.BitstreamMark
import com.bitstream.app.ui.components.GlassDialog
import com.bitstream.app.ui.components.GlassDialogActions
import com.bitstream.app.ui.components.GlassDialogButton
import com.bitstream.app.ui.components.GlassDialogTitle
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.RowDivider
import com.bitstream.app.ui.components.SettingsGroup
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import kotlinx.coroutines.Dispatchers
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
    onOpenInterface: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenBugReport: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current

    var cacheLabel by remember { mutableStateOf("") }
    var cacheRev by remember { mutableIntStateOf(0) }
    var episodeNotif by remember { mutableStateOf(SettingsPrefs.episodeNotifications(context)) }
    // Risky actions ask for confirmation first.
    var confirmTitle by remember { mutableStateOf<String?>(null) }
    var confirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    LaunchedEffect(cacheRev) {
        val bytes = withContext(Dispatchers.IO) { dirSize(context.cacheDir) }
        cacheLabel = formatBytes(bytes)
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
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
        AboutCard(onOpenAbout)

        Spacer(Modifier.height(12.dp))
        Pressable(
            onClick = { openUrl(AppInfo.SOCIALBUZZ_URL) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(18.dp), tint = InkSurface)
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
                Text(text = "›", color = Color(0xFF5F6675), style = MaterialTheme.typography.titleLarge)
            }
        }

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

        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.sectionApp) {
            SettingsRow(s.extra.appLanguage, s.extra.appLanguageDesc, onOpenLanguage)
            RowDivider()
            SettingsRow(s.extra.network, s.extra.networkDesc, onOpenNetwork)
            RowDivider()
            SettingsRow(s.extra.interfaceSettings, s.extra.interfaceDesc, onOpenInterface)
            RowDivider()
            NotificationToggle(
                title = s.extra.episodeNotifications,
                desc = s.extra.episodeNotificationsDesc,
                checked = episodeNotif,
                onChange = {
                    episodeNotif = it
                    SettingsPrefs.setEpisodeNotifications(context, it)
                    if (it) EpisodeCheckScheduler.schedule(context)
                    else EpisodeCheckScheduler.cancel(context)
                }
            )
            RowDivider()
            SettingsRow(s.checkUpdates, s.checkUpdatesDesc) { UpdateBus.requestCheck() }
        }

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
                if (cacheLabel.isBlank()) s.clearCacheDesc else "${s.clearCacheDesc} · ${s.cacheUsage(cacheLabel)}"
            ) {
                confirmTitle = s.clearCache
                confirmAction = {
                    HomeFeedCache.clear(context)
                    PlaybackResolver.clear()
                    toast(s.done)
                    cacheRev++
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

        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.sectionDebug) {
            SettingsRow(s.settingsLogs, s.settingsLogsDesc, onOpenLogs)
            RowDivider()
            SettingsRow(s.reportBug, s.reportBugDesc, onOpenBugReport)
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
}

/** Compact app banner opening the About screen. */
@Composable
private fun AboutCard(onOpenAbout: () -> Unit) {
    val s = LocalStrings.current
    Pressable(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(RoundedCornerShape(18.dp), tint = InkSurface)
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
