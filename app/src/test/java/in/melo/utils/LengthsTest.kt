/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class LengthsTest {
    @Test fun aTracksLengthReadsAsMinutesAndSeconds() {
        assertEquals("3:42", trackLength(222_000))
        assertEquals("0:07", trackLength(7_900))
        assertEquals("1:02:07", trackLength(3_727_000))
        assertEquals("", trackLength(0))
    }

    @Test fun aListsLengthNeedsEveryTrack() {
        assertEquals(300_000L, listLength(listOf(100_000, 200_000), 2))
        assertEquals(0L, listLength(listOf(100_000, 200_000), 3))
        assertEquals(0L, listLength(listOf(100_000, 0), 2))
        assertEquals(0L, listLength(emptyList(), 0))
    }

    @Test fun lengthsRoundToTheMinute() {
        assertEquals(0 to 33, hoursAndMinutes(1_985_000))
        assertEquals(2 to 41, hoursAndMinutes(9_660_000))
        assertEquals(1 to 0, hoursAndMinutes(3_590_000))
        assertEquals(0 to 1, hoursAndMinutes(4_000))
    }
}
