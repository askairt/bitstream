package com.bitstream.app.engine

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.bitstream.app.data.SettingsPrefs
import java.util.concurrent.TimeUnit

/**
 * Schedules the periodic new-episode check. WorkManager keeps the schedule across
 * app restarts and device reboots, so it is set up once at launch.
 */
object EpisodeCheckScheduler {
    private const val NAME = "episode_check"
    private const val INTERVAL_HOURS = 12L

    fun schedule(context: Context) {
        if (!SettingsPrefs.episodeNotifications(context)) return
        val request = PeriodicWorkRequestBuilder<EpisodeCheckWorker>(
            INTERVAL_HOURS, TimeUnit.HOURS
        )
            // Without a network requirement an offline run "succeeds" with nothing
            // posted and the next attempt is a full interval away. Let WorkManager
            // defer the check until there is a connection.
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context)
            // UPDATE applies the network constraint to a schedule created by an
            // earlier build; KEEP would leave the old unconstrained work in place.
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }
}
