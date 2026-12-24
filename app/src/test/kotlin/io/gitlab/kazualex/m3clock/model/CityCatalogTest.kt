// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.M3ClockApplication
import io.gitlab.kazualex.m3clock.R
import java.lang.Character.UnicodeScript
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CityCatalogTest {
    private val catalog = ApplicationProvider.getApplicationContext<M3ClockApplication>().cityCatalog
    private val now = Instant.parse("2026-01-15T12:00:00Z").toEpochMilli()

    // Spaces, hyphens, and marks that several alphabets share.
    private val neutral = setOf(UnicodeScript.COMMON, UnicodeScript.INHERITED)

    private fun find(query: String, region: Region? = null, locale: Locale = Locale.ENGLISH) =
        catalog.find(query, region, locale, now)

    private fun names(query: String, locale: Locale = Locale.ENGLISH) =
        find(query, locale = locale).map { it.nameIn(locale) }

    @Test
    fun everyCity_hasItsOwnIdAndCountry() {
        assertTrue(catalog.cities.size > 1_400)
        assertEquals(catalog.cities.size, catalog.cities.distinctBy { it.id }.size)
        catalog.cities.forEach { assertTrue(it.id, it.countryIn(Locale.ENGLISH) != it.country) }
    }

    @Test
    fun defaultCities_exist() {
        val ids = AppState().cities
        assertEquals(ids, catalog.withIds(ids).map { it.id })
    }

    /** Some letters look alike, so that a Cyrillic one can hide in an Arabic name. */
    @Test
    fun names_doNotMixAlphabets() {
        val alphabets = mapOf(
            "ru" to setOf(UnicodeScript.CYRILLIC),
            "zh" to setOf(UnicodeScript.HAN),
            "ar" to setOf(UnicodeScript.ARABIC),
            "hi" to setOf(UnicodeScript.DEVANAGARI),
            // Washington D.C. keeps two Latin letters.
            "ja" to setOf(UnicodeScript.HAN, UnicodeScript.HIRAGANA, UnicodeScript.KATAKANA, UnicodeScript.LATIN)
        )
        val rows = ApplicationProvider.getApplicationContext<Context>().resources.openRawResource(R.raw.cities)
            .bufferedReader().readLines().filterNot { it.startsWith("#") }.map { it.split(";") }
        val columns = rows.first()
        rows.drop(1).forEach { row ->
            columns.zip(row).filter { (column, _) -> column !in setOf("country", "region", "zone") }
                .forEach { (language, name) ->
                    val used = name.codePoints().toArray().map(UnicodeScript::of).toSet() - neutral
                    val expected = alphabets[language] ?: setOf(UnicodeScript.LATIN)
                    assertTrue("$language $name", expected.containsAll(used))
                }
        }
    }

    /** Each of them once had the time of another place nearby. */
    @Test
    fun citiesNearABorder_haveTheirOwnTime() {
        val july = Instant.parse("2026-07-15T12:00:00Z").toEpochMilli()
        mapOf(
            "Jaigaon IN" to ("+05:30" to "+05:30"),
            "Dili TL" to ("+09:00" to "+09:00"),
            "Maliana TL" to ("+09:00" to "+09:00"),
            "Kara TG" to ("Z" to "Z"),
            "Rundu NA" to ("+02:00" to "+02:00"),
            "Pago Pago AS" to ("-11:00" to "-11:00"),
            "Tāfuna AS" to ("-11:00" to "-11:00"),
            "Saint-Pierre PM" to ("-03:00" to "-02:00"),
            "Miquelon PM" to ("-03:00" to "-02:00"),
            "Cockburn Town TC" to ("-05:00" to "-04:00"),
            "Oakland City US" to ("-06:00" to "-05:00"),
            // Abkhazia keeps the time of Moscow, not that of Tbilisi.
            "Sokhumi GE" to ("+03:00" to "+03:00")
        ).forEach { (id, offsets) ->
            val city = catalog.withIds(listOf(id)).single()
            assertEquals(id, offsets, city.timeAt(now).offset.id to city.timeAt(july).offset.id)
        }
    }

    @Test
    fun withoutSearch_citiesAreInAlphabeticalOrder() {
        val all = find("").map { it.nameIn(Locale.ENGLISH) }
        assertEquals(catalog.cities.size, all.size)
        assertTrue(all.indexOf("Århus") < all.indexOf("Berlin"))
        assertTrue(all.indexOf("Łódź") in all.indexOf("Lima")..all.indexOf("Madrid"))
    }

    @Test
    fun names_areFoundInEveryLanguageOfTheAppWithoutAccents() {
        assertEquals("London", names("londres").first())
        assertEquals("Munich", names("munchen").first())
        assertEquals("Londres", names("lond", Locale.FRENCH).first())
        assertEquals("São Paulo", names("sao p").first())
        assertEquals("Łódź", names("lodz").first())
        assertEquals("Xi'an", names("xian").first())
    }

    @Test
    fun names_areFoundInTheLanguageOfThePhone() {
        mapOf(
            "de" to "münchen",
            "es" to "munich",
            "pt-PT" to "munique",
            "pt-BR" to "munique",
            "it" to "monaco di b",
            "pl" to "monachium",
            "ru" to "мюнхен",
            "zh" to "慕尼黑",
            "ja" to "ミュンヘン",
            "ar" to "ميونخ",
            "hi" to "म्यूनिख"
        ).forEach { (language, name) ->
            assertEquals(language, "Munich DE", find(name, locale = Locale.forLanguageTag(language)).first().id)
        }
        assertTrue(find("schweiz", locale = Locale.GERMAN).any { it.id == "Zurich CH" })
        assertEquals(emptyList<City>(), find("мюнхен"))
        // Each Portuguese has its own names.
        assertEquals("Moscow RU", find("moscovo", locale = Locale.forLanguageTag("pt-PT")).first().id)
        assertEquals("Moscow RU", find("moscou", locale = Locale.forLanguageTag("pt-BR")).first().id)
    }

    @Test
    fun names_areShownInTheLanguagesOfTheApp() {
        val munich = catalog.withIds(listOf("Munich DE")).single()
        assertEquals("München", munich.nameIn(Locale.GERMANY))
        assertEquals("Deutschland", munich.countryIn(Locale.GERMANY))
        // The app is not translated into Japanese.
        assertEquals("Munich", munich.nameIn(Locale.JAPAN))
        assertEquals("Germany", munich.countryIn(Locale.JAPAN))
    }

    @Test
    fun bestMatches_comeFirst() {
        // The whole name, then the start of a name, then any word, and larger cities first.
        assertEquals("Santiago CL", find("san").first().id)
        assertEquals("Paris FR", find("paris").first().id)
        assertEquals("London GB", find("london").first().id)
        assertTrue(names("york").contains("New York"))
    }

    @Test
    fun countries_areFoundInEveryLanguageOfTheApp() {
        assertTrue(names("suisse").contains("Zurich"))
        assertTrue(names("switzerland").contains("Zurich"))
        assertTrue(find("suisse").all { it.country == "CH" })
    }

    @Test
    fun timeDifferences_areFound() {
        assertTrue(names("UTC+3").contains("Nairobi"))
        assertEquals(find("+3").map { it.id }, find("gmt +3:00").map { it.id })
        assertTrue(names("+5:30").contains("Mumbai"))
        assertTrue(names("-5").contains("New York"))
    }

    @Test
    fun region_narrowsTheSearch() {
        assertEquals(listOf("Sydney CA"), find("sydney", Region.Americas).map { it.id })
        assertTrue(find("", Region.Oceania).all { it.region == Region.Oceania })
    }

    @Test
    fun unknownCity_isNotFound() {
        assertEquals(emptyList<City>(), find("qwertyuiop"))
        assertEquals(emptyList<City>(), find("!?"))
    }

    @Test
    fun searchedText_losesItsAccentsInEveryScript() {
        assertEquals("sao paulo", searchable("São  Paulo"))
        assertEquals("lodz", searchable("Łódź"))
        assertEquals("орел", searchable("Орёл"))
        assertEquals("ガーナ", searchable("ガーナ"))
        assertEquals("ابوظبي", searchable("أبوظبي"))
        // The vowels stay.
        assertEquals("दिल्ली", searchable("दिल्ली"))
    }

    @Test
    fun offsets_areRead() {
        assertEquals(180, parseOffset("UTC+3"))
        assertEquals(-210, parseOffset(" −3:30 "))
        assertEquals(330, parseOffset("gmt +0530"))
        assertNull(parseOffset("3"))
        assertNull(parseOffset("paris"))
    }

    @Test
    fun zonesUnknownToThePhone_areLeftOut() {
        val catalog =
            CityCatalog(
                sequenceOf(
                    "# Comment",
                    "en;country;region;zone",
                    "Here;FR;Europe;Europe/Paris",
                    "There;FR;Europe;Europe/Nowhere"
                )
            )
        assertEquals(listOf("Here FR"), catalog.cities.map { it.id })
    }

    @Test
    fun removedCity_goesBackToItsPlace() {
        val state = AppState(cities = listOf("a", "b", "c"))
        assertEquals(state, state.removeCity("b").restoreCity("b", 1))
        assertEquals(listOf("b"), AppState(cities = emptyList()).restoreCity("b", 1).cities)
        assertEquals(state, state.addCity("c"))
        assertEquals(listOf("a", "b", "c", "d"), state.addCity("d").cities)
    }
}
