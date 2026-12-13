package com.bitstream.app.engine

import android.graphics.BitmapFactory
import androidx.palette.graphics.Palette
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import java.util.concurrent.ConcurrentHashMap

/**
 * Picks a colour out of a poster so the detail page can take on the artwork's own
 * hue, the way a music player tints itself from album art. Best effort: any
 * failure returns null and the caller keeps its static accent.
 */
object PosterPalette {
    private const val MAX_CACHE = 120
    private const val SAMPLE_PX = 256

    private val cache = ConcurrentHashMap<String, Int>()

    suspend fun accent(url: String?): Int? {
        if (url.isNullOrBlank() || !url.startsWith("http")) return null
        cache[url]?.let { return it }
        return withContext(Dispatchers.IO) {
            val color = runCatching {
                val bytes = withTimeoutOrNull(6_000) {
                    app.get(url).okhttpResponse.body?.bytes()
                } ?: return@runCatching null

                // Decode a small copy: a full poster is wasted work for a palette.
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val smallest = minOf(bounds.outWidth, bounds.outHeight)
                val sample = if (smallest > SAMPLE_PX) smallest / SAMPLE_PX else 1
                val bitmap = BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = max(1, sample) }
                ) ?: return@runCatching null

                val palette = Palette.from(bitmap).generate()
                bitmap.recycle()
                palette.getVibrantColor(0).takeIf { it != 0 }
                    ?: palette.getDominantColor(0).takeIf { it != 0 }
            }.getOrNull()

            if (color != null) {
                if (cache.size >= MAX_CACHE && !cache.containsKey(url)) cache.clear()
                cache[url] = color
            }
            color
        }
    }
}
