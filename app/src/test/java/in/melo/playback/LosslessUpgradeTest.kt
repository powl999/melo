/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.addons.StreamFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contracts only: when a playing track is worth switching to another copy, with no player. */
class LosslessUpgradeTest {
    private val flac = StreamFormat(isLossless = true, bitDepth = 16, sampleRateHz = 44_100, kbps = null)

    @Test fun losslessIsAlwaysWorthASwitch() {
        assertTrue(LosslessUpgrade.worthSwapping(flac, playingKbps = 160))
        assertTrue(LosslessUpgrade.worthSwapping(flac, playingKbps = null))
    }

    @Test fun lossyHasToClearTheMinimumGain() {
        val aac320 = StreamFormat(false, null, 44_100, 320)
        val aac192 = StreamFormat(false, null, 44_100, 192)
        assertTrue(LosslessUpgrade.worthSwapping(aac320, playingKbps = 160))
        assertFalse(LosslessUpgrade.worthSwapping(aac192, playingKbps = 160))
        // YouTube Premium's 256 kbps AAC is too close to 320 to be worth a break in the audio.
        assertFalse(LosslessUpgrade.worthSwapping(aac320, playingKbps = 256))
        // Unmeasured YouTube audio is taken at its usual rate, not as nothing.
        assertTrue(LosslessUpgrade.worthSwapping(aac320, playingKbps = null))
        // A copy that states nothing about itself is not worth a break in the audio.
        assertFalse(LosslessUpgrade.worthSwapping(StreamFormat(null, null, null, null), playingKbps = 160))
    }

    @Test fun aCopyMayHaveTheCatalogueLengthOrTheNearbyPlayingOne() {
        assertEquals(262 to 275, LosslessUpgrade.targetLengths(catalogueSec = 262, playingSec = 275))
        // A 3:29 video edit playing for a 5:02 album track: the album length is the one wanted.
        assertEquals(302 to null, LosslessUpgrade.targetLengths(catalogueSec = 302, playingSec = 209))
        assertEquals(200 to null, LosslessUpgrade.targetLengths(catalogueSec = 200, playingSec = null))
        assertEquals(200 to null, LosslessUpgrade.targetLengths(catalogueSec = null, playingSec = 200))
    }

    @Test fun theSameCutGoesOnFromTheSameSecond() {
        assertEquals(LosslessUpgrade.Takeover.InPlace, LosslessUpgrade.takeover(262_400, 260_000, 262, positionMs = 90_000, slackSec = 5))
        // The playing copy's own length is enough when the catalogue's differs a little.
        assertEquals(LosslessUpgrade.Takeover.InPlace, LosslessUpgrade.takeover(275_000, 274_000, 262, positionMs = 90_000, slackSec = 5))
    }

    @Test fun theSongReplacesAPlayingVideoCutFromItsStart() {
        // A video 13 seconds longer than the song used to make the song's own length the wrong one.
        assertEquals(LosslessUpgrade.Takeover.FromStart, LosslessUpgrade.takeover(262_000, 275_000, 262, positionMs = 6_000, slackSec = 5))
        assertEquals(LosslessUpgrade.Takeover.FromStart, LosslessUpgrade.takeover(262_000, 340_000, 262, positionMs = 6_000, slackSec = 5))
        assertEquals(LosslessUpgrade.Takeover.NextPlay, LosslessUpgrade.takeover(262_000, 275_000, 262, positionMs = 90_000, slackSec = 5))
        assertEquals(LosslessUpgrade.Takeover.Refused, LosslessUpgrade.takeover(240_000, 275_000, 262, positionMs = 6_000, slackSec = 5))
        assertEquals(LosslessUpgrade.Takeover.Refused, LosslessUpgrade.takeover(262_000, 275_000, null, positionMs = 6_000, slackSec = 5))
    }

    @Test fun tooLittleLeftIsNotSwitched() {
        assertTrue(LosslessUpgrade.enoughLeft(positionMs = 30_000, durationMs = 200_000))
        assertFalse(LosslessUpgrade.enoughLeft(positionMs = 190_000, durationMs = 200_000))
        assertTrue(LosslessUpgrade.enoughLeft(positionMs = 0, durationMs = 0))
    }

    @Test fun everyTapIsANewPlay() {
        fun newPlay(replaced: Boolean, own: Boolean = false, same: Boolean = false, at: Long = 0) =
            LosslessUpgrade.isNewPlay(replaced, own, same, at)
        // A tapped song arrives as a changed queue, whether another song or the same one was playing.
        assertTrue(newPlay(replaced = true))
        assertTrue(newPlay(replaced = true, same = true))
        // Next, Previous and running on.
        assertTrue(newPlay(replaced = false, own = true, same = true, at = 90_000))
    }

    @Test fun melosOwnExchangesAreNotANewPlay() {
        assertFalse(LosslessUpgrade.isNewPlay(replaced = true, ownExchange = true, sameTrack = true, positionMs = 0))
        assertFalse(LosslessUpgrade.isNewPlay(replaced = true, ownExchange = true, sameTrack = true, positionMs = 90_000))
        // The players rebuilt for another output go on with the same track where it was.
        assertFalse(LosslessUpgrade.isNewPlay(replaced = true, ownExchange = false, sameTrack = true, positionMs = 90_000))
    }

    @Test fun theMarkerRoundTrips() {
        val track = "ytm://track/abc"
        val match = "ytm://match/spotify:track:x?title=T&duration=200000"
        assertEquals("ytm://track/abc?upgrade=1", LosslessUpgrade.markedUri(track))
        assertEquals(track, LosslessUpgrade.unmarkedUri(LosslessUpgrade.markedUri(track)))
        assertEquals("$match&upgrade=1", LosslessUpgrade.markedUri(match))
        assertEquals(match, LosslessUpgrade.unmarkedUri(LosslessUpgrade.markedUri(match)))
    }
}
