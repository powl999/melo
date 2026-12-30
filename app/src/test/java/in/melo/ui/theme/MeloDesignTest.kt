/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import android.os.Build
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.unit.dp
import `in`.melo.data.preferences.AppSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Google theme's Material 3 design switches the shared tokens (motion, corners, type) at
 * run time, and switching back to Melo restores them exactly.
 */
class MeloDesignTest {
    @After fun backToMelo() {
        MeloDesign.active = MeloDesign.MELO
    }

    @Test fun designKeysRoundTripAndUnknownKeysAreMelo() {
        for (design in MeloDesign.entries) assertSame(design, MeloDesign.of(design.key))
        assertSame(MeloDesign.MELO, MeloDesign.of("metro"))
        assertSame(MeloDesign.MELO, MeloDesign.of(AppSettings.DESIGN_MELO))
        assertSame(MeloDesign.MATERIAL, MeloDesign.of(AppSettings.DESIGN_MATERIAL))
    }

    @Test fun melosOwnTokensAreUnchanged() {
        MeloDesign.active = MeloDesign.MELO
        assertFalse(MeloDesign.material)
        assertEquals(150, MeloMotion.Fast)
        assertEquals(220, MeloMotion.Standard)
        assertEquals(320, MeloMotion.Emphasised)
        assertEquals(450, MeloMotion.Slow)
        assertEquals(10.dp, MeloLayout.CornerControl)
        assertEquals(26.dp, MeloLayout.CornerMenu)
        assertNotEquals(GoogleFlex, MeloSans)
    }

    @Test fun materialUsesMaterialDurationsAndEasing() {
        MeloDesign.active = MeloDesign.MATERIAL
        assertTrue(MeloDesign.material)
        assertEquals(MaterialMotion.Short4, MeloMotion.Fast)
        assertEquals(MaterialMotion.Medium2, MeloMotion.Standard)
        assertEquals(MaterialMotion.Long2, MeloMotion.Emphasised)
        assertEquals(MaterialMotion.Long4, MeloMotion.Slow)
        assertSame(MaterialMotion.Emphasized, MeloMotion.Easing)
    }

    @Test fun materialUsesTheMaterialShapeScale() {
        MeloDesign.active = MeloDesign.MATERIAL
        assertEquals(MaterialShapeScale.Medium, MeloLayout.CornerControl)
        assertEquals(MaterialShapeScale.Large, MeloLayout.CornerMenu)
        assertEquals(MaterialShapeScale.ExtraLarge, MeloLayout.CornerSheet)
        assertEquals(GoogleFlex, MeloSans)
    }

    @Test fun switchingBackToMeloRestoresEveryToken() {
        MeloDesign.active = MeloDesign.MELO
        val before = listOf(MeloMotion.Fast, MeloMotion.Standard, MeloLayout.CornerCard, MeloLayout.ArtworkShape, MeloSans)
        MeloDesign.active = MeloDesign.MATERIAL
        MeloDesign.active = MeloDesign.MELO
        val after = listOf(MeloMotion.Fast, MeloMotion.Standard, MeloLayout.CornerCard, MeloLayout.ArtworkShape, MeloSans)
        assertEquals(before, after)
    }

    @Test fun wallpaperColourOnlyFromAndroid12() {
        assertEquals(MaterialColorSource.BASELINE, MaterialColorSource.forSdk(Build.VERSION_CODES.R))
        assertEquals(MaterialColorSource.WALLPAPER, MaterialColorSource.forSdk(Build.VERSION_CODES.S))
        assertEquals(MaterialColorSource.WALLPAPER, MaterialColorSource.forSdk(36))
    }

    @Test fun theBaselineSchemeIsMaterials() {
        assertEquals(darkColorScheme().primary, baselineColorScheme(dark = true).primary)
        assertEquals(lightColorScheme().primary, baselineColorScheme(dark = false).primary)
        assertEquals(lightColorScheme().surfaceContainer, baselineColorScheme(dark = false).surfaceContainer)
    }

    @Test fun theShapeScaleFollowsMaterial3() {
        assertEquals(4.dp, MaterialShapeScale.ExtraSmall)
        assertEquals(8.dp, MaterialShapeScale.Small)
        assertEquals(12.dp, MaterialShapeScale.Medium)
        assertEquals(16.dp, MaterialShapeScale.Large)
        assertEquals(28.dp, MaterialShapeScale.ExtraLarge)
    }

    @Test fun oneOffCornersSnapToTheMaterialScale() {
        assertEquals(12.dp, MaterialShapeScale.snap(14.dp))
        assertEquals(16.dp, MaterialShapeScale.snap(18.dp))
        assertEquals(20.dp, MaterialShapeScale.snap(22.dp))
        assertEquals(28.dp, MaterialShapeScale.snap(26.dp))
        assertEquals(8.dp, MaterialShapeScale.snap(10.dp))
        assertEquals(48.dp, MaterialShapeScale.snap(60.dp))
    }

    @Test fun meloKeepsItsOwnCornersAndGoogleSnapsThem() {
        MeloDesign.active = MeloDesign.MELO
        assertEquals(14.dp, meloCorner(14.dp))
        assertEquals(18.dp, meloCorner(18.dp))
        MeloDesign.active = MeloDesign.MATERIAL
        assertEquals(12.dp, meloCorner(14.dp))
        assertEquals(16.dp, meloCorner(18.dp))
    }
}
