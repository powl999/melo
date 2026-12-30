/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LateStartsTest {
    private val starts = LateStarts()

    @Test fun aPickStillWantedPlaysHoweverLate() {
        val mayPlay = starts.wait()
        assertTrue(mayPlay())
        assertTrue(mayPlay())
    }

    @Test fun aPauseDuringTheLookupHolds() {
        val mayPlay = starts.wait()
        starts.movedOn()
        assertFalse(mayPlay())
        // The next pick is a new wish to hear something.
        assertTrue(starts.wait()())
    }

    @Test fun aSecondTapLeavesOneStartSoAPauseAfterItHolds() {
        val first = starts.wait()
        val second = starts.wait()
        assertFalse(first())
        assertTrue(second())
        starts.movedOn() // it starts
        starts.movedOn() // the listener pauses while it loads
        assertFalse(first())
        assertFalse(second())
    }
}
