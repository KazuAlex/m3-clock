// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock

import io.gitlab.kazualex.m3clock.model.parseChangelog
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What the release jobs do to the changelog. */
class ReleaseChangelogTest {
    @get:Rule
    val project = TemporaryFolder()

    private val names =
        listOf("CHANGELOG.md", "app/src/main/res/raw/changelog.md", "app/src/main/res/raw-fr/changelog.md")
    private val released = "## 0.1.0 - 2026-12-23\n\n### Added\n\n- First\n"

    private fun file(name: String) = File(project.root, name).apply { parentFile!!.mkdirs() }

    @Before
    fun copyScript() {
        File("../scripts/release-changelog.sh").copyTo(file("scripts/release-changelog.sh"))
    }

    private fun release(version: String) {
        val script = file("scripts/release-changelog.sh").path
        val process = ProcessBuilder("bash", script, version).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(output, 0, process.waitFor())
    }

    @Test
    fun release_takesTheUnreleasedChangesInEveryLanguage() {
        names.forEach { file(it).writeText("# Changelog\n\n## Unreleased\n\n### Fixed\n\n- Second\n\n$released") }
        release("0.2.0")

        val today = LocalDate.now(ZoneOffset.UTC)
        names.forEach {
            val expected = "# Changelog\n\n## Unreleased\n\n## 0.2.0 - $today\n\n### Fixed\n\n- Second\n\n$released"
            assertEquals(it, expected, file(it).readText())
        }

        // Started again after a failure, then a release without any change to tell.
        val before = file(names[0]).readText()
        release("0.2.0")
        release("0.2.1")
        assertEquals(before, file(names[0]).readText())
        assertEquals(listOf("0.2.0", "0.1.0"), parseChangelog(before).map { it.version })
    }

    @Test
    fun versionAlreadyReleased_isNotReleasedTwice() {
        val text = "# Changelog\n\n## Unreleased\n\n### Fixed\n\n- Second\n\n$released"
        names.forEach { file(it).writeText(text) }
        release("0.1.0")
        names.forEach { assertEquals(text, file(it).readText()) }
    }
}
