/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import `in`.melo.data.preferences.AppSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Neo-Brutalism design: its key, its corner scale, its light and dark schemes (read at a
 * comfortable contrast), and that switching to it and back leaves Melo's own tokens as they were.
 */
class MeloBrutalTest {
    @After fun backToMelo() {
        MeloDesign.active = MeloDesign.MELO
    }

    @Test fun theBrutalKeyRoundTrips() {
        assertSame(MeloDesign.BRUTAL, MeloDesign.of(AppSettings.DESIGN_BRUTAL))
        assertSame(MeloDesign.BRUTAL, MeloDesign.of(MeloDesign.BRUTAL.key))
    }

    @Test fun onlyBrutalTurnsOnBrutal() {
        MeloDesign.active = MeloDesign.BRUTAL
        assertTrue(MeloDesign.brutal)
        assertFalse(MeloDesign.material)
        MeloDesign.active = MeloDesign.MATERIAL
        assertFalse(MeloDesign.brutal)
        MeloDesign.active = MeloDesign.MELO
        assertFalse(MeloDesign.brutal)
    }

    @Test fun everyCornerIsSquare() {
        for (corner in listOf(2.dp, 8.dp, 14.dp, 26.dp, 48.dp, 100.dp)) {
            assertEquals(0.dp, BrutalTokens.snap(corner))
            assertEquals(RoundedCornerShape(0.dp), BrutalTokens.shape(corner))
        }
    }

    @Test fun meloCornersFollowTheBrutalScaleWhileItIsOn() {
        MeloDesign.active = MeloDesign.BRUTAL
        assertEquals(0.dp, meloCorner(18.dp))
        assertEquals(0.dp, MeloLayout.CornerMenu)
    }

    @Test fun brutalKeepsMelosMotionAndHasItsOwnFont() {
        MeloDesign.active = MeloDesign.MELO
        val melo = listOf(MeloMotion.Fast, MeloMotion.Standard, MeloMotion.Emphasised, MeloMotion.Slow)
        val meloSans = MeloSans
        MeloDesign.active = MeloDesign.BRUTAL
        assertEquals(melo, listOf(MeloMotion.Fast, MeloMotion.Standard, MeloMotion.Emphasised, MeloMotion.Slow))
        assertSame(BrutalFlex, MeloSans)
        MeloDesign.active = MeloDesign.MELO
        assertSame(meloSans, MeloSans)
    }

    @Test fun switchingBackToMeloRestoresEveryToken() {
        MeloDesign.active = MeloDesign.MELO
        val before = listOf(MeloLayout.CornerCard, MeloLayout.CornerMenu, MeloLayout.CornerSheet, MeloLayout.ArtworkShape, meloCorner(18.dp))
        MeloDesign.active = MeloDesign.BRUTAL
        MeloDesign.active = MeloDesign.MELO
        val after = listOf(MeloLayout.CornerCard, MeloLayout.CornerMenu, MeloLayout.CornerSheet, MeloLayout.ArtworkShape, meloCorner(18.dp))
        assertEquals(before, after)
    }

    @Test fun lightIsPaperAndDarkIsNight() {
        assertTrue(brutalColorScheme(dark = false).background.luminance() > 0.5f)
        assertTrue(brutalColorScheme(dark = true).background.luminance() < 0.5f)
        // The ink is the outline, so borders and shadows read on either page.
        assertEquals(brutalColorScheme(dark = false).onSurface, brutalColorScheme(dark = false).outline)
        assertEquals(brutalColorScheme(dark = true).onSurface, brutalColorScheme(dark = true).outline)
    }

    @Test fun wordsReadOnEverySurfaceInLightAndDark() {
        for (dark in listOf(false, true)) {
            val s = brutalColorScheme(dark)
            val pairs = mapOf(
                "onBackground" to (s.onBackground to s.background),
                "onSurface" to (s.onSurface to s.surface),
                "onSurfaceVariant" to (s.onSurfaceVariant to s.surface),
                "onSurfaceContainer" to (s.onSurface to s.surfaceContainer),
                "onPrimary" to (s.onPrimary to s.primary),
                "onPrimaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
                "onSecondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
                "onTertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
                "onError" to (s.onError to s.error),
                "primaryOnPage" to (s.primary to s.background),
                "onErrorContainer" to (s.onErrorContainer to s.errorContainer),
                "redOnCell" to (s.error to s.surfaceContainer),
                "redOnPage" to (s.error to s.background),
                "secondOnCell" to (s.onSurfaceVariant to s.surfaceContainer),
                "secondOnSunk" to (s.onSurfaceVariant to s.surfaceVariant),
                "inkOnSunk" to (s.onSurface to s.surfaceVariant),
            )
            for ((name, pair) in pairs) {
                val ratio = contrast(pair.first, pair.second)
                assertTrue("$name in ${if (dark) "dark" else "light"}: $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test fun everyTabColourReadsWithInkByDayAndAsWordsAtNight() {
        for (tab in listOf(BrutalPalette.Coral, BrutalPalette.Sky, BrutalPalette.Lime, BrutalPalette.Lilac, BrutalPalette.Yellow)) {
            assertTrue(contrast(BrutalPalette.Ink, tab) >= 4.5f)
            assertTrue(contrast(tab, BrutalPalette.NightPaper) >= 4.5f)
        }
    }

    @Test fun thePlayerIsYellowByDayAndDarkAtNight() {
        assertEquals(BrutalPalette.Yellow, brutalPlayerScheme(dark = false).primaryContainer)
        assertEquals(BrutalPalette.NightPaper, brutalPlayerScheme(dark = true).primaryContainer)
        for (dark in listOf(false, true)) {
            val player = brutalPlayerScheme(dark)
            assertTrue(contrast(player.onPrimaryContainer, player.primaryContainer) >= 4.5f)
            assertTrue(contrast(player.tertiaryFixedDim, player.onTertiaryFixed) >= 4.5f)
            assertTrue(contrast(player.onSurface, player.surfaceContainer) >= 4.5f)
        }
        val mini = brutalMiniPlayerScheme()
        assertEquals(BrutalPalette.Yellow, mini.surface)
        assertTrue(contrast(mini.onSurface, mini.surface) >= 4.5f)
        assertTrue(contrast(mini.onSurfaceVariant, mini.surface) >= 4.5f)
    }

    @Test fun inkIsChosenForTheFillUnderIt() {
        assertEquals(BrutalPalette.Ink, brutalContentOn(BrutalPalette.Yellow))
        assertEquals(BrutalPalette.Ink, brutalContentOn(Color.Transparent))
        assertEquals(BrutalPalette.NightInk, brutalContentOn(BrutalPalette.NightRaised))
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }
}
