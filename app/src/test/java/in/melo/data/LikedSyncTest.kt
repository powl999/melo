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

/** LikedSync picks the Spotify search result that is the liked track (Paul 30.12.: liked in Melo → Spotify). */
class LikedSyncTest {
    private fun track(id: String, title: String, artists: String, ms: Int) =
        Music(id = id, title = title, subtitle = artists, kind = MusicKind.Track, durationMs = ms)

    @Test
    fun picksTheSameRecordingFromTheHits() {
        val like = track("ytm:track:abc", "Bohemian Rhapsody", "Queen", 354_000)
        val hits = listOf(
            track("spotify:track:other", "Somebody to Love", "Queen", 296_000),
            track("spotify:track:hit", "Bohemian Rhapsody", "Queen", 355_000),
        )
        assertEquals("spotify:track:hit", LikedSync.hitFor(like, hits)?.id)
    }

    @Test
    fun refusesARecordingByNobodyElse() {
        val like = track("ytm:track:abc", "Bohemian Rhapsody", "Queen", 354_000)
        val hits = listOf(track("spotify:track:x", "Bohemian Rhapsody", "Someone Else", 354_000))
        assertNull(LikedSync.hitFor(like, hits))
    }

    @Test
    fun ignoresNonTrackHits() {
        val like = track("ytm:track:abc", "Random", "Nobody", 100_000)
        val hits = listOf(Music(id = "spotify:album:a", title = "Random", subtitle = "", kind = MusicKind.Album))
        assertNull(LikedSync.hitFor(like, hits))
    }

    @Test
    fun noHitsNoMatch() {
        val like = track("ytm:track:abc", "Random", "Nobody", 100_000)
        assertNull(LikedSync.hitFor(like, emptyList()))
    }
}