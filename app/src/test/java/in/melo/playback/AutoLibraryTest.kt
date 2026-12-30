/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.HiddenArtist
import `in`.melo.data.HiddenArtists
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoLibraryTest {
    @Test
    fun trackIdsKeepTheListTheyWereShownIn() {
        val id = AutoLibrary.encodeTrackId(AutoLibrary.COLLECTION_PREFIX + "spotify:playlist:abc", "spotify:track:xyz")
        assertEquals(AutoLibrary.COLLECTION_PREFIX + "spotify:playlist:abc" to "spotify:track:xyz", AutoLibrary.decodeTrackId(id))
    }

    @Test
    fun foldersAreNotTracks() {
        assertNull(AutoLibrary.decodeTrackId(AutoLibrary.LIKED))
        assertNull(AutoLibrary.decodeTrackId(AutoLibrary.encodeTrackId(AutoLibrary.LIKED, "")))
    }

    @Test
    fun pagesFollowTheBrowserRequest() {
        val items = (1..25).toList()
        assertEquals((11..20).toList(), AutoLibrary.page(items, 1, 10))
        assertEquals((21..25).toList(), AutoLibrary.page(items, 2, 10))
        assertEquals(emptyList<Int>(), AutoLibrary.page(items, 3, 10))
        assertEquals(items, AutoLibrary.page(items, 0, Int.MAX_VALUE))
    }

    @Test
    fun aQueueRowIsFoundAgainAfterTheQueueMoved() {
        val row = AutoLibrary.queueRow(2, "spotify:track:b/1")
        assertEquals(2, AutoLibrary.queueIndex(listOf("a", "x", "spotify:track:b/1"), row))
        assertEquals(1, AutoLibrary.queueIndex(listOf("a", "spotify:track:b/1", "c", "d", "spotify:track:b/1"), row))
        assertNull(AutoLibrary.queueIndex(listOf("a", "c"), row))
        assertNull(AutoLibrary.queueIndex(listOf("a"), "a"))
    }

    @Test
    fun theCarsHomeLeavesHiddenArtistsOut() {
        fun row(id: String, artist: String) = """{"id":"$id","title":"Song $id","subtitle":"$artist","kind":"Track"}"""
        val feed = """{"version":1,"shelves":[{"title":"Quick picks","items":[${row("a", "Drake")},${row("b", "Sia")}]},
            {"title":"Only Drake","items":[${row("c", "Drake")}]}]}"""
        fun shown() = AutoLibrary.homeShelves(feed).map { (title, items) -> title to items.map { it.id } }
        try {
            assertEquals(listOf("Quick picks" to listOf("a", "b"), "Only Drake" to listOf("c")), shown())
            HiddenArtists.set(listOf(HiddenArtist("Drake")))
            assertEquals(listOf("Quick picks" to listOf("b")), shown())
        } finally {
            HiddenArtists.set(emptyList())
        }
    }
}
