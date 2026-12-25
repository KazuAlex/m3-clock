// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogTest {
    private val text = """
        # Changelog

        ## Unreleased

        ### Added

        - Later

        ## 0.10.0 - 2027-01-02

        ### Added

        - Two
        - Three

        ### Fixed

        - Four

        ## 0.2.0 - 2026-12-30

        ### Changed

        - One
    """.trimIndent()
    private val changelog = parseChangelog(text)

    private fun broughtTo(current: String, seen: String?, isUpdate: Boolean = true) =
        changelog.broughtByUpdate(seen, current, isUpdate).map { it.version }

    @Test
    fun parsing_readsVersionsDatesAndKinds() {
        assertEquals(listOf(null, "0.10.0", "0.2.0"), changelog.map { it.version })
        val expected = listOf(
            Change(ChangeKind.Added, "Two"),
            Change(ChangeKind.Added, "Three"),
            Change(ChangeKind.Fixed, "Four")
        )
        assertEquals(Release("0.10.0", LocalDate.of(2027, 1, 2), expected), changelog[1])
    }

    @Test
    fun nothingUnreleased_isLeftOut() = assertEquals(
        listOf("0.2.0"),
        parseChangelog(
            text.replace("- Later", "").substringBefore("## 0.10.0") +
                "## 0.2.0 - 2026-12-30\n\n### Fixed\n\n- One"
        ).map { it.version }
    )

    @Test
    fun versions_areComparedAsNumbers() {
        assertTrue(compareVersions("0.9.0", "0.10.0") < 0)
        assertTrue(compareVersions("1.0.0", "0.10.3") > 0)
        assertEquals(0, compareVersions("1.2.3", "1.2.3"))
    }

    @Test
    fun update_bringsTheVersionsSinceTheLastOneSeen() {
        assertEquals(listOf("0.10.0", "0.2.0"), broughtTo("0.10.0", seen = "0.1.5"))
        assertEquals(listOf("0.10.0"), broughtTo("0.10.0", seen = "0.2.0"))
        assertEquals(emptyList<String>(), broughtTo("0.10.0", seen = "0.10.0"))
        assertEquals("not those after this one", listOf("0.2.0"), broughtTo("0.2.1", seen = "0.1.5"))
        assertEquals("an older version", emptyList<String>(), broughtTo("0.2.0", seen = "0.10.0"))
    }

    @Test
    fun installation_bringsNothing() {
        assertEquals(emptyList<String>(), broughtTo("0.10.0", seen = null, isUpdate = false))
        assertEquals("the first version did not say", listOf("0.10.0", "0.2.0"), broughtTo("0.10.0", seen = null))
    }

    @Test
    fun changelogInTheApp_isTheOneOfTheProject() =
        assertEquals(File("../CHANGELOG.md").readText(), File("src/main/res/raw/changelog.md").readText())

    @Test
    fun everyLanguage_hasTheSameChanges() {
        val folders = File("src/main/res").list()!!.filter { it.startsWith("values") }
            .filter { File("src/main/res/$it/strings.xml").exists() }
            .map { it.replace("values", "raw") }
        assertEquals(LANGUAGES.size, folders.size)
        val english = parseChangelog(File("../CHANGELOG.md").readText())
        fun List<Release>.outline() = map { release ->
            Triple(release.version, release.date, release.changes.map { it.kind })
        }
        folders.forEach {
            val translated = parseChangelog(File("src/main/res/$it/changelog.md").readText())
            assertEquals(it, english.outline(), translated.outline())
        }
    }

    @Test
    fun releases_goFromTheNewestToTheFirst() {
        val versions = parseChangelog(File("../CHANGELOG.md").readText()).mapNotNull { it.version }
        assertEquals(versions.sortedWith { a, b -> compareVersions(b, a) }, versions)
        assertEquals("0.1.0", versions.last())
    }
}
