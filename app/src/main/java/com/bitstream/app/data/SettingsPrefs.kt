package com.bitstream.app.data

import android.content.Context

/**
 * Player + app preferences, backed by SharedPreferences.
 *
 * Defaults are chosen to match a "media center" that works out of the box, then
 * the user can tune playback, controls and gestures from Settings → Player.
 */
object SettingsPrefs {
    private const val PREFS = "bitstream_settings"

    // Playback
    private const val KEY_RESUME = "resume_playback"
    private const val KEY_AUTOPLAY = "autoplay_first_link"
    private const val KEY_AUTOPLAY_NEXT_SOURCE = "autoplay_next_source"
    private const val KEY_AUTO_NEXT_EPISODE = "auto_next_episode"
    private const val KEY_DEFAULT_QUALITY = "default_quality_height"
    private const val KEY_SKIP_INTRO = "skip_intro_seconds"
    private const val KEY_SKIP_STAMPS = "skip_stamps_enabled"
    private const val KEY_VOLUME_BOOST = "volume_boost_db"
    private const val KEY_BUFFER_PROFILE = "buffer_profile"
    private const val KEY_SMOOTH_MOTION = "smooth_motion"
    private const val KEY_SMOOTH_MOTION_MAX_FPS = "smooth_motion_max_fps"
    private const val KEY_SMOOTH_MOTION_FALLBACK = "smooth_motion_fallback_off"
    private const val KEY_SMOOTH_MOTION_STABLE = "smooth_motion_stable_fps"

    // Controls
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_LONG_PRESS_SPEED = "long_press_speed"
    private const val KEY_DOUBLE_TAP_SEEK = "double_tap_seek_ms"
    private const val KEY_CONTROLS_TIMEOUT = "controls_timeout_sec"
    private const val KEY_PLAYBACK_SPEED = "playback_speed"
    private const val KEY_ORIENTATION = "screen_orientation"

    // Gestures
    private const val KEY_GESTURE_SEEK = "gesture_seek"
    private const val KEY_GESTURE_BRIGHTNESS = "gesture_brightness"
    private const val KEY_GESTURE_VOLUME = "gesture_volume"

    // Subtitles
    private const val KEY_AUTO_SUBTITLE = "auto_subtitle"

    // Notifications
    private const val KEY_EPISODE_NOTIF = "episode_notifications"
    private const val KEY_HAPTICS = "haptics"
    private const val KEY_PREFERRED_SUB_LANG = "preferred_subtitle_lang"
    private const val KEY_GESTURE_HINTS = "gesture_hints_seen"
    private const val KEY_TELEGRAM_PROMPT = "telegram_prompt_seen"

    /** Options offered in Settings → Player. */
    val SEEK_OPTIONS_MS = listOf(5_000, 10_000, 15_000, 30_000)
    val QUALITY_OPTIONS = listOf(0, 1080, 720, 480) // 0 = Auto
    val TIMEOUT_OPTIONS_S = listOf(2, 3, 4, 6, 0) // 0 = Never
    val SKIP_INTRO_OPTIONS_S = listOf(0, 30, 60, 85, 120)

    /** 0 = follow the device, 1 = force landscape, 2 = force portrait. */
    val ORIENTATION_OPTIONS = listOf(0, 1, 2)

    /**
     * Buffer profiles as [minMs, maxMs, playbackMs, rebufferMs] for
     * DefaultLoadControl. Low values start faster but stall on shaky networks.
     */
    val BUFFER_PROFILES = listOf(
        listOf(10_000, 30_000, 1_000, 3_000),
        listOf(15_000, 50_000, 2_500, 5_000),
        listOf(30_000, 120_000, 5_000, 15_000),
        listOf(60_000, 300_000, 10_000, 30_000)
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun resume(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_RESUME, true)

    fun setResume(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_RESUME, value).apply()
    }

    fun autoPlay(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTOPLAY, false)

