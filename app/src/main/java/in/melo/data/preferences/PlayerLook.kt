/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

/**
 * What is drawn behind the player: nothing but its own colour, the blurred cover, the cover's
 * colours as a mesh, or one muted shade of the cover.
 */
enum class PlayerBackdrop { NONE, BLEND, MESH, CALM }

/**
 * How the player looks, worked out once from the settings and the design, so the mini player,
 * the player, the queue, the lyrics and the Settings previews always agree.
 */
data class PlayerLook(
    /** The player wears the colours of the playing song's cover rather than the app's. */
    val songColours: Boolean,
    /** Behind the player and the lyrics. */
    val backdrop: PlayerBackdrop,
    /**
     * Behind the queue. Melo draws the cover there even with the player's own
     * backdrop off, so it is a choice of its own.
     */
    val queueBackdrop: PlayerBackdrop,
    /** Dark colours whatever the app's theme, for controls that lie on the darkened cover. */
    val forcedDark: Boolean,
    /** The upright phone player runs the cover to the screen's edges. */
    val fullCover: Boolean,
) {
    companion object {
        fun of(settings: AppSettings): PlayerLook = of(settings, settings.designSystem)

        fun of(settings: AppSettings, designSystem: String): PlayerLook {
            val chosen = if (settings.playerBackdropStyle == AppSettings.BACKDROP_MESH) PlayerBackdrop.MESH else PlayerBackdrop.BLEND
            return when (designSystem) {
                AppSettings.DESIGN_MATERIAL -> PlayerLook(
                    songColours = settings.materialPlayerSongColours,
                    backdrop = PlayerBackdrop.NONE,
                    queueBackdrop = PlayerBackdrop.NONE,
                    forcedDark = false,
                    fullCover = settings.materialPlayerFullCover,
                )
                AppSettings.DESIGN_BRUTAL -> PlayerLook(
                    songColours = settings.brutalPlayerSongColours,
                    backdrop = PlayerBackdrop.NONE,
                    queueBackdrop = PlayerBackdrop.NONE,
                    forcedDark = false,
                    fullCover = settings.fullScreenCoverArt,
                )
                // Gradients are Melo's: this look has one quiet shade under the player, its lyrics
                // and its queue, and the controls on it are plain white.
                AppSettings.DESIGN_APPLE -> PlayerLook(
                    songColours = false,
                    backdrop = PlayerBackdrop.CALM,
                    queueBackdrop = PlayerBackdrop.CALM,
                    forcedDark = true,
                    fullCover = settings.fullScreenCoverArt,
                )
                else -> PlayerLook(
                    songColours = settings.playerTheme == ThemePreference.ALBUM_ART,
                    backdrop = if (settings.playerArtworkGradient) chosen else PlayerBackdrop.NONE,
                    queueBackdrop = chosen,
                    forcedDark = settings.playerArtworkGradient,
                    fullCover = settings.fullScreenCoverArt,
                )
            }
        }
    }
}
