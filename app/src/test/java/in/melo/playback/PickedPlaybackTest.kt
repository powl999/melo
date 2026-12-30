/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.sources.SourcePick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickedPlaybackTest {
    private val song = "spotify:track:A"
    private val row = SourcePick("shop", "r1", "Song", "Singer", 200)
    private val video = SourcePick(SourcePick.YOUTUBE, "V", "Song", "Singer", 200)
    private val videoAddress = "${YouTubeUris.SCHEME}://track/V?q=128000"
    private val otherAddress = "${YouTubeUris.SCHEME}://track/W"

    @Test fun `files of different copies never share a name`() {
        val names = listOf(
            AudioCache.key(song), AudioCache.key("ytm:track:V"), addonFileKey("shop", song),
            PickFiles.videoKey(song, "V", null), PickFiles.videoKey(song, "W", null), PickFiles.videoKey(song, "V", 128_000),
            PickFiles.videoKey("spotify:track:B", "V", null),
            PickFiles.rowKey("shop", "r1", song), PickFiles.rowKey("shop", "r2", song), PickFiles.rowKey("other", "r1", song),
        )
        assertEquals(names.size, names.toSet().size)
    }

    @Test fun `picked files are told from the usual ones`() {
        assertTrue(PickFiles.isPicked(PickFiles.videoKey(song, "V", 128_000)))
        assertTrue(PickFiles.isPicked(PickFiles.rowKey("shop", "r1", song)))
        assertFalse(PickFiles.isPicked(AudioCache.key(song)))
        assertFalse(PickFiles.isPicked(addonFileKey("shop", song)))
        assertFalse(PickFiles.isPicked(null))
    }

    @Test fun `a picked row still names its add-on`() {
        assertEquals("shop", addonOf(PickFiles.rowKey("shop", "r1", song), song))
        assertEquals("shop", addonOf(addonFileKey("shop", song), song))
        assertNull(addonOf(PickFiles.videoKey(song, "V", null), song))
    }

    @Test fun `online only the picked copy may play`() {
        val picked = PickFiles.rowKey("shop", "r1", song)
        assertTrue(PickFiles.mayPlay(picked, "https://x", song, row, online = true))
        assertFalse(PickFiles.mayPlay(picked, "https://x", song, row.copy(rowId = "r2"), online = true))
        assertFalse(PickFiles.mayPlay(addonFileKey("shop", song), "https://x", song, row, online = true))
        assertFalse(PickFiles.mayPlay(AudioCache.key(song), otherAddress, song, video, online = true))
        assertTrue(PickFiles.mayPlay(PickFiles.videoKey(song, "V", 128_000), videoAddress, song, video, online = true))
        assertFalse(PickFiles.mayPlay(PickFiles.videoKey(song, "V", null), videoAddress, song, row, online = true))
    }

    @Test fun `without a pick an old picked file does not play, except offline`() {
        val picked = PickFiles.videoKey(song, "V", null)
        assertFalse(PickFiles.mayPlay(picked, videoAddress, song, null, online = true))
        assertTrue(PickFiles.mayPlay(picked, videoAddress, song, null, online = false))
        assertTrue(PickFiles.mayPlay(AudioCache.key(song), otherAddress, song, null, online = true))
        assertTrue(PickFiles.mayPlay(AudioCache.key(song), otherAddress, song, video, online = false))
    }

    @Test fun `a usual download of the very video picked counts`() {
        assertTrue(PickFiles.holds(AudioCache.key(song), videoAddress, song, video))
        assertFalse(PickFiles.holds(addonFileKey("shop", song), videoAddress, song, video))
        assertFalse(PickFiles.holds(null, videoAddress, song, video))
    }

    @Test fun `a new copy drops the marks of the old one and keeps the rest`() {
        val address = "ytm://track/A?q=128000&${LosslessUpgrade.MARKER}=2&${PickedPlayback.MARKER}=1"
        assertEquals("ytm://track/A?q=128000&${PickedPlayback.MARKER}=5", PickedPlayback.remarked(address, 5))
        assertEquals("ytm://track/A?${PickedPlayback.MARKER}=1", PickedPlayback.remarked("ytm://track/A", 1))
    }

    @Test fun `the second is kept only between copies of one length`() {
        assertEquals(60_000L, PickedPlayback.startAt(60_000, 200_000, 203_000))
        assertEquals(0L, PickedPlayback.startAt(60_000, 200_000, 260_000))
        assertEquals(60_000L, PickedPlayback.startAt(60_000, 200_000, null))
        assertEquals(0L, PickedPlayback.startAt(-5, 0, null))
    }

    @Test fun `a refused pick gives way at once, a dropped connection does not`() {
        assertEquals(0, PickedPlayback.reopens(refusedForGood = true, connectionDropped = true))
        assertTrue(PickedPlayback.reopens(false, connectionDropped = true) > PickedPlayback.reopens(false, connectionDropped = false))
        assertTrue(PickedPlayback.reopens(false, connectionDropped = false) > 0)
    }

    @Test fun `each copy is measured under its own name`() {
        assertEquals(song, PickedPlayback.analysisId(song, null))
        assertNotEquals(PickedPlayback.analysisId(song, row), PickedPlayback.analysisId(song, video))
    }

    @Test fun `a file made again takes over only once it is whole`() {
        fun next(complete: Boolean = false, failed: Boolean = false, waitedFor: Boolean = true, kept: Boolean = true) =
            Replacements.next(complete, failed, waitedFor, kept)
        assertEquals(Replacements.Step.WAIT, next())
        assertEquals(Replacements.Step.SWAP, next(complete = true))
        assertEquals(Replacements.Step.DROP, next(failed = true))
        assertEquals(Replacements.Step.DROP, next(complete = true, waitedFor = false))
        assertEquals(Replacements.Step.DROP, next(complete = true, kept = false))
    }

    @Test fun `a request made again names its song`() {
        val staged = Replacements.stagedId(song)
        assertTrue(Replacements.isStaged(staged))
        assertFalse(Replacements.isStaged(song))
        assertEquals(song, Replacements.songOf(staged))
        assertEquals(setOf(song, "b"), Replacements.decode(Replacements.encode(linkedSetOf(song, "b"))))
        assertTrue(Replacements.decode("").isEmpty())
    }
}
