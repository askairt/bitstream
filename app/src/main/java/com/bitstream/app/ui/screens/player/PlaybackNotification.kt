package com.bitstream.app.ui.screens.player

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerNotificationManager
import com.bitstream.app.MainActivity
import com.bitstream.app.R

private const val CHANNEL_ID = "bitstream_playback"
private const val NOTIFICATION_ID = 0x8B17

/**
 * Posts a media-style playback notification and keeps a platform [MediaSession]
 * in sync, so the lock screen and Bluetooth buttons drive the ExoPlayer that
 * lives in the Compose tree.
 *
 * [PlayerNotificationManager] is deprecated upstream in favour of a
 * `MediaSessionService`; moving playback into a service is a much larger change
 * than the player needs today, so the notification stays self-contained here.
 */
@OptIn(UnstableApi::class)
class PlaybackNotification(
    private val context: Context,
    private val player: Player,
    private val title: () -> CharSequence
) {
    @Volatile
    private var released = false

    private val session = MediaSession(context, CHANNEL_ID).apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = player.play()
            override fun onPause() = player.pause()
            override fun onStop() = player.pause()
            override fun onSeekTo(pos: Long) = player.seekTo(pos)
        })
        isActive = true
    }

    private val manager = PlayerNotificationManager.Builder(context, NOTIFICATION_ID, CHANNEL_ID)
        .setChannelNameResourceId(R.string.app_name)
        .setMediaDescriptionAdapter(object : PlayerNotificationManager.MediaDescriptionAdapter {
            override fun getCurrentContentTitle(player: Player): CharSequence = title()
            override fun createCurrentContentIntent(player: Player): PendingIntent? = contentIntent()
            override fun getCurrentContentText(player: Player): CharSequence? = null
            override fun getCurrentLargeIcon(
                player: Player,
                callback: PlayerNotificationManager.BitmapCallback
            ): Bitmap? = null
        })
        .setNotificationListener(object : PlayerNotificationManager.NotificationListener {
            override fun onNotificationPosted(
                notificationId: Int,
                notification: Notification,
                ongoing: Boolean
            ) {
                // Promote the media notification to a foreground one so the process
                // survives the app going to the background. Only while playback is
                // ongoing: a paused player must not hold a foreground slot.
                if (ongoing) {
                    PlaybackService.start(context, notificationId, notification)
                } else {
                    PlaybackService.stop(context)
                }
            }

            override fun onNotificationCancelled(notificationId: Int, dismissedByUser: Boolean) {
                PlaybackService.stop(context)
                // release() delivers this callback too, with dismissedByUser false.
                // Pausing there hit the player while the screen was being torn down;
                // the released flag also covers a callback arriving after release.
                if (!released && dismissedByUser) player.pause()
            }
        })
        .build()

    init {
        manager.setMediaSessionToken(session.sessionToken)
        // The player holds a single item, so there is no playlist to seek through.
        manager.setUseRewindAction(false)
        manager.setUseFastForwardAction(false)
        manager.setUseNextAction(false)
        manager.setUsePreviousAction(false)
        manager.setPlayer(player)
    }

    /** Mirror live playback into the session so the lock screen shows it. */
    fun sync(playing: Boolean, positionMs: Long) {
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_STOP
                )
                .setState(
                    if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    positionMs,
                    1f
                )
                .build()
        )
    }

    fun release() {
        released = true
        session.setCallback(null)
        manager.setPlayer(null)
        PlaybackService.stop(context)
        session.release()
    }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
