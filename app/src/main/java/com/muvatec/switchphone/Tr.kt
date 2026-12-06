package com.muvatec.switchphone

import java.util.Locale

/**
 * Tiny in-code translation helper: Spanish (original), English and German.
 * Anything that is not German or Spanish falls back to English.
 */
/** "de", "en", "es" or empty = follow the system language. Set from the settings. */
@Volatile var langOverride: String = ""

fun tr(es: String, en: String, de: String): String = when (langOverride.ifBlank { Locale.getDefault().language }) {
    "de" -> de
    "es" -> es
    else -> en
}
