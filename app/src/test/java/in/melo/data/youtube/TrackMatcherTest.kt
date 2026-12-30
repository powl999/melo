/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Matching rules only: no network, no stored matches. */
class TrackMatcherTest {
    private fun track(title: String, artist: String, durationMs: Int = 200_000, album: String = "") =
        Music("ytm:track:x", title, artist, MusicKind.Track, durationMs = durationMs, album = album)

    @Test fun titleComparisonIgnoresRemasterAndFeaturing() {
        assertEquals(1.0, TrackMatcher.titleSimilarity("Song - Remastered 2011", "Song"), 0.001)
        assertEquals(1.0, TrackMatcher.titleSimilarity("Song (feat. Guest)", "Song"), 0.001)
    }

    @Test fun artistComparisonReadsABulletSeparatedCredit() {
        val score = TrackMatcher.artistSimilarity("Artist • Other", "Artist", "Song")
        assertTrue(score >= 0.99)
    }

    @Test fun featuredCreditDoesNotHideThePrimaryArtist() {
        val score = TrackMatcher.artistSimilarity("Artist feat. Guest", "Artist", "Song")
        assertTrue(score >= 0.99)
    }

    @Test fun bestMatchPrefersTheOriginalOverALiveVersion() {
        val query = MatchQuery("k", "Song", "Artist", 200_000, "Album")
        val live = track("Song - Live", "Artist")
        val studio = track("Song", "Artist")
        val chosen = TrackMatcher.bestMatch(query, listOf(live, studio), emptyList())
        assertEquals(studio, chosen?.first)
    }

    @Test fun aMusicVideoLeadsToItsSong() {
        val song = track("Song Title", "Artist", durationMs = 224_000)
        val live = track("Song Title (Live)", "Artist")
        val other = track("Song Title", "Someone Else")
        fun of(title: String) = TrackMatcher.pickSong(track(title, "Artist", durationMs = 300_000), listOf(other, live, song))
        assertEquals(song, of("Song Title"))
        assertEquals(song, of("Artist - Song Title (Official Video)"))
        assertEquals(song, of("Song Title | Official Music Video | Label"))
        assertEquals(live, of("Song Title (Live)"))
        assertNull(of("Song Title (Remix)"))
        assertNull(of("Another Name"))
    }

    @Test fun aLabelsVideoLeadsToTheSongItsTitleNames() {
        val song = track("Kun Sa Gaana", "Composer & Singer Name", durationMs = 262_000)
        val other = track("Kun Sa Gaana", "Someone Else", durationMs = 262_000)
        fun of(title: String, durationMs: Int = 300_000) =
            TrackMatcher.pickSong(track(title, "Label Music", durationMs = durationMs), listOf(other, song))
        assertEquals(song, of("\"Kun Sa Gaana\" Film Name Full Video Song | Singer Name | Actor"))
        assertEquals(song, of("Lyrical: Kun Sa Gaana | Film Name | Singer Name"))
        assertEquals(song, of("Singer Name - Kun Sa Gaana (Official Video)"))
        assertEquals(song, of("Kun Sa Gaana Full Video Song | Singer Name"))
        // Nobody named, another take, a clip and an hour's loop: the video stays the video.
        assertNull(of("Kun Sa Gaana | Film Name | Actor"))
        assertNull(of("Kun Sa Gaana | Singer Name | Live at the Arena"))
        assertNull(of("Kun Sa Gaana Teaser | Singer Name"))
        assertNull(of("Kun Sa Gaana | Singer Name", durationMs = 40_000))
        assertNull(of("Kun Sa Gaana | Singer Name", durationMs = 3_600_000))
    }

