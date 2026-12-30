/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import `in`.melo.data.model.SyncedLine
import `in`.melo.data.preferences.AppSettings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockScreenLookTest {
    private val designs = listOf(AppSettings.DESIGN_APPLE, AppSettings.DESIGN_MATERIAL, AppSettings.DESIGN_BRUTAL, AppSettings().designSystem)

    @Test fun itIsOffUntilTurnedOn() = assertFalse(AppSettings().lockScreen)

    @Test fun eachAppThemeHasAFaceOfItsOwn() {
        assertEquals(LockFace.QUIET, LockScreenLook.of(AppSettings(designSystem = AppSettings.DESIGN_APPLE)).face)
        assertEquals(LockFace.MATERIAL, LockScreenLook.of(AppSettings(designSystem = AppSettings.DESIGN_MATERIAL)).face)
        assertEquals(LockFace.POSTER, LockScreenLook.of(AppSettings(designSystem = AppSettings.DESIGN_BRUTAL)).face)
        assertEquals(LockFace.COVER, LockScreenLook.faceFor("anything else"))
    }

    @Test fun aChosenFaceStaysWhateverTheAppWears() = LockFace.entries.forEach { face ->
        designs.forEach { assertEquals(face, LockScreenLook.of(AppSettings(designSystem = it, lockScreenFace = face.key)).face) }
    }

    @Test fun aFaceNeverTakesAnOptionItDoesNotOffer() = LockFace.entries.forEach { face ->
        val look = LockScreenLook.of(AppSettings(
            lockScreenFace = face.key, lockScreenClockColour = "song", lockScreenArt = "full", lockScreenAnimated = true,
        ))
        val options = LockScreenLook.optionsOf(face)
        assertEquals(LockOption.CLOCK_COLOUR in options, look.clockColour == LockClockColour.SONG)
        assertEquals(LockOption.ART in options, look.art == LockArt.FULL)
        assertEquals(LockOption.ANIMATED in options, look.animated)
    }

    @Test fun hidingTheSongAlsoStopsItsMovingCover() =
        assertFalse(LockScreenLook.of(AppSettings(lockScreenFace = "cover", lockScreenHideDetails = true)).animated)

    @Test fun unknownChoicesFallBack() {
        val look = LockScreenLook.of(AppSettings(lockScreenClock = "x", lockScreenClockFont = "x", lockScreenArt = "x", lockScreenLeft = "x", lockScreenRight = "x"))
        assertEquals(LockClockFont.FACE, look.clockFont)
        assertEquals(LockShortcut.TORCH, look.left)
        assertEquals(LockShortcut.OPEN, look.right)
    }

    @Test fun everyChoiceIsSavedAndRestored() {
        val chosen = AppSettings(
            lockScreen = true, lockScreenWhenPaused = true, lockScreenFace = "night", lockScreenClock = "stacked", lockScreenClockFont = "dots",
            lockScreenClockColour = "song", lockScreenDate = false, lockScreenArt = "square", lockScreenAnimated = false, lockScreenLeft = "like",
            lockScreenRight = "camera", lockScreenHideDetails = true, lockScreenKeepOn = true,
        )
        assertEquals(chosen, AppSettings.fromJson(JSONObject(chosen.toJson().toString())))
    }

    @Test fun theSungLineFollowsTheSongAndItsShift() {
        val lines = LockLines("a", listOf(SyncedLine(1_000, "one"), SyncedLine(3_000, "two")), offsetMs = 500)
        assertEquals(-1, lines.indexAt(0))
        assertEquals(0, lines.indexAt(500))
        assertEquals(1, lines.indexAt(2_500))
        assertEquals(500L, lines.waitAt(2_000, 1f))
        assertEquals(250L, lines.waitAt(2_000, 2f))
        assertTrue(lines.waitAt(9_000, 1f) in 40L..1_000L)
    }
}
