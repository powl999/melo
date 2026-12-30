/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import `in`.melo.presentation.components.DIAL_SLOT_BLANK
import `in`.melo.presentation.components.DIAL_SLOT_HISTORY
import `in`.melo.presentation.components.DIAL_SLOT_LUCKY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is in each place of the Speed Dial, and the colours of the words. */
class BrutalHomeTest {
    private val counts = listOf(0, 1, 2, 3, 7, 8, 9, 10, 11, 19, 25, 28, 34, 36, 38, 40, 41)
    private val switches = listOf(false, true)

    /** Every dial there can be: entries, the dice, History, rows, columns, how many are pinned. */
    private fun everyDial(check: (count: Int, lucky: Boolean, history: Boolean, rows: Int, columns: Int, pins: Int) -> Unit) {
        for (count in counts) for (lucky in switches) for (history in switches) for (rows in 3..4) for (columns in 2..3) {
            for (pins in setOf(0, count / 2, count)) check(count, lucky, history, rows, columns, pins)
        }
    }

    @Test fun pagesHoldALeadAndWholeRows() {
        assertEquals(10, brutalDialPageSize(rows = 4, columns = 3))
        assertEquals(7, brutalDialPageSize(rows = 3, columns = 3))
        assertEquals(7, brutalDialPageSize(rows = 4, columns = 2))
        assertEquals(5, brutalDialPageSize(rows = 3, columns = 2))
        assertEquals(3, brutalDialColumns(1f))
        assertEquals(2, brutalDialColumns(1.3f))
    }

    @Test fun entriesKeepTheirOrderAndPinsAreNeverLeftOff() = everyDial { count, lucky, history, rows, columns, pins ->
        val slots = brutalDialSlots(count, lucky, history, rows, columns) { it < pins }
        val shown = slots.filter { it >= 0 }
        val case = "$count entries, $pins pinned, dice $lucky, History $history, $rows by $columns"
        assertEquals(case, shown.indices.toList(), shown)
        assertTrue(case, shown.size >= pins)
        assertEquals(case, if (lucky) 1 else 0, slots.count { it == DIAL_SLOT_LUCKY })
        assertEquals(case, if (history) 1 else 0, slots.count { it == DIAL_SLOT_HISTORY })
    }

    @Test fun nothingShownTodayIsMissing() = everyDial { count, lucky, history, rows, columns, _ ->
        // Three pages of three across, less the places the dice and History take.
        val today = minOf(count, rows * 9 - (if (lucky) 1 else 0) - (if (history) 1 else 0))
        val shown = brutalDialSlots(count, lucky, history, rows, columns).count { it >= 0 }
        assertTrue("$count entries, $rows by $columns: $shown of $today", shown >= today)
    }

    @Test fun noPageHasAHole() = everyDial { count, lucky, history, rows, columns, pins ->
        val size = brutalDialPageSize(rows, columns)
        val slots = brutalDialSlots(count, lucky, history, rows, columns) { it < pins }.toList()
        val pages = slots.chunked(size)
        val case = "$count entries, $pins pinned, dice $lucky, History $history, $rows by $columns"
        pages.forEachIndexed { index, places ->
            val page = brutalDialPage(places, columns)
            assertTrue(case, page.rows.all { row -> row.isNotEmpty() && row.size <= columns && DIAL_SLOT_BLANK !in row })
            assertTrue(case, page.rows.dropLast(1).all { it.size == columns })
            assertEquals(case, places.filter { it != DIAL_SLOT_BLANK }, listOfNotNull(page.lead) + page.rows.flatten())
            // Only the last page may be short, or the one before it by the entry it gave away.
            if (index < pages.lastIndex) assertTrue(case, places.count { it == DIAL_SLOT_BLANK } <= if (index == pages.lastIndex - 1) 1 else 0)
        }
        // History never has a page to itself while there is an entry to go with it.
        if (count > 0 && pages.size > 1) assertTrue(case, pages.last().any { it >= 0 })
    }

    @Test fun wordsThatTouchHaveDifferentColours() {
        for (row in 0 until 12) for (column in 0 until 5) {
            val colour = wordColour(row, column)
            assertNotEquals("$row, $column and its right", colour, wordColour(row, column + 1))
            assertNotEquals("$row, $column and below", colour, wordColour(row + 1, column))
        }
    }
}
