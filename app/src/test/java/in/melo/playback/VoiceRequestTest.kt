/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.playback.VoiceRequest.Focus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceRequestTest {
    private fun request(query: String, vararg extras: Pair<String, String>) = VoiceRequest.of(query, extras.toMap()::get)
    private fun album(title: String, artist: String) = Music("$title/$artist", title, artist, MusicKind.Album)

    @Test fun plainWordsAskForAnything() {
        val asked = request(" some jazz ")
        assertEquals(Focus.Anything, asked.focus)
        assertEquals("some jazz", asked.searchText)
    }

    @Test fun anAlbumIsLookedUpWithItsArtist() {
        val asked = request("Thriller by Michael Jackson",
            "android.intent.extra.focus" to "vnd.android.cursor.item/album",
            "android.intent.extra.album" to "Thriller", "android.intent.extra.artist" to "Michael Jackson")
        assertEquals(Focus.Album, asked.focus)
        assertEquals("Thriller", asked.name)
        assertEquals("Thriller Michael Jackson", asked.searchText)
    }

    @Test fun aMissingNameFallsBackToTheWords() {
        val asked = request("road trip", "android.intent.extra.focus" to "vnd.android.cursor.item/playlist")
        assertEquals(Focus.Playlist, asked.focus)
        assertEquals("road trip", asked.name)
    }

    @Test fun theClosestNameWins() {
        val albums = listOf(album("Thriller 40", "Michael Jackson"), album("Thriller", "Michael Jackson"))
        assertEquals("Thriller", VoiceRequest.best(albums, "thriller")?.title)
        assertNull(VoiceRequest.best(albums, "bad"))
    }

    @Test fun theArtistTellsTwoOfOneNameApart() {
        val albums = listOf(album("Greatest Hits", "Queen"), album("Greatest Hits", "ABBA"))
        assertEquals("ABBA", VoiceRequest.best(albums, "Greatest Hits", "abba")?.subtitle)
        assertEquals("Queen", VoiceRequest.best(albums, "Greatest Hits", "Nobody")?.subtitle)
    }

    @Test fun namesMatchAsTheyAreSaid() {
        assertEquals(3, VoiceRequest.score("beyonce", "Beyoncé"))
        assertEquals(3, VoiceRequest.score("dont stop me now", "Don’t Stop Me Now"))
        assertEquals(2, VoiceRequest.score("tum hi ho", "Tum Hi Ho (From \"Aashiqui 2\")"))
        assertEquals(1, VoiceRequest.score("queen", "The Queen Collection"))
        assertEquals(0, VoiceRequest.score("art", "Heart"))
        // Vowel signs are part of the word in Indian scripts.
        assertEquals(0, VoiceRequest.score("दिल", "दल"))
        assertEquals(3, VoiceRequest.score("दिल", "दिल"))
    }
}
