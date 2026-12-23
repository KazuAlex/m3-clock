// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.widget

import java.text.Normalizer
import java.util.Locale
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/** How the world clock widget arranges its cities in a given size. Everything is in dp. */
data class CitiesLayout(
    val paddingX: Int,
    val paddingY: Int,
    /** True when the time is on the right of the name, false when it is under it. */
    val isRow: Boolean,
    val columns: Int,
    val rows: Int,
    val gapX: Int,
    val gapY: Int,
    val nameSize: Int,
    val nameLine: Int,
    val timeSize: Int,
    val hasOffset: Boolean,
    val hasIcon: Boolean,
    /** "NYC" instead of the whole name. */
    val isShort: Boolean,
    /** How many cities are shown. The last place tells how many are missing, if any. */
    val shown: Int
) {
    companion object {
        // Far more than any screen can show.
        private const val MAX_PLACES = 100

        /** The most readable layout that shows as many of the [names] as possible. */
        fun of(width: Float, height: Float, names: List<String>): CitiesLayout {
            val planner = Planner(width.toDouble(), height.toDouble(), names)
            val best = (minOf(names.size, MAX_PLACES) downTo 1).firstNotNullOfOrNull(planner::plan)
            return best ?: CitiesLayout(
                planner.paddingX, planner.paddingY, isRow = false, columns = 1, rows = 1, gapX = 0, gapY = 0,
                nameSize = 11, nameLine = 13, timeSize = 15,
                hasOffset = false, hasIcon = false, isShort = true, shown = 1
            )
        }

        /** "NYC" for New York City, "PAR" for Paris. */
        fun shortName(name: String): String {
            val words = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .split(Regex("[\\s-]+"))
                .filter { word -> word.firstOrNull()?.let { it in 'A'..'Z' || it in 'a'..'z' } == true }
            val short = if (words.size > 1) words.joinToString("") { it.take(1) } else words.firstOrNull() ?: name
            return short.take(3).uppercase(Locale.ROOT)
        }
    }
}

private class Planner(width: Double, height: Double, private val names: List<String>) {
    val paddingX = if (width < 100) {
        11
    } else if (width < 200) {
        14
    } else {
        20
    }
    val paddingY = if (height < 100) {
        8
    } else if (height < 200) {
        14
    } else {
        18
    }
    private val innerWidth = width - 2 * paddingX
    private val innerHeight = height - 2 * paddingY

    private class Scored(val score: Int, val layout: CitiesLayout)

    /** The best way to have this many [places], or null if they do not fit. */
    fun plan(places: Int): CitiesLayout? {
        // The last place is for the number of missing cities.
        val shown = if (places < names.size) places - 1 else places
        val longest = names.take(shown).maxOfOrNull { it.length } ?: 0
        return (1..places)
            .flatMap { columns ->
                val rows = (places + columns - 1) / columns
                listOfNotNull(stack(columns, rows, longest, shown), row(columns, rows, longest, shown)).map {
                    // Rather no empty places.
                    Scored(it.score - 2 * (columns * rows - places), it.layout)
                }
            }
            .maxByOrNull { it.score }
            ?.layout
    }

    /** The name above the time. */
    private fun stack(columns: Int, rows: Int, longest: Int, shown: Int): Scored? {
        val gapX = if (innerWidth < 100) 4 else 10
        val gapY = if (innerHeight < 90) {
            0
        } else if (innerHeight < 160) {
            4
        } else {
            10
        }
        val width = (innerWidth - (columns - 1) * gapX) / columns
        val height = (innerHeight - (rows - 1) * gapY) / rows
        val (nameSize, nameLine) = when {
            height >= 110 && width >= 160 -> 16 to 24
            height >= 60 && width >= 100 -> 14 to 20
            height >= 46 -> 12 to 16
            else -> 11 to 13
        }
        val hasOffset = height >= 78 && width >= 72
        val timeWidth = width / if (width < 60) 2.65 else 2.95
        val timeHeight = (height - nameLine * if (hasOffset) 2 else 1) / TIME_LINE
        val timeSize = floor(minOf(timeWidth, timeHeight, 96.0)).toInt()
        if (timeSize < MIN_TIME) return null
        val hasIcon = width >= 96 && nameSize >= 12
        val isShort = width < 90 && longest.textWidth(nameSize) > width - iconWidth(hasIcon, nameSize)
        return Scored(
            score = min(timeSize, 44) - (if (isShort) 14 else 0) + (if (hasOffset) 3 else 0) + if (hasIcon) 1 else 0,
            layout = CitiesLayout(
                paddingX, paddingY, isRow = false, columns, rows, gapX, gapY,
                nameSize, nameLine, timeSize, hasOffset, hasIcon, isShort, shown
            )
        )
    }

    /** The name on the left, the time on the right. */
    private fun row(columns: Int, rows: Int, longest: Int, shown: Int): Scored? {
        val gapX = 24
        val gapY = if (innerHeight / rows < 30) 2 else 6
        val width = (innerWidth - (columns - 1) * gapX) / columns
        val height = (innerHeight - (rows - 1) * gapY) / rows
        val hasOffset = height >= 44 && width >= 150
        val nameSize = floor(min(16.0, height * if (hasOffset) 0.34 else 0.66)).toInt()
        val timeSize = floor(if (hasOffset) min(height * 0.72, 40.0) else min(height * 0.8, 24.0)).toInt()
        val nameWidth = width - timeSize * 2.6 - 10
        if (timeSize < MIN_TIME || nameSize < 11 || nameWidth < 34) return null
        val hasIcon = width >= 200 && height >= 24
        val isLong = longest.textWidth(nameSize) > nameWidth - iconWidth(hasIcon, nameSize)
        val isShort = isLong && nameWidth < 60
        val penalty = if (isShort) {
            14
        } else if (isLong) {
            4
        } else {
            0
        }
        return Scored(
            score = timeSize + 4 - penalty + (if (hasOffset) 3 else 0) + if (hasIcon) 1 else 0,
            layout = CitiesLayout(
                paddingX, paddingY, isRow = true, columns, rows, gapX, gapY,
                nameSize, (nameSize * 1.3).roundToInt(), timeSize, hasOffset, hasIcon, isShort, shown
            )
        )
    }

    /** Roughly, for this many letters. */
    private fun Int.textWidth(size: Int) = this * size * 0.56

    private fun iconWidth(hasIcon: Boolean, nameSize: Int) = if (hasIcon) nameSize + 10 else 0

    private companion object {
        const val MIN_TIME = 15
    }
}

/** The height of a line of time, for a text size of 1. */
internal const val TIME_LINE = 1.08
