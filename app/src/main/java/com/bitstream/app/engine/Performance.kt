package com.bitstream.app.engine

import android.app.ActivityManager
import android.content.Context

/**
 * A single, cached read of how weak the device is, so the decorative work that
 * costs the most (backdrop glass, the poster palette download) can be skipped on
 * phones that cannot afford it. The result never changes for a given install.
 */
object Performance {

    @Volatile
    private var cachedLowEnd: Boolean? = null

    /** Low RAM as reported by the platform, or 3 GB of memory or less. */
    fun isLowEndDevice(ctx: Context): Boolean {
        cachedLowEnd?.let { return it }
        val app = ctx.applicationContext
        val lowEnd = runCatching {
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am?.isLowRamDevice == true) return@runCatching true
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            val totalGb = info.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)
            // A failed read leaves totalMem at 0; do not treat that as low-end.
            totalGb > 0.0 && totalGb <= 3.0
        }.getOrDefault(false)
        cachedLowEnd = lowEnd
        return lowEnd
    }
}
