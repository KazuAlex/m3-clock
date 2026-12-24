// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.util.Locale

/** The languages the app is translated into, by code. The first one is for the phones in any other language. */
val LANGUAGES = mapOf(
    "en" to "English",
    "de" to "Deutsch",
    "es" to "Español",
    "fr" to "Français",
    "it" to "Italiano",
    "pt-BR" to "Português (Brasil)",
    "pt-PT" to "Português (Portugal)"
)

/** The code of the language the app shows its texts in, on a phone set to this one. */
val Locale.appLanguage get() = nameLanguage.takeIf { it in LANGUAGES } ?: LANGUAGES.keys.first()

/** Same code as in [LANGUAGES], also for the other languages. Portuguese is the only one with two versions. */
internal val Locale.nameLanguage: String
    get() = when {
        language != "pt" -> language
        country.isEmpty() || country == "BR" -> "pt-BR"
        else -> "pt-PT"
    }
