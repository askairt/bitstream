package com.bitstream.app.ui.glass

import android.content.Context
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.engine.Performance

/**
 * Decides whether the expensive liquid-glass effects (backdrop blur, lens
 * refraction) should run.
 *
 * They are pure decoration and they cost real GPU time every frame they are on
 * screen, so on a low-end phone they are the first thing to drop. The choice is
 * automatic by default and can be overridden in Settings > Interface.
 */
object GlassPolicy {

    /** Whether backdrop glass may be drawn at all. */
    fun effectsEnabled(ctx: Context): Boolean {
        if (!isRenderEffectSupported()) return false
        return when (InterfacePrefs.effectsMode(ctx)) {
            1 -> true
            2 -> false
            else -> !Performance.isLowEndDevice(ctx)
        }
    }
}
