/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import `in`.melo.data.preferences.AppSettings

/** The lock screen player's looks. Each is a layout of its own, not a recolour of another. */
internal enum class LockFace(val key: String) {
    /** The cover to the edges of the screen, with the controls on a card below. */
    COVER("cover"),

    /** One calm shade of the cover, a square picture and plain controls. */
    QUIET("quiet"),

    /** The song's own Material colours, in Google's shapes. */
    MATERIAL("material"),

    /** A flat printed page: thick lines, hard shadows, heavy type. */
    POSTER("poster"),

    /** The line being sung, large. */
    LYRICS("lyrics"),

    /** Black, a big clock and very little else. */
    NIGHT("night"),
}

internal enum class LockClock(val key: String) { LARGE("large"), STACKED("stacked"), COMPACT("compact"), OFF("off") }

internal enum class LockClockFont(val key: String) { FACE("face"), ROUND("round"), WIDE("wide"), DOTS("dots") }

internal enum class LockClockColour(val key: String) { PLAIN("plain"), SONG("song") }

internal enum class LockArt(val key: String) { FULL("full"), SQUARE("square") }

/** What the two corner buttons can do. */
internal enum class LockShortcut(val key: String) {
    NONE("none"), TORCH("torch"), CAMERA("camera"), OPEN("open"), LIKE("like"), LYRICS("lyrics"), SHUFFLE("shuffle"), REPEAT("repeat"),
}

/** The options a face can honour; Settings shows only these. */
internal enum class LockOption { CLOCK_COLOUR, ART, ANIMATED }

/** How the lock screen player is drawn, worked out once from the settings. */
internal data class LockScreenLook(
    val face: LockFace,
    val clock: LockClock,
    val clockFont: LockClockFont,
    val clockColour: LockClockColour,
    val showDate: Boolean,
    val art: LockArt,
    val animated: Boolean,
    val left: LockShortcut,
    val right: LockShortcut,
    val hideDetails: Boolean,
) {
    companion object {
        /** The value that leaves a choice to the app's theme, or to the face. */
        const val AUTO = "auto"

        fun of(settings: AppSettings): LockScreenLook {
            val face = LockFace.entries.firstOrNull { it.key == settings.lockScreenFace } ?: faceFor(settings.designSystem)
            val options = optionsOf(face)
            return LockScreenLook(
                face = face,
                clock = LockClock.entries.firstOrNull { it.key == settings.lockScreenClock } ?: ownClock(face),
                clockFont = LockClockFont.entries.firstOrNull { it.key == settings.lockScreenClockFont } ?: LockClockFont.FACE,
                clockColour = LockClockColour.entries.firstOrNull { it.key == settings.lockScreenClockColour }
                    ?.takeIf { LockOption.CLOCK_COLOUR in options } ?: LockClockColour.PLAIN,
                showDate = settings.lockScreenDate,
                art = LockArt.entries.firstOrNull { it.key == settings.lockScreenArt }
                    ?.takeIf { LockOption.ART in options } ?: ownArt(face),
                animated = settings.lockScreenAnimated && LockOption.ANIMATED in options && !settings.lockScreenHideDetails,
                left = shortcut(settings.lockScreenLeft, LockShortcut.TORCH),
                right = shortcut(settings.lockScreenRight, LockShortcut.OPEN),
                hideDetails = settings.lockScreenHideDetails,
            )
        }

        /** The face that belongs to each of the app's looks. */
        fun faceFor(design: String): LockFace = when (design) {
            AppSettings.DESIGN_APPLE -> LockFace.QUIET
            AppSettings.DESIGN_MATERIAL -> LockFace.MATERIAL
            AppSettings.DESIGN_BRUTAL -> LockFace.POSTER
            else -> LockFace.COVER
        }

        fun optionsOf(face: LockFace): Set<LockOption> = when (face) {
            LockFace.COVER, LockFace.QUIET -> setOf(LockOption.CLOCK_COLOUR, LockOption.ART, LockOption.ANIMATED)
            // These two set their clock in the page's own colours.
            LockFace.MATERIAL, LockFace.POSTER -> setOf(LockOption.ANIMATED)
            LockFace.LYRICS, LockFace.NIGHT -> setOf(LockOption.CLOCK_COLOUR)
        }

        fun ownClock(face: LockFace): LockClock = when (face) {
            LockFace.COVER, LockFace.QUIET, LockFace.POSTER -> LockClock.LARGE
            LockFace.MATERIAL, LockFace.NIGHT -> LockClock.STACKED
            LockFace.LYRICS -> LockClock.COMPACT
        }

        private fun ownArt(face: LockFace): LockArt = if (face == LockFace.COVER) LockArt.FULL else LockArt.SQUARE

        private fun shortcut(key: String, own: LockShortcut) = LockShortcut.entries.firstOrNull { it.key == key } ?: own
    }
}
