/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatsTest {
    @Test fun trackCountsOfEveryShippedLanguageAreRecognised() {
        val samples = listOf(
            "1 track" to 1, "12 tracks" to 12,
            "1 titre" to 1, "8 titres" to 8,
            "1 Titel" to 1, "30 Titel" to 30,
            "1 canción" to 1, "15 canciones" to 15,
            "1 brano" to 1, "24 brani" to 24,
            "1 faixa" to 1, "9 faixas" to 9,
            " 5 tracks " to 5,
        )
        for ((subtitle, count) in samples) assertEquals(subtitle, count, parseSongCount(subtitle))
    }

    @Test fun otherSubtitlesAreNotCounts() {
        assertNull(parseSongCount(""))
        assertNull(parseSongCount("Playlist"))
        assertNull(parseSongCount("1989 Deluxe"))
        assertNull(parseSongCount("2024 Remaster"))
    }

    @Test fun aCountSavedInAnotherLanguageIsShownInTheCurrentOne() {
        assertEquals("1 track", localizeTrackCount("1 brano"))
        assertEquals("24 tracks", localizeTrackCount("24 faixas"))
        assertEquals("1989 Deluxe", localizeTrackCount("1989 Deluxe"))
    }
}
