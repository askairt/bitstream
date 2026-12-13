package com.bitstream.app.engine

import android.content.Context
import com.bitstream.app.data.SubtitleAccountPrefs
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.zip.ZipInputStream

/**
 * Minimal OpenSubtitles client (same API shape CloudStream uses).
 *
 * Requires an **API key** supplied by the user (free at opensubtitles.com):
 * it is stored locally and never bundled. Downloading a file additionally
 * requires a free account (username + password → bearer token).
 */
object OpenSubtitles {
    private const val HOST = "https://api.opensubtitles.com/api/v1"
    private const val USER_AGENT = "Bitstream v1.0"


    private fun headers(apiKey: String) = mapOf(
        "user-agent" to USER_AGENT,
        "Api-Key" to apiKey,
        "Content-Type" to "application/json",
        "Accept" to "application/json"
    )

    data class Result(
        val fileId: Int,
        val language: String,
        val name: String,
        val downloads: Int,
        val release: String? = null,
        val season: Int? = null,
        val episode: Int? = null
    )

    suspend fun search(
        apiKey: String,
        query: String,
        language: String? = null,
        imdbId: Int? = null,
        year: Int? = null,
        season: Int? = null,
        episode: Int? = null,
        type: String? = null
    ): List<Result> = withContext(Dispatchers.IO) {
        runCatching {
            if (apiKey.isBlank()) return@runCatching emptyList()
            val useImdb = (imdbId ?: 0) > 0
            if (!useImdb && query.isBlank()) return@runCatching emptyList()

            // Mirror CloudStream: search by imdb_id when we have it (exact), else by
            // text, and always narrow by language/year/season/episode.
            val params = buildList {
                if (useImdb) add("imdb_id" to imdbId.toString()) else add("query" to query)
                language?.takeIf { it.isNotBlank() }?.let { add("languages" to it) }
                year?.takeIf { it > 0 }?.let { add("year" to "$it") }
                season?.takeIf { it > 0 }?.let { add("season_number" to "$it") }
                episode?.takeIf { it > 0 }?.let { add("episode_number" to "$it") }
                type?.takeIf { it.isNotBlank() }?.let { add("type" to it) }
            }
            val url = "$HOST/subtitles?" + params.joinToString("&") {
                "${it.first}=${URLEncoder.encode(it.second, "UTF-8")}"
            }

            val text = app.get(url, headers = headers(apiKey)).text
            val data = JSONObject(text).optJSONArray("data") ?: return@runCatching emptyList()
            val out = mutableListOf<Result>()
            for (i in 0 until data.length()) {
                val attributes = data.optJSONObject(i)?.optJSONObject("attributes") ?: continue
                val file = attributes.optJSONArray("files")?.optJSONObject(0) ?: continue
                val id = file.optInt("file_id")
                if (id == 0) continue

                val feature = attributes.optJSONObject("feature_details")
                val featureTitle = feature?.optString("title")?.takeIf { it.isNotBlank() }
                    ?: feature?.optString("movie_name")?.takeIf { it.isNotBlank() }
                val release = attributes.optString("release").takeIf { it.isNotBlank() }
                val fileName = file.optString("file_name").takeIf { it.isNotBlank() }

                out.add(
                    Result(
                        fileId = id,
                        language = attributes.optString("language"),
                        name = featureTitle ?: fileName ?: release ?: "Subtitle",
                        downloads = attributes.optInt("download_count"),
                        release = release ?: fileName,
                        season = feature?.optInt("season_number", -1)?.takeIf { it > 0 },
                        episode = feature?.optInt("episode_number", -1)?.takeIf { it > 0 }
                    )
                )
                if (out.size >= 60) break
            }
            out.distinctBy { it.fileId }
        }.getOrDefault(emptyList())
            .let { list ->
                // Keep only the requested episode (when the API reports one) and drop
                // results that share no meaningful word with the query.
                val byEpisode = list.filter { r ->
                    (season == null || season <= 0 || r.season == null || r.season == season) &&
                        (episode == null || episode <= 0 || r.episode == null || r.episode == episode)
                }
                val relevant = if (imdbId != null && imdbId > 0) byEpisode
                else byEpisode.filter { isRelevant(it, query) }
                relevant.sortedByDescending { it.downloads }
            }
    }

