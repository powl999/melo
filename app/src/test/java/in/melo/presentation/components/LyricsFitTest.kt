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
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.LYRICS_SPACINGS
import `in`.melo.data.preferences.LYRICS_SPACING_WIDE
import `in`.melo.data.preferences.LyricsRoom
import `in`.melo.data.preferences.OldLyricsBlur
import `in`.melo.data.preferences.lockLyricsScale
import `in`.melo.data.preferences.lyricsTextStep
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsFitTest {
    private val lines = listOf(
        SyncedLine(0, ""), SyncedLine(5_000, "one"), SyncedLine(9_000, "two"), SyncedLine(10_000, "three"),
        SyncedLine(13_000, " "), SyncedLine(14_000, "four"), SyncedLine(20_000, "five"),
    )

    /** A song at [at], with lyrics off by [offset]. */
    private inner class Song(var at: Long = 0L, var offset: Int = 0) {
        val tap = LyricTapTiming(lines, { at }, { offset }, { offset = it })
    }

    @Test fun sizesGoInTensWithinTheirBounds() {
        assertEquals(100, lyricsTextStep(104f))
        assertEquals(110, lyricsTextStep(106f))
        assertEquals(80, lyricsTextStep(10f))
        assertEquals(160, lyricsTextStep(900f))
        assertEquals(100, lyricsTextStep(Float.NaN))
        assertEquals(7, LyricsTextStops)
    }

    @Test fun aPinchStartsFromTheSizeItFound() {
        assertEquals(120, pinchedLyricsText(120, 1f))
        assertEquals(150, pinchedLyricsText(120, 1.25f))
        assertEquals(80, pinchedLyricsText(120, 0.3f))
        assertEquals(160, pinchedLyricsText(120, 3f))
    }

    @Test fun theLockScreenKeepsRoomForTheClock() {
        assertEquals(0.8f, lockLyricsScale(80), 0f)
        assertEquals(1.2f, lockLyricsScale(120), 0f)
        assertEquals(1.2f, lockLyricsScale(160), 0f)
    }

    @Test fun spacingGrowsFromCloseToWideAndNormalIsAsItWas() {
        val rooms = LYRICS_SPACINGS.map(LyricsRoom::of)
        assertEquals(rooms.sortedBy { it.lineHeight }, rooms)
        assertEquals(rooms.sortedBy { it.timed }, rooms)
        val normal = LyricsRoom.of("anything else")
        assertEquals(listOf(1f, 2f, 16f, 8f), listOf(normal.lineHeight, normal.timed, normal.plain, normal.plainBlock))
    }

    @Test fun theSettingsAreKeptAndBadOnesPutRight() {
        val chosen = AppSettings(lyricsTextScale = 140, lyricsSpacing = LYRICS_SPACING_WIDE, lyricsBlur = false, lyricsBlurStrength = 4f)
        assertEquals(chosen, AppSettings.fromJson(JSONObject(chosen.toJson().toString())))
        val old = AppSettings.fromJson(AppSettings().toJson().apply { listOf("lyricsTextScale", "lyricsSpacing", "lyricsBlur", "lyricsBlurStrength").forEach(::remove) })
        assertEquals(AppSettings().lyricsTextScale, old.lyricsTextScale)
        assertEquals(AppSettings(), old)
        val odd = AppSettings.fromJson(AppSettings().toJson().put("lyricsTextScale", 1234).put("lyricsSpacing", "huge").put("lyricsBlurStrength", 99))
        assertEquals(160, odd.lyricsTextScale)
        assertEquals(AppSettings().lyricsSpacing, odd.lyricsSpacing)
        assertEquals(10f, odd.lyricsBlurStrength, 0f)
    }

    @Test fun theOldBlurMovesOver() {
        val moved = OldLyricsBlur.into(AppSettings(), enabled = false, strength = 4.5f)
        assertFalse(moved.lyricsBlur)
        assertEquals(4.5f, moved.lyricsBlurStrength, 0f)
        assertEquals(AppSettings(), OldLyricsBlur.into(AppSettings(), null, null))
        assertEquals(AppSettings().lyricsBlurStrength, OldLyricsBlur.into(AppSettings(), true, Float.NaN).lyricsBlurStrength, 0f)
        assertTrue(OldLyricsBlur.holds("animated_lyrics_blur_strength"))
        assertFalse(OldLyricsBlur.holds("lyrics_alignment"))
    }

    @Test fun theLineWaitedForHasWordsAndIsStillToCome() {
        assertEquals(1, tapTarget(lines, 0L, 4_000L))
        assertEquals(5, tapTarget(lines, 10_000L, 2_500L))
        assertEquals(-1, tapTarget(lines, 19_000L, 4_000L))
    }

    @Test fun theMiddleTapDecides() {
        assertEquals(-600, settledOffset(listOf(-2_400, -604, -596)))
        assertEquals(300, settledOffset(listOf(301, 250, 900)))
    }

    @Test fun threeTapsSetTheTimingAndUndoPutsItBack() {
        val song = Song(offset = 200)
        song.tap.start()
        assertEquals("one", song.tap.targetText)
        // Every line is sung 700 ms after the lyrics' own time for it.
        song.at = 5_700; song.tap.tap()
        assertEquals(2, song.tap.left)
        assertEquals("two", song.tap.targetText)
        song.at = 9_720; song.tap.tap()
        assertEquals("four", song.tap.targetText)
        assertEquals(200, song.offset)
        song.at = 14_690; song.tap.tap()
        assertEquals(-700, song.offset)
        assertFalse(song.tap.running)
        assertNotNull(song.tap.done)
        song.tap.undo()
        assertEquals(200, song.offset)
        assertNull(song.tap.done)
    }

    @Test fun aTapCountsFromWhenTheFingerCameDown() {
        val song = Song()
        song.tap.start()
        song.at = 5_090; song.tap.tap(agoMs = 90)
        assertEquals(listOf(0), song.tap.taps)
    }

    @Test fun movingTheTimingByHandTakesTheMessageAway() {
        val song = Song()
        song.tap.start()
        listOf(5_100L, 9_100L, 14_100L).forEach { song.at = it; song.tap.tap() }
        assertEquals(-100, song.offset)
        assertNotNull(song.tap.done)
        song.offset += 500
        assertNull(song.tap.done)
    }

    @Test fun aMissedLineIsLetGoAndASeekBackIsFollowed() {
        val song = Song()
        song.tap.start()
        song.at = 12_000; song.tap.follow()
        assertEquals("one", song.tap.targetText)
        song.at = 13_500; song.tap.follow()
        assertEquals("five", song.tap.targetText)
        song.at = 0; song.tap.follow()
        assertEquals("one", song.tap.targetText)
    }

    @Test fun nothingIsTimedWhilePausedOrWithoutTiming() {
        val song = Song()
        song.tap.paused = true
        song.tap.start()
        assertFalse(song.tap.running)
        val none = LyricTapTiming(emptyList(), { 0L }, { 0 }, { error("moved") })
        none.start(); none.tap()
        assertFalse(none.running)
        assertFalse(none.hasTiming)
    }
}
