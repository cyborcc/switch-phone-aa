package com.muvatec.switchphone

import java.util.Locale

/**
 * Tiny in-code translation helper: Spanish (original), English and German.
 * Anything that is not German or Spanish falls back to English.
 */
fun tr(es: String, en: String, de: String): String = when (Locale.getDefault().language) {
    "de" -> de
    "es" -> es
    else -> en
}
