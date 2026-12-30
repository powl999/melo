/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.data.model.SyncedLine
import `in`.melo.data.model.SyncedWord
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.QuickThemes
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** What moves rests when it can, and moves alike on every screen speed. */
class CalmFramesTest {
    private val lines = listOf(
        SyncedLine(5_000, "one two", listOf(SyncedWord(5_000, "one"), SyncedWord(5_400, "two"))),
        SyncedLine(20_000, "a plain line"),
        SyncedLine(30_000, ""),
        SyncedLine(40_000, "the last line"),
    )
    private val swept = lines.mapIndexed { i, line -> SweptLine.of(line, lines.getOrNull(i + 1)?.time ?: Int.MAX_VALUE) }
    private val pace = listPace(lines, swept, 500)

    @Test fun theLyricsRestBetweenLinesAndWakeForTheNext() {
        assertEquals(4_500L, pace.restMs(0))
        assertEquals(0L, pace.restMs(4_500))
        assertEquals(0L, pace.restMs(5_500))
        val settled = swept[0].animatesUntilMs
        assertEquals(0L, pace.restMs(settled))
        assertEquals(19_500 - (settled + 1), pace.restMs(settled + 1))
        // A line timed as a whole has nothing to sweep once it has lit.
        assertEquals(9_499L, pace.restMs(20_001))
        assertEquals(Long.MAX_VALUE, pace.restMs(40_001))
    }

    @Test fun windowsThatMeetAreOne() {
        val windows = LyricWindows(listOf(10L..20L, 15L..30L, 31L..40L, 60L..50L, 2L..3L))
        assertEquals(2L, windows.restMs(0))
        assertEquals(6L, windows.restMs(4))
        assertEquals(0L, windows.restMs(35))
        assertEquals(Long.MAX_VALUE, windows.restMs(41))
    }

    @Test fun aRestIsAsLongAsTheSpeedMakesIt() {
        assertEquals(1_000L, realRestMs(1_000, 1f))
        assertEquals(500L, realRestMs(1_000, 2f))
        assertEquals(60_000L, realRestMs(Long.MAX_VALUE, 1f))
        assertEquals(10_250L, carriedPosition(10_000, 500_000_000, 0.5f))
    }

    @Test fun theStripStepsABreakByThePixelAndSweepsWordsOnEveryFrame() {
        val song = StripSong(lines)
        // The intro: 5 s across 100 px.
        assertEquals(50L, song.restMs(0, 60_000, 100f))
        // The last step ends where the first line starts.
        assertEquals(10L, song.restMs(4_990, 60_000, 100f))
        assertEquals(0L, song.restMs(5_100, 60_000, 100f))
        assertEquals(10_000L, song.restMs(10_000, 60_000, 100f))
        // A plain line rests, unless it is too long for the strip and crosses it.
        assertEquals(9_000L, song.restMs(21_000, 60_000, 100f))
        song.crossing = 1
        assertEquals(0L, song.restMs(21_000, 60_000, 100f))
    }

    @Test fun theBarMovesByWholePixels() {
        assertEquals(0.5f, wholePixels(0.5004f, 900f), 1e-6f)
        assertEquals(0.5004f, wholePixels(0.5004f, 0f), 0f)
        val stops = (0..1_000).map { wholePixels(0.4f + it / 1_000f * 0.01f, 1_000f) }.distinct()
        assertEquals(11, stops.size)
    }

    @Test fun thePulseFollowsTheBeatAlikeAtEverySpeed() {
        val left = listOf(60, 90, 120).map { hz -> (1.0 - phasePull(1_000_000_000L / hz)).pow(hz.toDouble()) }
        assertEquals(left[0], left[1], 1e-4)
        assertEquals(left[0], left[2], 1e-4)
        assertEquals(0.06, phasePull(16_666_667), 1e-6)
    }

    @Test fun theBackgroundSlowsDownAndRests() {
        assertEquals(1f, ambientPace(0), 0f)
        assertEquals(1f, ambientPace(3_000), 0f)
        assertTrue(ambientPace(4_500) in 0.1f..0.9f)
        assertEquals(0f, ambientPace(6_000), 0f)
    }

    @Test fun theNewSettingsAreKeptAndOldBackupsStillLoad() {
        val chosen = AppSettings(ambientMotion = AppSettings.AMBIENT_MOVING, screenSpeed = AppSettings.SCREEN_SPEED_90)
        assertEquals(chosen, AppSettings.fromJson(JSONObject(chosen.toJson().toString())))
        val old = AppSettings().toJson().apply { remove("ambientMotion"); remove("screenSpeed") }
        assertEquals(AppSettings(), AppSettings.fromJson(JSONObject(old.toString())))
        val odd = AppSettings().toJson().put("ambientMotion", "x").put("screenSpeed", "500")
        assertEquals(AppSettings(), AppSettings.fromJson(JSONObject(odd.toString())))
    }

    @Test fun neitherSettingTurnsAQuickThemeIntoCustom() {
        val plain = AppSettings()
        val changed = plain.copy(ambientMotion = AppSettings.AMBIENT_MOVING, screenSpeed = AppSettings.SCREEN_SPEED_60)
        assertEquals(QuickThemes.matching(plain), QuickThemes.matching(changed))
    }
}
