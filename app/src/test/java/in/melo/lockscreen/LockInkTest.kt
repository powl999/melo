/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockInkTest {
    private val covers = listOf(
        Color.White, Color.Black, Color.Gray, Color.LightGray, Color.Yellow, Color.Cyan, Color.Red, Color.Blue, Color.Green, Color.Magenta,
        Color(0xFFFFE0B2), Color(0xFF80CBC4),
    )

    private fun contrast(a: Color, b: Color): Float {
        val (high, low) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (high + 0.05f) / (low + 0.05f)
    }

    private fun dimmed(cover: Color) = Color.Black.copy(alpha = LockInk.scrimOver(cover.luminance())).compositeOver(cover)

    @Test fun whiteTextReadsOnEveryDimmedCover() = covers.forEach {
        assertTrue("$it gives ${contrast(Color.White, dimmed(it))}", contrast(Color.White, dimmed(it)) >= 4.5f)
    }

    @Test fun aDarkCoverIsLeftAlone() = assertEquals(0f, LockInk.scrimOver(Color.Black.luminance()), 0f)

    @Test fun aClockInTheSongsColourReadsAsLargeText() = covers.forEach { accent ->
        val clock = LockInk.songClock(accent)
        covers.forEach { assertTrue("$accent on $it", contrast(clock, dimmed(it)) >= 3f) }
    }

    @Test fun aSongWithoutAColourKeepsAWhiteClock() = assertEquals(Color.White, LockInk.songClock(null))
}
