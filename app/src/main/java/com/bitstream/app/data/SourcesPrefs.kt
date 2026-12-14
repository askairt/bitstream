package com.bitstream.app.data

import android.content.Context

/**
 * Sort and filter choices for the Sources screen. They are remembered so the
 * list does not reset to the default order every time the tab is opened.
 */
object SourcesPrefs {
    private const val PREFS = "bitstream_sources"
    private const val KEY_PROVIDER_SORT = "provider_sort"
    private const val KEY_PROVIDER_FILTER = "provider_filter"
    private const val KEY_EXTENSION_SORT = "extension_sort"
    private const val KEY_EXTENSION_FILTER = "extension_filter"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun providerSort(ctx: Context): Int = prefs(ctx).getInt(KEY_PROVIDER_SORT, 0)

    fun setProviderSort(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_PROVIDER_SORT, value).apply()
    }

    fun providerFilter(ctx: Context): Int = prefs(ctx).getInt(KEY_PROVIDER_FILTER, 0)

    fun setProviderFilter(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_PROVIDER_FILTER, value).apply()
    }

    fun extensionSort(ctx: Context): Int = prefs(ctx).getInt(KEY_EXTENSION_SORT, 0)

    fun setExtensionSort(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_EXTENSION_SORT, value).apply()
    }

    fun extensionFilter(ctx: Context): Int = prefs(ctx).getInt(KEY_EXTENSION_FILTER, 0)

    fun setExtensionFilter(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_EXTENSION_FILTER, value).apply()
    }
}