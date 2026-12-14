package com.bitstream.app.engine

/**
 * Language code helpers for the subtitle providers.
 *
 * Each provider speaks a different dialect: OpenSubtitles wants its own tags,
 * SubDL wants upper-case ISO codes with a handful of exceptions, and SubSource
 * filters by the English language name. The app standardises on lower-case
 * ISO 639-1 tags, so every provider query and result is translated here.
 */
object SubtitleLanguages {

    private val names = mapOf(
        "af" to "Afrikaans", "ar" to "Arabic", "az" to "Azerbaijani", "be" to "Belarusian",
        "bg" to "Bulgarian", "bn" to "Bengali", "bs" to "Bosnian", "ca" to "Catalan",
        "cs" to "Czech", "da" to "Danish", "de" to "German", "el" to "Greek",
        "en" to "English", "eo" to "Esperanto", "es" to "Spanish", "et" to "Estonian",
        "fa" to "Persian", "fi" to "Finnish", "fr" to "French", "he" to "Hebrew",
        "hi" to "Hindi", "hr" to "Croatian", "hu" to "Hungarian", "hy" to "Armenian",
        "id" to "Indonesian", "is" to "Icelandic", "it" to "Italian", "ja" to "Japanese",
        "ka" to "Georgian", "kk" to "Kazakh", "km" to "Khmer", "ko" to "Korean",
        "ku" to "Kurdish", "lt" to "Lithuanian", "lv" to "Latvian", "mk" to "Macedonian",
        "ml" to "Malayalam", "mn" to "Mongolian", "ms" to "Malay", "my" to "Burmese",
        "ne" to "Nepali", "nl" to "Dutch", "no" to "Norwegian", "pa" to "Punjabi",
        "pl" to "Polish", "ps" to "Pashto", "pt" to "Portuguese", "ro" to "Romanian",
        "ru" to "Russian", "si" to "Sinhala", "sk" to "Slovak", "sl" to "Slovenian",
        "sq" to "Albanian", "sr" to "Serbian", "sv" to "Swedish", "sw" to "Swahili",
        "ta" to "Tamil", "te" to "Telugu", "th" to "Thai", "tl" to "Tagalog",
        "tr" to "Turkish", "uk" to "Ukrainian", "ur" to "Urdu", "uz" to "Uzbek",
        "vi" to "Vietnamese", "zh" to "Chinese", "zh-cn" to "Chinese (Simplified)",
        "zh-tw" to "Chinese (Traditional)", "pt-br" to "Portuguese (Brazil)",
        "pt-pt" to "Portuguese"
    )

    /** Legacy or OS-specific tags mapped onto the app's canonical codes. */
    private val aliases = mapOf(
        "in" to "id", "iw" to "he", "ji" to "yi", "jw" to "jv", "mo" to "ro",
        "pt-br" to "pt-br", "pt_br" to "pt-br", "pb" to "pt-br", "br-pt" to "pt-br",
        "zh-hans" to "zh-cn", "zh-hant" to "zh-tw", "zht" to "zh-tw", "zhe" to "zh-cn",
        "zh-cn" to "zh-cn", "zh-tw" to "zh-tw"
    )

    /** SubDL's few non ISO codes (from subdl.com/api-files/language_list.json). */
    private val subdlExceptions = mapOf(
        "en-bg" to "BG_EN", "en-de" to "EN_DE", "en-hu" to "HU_EN",
        "en-nl" to "NL_EN", "pt-br" to "BR_PT", "zh-tw" to "ZH_BG"
    )

    /** Normalises any code or tag the providers may return to a 2-letter code. */
    fun normalize(code: String?): String? {
        val raw = code?.trim()?.lowercase()?.replace('_', '-') ?: return null
        if (raw.isBlank()) return null
        aliases[raw]?.let { return it }
        if (raw.length >= 2) {
            val base = raw.substring(0, 2)
            if (names.containsKey(base)) return base
        }
        return raw
    }

    /** English name for a code, as SubSource reports and expects. */
    fun englishName(code: String?): String? {
        val normalized = normalize(code) ?: return null
        names[normalized]?.let { return it }
        return names[normalized.substringBefore('-')]
    }

    /** App code for an English language name, as SubSource returns. */
    fun codeFromName(name: String?): String? {
        val target = name?.trim()?.lowercase() ?: return null
        if (target.isBlank()) return null
        names.entries.firstOrNull { it.value.lowercase() == target }?.let { return it.key }
        // "English" vs "English (US)" and similar suffixes.
        return names.entries
            .firstOrNull { target.startsWith(it.value.lowercase()) }
            ?.key
    }

    /** SubDL query code: upper-case ISO 639-1, with its documented exceptions. */
    fun subdlCode(code: String?): String? {
        val normalized = normalize(code) ?: return null
        subdlExceptions[normalized]?.let { return it }
        return normalized.substringBefore('-').uppercase()
    }

    /** App code for a SubDL language code (its `lang` field). */
    fun fromSubdl(code: String?): String? {
        val raw = code?.trim()?.uppercase() ?: return null
        if (raw.isBlank()) return null
        subdlExceptions.entries.firstOrNull { it.value == raw }?.let { return it.key }
        return normalize(raw)
    }
}
