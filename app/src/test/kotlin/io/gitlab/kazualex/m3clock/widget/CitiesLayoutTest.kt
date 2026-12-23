// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CitiesLayoutTest {
    private val names = listOf(
        "Montreal", "Dakar", "Tokyo", "Nouméa", "Paris", "New York",
        "London", "Sydney", "São Paulo", "Mumbai", "Dubai", "Los Angeles"
    )

    /** In places of the home screen, with [count] cities. */
    private fun layout(columns: Int, rows: Int, count: Int) =
        CitiesLayout.of(columns * 97f - 16, rows * 97f - 16, names.take(count))

    @Test
    fun aSingleCity_fillsTheWidget() {
        assertEquals(22, layout(1, 1, 1).timeSize)
        assertEquals(41, layout(2, 1, 1).timeSize)
        assertEquals(50, layout(2, 2, 1).timeSize)
    }

    @Test
    fun citiesSpreadOverRowsAndColumns() {
        fun grid(columns: Int, rows: Int, count: Int) =
            layout(columns, rows, count).run { "${this.columns} x ${this.rows}" }
        assertEquals("1 x 2", grid(1, 1, 2))
        assertEquals("1 x 4", grid(2, 2, 4))
        assertEquals("2 x 2", grid(4, 1, 4))
        assertEquals("2 x 2", grid(4, 2, 4))
        assertEquals("3 x 4", grid(4, 3, 10))
    }

    @Test
    fun timesGoBesideTheNames_whenThereIsNoHeight() {
        assertTrue(layout(2, 1, 2).isRow)
        assertFalse(layout(4, 2, 4).isRow)
    }

    @Test
    fun oneCityLess_leavesRoomForTheNumberOfMissingOnes() {
        assertEquals(1, layout(1, 1, 4).shown)
        assertEquals(10, layout(4, 2, 10).shown)
    }

    @Test
    fun evenTheSmallestWidget_showsACity() {
        assertEquals(1, CitiesLayout.of(30f, 30f, names).shown)
    }

    @Test
    fun shortNames() {
        assertEquals("PAR", CitiesLayout.shortName("Paris"))
        assertEquals("SP", CitiesLayout.shortName("São Paulo"))
        assertEquals("HCM", CitiesLayout.shortName("Ho Chi Minh City"))
    }
}
