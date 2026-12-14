package com.bitstream.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.AppLanguage
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.data.OnboardingPrefs
import com.bitstream.app.data.PlayRequest
import com.bitstream.app.engine.UpdateBus
import com.bitstream.app.ui.components.BitTab
import com.bitstream.app.ui.components.NoticeHost
import com.bitstream.app.ui.glass.BitGlassNavigationBar
import com.bitstream.app.ui.glass.GlassPolicy
import com.bitstream.app.ui.glass.appBackdrop
import com.bitstream.app.ui.glass.rememberAppBackdrop
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.i18n.stringsFor
import com.bitstream.app.ui.navigation.LibraryTabRequest
import com.bitstream.app.ui.navigation.Route
import com.bitstream.app.ui.navigation.rememberAppNavigator
import com.bitstream.app.ui.navigation.rememberNavFoldState
import com.bitstream.app.ui.screens.detail.LiveDetailScreen
import com.bitstream.app.ui.screens.category.CategoryScreen
import com.bitstream.app.ui.screens.home.HomeScreen
import com.bitstream.app.ui.screens.library.LibraryScreen
import com.bitstream.app.ui.screens.onboarding.OnboardingScreen
import com.bitstream.app.ui.screens.player.MiniPlayer
import com.bitstream.app.ui.screens.player.NowPlaying
import com.bitstream.app.ui.screens.player.PlaybackController
import com.bitstream.app.ui.screens.player.PlayerScreen
import com.bitstream.app.ui.screens.providers.ProvidersScreen
import com.bitstream.app.ui.screens.search.SearchScreen
import com.bitstream.app.ui.screens.settings.AboutScreen
import com.bitstream.app.ui.screens.settings.BackupScreen
import com.bitstream.app.ui.screens.settings.BugReportScreen
import com.bitstream.app.ui.screens.settings.InterfaceSettingsScreen
import com.bitstream.app.ui.screens.settings.LanguageScreen
import com.bitstream.app.ui.screens.settings.LogsScreen
import com.bitstream.app.ui.screens.settings.NetworkSettingsScreen
import com.bitstream.app.ui.screens.settings.OnlineSubtitlesScreen
import com.bitstream.app.ui.screens.settings.PlayerSettingsScreen
import com.bitstream.app.ui.screens.settings.SettingsScreen
import com.bitstream.app.ui.screens.settings.SubtitleSettingsScreen
import com.bitstream.app.ui.screens.update.UpdateHost
import com.bitstream.app.ui.theme.BitstreamTheme
import com.bitstream.app.ui.theme.Ink
import com.lagradost.cloudstream3.CommonActivity

class MainActivity : ComponentActivity() {
    /** Set from a `bitstream://` link and consumed once the navigator exists. */
    private val deepLink = mutableStateOf<Uri?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        deepLink.value = intent?.data?.takeIf { it.scheme == DEEP_LINK_SCHEME }
        enableEdgeToEdge()
        CommonActivity.activity = this

