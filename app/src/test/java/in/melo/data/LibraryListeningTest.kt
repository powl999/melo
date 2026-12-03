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

class LibraryListeningTest {
    private fun track(id: String, artist: String = "Someone", album: String = "") =
        Music(id = id, title = id, subtitle = artist, kind = MusicKind.Track, album = album)

    private val history = listOf(
        HistoryEntry(track("a", "Billie Eilish, Finneas", "Happier Than Ever"), playedAt = 300),
        HistoryEntry(track("b", "Billie Eilish", "Happier Than Ever"), playedAt = 200),
        HistoryEntry(track("a", "Billie Eilish, Finneas", "Happier Than Ever"), playedAt = 100),
        HistoryEntry(track("c", "Tame Impala", "Dracula"), playedAt = 50),
    )

    @Test fun playlistCountsThePlaysOfItsTracks() {
        val mix = Music(id = "p", title = "Mix", subtitle = "", kind = MusicKind.Playlist, tracks = listOf("a", "c"))
        val result = listeningOf(listOf(mix), history) { it.tracks.toSet() }
        assertEquals(Listening(plays = 3, lastPlayed = 300), result["p"])
    }

    @Test fun artistCountsEverySongCreditingThem() {
        val billie = Music(id = "ar", title = "Billie Eilish", subtitle = "", kind = MusicKind.Artist)
        val finneas = Music(id = "fi", title = "FINNEAS", subtitle = "", kind = MusicKind.Artist)
        val result = listeningOf(listOf(billie, finneas), history) { emptySet() }
        assertEquals(3, result["ar"]?.plays)
        assertEquals(2, result["fi"]?.plays)
    }

    @Test fun albumFallsBackToItsNameWhenItsTracksAreUnknown() {
        val album = Music(id = "al", title = "Happier Than Ever", subtitle = "", kind = MusicKind.Album)
        assertEquals(Listening(3, 300), listeningOf(listOf(album), history) { emptySet() }["al"])
    }

    @Test fun neverPlayedIsLeftOut() {
        val quiet = Music(id = "q", title = "Quiet", subtitle = "", kind = MusicKind.Playlist, tracks = listOf("z"))
        assertNull(listeningOf(listOf(quiet), history) { it.tracks.toSet() }["q"])
    }
}
