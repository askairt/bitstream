package com.bitstream.app.engine

import android.content.Context
import com.bitstream.app.BuildConfig
import com.bitstream.app.data.TraktPrefs
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Small Trakt client: device-code sign in, token refresh and scrobble.
 *
 * Trakt no longer issues a client secret to normal apps, and the device flow only
 * needs the public client id. The id is supplied at build time (see
 * app/build.gradle.kts) and never committed, matching the "no bundled API keys"
 * rule. Without it [isConfigured] is false and the UI says so instead of offering
 * a sign in that cannot work.
 *
 * OAuth lives on auth.trakt.tv; the data API stays on api.trakt.tv. Calls go
 * through the shared OkHttp client so the user's DNS/proxy settings apply. The
 * raw response code is kept on purpose: the device flow reports "still waiting"
 * as HTTP 400, which a throwing helper would turn into an error.
 */
object Trakt {
    private const val AUTH_HOST = "https://auth.trakt.tv"
    private const val API_HOST = "https://api.trakt.tv"
    private const val TAG = "Trakt"
    private const val ACTIVATE_URL = "https://auth.trakt.tv/activate"
    // Echoed on refresh only. Device flow never redirects, so this just has to
    // match the value registered on the Trakt app.
    private const val REDIRECT_URI = "urn:ietf:wg:oauth:2.0:oob"
    private val JSON = "application/json; charset=utf-8".toMediaType()

    /**
     * Outlives a playback session on purpose: a stop sent as the player closes
     * must still reach Trakt, so scrobbles are not tied to the screen's scope.
     */
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Refresh tokens are single-use, so two scrobbles refreshing at once would
    // invalidate each other. One at a time, re-checking inside the lock.
    private val refreshMutex = Mutex()

    val clientId: String get() = BuildConfig.TRAKT_CLIENT_ID

