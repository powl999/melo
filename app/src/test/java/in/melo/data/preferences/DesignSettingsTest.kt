/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which appearance settings show under each Quick theme, and that hiding one keeps its value. */
class DesignSettingsTest {
    private fun under(theme: QuickTheme) = QuickThemes.apply(AppSettings(), theme).designSystem

    @Test fun melosOwnSettingsAreHiddenUnderGoogle() {
        for (setting in DesignOnlySetting.entries) {
            assertFalse(setting.name, DesignSettings.shows(setting, under(QuickTheme.GOOGLE)))
        }
    }

    @Test fun meloShowsEverySettingAndAppleAllButTheColourWash() {
        for (setting in DesignOnlySetting.entries) {
            assertTrue(setting.name, DesignSettings.shows(setting, under(QuickTheme.MELO)))
            assertEquals(setting.name, setting != DesignOnlySetting.AMBIENT_BACKGROUND, DesignSettings.shows(setting, under(QuickTheme.APPLE)))
        }
    }

    @Test fun appleDrawsASavedGlowFlatAndTheOthersDrawWhatIsSaved() {
        assertEquals(listOf(AppSettings.PROGRESS_PLAIN, AppSettings.PROGRESS_WAVE), DesignSettings.progressStyles(AppSettings.DESIGN_APPLE))
        assertEquals(AppSettings.PROGRESS_PLAIN, DesignSettings.drawnProgressStyle(AppSettings.PROGRESS_GLOW, AppSettings.DESIGN_APPLE))
        assertEquals(AppSettings.PROGRESS_WAVE, DesignSettings.drawnProgressStyle(AppSettings.PROGRESS_WAVE, AppSettings.DESIGN_APPLE))
        for (design in AppSettings.DESIGNS - AppSettings.DESIGN_APPLE) {
            assertEquals(AppSettings.PROGRESS_GLOW, DesignSettings.drawnProgressStyle(AppSettings.PROGRESS_GLOW, design))
        }
    }

    @Test fun googleOffersWavyAndFlatProgressOnly() {
        assertEquals(
            listOf(AppSettings.PROGRESS_PLAIN, AppSettings.PROGRESS_WAVE),
            DesignSettings.progressStyles(under(QuickTheme.GOOGLE)),
        )
        assertEquals(3, DesignSettings.progressStyles(under(QuickTheme.MELO)).size)
    }

    @Test fun aSavedGlowReadsAsFlatUnderGoogleAndAsGlowElsewhere() {
        assertEquals(AppSettings.PROGRESS_PLAIN, DesignSettings.shownProgressStyle(AppSettings.PROGRESS_GLOW, AppSettings.DESIGN_MATERIAL))
        assertEquals(AppSettings.PROGRESS_GLOW, DesignSettings.shownProgressStyle(AppSettings.PROGRESS_GLOW, AppSettings.DESIGN_MELO))
        assertEquals(AppSettings.PROGRESS_WAVE, DesignSettings.shownProgressStyle(AppSettings.PROGRESS_WAVE, AppSettings.DESIGN_MATERIAL))
    }

    @Test fun brutalistOffersNoVibrant() {
        assertEquals(
            listOf(AppSettings.THEME_SYSTEM, AppSettings.THEME_LIGHT, AppSettings.THEME_DARK),
            DesignSettings.themeModes(under(QuickTheme.NEO_BRUTALISM)),
        )
        for (theme in listOf(QuickTheme.MELO, QuickTheme.APPLE, QuickTheme.GOOGLE)) {
            assertTrue(theme.name, AppSettings.THEME_VIBRANT in DesignSettings.themeModes(under(theme)))
        }
    }

    @Test fun aSavedVibrantReadsAsDarkUnderBrutalistAndIsKeptElsewhere() {
        assertEquals(AppSettings.THEME_DARK, DesignSettings.shownThemeMode(AppSettings.THEME_VIBRANT, AppSettings.DESIGN_BRUTAL))
        assertEquals(AppSettings.THEME_VIBRANT, DesignSettings.shownThemeMode(AppSettings.THEME_VIBRANT, AppSettings.DESIGN_MELO))
        assertEquals(AppSettings.THEME_VIBRANT, DesignSettings.shownThemeMode(AppSettings.THEME_VIBRANT, AppSettings.DESIGN_MATERIAL))
    }

    @Test fun anUnknownThemeModeIsLeftUnmarked() {
        val shown = DesignSettings.shownThemeMode("sepia", AppSettings.DESIGN_MELO)
        assertFalse(shown in DesignSettings.themeModes(AppSettings.DESIGN_MELO))
    }

    @Test fun speedDialTilesAreDrawnPlainUnderGoogleOnly() {
        assertEquals(AppSettings.DIAL_TILE_STYLE_PLAIN, DesignSettings.drawnDialTileStyle(AppSettings.DIAL_TILE_STYLE_GLASS, AppSettings.DESIGN_MATERIAL))
        assertEquals(AppSettings.DIAL_TILE_STYLE_GLASS, DesignSettings.drawnDialTileStyle(AppSettings.DIAL_TILE_STYLE_GLASS, AppSettings.DESIGN_MELO))
    }

