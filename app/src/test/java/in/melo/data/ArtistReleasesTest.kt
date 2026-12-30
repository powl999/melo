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
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistReleasesTest {
    private fun album(id: String, year: Int?) = Music(id, id.uppercase(), year?.let { "$it · Album" } ?: "Album", MusicKind.Album)
    private val related = listOf(
        album("a", 2020), album("b", 2024), album("c", null), album("d", 2018),
        Music("x", "Someone", "", MusicKind.Artist),
    )
    private val profile = ArtistProfile(popularReleases = listOf("b", "a"), albums = listOf("a", "b", "gone"), singles = listOf("c"), appearsOn = listOf("d"))

    private fun ids(list: List<Music>) = list.map(Music::id)

    @Test fun sectionsKeepThePagesOrderAndLeaveOutTheEmpty() {
        val sections = releaseSections(profile, related)
        assertEquals(listOf(ReleaseSection.POPULAR, ReleaseSection.ALBUMS, ReleaseSection.SINGLES, ReleaseSection.APPEARS_ON), sections.map { it.first })
        assertEquals(listOf("a", "b"), ids(sections[1].second))
    }

    @Test fun allHoldsTheArtistsOwnRecordsOnce() {
        val all = withAllReleases(releaseSections(profile, related)).first()
        assertEquals(ReleaseSection.ALL, all.first)
        assertEquals(listOf("b", "a", "c"), ids(all.second))
    }

    @Test fun oneSectionNeedsNoChoice() {
        val sections = releaseSections(null, related)
        assertEquals(listOf(ReleaseSection.ALBUMS), sections.map { it.first })
        assertEquals(sections, withAllReleases(sections))
        assertTrue(releaseSections(null, emptyList()).isEmpty())
    }

    @Test fun releasesWithoutAYearComeLast() {
        val albums = related.filter { it.kind == MusicKind.Album }
        assertEquals(listOf("b", "a", "d", "c"), ids(albums.sortedReleases(ReleaseSort.NEWEST)))
        assertEquals(listOf("d", "a", "b", "c"), ids(albums.sortedReleases(ReleaseSort.OLDEST)))
        assertEquals(listOf("a", "b", "c", "d"), ids(albums.sortedReleases(ReleaseSort.TITLE)))
        assertEquals(ids(albums), ids(albums.sortedReleases(ReleaseSort.POPULAR)))
    }
}
