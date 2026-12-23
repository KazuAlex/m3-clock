// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The cities to choose from, read from lines like "London;Londres;GB;Europe;Europe/London". Largest cities first. */
class CityCatalog(lines: Sequence<String>) {
    // An old phone may not know the latest time zones.
    private val knownZones = ZoneId.getAvailableZoneIds()

    val cities = lines
        .filterNot { it.startsWith("#") || it.isBlank() }
        .map { it.split(";") }
        .filter { (_, _, _, _, zone) -> zone in knownZones }
        .map { (name, french, country, region, zone) ->
            City(name, french.ifEmpty { name }, country, Region.valueOf(region), zone)
        }
        .toList()

    private val byId = cities.associateBy { it.id }

    /** In the order of [ids]. */
    fun withIds(ids: List<String>) = ids.mapNotNull(byId::get)

    /**
     * Cities whose name, country or time difference matches [query], best matches first.
     * All of them in alphabetical order when it is blank.
     */
    fun find(query: String, region: Region?, locale: Locale, now: Long): List<City> {
        val candidates = if (region == null) cities else cities.filter { it.region == region }
        val text = searchable(query)
        val offset = parseOffset(query)
        return when {
            offset != null -> candidates.filter { it.timeAt(now).offset.totalSeconds == offset * 60 }

            query.isBlank() ->
                candidates.map { searchable(it.nameIn(locale)) to it }
                    .sortedBy { (name, _) -> name }
                    .map { (_, city) -> city }

            text.isEmpty() -> emptyList()

            // Keeps the largest cities first among equal matches.
            else -> candidates.mapNotNull { city -> city.match(text)?.let { it to city } }
                .sortedBy { (match, _) -> match }
                .map { (_, city) -> city }
        }
    }
}

private enum class Match { WholeName, NameStart, NameWord, CountryWord }

private fun City.match(text: String): Match? {
    val joined = text.replace(" ", "")
    fun String.hasWord() = " $this".contains(" $text")
    return when {
        text in searchedNames -> Match.WholeName

        // "xian" also finds Xi'an.
        searchedNames.any { it.startsWith(text) || it.replace(" ", "").startsWith(joined) } -> Match.NameStart

        searchedNames.any { it.hasWord() } -> Match.NameWord

        searchedCountries.any { it.hasWord() } -> Match.CountryWord

        else -> null
    }
}

private val OFFSET = Regex("""(?:utc|gmt)?\s*([+\-−])\s*(\d{1,2})(?::?(\d\d))?""", RegexOption.IGNORE_CASE)

/** Minutes ahead of UTC, from a text like "UTC+3", "+5:30" or "GMT -4". Null for any other text. */
fun parseOffset(text: String): Int? {
    val (sign, hours, minutes) = OFFSET.matchEntire(text.trim())?.destructured ?: return null
    val total = hours.toInt() * 60 + (minutes.toIntOrNull() ?: 0)
    return if (sign == "+") total else -total
}

private val ACCENTS = Regex("\\p{Mn}+")
private val SEPARATORS = Regex("[^a-z0-9]+")

/** Lowercase words without accents: "São Paulo" becomes "sao paulo". */
fun searchable(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(ACCENTS, "")
    .lowercase(Locale.ROOT)
    // Letters that are not made of another letter and an accent.
    .replace('ł', 'l').replace('ø', 'o').replace('ı', 'i')
    .replace(SEPARATORS, " ")
    .trim()