        setContent {
            val context = LocalContext.current
            val configuration = LocalConfiguration.current
            val lang = remember(configuration) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    configuration.locales[0].language
                } else {
                    @Suppress("DEPRECATION")
                    configuration.locale.language
                }
            }
            var onboarding by remember { mutableStateOf(!OnboardingPrefs.isDone(context)) }

            CompositionLocalProvider(LocalStrings provides stringsFor(lang)) {
                BitstreamTheme {
                    val s = LocalStrings.current

                    UpdateHost()

                    if (onboarding) {
                        OnboardingScreen(
                            onFinish = {
                                OnboardingPrefs.setDone(context, true)
                                onboarding = false
                            }
                        )
                    } else {
                        val nav = rememberAppNavigator(BitTab.Home)
                        val appBackdrop = rememberAppBackdrop()
                        val navFold = rememberNavFoldState()
                        // Effects can be turned off in Settings; the revision read
                        // makes the nav and the backdrop react without a restart.
                        val interfaceRevision = InterfacePrefs.revision
                        val glassEnabled = remember(interfaceRevision) {
                            GlassPolicy.effectsEnabled(context)
                        }
                        // A folded bar always comes back on a tab change, so the
                        // new page never starts with the nav out of reach.
                        LaunchedEffect(nav.tab) { navFold.reset() }
                        val foldFraction by animateFloatAsState(
                            targetValue = if (navFold.isFolded) 1f else 0f,
                            animationSpec = spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navFold"
                        )
                        val foldDistancePx = with(LocalDensity.current) { 150.dp.toPx() }
                        // Where the nav bar sits, so the mini player rides above it
                        // and drops to the bottom when the bar folds away.
                        val navBlockPx = with(LocalDensity.current) { 80.dp.toPx() }
                        val nowPlaying = PlaybackController.nowPlaying
                        // Kept for the exit animation: when the session stops, the
                        // current value goes null, but the bar must still slide out
                        // with its artwork and labels rather than blink away.
                        var lastNowPlaying by remember { mutableStateOf<NowPlaying?>(null) }
                        LaunchedEffect(nowPlaying) {
                            if (nowPlaying != null) lastNowPlaying = nowPlaying
                        }
                        val miniPlaying = PlaybackController.isPlaying
                        val miniBuffering = PlaybackController.isBuffering
                        BackHandler(enabled = nav.hasOverlay) { nav.back() }

                        val pendingDeepLink = deepLink.value
                        LaunchedEffect(pendingDeepLink, nav) {
                            val uri = pendingDeepLink ?: return@LaunchedEffect
                            deepLink.value = null
                            // Launcher shortcuts and share links both arrive here:
                            // the host picks a tab, otherwise it is a detail link.
                            when (uri.host) {
                                "search" -> nav.selectTab(BitTab.Search)
                                "library", "continue" -> nav.selectTab(BitTab.Library)
                                else -> {
                                    val api = uri.getQueryParameter("api")
                                    val url = uri.getQueryParameter("url")
                                    if (!api.isNullOrBlank() && !url.isNullOrBlank()) {
                                        nav.push(Route.LiveDetail(api, url))
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize().background(Ink)) {
                            AnimatedContent(
                                targetState = nav.current,
                                modifier = Modifier
                                    .fillMaxSize()
                                    // The page background must be recorded by the
                                    // backdrop layer. With .background(Ink) before the
                                    // recorder, Home and Search sampled a transparent
                                    // layer: the glass only tinted the sharp text
                                    // behind it instead of blurring it.
                                    .then(
                                        if (nav.hasOverlay || !glassEnabled) Modifier
                                        else Modifier.appBackdrop(appBackdrop)
                                    )
                                    .nestedScroll(navFold)
                                    .background(Ink),
                                transitionSpec = {
                                    (fadeIn(tween(220)) + slideInVertically { it / 14 }) togetherWith
                                        (fadeOut(tween(150)) + slideOutVertically { -it / 14 })
                                },
                                label = "route"
                            ) { route ->
                                when (route) {
                                    Route.Home -> HomeScreen(
                                        onOpenLive = { api, url -> nav.push(Route.LiveDetail(api, url)) },
                                        onOpenSearch = { nav.selectTab(BitTab.Search) },
                                        onResumePlay = { request -> nav.push(request.toRoute()) },
                                        onOpenCategory = { api, idx, source, title ->
                                            nav.push(Route.Category(api, idx, source, title))
                                        },
                                        onSeeAllContinue = {
                                            LibraryTabRequest.request(0)
                                            nav.selectTab(BitTab.Library)
                                        },
                                        onSeeAllList = {
                                            LibraryTabRequest.request(1)
                                            nav.selectTab(BitTab.Library)
                                        }
                                    )

                                    Route.Search -> SearchScreen(
                                        onOpenLive = { api, url -> nav.push(Route.LiveDetail(api, url)) }
                                    )

                                    Route.Library -> LibraryScreen(
                                        onResumePlay = { request -> nav.push(request.toRoute()) },
                                        onOpenLive = { api, url -> nav.push(Route.LiveDetail(api, url)) }
                                    )

                                    Route.Settings -> SettingsScreen(
                                        onOpenProviders = { nav.push(Route.Providers) },
                                        onOpenPlayerSettings = { nav.push(Route.PlayerSettings) },
                                        onOpenSubtitleSettings = { nav.push(Route.SubtitleSettings) },
                                        onOpenOnlineSubtitles = { nav.push(Route.OnlineSubtitles) },
                                        onOpenLanguage = { nav.push(Route.Language) },
                                        onOpenNetwork = { nav.push(Route.Network) },
                                        onOpenInterface = { nav.push(Route.Interface) },
                                        onOpenBackup = { nav.push(Route.Backup) },
                                        onOpenAbout = { nav.push(Route.About) },
                                        onOpenLogs = { nav.push(Route.Logs) },
                                        onOpenBugReport = { nav.push(Route.BugReport) }
                                    )

                                    Route.Providers -> ProvidersScreen(
                                        onBack = { nav.back() },
                                        showBack = nav.hasOverlay
                                    )
                                    Route.PlayerSettings -> PlayerSettingsScreen(onBack = { nav.back() })
                                    Route.SubtitleSettings -> SubtitleSettingsScreen(onBack = { nav.back() })
                                    Route.OnlineSubtitles -> OnlineSubtitlesScreen(onBack = { nav.back() })
                                    Route.Language -> LanguageScreen(onBack = { nav.back() })
                                    Route.Network -> NetworkSettingsScreen(onBack = { nav.back() })
                                    Route.Interface -> InterfaceSettingsScreen(onBack = { nav.back() })
                                    Route.Backup -> BackupScreen(onBack = { nav.back() })
                                    Route.About -> AboutScreen(
                                        onBack = { nav.back() },
                                        onReplayOnboarding = {
                                            OnboardingPrefs.setDone(context, false)
                                            onboarding = true
                                        }
                                    )
                                    Route.Logs -> LogsScreen(onBack = { nav.back() })
                                    Route.BugReport -> BugReportScreen(onBack = { nav.back() })

                                    is Route.LiveDetail -> LiveDetailScreen(
                                        apiName = route.apiName,
                                        url = route.url,
                                        onBack = { nav.back() },
                                        onOpenDetail = { api, detailUrl ->
                                            nav.push(Route.LiveDetail(api, detailUrl))
                                        },
                                        onPlay = { request -> nav.push(request.toRoute()) }
                                    )

                                    is Route.Category -> CategoryScreen(
                                        apiName = route.apiName,
                                        requestIndex = route.requestIndex,
                                        sourceName = route.sourceName,
                                        title = route.title,
                                        onBack = { nav.back() },
                                        onOpenLive = { api, url -> nav.push(Route.LiveDetail(api, url)) }
                                    )

                                    is Route.Play -> PlayerScreen(
                                        title = route.title,
                                        url = route.url,
                                        referer = route.referer,
                                        headers = route.headers,
                                        subtitles = route.subtitles,
                                        key = route.key,
                                        posterUrl = route.posterUrl,
                                        apiName = route.apiName,
                                        source = route.source,
                                        type = route.type,
                                        resolveData = route.resolveData,
                                        detailUrl = route.detailUrl,
                                        episodes = route.episodes,
                                        episodeIndex = route.episodeIndex,
                                        season = route.season,
                                        episode = route.episode,
                                        year = route.year,
                                        onBack = { nav.back() }
                                    )
                                }
                            }

                            if (!nav.hasOverlay) {
                                BitGlassNavigationBar(
                                    backdrop = appBackdrop,
                                    active = nav.tab,
                                    homeLabel = s.navHome,
                                    searchLabel = s.navSearch,
                                    libraryLabel = s.navLibrary,
                                    sourcesLabel = s.extra2.navExtensions,
                                    settingsLabel = s.navSettings,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .graphicsLayer {
                                            translationY = foldFraction * foldDistancePx
                                            alpha = 1f - foldFraction
                                        }
                                        .navigationBarsPadding()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    onSelect = { nav.selectTab(it) }
                                )
                            }
                            // Now-playing bar, riding above the nav and dropping to
                            // the bottom when the nav folds. Hidden on the full-screen
                            // player and on pushed overlay pages.
                            val showMiniPlayer = !nav.hasOverlay &&
                                nav.current !is Route.Play && nowPlaying != null
                            AnimatedVisibility(
                                visible = showMiniPlayer,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                val playing = lastNowPlaying
                                if (playing != null) {
                                    MiniPlayer(
                                        nowPlaying = playing,
                                        isPlaying = miniPlaying,
                                        isBuffering = miniBuffering,
                                        progress = { PlaybackController.progress },
                                        backdrop = appBackdrop,
                                        onOpen = {
                                            PlaybackController.currentRoute?.let { nav.push(it) }
                                        },
                                        onToggle = { PlaybackController.togglePlayPause() },
                                        onClose = { PlaybackController.stop() },
                                        modifier = Modifier
                                            .graphicsLayer {
                                                translationY = -(navBlockPx * (1f - foldFraction))
                                            }
                                            .navigationBarsPadding()
                                            .padding(horizontal = 20.dp, vertical = 14.dp)
                                    )
                                }
                            }
                            // Transient feedback, the one place it is drawn for every
                            // screen. Kept off the player, which owns the whole screen.
                            if (nav.current !is Route.Play) {
                                NoticeHost(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(
                                            bottom = when {
                                                nav.hasOverlay -> 28.dp
                                                showMiniPlayer -> 176.dp
                                                else -> 96.dp
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Let the update host probe for a newer build on every app open.
        UpdateBus.onForeground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink.value = intent.data?.takeIf { it.scheme == DEEP_LINK_SCHEME }
    }

    override fun onDestroy() {
        if (CommonActivity.activity === this) CommonActivity.activity = null
        super.onDestroy()
    }
}

private const val DEEP_LINK_SCHEME = "bitstream"

private fun PlayRequest.toRoute(): Route.Play = Route.Play(
    title = title,
    url = url,
    referer = referer,
    headers = headers,
    subtitles = subtitles,
    key = key,
    posterUrl = posterUrl,
    apiName = apiName,
    source = source,
    type = type,
    resolveData = resolveData,
    detailUrl = detailUrl,
    episodes = episodes,
    episodeIndex = episodeIndex,
    season = season,
    episode = episode,
    year = year
)