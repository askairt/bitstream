package com.bitstream.app.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf

/**
 * Look-and-feel switches: poster density and which elements the browse, home and
 * detail screens show. Read with [revision] in Compose so a change repaints the
 * screens without a restart.
 */
object InterfacePrefs {
    private const val PREFS = "bitstream_interface"
    private const val KEY_POSTER_SIZE = "poster_size"
    private const val KEY_POSTER_TITLE = "poster_title"
    private const val KEY_POSTER_PROVIDER = "poster_provider"
    private const val KEY_POSTER_RATING = "poster_rating"
    private const val KEY_HERO_ROTATE = "hero_rotate"
    private const val KEY_CONTINUE = "show_continue"
    private const val KEY_MY_LIST = "show_my_list"
    private const val KEY_HOME_PROVIDER = "home_provider"
    private const val KEY_CAST = "show_cast"
    private const val KEY_SIMILAR = "show_similar"
    private const val KEY_PLAYER_SOURCE = "player_show_source"
    private const val KEY_PLAYER_EPISODE = "player_show_episode"
    private const val KEY_PLAYER_RESOLUTION = "player_show_resolution"
    private const val KEY_PLAYER_TRACK_RAIL = "player_show_track_rail"
    private const val KEY_PLAYER_TOOL_RAIL = "player_show_tool_rail"
    private const val KEY_PLAYER_PROGRESS = "player_show_progress"
    private const val KEY_PLAYER_CHIPS = "player_show_chips"
    private const val KEY_PLAYER_ICONS_ONLY = "player_icons_only"
    private const val KEY_PLAYER_STATS = "player_show_stats"
    private const val KEY_PLAYER_SMOOTH = "player_show_smooth"
    private const val KEY_PLAYER_TITLE = "player_show_title"
    private const val KEY_PLAYER_LOCK = "player_show_lock"
    private const val KEY_PLAYER_MORE = "player_show_more"
    private const val KEY_STATS_X = "stats_x"
    private const val KEY_STATS_Y = "stats_y"
    private const val KEY_EFFECTS = "effects_mode"

    /** Minimum poster width in dp, from compact to large. */
    val POSTER_SIZES_DP = listOf(84, 96, 112)

    private val revisionState = mutableIntStateOf(0)

    /** Read in Compose to react to an interface change. */
    val revision: Int get() = revisionState.intValue

    fun posterSize(ctx: Context): Int = prefs(ctx).getInt(KEY_POSTER_SIZE, 1).coerceIn(0, 2)

