/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.playback.HoldToSeek.Direction.Ahead
import `in`.melo.playback.HoldToSeek.Direction.Back
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HoldToSeekTest {
    private val hold = HoldToSeek()
    private fun at(position: Long, index: Int = 3, duration: Long = 200_000) = HoldToSeek.Place(index, "song$index", position, duration)

    @Test fun oneTapSkips() = assertNull(hold.onPress(Ahead, 1_000, at(60_000)))

    @Test fun tapsApartSkipEachTime() {
        assertNull(hold.onPress(Ahead, 1_000, at(60_000)))
        assertNull(hold.onPress(Ahead, 1_401, at(300, index = 4)))
    }

    @Test fun aHoldGoesBackToTheSongItStartedInAndMovesOn() {
        hold.onPress(Ahead, 1_000, at(60_000))
        // The first press already skipped, so the player is at the start of the next song.
        assertEquals(at(65_000), hold.onPress(Ahead, 1_300, at(200, index = 4)))
        assertEquals(at(70_100), hold.onPress(Ahead, 1_600, at(65_100)))
    }

    @Test fun holdingPreviousMovesBackAndStopsAtTheStart() {
        hold.onPress(Back, 1_000, at(7_000))
        assertEquals(at(2_000), hold.onPress(Back, 1_200, at(0)))
        assertEquals(at(0), hold.onPress(Back, 1_400, at(2_100)))
    }

    @Test fun holdingNextStopsShortOfTheEnd() {
        hold.onPress(Ahead, 1_000, at(195_000))
        assertEquals(at(197_000), hold.onPress(Ahead, 1_200, at(0, index = 4)))
        assertEquals(at(197_200), hold.onPress(Ahead, 1_400, at(197_200)))
    }

    @Test fun theOtherButtonStartsAgain() {
        hold.onPress(Ahead, 1_000, at(60_000))
        assertNull(hold.onPress(Back, 1_200, at(0, index = 4)))
    }

    @Test fun anUnknownLengthStillMoves() {
        hold.onPress(Ahead, 1_000, at(60_000, duration = 0))
        assertEquals(at(65_000, duration = 0), hold.onPress(Ahead, 1_200, at(0, index = 4)))
    }

    @Test fun aKeyThatRepeatsIsHeldHoweverLateTheRepeatComes() {
        hold.onPress(Ahead, 1_000, at(60_000))
        assertEquals(at(65_000), hold.onPress(Ahead, 1_600, at(100, index = 4), repeated = true))
    }
}
