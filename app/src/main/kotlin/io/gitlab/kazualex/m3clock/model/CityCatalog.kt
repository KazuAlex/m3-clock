// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * The cities to choose from, largest first. They are read from lines like "London;GB;Europe;Europe/London;Londres".
 * The first line has the names of the columns, which are language codes for the names of the cities.
 */
class CityCatalog(lines: Sequence<String>) {
    // An old phone may not know the latest time zones.
    private val knownZones = ZoneId.getAvailableZoneIds()

    val cities: List<City>

    init {
        val rows = lines.filterNot { it.startsWith("#") || it.isBlank() }.map { it.split(";") }.iterator()
        val columns = rows.next()
        cities = rows.asSequence()
            .map { row -> columns.zip(row).filter { (_, value) -> value.isNotEmpty() }.toMap() }
            .filter { it["zone"] in knownZones }
            .map { row ->
                City(
                    names = row - OTHER_COLUMNS,
                    country = row.getValue("country"),
                    region = Region.valueOf(row.getValue("region")),
                    zone = row.getValue("zone")
                )
            }
            .toList()
    }

    private val byId = cities.associateBy { it.id }

    /** In the order of [ids]. */
    fun withIds(ids: List<String>) = ids.mapNotNull(byId::get)

    /**
     * Cities whose name, country or time difference matches [query], best matches first.
     * The names are searched in English and in the language of the phone, [locale]. Without any result, they are
     * searched in all the languages of the app. All at once, "san" would find Sankt Petersburg in English.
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

            else ->
                candidates.matching(text, setOf(City.ENGLISH, locale.nameLanguage))
                    .ifEmpty { candidates.matching(text, LANGUAGES.keys) }
        }
    }

    /** Keeps the largest cities first among equal matches. */
    private fun List<City>.matching(text: String, languages: Set<String>) =
        mapNotNull { city -> city.match(text, languages)?.let { it to city } }
            .sortedBy { (match, _) -> match }
            .map { (_, city) -> city }
}

private val OTHER_COLUMNS = setOf("country", "region", "zone")

private enum class Match { WholeName, NameStart, NameWord, CountryWord }

private fun City.match(text: String, languages: Set<String>): Match? {
    val searched = languages.map(::searchedIn)
    val joined = text.replace(" ", "")
    fun String.hasWord() = " $this".contains(" $text")
    return when {
        searched.any { it.city == text } -> Match.WholeName

        // "xian" also finds Xi'an.
        searched.any { it.city.startsWith(text) || it.city.replace(" ", "").startsWith(joined) } -> Match.NameStart

        searched.any { it.city.hasWord() } -> Match.NameWord

        searched.any { it.country.hasWord() } -> Match.CountryWord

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

// Those of the Latin, Cyrillic, Arabic and Hindi letters. In Hindi, the other marks are vowels.
private val ACCENTS = Regex("[\\u0300-\\u036f\\u064b-\\u0655\\u093c]+")
private val SEPARATORS = Regex("[^\\p{L}\\p{M}\\p{N}]+")

/** Lowercase words without accents: "São Paulo" becomes "sao paulo". */
fun searchable(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(ACCENTS, "")
    .lowercase(Locale.ROOT)
    // Letters that are not made of another letter and an accent.
    .replace('ł', 'l').replace('ø', 'o').replace('ı', 'i')
    .replace(SEPARATORS, " ")
    .trim()
    .let { Normalizer.normalize(it, Normalizer.Form.NFC) }
