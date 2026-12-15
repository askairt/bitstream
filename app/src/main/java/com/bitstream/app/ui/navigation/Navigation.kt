package com.bitstream.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.bitstream.app.ui.components.BitTab

sealed interface Route {
    data object Home : Route
    data object Search : Route
    data object Library : Route
    data object Settings : Route
    data object Providers : Route
    data object PlayerSettings : Route
    data object SmoothMotion : Route
    data object SubtitleSettings : Route
    data object Language : Route
    data object Backup : Route
    data object Network : Route
    data object Interface : Route
    data object OnlineSubtitles : Route
    data object Connections : Route
    data object About : Route
    data object Logs : Route
    data object BugReport : Route
    data class LiveDetail(val apiName: String, val url: String) : Route

    data class Play(
        val title: String,
        val url: String,
        val referer: String? = null,
        val headers: String? = null,
        val subtitles: String? = null,
        val key: String? = null,
        val posterUrl: String? = null,
        val apiName: String? = null,
        val source: String? = null,
        val type: String? = null,
        val resolveData: String? = null,
        val detailUrl: String? = null,
        val episodes: String? = null,
        val episodeIndex: Int = 0,
        val season: Int? = null,
        val episode: Int? = null,
        val year: Int? = null
    ) : Route

    data class Category(
        val apiName: String,
        val requestIndex: Int,
        val sourceName: String,
        val title: String
    ) : Route
}

/**
 * Tab-based navigator:
 *  - [tab] is the persistent bottom-navigation tab,
 *  - [overlay] is a stack for full-screen routes (detail / player) on top of it.
 */
class AppNavigator internal constructor(
    initialTab: BitTab,
    initialOverlay: List<Route>
) {
    var tab by mutableStateOf(initialTab)
        private set

    /**
     * Which way the last navigation moved: 1 into a deeper page, -1 back out.
     * The page transition slides with it, so going forward and going back do not
     * look the same. [BitTab] is declared in bar order, so comparing the ordinals
     * gives the direction of a tab change.
     */
    var direction by mutableIntStateOf(1)
        private set

    private val overlay: SnapshotStateList<Route> =
        mutableStateListOf<Route>().apply { addAll(initialOverlay) }

    val hasOverlay: Boolean get() = overlay.isNotEmpty()

    val current: Route
        get() = overlay.lastOrNull() ?: when (tab) {
            BitTab.Home -> Route.Home
            BitTab.Search -> Route.Search
            BitTab.Library -> Route.Library
            BitTab.Sources -> Route.Providers
            BitTab.Settings -> Route.Settings
        }

    fun selectTab(newTab: BitTab) {
        direction = newTab.ordinal.compareTo(tab.ordinal)
        tab = newTab
        overlay.clear()
    }

    fun push(route: Route) {
        direction = 1
        overlay.add(route)
    }

    fun back() {
        if (overlay.isEmpty()) return
        direction = -1
        overlay.removeAt(overlay.size - 1)
    }
}

@Composable
fun rememberAppNavigator(initialTab: BitTab = BitTab.Home): AppNavigator {
    return remember { AppNavigator(initialTab, emptyList()) }
}

/**
 * One-shot request for which Library tab to show. Home's "See all" actions set
 * this before switching tabs; LibraryScreen consumes it so a normal bottom-nav
 * tap still lands on the default tab.
 */
object LibraryTabRequest {
    private var requested = 0

    fun request(tab: Int) {
        requested = tab
    }

    fun consume(): Int {
        val tab = requested
        requested = 0
        return tab
    }
}