/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.screens.episodeLine
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import org.junit.Assert.assertEquals
import org.junit.Test

class GooglePodcastTest {
    private fun episode(subtitle: String, note: String) = Music(id = "e", title = "Episode", subtitle = subtitle, kind = MusicKind.Track, note = note)

    @Test
    fun anEpisodeLineHasOneSeparatorHoweverItsPartsArrive() {
        assertEquals("Show · 1 h 33 min", episodeLine(episode("Show", "1 h 33 min")))
        assertEquals("Show · 1 h 33 min", episodeLine(episode("Show \u2022 ", "\u2022 1 h 33 min")))
        assertEquals("Show", episodeLine(episode("Show", " \u00B7 ")))
        assertEquals("", episodeLine(episode("", "")))
    }
}
