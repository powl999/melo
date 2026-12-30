/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.model.SortOption
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollViewTest {
    /** A list of [total] rows, ten to a screen, scrolled past [gone] rows. */
    private fun rows(total: Int, gone: Float): ScrollView {
        val first = gone.toInt()
        val offset = ((gone - first) * 100).toInt()
        val end = gone + 10
        val last = kotlin.math.ceil(end).toInt() - 1
        return scrollView(total, first, offset, 100, last, ((end - last) * 100).toInt(), 100)
    }

    @Test fun onlyLongListsHaveABar() {
        assertFalse(rows(29, 0f).isLong)
        assertFalse(rows(30, 0f).isLong)
        assertTrue(rows(31, 0f).isLong)
    }

    @Test fun aListOfFewTallRowsHasNone() = assertFalse(scrollView(12, 0, 0, 600, 1, 300, 600).isLong)

    @Test fun rowsOfCoversCountWhatTheyHold() =
        assertTrue(scrollView(20, 0, 0, 400, 2, 200, 400, perRow = 2).isLong)

    @Test fun theBarRunsFromTopToEnd() {
        assertEquals(0f, rows(100, 0f).fraction, 0f)
        assertEquals(0.5f, rows(100, 45f).fraction, 0.001f)
        assertEquals(1f, rows(100, 90f).fraction, 0.001f)
    }

    @Test fun draggingLandsWhereTheBarStands() {
        val view = rows(100, 0f)
        for (gone in listOf(0f, 12.5f, 45f, 80f)) {
            val target = view.at(gone / 90f)
            assertEquals(gone, target.index + target.within, 0.01f)
        }
        assertEquals(99, view.at(1f).index)
    }

    @Test fun aGridLandsOnTheStartOfALine() {
        val grid = scrollView(200, 0, 0, 300, 7, 300, 300, across = 2)
        assertEquals(0, grid.at(0.37f).index % 2)
        assertEquals(1f, scrollView(200, 192, 0, 300, 199, 300, 300, across = 2).fraction, 0.001f)
    }

    @Test fun theRowAtAPlace() {
        assertEquals(0, rowAt(0f, 76))
        assertEquals(75, rowAt(1f, 76))
        assertEquals(0, rowAt(0.4f, 0))
    }

    @Test fun lettersIgnoreAccentsAndSigns() {
        assertEquals("E", indexLetter("Étude"))
        assertEquals("S", indexLetter("(sic)"))
        assertEquals("#", indexLetter("99 Problems"))
        assertEquals("#", indexLetter("…"))
        assertEquals("क", indexLetter("कल हो ना हो"))
        assertEquals("東", indexLetter("東京"))
    }

    @Test fun eachSortSaysWhatItSortsBy() {
        val month = monthLabels(Locale.US, ZoneOffset.UTC)
        val song = Music("id", "Paper Harbour", "Nola", MusicKind.Track, album = "Tides")
        assertEquals("P", sortLabel(song, SortOption.SongTitleAZ, emptyMap(), month))
        assertEquals("N", sortLabel(song, SortOption.SongArtist, emptyMap(), month))
        assertEquals("T", sortLabel(song, SortOption.SongAlbum, emptyMap(), month))
        assertEquals("Mar 2026", sortLabel(song, SortOption.SongDateAdded, mapOf("id" to 1_773_000_000_000), month))
        assertNull(sortLabel(song, SortOption.SongDateAdded, emptyMap(), month))
        assertNull(sortLabel(song, SortOption.SongDefaultOrder, emptyMap(), month))
    }
}
