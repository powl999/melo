/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.ui.graphics.Color
import `in`.melo.ui.theme.BrutalWidths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How a name finds its width, its lines and its size, and which names can change width at all. */
class StretchTextTest {
    /** A name [length] units long at width 100 in a line of [room]: it grows and shrinks with its width. */
    private fun fits(length: Float, room: Float, count: () -> Unit = {}): (StretchFit) -> Boolean = { fit ->
        count()
        length * fit.width / 100f * fit.scale <= room * if (fit.lines == 2) 1.9f else 1f
    }

    @Test fun aShortNameTakesTheWidestLetters() {
        assertEquals(StretchFit(151, 1, 1f), stretchFit(twoLines = false, fits = fits(40f, 100f)))
    }

    @Test fun theWidestThatFitsIsChosenAtEveryLength() {
        for (length in 60..190) {
            val expected = BrutalWidths.firstOrNull { length * it / 100f <= 100f } ?: continue
            assertEquals("$length", StretchFit(expected, 1, 1f), stretchFit(twoLines = false, fits = fits(length.toFloat(), 100f)))
        }
    }

    @Test fun aLongNameTakesTwoLinesBeforeItIsSqueezed() {
        // It would need width 62 on one line, below the least a name takes before wrapping.
        assertEquals(StretchFit(115, 2, 1f), stretchFit(twoLines = true, fits = fits(160f, 100f)))
        assertEquals(StretchFit(60, 1, 1f), stretchFit(twoLines = false, fits = fits(160f, 100f)))
    }

    @Test fun onlyThenDoesItShrink() {
        assertEquals(StretchFit(50, 1, 0.8f), stretchFit(twoLines = false, fits = fits(240f, 100f)))
        assertEquals(StretchFit(50, 2, 0.7f), stretchFit(twoLines = true, fits = { false }))
    }

    @Test fun itMeasuresTwelveTimesAtMostAndMostlyFour() {
        for (length in 10..900 step 5) for (two in listOf(true, false)) {
            var count = 0
            val fit = stretchFit(two, fits = fits(length.toFloat(), 100f) { count++ })
            assertTrue("$length: $count", count <= 12)
            if (fit.lines == 1 && fit.scale == 1f) assertTrue("$length: $count", count <= 4)
        }
    }

    @Test fun theSearchFindsTheFirstThatFits() {
        assertEquals(3, firstThatFits(listOf(1, 2, 3, 4)) { it >= 3 })
        assertEquals(1, firstThatFits(listOf(1, 2, 3, 4)) { true })
        assertNull(firstThatFits(listOf(1, 2, 3, 4)) { false })
        assertNull(firstThatFits(emptyList<Int>()) { true })
    }

    @Test fun onlyLatinNamesChangeWidth() {
        for (name in listOf("Harbour", "Björk", "Đen Vâu", "99 Luftballons!", "\uD83D\uDD25 Mix 2", "", "...")) assertTrue(name, canStretch(name))
        for (name in listOf("\u0930\u093E\u0924", "Raat \u0930\u093E\u0924", "\u041A\u0438\u043D\u043E", "\u0641\u064A\u0631\u0648\u0632", "\u590F\u65E5", "\uD55C\uAD6D"))
            assertFalse(name, canStretch(name))
    }

    @Test fun aLineEndsBetweenWords() {
        val name = "Long Way-Home"
        assertTrue(endsBetweenWords(name, 5))
        assertTrue(endsBetweenWords(name, 9))
        assertTrue(endsBetweenWords(name, name.length))
        assertFalse(endsBetweenWords(name, 7))
    }

    @Test fun greyCoversDoNotColourAPage() {
        for (grey in listOf(Color.Black, Color.White, Color(0xFF808080), Color(0xFF8A8680))) assertTrue(isGreyCover(grey))
        for (colour in listOf(Color(0xFFE8743B), Color(0xFF1D4F87), Color(0xFF2A1B1B + 0x00200000))) assertFalse(isGreyCover(colour))
    }
}