    /** True when this build carries a usable client id. */
    val isConfigured: Boolean get() = clientId.isNotBlank()

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUrl: String,
        val expiresIn: Int,
        val interval: Int
    )

    data class Tokens(
        val accessToken: String,
        val refreshToken: String?,
        val expiresAt: Long
    )

    sealed interface PollResult {
        data class Success(val tokens: Tokens) : PollResult
        data object Pending : PollResult
        data object SlowDown : PollResult
        data object Expired : PollResult
        data object Denied : PollResult
        data object Invalid : PollResult
        data object AlreadyUsed : PollResult
        data object Error : PollResult
    }

    enum class ScrobbleAction(val path: String) {
        Start("start"),
        Pause("pause"),
        Stop("stop")
    }

    private data class HttpResult(val code: Int, val body: String)

    private suspend fun call(
        method: String,
        url: String,
        token: String? = null,
        json: String? = null
    ): HttpResult = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("trakt-api-version", "2")
            .header("trakt-api-key", clientId)
        if (token != null) builder.header("Authorization", "Bearer $token")
        val body = json?.toRequestBody(JSON)
        if (method == "POST") {
            builder.post(body ?: ByteArray(0).toRequestBody(JSON))
        } else {
            builder.get()
        }
        app.baseClient.newCall(builder.build()).execute().use { response ->
            HttpResult(response.code, response.body?.string().orEmpty())
        }
    }

    private fun parseTokens(json: JSONObject): Tokens {
        val created = json.optLong("created_at", 0L)
        val expiresIn = json.optLong("expires_in", 0L)
        val expiresAt = if (created > 0 && expiresIn > 0) created + expiresIn else 0L
        return Tokens(
            accessToken = json.optString("access_token"),
            refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() },
            expiresAt = expiresAt
        )
    }

    /** Starts the device flow. The user approves [DeviceCode.userCode] on the web. */
    suspend fun requestDeviceCode(): DeviceCode? {
        if (!isConfigured) return null
        val res = runCatching {
            call(
                "POST",
                "$AUTH_HOST/oauth/device/code",
                json = JSONObject().put("client_id", clientId).toString()
            )
        }.getOrNull() ?: return null
        if (res.code != 200) {
            AppLog.w(TAG, "device code HTTP ${res.code}: ${res.body.take(200)}")
            return null
        }
        return runCatching {
            val json = JSONObject(res.body)
            DeviceCode(
                deviceCode = json.optString("device_code"),
                userCode = json.optString("user_code"),
                verificationUrl = json.optString("verification_url")
                    .ifBlank { ACTIVATE_URL },
                expiresIn = json.optInt("expires_in", 600),
                interval = json.optInt("interval", 5)
            ).takeIf { it.deviceCode.isNotBlank() && it.userCode.isNotBlank() }
        }.getOrNull()
    }

    /**
     * One poll of the device token endpoint. The caller loops at the server's
     * [DeviceCode.interval]; a 400 means "still pending", not an error.
     */
    suspend fun pollDeviceToken(deviceCode: String): PollResult {
        val res = runCatching {
            call(
                "POST",
                "$AUTH_HOST/oauth/device/token",
                json = JSONObject()
                    .put("code", deviceCode)
                    .put("client_id", clientId)
                    .toString()
            )
        }.getOrElse {
            AppLog.w(TAG, "device token failed: ${it.javaClass.simpleName} ${it.message}")
            return PollResult.Error
        }
        return when (res.code) {
            200 -> {
                val tokens = runCatching { parseTokens(JSONObject(res.body)) }.getOrNull()
                if (tokens == null || tokens.accessToken.isBlank()) PollResult.Error
                else PollResult.Success(tokens)
            }
            400 -> PollResult.Pending
            404 -> PollResult.Invalid
            409 -> PollResult.AlreadyUsed
            410 -> PollResult.Expired
            418 -> PollResult.Denied
            429 -> PollResult.SlowDown
            else -> {
                AppLog.w(TAG, "device token HTTP ${res.code}: ${res.body.take(200)}")
                PollResult.Error
            }
        }
    }

    /** Exchanges a refresh token for a fresh access token. */
    suspend fun refresh(ctx: Context): String? = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            // Another caller may have refreshed while this one waited.
            val current = TraktPrefs.accessToken(ctx)
            val expires = TraktPrefs.expiresAt(ctx)
            if (current != null && expires > 0 &&
                System.currentTimeMillis() / 1000 < expires - 3600
            ) {
                return@withLock current
            }
            val refresh = TraktPrefs.refreshToken(ctx) ?: return@withLock null
            val res = runCatching {
                call(
                    "POST",
                    "$AUTH_HOST/oauth/token",
                    json = JSONObject()
                        .put("refresh_token", refresh)
                        .put("client_id", clientId)
                        .put("redirect_uri", REDIRECT_URI)
                        .put("grant_type", "refresh_token")
                        .toString()
                )
            }.getOrNull() ?: return@withLock null
            if (res.code != 200) {
                AppLog.w(TAG, "refresh HTTP ${res.code}: ${res.body.take(200)}")
                return@withLock null
            }
            val tokens = runCatching { parseTokens(JSONObject(res.body)) }.getOrNull()
                ?: return@withLock null
            if (tokens.accessToken.isBlank()) return@withLock null
            // Refresh tokens are single-use: always keep the one from the response.
            TraktPrefs.saveTokens(
                ctx,
                tokens.accessToken,
                tokens.refreshToken ?: refresh,
                tokens.expiresAt
            )
            tokens.accessToken
        }
    }

    /**
     * The current access token, refreshed shortly before it expires so a long
     * session does not fail a scrobble in the middle of an episode.
     */
    suspend fun validToken(ctx: Context): String? {
        val token = TraktPrefs.accessToken(ctx) ?: return null
        val expires = TraktPrefs.expiresAt(ctx)
        if (expires > 0 && System.currentTimeMillis() / 1000 >= expires - 3600) {
            return refresh(ctx) ?: token
        }
        return token
    }

    /** Reads the signed-in account so the UI can show a name. Best effort. */
    suspend fun fetchUser(ctx: Context): Boolean {
        val token = validToken(ctx) ?: return false
        val res = runCatching { call("GET", "$API_HOST/users/me", token) }.getOrNull() ?: return false
        if (res.code != 200) {
            AppLog.w(TAG, "users/me HTTP ${res.code}")
            return false
        }
        return runCatching {
            val json = JSONObject(res.body)
            val user = json.optJSONObject("user") ?: json
            TraktPrefs.saveUser(ctx, user.optString("username"), user.optString("name"))
            true
        }.getOrDefault(false)
    }

    /** Revokes the token (best effort) and forgets the local account. */
    suspend fun signOut(ctx: Context) {
        val token = TraktPrefs.accessToken(ctx)
        if (token != null && isConfigured) {
            runCatching {
                call(
                    "POST",
                    "$AUTH_HOST/oauth/revoke",
                    json = JSONObject()
                        .put("token", token)
                        .put("client_id", clientId)
                        .toString()
                )
            }
        }
        TraktPrefs.clear(ctx)
    }

    /**
     * Sends a start, pause or stop for one movie or episode. [progress] is 0..100.
     * Returns true when Trakt accepted the request.
     */
    suspend fun scrobble(
        ctx: Context,
        action: ScrobbleAction,
        tmdbId: Int,
        isTv: Boolean,
        season: Int?,
        episode: Int?,
        progress: Float
    ): Boolean {
        val token = validToken(ctx) ?: return false
        val payload = JSONObject()
        if (isTv && season != null && episode != null) {
            payload.put("show", JSONObject().put("ids", JSONObject().put("tmdb", tmdbId)))
            payload.put("episode", JSONObject().put("season", season).put("number", episode))
        } else {
            payload.put("movie", JSONObject().put("ids", JSONObject().put("tmdb", tmdbId)))
        }
        payload.put("progress", progress.coerceIn(0f, 100f).toDouble())

        val res = runCatching {
            call("POST", "$API_HOST/scrobble/${action.path}", token, payload.toString())
        }.getOrNull() ?: return false
        val ok = res.code in 200..299
        if (!ok) AppLog.d(TAG, "scrobble ${action.path} tmdb=$tmdbId HTTP ${res.code}")
        return ok
    }
}