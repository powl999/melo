/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLookTest {
    private val designs = listOf(AppSettings.DESIGN_MELO, AppSettings.DESIGN_APPLE, AppSettings.DESIGN_BRUTAL, AppSettings.DESIGN_MATERIAL)

    @Test fun meloKeepsItsBackdropRules() {
        for (gradient in listOf(true, false)) for (mesh in listOf(true, false)) for (theme in listOf(ThemePreference.GLOBAL, ThemePreference.ALBUM_ART)) {
            val chosen = if (mesh) PlayerBackdrop.MESH else PlayerBackdrop.BLEND
            val look = PlayerLook.of(AppSettings(
                playerArtworkGradient = gradient, playerTheme = theme,
                playerBackdropStyle = if (mesh) AppSettings.BACKDROP_MESH else AppSettings.BACKDROP_BLEND,
            ))
            assertEquals(if (gradient) chosen else PlayerBackdrop.NONE, look.backdrop)
            // The queue draws the cover with the player's own backdrop off too.
            assertEquals(chosen, look.queueBackdrop)
            assertEquals(gradient, look.forcedDark)
            assertEquals(theme == ThemePreference.ALBUM_ART, look.songColours)
            assertTrue(look.fullCover)
        }
    }

    @Test fun appleIsOneQuietShadeWhateverMelosColourSettingsSay() {
        for (gradient in listOf(true, false)) for (theme in listOf(ThemePreference.GLOBAL, ThemePreference.ALBUM_ART)) {
            for (style in listOf(AppSettings.BACKDROP_BLEND, AppSettings.BACKDROP_MESH)) for (full in listOf(true, false)) {
                val look = PlayerLook.of(AppSettings(
                    designSystem = AppSettings.DESIGN_APPLE, playerArtworkGradient = gradient, playerTheme = theme,
                    playerBackdropStyle = style, fullScreenCoverArt = full,
                ))
                assertEquals(PlayerLook(false, PlayerBackdrop.CALM, PlayerBackdrop.CALM, forcedDark = true, fullCover = full), look)
            }
        }
    }

    @Test fun onlyAppleIsOneQuietShade() {
        for (design in designs - AppSettings.DESIGN_APPLE) {
            val look = PlayerLook.of(AppSettings(designSystem = design))
            assertFalse(design, look.backdrop == PlayerBackdrop.CALM || look.queueBackdrop == PlayerBackdrop.CALM)
        }
    }

    @Test fun neoBrutalismStaysOnPlainPaper() {
        for (song in listOf(true, false)) for (full in listOf(true, false)) {
            val look = PlayerLook.of(AppSettings(designSystem = AppSettings.DESIGN_BRUTAL, brutalPlayerSongColours = song, fullScreenCoverArt = full))
            assertEquals(PlayerLook(song, PlayerBackdrop.NONE, PlayerBackdrop.NONE, forcedDark = false, fullCover = full), look)
        }
    }

    @Test fun neoBrutalismAndTheOtherLooksDoNotReadEachOthersCoverColours() {
        // A theme picked for the player in another look used to colour this one.
        for (theme in listOf(ThemePreference.ALBUM_ART, ThemePreference.GLOBAL)) assertFalse(
            PlayerLook.of(AppSettings(designSystem = AppSettings.DESIGN_BRUTAL, playerTheme = theme)).songColours,
        )
        for (design in designs - AppSettings.DESIGN_BRUTAL) assertEquals(
            PlayerLook.of(AppSettings(designSystem = design)),
            PlayerLook.of(AppSettings(designSystem = design, brutalPlayerSongColours = true)),
        )
    }

    @Test fun neoBrutalismsCoverColoursStartAsTheyWereAndAreSaved() {
        fun first(theme: String) = AppSettings.fromJson(JSONObject().put("playerTheme", theme)).brutalPlayerSongColours
        assertTrue(first(ThemePreference.ALBUM_ART))
        assertFalse(first(ThemePreference.GLOBAL))
        assertFalse(AppSettings.fromJson(JSONObject()).brutalPlayerSongColours)
        val saved = AppSettings(playerTheme = ThemePreference.ALBUM_ART, brutalPlayerSongColours = false)
        assertFalse(AppSettings.fromJson(JSONObject(saved.toJson().toString())).brutalPlayerSongColours)
    }

    @Test fun googleReadsOnlyItsOwnSettings() {
        for (gradient in listOf(true, false)) for (cover in listOf(true, false)) for (song in listOf(true, false)) for (full in listOf(true, false)) {
            val look = PlayerLook.of(AppSettings(
                designSystem = AppSettings.DESIGN_MATERIAL, playerArtworkGradient = gradient, fullScreenCoverArt = cover,
                materialPlayerSongColours = song, materialPlayerFullCover = full,
            ))
            assertEquals(PlayerLook(song, PlayerBackdrop.NONE, PlayerBackdrop.NONE, forcedDark = false, fullCover = full), look)
        }
    }

    @Test fun theGoogleSettingsDoNotTouchTheOtherLooks() {
        for (design in designs - AppSettings.DESIGN_MATERIAL) assertEquals(
            PlayerLook.of(AppSettings(designSystem = design)),
            PlayerLook.of(AppSettings(designSystem = design, materialPlayerSongColours = false, materialPlayerFullCover = true)),
        )
    }

    @Test fun firstReadKeepsCoverColoursForWhoeverHasThemNow() {
        fun first(gradient: Boolean, theme: String) = AppSettings.fromJson(
            JSONObject().put("playerArtworkGradient", gradient).put("playerTheme", theme),
        ).materialPlayerSongColours
        assertTrue(first(true, ThemePreference.GLOBAL))
        assertTrue(first(true, ThemePreference.ALBUM_ART))
        assertTrue(first(false, ThemePreference.ALBUM_ART))
        assertFalse(first(false, ThemePreference.GLOBAL))
        assertTrue(AppSettings.fromJson(JSONObject()).materialPlayerSongColours)
        assertFalse(AppSettings.fromJson(JSONObject()).materialPlayerFullCover)
    }

    @Test fun theGoogleSettingsAreSaved() {
        val saved = AppSettings(playerArtworkGradient = true, materialPlayerSongColours = false, materialPlayerFullCover = true)
        val restored = AppSettings.fromJson(JSONObject(saved.toJson().toString()))
        assertFalse(restored.materialPlayerSongColours)
        assertTrue(restored.materialPlayerFullCover)
    }

    @Test fun theyDoNotMakeAGoogleUserCustom() {
        val v = QuickThemes.values(QuickTheme.GOOGLE)
        val google = AppSettings(
            designSystem = v.designSystem, themeMode = v.themeMode, surfaceStyle = v.surfaceStyle, ambientBackground = v.ambientBackground,
            playerProgressStyle = v.playerProgressStyle, homeDialTileStyle = v.homeDialTileStyle, navBarStyle = v.navBarStyle,
            playerBackdropStyle = v.playerBackdropStyle, materialPlayerSongColours = false, materialPlayerFullCover = true,
        )
        assertEquals(QuickTheme.GOOGLE, QuickThemes.matching(google))
    }

    @Test fun theStatusBarIsHiddenUntilSwitchedOffAndNoQuickThemeChangesThat() {
        assertTrue(AppSettings.fromJson(org.json.JSONObject()).playerHideStatusBar)
        for (hide in listOf(true, false)) for (theme in QuickTheme.entries) {
            val settings = QuickThemes.apply(AppSettings(playerHideStatusBar = hide), theme)
            assertEquals(hide, AppSettings.fromJson(org.json.JSONObject(settings.toJson().toString())).playerHideStatusBar)
        }
    }
}
