package com.bitstream.app.ui.components

import java.text.Normalizer

private val Diacritics = "\\p{Mn}+".toRegex()
private val NonWord = "[^\\p{L}\\p{N}]+".toRegex()

/**
 * Folds text for a forgiving local search: accents are stripped and runs of
 * punctuation collapse to a space, so "beyonce" matches "Beyoncé" and
 * "spider man" matches "Spider-Man". Both sides of a comparison go through this,
 * so the caller can keep using a plain `contains`.
 */
fun foldForSearch(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Diacritics, "")
        .replace(NonWord, " ")
        .trim()
        .lowercase()
