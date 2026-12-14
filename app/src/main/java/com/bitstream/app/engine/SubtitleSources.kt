package com.bitstream.app.engine

import android.content.Context
import com.bitstream.app.data.AppInfo
import com.bitstream.app.data.SubtitleAccountPrefs
import com.bitstream.app.data.SubtitleProviderPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import java.io.File

/** What a provider needs before it can be used, for the settings screen. */
enum class SubtitleAuthKind {
    /** No account or key at all. */
    FREE,

    /** A single API key the user pastes in. */
    API_KEY,

    /** An account (email/username + password) that yields a key or token. */
    ACCOUNT
}

/** A subtitle search, normalised across providers. */
data class SubtitleRequest(
    val query: String,
    val language: String? = null,
    val imdbId: Int? = null,
    val year: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val isTv: Boolean = false
)

/** One provider result, tagged with where it came from. */
data class SubtitleHit(
    val providerId: String,
    val providerName: String,
    /** Provider-specific handle passed back to [SubtitleSource.download]. */
    val token: String,
    val language: String,
    val name: String,
    val release: String? = null,
    val downloads: Int = 0,
    val hearingImpaired: Boolean = false,
    val format: String? = null
)

/** A searchable, downloadable source of subtitles. */
interface SubtitleSource {
    val id: String
    val name: String
    val authKind: SubtitleAuthKind
    val signupUrl: String?

    fun isConfigured(context: Context): Boolean

    suspend fun search(context: Context, request: SubtitleRequest): List<SubtitleHit>

    suspend fun download(context: Context, hit: SubtitleHit): File?
}

/** The registry of subtitle providers and the fan-out search over them. */
object SubtitleSources {
    val all: List<SubtitleSource> = listOf(
        OpenSubtitlesSource,
        SubdlSource,
        SubSourceSource,
        WebsiteSubtitleSource
    )

    fun byId(id: String): SubtitleSource? = all.firstOrNull { it.id == id }

    /** Providers that are switched on and have everything they need. */
    fun enabled(context: Context): List<SubtitleSource> =
        all.filter { SubtitleProviderPrefs.isEnabled(context, it.id) && it.isConfigured(context) }

    /**
     * Searches every enabled provider at once and merges the results. One slow or
     * failing provider cannot hold up the sheet: each runs in its own job with a
     * timeout and any failure just drops that provider's rows.
     */
    suspend fun searchAll(context: Context, request: SubtitleRequest): List<SubtitleHit> =
        coroutineScope {
            enabled(context).map { source ->
                async(Dispatchers.IO) {
                    runCatching {
                        withTimeout(20_000) { source.search(context, request) }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
}

// ---------------------------------------------------------------------------
// Providers
// ---------------------------------------------------------------------------

object OpenSubtitlesSource : SubtitleSource {
    override val id = "opensubtitles"
    override val name = "OpenSubtitles"
    override val authKind = SubtitleAuthKind.ACCOUNT
    override val signupUrl = AppInfo.OPENSUBTITLES_API_URL

    override fun isConfigured(context: Context): Boolean =
        SubtitleAccountPrefs.apiKey(context).isNotBlank()

    override suspend fun search(context: Context, request: SubtitleRequest): List<SubtitleHit> {
        val key = SubtitleAccountPrefs.apiKey(context)
        if (key.isBlank()) return emptyList()
        return OpenSubtitles.searchSmart(
            apiKey = key,
            query = request.query,
            language = request.language,
            imdbId = request.imdbId,
            year = if (request.isTv) null else request.year,
            season = request.season,
            episode = request.episode,
            type = if (request.isTv) "episode" else "movie"
        ).map { result ->
            SubtitleHit(
                providerId = id,
                providerName = name,
                token = result.fileId.toString(),
                language = SubtitleLanguages.normalize(result.language) ?: result.language,
                name = result.name,
                release = result.release,
                downloads = result.downloads
            )
        }
    }

    override suspend fun download(context: Context, hit: SubtitleHit): File? {
        val key = SubtitleAccountPrefs.apiKey(context)
        val fileId = hit.token.toIntOrNull() ?: return null
        var token = SubtitleAccountPrefs.token(context)
        if (token == null) {
            // Downloads need a signed-in bearer token; sign in with the saved
            // account once so a fresh install does not fail on the first pick.
            val user = SubtitleAccountPrefs.username(context)
            val pass = SubtitleAccountPrefs.password(context)
            if (user.isNotBlank() && pass.isNotBlank()) {
                token = OpenSubtitles.login(key, user, pass).token
                token?.let { SubtitleAccountPrefs.saveToken(context, it) }
            }
        }
        if (token == null) return null
        return OpenSubtitles.download(key, context, fileId, token, hit.language)
    }
}

object SubdlSource : SubtitleSource {
    override val id = "subdl"
    override val name = "SubDL"
    override val authKind = SubtitleAuthKind.ACCOUNT
    override val signupUrl = "https://subdl.com/panel/register"

    override fun isConfigured(context: Context): Boolean =
        SubtitleProviderPrefs.value(context, id, "api_key").isNotBlank()

    override suspend fun search(context: Context, request: SubtitleRequest): List<SubtitleHit> {
        val key = SubtitleProviderPrefs.value(context, id, "api_key")
        return Subdl.search(
            apiKey = key,
            query = request.query,
            language = request.language,
            imdbId = request.imdbId,
            year = if (request.isTv) null else request.year,
            season = request.season,
            episode = request.episode
        ).map { result ->
            SubtitleHit(
                providerId = id,
                providerName = name,
                token = result.url,
                language = result.language,
                name = result.name,
                release = result.release,
                hearingImpaired = result.hearingImpaired
            )
        }
    }

    override suspend fun download(context: Context, hit: SubtitleHit): File? =
        Subdl.download(context, hit.token, hit.language)
}

object SubSourceSource : SubtitleSource {
    override val id = "subsource"
    override val name = "SubSource"
    override val authKind = SubtitleAuthKind.FREE
    override val signupUrl: String? = null

    override fun isConfigured(context: Context): Boolean = true

    override suspend fun search(context: Context, request: SubtitleRequest): List<SubtitleHit> =
        SubSource.search(
            language = request.language,
            imdbId = request.imdbId,
            season = request.season,
            episode = request.episode,
            isTv = request.isTv
        ).map { result ->
            SubtitleHit(
                providerId = id,
                providerName = name,
                token = result.link,
                language = result.language,
                name = result.name,
                release = result.name,
                hearingImpaired = result.hearingImpaired
            )
        }

    override suspend fun download(context: Context, hit: SubtitleHit): File? =
        SubSource.download(context, hit.token, hit.language)
}

object WebsiteSubtitleSource : SubtitleSource {
    override val id = "subtitles.website"
    override val name = "subtitles.website"
    override val authKind = SubtitleAuthKind.FREE
    override val signupUrl: String? = null

    override fun isConfigured(context: Context): Boolean = true

    override suspend fun search(context: Context, request: SubtitleRequest): List<SubtitleHit> =
        WebSubtitles.search(
            query = request.query,
            language = request.language,
            imdbId = request.imdbId,
            season = request.season,
            episode = request.episode
        ).map { result ->
            SubtitleHit(
                providerId = id,
                providerName = name,
                token = result.url,
                language = SubtitleLanguages.normalize(result.language) ?: result.language,
                name = result.name,
                release = result.release,
                format = result.format
            )
        }

    override suspend fun download(context: Context, hit: SubtitleHit): File? =
        WebSubtitles.download(context, hit.token, hit.language)
}