    fun setAutoPlay(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_AUTOPLAY, value).apply()
    }

    fun autoPlayNextSource(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_AUTOPLAY_NEXT_SOURCE, true)

    fun setAutoPlayNextSource(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_AUTOPLAY_NEXT_SOURCE, value).apply()
    }

    fun autoNextEpisode(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_AUTO_NEXT_EPISODE, true)

    fun setAutoNextEpisode(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_AUTO_NEXT_EPISODE, value).apply()
    }

    fun defaultQualityHeight(ctx: Context): Int = prefs(ctx).getInt(KEY_DEFAULT_QUALITY, 0)

    fun setDefaultQualityHeight(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_DEFAULT_QUALITY, value).apply()
    }

    fun skipIntroSeconds(ctx: Context): Int = prefs(ctx).getInt(KEY_SKIP_INTRO, 0)

    fun setSkipIntroSeconds(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_SKIP_INTRO, value).apply()
    }

    /** Show "Skip intro / credits" from TheIntroDB timestamps (best effort). */
    fun skipStamps(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SKIP_STAMPS, true)

    fun setSkipStamps(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SKIP_STAMPS, value).apply()
    }

    /** Volume boost (dB) applied to the decoded audio; 0 = off. */
    fun volumeBoostDb(ctx: Context): Int = prefs(ctx).getInt(KEY_VOLUME_BOOST, 0)

    fun setVolumeBoostDb(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_VOLUME_BOOST, value).apply()
    }

    /** Index into [BUFFER_PROFILES]; 1 = balanced (the previous default). */
    fun bufferProfile(ctx: Context): Int =
        prefs(ctx).getInt(KEY_BUFFER_PROFILE, 1).coerceIn(0, BUFFER_PROFILES.size - 1)

    fun setBufferProfile(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_BUFFER_PROFILE, value.coerceIn(0, BUFFER_PROFILES.size - 1)).apply()
    }

    /** GPU frame interpolation (Smooth motion). Off by default: it costs battery. */
    fun smoothMotion(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SMOOTH_MOTION, false)

    fun setSmoothMotion(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SMOOTH_MOTION, value).apply()
    }

    /** Output cap for smooth motion: 0 matches the screen, otherwise 60, 90 or 120. */
    fun smoothMotionMaxFps(ctx: Context): Int =
        prefs(ctx).getInt(KEY_SMOOTH_MOTION_MAX_FPS, 0).coerceIn(0, 120)

    fun setSmoothMotionMaxFps(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_SMOOTH_MOTION_MAX_FPS, value.coerceIn(0, 120)).apply()
    }

    /**
     * When even 60 fps cannot hold, turn interpolation off for the video instead
     * of letting it drop frames. On by default: stutter is worse than plain video.
     */
    fun smoothMotionFallbackOff(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_SMOOTH_MOTION_FALLBACK, true)

    fun setSmoothMotionFallbackOff(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SMOOTH_MOTION_FALLBACK, value).apply()
    }

    /**
     * The highest rate this phone actually held, learned while playing and used
     * as the "Match screen" start next time. 0 means nothing learned yet.
     */
    fun smoothMotionStableFps(ctx: Context): Int =
        prefs(ctx).getInt(KEY_SMOOTH_MOTION_STABLE, 0).coerceIn(0, 120)

    fun setSmoothMotionStableFps(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_SMOOTH_MOTION_STABLE, value.coerceIn(0, 120)).apply()
    }

    /**
     * The cap the engine should be installed with. 0 (match screen) becomes 120,
     * which the library clamps to the display's rate: 90 on a 90 Hz screen, so the
     * output equals the panel and every frame is shown for the same time.
     */
    fun smoothMotionEngineCap(ctx: Context): Int {
        val stored = smoothMotionMaxFps(ctx)
        return if (stored == 0) 120 else stored
    }

    fun keepScreenOn(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEP_SCREEN_ON, true)
    fun setKeepScreenOn(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()
    }

    fun longPressSpeed(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LONG_PRESS_SPEED, true)

    fun setLongPressSpeed(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_LONG_PRESS_SPEED, value).apply()
    }

    fun doubleTapSeekMs(ctx: Context): Int = prefs(ctx).getInt(KEY_DOUBLE_TAP_SEEK, 10_000)

    fun setDoubleTapSeekMs(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_DOUBLE_TAP_SEEK, value).apply()
    }

    fun controlsTimeoutSec(ctx: Context): Int = prefs(ctx).getInt(KEY_CONTROLS_TIMEOUT, 4)

    fun setControlsTimeoutSec(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_CONTROLS_TIMEOUT, value).apply()
    }

    fun playbackSpeed(ctx: Context): Float = prefs(ctx).getFloat(KEY_PLAYBACK_SPEED, 1f)

    fun setPlaybackSpeed(ctx: Context, value: Float) {
        prefs(ctx).edit().putFloat(KEY_PLAYBACK_SPEED, value).apply()
    }

    /** Player orientation: 0 = follow the device, 1 = landscape, 2 = portrait. */
    fun orientation(ctx: Context): Int = prefs(ctx).getInt(KEY_ORIENTATION, 1)

    fun setOrientation(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_ORIENTATION, value).apply()
    }

    fun gestureSeek(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GESTURE_SEEK, true)

    fun setGestureSeek(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_GESTURE_SEEK, value).apply()
    }

    fun gestureBrightness(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_GESTURE_BRIGHTNESS, true)

    fun setGestureBrightness(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_GESTURE_BRIGHTNESS, value).apply()
    }

    fun gestureVolume(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GESTURE_VOLUME, true)

    fun setGestureVolume(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_GESTURE_VOLUME, value).apply()
    }

    fun autoSubtitle(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_SUBTITLE, false)

    fun setAutoSubtitle(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_AUTO_SUBTITLE, value).apply()
    }

    /** Notify when a series in the watchlist airs a new episode. */
    fun episodeNotifications(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_EPISODE_NOTIF, true)

    fun setEpisodeNotifications(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_EPISODE_NOTIF, value).apply()
    }

    /** A small vibration on taps, toggles and picker choices. */
    fun haptics(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS, true)

    fun setHaptics(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_HAPTICS, value).apply()
    }

    /**
     * Language an auto-picked subtitle should match, as an ISO 639-1 code. Empty
     * means "follow the device language".
     */
    fun preferredSubtitleLang(ctx: Context): String? =
        prefs(ctx).getString(KEY_PREFERRED_SUB_LANG, null)?.takeIf { it.isNotBlank() }

    fun setPreferredSubtitleLang(ctx: Context, value: String?) {
        prefs(ctx).edit().apply {
            if (value.isNullOrBlank()) remove(KEY_PREFERRED_SUB_LANG)
            else putString(KEY_PREFERRED_SUB_LANG, value)
        }.apply()
    }

    /** Whether the one-time player gesture guide has already been shown. */
    fun gestureHintsSeen(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_GESTURE_HINTS, false)

    fun setGestureHintsSeen(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_GESTURE_HINTS, value).apply()
    }

    /** Whether the one-time Telegram community prompt has been dismissed. */
    fun telegramPromptSeen(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_TELEGRAM_PROMPT, false)

    fun setTelegramPromptSeen(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_TELEGRAM_PROMPT, value).apply()
    }
}
