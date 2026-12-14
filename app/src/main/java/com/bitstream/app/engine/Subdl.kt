package com.bitstream.app.engine

import android.content.Context
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/**
 * SubDL client (subdl.com), ported from CloudStream's provider.
 *
 * SubDL is account based: signing in with an email and password returns an API
 * key that the search and download endpoints then take. The free key is stored
 * locally after a successful sign-in, and the user may also paste one directly.
 */
object Subdl {
    private const val API = "https://api.subdl.com"
    private const val ENDPOINT = "$API/api/v1/subtitles"
    private const val DOWNLOAD = "https://dl.subdl.com"

    data class Result(
        val url: String,
        val language: String,
        val name: String,
        val release: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val hearingImpaired: Boolean = false
    )

    data class LoginResult(val apiKey: String?, val error: String?)

    /** Signs in with the account's email and password and returns the API key. */
    suspend fun login(email: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        if (email.isBlank() || password.isBlank()) {
            return@withContext LoginResult(null, "Missing email or password")
        }
        runCatching {
            val body = app.post(
                url = "$API/login",
                json = mapOf("email" to email.trim(), "password" to password)
            ).text
            val token = runCatching { JSONObject(body).optString("token") }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: return@runCatching LoginResult(
                    null,
                    runCatching { JSONObject(body).optString("message") }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: "Sign-in failed"
                )

            val keyBody = app.get(
                url = "$API/user/userApi",
                headers = mapOf("Authorization" to "Bearer $token")
            ).text
            val key = runCatching { JSONObject(keyBody).optString("api_key") }.getOrNull()
                ?.takeIf { it.isNotBlank() }
            if (key == null) LoginResult(null, "No API key in the response")
            else LoginResult(key, null)
        }.getOrElse { e ->
            AppLog.w("SubDL", "login failed: ${e.javaClass.simpleName} ${e.message}")
            LoginResult(null, e.message ?: "Network error")
        }
    }

    suspend fun search(
        apiKey: String,
        query: String,
        language: String? = null,
        imdbId: Int? = null,
        year: Int? = null,
        season: Int? = null,
        episode: Int? = null
    ): List<Result> = withContext(Dispatchers.IO) {
        runCatching {
            if (apiKey.isBlank()) return@runCatching emptyList()
            if ((imdbId ?: 0) <= 0 && query.isBlank()) return@runCatching emptyList()

            val params = buildList {
                add("api_key" to apiKey)
                if ((imdbId ?: 0) > 0) {
                    add("imdb_id" to "tt%07d".format(imdbId))
                } else {
                    add("film_name" to query)
                    year?.takeIf { it > 0 }?.let { add("year" to "$it") }
                }
                SubtitleLanguages.subdlCode(language)?.let { add("languages" to it) }
                season?.takeIf { it > 0 }?.let { add("season_number" to "$it") }
                episode?.takeIf { it > 0 }?.let { add("episode_number" to "$it") }
            }
            val url = ENDPOINT + "?" + params.joinToString("&") {
                "${it.first}=${URLEncoder.encode(it.second, "UTF-8")}"
            }

            val text = app.get(
                url = url,
                headers = mapOf("Accept" to "application/json")
            ).text
            val data = JSONObject(text).optJSONArray("subtitles") ?: return@runCatching emptyList()

            val out = mutableListOf<Result>()
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val path = item.optString("url").takeIf { it.isNotBlank() } ?: continue
                val release = item.optString("release_name").takeIf { it.isNotBlank() }
                val name = item.optString("name").takeIf { it.isNotBlank() }
                    ?: release ?: query.ifBlank { "Subtitle" }
                val lang = SubtitleLanguages.fromSubdl(item.optString("lang"))
                    ?: SubtitleLanguages.codeFromName(item.optString("language"))
                    ?: "xx"
                out.add(
                    Result(
                        url = path,
                        language = lang,
                        name = name,
                        release = release ?: name,
                        season = item.optInt("season", -1).takeIf { it > 0 },
                        episode = item.optInt("episode", -1).takeIf { it > 0 },
                        hearingImpaired = item.optBoolean("hi", false)
                    )
                )
                if (out.size >= 60) break
            }
            out.distinctBy { it.url }
        }.getOrDefault(emptyList())
    }

    /** Downloads a result's zip and extracts the subtitle into the cache. */
    suspend fun download(context: Context, path: String, language: String): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (path.isBlank()) return@runCatching null
                val url = if (path.startsWith("http")) path else "$DOWNLOAD$path"
                val bytes = app.get(url).okhttpResponse.body?.bytes() ?: return@runCatching null
                val file = SubtitleFiles.savePayload(context, "subdl", language, bytes)
                if (file == null) AppLog.w("SubDL", "download did not return a subtitle")
                file
            }.getOrNull()
        }
}
