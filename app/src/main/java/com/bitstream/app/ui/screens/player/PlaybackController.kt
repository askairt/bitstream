package com.bitstream.app.ui.screens.player

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.bitstream.app.ui.navigation.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the mini player shows for the current stream. */
@Immutable
data class NowPlaying(
    val title: String,
    val subtitle: String?,
    val posterUrl: String?
)

/**
 * Owns the app's single [ExoPlayer] so playback outlives the player screen.
 *
 * The player screen attaches to this controller instead of creating its own
 * player, which is what lets playback continue when the user leaves the player
 * and what the mini player drives. The player is created the first time a screen
 * needs one and is released only by [stop] (the mini player's close action), never
 * because a screen was disposed.
 *
 * One [Player.Listener] and a light polling loop keep [isPlaying], [isBuffering]
 * and [progress] current without any screen having to be composed, and keep the
 * media notification and lock-screen session in sync for background playback.
 */
object PlaybackController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var syncJob: Job? = null

    private var playerRef: ExoPlayer? = null
    private var notification: PlaybackNotification? = null

    /** The current stream's metadata for the mini player, or null when idle. */
    var nowPlaying by mutableStateOf<NowPlaying?>(null)
        private set

    /**
     * The live play route, kept current by the player screen as it switches
     * source, quality or episode. The mini player reopens the player with this,
     * so a resume lands on the stream that is actually playing rather than the one
     * the session started from. Plain field, not snapshot state: it is only read
     * from action callbacks, never drawn.
     */
    @Volatile
    var currentRoute: Route.Play? = null
        private set

    var isPlaying by mutableStateOf(false)
        private set

    var isBuffering by mutableStateOf(false)
        private set

    /** Playback position as a 0..1 fraction of the duration, for the mini bar. */
    var progress by mutableFloatStateOf(0f)
        private set

    /** The live player, or null when nothing has been played yet. */
    val player: ExoPlayer? get() = playerRef

    val hasSession: Boolean get() = playerRef != null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
        }

        override fun onPlaybackStateChanged(state: Int) {
            isBuffering = state == Player.STATE_BUFFERING
        }
    }

    /**
     * Returns the shared player, building it with [factory] on first use. The
     * factory's captured media item only matters for that first build; later
     * screens swap the media item on the same player.
     */
    fun obtain(context: Context, factory: () -> ExoPlayer): ExoPlayer {
        playerRef?.let { return it }
        val player = factory()
        player.addListener(listener)
        isPlaying = player.isPlaying
        isBuffering = player.playbackState == Player.STATE_BUFFERING
        notification = PlaybackNotification(context.applicationContext, player) {
            nowPlaying?.title ?: ""
        }
        playerRef = player
        startSync()
        return player
    }

    fun updateNowPlaying(value: NowPlaying) {
        nowPlaying = value
    }

    fun updateRoute(route: Route.Play) {
        currentRoute = route
    }

    fun togglePlayPause() {
        val player = playerRef ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    /** Ends the session: stops playback, drops the notification and forgets it. */
    fun stop() {
        syncJob?.cancel()
        syncJob = null
        notification?.release()
        notification = null
        playerRef?.let { player ->
            player.removeListener(listener)
            runCatching {
                player.stop()
                player.release()
            }
        }
        playerRef = null
        nowPlaying = null
        currentRoute = null
        isPlaying = false
        isBuffering = false
        progress = 0f
    }

    private fun startSync() {
        syncJob?.cancel()
        syncJob = scope.launch {
            while (true) {
                playerRef?.let { player ->
                    val duration = player.duration
                    if (duration > 0L) {
                        progress = (player.currentPosition.toFloat() / duration).coerceIn(0f, 1f)
                    }
                    isPlaying = player.isPlaying
                    isBuffering = player.playbackState == Player.STATE_BUFFERING
                    notification?.sync(player.isPlaying, player.currentPosition.coerceAtLeast(0L))
                }
                delay(500)
            }
        }
    }
}
