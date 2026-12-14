package com.bitstream.app.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.bitstream.app.BuildConfig
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** Lets Settings ask the update host to check manually. */
object UpdateBus {
    /** Incremented by the UI to force a check. */
    val force = MutableStateFlow(0)

    /**
     * Incremented on every Activity resume. The update host re-checks on it, so
     * an outdated build sees the prompt on each app open, not once per process.
     */
    val foreground = MutableStateFlow(0)

    fun requestCheck() {
        force.value += 1
    }

    fun onForeground() {
        foreground.value += 1
    }
}

/**
 * GitHub Releases updater.
 *
 * - Reads `releases/latest` (stable only) and picks the first `.apk` asset.
 * - Compares versions by their numeric stamp (`YYYY.MM.DD-HHMM` → digits), which
 *   matches the app's own date-time versioning, falling back to the version code
 *   baked into the asset name.
 * - Downloads with progress and installs through the system package installer.
 */
object Updater {
    private const val API_URL = "https://api.github.com/repos/itswill00/bitstream/releases/latest"
    private const val TAG = "Updater"

    /** ABI tokens used in release asset names (e.g. `...-arm64-v8a-release.apk`). */
    private val KNOWN_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    data class UpdateInfo(
        val version: String,
        val notes: String,
        val apkUrl: String,
        val apkSize: Long,
        val publishedAt: String
    ) {
        val sizeLabel: String
            get() = when {
                apkSize <= 0 -> ""
                apkSize < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", apkSize / 1024.0)
                else -> String.format(Locale.US, "%.1f MB", apkSize / (1024.0 * 1024.0))
            }
    }

    /** Numeric comparison stamp for a date-time version string. */
    private fun stamp(version: String): Long =
        version.filter { it.isDigit() }.take(14).toLongOrNull() ?: 0L

    fun isNewer(remote: String, current: String): Boolean {
        val remoteStamp = stamp(remote)
        val currentStamp = stamp(current)
        return when {
            remoteStamp > 0 && currentStamp > 0 -> remoteStamp > currentStamp
            remote.isNotBlank() -> remote != current
            else -> false
        }
    }

    /** Returns the latest release, or null when it cannot be read. */
    suspend fun latestRelease(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val text = app.get(
                url = API_URL,
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "User-Agent" to "Bitstream"
                )
            ).text
            val release = JSONObject(text)
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) return@runCatching null

            val assets = release.optJSONArray("assets") ?: return@runCatching null

            data class Candidate(val url: String, val size: Long, val version: String?, val abi: String?)

            // Lower rank wins: the ABI matching this device (primary ABI first),
            // then the universal APK, then anything else.
            val deviceAbis = Build.SUPPORTED_ABIS.toList()
            fun rank(abi: String?): Int = when {
                abi == null -> deviceAbis.size
                else -> deviceAbis.indexOf(abi).let { if (it >= 0) it else 100 }
            }

            val allApks = mutableListOf<Candidate>()
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url")
                if (url.isBlank()) continue
                val abi = KNOWN_ABIS.firstOrNull { name.contains("-$it-") }
                val version = name.removePrefix("bitstream-")
                    .removeSuffix(".apk")
                    .removeSuffix("-release")
                    .let { v -> KNOWN_ABIS.fold(v) { acc, a -> acc.removeSuffix("-$a") } }
                    .takeIf { it.isNotBlank() && it != name }
                allApks.add(Candidate(url, asset.optLong("size"), version, abi))
            }
            val best = allApks
                .filter { it.version != null }
                .minByOrNull { rank(it.abi) }
                ?: allApks.minByOrNull { rank(it.abi) }
                ?: return@runCatching null

            val resolvedVersion = best.version
                ?: release.optString("tag_name").removePrefix("v").takeIf { it.isNotBlank() }
                ?: return@runCatching null
            val url = best.url

            UpdateInfo(
                version = resolvedVersion,
                notes = release.optString("body"),
                apkUrl = url,
                apkSize = best.size,
                publishedAt = release.optString("published_at")
            )
        }.getOrNull()
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Opens the "install unknown apps" settings page for this app. */
    fun openInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Streams the APK to app storage, reporting progress in 0..1. */
    private suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "updates")
                .apply { mkdirs() }
            // Keep only the newest download.
            dir.listFiles()?.forEach { it.delete() }

            // Sanitize the version from the asset name before it becomes a path:
            // a crafted name with "../" would otherwise write outside updates/.
            val safeVersion = info.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(dir, "bitstream-$safeVersion.apk")
            val body = app.get(info.apkUrl).okhttpResponse.body ?: return@runCatching null
            val total = body.contentLength().takeIf { it > 0 } ?: info.apkSize

            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        // The byte loop has no suspension points, so cancellation
                        // (the update dialog's cancel button) would otherwise only
                        // be observed after the whole APK had been written.
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (target.length() > 0) target else null
        }.getOrNull()
    }

    /**
     * Downloads an update and rejects it unless it is signed by this app's key.
     * Returns null both when the download fails and when the signature does not
     * match, so the caller never installs an unverified file.
     */
    suspend fun downloadVerified(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): File? {
        val file = download(context, info, onProgress) ?: return null
        if (!ApkSignature.matchesInstalledApp(context, file)) {
            AppLog.w(TAG, "Update rejected: signature does not match this build")
            runCatching { file.delete() }
            return null
        }
        return file
    }

    /**
     * Removes update APKs left in app storage. Called once at startup, so the
     * package that just installed the running version is deleted, and a cancelled
     * or failed download is removed after a day instead of sitting there forever.
     */
    fun cleanupDownloaded(context: Context) {
        val current = stamp(BuildConfig.VERSION_NAME)
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        val dirs = listOfNotNull(
            context.getExternalFilesDir(null)?.let { File(it, "updates") },
            File(context.cacheDir, "updates")
        )
        dirs.forEach outer@{ dir ->
            val files = dir.listFiles() ?: return@outer
            files.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
                .forEach { file ->
                    val version = file.name
                        .removePrefix("bitstream-")
                        .removeSuffix(".apk")
                    val stale = stamp(version) <= current || file.lastModified() < cutoff
                    if (stale) runCatching { file.delete() }
                }
        }
    }

    /** Launches the system installer for a downloaded APK. */
    fun install(context: Context, file: File) {
        if (!canInstall(context)) {
            openInstallPermission(context)
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
