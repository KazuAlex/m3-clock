// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import java.time.LocalDate

/** The titles are those of the file, the same in all the languages. */
enum class ChangeKind(val title: String) { Added("Added"), Changed("Changed"), Fixed("Fixed") }

data class Change(val kind: ChangeKind, val text: String)

/** The changes that are not released yet have no [version] and no [date]. */
data class Release(val version: String?, val date: LocalDate?, val changes: List<Change>)

/** The only version that did not remember which one was seen. */
private const val FIRST_VERSION = "0.1.0"
private const val UNRELEASED = "Unreleased"

/** Reads a changelog.md, the newest release first. The unreleased changes are left out when there are none. */
fun parseChangelog(text: String): List<Release> {
    val releases = mutableListOf<Release>()
    var kind = ChangeKind.Added
    text.lines().forEach { line ->
        when {
            line.startsWith("## ") -> {
                val title = line.removePrefix("## ")
                val (version, date) = if (title == UNRELEASED) listOf(null, null) else title.split(" - ")
                releases += Release(version, date?.let(LocalDate::parse), emptyList())
            }

            line.startsWith("### ") -> kind = ChangeKind.entries.first { it.title == line.removePrefix("### ") }

            line.startsWith("- ") -> {
                val release = releases.removeAt(releases.lastIndex)
                releases += release.copy(changes = release.changes + Change(kind, line.removePrefix("- ")))
            }
        }
    }
    return releases.filter { it.changes.isNotEmpty() }
}

/** Negative when [a] is older than [b]. */
fun compareVersions(a: String, b: String): Int {
    val numbers = a.split(".").map(String::toInt) zip b.split(".").map(String::toInt)
    return numbers.map { (left, right) -> left.compareTo(right) }.firstOrNull { it != 0 } ?: 0
}

/**
 * The releases that an update to the version [current] brought. [seen] is the last version whose changes were shown:
 * there is none after an installation, nor after an update from the first version, which [isUpdate] tells apart.
 */
fun List<Release>.broughtByUpdate(seen: String?, current: String, isUpdate: Boolean): List<Release> {
    val before = seen ?: if (isUpdate) FIRST_VERSION else return emptyList()
    return filter {
        it.version != null && compareVersions(it.version, before) > 0 && compareVersions(it.version, current) <= 0
    }
}