    /** Drops results that share no meaningful word with the query. */
    private fun isRelevant(result: Result, query: String): Boolean {
        val words = query.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }
        if (words.isEmpty()) return true
        val haystack = "${result.name} ${result.release.orEmpty()}".lowercase()
        val hits = words.count { haystack.contains(it) }
        return hits >= maxOf(1, words.size / 2)
    }

    /**
     * Tries the most accurate search first and widens only when needed:
     * 1. imdb id (exact), 2. query + season/episode, 3. query only.
     */
    suspend fun searchSmart(
        apiKey: String,
        query: String,
        language: String? = null,
        imdbId: Int? = null,
        year: Int? = null,
        season: Int? = null,
        episode: Int? = null,
        type: String? = null
    ): List<Result> {
        if ((imdbId ?: 0) > 0) {
            val byImdb = search(apiKey, query, language, imdbId, year, season, episode, type)
            if (byImdb.isNotEmpty()) return byImdb
        }
        val byQuery = search(apiKey, query, language, null, year, season, episode, type)
        if (byQuery.isNotEmpty()) return byQuery
        // Broadest: drop year/season/episode filters.
        return search(apiKey, query, language, null, null, null, null, type)
    }

    /** Result of a sign-in attempt: a token, or the reason it was rejected. */
    data class LoginResult(val token: String?, val error: String?)

    /** Returns a bearer token, or the API's message when the login is rejected. */
    suspend fun login(apiKey: String, username: String, password: String): LoginResult =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) return@withContext LoginResult(null, "Missing API key")
            runCatching {
                val response = app.post(
                    url = "$HOST/login",
                    headers = headers(apiKey),
                    json = mapOf("username" to username, "password" to password)
                )
                val body = response.text
                AppLog.d("OpenSubtitles", "login HTTP ${response.code}: ${body.take(300)}")
                val json = runCatching { JSONObject(body) }.getOrNull()
                val token = json?.optString("token")?.takeIf { it.isNotBlank() }
                if (token != null) {
                    LoginResult(token, null)
                } else {
                    val message = json?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: json?.optJSONArray("errors")?.let { arr ->
                            (0 until arr.length()).mapNotNull { i ->
                                arr.optJSONObject(i)?.optString("title")?.takeIf { it.isNotBlank() }
                            }.joinToString("; ").takeIf { it.isNotBlank() }
                        }
                        ?: "HTTP ${response.code}"
                    LoginResult(null, message)
                }
            }.getOrElse { e ->
                AppLog.w("OpenSubtitles", "login failed: ${e.javaClass.simpleName} ${e.message}")
                LoginResult(null, e.message ?: "Network error")
            }
        }

    /** Downloads and extracts a subtitle file into the app cache. */
    suspend fun download(
        apiKey: String,
        context: Context,
        fileId: Int,
        token: String,
        language: String
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            if (apiKey.isBlank()) return@runCatching null

            suspend fun request(bearer: String) = app.post(
                url = "$HOST/download",
                headers = headers(apiKey) + ("Authorization" to "Bearer $bearer"),
                json = mapOf("file_id" to fileId.toString())
            )

            var response = request(token)
            if (response.code == 401 || response.code == 403) {
                // The cached bearer token expires; log in again with the saved
                // account and retry once instead of failing every download.
                val user = SubtitleAccountPrefs.username(context)
                val pass = SubtitleAccountPrefs.password(context)
                if (user.isNotBlank() && pass.isNotBlank()) {
                    val fresh = login(apiKey, user, pass).token
                    if (fresh != null) {
                        SubtitleAccountPrefs.saveToken(context, fresh)
                        response = request(fresh)
                    }
                }
            }
            AppLog.d("OpenSubtitles", "download HTTP ${response.code} for fileId=$fileId")
            val body = response.text
            val link = JSONObject(body).optString("link")
            if (link.isBlank()) {
                AppLog.w("OpenSubtitles", "download refused: ${body.take(200)}")
                return@runCatching null
            }

            val bytes = app.get(link).okhttpResponse.body?.bytes() ?: return@runCatching null
            val text = if (bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                unzipFirstSubtitle(bytes)
            } else {
                bytes.toString(Charsets.UTF_8)
            } ?: return@runCatching null
            if (text.isBlank()) return@runCatching null
            val extension = SubtitleFiles.extensionFor(text)
            if (extension == null) {
                // A 200 with an HTML error page used to be saved as .srt, and
                // media3 then disabled the track on every playback.
                AppLog.w("OpenSubtitles", "fileId=$fileId did not return a subtitle")
                return@runCatching null
            }

            val file = File(
                SubtitleFiles.dir(context),
                "sub_${fileId}_${language.ifBlank { "xx" }}.$extension"
            )
            file.writeText(text)
            // Prune the cache without touching what may still be attached.
            SubtitleFiles.prune(context)
            file
        }.getOrNull()
    }

    internal fun unzipFirstSubtitle(bytes: ByteArray): String? {
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase()
                if (name.endsWith(".srt") || name.endsWith(".vtt") ||
                    name.endsWith(".ass") || name.endsWith(".ssa")
                ) {
                    return zip.readBytes().toString(Charsets.UTF_8)
                }
                entry = zip.nextEntry
            }
        }
        return null
    }
}
