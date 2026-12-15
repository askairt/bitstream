package com.bitstream.app.ui.screens.player

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.PictureInPictureParams
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Rational
import android.util.TypedValue
import android.view.Display
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.ViewCompat
import androidx.media3.common.C
import androidx.media3.common.AudioAttributes
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import io.github.ivorisnoob.smoothmotion.media3.FrameInterpolationControl
import io.github.ivorisnoob.smoothmotion.media3.FrameInterpolationStatus
import io.github.ivorisnoob.smoothmotion.media3.SmoothMotion
import io.github.ivorisnoob.smoothmotion.media3.SmoothMotionConfig
import io.github.ivorisnoob.smoothmotion.ui.bindSmoothMotion
import io.github.ivorisnoob.smoothmotion.ui.unbindSmoothMotion
import com.bitstream.app.R
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.data.WatchEntry
import com.bitstream.app.data.EpisodeProgressStore
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.data.WatchStore
import com.bitstream.app.data.decodeEpisodes
import com.bitstream.app.engine.AppLog
import com.bitstream.app.engine.BoostRenderersFactory
import com.bitstream.app.engine.Engine
import com.bitstream.app.engine.OfflineStore
import com.bitstream.app.engine.OpenSubtitlesSource
import com.bitstream.app.engine.PlaybackEvent
import com.bitstream.app.engine.PlaybackResolver
import com.bitstream.app.engine.SkipStamps
import com.bitstream.app.engine.SubtitleCue
import com.bitstream.app.engine.SubtitleCues
import com.bitstream.app.engine.SubtitleParserFactoryImpl
import com.bitstream.app.engine.SubtitlePrefs
import com.bitstream.app.engine.SubtitleFileRef
import com.bitstream.app.engine.SubtitleFiles
import com.bitstream.app.engine.subtitleLineAt
import com.bitstream.app.engine.SubtitleTitleState
import com.bitstream.app.engine.SubtitleStyle
import com.bitstream.app.engine.SubtitleAuthKind
import com.bitstream.app.engine.SubtitleHit
import com.bitstream.app.engine.SubtitleRequest
import com.bitstream.app.engine.SubtitleSources
import com.bitstream.app.engine.TmdbMeta
import com.bitstream.app.engine.TraktScrobbler
import com.bitstream.app.engine.VolumeBoost
import com.bitstream.app.engine.SubtitleTrack
import com.bitstream.app.engine.decodeHeaders
import com.bitstream.app.engine.decodeSubtitles
import com.bitstream.app.engine.declaredQualityLabel
import com.bitstream.app.engine.linkHeight
import com.bitstream.app.engine.encodeHeaders
import com.bitstream.app.engine.encodeSubtitles
import com.bitstream.app.engine.subtitleDisplayLabel
import com.bitstream.app.engine.watchKey
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.ConfirmDialog
import com.bitstream.app.ui.components.PickerBadge
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.PickerOverlay
import com.bitstream.app.ui.components.PickerOverlayLazy
import com.bitstream.app.ui.components.PickerRow
import com.bitstream.app.ui.components.PickerSectionLabel
import com.bitstream.app.ui.components.PickerSplitOverlay
import com.bitstream.app.ui.components.PlayerSeekBar
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.SubtitleStyleEditor
import com.bitstream.app.ui.components.subtitleOffsetText
import com.bitstream.app.ui.i18n.BitStringsExtra
import com.bitstream.app.ui.i18n.BitStringsExtra2
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.i18n.flagForLanguage
import com.bitstream.app.ui.i18n.languageCodeLabel
import com.bitstream.app.ui.glass.GlassTint
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.Motion
import com.bitstream.app.ui.theme.SmoothCornerShape
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private val ASPECT_LABELS = listOf("Fit", "Zoom", "Fill")
private val ASPECT_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT,
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    AspectRatioFrameLayout.RESIZE_MODE_FILL
)

private fun mimeForType(type: String?): String? = when (type) {
    "M3U8" -> MimeTypes.APPLICATION_M3U8
    "DASH" -> MimeTypes.APPLICATION_MPD
    else -> null
}

/** Mirrors CloudStream's subtitle mime detection, defaulting to SubRip. */
private fun mimeForSubtitle(url: String): String = when {
    url.endsWith("vtt", true) -> MimeTypes.TEXT_VTT
    url.endsWith("srt", true) -> MimeTypes.APPLICATION_SUBRIP
    url.endsWith("xml", true) || url.endsWith("ttml", true) -> MimeTypes.APPLICATION_TTML
    url.endsWith("ass", true) || url.endsWith("ssa", true) -> MimeTypes.TEXT_SSA
    else -> MimeTypes.APPLICATION_SUBRIP
}

/** Some extensions omit the protocol; media3 needs an absolute URL. */
private fun fixedSubtitleUrl(url: String): String =
    if (url.startsWith("//")) "https:$url" else url

/** Applies the user's subtitle appearance to a [PlayerView]'s subtitle view. */
private fun applySubtitleStyle(view: PlayerView, style: SubtitleStyle) {
    val subtitleView = view.subtitleView ?: return
    val edgeType = if (style.outline) {
        CaptionStyleCompat.EDGE_TYPE_OUTLINE
    } else {
        CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
    }
    val backgroundColor =
        if (style.background) 0x99000000.toInt() else android.graphics.Color.TRANSPARENT
    val typeface = if (style.bold) {
        Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    } else {
        Typeface.DEFAULT
    }
    subtitleView.setStyle(
        CaptionStyleCompat(
            style.textColor,
            backgroundColor,
            android.graphics.Color.TRANSPARENT,
            edgeType,
            android.graphics.Color.BLACK,
            typeface
        )
    )
    subtitleView.setApplyEmbeddedStyles(false)
    subtitleView.setApplyEmbeddedFontSizes(false)
    subtitleView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, style.fontSizeSp)
    subtitleView.setBottomPaddingFraction(0f)
}

/** Lift (dp) applied to captions while the controls are on screen. */
private const val SUBTITLE_RAISED_LIFT = 94

/**
 * Live caption position, kept outside Compose state on purpose. Reading window
 * insets in the composable body made the whole screen recompose while the system
 * bars animate, which is what made showing/hiding the controls stutter.
 */
private class SubtitleLayout {
    var elevationDp: Int = 20
    var raised: Boolean = false
}

/**
 * Places the caption view: lift it off the bottom (raising further while the
 * controls are up) and inset it from the display cutout, using the View insets
 * instead of Compose. The lift is animated so it glides instead of jumping.
 */
private fun applySubtitleLayout(view: PlayerView, layout: SubtitleLayout) {
    val subtitleView = view.subtitleView ?: return
    val insets = ViewCompat.getRootWindowInsets(view)
    val cutout = insets?.getInsets(WindowInsetsCompat.Type.displayCutout())
    val bars = insets?.getInsets(WindowInsetsCompat.Type.systemBars())
    val density = view.resources.displayMetrics.density
    val lift = layout.elevationDp * density +
        (if (layout.raised) SUBTITLE_RAISED_LIFT * density else 0f) +
        (bars?.bottom ?: 0)
    val target = -lift
    if (subtitleView.translationY != target) {
        subtitleView.animate().translationY(target).setDuration(180L).start()
    }
    // Mirror the larger side inset so centered captions stay centered even when
    // the cutout is only on one side in landscape.
    val side = maxOf(cutout?.left ?: 0, cutout?.right ?: 0)
    (subtitleView.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
        if (lp.leftMargin != side || lp.rightMargin != side) {
            lp.leftMargin = side
            lp.rightMargin = side
            subtitleView.layoutParams = lp
        }
    }
}

/**
 * [WindowInsets] that mirrors the larger horizontal inset on both sides. In
 * landscape the display cutout is only on one side, which would otherwise push
 * centered content (subtitles, transport controls) off-centre. Applied as a
 * normal insets modifier, so it still resolves at layout time and never forces a
 * recomposition.
 */
private class SymmetricHorizontalInsets(private val base: WindowInsets) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
        maxOf(
            base.getLeft(density, layoutDirection),
            base.getRight(density, layoutDirection)
        )

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
        getLeft(density, layoutDirection)

    override fun getTop(density: Density): Int = base.getTop(density)

    override fun getBottom(density: Density): Int = base.getBottom(density)
}

