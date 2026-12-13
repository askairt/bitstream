package com.bitstream.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.engine.AppLog
import com.bitstream.app.engine.CrashLog
import com.bitstream.app.engine.Engine
import com.bitstream.app.engine.EpisodeCheckScheduler
import com.bitstream.app.engine.Network
import com.bitstream.app.security.TamperGuard
import com.lagradost.cloudstream3.CloudStreamApp
import okio.Path.Companion.toPath

class BitstreamApp : Application(), SingletonImageLoader.Factory {

    /**
     * Posters dominate the image load, so the cache is sized explicitly rather
     * than left to Coil's default (a small percent of free space, which shrinks
     * on a full phone). 20% of memory and a 100 MB disk cache in the app cache.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").absolutePath.toPath())
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .build()

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        AppLog.i("App", "Bitstream ${BuildConfig.VERSION_NAME} started")
        CloudStreamApp.init(this)
        Network.apply(this)
        EpisodeCheckScheduler.schedule(this)
        TamperGuard.start(this)
        Engine.start(this)
    }
}
