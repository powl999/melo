/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import org.junit.Assert.assertEquals
import org.junit.Test

class MissingPhotosTest {
    private fun artist(id: String, image: String? = null) = HomeSpeedDialEntry(Music(id, id, "", MusicKind.Artist, imageUrl = image))

    @Test fun onlyArtistsWithoutAPictureTakeTheOneOfTheirPage() {
        val pages = mapOf("a" to "photo-a", "b" to "photo-b", "elsewhere" to "photo-c")
        assertEquals(mapOf("a" to "photo-a"), missingPhotos(listOf(artist("a"), artist("b", "own"), artist("c")), pages::get))
        assertEquals(emptyMap<String, String>(), missingPhotos(emptyList(), pages::get))
    }
}
