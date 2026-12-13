package com.bitstream.app.ui.screens.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bitstream.app.BuildConfig
import com.bitstream.app.data.UpdatePrefs
import com.bitstream.app.engine.UpdateBus
import com.bitstream.app.engine.Updater
import com.bitstream.app.ui.components.GlassDialog
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Hosts the in-app updater.
 *
 * Checks for a newer build every time the app comes to the foreground and
 * surfaces it as a popup the user can act on without leaving the current screen.
 * Dismissing the popup does not pin the version, so the next open shows it again.
 * A manual trigger is exposed through [UpdateBus] (Settings → Check for updates).
 */
@Composable
fun UpdateHost() {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()

    var checking by remember { mutableStateOf(false) }
    var available by remember { mutableStateOf<Updater.UpdateInfo?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var upToDate by remember { mutableStateOf(false) }
    var permissionNeeded by remember { mutableStateOf(false) }
    // A manual check is a network round trip, so show a spinner instead of
    // leaving the button looking inert until the result dialog appears.
    var showChecking by remember { mutableStateOf(false) }

    fun check(force: Boolean) {
        if (checking) return
        checking = true
        if (force) showChecking = true
        error = null
        upToDate = false
        scope.launch {
            val info = runCatching { Updater.latestRelease() }.getOrNull()
            checking = false
            showChecking = false
            UpdatePrefs.setLastCheck(context, System.currentTimeMillis())
            when {
                info == null -> if (force) error = s.updateFailed
                Updater.isNewer(info.version, BuildConfig.VERSION_NAME) -> {
                    if (!force && UpdatePrefs.skippedVersion(context) == info.version) return@launch
                    available = info
                }
                force -> upToDate = true
            }
        }
    }

    fun startUpdate(info: Updater.UpdateInfo) {
        if (!Updater.canInstall(context)) {
            permissionNeeded = true
            return
        }
        error = null
        progress = 0f
        downloadJob = scope.launch {
            val file = Updater.downloadVerified(context, info) { p -> progress = p }
            // Cancel already reset the dialog; do not report a cancellation as a
            // failed download.
            if (!isActive) return@launch
            downloadJob = null
            progress = null
            if (file == null) {
                // Clear the update dialog so the error notice is not stacked on
                // top of it, then revealed again when the notice is closed.
                available = null
                error = s.updateFailed
            } else {
                available = null
                Updater.install(context, file)
            }
        }
    }

    // Re-check on every foreground entry. The previous 15 minute throttle meant a
    // quick reopen skipped the check, so an available update did not come back.
    // `checking` still prevents two slow checks from overlapping.
    val foreground by UpdateBus.foreground.collectAsState()
    LaunchedEffect(foreground) {
        if (foreground > 0 && UpdatePrefs.autoCheck(context)) check(force = false)
    }
    // Manual trigger from Settings.
    val forceRequest by UpdateBus.force.collectAsState()
    LaunchedEffect(forceRequest) {
        if (forceRequest > 0) check(force = true)
    }

    available?.let { info ->
        UpdateDialog(
            info = info,
            progress = progress,
            permissionNeeded = permissionNeeded,
            onUpdate = {
                if (permissionNeeded) {
                    Updater.openInstallPermission(context)
                    permissionNeeded = false
                } else {
                    startUpdate(info)
                }
            },
            onSkip = {
                UpdatePrefs.setSkippedVersion(context, info.version)
                available = null
            },
            onCancel = {
                downloadJob?.cancel()
                downloadJob = null
                progress = null
            },
            // Dismissed without skipping: it can surface again on a later launch.
            onLater = { available = null }
        )
    }

    if (upToDate) {
        UpdateNoticeDialog(
            title = s.checkUpdates,
            message = s.upToDate,
            action = s.close,
            onDismiss = { upToDate = false }
        )
    }

    error?.let { message ->
        UpdateNoticeDialog(
            title = s.updateFailed,
            message = message,
            action = s.close,
            onDismiss = { error = null }
        )
    }
}
