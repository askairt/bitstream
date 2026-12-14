package com.bitstream.app.data

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import java.util.Locale

/**
 * Optional in-app language override.
 *
 * The app UI ships its own strings for 34 languages, but by default it follows
 * the system locale. When the user picks a language here, the activity base
 * context is wrapped with that locale, so both the Compose strings and the
 * layout direction (for RTL languages) follow it; "System default" clears the
 * override. Applying it happens in the activity's `attachBaseContext`, which is
 * why choosing a language recreates the activity.
 */
object AppLanguage {
    private const val PREFS = "bitstream_language"
    private const val KEY = "tag"

    /** A language offered in Settings; an empty [tag] means the system default. */
    data class Choice(val tag: String, val label: String)

    /**
     * Languages that are actually translated in `stringsFor`. Labels are the
     * native names, so they read correctly whatever the current language is.
     */
    val choices: List<Choice> = listOf(
        Choice("", "System default"),
        Choice("en", "English"),
        Choice("id", "Bahasa Indonesia"),
        Choice("es", "Español"),
        Choice("pt", "Português"),
        Choice("fr", "Français"),
        Choice("de", "Deutsch"),
        Choice("ru", "Русский"),
        Choice("ar", "العربية"),
        Choice("hi", "हिन्दी"),
        Choice("zh", "中文"),
        Choice("ja", "日本語"),
        Choice("ko", "한국어"),
        Choice("tr", "Türkçe"),
        Choice("vi", "Tiếng Việt"),
        Choice("th", "ไทย"),
        Choice("it", "Italiano"),
        Choice("cs", "Čeština"),
        Choice("el", "Ελληνικά"),
        Choice("nl", "Nederlands"),
        Choice("pl", "Polski"),
        Choice("uk", "Українська"),
        Choice("fa", "فارسی"),
        Choice("bn", "বাংলা"),
        Choice("ro", "Română"),
        Choice("hu", "Magyar"),
        Choice("he", "עברית"),
        Choice("ms", "Bahasa Melayu"),
        Choice("sr", "Српски"),
        Choice("hr", "Hrvatski"),
        Choice("sv", "Svenska"),
        Choice("da", "Dansk"),
        Choice("fi", "Suomi"),
        Choice("no", "Norsk"),
        Choice("sk", "Slovenčina")
    )

    /** The chosen language tag, or null for the system default. */
    fun tag(ctx: Context): String? =
        prefs(ctx).getString(KEY, null)?.takeIf { it.isNotBlank() }

    fun set(ctx: Context, tag: String?) {
        prefs(ctx).edit().apply {
            if (tag.isNullOrBlank()) remove(KEY) else putString(KEY, tag)
        }.apply()
    }

    /** Wrap an activity base context with the chosen locale, if one is set. */
    fun wrap(base: Context): Context {
        val tag = tag(base)
        if (tag == null) {
            // Returning to "System default" must also drop the global default set
            // by an earlier choice, or formatting and lowercasing stay on the old
            // language until the process restarts.
            val config = base.resources.configuration
            val system = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                config.locales[0]
            } else {
                @Suppress("DEPRECATION")
                config.locale
            }
            if (system != null) Locale.setDefault(system)
            return base
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