    @Test fun hiddenSettingsKeepTheirValuesThroughGoogleAndBack() {
        val custom = AppSettings(
            surfaceStyle = "frost",
            ambientBackground = true,
            playerProgressStyle = AppSettings.PROGRESS_GLOW,
            homeDialTileStyle = AppSettings.DIAL_TILE_STYLE_GLASS,
        )
        // Turning Material on and off again touches the design switch alone.
        val back = custom.copy(designSystem = AppSettings.DESIGN_MATERIAL).copy(designSystem = AppSettings.DESIGN_MELO)
        assertEquals(custom, back)
        // Reading a hidden value for display never rewrites it.
        DesignSettings.shownProgressStyle(custom.playerProgressStyle, AppSettings.DESIGN_MATERIAL)
        DesignSettings.drawnDialTileStyle(custom.homeDialTileStyle, AppSettings.DESIGN_MATERIAL)
        assertEquals(AppSettings.PROGRESS_GLOW, custom.playerProgressStyle)
        assertEquals(AppSettings.DIAL_TILE_STYLE_GLASS, custom.homeDialTileStyle)
    }

    @Test fun neoBrutalismHidesGlassAndKeepsTheBars() {
        val brutal = under(QuickTheme.NEO_BRUTALISM)
        for (setting in DesignOnlySetting.entries) {
            val kept = setting == DesignOnlySetting.FOLD_MINI_PLAYER
            assertEquals(setting.name, kept, DesignSettings.shows(setting, brutal))
        }
    }

    @Test fun neoBrutalismDrawsOneSeekBarAndPlainTiles() {
        assertEquals(listOf(AppSettings.PROGRESS_PLAIN), DesignSettings.progressStyles(AppSettings.DESIGN_BRUTAL))
        assertEquals(AppSettings.PROGRESS_PLAIN, DesignSettings.shownProgressStyle(AppSettings.PROGRESS_WAVE, AppSettings.DESIGN_BRUTAL))
        assertEquals(AppSettings.DIAL_TILE_STYLE_PLAIN, DesignSettings.drawnDialTileStyle(AppSettings.DIAL_TILE_STYLE_GLASS, AppSettings.DESIGN_BRUTAL))
    }

    @Test fun neoBrutalismAndAppleHideThePlayerColours() {
        assertFalse(DesignSettings.showsPlayerColours(AppSettings.DESIGN_APPLE))
        assertFalse(DesignSettings.showsPlayerColours(AppSettings.DESIGN_BRUTAL))
        assertTrue(DesignSettings.showsPlayerColours(AppSettings.DESIGN_MELO))
        assertTrue(DesignSettings.showsPlayerColours(AppSettings.DESIGN_MATERIAL))
    }

    @Test fun hiddenSettingsKeepTheirValuesThroughNeoBrutalismAndBack() {
        val custom = AppSettings(surfaceStyle = "frost", playerArtworkGradient = true, playerProgressStyle = AppSettings.PROGRESS_GLOW)
        val back = custom.copy(designSystem = AppSettings.DESIGN_BRUTAL).copy(designSystem = AppSettings.DESIGN_MELO)
        assertEquals(custom, back)
    }

    @Test fun eachLookShowsItsOwnPlayerRows() {
        val today = setOf(PlayerRow.PLAYER_THEME, PlayerRow.ALBUM_PALETTE, PlayerRow.ARTWORK_GRADIENT, PlayerRow.BACKDROP, PlayerRow.FULL_COVER)
        assertEquals(today, DesignSettings.playerRows(under(QuickTheme.MELO)))
        assertEquals(setOf(PlayerRow.FULL_COVER), DesignSettings.playerRows(under(QuickTheme.APPLE)))
        assertEquals(setOf(PlayerRow.COVER_COLOURS, PlayerRow.FULL_COVER), DesignSettings.playerRows(under(QuickTheme.NEO_BRUTALISM)))
        assertEquals(
            setOf(PlayerRow.COVER_COLOURS, PlayerRow.ALBUM_PALETTE, PlayerRow.FULL_COVER),
            DesignSettings.playerRows(under(QuickTheme.GOOGLE)),
        )
        // Outside Google, the rows about colour are exactly the ones the older rule shows.
        for (theme in listOf(QuickTheme.MELO, QuickTheme.APPLE, QuickTheme.NEO_BRUTALISM)) {
            val rows = DesignSettings.playerRows(under(theme))
            assertEquals(theme.name, DesignSettings.showsPlayerColours(under(theme)), PlayerRow.PLAYER_THEME in rows)
            assertEquals(theme.name, theme == QuickTheme.NEO_BRUTALISM, PlayerRow.COVER_COLOURS in rows)
        }
    }
}
