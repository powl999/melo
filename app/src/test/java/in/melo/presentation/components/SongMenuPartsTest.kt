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
import `in`.melo.playback.CollectionProgress
import `in`.melo.playback.DownloadCollection
import org.junit.Assert.*
import org.junit.Test

class SongMenuPartsTest {
    private val list = Music("spotify:playlist:list", "List", "Someone", MusicKind.Playlist)
    private fun progress(completed: Int, failed: Boolean = false) =
        CollectionProgress(DownloadCollection(list, emptyList()), completed, 3, completed * 33, failed = failed)

    @Test fun downloadButtonFollowsTheDownload() {
        assertEquals(KeptState.NOT, keptState(false, null, false, 0))
        assertEquals(KeptState.PREPARING, keptState(true, null, false, 0))
        assertEquals(KeptState.RUNNING, keptState(false, progress(1), true, 0))
        assertEquals(KeptState.DONE, keptState(false, progress(3), false, 0))
    }

    @Test fun oneFailedSongDoesNotStopTheRest() {
        assertEquals(KeptState.RUNNING, keptState(false, progress(1, failed = true), true, 1))
        assertEquals(KeptState.FAILED, keptState(false, progress(2, failed = true), false, 1))
    }

    @Test fun trailGoesUpOnePageAtATime() {
        var pages = emptyList<Int>()
        val trail = MenuTrail({ pages }, { pages = it })
        trail.open(4); trail.open(7)
        assertEquals(listOf(4, 7), trail.shown)
        trail.back()
        assertEquals(listOf(4), trail.shown)
        trail.back(); trail.back()
        assertTrue(trail.shown.isEmpty())
    }

    @Test fun playingFormatIsShort() {
        assertEquals("FLAC, 48 kHz", playingFormat("audio/flac", true, 48000, 1411))
        assertEquals("FLAC, 44.1 kHz", playingFormat("audio/flac", true, 44100, null))
        assertEquals("AAC, 256 kbps", playingFormat("audio/mp4a-latm", false, 44100, 256))
        assertEquals("OPUS", playingFormat("audio/opus", false, 48000, null))
        assertNull(playingFormat(null, null, null, null))
        assertNull(playingFormat("", null, null, null))
    }
}
