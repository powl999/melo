/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.utils

import `in`.melo.data.preferences.AppSettings.Companion.SCREEN_SPEED_60
import `in`.melo.data.preferences.AppSettings.Companion.SCREEN_SPEED_90
import `in`.melo.data.preferences.AppSettings.Companion.SCREEN_SPEED_AUTO
import `in`.melo.data.preferences.AppSettings.Companion.SCREEN_SPEED_HIGHEST
import `in`.melo.presentation.utils.ScreenSpeedStatus.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenRateTest {
    private fun screen(vararg rates: Float, adaptive: Boolean = false, sdk: Int = 34, width: Int = 1080) = ScreenAbility(
        rates.map { ScreenMode(1080, 2344, it) }, ScreenMode(width, 2344, rates.first()), adaptive, sdk,
    )
    private fun asked(screen: ScreenAbility, speed: String, limits: ScreenLimits = ScreenLimits(), inUse: Boolean = true) =
        askedRate(screen, speed, limits, inUse, automaticAsks = true)

    @Test fun automaticLeavesTheSpeedToThePhoneUntilTheTrial() {
        val screen = screen(60f, 90f, 120f)
        assertFalse(AUTOMATIC_ASKS_FOR_FAST_SCREEN)
        assertEquals(NO_RATE, askedRate(screen, SCREEN_SPEED_AUTO, ScreenLimits(), inUse = true), 0f)
        assertEquals(120f, askedRate(screen, SCREEN_SPEED_HIGHEST, ScreenLimits(), inUse = true), 0f)
        assertEquals(90f, askedRate(screen, SCREEN_SPEED_90, ScreenLimits(), inUse = true), 0f)
        // Nothing is asked for, so a low battery pauses nothing.
        assertEquals(Kind.NOT_MEASURED, screenSpeedStatus(screen, SCREEN_SPEED_AUTO, ScreenLimits(batterySaver = true), null).kind)
    }

    @Test fun aSixtyScreenIsLeftAlone() {
        val screen = screen(60f)
        assertEquals(listOf(SCREEN_SPEED_AUTO), screen.choices())
        for (speed in listOf(SCREEN_SPEED_AUTO, SCREEN_SPEED_HIGHEST, SCREEN_SPEED_60)) assertEquals(NO_RATE, asked(screen, speed), 0f)
        assertEquals(ScreenSpeedStatus(Kind.CALM_ONLY, 60), screenSpeedStatus(screen, SCREEN_SPEED_AUTO, ScreenLimits(), null))
    }

    @Test fun ninetyIsOfferedByNameOnlyWhereSomethingIsFaster() {
        assertEquals(listOf(SCREEN_SPEED_AUTO, SCREEN_SPEED_HIGHEST, SCREEN_SPEED_60), screen(60f, 90f).choices())
        assertEquals(listOf(SCREEN_SPEED_AUTO, SCREEN_SPEED_HIGHEST, SCREEN_SPEED_60), screen(60f, 120f).choices())
        assertEquals(
            listOf(SCREEN_SPEED_AUTO, SCREEN_SPEED_HIGHEST, SCREEN_SPEED_90, SCREEN_SPEED_60),
            screen(60f, 72f, 90f, 120f).choices(),
        )
    }

    @Test fun eachChoiceAsksForTheScreensOwnRate() {
        val screen = screen(59.94f, 90f, 144f)
        assertEquals(144f, asked(screen, SCREEN_SPEED_HIGHEST), 0f)
        assertEquals(144f, asked(screen, SCREEN_SPEED_AUTO), 0f)
        assertEquals(90f, asked(screen, SCREEN_SPEED_90), 0f)
        assertEquals(59.94f, asked(screen, SCREEN_SPEED_60), 0f)
    }

    @Test fun aChoiceThisScreenLacksIsAutomatic() {
        assertEquals(SCREEN_SPEED_AUTO, screen(60f, 120f).chosen(SCREEN_SPEED_90))
        assertEquals(120f, asked(screen(60f, 120f), SCREEN_SPEED_90), 0f)
    }

    @Test fun onlyRatesOfTheResolutionInUseCount() {
        val modes = listOf(ScreenMode(1440, 3200, 60f), ScreenMode(1080, 2400, 60f), ScreenMode(1080, 2400, 120f))
        assertEquals(NO_RATE, asked(ScreenAbility(modes, modes[0]), SCREEN_SPEED_HIGHEST), 0f)
        assertEquals(120f, asked(ScreenAbility(modes, modes[1]), SCREEN_SPEED_HIGHEST), 0f)
    }

    @Test fun beforeAndroid14AScreenWithTwoResolutionsIsNotAsked() {
        val modes = listOf(ScreenMode(1080, 2400, 60f), ScreenMode(1080, 2400, 120f), ScreenMode(1440, 3200, 120f))
        assertEquals(NO_RATE, asked(ScreenAbility(modes, modes[0], sdk = 33), SCREEN_SPEED_HIGHEST), 0f)
        assertEquals(120f, asked(ScreenAbility(modes.take(2), modes[0], sdk = 33), SCREEN_SPEED_HIGHEST), 0f)
    }

    @Test fun automaticLeavesAnAdaptiveScreenAndAnIdlePageAlone() {
        assertEquals(NO_RATE, asked(screen(60f, 120f, adaptive = true), SCREEN_SPEED_AUTO), 0f)
        assertEquals(120f, asked(screen(60f, 120f, adaptive = true), SCREEN_SPEED_HIGHEST), 0f)
        assertEquals(NO_RATE, asked(screen(60f, 120f), SCREEN_SPEED_AUTO, inUse = false), 0f)
        assertEquals(120f, asked(screen(60f, 120f), SCREEN_SPEED_HIGHEST, inUse = false), 0f)
    }

    @Test fun batterySaverHeatAndARefusalLetGo() {
        val screen = screen(60f, 90f, 120f)
        for (limits in listOf(ScreenLimits(batterySaver = true), ScreenLimits(warm = true))) {
            assertEquals(NO_RATE, asked(screen, SCREEN_SPEED_HIGHEST, limits), 0f)
            assertEquals(NO_RATE, asked(screen, SCREEN_SPEED_90, limits), 0f)
            // The calm choice helps with both.
            assertEquals(60f, asked(screen, SCREEN_SPEED_60, limits), 0f)
        }
        assertEquals(NO_RATE, asked(screen, SCREEN_SPEED_HIGHEST, ScreenLimits(refused = true)), 0f)
    }

    @Test fun theLineUnderTheSettingSaysWhatHappens() {
        val screen = screen(60f, 90f, 120f)
        fun says(limits: ScreenLimits, measured: Float?, speed: String = SCREEN_SPEED_AUTO) = screenSpeedStatus(screen, speed, limits, measured, automaticAsks = true)
        assertEquals(Kind.NOT_MEASURED, says(ScreenLimits(), null).kind)
        assertEquals(ScreenSpeedStatus(Kind.MEASURED, 120), says(ScreenLimits(), 118.7f))
        assertEquals(ScreenSpeedStatus(Kind.REFUSED, 60), says(ScreenLimits(refused = true), 60.2f))
        assertEquals(Kind.BATTERY_SAVER, says(ScreenLimits(batterySaver = true, warm = true), 60f).kind)
        assertEquals(Kind.WARM, says(ScreenLimits(warm = true), 60f).kind)
        assertEquals(Kind.MEASURED, says(ScreenLimits(batterySaver = true), 60f, SCREEN_SPEED_60).kind)
    }

    /** The rate read from a scroll whose frames came [gaps] milliseconds apart. */
    private fun rateOf(gaps: List<Double>): Float? {
        val meter = ScrollRateMeter().apply { begin() }
        var at = 1_000_000_000.0
        meter.frame(at.toLong())
        for (gap in gaps) { at += gap * 1_000_000; meter.frame(at.toLong()) }
        return meter.rate()
    }

    @Test fun aScrollIsReadAtTheScreensRate() {
        for (rate in listOf(60f, 90f, 120f)) assertEquals(rate, rateOf(List(60) { 1000.0 / rate })!!, 0.5f)
    }

    @Test fun lateFramesDoNotPassForASlowScreen() {
        // Two of every three frames came late on a 120 Hz screen.
        assertEquals(120f, rateOf(List(60) { if (it % 3 == 0) 8.333 else 16.667 })!!, 0.5f)
        // One stray short gap is not the screen's rate.
        assertEquals(60f, rateOf(List(60) { if (it == 7) 4.0 else 16.667 })!!, 0.5f)
    }

    @Test fun tooFewFramesSayNothing() {
        assertNull(rateOf(emptyList()))
        assertNull(rateOf(List(29) { 16.667 }))
    }

    @Test fun aRefusalTakesThreeSlowScrollsInARow() {
        val refusal = RateRefusal()
        assertFalse(refusal.scrolled(120f, 60f, 60f))
        assertFalse(refusal.scrolled(120f, 60f, 60f))
        assertFalse(refusal.scrolled(120f, 119f, 120f))
        assertFalse(refusal.scrolled(120f, 60f, 60f))
        assertFalse(refusal.scrolled(120f, 60f, 60f))
        assertTrue(refusal.scrolled(120f, 60f, 60f))
    }

    @Test fun slowDrawingOrNoRequestIsNotARefusal() {
        val refusal = RateRefusal()
        repeat(5) { assertFalse(refusal.scrolled(120f, 60f, 120f)) }
        repeat(5) { assertFalse(refusal.scrolled(NO_RATE, 60f, 60f)) }
        // Faster than asked is not a refusal to speed up: see [RateOverrun].
        repeat(5) { assertFalse(refusal.scrolled(60f, 120f, 120f)) }
    }

    @Test fun touchMaySpeedUpTheScreenExceptAtACalmerChoice() {
        val screen = screen(60f, 90f, 120f)
        fun lift(speed: String, limits: ScreenLimits = ScreenLimits()) =
            touchMaySpeedUp(screen, askedRate(screen, speed, limits, inUse = true))
        assertFalse(lift(SCREEN_SPEED_60))
        assertFalse(lift(SCREEN_SPEED_90))
        assertTrue(lift(SCREEN_SPEED_AUTO))
        assertTrue(lift(SCREEN_SPEED_HIGHEST))
        // With ninety resting for the battery nothing is asked, and the phone is left as it was.
        assertTrue(lift(SCREEN_SPEED_90, ScreenLimits(batterySaver = true)))
    }

    @Test fun aPhoneFasterThanAskedIsNoticedAfterThreeScrollsAndForgottenAfterOne() {
        val overrun = RateOverrun()
        for (asked in listOf(60f, 90f)) {
            assertFalse(overrun.scrolled(asked, 120f))
            assertFalse(overrun.scrolled(asked, 120f))
            assertTrue(overrun.scrolled(asked, 120f))
            assertTrue(overrun.scrolled(asked, 120f))
            assertFalse(overrun.scrolled(asked, asked + 1f))
        }
        repeat(5) { assertFalse(overrun.scrolled(NO_RATE, 120f)) }
        repeat(5) { assertFalse(overrun.scrolled(120f, 121f)) }
    }

    @Test fun aPhoneFasterThanAskedIsSaidAndStillAsked() {
        val screen = screen(60f, 90f, 120f)
        val limits = ScreenLimits(faster = true)
        assertEquals(ScreenSpeedStatus(Kind.REFUSED, 120), screenSpeedStatus(screen, SCREEN_SPEED_60, limits, 119f))
        assertEquals(60f, askedRate(screen, SCREEN_SPEED_60, limits, inUse = true), 0f)
        assertEquals(90f, askedRate(screen, SCREEN_SPEED_90, limits, inUse = true), 0f)
    }
}
