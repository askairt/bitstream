package com.bitstream.app.engine

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.MainAPI

/** Per-provider enable/disable, persisted locally. */
object ProviderPrefs {
    private const val PREFS = "bitstream_providers"
    private const val KEY_DISABLED = "disabled_providers"

    private val versionState = mutableIntStateOf(0)

    /** Read in Compose to react to provider changes. */
    val version: Int get() = versionState.intValue

    private fun context(ctx: Context? = null): Context? = ctx ?: CloudStreamApp.context

    fun disabled(ctx: Context? = null): Set<String> =
        context(ctx)?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.getStringSet(KEY_DISABLED, emptySet())?.toSet() ?: emptySet()

    fun isEnabled(name: String, ctx: Context? = null): Boolean = name !in disabled(ctx)

    fun setEnabled(name: String, enabled: Boolean, ctx: Context? = null) {
        val c = context(ctx) ?: return
        val current = disabled(c).toMutableSet()
        if (enabled) current.remove(name) else current.add(name)
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_DISABLED, current).apply()
        versionState.intValue++
    }

    /** One write for a bulk enable/disable, so selecting 100 providers is cheap. */
    fun setEnabledAll(names: Collection<String>, enabled: Boolean, ctx: Context? = null) {
        val c = context(ctx) ?: return
        if (names.isEmpty()) return
        val current = disabled(c).toMutableSet()
        if (enabled) current.removeAll(names.toSet()) else current.addAll(names)
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_DISABLED, current).apply()
        versionState.intValue++
    }

    fun enabledApis(ctx: Context? = null): List<MainAPI> =
        APIHolder.apis.toList()
            .filter { isEnabled(it.name, ctx) }
            .distinctBy { it.name }
}