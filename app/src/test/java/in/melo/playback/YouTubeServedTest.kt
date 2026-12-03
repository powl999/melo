/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeServedTest {
    @Test fun averageIsTheSizeOverTheLength() {
        YouTubeServed.kbps["a"] = 275
        YouTubeServed.bytes["a"] = 4_000_000
        assertEquals(160, YouTubeServed.averageKbps("a", 200_000))
    }

    @Test fun statedPeakWhenTheSizeOrLengthIsUnknown() {
        YouTubeServed.kbps["b"] = 275
        assertEquals(275, YouTubeServed.averageKbps("b", 200_000))
        YouTubeServed.bytes["b"] = 4_000_000
        assertEquals(275, YouTubeServed.averageKbps("b", -9_223_372_036_854_775_807L))
        assertNull(YouTubeServed.averageKbps("c", 200_000))
    }
}
