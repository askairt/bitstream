package com.bitstream.app.engine

import android.content.Context
import com.bitstream.app.data.TraktPrefs
import kotlinx.coroutines.launch

/**
 * Bridges one playback session to Trakt.
 *
 * Trakt's scrobble API has no incremental "progress" call, only start, pause and
 * stop. The player therefore mirrors its play state here and the stop carries the
 * last known percentage, which is what decides whether Trakt marks the title
 * watched. A season/episode change closes the previous scrobble and opens the
 * next, so auto-next and manual episode jumps are tracked per episode.
 */
class TraktScrobbler(
    private val context: Context,
    private val title: String,
    private val year: Int?,
    private val isTv: Boolean
) {
    private var resolved = false
    private var tmdbId: Int? = null
    private var started = false
    private var paused = false
    private var lastSeason: Int? = null
    private var lastEpisode: Int? = null
    private var lastKey: String? = null
    private var percent = 0f

    private val enabled: Boolean
        get() = Trakt.isConfigured &&
            TraktPrefs.scrobbleEnabled(context) &&
            TraktPrefs.isSignedIn(context)

    /** The player calls this on its progress tick so stop sends a real figure. */
    fun noteProgress(value: Float) {
        percent = value.coerceIn(0f, 100f)
    }

    private suspend fun id(): Int? {
        if (!resolved) {
            resolved = true
            tmdbId = runCatching { TmdbMeta.tmdbId(title, year, isTv) }.getOrNull()
        }
        return tmdbId
    }

    /** Mirrors the player's play/pause state for the given episode. */
    suspend fun onPlayState(playing: Boolean, season: Int?, episode: Int?) {
        if (!enabled) return
        val id = id() ?: return
        val key = "$season|$episode"
        if (key != lastKey) {
            if (started) {
                Trakt.scrobble(
                    context, Trakt.ScrobbleAction.Stop, id, isTv,
                    lastSeason, lastEpisode, percent
                )
            }
            started = false
            paused = false
            lastKey = key
            lastSeason = season
            lastEpisode = episode
        }
        if (playing) {
            if (!started || paused) {
                val ok = Trakt.scrobble(
                    context, Trakt.ScrobbleAction.Start, id, isTv, season, episode, percent
                )
                if (ok) {
                    started = true
                    paused = false
                }
            }
        } else if (started && !paused) {
            val ok = Trakt.scrobble(
                context, Trakt.ScrobbleAction.Pause, id, isTv, season, episode, percent
            )
            if (ok) paused = true
        }
    }

    /**
     * Final stop when the episode ends or the player closes. Fire and forget: the
     * request must outlive the screen, so it runs on the client's own scope.
     */
    fun stopAsync() {
        if (!enabled || !started) return
        val id = tmdbId ?: return
        val season = lastSeason
        val episode = lastEpisode
        started = false
        Trakt.scope.launch {
            Trakt.scrobble(
                context, Trakt.ScrobbleAction.Stop, id, isTv, season, episode, percent
            )
        }
    }
}