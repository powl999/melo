/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import `in`.melo.data.YouTubeExploreSection
import `in`.melo.data.YouTubeExploreState
import org.junit.Assert.*
import org.junit.Test

class SearchIdleTest {
    private fun song(id: String) = Music(id, id, "Artist", MusicKind.Track)

    @Test fun aPageOfItsOwnOnlyWhenTheRestDoesNotFit() {
        assertEquals(RecentsAction.CLEAR, recentsAction(RECENT_SEARCHES_SHOWN))
        assertEquals(RecentsAction.SEE_ALL, recentsAction(RECENT_SEARCHES_SHOWN + 1))
    }

    @Test fun undoPutsOldSearchesUnderNewOnes() {
        val back = restoredSearches(listOf(song("new"), song("b")), listOf(song("a"), song("b"), song("c")), 3)
        assertEquals(listOf("new", "b", "a"), back.map { it.id })
    }

    @Test fun moodsAreOnlyCalledMissingAfterAsking() {
        val ready = YouTubeExploreState(listOf(YouTubeExploreSection("Moods", listOf(YouTubeExploreCategory("Chill", "id")))))
        assertEquals(MoodsState.READY, moodsState(ready, online = false, asked = false))
        assertEquals(MoodsState.LOADING, moodsState(YouTubeExploreState(), online = true, asked = false))
        assertEquals(MoodsState.LOADING, moodsState(YouTubeExploreState(loading = true), online = true, asked = true))
        assertEquals(MoodsState.UNAVAILABLE, moodsState(YouTubeExploreState(), online = true, asked = true))
        assertEquals(MoodsState.UNAVAILABLE, moodsState(YouTubeExploreState(loading = true), online = false, asked = true))
        assertEquals(MoodsState.UNAVAILABLE, moodsState(YouTubeExploreState(error = "no"), online = true, asked = true))
    }

    @Test fun moodColorsStayReadable() {
        listOf(Color.Red, Color.Yellow, Color.Blue, Color.White, Color.Black, Color(0x8012AB34)).forEach { color ->
            assertTrue(moodTone(color, dark = true).luminance() <= 0.12f)
            assertTrue(moodTone(color, dark = false).luminance() >= 0.5f)
            assertEquals(1f, moodTone(color, dark = true).alpha)
        }
    }
}
