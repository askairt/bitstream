package com.bitstream.app.engine

import android.content.Context

/**
 * Remembers the plugins the user uninstalled, so the engine's auto-install of the
 * bundled assets and the default provider set does not bring them back on the
 * next sync. Installing the plugin again from Available clears the flag.
 */
object PluginRemovalPrefs {
    private const val PREFS = "bitstream_plugin_removal"
    private const val KEY_REMOVED = "removed_plugins"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun removed(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_REMOVED, emptySet())?.toSet() ?: emptySet()

    fun isRemoved(ctx: Context, internalName: String): Boolean =
        internalName in removed(ctx)

    fun setRemoved(ctx: Context, internalName: String, removed: Boolean) {
        if (internalName.isBlank()) return
        val current = removed(ctx).toMutableSet()
        if (removed) current.add(internalName) else current.remove(internalName)
        prefs(ctx).edit().putStringSet(KEY_REMOVED, current).apply()
    }
}
