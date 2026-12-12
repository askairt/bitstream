package com.bitstream.app

import android.app.Application
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.engine.AppLog
import com.bitstream.app.engine.CrashLog
import com.bitstream.app.engine.Engine
import com.bitstream.app.engine.EpisodeCheckScheduler
import com.bitstream.app.engine.Network
import com.bitstream.app.security.TamperGuard
import com.lagradost.cloudstream3.CloudStreamApp

class BitstreamApp : Application() {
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
