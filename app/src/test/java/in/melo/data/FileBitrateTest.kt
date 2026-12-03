/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileBitrateTest {
    @Test fun statedBitrateWins() = assertEquals(320_000, fileBitrate(320_000, 1, 1))

    @Test fun opusWithNoneIsMeasuredFromItsSize() {
        // 3 minutes at 160 kbps: 3,600,000 bytes.
        assertEquals("OPUS · 160 kbps", audioQualityLabel("audio/opus", null, fileBitrate(0, 3_600_000, 180_000)))
    }

    @Test fun unknownSizeOrLengthGivesNone() {
        assertNull(fileBitrate(0, 0, 180_000))
        assertNull(fileBitrate(0, 3_600_000, 0))
    }
}
