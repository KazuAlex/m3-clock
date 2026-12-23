// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** A city the world clock can show. It only has a name in the app's languages, English and French. */
class City(
    private val name: String,
    private val frenchName: String,
    val country: String,
    val region: Region,
    zone: String
) {
    /** Saved on the phone, so it must stay the same from one version to the next. */
    val id = "$name $country"

    val zone: ZoneId by lazy { ZoneId.of(zone) }

    /** The name and country in every language, ready to be searched. */
    internal val searchedNames by lazy { listOf(name, frenchName).map(::searchable).distinct() }
    internal val searchedCountries by lazy {
        listOf(Locale.ENGLISH, Locale.FRENCH).map { searchable(countryIn(it)) }.distinct()
    }

    fun nameIn(locale: Locale) = if (locale.isFrench) frenchName else name

    fun countryIn(locale: Locale): String = Locale.Builder().setRegion(country).build()
        .getDisplayCountry(if (locale.isFrench) Locale.FRENCH else Locale.ENGLISH)

    fun timeAt(millis: Long): ZonedDateTime = Instant.ofEpochMilli(millis).atZone(zone)

    override fun toString() = id

    private val Locale.isFrench get() = language == Locale.FRENCH.language
}

enum class Region { Africa, Americas, Asia, Europe, Oceania }