    fun setPosterSize(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_POSTER_SIZE, value.coerceIn(0, 2)).apply()
        revisionState.intValue++
    }

    fun posterMinWidthDp(ctx: Context): Float = POSTER_SIZES_DP[posterSize(ctx)].toFloat()

    fun showPosterTitle(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_POSTER_TITLE, true)

    fun setShowPosterTitle(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_POSTER_TITLE, value).apply()
        revisionState.intValue++
    }

    fun showPosterProvider(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_POSTER_PROVIDER, true)

    fun setShowPosterProvider(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_POSTER_PROVIDER, value).apply()
        revisionState.intValue++
    }

    fun showPosterRating(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_POSTER_RATING, true)

    fun setShowPosterRating(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_POSTER_RATING, value).apply()
        revisionState.intValue++
    }

    fun heroAutoRotate(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HERO_ROTATE, true)

    fun setHeroAutoRotate(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_HERO_ROTATE, value).apply()
        revisionState.intValue++
    }

    fun showContinueWatching(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CONTINUE, true)

    fun setShowContinueWatching(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_CONTINUE, value).apply()
        revisionState.intValue++
    }

    fun showMyList(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_MY_LIST, true)

    fun setShowMyList(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MY_LIST, value).apply()
        revisionState.intValue++
    }

    /** Home provider the user last picked, or null for the merged "All" feed. */
    fun homeProvider(ctx: Context): String? =
        prefs(ctx).getString(KEY_HOME_PROVIDER, null)?.takeIf { it.isNotBlank() }

    fun setHomeProvider(ctx: Context, value: String?) {
        prefs(ctx).edit().apply {
            if (value.isNullOrBlank()) remove(KEY_HOME_PROVIDER) else putString(KEY_HOME_PROVIDER, value)
        }.apply()
    }

    fun showCast(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CAST, true)

    fun setShowCast(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_CAST, value).apply()
        revisionState.intValue++
    }

    fun showSimilar(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SIMILAR, true)

    fun setShowSimilar(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SIMILAR, value).apply()
        revisionState.intValue++
    }

    fun playerShowSource(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_SOURCE, true)

    fun setPlayerShowSource(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_SOURCE, value).apply()
        revisionState.intValue++
    }

    fun playerShowEpisode(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_EPISODE, true)

    fun setPlayerShowEpisode(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_EPISODE, value).apply()
        revisionState.intValue++
    }

    fun playerShowResolution(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_RESOLUTION, true)

    fun setPlayerShowResolution(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_RESOLUTION, value).apply()
        revisionState.intValue++
    }

    fun playerShowTrackRail(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_TRACK_RAIL, true)

    fun setPlayerShowTrackRail(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_TRACK_RAIL, value).apply()
        revisionState.intValue++
    }

    fun playerShowToolRail(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_TOOL_RAIL, true)

    fun setPlayerShowToolRail(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_TOOL_RAIL, value).apply()
        revisionState.intValue++
    }

    fun playerShowProgress(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_PROGRESS, true)

    fun setPlayerShowProgress(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_PROGRESS, value).apply()
        revisionState.intValue++
    }

    fun playerShowChips(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_CHIPS, true)

    fun setPlayerShowChips(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_CHIPS, value).apply()
        revisionState.intValue++
    }

    /** Player buttons show only icons, with no text label. */
    fun playerIconsOnly(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_ICONS_ONLY, false)

    fun setPlayerIconsOnly(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_ICONS_ONLY, value).apply()
        revisionState.intValue++
    }

    /** A small live stats overlay while a video plays. */
    fun playerShowStats(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_STATS, false)

    fun setPlayerShowStats(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_STATS, value).apply()
        revisionState.intValue++
    }

    /** Show the smooth motion chip in the player's track rail. */
    fun playerShowSmooth(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_SMOOTH, true)

    fun setPlayerShowSmooth(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_SMOOTH, value).apply()
        revisionState.intValue++
    }

    /** The title and source line in the player's top bar. */
    fun playerShowTitle(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_TITLE, true)

    fun setPlayerShowTitle(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_TITLE, value).apply()
        revisionState.intValue++
    }

    /** The lock button in the player's top bar. */
    fun playerShowLock(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_LOCK, true)

    fun setPlayerShowLock(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_LOCK, value).apply()
        revisionState.intValue++
    }

    /** The More button that opens the rare tools. */
    fun playerShowMore(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PLAYER_MORE, true)

    fun setPlayerShowMore(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PLAYER_MORE, value).apply()
        revisionState.intValue++
    }

    /** Last drag position of the live stats readout, in dp from the top-left. */
    fun statsX(ctx: Context): Float = prefs(ctx).getFloat(KEY_STATS_X, 16f)

    fun setStatsX(ctx: Context, value: Float) {
        prefs(ctx).edit().putFloat(KEY_STATS_X, value).apply()
    }

    fun statsY(ctx: Context): Float = prefs(ctx).getFloat(KEY_STATS_Y, 64f)

    fun setStatsY(ctx: Context, value: Float) {
        prefs(ctx).edit().putFloat(KEY_STATS_Y, value).apply()
    }

    /**
     * Liquid-glass effects: 0 auto (on unless the device is low-end), 1 forced on,
     * 2 forced off. The default follows the device instead of the user.
     */
    fun effectsMode(ctx: Context): Int = prefs(ctx).getInt(KEY_EFFECTS, 0).coerceIn(0, 2)

    fun setEffectsMode(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_EFFECTS, value.coerceIn(0, 2)).apply()
        revisionState.intValue++
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}