    @Test fun anotherRemixOrConcertIsNotTheSameRecording() {
        fun of(title: String, song: String) =
            TrackMatcher.pickSong(track(title, "Artist", durationMs = 200_000), listOf(track(song, "Artist", durationMs = 200_000)))
        assertNull(of("Artist - Title (Someone Remix) | 4K", "Title (Other Person Remix)"))
        assertNull(of("Artist - Title (live at One Place)", "Title (Live)"))
        assertEquals("Title (Someone Remix)", of("Title (Someone Remix)", "Title (Someone Remix)")?.title)
    }

    @Test fun aYearInTheVideosTitleNamesNoArtist() {
        val episode = track("Title", "Apr 4, 2013")
        assertNull(TrackMatcher.pickSong(track("\"Title\" Lyrics - Film (2013)", "Uploader", durationMs = 262_000), listOf(episode)))
    }

    @Test fun aVideoTitleKeepsWordsThatAreTheSongsOwn() {
        fun title(raw: String) = TrackMatcher.songQuery(track(raw, "Artist")).title
        assertEquals("Love Song", title("Love Song"))
        assertEquals("Love Song", title("Love Song Official Video"))
        assertEquals("Video", title("Video"))
    }

    @Test fun aSongGoesAheadOfAVideoThatScoresBetter() {
        val query = MatchQuery("k", "Song Of Mine", "Artist, Guest", 224_000, "Album")
        val song = track("Song Mine", "Guest", durationMs = 236_000)
        val video = track("Song Of Mine", "Artist", durationMs = 224_000)
        assertTrue(TrackMatcher.score(query, video) > TrackMatcher.score(query, song) + 0.05)
        assertEquals(song, TrackMatcher.bestMatch(query, listOf(song), listOf(video))?.first)
        // A live take, or a song of another length altogether, is not the song asked for.
        val live = track("Song Of Mine (Live)", "Artist")
        assertEquals(video, TrackMatcher.bestMatch(query, listOf(live), listOf(video))?.first)
        val longer = track("Song Of Mine", "Artist", durationMs = 300_000)
        assertEquals(video, TrackMatcher.bestMatch(query, listOf(longer), listOf(video))?.first)
    }

    @Test fun bestMatchKeepsARecordingWhoseCreditAddsAFeaturedArtist() {
        val query = MatchQuery("k", "Song", "Artist feat. Guest", 200_000)
        val candidate = track("Song", "Artist")
        val score = TrackMatcher.bestMatch(query, listOf(candidate), emptyList())?.second ?: 0.0
        assertTrue(score >= 0.55)
    }

    @Test fun anotherArtistsSongWithTheSameTitleAndLengthIsNoMatch() {
        val query = MatchQuery("k", "MISS ME ?", "EMP1RE", 179_000)
        val sameLength = track("Miss Me", "Mike d'Abo", durationMs = 179_000)
        assertNull(TrackMatcher.bestMatch(query, listOf(sameLength), listOf(sameLength)))
        val rewind = MatchQuery("k", "REWIND", "EMP1RE", 207_000)
        assertNull(TrackMatcher.bestMatch(rewind, listOf(track("Rewind", "Someone Else", durationMs = 198_000)), emptyList()))
    }

    @Test fun theSameAlbumConfirmsARecordingWithAnUnexpectedCredit() {
        val query = MatchQuery("k", "Song", "Studio Band", 200_000, "The Album")
        val candidate = track("Song", "Lead Singer", album = "The Album")
        assertTrue((TrackMatcher.bestMatch(query, listOf(candidate), emptyList())?.second ?: 0.0) >= 0.55)
    }

    @Test fun anArtistNameInAnotherScriptIsKeptWhenTheLengthMatches() {
        val query = MatchQuery("k", "Song", "Jay Chou", 200_000)
        val translated = track("Song", "周杰倫", durationMs = 201_000)
        assertTrue((TrackMatcher.bestMatch(query, listOf(translated), emptyList())?.second ?: 0.0) >= 0.55)
        assertNull(TrackMatcher.bestMatch(query, listOf(track("Song", "周杰倫", durationMs = 220_000)), emptyList()))
    }
}
