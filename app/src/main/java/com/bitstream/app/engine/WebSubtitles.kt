package com.bitstream.app.engine

import android.content.Context
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/**
 * Keyless subtitle provider backed by subtitles.website.
 *
 * OpenSubtitles is the richest catalog but it needs a user-supplied API key and a
 * login before anything can be downloaded, which leaves the subtitle feature dead
 * on a fresh install. This provider searches and downloads without any account or
 * key, so the online-subtitle flow works out of the box. Results are the same
 * shape as [OpenSubtitles.Result], so the picker UI does not care which source a
 * row came from.
 */
object WebSubtitles {
    private const val HOST = "https://subtitles.website"

    data class Result(
        val url: String,
        val language: String,
        val name: String,
        val release: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val format: String? = null
    )

    /**
     * Searches by imdb id (exact) or free text. The API returns a flat list even
     * for series, so episodes are filtered locally by parsing S..E.. in the file
     * name, mirroring how OpenSubtitles narrows by season/episode.
     */
    suspend fun search(
        query: String,
        language: String? = null,
        imdbId: Int? = null,
        season: Int? = null,
        episode: Int? = null,
        type: String? = null
    ): List<Result> = withContext(Dispatchers.IO) {
        runCatching {
            if (query.isBlank() && (imdbId ?: 0) <= 0) return@runCatching emptyList()
            val params = buildList {
                if (imdbId != null && imdbId > 0) {
                    add("imdb" to "tt%07d".format(imdbId))
                } else {
                    add("title" to query)
                }
                language?.takeIf { it.isNotBlank() }?.let { add("language" to it) }
            }
            val url = "$HOST/strapi/api/search/subtitles?" + params.joinToString("&") {
                "${it.first}=${URLEncoder.encode(it.second, "UTF-8")}"
            }
            val text = app.get(url, headers = mapOf("User-Agent" to "Bitstream v1.0")).text
            val data = JSONObject(text).optJSONArray("data") ?: return@runCatching emptyList()

            val out = mutableListOf<Result>()
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val urlPath = item.optString("download_url")
                if (urlPath.isBlank()) continue
                val lang = item.optJSONObject("language")?.optString("code")?.ifBlank { null }
                val release = item.optString("release").ifBlank { null }
                val title = item.optString("film_title").ifBlank { release ?: "Subtitle" }

                // Only keep this episode when the release name pins one, and it does
                // not match what was asked for.
                val parsed = parseSeasonEpisode(release ?: "")
                if (season != null && season > 0) {
                    if (parsed.first == null || parsed.first != season) continue
                }
                if (episode != null && episode > 0) {
                    if (parsed.second == null || parsed.second != episode) continue
                }

                out.add(
                    Result(
                        url = "$HOST$urlPath",
                        language = lang ?: "xx",
                        name = title,
                        release = release ?: title,
                        season = parsed.first,
                        episode = parsed.second,
                        format = item.optString("format").ifBlank { null }
                    )
                )
                if (out.size >= 40) break
            }
            out.distinctBy { it.url }
        }.getOrDefault(emptyList())
    }

    /** Downloads and returns the subtitle file (best effort). */
    suspend fun download(context: Context, url: String, language: String): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (url.isBlank()) return@runCatching null
                val bytes = app.get(url).okhttpResponse.body?.bytes() ?: return@runCatching null
                val text = if (bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                    OpenSubtitles.unzipFirstSubtitle(bytes)
                } else {
                    bytes.toString(Charsets.UTF_8)
                } ?: return@runCatching null
                if (text.isBlank()) return@runCatching null

                val extension = SubtitleFiles.extensionFor(text)
                if (extension == null) {
                    AppLog.w("WebSubtitles", "download did not return a subtitle")
                    return@runCatching null
                }
                val file = File(
                    SubtitleFiles.dir(context),
                    "web_${System.currentTimeMillis()}_${language.ifBlank { "xx" }}.$extension"
                )
                file.writeText(text)
                // Same cap as the OpenSubtitles cache: web downloads used to add a
                // new file on every pick and never remove the old ones.
                SubtitleFiles.prune(context)
                file
            }.getOrNull()
        }

    /** Best-effort S{..}E{..} parse, returning (season, episode). */
    private fun parseSeasonEpisode(name: String): Pair<Int?, Int?> {
        val regex = Regex("(?i)(?:s(\\d{1,2})|season\\s*(\\d{1,2}))\\D*e(\\d{1,3})|e(\\d{1,3})")
        val m = regex.find(name) ?: return null to null
        val season = m.groupValues[1].ifBlank { m.groupValues[2] }.toIntOrNull()
        val episode = m.groupValues[3].ifBlank { m.groupValues[4] }.toIntOrNull()
        return season to episode
    }
}
