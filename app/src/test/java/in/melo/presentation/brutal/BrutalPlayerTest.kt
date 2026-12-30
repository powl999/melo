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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.components.quieted
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalQuietContrast
import `in`.melo.ui.theme.brutalModeInk
import `in`.melo.ui.theme.brutalQuietInk
import `in`.melo.ui.theme.brutalReadablePage
import `in`.melo.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the player gives up on a short window, and how quiet a waiting lyric may be. */
class BrutalPlayerTest {
    @Test fun aTallWindowKeepsEverything() {
        for (scale in listOf(1f, 1.3f)) assertEquals(PlayerFit(), playerFit(800.dp, scale))
    }

    @Test fun theSungLineGoesOnlyAfterTheKeysAreShort() {
        val steps = (900 downTo 300 step 5).map { playerFit(it.dp, 1f) }
        // Each thing given up stays given up as the window gets shorter.
        assertTrue(steps.zipWithNext().all { (taller, shorter) -> shorter.transport <= taller.transport })
        assertTrue(steps.zipWithNext().all { (taller, shorter) -> taller.sungLine || !shorter.sungLine })
        val firstWithout = steps.first { !it.sungLine }
        assertTrue(firstWithout.transport < PlayerFit().transport)
        assertTrue(steps.any { it.sungLine && it.transport < PlayerFit().transport })
    }

    @Test fun largerTextGivesUpSooner() {
        val small = (300..900 step 5).count { !playerFit(it.dp, 1f).sungLine }
        val large = (300..900 step 5).count { !playerFit(it.dp, 2f).sungLine }
        assertTrue(large > small)
        assertFalse(playerFit(320.dp, 1f).twoLines)
    }

    @Test fun waitingLinesStayReadableOnAnyCoversColour() {
        for (dark in listOf(false, true)) for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val page = brutalReadablePage(Color(r, g, b), dark)
            val quiet = brutalQuietInk(page, brutalModeInk(dark))
            assertTrue("$r $g $b $dark", contrastRatio(quiet.compositeOver(page), page) >= BrutalQuietContrast)
        }
    }

    @Test fun waitingLinesStayQuietOnTheLooksOwnPages() {
        assertEquals(0.62f, brutalQuietInk(BrutalPalette.Yellow, BrutalPalette.Ink).alpha, 0.01f)
    }

    @Test fun waitingWordsAreSolidAndAsReadableAsBefore() {
        for (night in listOf(false, true)) {
            val paint = sungLinePaint(night)
            assertEquals(1f, paint.waiting.alpha, 0f)
            val seeThrough = if (night) BrutalPalette.Ink.copy(alpha = 0.6f) else BrutalPalette.Paper.copy(alpha = 0.67f)
            assertEquals(contrastRatio(seeThrough.compositeOver(paint.ground), paint.ground), contrastRatio(paint.waiting, paint.ground), 0.01f)
        }
    }

    @Test fun aDimmedLineIsSolidOnlyWhereOneColourIsBehindIt() {
        val quiet = Color.White.quieted(0.45f, BrutalPalette.Ink)
        assertEquals(1f, quiet.alpha, 0f)
        assertEquals(Color.White.copy(alpha = 0.45f).compositeOver(BrutalPalette.Ink), quiet)
        assertEquals(0.45f, Color.White.quieted(0.45f, Color.Unspecified).alpha, 0.01f)
    }
}
