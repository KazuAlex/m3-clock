// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** A city the world clock can show. Its [names] are by language, without those that are the same as in English. */
class City(private val names: Map<String, String>, val country: String, val region: Region, zone: String) {
    private val name = names.getValue(ENGLISH)

    /** Saved on the phone, so it must stay the same from one version to the next. */
    val id = "$name $country"

    val zone: ZoneId by lazy { ZoneId.of(zone) }

    private val searched = ConcurrentHashMap<String, SearchedNames>()

    /** The name in the language the app shows on a phone set to this [locale]. */
    fun nameIn(locale: Locale) = nameIn(locale.appLanguage)

    fun countryIn(locale: Locale) = countryIn(locale.appLanguage)

    /** The name and country in this language, even if the app is not translated into it. */
    internal fun searchedIn(language: String) = searched.getOrPut(language) {
        SearchedNames(searchable(nameIn(language)), searchable(countryIn(language)))
    }

    private fun nameIn(language: String) = names[language] ?: name

    private fun countryIn(language: String): String =
        Locale.Builder().setRegion(country).build().getDisplayCountry(Locale.forLanguageTag(language))

    fun timeAt(millis: Long): ZonedDateTime = Instant.ofEpochMilli(millis).atZone(zone)

    override fun toString() = id

    companion object {
        /** Every city has a name in this language. */
        const val ENGLISH = "en"
    }
}

/** Ready to be compared with a search. */
internal class SearchedNames(val city: String, val country: String)

enum class Region { Africa, Americas, Asia, Europe, Oceania }