@Composable
private fun rememberSymmetricSafeDrawing(): WindowInsets {
    val base = WindowInsets.safeDrawing
    return remember(base) { SymmetricHorizontalInsets(base) }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        // Fixed locale: timecodes must stay ASCII in every app language.
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun speedLabel(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"

/** media3 prefixes side-loaded subtitle ids with their index ("287:…"); strip it. */
private val SubtitleIndexPrefix = Regex("^\\d+:")

private fun stripSubtitleIndex(id: String): String = id.replaceFirst(SubtitleIndexPrefix, "")

private val SUBTITLE_FORMATS = setOf("srt", "vtt", "ass", "ssa", "ttml", "dfxp", "xml")

/**
 * Host and file format of a side-loaded subtitle, shown next to the language so
 * two "Indonesian" tracks are distinguishable by where they came from instead of
 * an arbitrary number.
 */
private fun subtitleSourceDetail(raw: String): String? {
    val url = stripSubtitleIndex(raw)
    val isUri = url.startsWith("http://") || url.startsWith("https://") ||
        url.startsWith("content://") || url.startsWith("file://")
    if (!isUri) return null
    val host = if (url.startsWith("http")) {
        runCatching { java.net.URI(url).host }.getOrNull()
            ?.removePrefix("www.")
            ?.takeIf { it.isNotBlank() }
    } else {
        null
    }
    val ext = url.substringBefore('?')
        .substringAfterLast('.', "")
        .lowercase()
        .takeIf { it in SUBTITLE_FORMATS }
    return listOfNotNull(host, ext?.uppercase())
        .joinToString(" · ")
        .takeIf { it.isNotBlank() }
}

/** Stable identity for a text track, independent of the track list order. */
private fun trackKey(format: Format): String =
    stripSubtitleIndex(format.id ?: "${format.language.orEmpty()}|${format.label.orEmpty()}")

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private data class StreamVariant(
    val url: String,
    val referer: String?,
    val headers: String?,
    val source: String?,
    val type: String?
)

/**
 * A [DataSource.Factory] whose delegate can be swapped at runtime. The ExoPlayer
 * is created once and reuses this factory, so every new source still gets its own
 * headers/referer/interceptor without rebuilding the player.
 */
private class MutableDataSourceFactory(initial: DataSource.Factory) : DataSource.Factory {
    @Volatile
    var delegate: DataSource.Factory = initial
    override fun createDataSource(): DataSource = delegate.createDataSource()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    title: String,
    url: String,
    referer: String?,
    headers: String?,
    subtitles: String?,
    key: String?,
    posterUrl: String?,
    apiName: String?,
    source: String?,
    type: String?,
    resolveData: String? = null,
    detailUrl: String? = null,
    episodes: String? = null,
    episodeIndex: Int = 0,
    season: Int? = null,
    episode: Int? = null,
    year: Int? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val watchKeyValue = key ?: watchKey(apiName, title)

    // Outlives the composition, so the last progress write still lands when the
    // player is closed (a composition-scoped job would be cancelled mid-write).
    val progressScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    DisposableEffect(progressScope) {
        onDispose { progressScope.cancel() }
    }

    // Player preferences (read once; settings aren't reachable from the player).
    val doubleTapMs = remember { SettingsPrefs.doubleTapSeekMs(context) }
    val keepScreenOnPref = remember { SettingsPrefs.keepScreenOn(context) }
    val longPressEnabled = remember { SettingsPrefs.longPressSpeed(context) }
    val controlsTimeoutSec = remember { SettingsPrefs.controlsTimeoutSec(context) }
    val gestureSeekEnabled = remember { SettingsPrefs.gestureSeek(context) }
    val gestureBrightnessEnabled = remember { SettingsPrefs.gestureBrightness(context) }
    val gestureVolumeEnabled = remember { SettingsPrefs.gestureVolume(context) }
    val autoNextSource = remember { SettingsPrefs.autoPlayNextSource(context) }
    val autoNextEpisode = remember { SettingsPrefs.autoNextEpisode(context) }
    val skipIntroSeconds = remember { SettingsPrefs.skipIntroSeconds(context) }
    val skipStampsEnabled = remember { SettingsPrefs.skipStamps(context) }
    var volumeBoostDb by remember { mutableIntStateOf(SettingsPrefs.volumeBoostDb(context)) }
    LaunchedEffect(volumeBoostDb) { VolumeBoost.setGainDb(volumeBoostDb.toFloat()) }
    val defaultQuality = remember { SettingsPrefs.defaultQualityHeight(context) }
    // Which player elements to show, from Settings > Interface.
    val showPlayerSource = remember { InterfacePrefs.playerShowSource(context) }
    val showPlayerEpisode = remember { InterfacePrefs.playerShowEpisode(context) }
    val showPlayerResolution = remember { InterfacePrefs.playerShowResolution(context) }
    val showPlayerProgress = remember { InterfacePrefs.playerShowProgress(context) }
    val showPlayerChips = remember { InterfacePrefs.playerShowChips(context) }
    val playerIconsOnly = remember { InterfacePrefs.playerIconsOnly(context) }
    val showSmoothChip = remember { InterfacePrefs.playerShowSmooth(context) }
    val showPlayerTitle = remember { InterfacePrefs.playerShowTitle(context) }
    val showPlayerLock = remember { InterfacePrefs.playerShowLock(context) }
    val showPlayerSettings = remember { InterfacePrefs.playerShowMore(context) }
    // Live stats overlay: toggled here so the sheet switch applies without reopening.
    var showStatsOverlay by remember { mutableStateOf(InterfacePrefs.playerShowStats(context)) }
    // Smooth motion choices are hoisted so the player sheet, the engine and the
    // display mode lock all read the same values.
    var smoothEnabled by remember { mutableStateOf(SettingsPrefs.smoothMotion(context)) }
    var smoothCap by remember { mutableIntStateOf(SettingsPrefs.smoothMotionMaxFps(context)) }
    // Highest mode at the current resolution, and the rate this phone actually
    // held last time. "Match screen" starts at the learned rate so the panel does
    // not have to switch mode mid-playback once the phone has shown what it can do.
    val panelMax = remember { maxDisplayHz(context).roundToInt().coerceAtLeast(60) }
    val learnedFps = remember { SettingsPrefs.smoothMotionStableFps(context) }
    // A low-RAM device should not open at the panel maximum just to stutter: it
    // starts at 60 and can be raised by hand. The learned rate wins when present.
    val lowRam = remember {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.isLowRamDevice == true
    }
    val matchTarget = remember(learnedFps, panelMax, lowRam) {
        when {
            learnedFps > 0 -> minOf(learnedFps, panelMax)
            lowRam -> minOf(60, panelMax)
            else -> panelMax
        }
    }
    val initialTarget = remember(smoothCap, matchTarget, panelMax) {
        if (smoothCap != 0) minOf(smoothCap, panelMax) else matchTarget
    }
    // Session-only cap after an automatic step-down.
    var smoothAutoCap by remember { mutableIntStateOf(initialTarget) }
    LaunchedEffect(smoothCap) {
        // Read the learned rate fresh: this session may have just written a new
        // one, and switching back to Match screen should use it immediately.
        val learned = SettingsPrefs.smoothMotionStableFps(context)
        val match = if (learned > 0) minOf(learned, panelMax) else panelMax
        smoothAutoCap = if (smoothCap != 0) minOf(smoothCap, panelMax) else match
    }
    // Follows the panel's actual mode, so the readout does not lie after a switch.
    val screenHz = rememberDisplayRefreshRate(context)
    val bufferProfile = remember { SettingsPrefs.BUFFER_PROFILES[SettingsPrefs.bufferProfile(context)] }

    // The currently playing stream; swapping a source / episode replaces this.
    var variant by remember {
        mutableStateOf(StreamVariant(url, referer, headers, source, type))
    }
    var playingTitle by remember { mutableStateOf(title) }
    // Resolve-data + subtitles for the current episode (change when auto-advancing).
    var currentData by remember { mutableStateOf(resolveData) }
    var currentSubtitles by remember { mutableStateOf(subtitles) }
    val episodeList = remember { decodeEpisodes(episodes) }
    var episodeIdx by remember { mutableIntStateOf(episodeIndex.coerceAtLeast(0)) }
    // Season/episode of the current stream, for accurate subtitle search.
    val currentSubSeason = episodeList.getOrNull(episodeIdx)?.season ?: season
    val currentSubEpisode = episodeList.getOrNull(episodeIdx)?.episode ?: episode
    // Trakt scrobbling: one instance per session resolves the TMDB id once. The
    // season/episode are passed per call, so auto-next closes one scrobble and
    // opens the next without rebuilding the player.
    val scrobbler = remember(title, year, episodeList.isNotEmpty()) {
        TraktScrobbler(context, title, year, episodeList.isNotEmpty())
    }
    // Links that already failed, so "next source" doesn't loop.
    var failedUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var appliedDefaultQuality by remember { mutableStateOf(false) }
    // Position to restore after the player is recreated (source switch), if any.
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }

    // Self-heal subtitles: when a stream was resumed without any attached
    // subtitles (e.g. Continue watching), resolve them from the provider and
    // attach them so the subtitle picker is populated.
    var extraSubtitles by remember { mutableStateOf<String?>(null) }
    val effectiveSubtitles = currentSubtitles?.takeIf { it.isNotBlank() } ?: extraSubtitles
    val effectiveTracks = remember(effectiveSubtitles) { decodeSubtitles(effectiveSubtitles) }
    // Side-loaded subtitles remembered for this title (downloads, imports), so
    // they are re-attached on the next play instead of being gone.
    val savedSubtitleState = remember(watchKeyValue) {
        SubtitlePrefs.titleState(context, watchKeyValue)
    }
    var downloadedSubs by remember {
        mutableStateOf(
            savedSubtitleState?.takeIf { it.episode == currentData }
                ?.files
                // A file that is gone or not a subtitle would make media3 disable
                // the track, so it is dropped instead of re-attached.
                ?.filter { SubtitleFiles.isUsableRef(context, it.url) }
                ?.map { SubtitleFile(it.lang, it.url) }
                ?: emptyList()
        )
    }
    // The user's subtitle choice, remembered so it survives source rebuilds.
    var selectedSubtitleKey by remember { mutableStateOf<String?>(null) }
    var selectedSubtitleLabel by remember { mutableStateOf<String?>(null) }
    var selectedSubtitleLang by remember { mutableStateOf<String?>(null) }
    var subtitlesOff by remember { mutableStateOf(false) }
    // Subtitle sync screen state (CloudStream-style cue list + offset editor).
    var syncEditMs by remember { mutableStateOf(0L) }
    var syncCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var syncLoading by remember { mutableStateOf(false) }
    var syncPosition by remember { mutableLongStateOf(0L) }

    LaunchedEffect(apiName, currentData) {
        val api = apiName ?: return@LaunchedEffect
        val data = currentData?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val needSubs = currentSubtitles.isNullOrBlank()
        val collected = mutableListOf<SubtitleFile>()
        // Subscribing also warms the session so the Sources list opens instantly.
        withTimeoutOrNull(if (needSubs) 20_000 else 6_000) {
            PlaybackResolver.session(api, data).flow
                .takeWhile { it !is PlaybackEvent.Done }
                .collect { event ->
                    if (needSubs && event is PlaybackEvent.Subtitle) {
                        if (collected.none { it.url == event.file.url }) {
                            collected.add(event.file)
                            extraSubtitles = encodeSubtitles(collected)
                        }
                    }
                }
        }
    }

    val hasNextEpisode = episodeList.size > 1 && episodeIdx < episodeList.size - 1

    // Header info: for a series the season/episode and episode name are folded
    // into the title below, CloudStream style, so it is obvious what is playing.
    val currentEpisodeRef = episodeList.getOrNull(episodeIdx)
    val episodeName = currentEpisodeRef?.title
        ?.takeIf { it.isNotBlank() && it != title }

    // Header title, formatted like CloudStream: the series, then the season and
    // episode in quotes, then the episode name after a dash
    // (The Body "S1:E3" - Unholy Thought). For a film it is just the title. The
    // episode name is optional (Settings > Interface); the source, when shown,
    // goes on the line below.
    val episodeTag = when {
        currentSubSeason != null && currentSubEpisode != null ->
            "\"S$currentSubSeason:E$currentSubEpisode\""
        currentSubEpisode != null -> "${s.episodes} $currentSubEpisode"
        else -> null
    }
    val headerTitle = buildString {
        append(title)
        episodeTag?.let { append(' ').append(it) }
        if (showPlayerEpisode) {
            episodeName?.let { append(" - ").append(it) }
        }
    }
    val headerSource = source?.takeIf { it.isNotBlank() && showPlayerSource }

    // Mirror CloudStream: app OkHttp client (+provider interceptor), real UA.
    val dataSourceFactory = remember(variant) {
        val link = runCatching {
            @Suppress("DEPRECATION")
            ExtractorLink(
                source = variant.source ?: "Bitstream",
                name = title,
                url = variant.url,
                referer = variant.referer ?: "",
                quality = 0,
                headers = decodeHeaders(variant.headers),
                type = when (variant.type) {
                    "M3U8" -> ExtractorLinkType.M3U8
                    "DASH" -> ExtractorLinkType.DASH
                    else -> ExtractorLinkType.VIDEO
                }
            )
        }.getOrNull()

        val interceptor = runCatching {
            apiName?.let { APIHolder.getApiFromNameNull(it)?.getVideoInterceptor(link!!) }
        }.getOrNull()

        val client = if (interceptor != null) {
            app.baseClient.newBuilder().addInterceptor(interceptor).build()
        } else {
            app.baseClient
        }

        val userAgent = decodeHeaders(variant.headers).entries
            .firstOrNull { it.key.equals("User-Agent", true) }?.value ?: USER_AGENT

        val props = decodeHeaders(variant.headers).toMutableMap()
        variant.referer?.takeIf { it.isNotBlank() }?.let { ref ->
            if (props.keys.none { it.equals("referer", true) }) props["referer"] = ref
        }

        OkHttpDataSource.Factory(client).setUserAgent(userAgent).apply {
            if (props.isNotEmpty()) setDefaultRequestProperties(props)
        }.let { DefaultDataSource.Factory(context, it) }
    }

    // The player is created once and kept alive; each new source is applied as a
    // new media item (like CloudStream). Recreating the ExoPlayer per source left
    // the PlayerView bound to a released player, which showed as "audio plays but
    // the video is frozen". The factory below still swaps in the current source's
    // headers/referer/interceptor on every (re)load, and the whole chain runs
    // through the offline cache so a downloaded URL plays from disk.
    val liveDataSourceFactory = remember { MutableDataSourceFactory(dataSourceFactory) }
    liveDataSourceFactory.delegate = OfflineStore.readThroughFactory(context, dataSourceFactory)

    val subStyleState = remember { mutableStateOf(SubtitlePrefs.style(context)) }
    val subOffsetState = remember(watchKeyValue) {
        mutableLongStateOf(SubtitlePrefs.offsetMs(context, watchKeyValue))
    }

    val subtitleParserFactory = remember {
        // The delay is applied when rendering (see the subtitle overlay below),
        // which keeps it live and needs no re-parse. The parser is only kept to
        // apply the uppercase transform to embedded tracks.
        SubtitleParserFactoryImpl(
            offsetMs = { 0L },
            uppercase = { subStyleState.value.uppercase }
        )
    }

    val allSubtitleTracks = remember(effectiveTracks, downloadedSubs) {
        // The provider list and the download list can both contain the same URL;
        // one entry per URL is enough and keeps the picker free of exact copies.
        (effectiveTracks + downloadedSubs.map { SubtitleTrack(it.url, it.lang, it.langTag) })
            .distinctBy { it.url }
    }

    val mediaItem = remember(variant, effectiveSubtitles, downloadedSubs) {
        val subs = allSubtitleTracks.mapIndexedNotNull { index, track ->
            runCatching {
                val fixed = fixedSubtitleUrl(track.url)
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(fixed))
                    .setId(track.url)
                    .setMimeType(mimeForSubtitle(fixed))
                    .setLanguage(track.langTag ?: track.lang.takeIf { it.isNotBlank() })
                    .setLabel(subtitleDisplayLabel(track, index))
                    .build()
            }.getOrNull()
        }
        MediaItem.Builder()
            .setUri(variant.url)
            .apply { mimeForType(variant.type)?.let { setMimeType(it) } }
            // The media id only tracks things that change the source itself
            // (stream, subtitle list, downloads). Timing/style changes are applied
            // by re-parsing the text track, so they never reload the video.
            .setMediaId(
                "${variant.url}|${effectiveSubtitles.orEmpty().hashCode()}|${downloadedSubs.hashCode()}"
            )
            .setSubtitleConfigurations(subs)
            .build()
    }

    val exo = remember {
        ExoPlayer.Builder(context)
            .setRenderersFactory(BoostRenderersFactory(context))
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(liveDataSourceFactory)
                    .setSubtitleParserFactory(subtitleParserFactory)
            )
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        bufferProfile[0],
                        bufferProfile[1],
                        bufferProfile[2],
                        bufferProfile[3]
                    )
                    .build()
            )
            .setHandleAudioBecomingNoisy(true)
            // Keep decoding with the screen off and hold audio focus like a media
            // app, so playback continues instead of pausing when the display sleeps
            // or another app briefly takes over the audio output.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
    }

    // Optional GPU frame interpolation. Media3 decides on the first prepare whether
    // video goes through an effect pipeline, so it has to be installed before that.
    // A GPU without the required features leaves this null and playback is normal.
    val smoothMotion = remember(exo) {
        runCatching {
            if (SmoothMotion.isSupported(context)) {
                SmoothMotion.install(
                    exo,
                    context,
                    SmoothMotionConfig(
                        enabled = smoothEnabled,
                        maxFps = initialTarget
                    )
                )
            } else {
                null
            }
        }.getOrNull()
    }

    // Ask the panel to run in a mode that matches the engine's output. Without
    // this a 120 Hz phone can stay at 90 or 60 and the output beats against the
    // panel, which is exactly the periodic hitch the user feels.
    LaunchedEffect(smoothEnabled, smoothCap, smoothAutoCap, activity) {
        val maxHz = maxDisplayHz(context)
        val target = when {
            !smoothEnabled -> 0f
            smoothAutoCap == 0 -> maxHz
            else -> minOf(smoothAutoCap.toFloat(), maxHz)
        }
        applyPreferredMode(activity, target)
    }
    // A mid-range GPU can choke above 60. Step the target down quickly and
    // quietly instead of letting the engine hit its drop guard and pause: 120 ->
    // 90 -> 60, then stop interpolating for this video when even 60 cannot hold.
    // Stopping beats showing dropped frames, and the rate that held is remembered
    // so the next video starts there instead of stuttering for a few seconds.
    // The panel follows through autoCap, so its mode and the output stay aligned.
    LaunchedEffect(smoothMotion, smoothEnabled, smoothCap) {
        val motion = smoothMotion ?: return@LaunchedEffect
        if (!smoothEnabled) return@LaunchedEffect
        val control = motion.control
        val fallbackOff = SettingsPrefs.smoothMotionFallbackOff(context)

        fun applyTarget(next: Int) {
            smoothAutoCap = next
            motion.maxFps = next
            SettingsPrefs.setSmoothMotionStableFps(context, next)
        }

        var low = 0
        var cooldown = 0
        var prevEmitted = control.emitted
        var prevAt = SystemClock.elapsedRealtime()
        var lastPosition = exo.currentPosition
        while (true) {
            delay(500)
            if (cooldown > 0) {
                cooldown--
                low = 0
                prevEmitted = control.emitted
                prevAt = SystemClock.elapsedRealtime()
                continue
            }
            val now = SystemClock.elapsedRealtime()
            val emitted = control.emitted
            val frames = emitted - prevEmitted
            val dt = (now - prevAt).coerceAtLeast(1L)
            prevEmitted = emitted
            prevAt = now
            val position = exo.currentPosition
            val jumped = abs(position - lastPosition) > 1_500L
            lastPosition = position
            // A seek, a new track or a pause is not a slow phone.
            if (jumped || !control.active || !exo.isPlaying) {
                low = 0
                continue
            }
            val target = control.targetFps
            val out = control.outputFps
            // The engine's one-second average, or our own half-second window. The
            // short window catches a burst of late frames that the average hides.
            val measured = frames * 1_000L / dt
            val floor = (target * 0.9f).roundToInt().toLong()
            // Only judge once the engine reports a rate; before that the window
            // still holds pass-through frames and would look slow.
            val slow = out > 0 && (out < target - 5 || measured < floor)
            if (!slow) {
                low = 0
                continue
            }
            low++
            // 1.5 s above 60; 3 s at 60, where the only step left is turning it off.
            val needed = if (target > 60) 3 else 6
            if (low < needed) continue
            low = 0
            when {
                target > 90 -> {
                    applyTarget(90)
                    cooldown = 8
                    Toast.makeText(context, s.extra2.smAutoStepDown(90), Toast.LENGTH_SHORT).show()
                }
                target > 60 -> {
                    applyTarget(60)
                    cooldown = 8
                    Toast.makeText(context, s.extra2.smAutoStepDown(60), Toast.LENGTH_SHORT).show()
                }
                fallbackOff -> {
                    // Session-only: the stored switch stays on, so the next video
                    // gets a fresh chance at whatever rate is learned now.
                    smoothEnabled = false
                    motion.enabled = false
                    SettingsPrefs.setSmoothMotionStableFps(context, 60)
                    Toast.makeText(context, s.extra2.smAutoOff, Toast.LENGTH_SHORT).show()
                    return@LaunchedEffect
                }
                else -> {
                    // Staying at 60 on purpose: wait before judging again.
                    cooldown = 40
                }
            }
        }
    }
    DisposableEffect(activity) {
        onDispose { applyPreferredMode(activity, 0f) }
    }

    // Status and counters are collected inside the small composables that show
    // them (the chip, the telemetry overlay, the sheet), so a 500 ms stats tick
    // does not recompose the whole player.

    // The initial media item waits for the effect to be installed; later changes are
    // handled by the mediaItem effect below.
    LaunchedEffect(exo) {
        exo.setMediaItem(mediaItem)
        exo.setPlaybackSpeed(SettingsPrefs.playbackSpeed(context))
        exo.prepare()
        exo.playWhenReady = true
    }

    // Lock-screen / notification controls. The platform session is claimed here
    // so the media template and headset buttons drive this player.
    val playbackNotification = remember(exo) {
        PlaybackNotification(context, exo) { playingTitle }
    }
    DisposableEffect(playbackNotification) {
        onDispose { playbackNotification.release() }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Swap the media item on the same player: source switch, next episode, or a
    // subtitle/sync/uppercase change. The position is preserved (`pendingSeekMs`)
    // or reset to 0 for a new episode.
    LaunchedEffect(mediaItem) {
        if (exo.currentMediaItem?.mediaId != mediaItem.mediaId) {
            AppLog.d("Subtitles", "media item swap, subtitles=${mediaItem.localConfiguration?.subtitleConfigurations?.size}")
            val wasPlaying = exo.playWhenReady
            // During an episode switch the subtitle list is cleared before the new
            // source resolves, so the media id changes while the old source is still
            // loaded. Only a real source change may consume `pendingSeekMs`; a
            // same-source subtitle refresh must keep the current position.
            val sameSource = exo.currentMediaItem?.localConfiguration?.uri ==
                mediaItem.localConfiguration?.uri
            val target = if (sameSource) {
                exo.currentPosition.coerceAtLeast(0L)
            } else {
                val seek = pendingSeekMs ?: exo.currentPosition.coerceAtLeast(0L)
                pendingSeekMs = null
                seek
            }
            exo.setMediaItem(mediaItem, target)
            exo.prepare()
            exo.playWhenReady = wasPlaying
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    // First-run gesture guide. Shown once per install, then never again.
    var showGestureHints by remember {
        mutableStateOf(!SettingsPrefs.gestureHintsSeen(context))
    }
    LaunchedEffect(showGestureHints) {
        if (showGestureHints) {
            delay(8_000)
            showGestureHints = false
            SettingsPrefs.setGestureHintsSeen(context, true)
        }
    }
    var speedIndex by remember {
        mutableIntStateOf(
            SPEEDS.indexOfFirst { it == SettingsPrefs.playbackSpeed(context) }
                .takeIf { it >= 0 } ?: SPEEDS.indexOf(1.0f)
        )
    }
    var aspectIndex by remember { mutableIntStateOf(0) }
    var trackInfo by remember { mutableStateOf<Tracks?>(null) }
    // Community intro/recap/credits timestamps (TheIntroDB) for the skip buttons.
    var skipStamps by remember { mutableStateOf<List<SkipStamps.Stamp>>(emptyList()) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSyncSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleStyleSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showImportLinkSheet by remember { mutableStateOf(false) }
    var importLink by remember { mutableStateOf("") }
    var showEpisodeSheet by remember { mutableStateOf(false) }
    var showBoostSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSmoothSheet by remember { mutableStateOf(false) }
    // Any picker/sheet open. While one is open the player gestures are disabled
    // and Back closes the sheet instead of leaving the player.
    val anySheetOpen = showSubtitleSheet || showSourceSheet || showQualitySheet ||
        showSpeedSheet || showSyncSheet || showAudioSheet || showSubtitleStyleSheet ||
        showDownloadSheet || showImportLinkSheet || showEpisodeSheet ||
        showBoostSheet || showSleepSheet || showSettingsSheet || showSmoothSheet
    // Sleep timer: ms still left to play before pausing. 0 = off.
    var sleepRemainingMs by remember { mutableLongStateOf(0L) }
    // True = stop when the current episode finishes instead of a fixed countdown.
    var sleepEndOfEpisode by remember { mutableStateOf(false) }
    // Bumped whenever the timer is set, so the countdown effect restarts without
    // keying on sleepRemainingMs (which recomposed the whole player every second).
    var sleepEpoch by remember { mutableIntStateOf(0) }
    // Live download state for the current source URL. `state` mirrors media3's
    // Download state; `percent` is only meaningful while it is downloading.
    var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }
    var downloadPercent by remember { mutableIntStateOf(0) }
    DisposableEffect(variant.url) {
        val url = variant.url
        val listener = OfflineStore.observe(context, url) { state, percent ->
            downloadState = state
            downloadPercent = percent
        }
        // Snapshot the current index once so the chip is right before the first
        // listener callback arrives.
        OfflineStore.listDownloads(context)
            .firstOrNull { it.url == OfflineStore.cacheKey(url) }
            ?.let { row ->
                downloadState = row.state
                downloadPercent = row.percent
            }
        onDispose { OfflineStore.unobserve(context, listener) }
    }

    // Load TheIntroDB timestamps for the current title/episode (best effort).
    LaunchedEffect(skipStampsEnabled, title, currentSubSeason, currentSubEpisode) {
        if (!skipStampsEnabled) {
            skipStamps = emptyList()
            return@LaunchedEffect
        }
        val isTv = episodeList.isNotEmpty()
        val id = TmdbMeta.tmdbId(title, year, isTv) ?: return@LaunchedEffect
        skipStamps = SkipStamps.load(id, isTv, currentSubSeason, currentSubEpisode)
    }

    var sourceLinks by remember { mutableStateOf<List<ExtractorLink>>(emptyList()) }
    var sourcesLoading by remember { mutableStateOf(false) }
    var sourceJob by remember { mutableStateOf<Job?>(null) }
    var maxHeight by remember { mutableIntStateOf(0) }
    var videoSize by remember { mutableStateOf<VideoSize?>(null) }
    // With an interpolation effect installed the player reports videoSize 0x0, so
    // the resolution badge falls back to the selected video track's format.
    var trackVideoSize by remember { mutableStateOf<VideoSize?>(null) }
    var controlsEpoch by remember { mutableIntStateOf(0) }
    var seekFlash by remember { mutableStateOf<String?>(null) }
    // Resume hint shown briefly after restoring the saved position.
    var resumeCardPosition by remember { mutableStateOf<Long?>(null) }
    // Countdown (seconds) to the next episode; null when not counting.
    var nextCountdown by remember { mutableStateOf<Int?>(null) }
    // Set when the user dismisses the auto-next card for the current episode.
    var autoNextCancelled by remember { mutableStateOf(false) }

    fun bumpControls() {
        controlsVisible = true
        controlsEpoch++
    }

    val subStyle = subStyleState.value
    val subOffset = subOffsetState.longValue

    // The delay is applied at render time, so no re-parse is needed here.
    fun updateStyle(style: SubtitleStyle) {
        subStyleState.value = style
        SubtitlePrefs.saveStyle(context, style)
    }

    fun updateOffset(ms: Long) {
        val clamped = ms.coerceIn(-30_000L, 30_000L)
        subOffsetState.longValue = clamped
        SubtitlePrefs.saveOffset(context, watchKeyValue, clamped)
    }

    // Pause while a picker/settings sheet is open, then resume when it closes.
    // [sheetPauseHeld] keeps the pause across chained sheets (subtitle -> style,
    // subtitle -> sync) so the original play state is restored only when the last
    // one closes.
    var resumeAfterSheet by remember { mutableStateOf(false) }
    var sheetPauseHeld by remember { mutableStateOf(false) }

    fun pauseForSheet() {
        if (sheetPauseHeld) return
        sheetPauseHeld = true
        resumeAfterSheet = exo.isPlaying
        if (resumeAfterSheet) runCatching { exo.pause() }
    }

    fun resumeAfterSheetIfNeeded() {
        sheetPauseHeld = false
        if (resumeAfterSheet) runCatching { exo.play() }
        resumeAfterSheet = false
    }

    // ---- Gesture / HUD state ----
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var locked by remember { mutableStateOf(false) }
    // The unlock pill only appears for a moment (on lock, or on a tap while
    // locked) so it never sits over the video.
    var lockHintEpoch by remember { mutableIntStateOf(0) }
    var lockHintVisible by remember { mutableStateOf(false) }
    LaunchedEffect(lockHintEpoch) {
        if (lockHintEpoch > 0) {
            lockHintVisible = true
            delay(2500)
            lockHintVisible = false
        }
    }
    var speedBoost by remember { mutableStateOf(false) }
    var hudBrightness by remember { mutableFloatStateOf(-1f) }
    var hudVolume by remember { mutableFloatStateOf(-1f) }
    // Pinch to zoom: 1 = fit, up to 3x. Reset back to 1 when the pinch ends near
    // the bottom, so it can never get stuck slightly zoomed.
    var videoZoom by remember { mutableFloatStateOf(1f) }
    var hudZoom by remember { mutableFloatStateOf(-1f) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    val lastTapMs = remember { mutableLongStateOf(0L) }

    fun applyBrightness(delta: Float) {
        val window = activity?.window ?: return
        val current = window.attributes.screenBrightness.takeIf { it >= 0f } ?: 0.5f
        val next = (current + delta).coerceIn(0.02f, 1f)
        window.attributes = window.attributes.apply { screenBrightness = next }
        hudBrightness = next
    }

    fun currentVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    fun setVolumeLevel(level: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (level * max).roundToInt().coerceIn(0, max)
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        hudVolume = target.toFloat() / max
    }

    fun startSpeedBoost() {
        if (!speedBoost) {
            speedBoost = true
            runCatching { exo.setPlaybackSpeed(2f) }
        }
    }

    fun stopSpeedBoost() {
        if (speedBoost) {
            speedBoost = false
            runCatching { exo.setPlaybackSpeed(SPEEDS[speedIndex]) }
        }
    }

    /** CloudStream-style tap zones: sides seek ±10s, center toggles play/pause. */
    fun handleTap(x: Float, width: Int) {
        // While locked, a tap only reveals the unlock hint for a moment.
        if (locked) {
            lockHintEpoch++
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastTapMs.longValue < 260L) {
            lastTapMs.longValue = 0L
            val fraction = x / width.coerceAtLeast(1)
            val secs = doubleTapMs / 1000
            when {
                fraction < 0.35f -> {
                    val target = (exo.currentPosition - doubleTapMs).coerceAtLeast(0)
                    exo.seekTo(target)
                    seekFlash = "−${secs}s"
                }
                fraction > 0.65f -> {
                    val raw = exo.currentPosition + doubleTapMs
                    // Unknown durations (live streams) report TIME_UNSET, which is
                    // negative. Clamping to it used to send the seek to 0.
                    val target = if (exo.duration > 0) raw.coerceAtMost(exo.duration) else raw
                    exo.seekTo(target)
                    seekFlash = "+${secs}s"
                }
                else -> if (exo.isPlaying) exo.pause() else exo.play()
            }
        } else {
            lastTapMs.longValue = now
            val token = now
            scope.launch {
                delay(260)
                if (lastTapMs.longValue == token) {
                    controlsVisible = !controlsVisible
                    controlsEpoch++
                }
            }
        }
    }

    fun switchVariant(link: ExtractorLink) {
        playbackError = null
        buffering = true
        showSourceSheet = false
        // Opening the source sheet paused playback. Remember that here: the swap
        // effect only restores playWhenReady, so without this the new stream would
        // load and sit paused. Error-driven switches have nothing held.
        val resume = resumeAfterSheet
        resumeAfterSheet = false
        sheetPauseHeld = false
        failedUrls = failedUrls + variant.url
        pendingSeekMs = exo.currentPosition
        variant = StreamVariant(
            url = link.url,
            referer = link.referer?.takeIf { it.isNotBlank() },
            headers = encodeHeaders(link.getAllHeaders()),
            source = link.source.takeIf { it.isNotBlank() },
            type = when {
                link.isM3u8 -> "M3U8"
                link.isDash -> "DASH"
                else -> "VIDEO"
            }
        )
        if (resume) runCatching { exo.play() }
    }

    fun loadSources(reload: Boolean) {
        val data = currentData
        if (apiName == null || data.isNullOrBlank()) {
            sourceLinks = emptyList()
            sourcesLoading = false
            return
        }
        sourcesLoading = true
        val session = if (reload) PlaybackResolver.reload(apiName, data)
        else PlaybackResolver.session(apiName, data)
        sourceLinks = session.links.distinctBy { it.url }
        sourceJob?.cancel()
        sourceJob = scope.launch {
            session.flow
                .takeWhile { it !is PlaybackEvent.Done }
                .collect { event ->
                    if (event is PlaybackEvent.Link && sourceLinks.none { it.url == event.link.url }) {
                        sourceLinks = sourceLinks + event.link
                    }
                }
            sourcesLoading = false
        }
    }

    fun nextUntriedSource(): ExtractorLink? {
        val tried = failedUrls + variant.url
        return sourceLinks.firstOrNull { it.url !in tried }
    }

    /** Retry the current stream from the same URL (e.g. a transient network error). */
    fun retryPlayback() {
        playbackError = null
        buffering = true
        runCatching {
            val at = exo.currentPosition
            exo.prepare()
            if (at > 0) exo.seekTo(at)
        }
    }

    /** Move to another resolved source, or open the picker when none is known yet. */
    fun tryAnotherSource() {
        playbackError = null
        val known = nextUntriedSource()
        if (known != null) {
            switchVariant(known)
            return
        }
        if (apiName != null && !currentData.isNullOrBlank()) {
            loadSources(reload = true)
            showSourceSheet = true
        }
    }

    /** Switch to the episode at [index] in the queued list (next, or a pick). */
    fun playEpisode(index: Int) {
        val api = apiName ?: return
        val next = episodeList.getOrNull(index) ?: return
        episodeIdx = index
        playingTitle = next.title
        currentData = next.data
        currentSubtitles = null
        extraSubtitles = null
        downloadedSubs = emptyList()
        // A new episode must not inherit the previous one's side-loaded track: the
        // stale key would keep drawing the old file and block auto-select.
        selectedSubtitleKey = null
        selectedSubtitleLabel = null
        selectedSubtitleLang = null
        syncCues = emptyList()
        failedUrls = emptySet()
        appliedDefaultQuality = false
        pendingSeekMs = 0L
        maxHeight = 0
        // The quality cap is player-level, so it has to be dropped explicitly or
        // the new episode stays at the old height while the chip reads "Auto".
        runCatching {
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .build()
        }
        playbackError = null
        buffering = true
        resumeAfterSheet = false
        sheetPauseHeld = false
        scope.launch {
            val link = PlaybackResolver.firstLink(api, next.data)
            if (link == null) {
                playbackError = s.noPlayableLink
                buffering = false
            } else {
                variant = StreamVariant(
                    url = link.url,
                    referer = link.referer?.takeIf { it.isNotBlank() },
                    headers = encodeHeaders(link.getAllHeaders()),
                    source = link.source.takeIf { it.isNotBlank() },
                    type = when {
                        link.isM3u8 -> "M3U8"
                        link.isDash -> "DASH"
                        else -> "VIDEO"
                    }
                )
            }
        }
    }

    /** Auto-advance to the next episode in the queued list. */
    fun playNextEpisode() = playEpisode(episodeIdx + 1)

    // Auto-rotate for playback. The default forces landscape, like CloudStream;
    // the user can instead follow the device or lock to portrait.
    val orientationPref = remember { SettingsPrefs.orientation(context) }
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        val target = when (orientationPref) {
            0 -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        activity?.requestedOrientation = target
        onDispose {
            activity?.requestedOrientation =
                previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // The sync screen is a left/right layout, so force landscape while it is open
    // (the player already defaults to landscape) and restore the choice on close.
    DisposableEffect(showSyncSheet) {
        val act = activity
        if (showSyncSheet && act != null) {
            val previous = act.requestedOrientation
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose {
                act.requestedOrientation =
                    previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        } else {
            onDispose { }
        }
    }

    // Let the video use the notch/cutout area while the player is open, like
    // CloudStream. Without this the system can letterbox the screen around the
    // cutout. The controls and subtitles still keep clear of it through the safe
    // drawing insets.
    DisposableEffect(activity) {
        val window = activity?.window
        // The field itself does not exist below Android 9, so even reading it must
        // stay behind the version check.
        val previous = if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode
        } else null
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        onDispose {
            if (window != null && previous != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = previous
                }
            }
        }
    }

    // Restore the app window's original brightness when leaving the player.
    val originalBrightness = remember {
        activity?.window?.attributes?.screenBrightness ?: -1f
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply {
                    screenBrightness = originalBrightness
                }
            }
        }
    }

    // Immersive for the whole session: the system bars stay hidden and are only
    // revealed transiently by a swipe. Tying them to the controls meant every tap
    // animated the status/nav bars and churned the window insets for hundreds of
    // milliseconds, which read as a shutter and forced the whole overlay to
    // relayout on each frame of that animation.
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity?.window?.let {
                WindowCompat.getInsetsController(it, it.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Engine.note("Player error: ${error.errorCodeName} ${error.message} @ $url")
                val next = if (autoNextSource) nextUntriedSource() else null
                if (next != null) {
                    buffering = true
                    switchVariant(next)
                } else {
                    playbackError = "${error.errorCodeName}: ${error.message}"
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    scrobbler.noteProgress(100f)
                    scrobbler.stopAsync()
                }
                // "Sleep until the episode ends" wins over auto-next: the user asked
                // the player to stop here, so advancing would defeat the timer.
                if (state == Player.STATE_ENDED && sleepEndOfEpisode) {
                    sleepEndOfEpisode = false
                    runCatching { exo.pause() }
                } else if (state == Player.STATE_ENDED && autoNextEpisode &&
                    episodeList.size > 1 && episodeIdx < episodeList.size - 1 &&
                    !autoNextCancelled
                ) {
                    // Computed here on purpose: this listener is created once, so
                    // a captured hasNextEpisode kept the answer for the first episode.
                    playNextEpisode()
                }
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }

            override fun onTracksChanged(tracks: Tracks) {
                trackInfo = tracks
                trackVideoSize = tracks.groups
                    .firstOrNull { it.type == C.TRACK_TYPE_VIDEO }
                    ?.let { group ->
                        (0 until group.length)
                            .firstOrNull { group.isTrackSelected(it) }
                            ?.let { index -> group.getTrackFormat(index) }
                            ?.takeIf { it.width > 0 && it.height > 0 }
                            ?.let { VideoSize(it.width, it.height) }
                    }
            }
        }
        exo.addListener(listener)
        onDispose { exo.removeListener(listener) }
    }

    LaunchedEffect(exo) {
        val pending = pendingSeekMs
        if (pending != null) {
            pendingSeekMs = null
            if (pending > 0) exo.seekTo(pending)
        } else if (SettingsPrefs.resume(context)) {
            val saved = WatchStore.get(context, watchKeyValue)
            // Only restore when the saved entry is for the same episode, otherwise
            // picking another episode would jump to the previous one's position.
            val sameEpisode = saved != null && if (saved.episode != null || currentSubEpisode != null) {
                saved.season == currentSubSeason && saved.episode == currentSubEpisode
            } else {
                saved.episodeIndex == episodeIdx
            }
            if (saved != null && sameEpisode && !saved.isFinished && saved.positionMs > 5_000) {
                exo.seekTo(saved.positionMs)
                // Offer a "start over" only when the jump is meaningful.
                if (saved.positionMs > 30_000) resumeCardPosition = saved.positionMs
            }
        }
    }

    // Hide the resume hint after a few seconds.
    LaunchedEffect(resumeCardPosition) {
        if (resumeCardPosition != null) {
            delay(8_000)
            resumeCardPosition = null
        }
    }

    LaunchedEffect(exo) {
        while (true) {
            val playing = exo.isPlaying
            isPlaying = playing
            val position = exo.currentPosition.coerceAtLeast(0L)
            playbackNotification.sync(playing, position)
            val duration = exo.duration
            if (duration > 0) scrobbler.noteProgress(position * 100f / duration)
            delay(400)
        }
    }

    // Trakt: mirror play/pause for the current episode. The effect re-runs when
    // the episode changes, which is what closes the previous scrobble.
    LaunchedEffect(scrobbler, isPlaying, currentSubSeason, currentSubEpisode) {
        scrobbler.onPlayState(isPlaying, currentSubSeason, currentSubEpisode)
    }

    // Warm the next episode's links once the current one is nearly over, so
    // "Next episode" starts from the cache instead of resolving on tap. Keyed on
    // the episode so a manual jump restarts the countdown.
    LaunchedEffect(exo, episodeIdx, currentData) {
        val api = apiName
        val next = episodeList.getOrNull(episodeIdx + 1)
        if (!autoNextEpisode || api == null || next == null) return@LaunchedEffect
        while (true) {
            val duration = exo.duration
            val position = exo.currentPosition
            if (duration > 0 && position > 0 && duration - position <= 120_000L) {
                PlaybackResolver.prefetch(api, next.data)
                break
            }
            delay(2_000)
        }
    }

    // Reset the auto-next dismissal whenever the episode changes.
    LaunchedEffect(episodeIdx, currentData) {
        autoNextCancelled = false
        nextCountdown = null
    }

    // Countdown to the next episode for the last stretch of the current one. The
    // actual advance still happens on STATE_ENDED; this only drives the card.
    LaunchedEffect(exo, episodeIdx, currentData, autoNextEpisode, autoNextCancelled) {
        nextCountdown = null
        if (!autoNextEpisode || !hasNextEpisode || autoNextCancelled) return@LaunchedEffect
        while (true) {
            val duration = exo.duration
            val position = exo.currentPosition
            if (duration > 0 && position > 0) {
                val remainingMs = duration - position
                nextCountdown = if (remainingMs in 0L..15_000L) {
                    ((remainingMs + 999L) / 1000L).toInt()
                } else {
                    null
                }
            }
            delay(500)
        }
    }

    LaunchedEffect(exo) {
        trackInfo = exo.currentTracks
    }

    // Subtitle tracks exposed by the current media (side-loaded + embedded),
    // deduped by their visible label like CloudStream does.
    val textGroups = remember(trackInfo) {
        trackInfo?.groups?.filter { it.type == C.TRACK_TYPE_TEXT } ?: emptyList()
    }
    val subtitleEntries = remember(textGroups) {
        buildList {
            textGroups.forEach { group ->
                for (trackIndex in 0 until group.length) {
                    val format = group.getTrackFormat(trackIndex)
                    val label = format.label ?: format.language ?: "Subtitle ${size + 1}"
                    add(
                        SubtitleEntry(
                            key = trackKey(format),
                            label = label,
                            lang = format.language,
                            selected = group.isSelected && group.isTrackSelected(trackIndex)
                        )
                    )
                }
            }
        }.distinctBy { it.key }
    }

    // Which text tracks are side-loaded (ours) versus embedded in the stream, so
    // the picker can label them clearly.
    val sideLoadedKeys = remember(allSubtitleTracks) {
        allSubtitleTracks.map { stripSubtitleIndex(it.url) }.toSet()
    }
    val downloadedKeys = remember(downloadedSubs) {
        downloadedSubs.map { stripSubtitleIndex(it.url) }.toSet()
    }
    fun subtitleKind(key: String): String {
        val k = stripSubtitleIndex(key)
        return when {
            k in downloadedKeys -> s.extra.subtitleKindDownloaded
            k in sideLoadedKeys -> s.extra.subtitleKindExternal
            else -> s.extra.subtitleKindEmbedded
        }
    }

    val activeSubtitle = subtitleEntries.firstOrNull { it.selected }?.label
        ?: selectedSubtitleLabel?.takeIf { !subtitlesOff && selectedSubtitleKey != null }

    // Select by a stable key (not by list index), so a re-prepare that rebuilds
    // the track groups can't point the override at the wrong/old track. Signed
    // provider subtitle URLs change on every re-prepare, so if the exact key is
    // gone we fall back to the label, then the language.
    fun applySubtitleOverride(key: String, label: String?, lang: String?): Boolean {
        var found: Tracks.Group? = null
        var foundIndex = -1
        fun scan(pred: (Format) -> Boolean) {
            if (found != null) return
            for (group in textGroups) {
                for (i in 0 until group.length) {
                    if (pred(group.getTrackFormat(i))) {
                        found = group
                        foundIndex = i
                        return
                    }
                }
            }
        }

        scan { trackKey(it) == key }
        if (label != null) scan { (it.label ?: "").trim().equals(label.trim(), ignoreCase = true) }
        if (lang != null) scan { it.language != null && it.language.equals(lang, true) }

        val group = found ?: return false
        val i = foundIndex
        // Keep the stored key in sync so the next apply matches directly.
        val newKey = trackKey(group.getTrackFormat(i))
        if (newKey != key) selectedSubtitleKey = newKey
        if (group.isSelected && group.isTrackSelected(i)) return true
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
            .build()
        return true
    }

    fun applySubtitleDisabled() {
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
    }

    // Remember the choice (and the side-loaded files) for this title, so the next
    // play restores it. Auto-selected tracks do not persist: they are recomputed
    // from the device language whenever the user has not chosen one.
    fun persistSubtitleState() {
        SubtitlePrefs.saveTitleState(
            context,
            watchKeyValue,
            SubtitleTitleState(
                off = subtitlesOff,
                key = selectedSubtitleKey,
                label = selectedSubtitleLabel,
                lang = selectedSubtitleLang,
                episode = currentData,
                files = downloadedSubs.map { SubtitleFileRef(it.url, it.lang) }
            )
        )
    }

    fun chooseSubtitle(
        key: String,
        label: String,
        lang: String? = null,
        persist: Boolean = true
    ) {
        subtitlesOff = false
        selectedSubtitleKey = key
        selectedSubtitleLabel = label
        selectedSubtitleLang = lang
        val applied = applySubtitleOverride(key, label, lang)
        if (persist) persistSubtitleState()
        AppLog.i("Subtitles", "Selected '$label' key=$key (${if (applied) "applied" else "pending"})")
    }

    fun disableSubtitles(persist: Boolean = true) {
        subtitlesOff = true
        selectedSubtitleKey = null
        selectedSubtitleLabel = null
        selectedSubtitleLang = null
        applySubtitleDisabled()
        if (persist) persistSubtitleState()
    }

    // Import an external subtitle from a local file (copied into the same cache
    // folder the online downloads use) or from a pasted link, without touching the
    // existing provider / OpenSubtitles paths.
    val subtitleImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            // The file picker was dismissed without a file: the sheet is already
            // closed, so let playback continue instead of leaving it paused.
            resumeAfterSheetIfNeeded()
            return@rememberLauncherForActivityResult
        }
        val copied = runCatching {
            // Keep the file's own format: naming every import ".srt" made media3
            // parse a VTT/ASS body with the SubRip parser (no cues) and the startup
            // cache sanitize then deleted it as a mismatch. Detect the format from
            // the payload and write it with the matching extension.
            val dir = SubtitleFiles.dir(context)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("no input stream")
            val ext = SubtitleFiles.extensionFor(String(bytes, Charsets.UTF_8))
                ?: error("not a subtitle")
            val file = File(dir, "imported_${System.currentTimeMillis()}.$ext")
            file.writeBytes(bytes)
            SubtitleFiles.prune(context)
            file
        }.getOrNull()
        if (copied == null) {
            Toast.makeText(context, s.extra.subtitleImportFailed, Toast.LENGTH_SHORT).show()
            resumeAfterSheetIfNeeded()
            return@rememberLauncherForActivityResult
        }
        val url = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copied).toString()
        }.getOrElse { Uri.fromFile(copied).toString() }
        downloadedSubs = downloadedSubs + SubtitleFile(s.extra.subtitleImported, url)
        chooseSubtitle(url, s.extra.subtitleImported, null)
        resumeAfterSheetIfNeeded()
    }

    fun importSubtitleLink(raw: String) {
        val link = raw.trim()
        if (link.isBlank()) return
        downloadedSubs = downloadedSubs + SubtitleFile(s.extra.subtitleImported, link)
        chooseSubtitle(link, s.extra.subtitleImported, null)
        resumeAfterSheetIfNeeded()
    }

    // Re-assert the choice whenever the tracks are rebuilt (sync/uppercase
    // change, source switch, download, re-prepare). This is what stops the
    // "subtitle selected but not showing" case: the override is re-applied
    // instead of silently pointing at a discarded track group.
    LaunchedEffect(trackInfo, selectedSubtitleKey, selectedSubtitleLabel, selectedSubtitleLang, subtitlesOff) {
        when {
            subtitlesOff -> applySubtitleDisabled()
            selectedSubtitleKey != null -> {
                val key = selectedSubtitleKey!!
                if (!applySubtitleOverride(key, selectedSubtitleLabel, selectedSubtitleLang)) {
                    // A side-loaded URL is rendered by our own overlay, so waiting
                    // for a media3 text group is expected, not an error.
                    val isFile = key.startsWith("http://") || key.startsWith("https://") ||
                        key.startsWith("content://") || key.startsWith("file://")
                    if (!isFile) {
                        AppLog.w(
                            "Subtitles",
                            "Selected track not present yet ($key); ${textGroups.size} text groups available"
                        )
                    }
                }
            }
        }
    }

    // URL of the currently selected side-loaded subtitle (null for embedded ones,
    // which have no file to list). Drives both the on-screen overlay and the sync
    // screen's cue list. A remote/file key is accepted as-is even before media3
    // reports the track, so selecting a subtitle does not wait for the player to
    // finish preparing: the overlay can load and draw it right away.
    val selectedSideSubtitleUrl = remember(selectedSubtitleKey, allSubtitleTracks) {
        selectedSubtitleKey?.let { key ->
            allSubtitleTracks.firstOrNull {
                stripSubtitleIndex(it.url) == stripSubtitleIndex(key)
            }?.url ?: stripSubtitleIndex(key).takeIf { raw ->
                raw.startsWith("http://") || raw.startsWith("https://") ||
                    raw.startsWith("content://") || raw.startsWith("file://")
            }
        }
    }

    // Load the cues of the selected side-loaded track. The delay is applied when
    // rendering them, so this only needs to re-run when the selected track changes.
    LaunchedEffect(selectedSideSubtitleUrl) {
        if (selectedSideSubtitleUrl == null) {
            syncCues = emptyList()
            syncLoading = false
            return@LaunchedEffect
        }
        syncLoading = true
        val headers = buildMap {
            putAll(decodeHeaders(variant.headers))
            variant.referer?.takeIf { it.isNotBlank() }?.let { ref ->
                if (keys.none { it.equals("referer", true) }) put("referer", ref)
            }
        }
        syncCues = SubtitleCues.load(context, selectedSideSubtitleUrl, headers)
        syncLoading = false
    }

    // Side-loaded subtitles are drawn by us (see the overlay below), so the delay
    // can be applied live and the position is not tied to the video zoom mode.
    val sideSubtitleActive =
        !subtitlesOff && selectedSideSubtitleUrl != null && syncCues.isNotEmpty()
    val overlayOffsetMs = if (showSyncSheet) syncEditMs else subOffset

    // Fast position ticker for the sync screen's cue highlight (only while it is
    // open). The on-screen overlay keeps its own ticker so it can update without
    // recomposing the whole player.
    LaunchedEffect(showSyncSheet) {
        while (showSyncSheet) {
            syncPosition = exo.currentPosition.coerceAtLeast(0)
            delay(100)
        }
    }

    // ---- Audio tracks ----
    val audioGroups = remember(trackInfo) {
        trackInfo?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO } ?: emptyList()
    }
    val audioEntries = remember(audioGroups) {
        buildList {
            audioGroups.forEach { group ->
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val label = format.label ?: format.language ?: "Audio ${size + 1}"
                    add(
                        AudioEntry(
                            key = trackKey(format),
                            label = label,
                            selected = group.isSelected && group.isTrackSelected(i)
                        )
                    )
                }
            }
        }.distinctBy { it.label.trim().lowercase() }
    }
    val activeAudio = audioEntries.firstOrNull { it.selected }?.label

    fun selectAudio(key: String) {
        for (group in audioGroups) {
            for (i in 0 until group.length) {
                if (trackKey(group.getTrackFormat(i)) != key) continue
                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                    .build()
                return
            }
        }
    }

    // Restore the subtitle the user picked for this title last time, so Continue
    // watching (and any re-open) resumes with the same track instead of asking
    // again. The re-assert effect above applies it as soon as the track list
    // exists, so this does not wait for the tracks to load.
    LaunchedEffect(watchKeyValue) {
        val saved = savedSubtitleState ?: return@LaunchedEffect
        if (subtitlesOff || selectedSubtitleKey != null) return@LaunchedEffect
        when {
            saved.off -> disableSubtitles(persist = false)
            // Only restore a chosen track/file for the same episode it was saved
            // for. Otherwise opening another episode of the series re-selected the
            // previous episode's side-loaded file, which then matched no track and
            // showed nothing. The init path already filters files this way.
            saved.key != null && saved.episode == currentData -> {
                if (SubtitleFiles.isUsableRef(context, saved.key)) {
                    chooseSubtitle(saved.key, saved.label.orEmpty(), saved.lang, persist = false)
                } else {
                    // The remembered file is gone or unreadable (for example a
                    // download that failed). Drop the reference so it is not
                    // re-attached on every resume.
                    AppLog.w("Subtitles", "Not restoring an unusable subtitle: ${saved.key}")
                    SubtitlePrefs.saveTitleState(
                        context,
                        watchKeyValue,
                        saved.copy(key = null, label = null, lang = null)
                    )
                }
            }
        }
    }

    // Auto-select a subtitle matching the device language, once per stream, when
    // enabled and the user has not chosen one.
    val autoSubtitle = remember { SettingsPrefs.autoSubtitle(context) }
    var autoSubtitleAppliedFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(trackInfo, autoSubtitle) {
        if (!autoSubtitle || subtitlesOff || selectedSubtitleKey != null) return@LaunchedEffect
        val mediaId = exo.currentMediaItem?.mediaId ?: return@LaunchedEffect
        if (autoSubtitleAppliedFor == mediaId) return@LaunchedEffect
        val wantLang = SettingsPrefs.preferredSubtitleLang(context)
            ?: Locale.getDefault().language
        val base = wantLang.substringBefore('-')
        val match = subtitleEntries.firstOrNull { entry ->
            val lang = entry.lang ?: return@firstOrNull false
            lang.equals(wantLang, true) || lang.startsWith("$base-", true) ||
                lang.substringBefore('-').equals(base, true)
        } ?: return@LaunchedEffect
        autoSubtitleAppliedFor = mediaId
        // Not persisted: an auto pick is derived from the device language, so it
        // should follow a language change rather than freeze for this title.
        chooseSubtitle(match.key, match.label, match.lang, persist = false)
    }

    // Distinct video heights exposed by the stream (adaptive manifests expose many).
    val videoHeights = remember(trackInfo) {
        trackInfo?.groups
            ?.filter { it.type == C.TRACK_TYPE_VIDEO }
            ?.flatMap { group -> (0 until group.length).map { group.getTrackFormat(it).height } }
            ?.filter { it > 0 }
            ?.distinct()
            ?.sortedDescending()
            ?: emptyList()
    }

    fun applyMaxHeight(height: Int) {
        maxHeight = height
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, if (height > 0) height else Int.MAX_VALUE)
            .build()
        showQualitySheet = false
        resumeAfterSheetIfNeeded()
    }

    // Apply the preferred default quality once per stream, as soon as qualities are
    // known. episodeIdx is a key because a new episode resets maxHeight to Auto and
    // the height list can compare equal, which used to skip the reapply.
    LaunchedEffect(videoHeights, defaultQuality, episodeIdx) {
        if (!appliedDefaultQuality && defaultQuality > 0 && videoHeights.isNotEmpty()) {
            appliedDefaultQuality = true
            val target = videoHeights.firstOrNull { it <= defaultQuality } ?: videoHeights.last()
            maxHeight = target
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, target)
                .build()
        }
    }

    // Auto-hide the controls while playing (0 = never; keep open while syncing).
    // Keyed on controlsEpoch (bumped whenever the controls are shown) instead of
    // controlsVisible, so the screen body does not subscribe to the visibility
    // flag; reading it inside the block is not a composition read.
    LaunchedEffect(controlsEpoch, isPlaying, playbackError, controlsTimeoutSec, showSyncSheet, showEpisodeSheet, showSettingsSheet, showSmoothSheet) {
        if (controlsVisible && isPlaying && playbackError == null && controlsTimeoutSec > 0 &&
            !showSyncSheet && !showEpisodeSheet && !showSettingsSheet && !showSmoothSheet
        ) {
            delay(controlsTimeoutSec * 1000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFlash) {
        if (seekFlash != null) {
            delay(900)
            seekFlash = null
        }
    }

    fun seekBy(deltaMs: Long) {
        val raw = exo.currentPosition + deltaMs
        // Same trap as the double tap: TIME_UNSET must not bound the target.
        val target = if (exo.duration > 0) raw.coerceIn(0, exo.duration) else raw.coerceAtLeast(0)
        exo.seekTo(target)
        val secs = (abs(deltaMs) / 1000).coerceAtLeast(1)
        seekFlash = if (deltaMs < 0) "−${secs}s" else "+${secs}s"
    }

    fun currentWatchEntry(positionMs: Long, durationMs: Long) = WatchEntry(
        key = watchKeyValue,
        // Keep the series/movie title (stable), not the episode name.
        title = title,
        url = variant.url,
        referer = variant.referer,
        headers = variant.headers,
        posterUrl = posterUrl,
        apiName = apiName,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAt = System.currentTimeMillis(),
        source = variant.source,
        type = variant.type,
        subtitles = effectiveSubtitles,
        resolveData = currentData,
        detailUrl = detailUrl,
        episodes = episodes,
        episodeIndex = episodeIdx,
        // Read the position here instead of closing over the values captured at
        // the first composition: this runs from long-lived effects, and the
        // season/episode change when the player auto-advances.
        season = episodeList.getOrNull(episodeIdx)?.season ?: season,
        episode = episodeList.getOrNull(episodeIdx)?.episode ?: episode
    )

    fun persistProgress() {
        val d = exo.duration
        val p = exo.currentPosition
        if (d > 0 && p > 0) {
            val entry = currentWatchEntry(p, d)
            val episodeKey = EpisodeProgressStore.key(watchKeyValue, currentData)
            // Both stores rewrite a JSON blob in SharedPreferences. Doing that on the
            // main thread every few seconds was a visible periodic hitch, so the write
            // is handed to the IO dispatcher; the snapshot is taken here, on the main
            // thread, while the player values are still consistent.
            progressScope.launch {
                WatchStore.save(context, entry)
                EpisodeProgressStore.save(context, episodeKey, p, d)
            }
        }
    }

    /** Final write when the player closes; the scope is about to be cancelled. */
    fun persistProgressNow() {
        val d = exo.duration
        val p = exo.currentPosition
        if (d > 0 && p > 0) {
            WatchStore.save(context, currentWatchEntry(p, d))
            EpisodeProgressStore.save(
                context,
                EpisodeProgressStore.key(watchKeyValue, currentData),
                p,
                d
            )
        }
    }

    LaunchedEffect(exo) {
        while (true) {
            delay(5_000)
            persistProgress()
        }
    }

    // Sleep timer: pause when the countdown reaches zero, or when the episode
    // ends in "until the end" mode. Keyed on sleepEpoch rather than
    // sleepRemainingMs so the per-second tick updates only the chip, not the
    // whole player. The chip reads this state from the More sheet.
    LaunchedEffect(exo, sleepEpoch, sleepEndOfEpisode) {
        if (sleepEndOfEpisode) return@LaunchedEffect
        var remaining = sleepRemainingMs
        if (remaining <= 0L) return@LaunchedEffect
        while (remaining > 0L) {
            delay(1_000)
            remaining = (remaining - 1_000).coerceAtLeast(0L)
            sleepRemainingMs = remaining
        }
        runCatching { exo.pause() }
    }

    DisposableEffect(exo) {
        onDispose {
            persistProgressNow()
            scrobbler.stopAsync()
            // Release the interpolation engine before the player it is attached to.
            smoothMotion?.release()
            exo.release()
        }
    }

    val resolutionLabel = (videoSize ?: trackVideoSize)
        ?.takeIf { it.width > 0 && it.height > 0 }
        ?.let { "${it.width}×${it.height}" }

    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    // Caption position lives in a plain holder so moving it never recomposes the
    // player (see SubtitleLayout).
    val subtitleLayout = remember { SubtitleLayout() }

    // Subtitle appearance is driven by an effect: AndroidView's update block is
    // not reliably re-run for style-only changes, which is why it "did nothing".
    LaunchedEffect(subStyle, playerView) {
        playerView?.let { applySubtitleStyle(it, subStyle) }
    }
    // Position and cutout insets are applied without a Compose style rebuild, and
    // the lift is animated, so showing/hiding the controls stays smooth.
    LaunchedEffect(subStyle, playerView) {
        subtitleLayout.elevationDp = subStyle.elevationDp
        playerView?.let { applySubtitleLayout(it, subtitleLayout) }
    }
    // Watch the controls through snapshotFlow rather than reading the flag in
    // composition, so toggling them does not recompose the whole screen body.
    LaunchedEffect(playerView) {
        val view = playerView ?: return@LaunchedEffect
        snapshotFlow { controlsVisible }.collect { raised ->
            subtitleLayout.raised = raised
            applySubtitleLayout(view, subtitleLayout)
        }
    }

    // When we draw a side-loaded track ourselves, hide media3's caption view so
    // the two renderers can't overlap.
    LaunchedEffect(sideSubtitleActive, playerView) {
        playerView?.subtitleView?.visibility =
            if (sideSubtitleActive) View.INVISIBLE else View.VISIBLE
    }

    // Back: close an open sheet first, then unlock, reveal the controls, leave.
    PlayerBackHandler(enabled = true) {
        when {
            anySheetOpen -> {
                showSubtitleSheet = false
                showSourceSheet = false
                showQualitySheet = false
                showSpeedSheet = false
                showSyncSheet = false
                showAudioSheet = false
                showSubtitleStyleSheet = false
                showDownloadSheet = false
                showImportLinkSheet = false
                showEpisodeSheet = false
                showBoostSheet = false
                showSleepSheet = false
                showSettingsSheet = false
                showSmoothSheet = false
                resumeAfterSheetIfNeeded()
            }
            locked -> locked = false
            !controlsVisible -> bumpControls()
            else -> onBack()
        }
    }

    fun enterPip() {
        val act = activity ?: return
        // Picture in picture with parameters is Android 8.0+, and that is the only
        // version the menu item is shown on.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            act.enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        }
    }

    fun openInExternalPlayer() {
        runCatching {
            val baseTitle = playingTitle.trim()
            val formattedTitle = buildString {
                append(baseTitle)
                when {
                    currentSubSeason != null && currentSubEpisode != null -> {
                        val tag = "S%02dE%02d".format(currentSubSeason, currentSubEpisode)
                        if (!baseTitle.contains(tag, ignoreCase = true)) {
                            if (isNotEmpty()) append(' ')
                            append(tag)
                        }
                    }
                    currentSubEpisode != null -> {
                        val tag = "E%02d".format(currentSubEpisode)
                        if (!baseTitle.contains(tag, ignoreCase = true)) {
                            if (isNotEmpty()) append(' ')
                            append(tag)
                        }
                    }
                    year != null -> {
                        if (!baseTitle.contains(year.toString())) {
                            if (isNotEmpty()) append(' ')
                            append('(').append(year).append(')')
                        }
                    }
                }
            }.trim()

            val headerMap = decodeHeaders(variant.headers).toMutableMap()
            val ref = variant.referer?.takeIf { it.isNotBlank() }
            if (ref != null && headerMap.keys.none { it.equals("Referer", ignoreCase = true) }) {
                headerMap["Referer"] = ref
            }
            val headersArray = headerMap.entries
                .flatMap { (k, v) -> listOf(k, v) }
                .toTypedArray()

            val posMs = exo.currentPosition.coerceAtLeast(0L)

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(variant.url), "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (formattedTitle.isNotEmpty()) {
                    putExtra("title", formattedTitle)
                    putExtra(Intent.EXTRA_TITLE, formattedTitle)
                }
                if (posMs > 0L) {
                    putExtra("position", posMs.toInt())
                }
                if (headersArray.isNotEmpty()) {
                    putExtra("headers", headersArray)
                }
            }
            context.startActivity(Intent.createChooser(intent, s.extra.externalPlayer))
        }
    }

    // Edges that belong to the system, so a drag that starts there must not become
    // a volume, brightness or seek gesture. The player is immersive, so the bars
    // are hidden and these areas are invisible on screen: the top reveals the
    // status bar, the bottom is the home gesture, the sides are back. The
    // transient bar swipe is not reported as an inset, so fall back to the status
    // bar height and the display cutout.
    val systemGestureInsets = WindowInsets.systemGestures
    val mandatoryGestureInsets = WindowInsets.mandatorySystemGestures
    val cutoutInsets = WindowInsets.displayCutout
    val localDensity = LocalDensity.current
    val statusBarHeightPx = remember {
        val res = context.resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        if (id > 0) runCatching { res.getDimensionPixelSize(id) }.getOrDefault(0) else 0
    }
    val topEdgeGuardPx = remember(localDensity, statusBarHeightPx) {
        maxOf(statusBarHeightPx, with(localDensity) { 32.dp.roundToPx() })
    }
    val sideEdgeGuardPx = remember(localDensity) { with(localDensity) { 16.dp.roundToPx() } }
    val bottomEdgeGuardPx = remember(localDensity) { with(localDensity) { 24.dp.roundToPx() } }

    // The chrome is split into small local composables. Each becomes its own
    // method, which keeps PlayerScreen itself under ART's method-size and register
    // limits: as one giant composable it failed verification on some devices
    // (VerifyError on PlayerScreen) even though the dex was valid.
    @Composable
    fun BoxScope.PlayerTopBand() {
        AnimatedVisibility(
            visible = controlsVisible && !locked,
            enter = fadeIn(Motion.fade(Motion.Standard)),
            exit = fadeOut(Motion.fade(Motion.Exit)),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(remember { Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent)) })
                    .windowInsetsPadding(rememberSymmetricSafeDrawing())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleButton(R.drawable.ic_player_back, contentDescription = s.back) { onBack() }
                Spacer(Modifier.width(12.dp))
                if (showPlayerTitle) {
                    Column(modifier = Modifier.weight(1f)) {
                        FitTitle(
                            text = headerTitle,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            minFontSize = 12.sp
                        )
                        if (headerSource != null) {
                            Text(
                                text = headerSource,
                                color = CloudMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.width(10.dp))
                if (showPlayerResolution) {
                    if (resolutionLabel != null) {
                        InfoPill(resolutionLabel)
                    } else if (playbackError == null) {
                        InfoPillLoading()
                    }
                    Spacer(Modifier.width(10.dp))
                }
                if (showPlayerLock) {
                    CircleButton(R.drawable.ic_player_lock, size = 40, contentDescription = s.extra.lock) {
                        locked = true
                        controlsVisible = false
                        lockHintEpoch++
                    }
                }
                if (showPlayerSettings) {
                    Spacer(Modifier.width(10.dp))
                    CircleButton(
                        R.drawable.ic_player_settings,
                        size = 40,
                        contentDescription = s.extra2.playbackSettings
                    ) {
                        pauseForSheet()
                        showSettingsSheet = true
                        bumpControls()
                    }
                }
            }
        }
    }

    @Composable
    fun BoxScope.PlayerBottomBand() {
        AnimatedVisibility(
            visible = controlsVisible && !locked,
            enter = fadeIn(Motion.fade(Motion.Standard)),
            exit = fadeOut(Motion.fade(Motion.Exit)),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(remember { Brush.verticalGradient(listOf(Color.Transparent, Color(0xF2000000))) })
                    .windowInsetsPadding(rememberSymmetricSafeDrawing())
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp)
            ) {
                // Contextual skip button lives in the bottom bar so it never
                // overlaps the seek bar or the other chips. It ticks the position
                // itself, so the rest of the bar does not recompose with it.
                SkipButton(
                    exo = exo,
                    stamps = skipStamps,
                    fallbackSeconds = skipIntroSeconds,
                    onInteraction = { bumpControls() }
                )
                if (showPlayerProgress) {
                    PlayerProgressRow(
                        exo = exo,
                        onSeek = {
                            exo.seekTo(it)
                            controlsEpoch++
                        }
                    )
                }
                if (showPlayerChips) {
                    Spacer(Modifier.height(10.dp))
                    // One centred, scrollable action bar, like ExoPlayer's bottom
                    // bar and MX Player's option row. The direct buttons are the
                    // frequent ones; everything else lives in the settings gear.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (smoothMotion != null && showSmoothChip) {
                                SmoothMotionChip(smoothMotion) {
                                    pauseForSheet()
                                    showSmoothSheet = true
                                    bumpControls()
                                }
                            }
                            OptionChip(
                                icon = R.drawable.ic_player_cc,
                                label = if (playerIconsOnly) null else "CC",
                                active = activeSubtitle != null
                            ) {
                                pauseForSheet()
                                showSubtitleSheet = true
                                bumpControls()
                            }
                            if (audioEntries.size > 1) {
                                OptionChip(
                                    icon = R.drawable.ic_player_audio,
                                    label = if (playerIconsOnly) null else s.audio,
                                    active = false
                                ) {
                                    pauseForSheet()
                                    showAudioSheet = true
                                    bumpControls()
                                }
                            }
                            OptionChip(
                                icon = R.drawable.ic_player_speed,
                                label = if (playerIconsOnly) null else speedLabel(SPEEDS[speedIndex]),
                                active = SPEEDS[speedIndex] != 1.0f
                            ) {
                                pauseForSheet()
                                showSpeedSheet = true
                                bumpControls()
                            }
                            OptionChip(
                                icon = R.drawable.ic_player_aspect,
                                label = if (playerIconsOnly) null else ASPECT_LABELS[aspectIndex],
                                active = aspectIndex != 0
                            ) {
                                aspectIndex = (aspectIndex + 1) % ASPECT_MODES.size
                                bumpControls()
                            }
                            if (videoHeights.size > 1) {
                                OptionChip(
                                    icon = R.drawable.ic_player_quality,
                                    label = if (playerIconsOnly) {
                                        null
                                    } else if (maxHeight > 0) {
                                        "${maxHeight}p"
                                    } else {
                                        s.auto
                                    },
                                    active = maxHeight > 0
                                ) {
                                    pauseForSheet()
                                    showQualitySheet = true
                                    bumpControls()
                                }
                            }
                            if (apiName != null && !currentData.isNullOrBlank()) {
                                OptionChip(
                                    icon = R.drawable.ic_player_sources,
                                    label = if (playerIconsOnly) null else s.source,
                                    active = false
                                ) {
                                    pauseForSheet()
                                    loadSources(reload = false)
                                    showSourceSheet = true
                                    bumpControls()
                                }
                            }
                            if (hasNextEpisode) {
                                OptionChip(
                                    icon = R.drawable.ic_player_next,
                                    label = if (playerIconsOnly) null else s.nextEpisode,
                                    active = false
                                ) {
                                    playNextEpisode()
                                    bumpControls()
                                }
                            }
                            if (episodeList.isNotEmpty()) {
                                OptionChip(
                                    icon = R.drawable.ic_player_episodes,
                                    label = if (playerIconsOnly) null else s.episodes,
                                    active = showEpisodeSheet
                                ) {
                                    pauseForSheet()
                                    showEpisodeSheet = true
                                    bumpControls()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun BoxScope.PlayerNotices() {
        // Transient notices share one top-centre column, so resume and auto-next
        // can never land on top of each other. They drop below the telemetry
        // readout when it is on, so the two never touch on a narrow screen.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(rememberSymmetricSafeDrawing())
                .padding(
                    top = if (showStatsOverlay && smoothMotion != null) 120.dp else 72.dp,
                    start = 16.dp,
                    end = 16.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Resume hint: briefly offers to restart instead of continuing.
            AnimatedVisibility(
                visible = resumeCardPosition != null,
                enter = fadeIn(Motion.fade(Motion.Standard)),
                exit = fadeOut(Motion.fade(Motion.Exit))
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE6000000))
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.extra.resumeFrom(formatTime(resumeCardPosition ?: 0L)),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(10.dp))
                    Pressable(onClick = {
                        runCatching { exo.seekTo(0) }
                        resumeCardPosition = null
                        bumpControls()
                    }) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = s.extra.startOver,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Auto-next: countdown to the next episode, with a manual trigger.
            AnimatedVisibility(
                visible = nextCountdown != null,
                enter = fadeIn(Motion.fade(Motion.Standard)),
                exit = fadeOut(Motion.fade(Motion.Exit))
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE6000000))
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.extra.nextIn(nextCountdown ?: 0),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(10.dp))
                    Pressable(onClick = {
                        nextCountdown = null
                        playNextEpisode()
                    }) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = s.watch,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Pressable(onClick = {
                        autoNextCancelled = true
                        nextCountdown = null
                    }) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = s.cancel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun BoxScope.PlayerLockHint() {
        // Lock indicator: only for a moment while locked; tap to unlock.
        AnimatedVisibility(
            visible = locked && lockHintVisible,
            enter = fadeIn(Motion.fade(Motion.Standard)),
            exit = fadeOut(Motion.fade(Motion.Exit)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(rememberSymmetricSafeDrawing())
                .padding(16.dp)
        ) {
            Pressable(onClick = { locked = false }) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x99000000))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_player_lock_open),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = s.unlock,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    @Composable
    fun BoxScope.PlayerTransport() {
        // Center transport controls (hidden while the sync panel is open).
        AnimatedVisibility(
            visible = controlsVisible && !locked && !showSyncSheet,
            enter = fadeIn(Motion.fade(Motion.Standard)),
            exit = fadeOut(Motion.fade(Motion.Exit)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SeekHoldButton(
                    icon = R.drawable.ic_player_replay,
                    contentDescription = s.extra.rewind,
                    direction = -1,
                    stepMs = doubleTapMs.toLong()
                ) { seekBy(it) }
                PlayPauseButton(isPlaying = isPlaying, buffering = buffering) {
                    if (exo.isPlaying) exo.pause() else exo.play()
                    bumpControls()
                }
                SeekHoldButton(
                    icon = R.drawable.ic_player_forward,
                    contentDescription = s.extra.forward,
                    direction = 1,
                    stepMs = doubleTapMs.toLong()
                ) { seekBy(it) }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = keepScreenOnPref
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    // Keep the caption view out of the aspect-ratio frame. In Zoom
                    // mode that frame grows past the screen, which pushed the
                    // captions below the bottom edge. As a direct child it always
                    // spans the screen instead.
                    subtitleView?.let { captions ->
                        (captions.parent as? ViewGroup)?.removeView(captions)
                        addView(
                            captions,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                    applySubtitleStyle(this, subStyle)
                    // Keep the caption clear of the cutout and lift it when the
                    // controls are up, driven by the View insets so it does not
                    // recompose the screen while the system bars animate.
                    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
                        applySubtitleLayout(v as PlayerView, subtitleLayout)
                        insets
                    }
                    ViewCompat.requestApplyInsets(this)
                    applySubtitleLayout(this, subtitleLayout)
                    playerView = this
                    player = exo
                    smoothMotion?.let { bindSmoothMotion(it) }
                }
            },
            update = { view ->
                // Only touch the view when a value actually changed: assigning the
                // same resizeMode/keepScreenOn still triggers a requestLayout, and
                // this block runs on every recompose (for example when the controls
                // toggle), which showed up as a hitch on each tap.
                if (view.player !== exo) {
                    view.player = exo
                    smoothMotion?.let { view.bindSmoothMotion(it) }
                }
                if (view.keepScreenOn != keepScreenOnPref) view.keepScreenOn = keepScreenOnPref
                if (view.resizeMode != ASPECT_MODES[aspectIndex]) {
                    view.resizeMode = ASPECT_MODES[aspectIndex]
                }
            },
            onRelease = { view -> if (smoothMotion != null) view.unbindSmoothMotion() },
            // Pinch to zoom scales the video surface; side-loaded captions are a
            // separate Compose overlay, so they stay crisp and in place.
            modifier = Modifier
                .fillMaxSize()
                .scale(videoZoom)
        )

        // Side-loaded subtitles are drawn here so the delay applies live and the
        // position is independent of the video's zoom mode.
        if (sideSubtitleActive) {
            PlayerSubtitleOverlay(
                exo = exo,
                cues = syncCues,
                offsetMs = overlayOffsetMs,
                style = subStyle,
                controlsVisible = controlsVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Gesture layer: tap / double-tap / swipe-seek / swipe volume-brightness /
        // long-press speed boost, mirroring CloudStream's player gestures.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(locked, anySheetOpen) {
                    // A sheet is open: leave the taps to the sheet, not the video.
                    if (anySheetOpen) return@pointerInput
                    if (locked) {
                        // Locked: a tap only reveals the unlock hint for a moment.
                        detectTapGestures { lockHintEpoch++ }
                        return@pointerInput
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) return@awaitEachGesture
                        val startPos = down.position
                        var lastPos = startPos
                        // A touch that starts in a system edge (top bar pull-down,
                        // bottom home, side back) belongs to the system, not the
                        // player, so it must not become a volume, brightness or
                        // seek gesture.
                        val gestureTop = maxOf(
                            systemGestureInsets.getTop(this),
                            mandatoryGestureInsets.getTop(this),
                            cutoutInsets.getTop(this),
                            topEdgeGuardPx
                        )
                        val gestureBottom = maxOf(
                            systemGestureInsets.getBottom(this),
                            mandatoryGestureInsets.getBottom(this),
                            bottomEdgeGuardPx
                        )
                        val gestureLeft = maxOf(
                            systemGestureInsets.getLeft(this, LayoutDirection.Ltr),
                            mandatoryGestureInsets.getLeft(this, LayoutDirection.Ltr),
                            sideEdgeGuardPx
                        )
                        val gestureRight = maxOf(
                            systemGestureInsets.getRight(this, LayoutDirection.Ltr),
                            mandatoryGestureInsets.getRight(this, LayoutDirection.Ltr),
                            sideEdgeGuardPx
                        )
                        val inSystemGestureEdge = startPos.y <= gestureTop ||
                            startPos.y >= size.height - gestureBottom ||
                            startPos.x <= gestureLeft ||
                            startPos.x >= size.width - gestureRight
                        val startTime = System.currentTimeMillis()
                        var startPositionMs = exo.currentPosition
                        var mode = 0 // 0 none, 1 seek, 2 volume, 3 brightness
                        var longPress = false
                        var aborted = false
                        var pinching = false
                        var volumeLevel = 0f
                        val slop = 26f

                        while (true) {
                            val event = withTimeoutOrNull(45L) { awaitPointerEvent() }
                            if (event == null) {
                                if (!longPress && mode == 0 && !inSystemGestureEdge &&
                                    exo.isPlaying && longPressEnabled &&
                                    System.currentTimeMillis() - startTime >= 450L
                                ) {
                                    longPress = true
                                    startSpeedBoost()
                                }
                                continue
                            }
                            // Two or more fingers: pinch to zoom. It takes over from
                            // seek, volume, brightness and the long-press boost.
                            if (event.changes.count { it.pressed } >= 2) {
                                if (!pinching) {
                                    pinching = true
                                    if (longPress) {
                                        stopSpeedBoost()
                                        longPress = false
                                    }
                                    mode = 0
                                    seekPreviewMs = null
                                }
                                val step = event.calculateZoom()
                                if (step != 1f) {
                                    videoZoom = (videoZoom * step).coerceIn(1f, 3f)
                                    hudZoom = videoZoom
                                }
                                event.changes.forEach { it.consume() }
                                lastPos = event.changes.first().position
                                continue
                            }
                            if (pinching) break
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            // A child (slider/button) is handling this pointer: back off.
                            if (change.isConsumed) {
                                aborted = true
                                break
                            }
                            if (!change.pressed) break

                            val total = change.position - startPos
                            if (!longPress && mode == 0 && !inSystemGestureEdge) {
                                if (gestureSeekEnabled && abs(total.x) > slop && abs(total.x) >= abs(total.y)) {
                                    mode = 1
                                    startPositionMs = exo.currentPosition
                                    controlsVisible = false
                                } else if (abs(total.y) > slop && abs(total.y) > abs(total.x)) {
                                    val right = startPos.x > size.width / 2f
                                    if ((right && gestureVolumeEnabled) || (!right && gestureBrightnessEnabled)) {
                                        mode = if (right) 2 else 3
                                        if (mode == 2) volumeLevel = currentVolumeFraction()
                                        controlsVisible = false
                                    }
                                }
                            }
                            when (mode) {
                                1 -> {
                                    val duration = exo.duration.coerceAtLeast(1L)
                                    val fraction = total.x / size.width.coerceAtLeast(1)
                                    val delta =
                                        (duration * fraction * fraction * 2.5f).toLong() *
                                            (if (fraction < 0f) -1 else 1)
                                    seekPreviewMs = (startPositionMs + delta).coerceIn(0L, duration)
                                }
                                2 -> {
                                    volumeLevel = (
                                        volumeLevel +
                                            (lastPos.y - change.position.y) / size.height * 1.2f
                                        ).coerceIn(0f, 1f)
                                    setVolumeLevel(volumeLevel)
                                }
                                3 -> applyBrightness((lastPos.y - change.position.y) / size.height * 1.5f)
                            }
                            lastPos = change.position
                            if (!inSystemGestureEdge) change.consume()
                        }

                        if (longPress) {
                            stopSpeedBoost()
                        } else if (mode == 1) {
                            seekPreviewMs?.let { exo.seekTo(it) }
                            seekPreviewMs = null
                        } else if (mode == 0 && !aborted && !pinching && !inSystemGestureEdge) {
                            val held = System.currentTimeMillis() - startTime
                            if (held < 450L) {
                                handleTap(lastPos.x, size.width)
                            }
                        }
                        // Snap a near-fit pinch back to exactly fit, so it never
                        // stays slightly zoomed after the fingers lift.
                        if (pinching && videoZoom < 1.05f) videoZoom = 1f
                        hudBrightness = -1f
                        hudVolume = -1f
                        hudZoom = -1f
                    }
                }
        )

        // Fallback spinner while the controls are hidden or locked (the button
        // itself is off screen then); with the controls up the buffering shows on
        // the play/pause button instead, so it never reads as a second element.
        if (buffering && playbackError == null && (!controlsVisible || locked)) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = BitCyan,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Gesture HUD: speed boost / brightness / volume. The values are read
        // through lambdas inside the layer, so a volume or brightness slide only
        // recomposes the HUD, not the whole overlay.
        GestureHudLayer(
            speedBoost = { speedBoost },
            brightness = { hudBrightness },
            volume = { hudVolume },
            zoom = { hudZoom }
        )

        // Seek preview while dragging (its own scope, so it redraws per drag
        // frame without recomposing the rest of the overlay).
        SeekPreviewLayer(previewMs = { seekPreviewMs }, player = exo)

        // Seek feedback pill (±10s), centered just above the transport so it
        // shares the transient slot with the gesture HUD and the scrub preview.
        AnimatedVisibility(
            visible = seekFlash != null,
            enter = fadeIn(Motion.fade(Motion.Standard)),
            exit = fadeOut(Motion.fade(Motion.Exit)),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-104).dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = seekFlash ?: "",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        AnimatedVisibility(
            visible = showGestureHints,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            enter = fadeIn(Motion.fade(Motion.Standard)) +
                slideInVertically(Motion.travel()) { it / 24 },
            exit = fadeOut(Motion.fade(Motion.Exit)) +
                slideOutVertically(Motion.settle()) { it / 24 }
        ) {
            PlayerGestureHints(
                onDismiss = {
                    showGestureHints = false
                    SettingsPrefs.setGestureHintsSeen(context, true)
                }
            )
        }

        PlayerNotices()

        playbackError?.let { message ->
            PlayerError(
                message = message,
                url = url,
                canNextSource = apiName != null && !currentData.isNullOrBlank(),
                onRetry = { retryPlayback() },
                onNextSource = { tryAnotherSource() },
                onCopy = {
                    runCatching {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("link", url))
                    }
                },
                onOpen = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
            )
        }

        PlayerLockHint()

        // Top bar + title + resolution.
        PlayerTopBand()

        // Live telemetry while a video plays. It sits outside the controls, so it
        // can be watched with the chrome hidden, and taps through to the full sheet.
        if (showStatsOverlay && smoothMotion != null) {
            TelemetryOverlay(
                smoothMotion = smoothMotion,
                screenHz = screenHz,
                onOpen = {
                    pauseForSheet()
                    showSmoothSheet = true
                }
            )
        }

        PlayerTransport()

        // Bottom bar: seek plus the action chips, all in one row.
        PlayerBottomBand()

        // Track and playback controls now live in the bottom action bar and the
        // settings gear, so the two side rails are gone and the video stays clear.

    }

    // The sheet bodies live in their own composable. Inline, they pushed
    // PlayerScreen past ART's 16K instruction limit, which left the player
    // method interpreted at runtime (janky UI and repeated compiler warnings).
    @Composable
    fun PlayerSheets() {
        // Deleting a saved download removes the file, so it is confirmed.
        var confirmRemoveDownload by remember { mutableStateOf(false) }
        if (showSyncSheet) {
            SubtitleSyncDialog(
                cues = syncCues,
                loading = syncLoading,
                positionMs = syncPosition,
                offsetMs = syncEditMs,
                onOffsetChange = { syncEditMs = it.coerceIn(-30_000L, 30_000L) },
                onAlignCue = { cue ->
                    val p = exo.currentPosition.coerceAtLeast(0L)
                    syncEditMs = (cue.startMs - p).coerceIn(-30_000L, 30_000L)
                },
                onApply = {
                    updateOffset(syncEditMs)
                    showSyncSheet = false
                    resumeAfterSheetIfNeeded()
                },
                onReset = {
                    syncEditMs = 0L
                    updateOffset(0L)
                    showSyncSheet = false
                    resumeAfterSheetIfNeeded()
                },
                onCancel = {
                    showSyncSheet = false
                    resumeAfterSheetIfNeeded()
                }
            )
        }

        // The split pickers are drawn in the player's own layout, not in a dialog,
        // so their entrance and exit are animated here. An `if` cut them in and
        // out between frames while the dialog pickers slid in.
        AnimatedVisibility(
            visible = showSubtitleSheet,
            enter = fadeIn(Motion.fade(Motion.Standard)) +
                slideInVertically(Motion.travel()) { it / 20 },
            exit = fadeOut(Motion.fade(Motion.Exit)) +
                slideOutVertically(Motion.settle()) { it / 20 }
        ) {
            val resume = { resumeAfterSheetIfNeeded() }
            // Tell tracks that share a language apart by their source and format.
            // A variant number is appended only when even that would be identical.
            val pickerTracks = remember(subtitleEntries, subtitlesOff, selectedSubtitleKey) {
                val base = subtitleEntries.map { entry ->
                    SubtitleTrack(
                        key = entry.key,
                        label = entry.label,
                        lang = entry.lang,
                        kind = subtitleKind(entry.key),
                        badge = flagForLanguage(entry.lang)
                            ?: flagForLanguage(entry.label)
                            ?: languageCodeLabel(entry.lang).ifBlank { entry.label.take(2).uppercase() },
                        detail = subtitleSourceDetail(entry.key),
                        selected = entry.selected || (!subtitlesOff && selectedSubtitleKey == entry.key)
                    )
                }
                val counts = base.groupingBy { Triple(it.label, it.kind, it.detail) }.eachCount()
                val seen = mutableMapOf<Triple<String, String?, String?>, Int>()
                base.map { track ->
                    val signature = Triple(track.label, track.kind, track.detail)
                    if ((counts[signature] ?: 0) > 1) {
                        val n = (seen[signature] ?: 0) + 1
                        seen[signature] = n
                        track.copy(
                            detail = listOfNotNull(track.detail, "#$n").joinToString(" · ")
                        )
                    } else {
                        track
                    }
                }
            }
            SubtitlePickerOverlay(
                activeName = activeSubtitle,
                offSelected = activeSubtitle == null,
                tracks = pickerTracks,
                loading = trackInfo == null,
                canSync = selectedSideSubtitleUrl != null,
                onSelectOff = {
                    disableSubtitles()
                    showSubtitleSheet = false
                    resume()
                },
                onSelectTrack = { track ->
                    chooseSubtitle(track.key, track.label, track.lang)
                    showSubtitleSheet = false
                    resume()
                },
                onStyle = {
                    showSubtitleSheet = false
                    pauseForSheet()
                    showSubtitleStyleSheet = true
                },
                onSync = {
                    showSubtitleSheet = false
                    pauseForSheet()
                    syncEditMs = subOffset
                    // Set the position before the sheet composes. The ticker starts
                    // a frame later, so the cue list would otherwise centre on the
                    // first cue instead of the line that is actually showing.
                    syncPosition = exo.currentPosition.coerceAtLeast(0L)
                    showSyncSheet = true
                },
                onImportLink = {
                    showSubtitleSheet = false
                    importLink = ""
                    showImportLinkSheet = true
                },
                onImportFile = {
                    showSubtitleSheet = false
                    subtitleImportLauncher.launch(
                        arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*")
                    )
                },
                onDownload = {
                    showSubtitleSheet = false
                    showDownloadSheet = true
                },
                onClose = {
                    showSubtitleSheet = false
                    resume()
                }
            )
        }

        AnimatedVisibility(
            visible = showDownloadSheet,
            enter = fadeIn(Motion.fade(Motion.Standard)) +
                slideInVertically(Motion.travel()) { it / 20 },
            exit = fadeOut(Motion.fade(Motion.Exit)) +
                slideOutVertically(Motion.settle()) { it / 20 }
        ) {
            SubtitleDownloadSheet(
                title = title,
                isTv = episodeList.isNotEmpty(),
                season = currentSubSeason,
                episode = currentSubEpisode,
                year = year,
                onDismiss = {
                    showDownloadSheet = false
                    resumeAfterSheetIfNeeded()
                },
                onPicked = { file, lang ->
                    // Share the download through the FileProvider: a content:// URI is
                    // reliably readable by the player, unlike a bare file:// path.
                    val url = runCatching {
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        ).toString()
                    }.getOrElse { Uri.fromFile(file).toString() }
                    AppLog.i("Subtitles", "Downloaded subtitle ($lang) -> ${file.name} (${file.length()} bytes)")
                    downloadedSubs = downloadedSubs + SubtitleFile(lang, url)
                    // The downloaded track's media id is its URL; select it by key.
                    chooseSubtitle(url, lang.ifBlank { s.subtitles }, lang.ifBlank { null })
                    showDownloadSheet = false
                    Toast.makeText(context, s.done, Toast.LENGTH_SHORT).show()
                    resumeAfterSheetIfNeeded()
                }
            )
        }

        if (showImportLinkSheet) {
            PickerOverlay(
                title = s.extra.subtitleImportLink,
                windowInsets = rememberSymmetricSafeDrawing(),
                onClose = {
                    showImportLinkSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                DownloadField(importLink, s.extra.subtitleImportLinkHint) { importLink = it }
                Spacer(Modifier.height(12.dp))
                GhostPill(s.add) {
                    importSubtitleLink(importLink)
                    showImportLinkSheet = false
                }
            }
        }

        if (showSubtitleStyleSheet) {
            PickerOverlay(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.subtitleStyle,
                onClose = {
                    showSubtitleStyleSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                SubtitleStyleEditor(
                    style = subStyle,
                    onStyleChange = { updateStyle(it) }
                )
            }
        }

        if (showSpeedSheet) {
            PickerOverlay(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.speed,
                onClose = {
                    showSpeedSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                SPEEDS.forEach { speed ->
                    PickerRow(
                        title = speedLabel(speed),
                        selected = SPEEDS[speedIndex] == speed
                    ) {
                        speedIndex = SPEEDS.indexOf(speed)
                        exo.setPlaybackSpeed(speed)
                        SettingsPrefs.setPlaybackSpeed(context, speed)
                        showSpeedSheet = false
                        resumeAfterSheetIfNeeded()
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        if (showAudioSheet) {
            PickerOverlay(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.audio,
                subtitle = activeAudio,
                onClose = {
                    showAudioSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                audioEntries.forEach { entry ->
                    PickerRow(
                        title = entry.label,
                        selected = entry.selected
                    ) {
                        selectAudio(entry.key)
                        showAudioSheet = false
                        resumeAfterSheetIfNeeded()
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = showEpisodeSheet,
            enter = fadeIn(Motion.fade(Motion.Standard)) +
                slideInVertically(Motion.travel()) { it / 20 },
            exit = fadeOut(Motion.fade(Motion.Exit)) +
                slideOutVertically(Motion.settle()) { it / 20 }
        ) {
            val progressRevision = EpisodeProgressStore.revision
            val episodeProgress = remember(watchKeyValue, progressRevision) {
                EpisodeProgressStore.forSeries(context, watchKeyValue)
            }
            EpisodePickerOverlay(
                playingTitle = playingTitle,
                episodes = episodeList,
                currentIndex = episodeIdx,
                progress = episodeProgress,
                onPick = { index ->
                    showEpisodeSheet = false
                    resumeAfterSheetIfNeeded()
                    if (index != episodeIdx) playEpisode(index)
                },
                onClose = {
                    showEpisodeSheet = false
                    resumeAfterSheetIfNeeded()
                },
                onToggleWatched = { index ->
                    // Same long-press behaviour as the detail screen, without
                    // leaving the player.
                    val ep = episodeList.getOrNull(index)
                    if (ep != null) {
                        val key = EpisodeProgressStore.key(watchKeyValue, ep.data)
                        if (episodeProgress[ep.data]?.isFinished == true) {
                            EpisodeProgressStore.clearEpisode(context, key)
                        } else {
                            EpisodeProgressStore.markWatched(context, key)
                        }
                    }
                }
            )
        }

        if (showBoostSheet) {
            PickerOverlay(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.extra.volumeBoost,
                subtitle = s.extra.volumeBoostDesc,
                onClose = {
                    showBoostSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                Text(
                    text = s.extra.volumeBoostDb(volumeBoostDb),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (volumeBoostDb > 0) BitCyan else Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                Slider(
                    value = volumeBoostDb.toFloat(),
                    onValueChange = {
                        val v = it.roundToInt().coerceIn(0, VolumeBoost.MAX_DB.toInt())
                        if (v != volumeBoostDb) {
                            volumeBoostDb = v
                            SettingsPrefs.setVolumeBoostDb(context, v)
                            VolumeBoost.setGainDb(v.toFloat())
                        }
                    },
                    valueRange = 0f..VolumeBoost.MAX_DB,
                    steps = VolumeBoost.MAX_DB.toInt() - 1,
                    colors = SliderDefaults.colors(
                        thumbColor = BitCyan,
                        activeTrackColor = BitCyan
                    )
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 6, 12, 18, 24, 30).forEach { db ->
                        GhostPill(s.extra.volumeBoostDb(db)) {
                            volumeBoostDb = db
                            SettingsPrefs.setVolumeBoostDb(context, db)
                            VolumeBoost.setGainDb(db.toFloat())
                        }
                    }
                }
            }
        }

        if (showSmoothSheet && smoothMotion != null) {
            val status by smoothMotion.status.collectAsState()
            var stats by remember { mutableStateOf<SmoothStats?>(null) }
            LaunchedEffect(smoothMotion) {
                while (true) {
                    stats = snapshotStats(smoothMotion.control)
                    delay(500)
                }
            }
            var showStats by remember { mutableStateOf(showStatsOverlay) }
            val effectiveCap = when {
                screenHz <= 0f -> if (smoothCap == 0) 120 else smoothCap
                smoothCap == 0 -> screenHz.roundToInt()
                else -> minOf(smoothCap, screenHz.roundToInt())
            }
            PickerOverlay(
                windowInsets = rememberSymmetricSafeDrawing(),
                title = s.extra2.smoothMotion,
                subtitle = s.extra2.smoothMotionDesc,
                onClose = {
                    showSmoothSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                Text(
                    text = smoothStatusText(status),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (status is FrameInterpolationStatus.Active) {
                        BitCyan
                    } else {
                        Color.White
                    },
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.extra2.smToggle,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        BitToggle(
                            checked = smoothEnabled,
                            onCheckedChange = {
                                smoothEnabled = it
                                smoothMotion.enabled = it
                                SettingsPrefs.setSmoothMotion(context, it)
                            }
                        )
                    }
                    SmoothDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.extra2.smShowStats,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        BitToggle(
                            checked = showStats,
                            onCheckedChange = {
                                showStats = it
                                showStatsOverlay = it
                                InterfacePrefs.setPlayerShowStats(context, it)
                            }
                        )
                    }
                    SmoothDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = s.extra2.smRateCap,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = s.extra2.smCapEffective(effectiveCap),
                                color = CloudMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChoicePill(label = s.extra2.smMatchScreen, selected = smoothCap == 0) {
                                smoothCap = 0
                                val learned = SettingsPrefs.smoothMotionStableFps(context)
                                smoothMotion.maxFps =
                                    if (learned > 0) minOf(learned, panelMax) else panelMax
                                SettingsPrefs.setSmoothMotionMaxFps(context, 0)
                            }
                            listOf(60, 90, 120).forEach { value ->
                                ChoicePill(label = "$value", selected = smoothCap == value) {
                                    smoothCap = value
                                    smoothMotion.maxFps = value
                                    SettingsPrefs.setSmoothMotionMaxFps(context, value)
                                }
                            }
                        }
                        val screenRounded = screenHz.roundToInt()
                        if (smoothCap != 0 && screenRounded > smoothCap) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = s.extra2.smCapJudder(smoothCap, screenRounded),
                                color = Color(0xFFFFB74D),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = s.extra2.smAutoNote,
                            color = CloudMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = s.extra2.smStats,
                    color = CloudMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                StatGrid(
                    listOf(
                        s.extra2.smSource to (
                            stats?.let { s.extra2.smFpsText(fmtFps(it.sourceFps)) } ?: "-"
                            ),
                        s.extra2.smOutput to (
                            stats?.let { s.extra2.smFpsText(it.outputFps.toString()) } ?: "-"
                            ),
                        s.extra2.smTarget to (
                            stats?.let { s.extra2.smFpsText(it.targetFps.toString()) } ?: "-"
                            ),
                        s.extra2.smScreen to s.extra2.smHzText(screenHz.roundToInt().toString()),
                        s.extra2.smSynthesized to (stats?.synthesized?.toString() ?: "-"),
                        s.extra2.smEmitted to (stats?.emitted?.toString() ?: "-"),
                        s.extra2.smPairs to (stats?.pairs?.toString() ?: "-"),
                        s.extra2.smUnmatched to (
                            stats?.unmatchedPercent?.takeIf { it >= 0 }?.let { "$it%" } ?: "-"
                            )
                    )
                )
                Spacer(Modifier.height(10.dp))
                StatTile(
                    label = s.extra2.smEngine,
                    value = stats?.engine?.takeIf { it.isNotBlank() } ?: "-",
                    modifier = Modifier.fillMaxWidth()
                )
                val unmatched = stats?.unmatchedPercent ?: -1
                if (unmatched >= 8) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = s.extra2.smHardMotion(unmatched),
                        color = Color(0xFFFFB74D),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (showSourceSheet) {
            val currentSourceName = sourceLinks.firstOrNull { it.url == variant.url }
                ?.let { it.name.ifBlank { it.source } }
                ?.takeIf { it.isNotBlank() }
            // Rank and label the sources once per list change instead of on
            // every recomposition; linkHeight and the quality label both run a
            // regex, and the sort calls linkHeight many times.
            val rankedSources = remember(sourceLinks) {
                sourceLinks
                    .map { Triple(it, linkHeight(it), declaredQualityLabel(it)) }
                    .sortedByDescending { it.second }
            }
            PickerOverlayLazy(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.source,
                subtitle = currentSourceName?.let { "${s.extra.sourcesNowPlaying}: $it" },
                onClose = {
                    showSourceSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GhostPill(s.quality) {
                            showSourceSheet = false
                            pauseForSheet()
                            showQualitySheet = true
                        }
                        if (sourcesLoading) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = BitCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                items(rankedSources, key = { it.first.url }) { (link, _, quality) ->
                    val isCurrent = link.url == variant.url
                    val name = link.name.ifBlank { link.source.ifBlank { "Source" } }
                    PickerRow(
                        title = name,
                        subtitle = link.source.takeIf { it.isNotBlank() && !name.equals(it, true) },
                        selected = isCurrent,
                        leading = { PickerBadge(quality, accent = isCurrent) }
                    ) { if (!isCurrent) switchVariant(link) }
                    Spacer(Modifier.height(8.dp))
                }
                if (sourceLinks.isEmpty() && !sourcesLoading) {
                    item {
                        Text(
                            text = s.noPlayableLink,
                            color = CloudMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(14.dp))
                    GhostPill(s.reloadSources) { loadSources(reload = true) }
                }
            }
        }

        if (showQualitySheet) {
            PickerOverlay(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.quality,
                onClose = {
                    showQualitySheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                PickerRow(
                    title = s.auto,
                    selected = maxHeight == 0
                ) { applyMaxHeight(0) }
                videoHeights.forEach { height ->
                    Spacer(Modifier.height(8.dp))
                    PickerRow(
                        title = if (height >= 2160) "4K" else "${height}p",
                        selected = maxHeight == height
                    ) { applyMaxHeight(height) }
                }
            }
        }

        if (showSleepSheet) {
            PickerOverlay(
                    windowInsets = rememberSymmetricSafeDrawing(),
                title = s.extra.sleepTimer,
                subtitle = playingTitle,
                onClose = {
                    showSleepSheet = false
                    resumeAfterSheetIfNeeded()
                }
            ) {
                // 0 disables the timer; the list mirrors what a media app offers, with
                // an "end of episode" that stops after the current title finishes.
                PickerRow(
                    title = s.extra.sleepTimerOff,
                    selected = !sleepEndOfEpisode && sleepRemainingMs == 0L
                ) {
                    sleepRemainingMs = 0L
                    sleepEndOfEpisode = false
                    sleepEpoch++
                    showSleepSheet = false
                    resumeAfterSheetIfNeeded()
                }
                listOf(15, 30, 45, 60).forEach { minutes ->
                    Spacer(Modifier.height(8.dp))
                    PickerRow(
                        title = s.extra.sleepTimerMin(minutes),
                        selected = !sleepEndOfEpisode &&
                            sleepRemainingMs in minutes * 60_000L until (minutes + 1) * 60_000L
                    ) {
                        sleepRemainingMs = minutes * 60_000L
                        sleepEndOfEpisode = false
                        sleepEpoch++
                        showSleepSheet = false
                        resumeAfterSheetIfNeeded()
                    }
                }
                Spacer(Modifier.height(8.dp))
                PickerRow(
                    title = s.extra.sleepTimerEnd,
                    selected = sleepEndOfEpisode
                ) {
                    // Stop when the current episode ends; the listener pauses on
                    // STATE_ENDED instead of guessing a countdown from the duration.
                    sleepRemainingMs = 0L
                    sleepEndOfEpisode = true
                    sleepEpoch++
                    showSleepSheet = false
                    resumeAfterSheetIfNeeded()
                }
            }
        }

        if (showSettingsSheet) {
            // One hub for everything the player can change, like ExoPlayer's
            // settings menu and MX Player's options list. The direct buttons on the
            // action bar are shortcuts into these same sheets, so there is one
            // implementation per concern.
            val closeAndResume = {
                showSettingsSheet = false
                resumeAfterSheetIfNeeded()
            }
            // Opening a subsection keeps the pause; the sub-sheet resumes on close.
            val into: () -> Unit = { showSettingsSheet = false }
            PickerOverlay(
                windowInsets = rememberSymmetricSafeDrawing(),
                title = s.extra2.playbackSettings,
                subtitle = playingTitle,
                onClose = closeAndResume
            ) {
                SheetSection(s.extra2.playbackSection)
                MoreActionRow(
                    R.drawable.ic_player_speed,
                    s.speed,
                    speedLabel(SPEEDS[speedIndex])
                ) {
                    into()
                    showSpeedSheet = true
                }
                Spacer(Modifier.height(8.dp))
                MoreActionRow(
                    R.drawable.ic_player_aspect,
                    s.extra2.aspectLabel,
                    ASPECT_LABELS[aspectIndex]
                ) {
                    aspectIndex = (aspectIndex + 1) % ASPECT_MODES.size
                    bumpControls()
                }
                if (videoHeights.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    MoreActionRow(
                        R.drawable.ic_player_quality,
                        s.quality,
                        if (maxHeight > 0) "${maxHeight}p" else s.auto
                    ) {
                        into()
                        showQualitySheet = true
                    }
                }
                if (apiName != null && !currentData.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    MoreActionRow(R.drawable.ic_player_sources, s.source) {
                        into()
                        showSourceSheet = true
                    }
                }
                Spacer(Modifier.height(8.dp))
                MoreActionRow(
                    R.drawable.ic_player_volume,
                    s.extra.volumeBoost,
                    s.extra.volumeBoostDb(volumeBoostDb)
                ) {
                    into()
                    showBoostSheet = true
                }

                Spacer(Modifier.height(18.dp))
                SheetSection(s.extra2.tracksSection)
                MoreActionRow(R.drawable.ic_player_cc, s.subtitles, activeSubtitle) {
                    into()
                    showSubtitleSheet = true
                }
                if (audioEntries.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    MoreActionRow(R.drawable.ic_player_audio, s.audio, activeAudio) {
                        into()
                        showAudioSheet = true
                    }
                }
                Spacer(Modifier.height(8.dp))
                MoreActionRow(R.drawable.ic_player_subtitle_style, s.subtitleStyle) {
                    into()
                    showSubtitleStyleSheet = true
                }
                if (selectedSideSubtitleUrl != null) {
                    Spacer(Modifier.height(8.dp))
                    MoreActionRow(
                        R.drawable.ic_player_sync,
                        s.subtitleSync,
                        if (subOffset == 0L) null else subtitleOffsetText(subOffset)
                    ) {
                        into()
                        syncEditMs = subOffset
                        // Set before the sheet composes, like the left-rail button.
                        syncPosition = exo.currentPosition.coerceAtLeast(0L)
                        showSyncSheet = true
                    }
                }

                if (smoothMotion != null) {
                    Spacer(Modifier.height(18.dp))
                    SheetSection(s.extra2.smoothMotion)
                    MoreActionRow(
                        R.drawable.ic_player_smooth,
                        s.extra2.smoothMotion,
                        null
                    ) {
                        into()
                        showSmoothSheet = true
                    }
                }

                Spacer(Modifier.height(18.dp))
                SheetSection(s.extra2.toolsSection)
                if (episodeList.isNotEmpty()) {
                    MoreActionRow(R.drawable.ic_player_episodes, s.episodes) {
                        into()
                        showEpisodeSheet = true
                    }
                    Spacer(Modifier.height(8.dp))
                }
                MoreActionRow(
                    R.drawable.ic_player_download,
                    when {
                        downloadState == Download.STATE_COMPLETED -> s.extra.downloaded
                        downloadState == Download.STATE_QUEUED ||
                            downloadState == Download.STATE_DOWNLOADING ->
                            s.extra.downloading(downloadPercent)
                        else -> s.extra.download
                    }
                ) {
                    when (downloadState) {
                        Download.STATE_COMPLETED,
                        Download.STATE_QUEUED,
                        Download.STATE_DOWNLOADING -> {
                            confirmRemoveDownload = true
                        }
                        else -> {
                            OfflineStore.enqueue(
                                context,
                                variant.url,
                                OfflineStore.mimeForType(variant.type),
                                title
                            )
                            downloadState = Download.STATE_QUEUED
                            closeAndResume()
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                MoreActionRow(
                    R.drawable.ic_player_sleep,
                    s.extra.sleepTimer,
                    when {
                        sleepEndOfEpisode -> s.extra.sleepTimerEnd
                        sleepRemainingMs > 0 -> sleepLabel(s.extra, sleepRemainingMs)
                        else -> null
                    }
                ) {
                    // The sleep sheet resumes playback on its own close.
                    showSettingsSheet = false
                    showSleepSheet = true
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Spacer(Modifier.height(8.dp))
                    MoreActionRow(R.drawable.ic_player_pip, s.extra.pictureInPicture) {
                        showSettingsSheet = false
                        resumeAfterSheetIfNeeded()
                        enterPip()
                    }
                }
                Spacer(Modifier.height(8.dp))
                MoreActionRow(R.drawable.ic_player_external, s.extra.externalPlayer) {
                    // Handing the stream to another app must silence the internal
                    // player; resuming it here left both playing at once.
                    showSettingsSheet = false
                    resumeAfterSheet = false
                    sheetPauseHeld = false
                    runCatching { exo.pause() }
                    openInExternalPlayer()
                }
            }
        }

        if (confirmRemoveDownload) {
            ConfirmDialog(
                title = s.extra.downloadsRemove,
                message = s.extra.removeDownloadConfirm,
                confirmLabel = s.extra.downloadsRemove,
                cancelLabel = s.cancel,
                onConfirm = {
                    confirmRemoveDownload = false
                    OfflineStore.remove(context, variant.url)
                    downloadState = Download.STATE_STOPPED
                    showSettingsSheet = false
                    resumeAfterSheetIfNeeded()
                },
                onCancel = { confirmRemoveDownload = false }
            )
        }
    }
    PlayerSheets()
}

/**
 * [BackHandler] kept in its own small composable. Calling it directly inside the
 * huge PlayerScreen method made the register allocator reuse a reference
 * register for the default-mask int and emit a primitive move from it, which
 * ART's verifier rejects as a copy-cat1 type error. Here the call has no default
 * arguments, so that mask does not exist.
 */
@Composable
private fun PlayerBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

/** Human readable sleep-timer countdown, e.g. "15m 12s left". */
private fun sleepLabel(extra: BitStringsExtra, ms: Long): String {
    val m = ms / 60_000L
    val s = (ms % 60_000L) / 1_000L
    return extra.sleepTimerActive(m.toInt(), s.toInt())
}

@Composable
private fun GhostPill(label: String, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(InkSurfaceVariant)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun LangChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan else InkSurfaceVariant,
        animationSpec = tween(180),
        label = "langChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Ink else Color.White,
        animationSpec = tween(180),
        label = "langChipFg"
    )
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .glassSurface(RoundedCornerShape(50), tint = bg)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private data class SubtitleEntry(
    val key: String,
    val label: String,
    val lang: String? = null,
    val selected: Boolean
)

private data class AudioEntry(
    val key: String,
    val label: String,
    val selected: Boolean
)

@Composable
private fun SubtitleRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) BitCyan.copy(alpha = 0.16f) else InkSurfaceVariant.copy(alpha = 0.5f),
        animationSpec = tween(180),
        label = "rowBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) BitCyan else Color.White,
        animationSpec = tween(180),
        label = "rowFg"
    )
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SmoothCornerShape(14.dp))
                .background(bg)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Text(text = "✓", color = BitCyan, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun CircleButton(icon: Int, size: Int = 42, contentDescription: String? = null, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .size(size.dp)
            .glassSurface(RoundedCornerShape(50), tint = Color(0x59000000))
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size((size * 0.52f).dp)
            )
        }
    }
}

/**
 * Transport button that seeks by the configured step on tap, and keeps seeking
 * while it is held (CloudStream-style hold-to-seek).
 */
@Composable
private fun SeekHoldButton(
    icon: Int,
    contentDescription: String?,
    direction: Int,
    stepMs: Long,
    onSeek: (Long) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(120),
        label = "seekHoldScale"
    )
    Box(
        modifier = Modifier
            .size(56.dp)
            .scale(scale)
            .glassSurface(RoundedCornerShape(50), tint = Color(0x59000000))
            .pointerInput(direction, stepMs) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    onSeek(direction * stepMs)
                    val start = System.currentTimeMillis()
                    var last = start
                    try {
                        while (true) {
                            val event = withTimeoutOrNull(45L) { awaitPointerEvent() }
                            if (event == null) {
                                val now = System.currentTimeMillis()
                                // Hold long enough: keep stepping every 120ms.
                                if (now - start >= 400L && now - last >= 120L) {
                                    onSeek(direction * stepMs)
                                    last = now
                                }
                                continue
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(29.dp)
        )
    }
}

@Composable
private fun PlayPauseButton(isPlaying: Boolean, buffering: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .size(74.dp)
            .glassSurface(RoundedCornerShape(50), tint = GlassTint)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // Buffering shows on the button itself (like CloudStream) so the
            // control reads as one element instead of a separate floating spinner.
            Crossfade(targetState = buffering, animationSpec = tween(160), label = "bufferState") { busy ->
                if (busy) {
                    androidx.compose.material3.CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    Crossfade(targetState = isPlaying, animationSpec = tween(160), label = "playPause") { playing ->
                        Icon(
                            painter = painterResource(
                                if (playing) R.drawable.ic_player_pause else R.drawable.ic_player_play
                            ),
                            contentDescription = if (playing) s.extra.playerPause else s.extra.playerPlay,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Box(
        modifier = Modifier
            .glassSurface(RoundedCornerShape(50), tint = Color(0x59000000))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Resolution pill placeholder while the player reports the video size. */
@Composable
private fun InfoPillLoading() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x59000000))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun OptionChip(
    icon: Int,
    label: String?,
    active: Boolean,
    contentDescription: String? = null,
    onClick: () -> Unit
) {
    val iconOnly = label == null
    val bg by animateColorAsState(
        targetValue = when {
            active -> BitCyan.copy(alpha = if (iconOnly) 0.34f else 0.22f)
            iconOnly -> Color(0x73000000)
            else -> Color(0x40000000)
        },
        animationSpec = tween(180),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) BitCyan else Color.White,
        animationSpec = tween(180),
        label = "chipFg"
    )
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .glassSurface(RoundedCornerShape(50), tint = bg)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (iconOnly) 13.dp else 15.dp,
                vertical = if (iconOnly) 11.dp else 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(if (iconOnly) 22.dp else 20.dp)
            )
            if (!iconOnly) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label.orEmpty(),
                    color = fg,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/** One row inside the player's playback settings sheet: icon, label, value. */
@Composable
private fun MoreActionRow(
    icon: Int,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    PickerRow(
        title = title,
        subtitle = subtitle,
        showChevron = true,
        leading = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        },
        onClick = onClick
    )
}

/** A small muted section heading inside the player settings sheet. */
@Composable
private fun SheetSection(title: String) {
    Text(
        text = title,
        color = Color(0xFF9AA3B2),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun PlayerError(
    message: String,
    url: String,
    canNextSource: Boolean,
    onRetry: () -> Unit,
    onNextSource: () -> Unit,
    onCopy: () -> Unit,
    onOpen: () -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6000000))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = s.playbackErrorTitle,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(text = message, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            text = url,
            color = CloudFaint,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorButton(s.retry) { onRetry() }
            if (canNextSource) ErrorButton(s.tryAnotherSource) { onNextSource() }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorButton(s.copyLink) { onCopy() }
            ErrorButton(s.openInBrowser) { onOpen() }
        }
    }
}

@Composable
private fun ErrorButton(label: String, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x33FFFFFF))
    ) {
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}


/**
 * The gesture HUD (speed boost / brightness / volume). The three values are read
 * through lambdas inside this layer, so during a slide only this layer recomposes
 * instead of the whole player overlay.
 */
@Composable
private fun BoxScope.GestureHudLayer(
    speedBoost: () -> Boolean,
    brightness: () -> Float,
    volume: () -> Float,
    zoom: () -> Float = { -1f }
) {
    when {
        speedBoost() -> GestureHud(
            icon = R.drawable.ic_player_speed,
            label = "2× ▶▶",
            level = null,
            modifier = Modifier.align(Alignment.Center).offset(y = (-104).dp)
        )
        zoom() >= 0f -> {
            val value = zoom()
            GestureHud(
                icon = R.drawable.ic_player_aspect,
                label = String.format(Locale.US, "%.2f×", value),
                level = null,
                modifier = Modifier.align(Alignment.Center).offset(y = (-104).dp)
            )
        }
        brightness() >= 0f -> {
            val level = brightness()
            GestureHud(
                icon = R.drawable.ic_player_brightness,
                label = "${(level * 100).roundToInt()}%",
                level = level,
                modifier = Modifier.align(Alignment.Center).offset(y = (-104).dp)
            )
        }
        volume() >= 0f -> {
            val level = volume()
            GestureHud(
                icon = R.drawable.ic_player_volume,
                label = "${(level * 100).roundToInt()}%",
                level = level,
                modifier = Modifier.align(Alignment.Center).offset(y = (-104).dp)
            )
        }
    }
}

/** The scrub preview pill; its own scope so it redraws per drag frame. */
@Composable
private fun BoxScope.SeekPreviewLayer(previewMs: () -> Long?, player: Player) {
    val target = previewMs() ?: return
    val deltaMs = target - player.currentPosition
    val deltaLabel = if (abs(deltaMs) < 1000L) {
        ""
    } else {
        "  ${if (deltaMs > 0) "+" else "−"}${abs(deltaMs) / 1000}s"
    }
    Box(
        modifier = Modifier
            .align(Alignment.Center)
            .offset(y = (-104).dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC000000))
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(
            text = formatTime(target) + deltaLabel,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GestureHud(
    icon: Int,
    label: String,
    level: Float?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(SmoothCornerShape(18.dp))
            .background(Color(0xB3000000))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (level != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x55FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(level.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(BitCyan)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleDownloadSheet(
    title: String,
    isTv: Boolean,
    season: Int?,
    episode: Int?,
    year: Int?,
    onDismiss: () -> Unit,
    onPicked: (File, String) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(title) }
    var language by remember {
        // Default to the user's preferred subtitle language, then the device
        // language, so the first search already targets the right track.
        mutableStateOf(
            SettingsPrefs.preferredSubtitleLang(context)
                ?: Locale.getDefault().language.let { if (it == "in") "id" else it }
        )
    }
    var busy by remember { mutableStateOf(false) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var hits by remember { mutableStateOf<List<SubtitleHit>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    // Whether any account/key provider is ready; when none is, the panel nudges
    // the user towards the settings page so OpenSubtitles and SubDL rows can join.
    val anyAccount = remember {
        SubtitleSources.all.any {
            it.authKind != SubtitleAuthKind.FREE && it.isConfigured(context)
        }
    }

    // Search what is playing, so the sheet opens with results instead of asking
    // for a tap. The button below still re-runs it after the query is edited.
    fun runSearch() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            val imdb = runCatching {
                TmdbMeta.imdbId(query.trim(), year, isTv)
            }.getOrNull()
            val imdbId = imdb?.removePrefix("tt")?.toIntOrNull()
            hits = SubtitleSources.searchAll(
                context,
                SubtitleRequest(
                    query = query.trim(),
                    language = language.trim().ifBlank { null },
                    imdbId = imdbId,
                    year = if (isTv) null else year,
                    season = season?.takeIf { it > 0 },
                    episode = episode?.takeIf { it > 0 },
                    isTv = isTv
                )
            ).sortedWith(compareByDescending<SubtitleHit> { it.downloads }.thenBy { it.providerName })
            busy = false
            if (hits.isEmpty()) {
                error = s.noResults(query.trim())
            }
        }
    }

    LaunchedEffect(Unit) {
        if (query.isNotBlank()) runSearch()
    }

    PickerSplitOverlay(
        title = s.downloadSubtitles,
        subtitle = s.extra2.subtitleProvidersHint,
        onClose = onDismiss,
        panel = {
            item { PickerSectionLabel(s.search) }
            item { Spacer(Modifier.height(8.dp)) }
            item { DownloadField(query, s.search) { query = it } }
            item { Spacer(Modifier.height(8.dp)) }
            item { DownloadField(language, "en") { language = it } }
            item { Spacer(Modifier.height(6.dp)) }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("", "en", "id", "es", "fr", "de", "ar").forEach { code ->
                        val label = if (code.isEmpty()) s.all else flagForLanguage(code) ?: code.uppercase()
                        LangChip(label = label, selected = language.trim() == code) { language = code }
                    }
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GhostPill(s.search) { runSearch() }
                    if (busy) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = BitCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            error?.let {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = CloudMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (!anyAccount) {
                item {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = s.extra2.subtitleAddAccountHint,
                        color = CloudFaint,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        content = {
            if (isTv && (season ?: 0) > 0) {
                item {
                    Text(
                        text = "S${season}E${episode ?: 1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BitCyan
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
            // One merged list; each row shows which provider it came from.
            hits.forEach { hit ->
                item(key = "${hit.providerId}:${hit.token}") {
                    SubtitleResultRow(
                        title = hit.release?.takeIf { it.isNotBlank() }
                            ?: hit.name.ifBlank { "Subtitle" },
                        meta = listOfNotNull(
                            hit.providerName,
                            hit.language.takeIf { it.isNotBlank() }?.let { code ->
                                flagForLanguage(code) ?: code.uppercase()
                            },
                            if (hit.hearingImpaired) s.extra2.subtitleHearingImpaired else null,
                            hit.format?.takeIf { it.isNotBlank() }?.uppercase(),
                            hit.downloads.takeIf { it > 0 }?.let { "⬇ $it" }
                        ).joinToString(" • "),
                        downloading = downloadingId == "${hit.providerId}:${hit.token}",
                        onClick = {
                            if (!busy) {
                                busy = true
                                downloadingId = "${hit.providerId}:${hit.token}"
                                error = null
                                scope.launch {
                                    val file = SubtitleSources.byId(hit.providerId)
                                        ?.download(context, hit)
                                    busy = false
                                    downloadingId = null
                                    if (file == null) {
                                        AppLog.w(
                                            "Subtitles",
                                            "Download failed from ${hit.providerName} (${hit.language})"
                                        )
                                        error = if (hit.providerId == OpenSubtitlesSource.id) {
                                            // Most common cause: not signed in.
                                            s.osHint
                                        } else {
                                            s.extra.subtitleDownloadFailed
                                        }
                                    } else {
                                        onPicked(file, hit.language)
                                    }
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (busy && hits.isEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = BitCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = s.loading,
                            color = CloudMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            if (hits.isEmpty() && !busy && error == null) {
                item {
                    Text(
                        text = s.extra.subtitleSearchHint,
                        color = CloudMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    )
}

/** One downloadable subtitle result: title, meta line, and a download glyph. */
@Composable
private fun SubtitleResultRow(
    title: String,
    meta: String,
    downloading: Boolean,
    onClick: () -> Unit
) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(14.dp), tint = InkSurfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = CloudMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (downloading) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = BitCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text("⬇", color = BitCyan)
            }
        }
    }
}

@Composable
private fun DownloadField(value: String, placeholder: String, onChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SmoothCornerShape(14.dp))
            .background(InkSurfaceVariant)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = CloudFaint, style = MaterialTheme.typography.bodyLarge)
        }
        BasicTextField(
            value = value,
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

/**
 * Draws the current side-loaded subtitle line. This is what makes the delay work
 * live: the chosen line is shifted by the offset at render time, instead of being
 * baked into the stream (which media3 never re-parses). The ticker lives here so
 * a moving subtitle does not recompose the whole player.
 */
/**
 * The seek bar plus its position/duration labels. It ticks itself so the
 * frequently changing position never recomposes the player controls.
 */
@Composable
private fun PlayerProgressRow(exo: Player, onSeek: (Long) -> Unit) {
    val s = LocalStrings.current
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    LaunchedEffect(exo) {
        while (true) {
            position = exo.currentPosition.coerceAtLeast(0L)
            duration = exo.duration.coerceAtLeast(0L)
            delay(200)
        }
    }
    PlayerSeekBar(
        positionMs = position,
        durationMs = duration,
        contentDescription = s.extra.playbackSeek,
        onSeek = onSeek
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatTime(position),
            color = Color.White,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodySmall
        )
        Text(formatTime(duration), color = CloudMuted, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The contextual skip chip ("Skip intro" / recap / credits). It runs its own
 * position ticker so the refresh only recomposes this small row. Real
 * TheIntroDB stamps win; the manual seconds setting is the fallback.
 */
@Composable
private fun SkipButton(
    exo: Player,
    stamps: List<SkipStamps.Stamp>,
    fallbackSeconds: Int,
    onInteraction: () -> Unit
) {
    val s = LocalStrings.current
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(exo, stamps) {
        while (true) {
            pos = exo.currentPosition.coerceAtLeast(0L)
            delay(300)
        }
    }
    val stamp = stamps.firstOrNull { pos >= it.startMs && pos < it.endMs }
    val label = when {
        stamp != null -> when (stamp.kind) {
            SkipStamps.Kind.Intro -> s.skipIntroButton
            SkipStamps.Kind.Recap -> s.extra.skipRecapButton
            SkipStamps.Kind.Credits -> s.extra.skipCreditsButton
            SkipStamps.Kind.Preview -> s.extra.skipPreviewButton
        }
        fallbackSeconds > 0 && pos in 1L..(fallbackSeconds * 1000L) -> s.skipIntroButton
        else -> null
    }
    // Keep the last label so the chip does not flash empty during its exit.
    var lastLabel by remember { mutableStateOf("") }
    SideEffect { if (label != null) lastLabel = label }
    // Animate in/out so the seek bar below does not jump when the button appears.
    AnimatedVisibility(
        visible = label != null,
        enter = fadeIn(Motion.fade(Motion.Standard)) + expandVertically(),
        exit = fadeOut(Motion.fade(Motion.Exit)) + shrinkVertically()
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OptionChip(
                    icon = R.drawable.ic_player_skip_intro,
                    label = lastLabel,
                    active = false
                ) {
                    if (stamp != null) {
                        val end = stamp.endMs.coerceAtMost(exo.duration.coerceAtLeast(0L))
                        exo.seekTo(if (end > 0) end else stamp.endMs)
                    } else {
                        val end = exo.duration.coerceAtLeast(0L)
                        exo.seekTo((exo.currentPosition + fallbackSeconds * 1000L).coerceIn(0L, end))
                    }
                    onInteraction()
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun PlayerSubtitleOverlay(
    exo: Player,
    cues: List<SubtitleCue>,
    offsetMs: Long,
    style: SubtitleStyle,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(exo, cues) {
        while (true) {
            positionMs = exo.currentPosition.coerceAtLeast(0L)
            delay(100)
        }
    }

    // The line to show right now: the last cue that has started once the delay is
    // added. Cues without a duration stay up until the next one.
    val line = remember(cues, positionMs, offsetMs) {
        subtitleLineAt(cues, positionMs, offsetMs)?.text
    }

    if (line != null) {
        val bottomPad by animateDpAsState(
            targetValue = style.elevationDp.dp + if (controlsVisible) SUBTITLE_RAISED_LIFT.dp else 0.dp,
            label = "subtitleBottomPad"
        )
        Box(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(rememberSymmetricSafeDrawing())
                .padding(horizontal = 24.dp)
                .padding(bottom = bottomPad),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(SmoothCornerShape(8.dp))
                    .background(
                        if (style.background) Color.Black.copy(alpha = 0.55f) else Color.Transparent
                    )
                    .padding(
                        horizontal = if (style.background) 12.dp else 0.dp,
                        vertical = if (style.background) 5.dp else 0.dp
                    )
            ) {
                Text(
                    text = if (style.uppercase) line.uppercase() else line,
                    color = Color(style.textColor),
                    fontSize = style.fontSizeSp.sp,
                    fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        shadow = if (style.outline) Shadow(Color.Black, Offset(2f, 2f), 5f) else null
                    )
                )
            }
        }
    }
}

/** One poll of the interpolation engine's counters while the sheet is open. */
private data class SmoothStats(
    val sourceFps: Float,
    val outputFps: Int,
    val targetFps: Int,
    val synthesized: Long,
    val emitted: Long,
    val pairs: Long,
    val unmatchedPercent: Int,
    val engine: String,
    val active: Boolean
)

@Composable
private fun smoothStatusText(status: FrameInterpolationStatus?): String {
    val s = LocalStrings.current
    return when (status) {
        null, FrameInterpolationStatus.Disabled -> s.extra2.smOff
        FrameInterpolationStatus.NeedsRestart -> s.extra2.smNeedsRestart
        FrameInterpolationStatus.Measuring -> s.extra2.smMeasuring
        is FrameInterpolationStatus.Active -> {
            val base = s.extra2.smActive(status.sourceFps, status.outputFps)
            when (status.limit) {
                FrameInterpolationStatus.RateLimit.SCREEN ->
                    "$base · ${s.extra2.smHeldByScreen(status.targetFps)}"
                FrameInterpolationStatus.RateLimit.RESOLUTION ->
                    "$base · ${s.extra2.smHeldByResolution(status.targetFps)}"
                FrameInterpolationStatus.RateLimit.NONE -> base
            }
        }
        is FrameInterpolationStatus.NotNeeded -> s.extra2.smNotNeeded(status.playingFps)
        FrameInterpolationStatus.Live -> s.extra2.smLive
        FrameInterpolationStatus.Hdr -> s.extra2.smHdr
        FrameInterpolationStatus.Hot -> s.extra2.smHot
        FrameInterpolationStatus.BatterySaver -> s.extra2.smBattery
        FrameInterpolationStatus.CannotKeepUp -> s.extra2.smCannotKeepUp
        FrameInterpolationStatus.Unsupported -> s.extra2.smGpuUnsupported
    }
}

@Composable
private fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Text(
            text = label,
            color = if (selected) Ink else Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) BitCyan else InkSurfaceVariant)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun SmoothDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0x1AFFFFFF))
    )
}

/** Label/value tiles in two columns, so the stats read like a panel, not a list. */
@Composable
private fun StatGrid(rows: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (label, value) ->
                    StatTile(label, value, Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(InkSurfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            color = CloudMuted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun fmtFps(value: Float): String = String.format(Locale.US, "%.2f", value)

/**
 * A plain readout of what the interpolation engine is doing. Drag it anywhere on
 * the screen; tap it to expand the counters. It is deliberately not a decorated
 * card: it is meant to be read, and it stays put while the rest of the chrome is
 * hidden.
 */
@Composable
private fun BoxScope.TelemetryOverlay(
    smoothMotion: SmoothMotion,
    screenHz: Float,
    onOpen: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val status by smoothMotion.status.collectAsState()
    var stats by remember { mutableStateOf<SmoothStats?>(null) }
    LaunchedEffect(smoothMotion) {
        while (true) {
            stats = snapshotStats(smoothMotion.control)
            delay(500)
        }
    }
    var expanded by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var offset by remember {
        mutableStateOf(
            with(density) {
                Offset(
                    InterfacePrefs.statsX(context).dp.toPx(),
                    InterfacePrefs.statsY(context).dp.toPx()
                )
            }
        )
    }
    val screenWidth = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeight = with(density) { configuration.screenHeightDp.dp.toPx() }
    fun clamp(value: Offset): Offset = Offset(
        value.x.coerceIn(0f, (screenWidth - size.width).coerceAtLeast(0f)),
        value.y.coerceIn(0f, (screenHeight - size.height).coerceAtLeast(0f))
    )
    LaunchedEffect(screenWidth, screenHeight, size) {
        offset = clamp(offset)
    }
    val active = status is FrameInterpolationStatus.Active
    Column(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        with(density) {
                            InterfacePrefs.setStatsX(context, offset.x.toDp().value)
                            InterfacePrefs.setStatsY(context, offset.y.toDp().value)
                        }
                    }
                ) { change, drag ->
                    change.consume()
                    offset = clamp(offset + drag)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { expanded = !expanded }
            }
            .widthIn(max = 300.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x99000000))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = smoothStatusText(status),
                color = if (active) BitCyan else Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (expanded) "▾" else "⋯",
                color = Color(0xFF9AA3B2),
                style = MaterialTheme.typography.labelMedium
            )
        }
        if (!expanded) {
            telemetryDetail(s.extra2, stats, screenHz)?.let { detail ->
                Text(
                    text = detail,
                    color = Color(0xFF9AA3B2),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        } else {
            Spacer(Modifier.height(8.dp))
            TelemetryTable(
                rows = listOf(
                    s.extra2.smShortSource to (stats?.let { fmtFps(it.sourceFps) } ?: "-"),
                    s.extra2.smShortOutput to (stats?.outputFps?.toString() ?: "-"),
                    s.extra2.smShortTarget to (stats?.targetFps?.toString() ?: "-"),
                    s.extra2.smShortScreen to (
                        if (screenHz > 0f) screenHz.roundToInt().toString() else "-"
                        ),
                    s.extra2.smShortDrawn to (stats?.synthesized?.toString() ?: "-"),
                    s.extra2.smShortEmitted to (stats?.emitted?.toString() ?: "-"),
                    s.extra2.smShortPairs to (stats?.pairs?.toString() ?: "-"),
                    s.extra2.smShortUnmatched to (
                        stats?.unmatchedPercent?.takeIf { it >= 0 }?.let { "$it%" } ?: "-"
                        )
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${s.extra2.smEngine} ${stats?.engine?.takeIf { it.isNotBlank() } ?: "-"}",
                color = Color(0xFF9AA3B2),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Pressable(onClick = onOpen) {
                Text(
                    text = s.extra2.smOpenSheet,
                    color = BitCyan,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** Screen rate, drawn/emitted frames and the unmatched share, in one tight line. */
private fun telemetryDetail(
    s: BitStringsExtra2,
    stats: SmoothStats?,
    screenHz: Float
): String? {
    if (stats == null) return null
    val hz = if (screenHz > 0f) s.smHzText(screenHz.roundToInt().toString()) else null
    val frames = "${stats.synthesized}/${stats.emitted}"
    val unmatched = if (stats.unmatchedPercent >= 0) "${stats.unmatchedPercent}%" else null
    return listOfNotNull(hz, frames, unmatched).joinToString(" · ")
}

/**
 * The player chip. It collects the status itself, so a status change repaints the
 * chip and not the whole player.
 */
@Composable
private fun SmoothMotionChip(smoothMotion: SmoothMotion, onClick: () -> Unit) {
    val s = LocalStrings.current
    val status by smoothMotion.status.collectAsState()
    OptionChip(
        icon = R.drawable.ic_player_smooth,
        label = null,
        active = status is FrameInterpolationStatus.Active,
        contentDescription = s.extra2.smoothMotion,
        onClick = onClick
    )
}

/** One read of the engine counters, shared by the overlay and the sheet. */
private fun snapshotStats(control: FrameInterpolationControl): SmoothStats = SmoothStats(
    sourceFps = control.sourceFps,
    outputFps = control.outputFps,
    targetFps = control.targetFps,
    synthesized = control.synthesized,
    emitted = control.emitted,
    pairs = control.pairs,
    unmatchedPercent = control.unmatchedPercent,
    engine = control.engine,
    active = control.active
)

/** The highest refresh rate the panel advertises at its current resolution. */
private fun maxDisplayHz(context: Context): Float {
    val display = context.getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 120f
    return runCatching {
        val current = display.mode
        display.supportedModes
            .filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
            .maxOf { it.refreshRate }
    }.getOrDefault(120f)
}

/**
 * Sets the window's preferred display mode to the closest rate. The system may
 * ignore it on some phones, but where it works the panel and the interpolated
 * output run at the same rate, which is what removes the periodic hitch.
 */
private fun applyPreferredMode(activity: Activity?, targetHz: Float) {
    val window = activity?.window ?: return
    val display = activity.getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
    val modes = runCatching { display.supportedModes }.getOrNull() ?: return
    if (modes.isEmpty()) return
    val attrs = window.attributes
    if (targetHz <= 0f) {
        attrs.preferredDisplayModeId = 0
    } else {
        // Prefer a mode at the current resolution: switching to a rate that only
        // exists at another size would resize the panel and glitch the picture.
        val current = runCatching { display.mode }.getOrNull()
        val sameSize = if (current != null) {
            modes.filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
        } else {
            emptyList()
        }
        val candidates = sameSize.ifEmpty { modes.toList() }
        val best = candidates.minByOrNull { abs(it.refreshRate - targetHz) } ?: return
        attrs.preferredDisplayModeId = best.modeId
    }
    window.attributes = attrs
}

/** The panel's current refresh rate, updated when the system switches modes. */
@Composable
private fun rememberDisplayRefreshRate(context: Context): Float {
    val manager = remember(context) { context.getSystemService(DisplayManager::class.java) }
    var hz by remember {
        mutableFloatStateOf(
            manager?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 0f
        )
    }
    DisposableEffect(manager) {
        if (manager == null) return@DisposableEffect onDispose {}
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    hz = manager.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: hz
                }
            }
        }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return hz
}

/** A dense two-column label/value table for the expanded readout. */
@Composable
private fun TelemetryTable(rows: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (label, value) ->
                    TelemetryCell(label, value, Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TelemetryCell(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = Color(0xFF7A8494),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(34.dp)
        )
        Text(
            text = value,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
