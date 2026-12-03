/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetEmptyStateTest {

    @Test
    fun `empty snapshot hides the track and disables transport`() {
        val empty = MediaWidgetSnapshot.EMPTY
        assertFalse(empty.hasTrack)
        assertNull(empty.mediaId)
        assertFalse(empty.isPlaying)
        assertFalse(empty.hasPrevious)
        assertFalse(empty.hasNext)
        assertFalse(empty.isLiked)
        assertFalse(empty.canLike)
    }
}
