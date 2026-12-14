package com.bitstream.app.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf

/**
 * Trakt account, tokens and the scrobble switch, kept on the device only.
 *
 * The app ships no client secret, so tokens are the only thing stored here. They
 * are per install and cleared by "Disconnect"; nothing is uploaded, and the
 * scrobbler just talks to Trakt directly.
 */
object TraktPrefs {
    private const val PREFS = "bitstream_trakt"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_EXPIRES = "expires_at"
    private const val KEY_USER = "username"
    private const val KEY_NAME = "name"
    private const val KEY_SCROBBLE = "scrobble"

    private val revisionState = mutableIntStateOf(0)

    /** Read this in Compose to recompose when the account or switch changes. */
    val revision: Int get() = revisionState.intValue

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun accessToken(ctx: Context): String? =
        prefs(ctx).getString(KEY_ACCESS, null)?.takeIf { it.isNotBlank() }

    fun refreshToken(ctx: Context): String? =
        prefs(ctx).getString(KEY_REFRESH, null)?.takeIf { it.isNotBlank() }

    /** Epoch seconds when the access token expires, or 0 when unknown. */
    fun expiresAt(ctx: Context): Long = prefs(ctx).getLong(KEY_EXPIRES, 0L)

    fun username(ctx: Context): String = prefs(ctx).getString(KEY_USER, "") ?: ""

    fun displayName(ctx: Context): String =
        (prefs(ctx).getString(KEY_NAME, "") ?: "").ifBlank { username(ctx) }

    fun isSignedIn(ctx: Context): Boolean = accessToken(ctx) != null

    fun scrobbleEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SCROBBLE, true)

    fun setScrobbleEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SCROBBLE, value).apply()
        revisionState.intValue++
    }

    fun saveTokens(ctx: Context, access: String, refresh: String?, expiresAt: Long) {
        prefs(ctx).edit()
            .putString(KEY_ACCESS, access)
            .putString(KEY_REFRESH, refresh.orEmpty())
            .putLong(KEY_EXPIRES, expiresAt)
            .apply()
        revisionState.intValue++
    }

    fun saveUser(ctx: Context, username: String, name: String) {
        prefs(ctx).edit()
            .putString(KEY_USER, username)
            .putString(KEY_NAME, name)
            .apply()
        revisionState.intValue++
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        revisionState.intValue++
    }
}