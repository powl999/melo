/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.utils

import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.AppSettings.Companion.PERFORMANCE_AUTO
import `in`.melo.data.preferences.AppSettings.Companion.PERFORMANCE_OFF
import `in`.melo.data.preferences.AppSettings.Companion.PERFORMANCE_ON
import `in`.melo.data.preferences.QuickThemes
import `in`.melo.presentation.screens.concerns
import `in`.melo.ui.glass.MeloSurfaceStyle
import `in`.melo.ui.theme.MeloDesign
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceModeTest {
    private val all = PerformancePause.entries.toSet()

    @Test fun automaticFollowsTheBatterySaverAndTheHeat() {
        assertNull(performanceReason(PERFORMANCE_AUTO, batterySaver = false, hot = false))
        assertEquals(PerformanceReason.BATTERY_SAVER, performanceReason(PERFORMANCE_AUTO, batterySaver = true, hot = true))
        assertEquals(PerformanceReason.HEAT, performanceReason(PERFORMANCE_AUTO, batterySaver = false, hot = true))
        assertEquals(PerformanceReason.CHOSEN, performanceReason(PERFORMANCE_ON, batterySaver = false, hot = false))
        assertNull(performanceReason(PERFORMANCE_OFF, batterySaver = true, hot = true))
    }

    @Test fun whatTheListenerKeepsGoesOn() {
        assertEquals(emptySet<PerformancePause>(), performancePauses(null, emptySet()))
        assertEquals(all, performancePauses(PerformanceReason.HEAT, emptySet()))
        assertEquals(all - PerformancePause.COVERS, performancePauses(PerformanceReason.HEAT, setOf("covers", "of a newer Melo")))
    }

    @Test fun onlyWhatIsDrawnChangesAndNothingSavedDoes() {
        for (style in MeloSurfaceStyle.entries) for (blurOff in listOf(false, true)) for (moving in listOf(false, true)) {
            val saved = AppSettings(surfaceStyle = style.key, disableBlur = blurOff, animatedCanvas = moving, lockScreenAnimated = moving)
            val before = saved.toJson().toString()
            val drawn = saved.resting(all)
            assertEquals(MeloSurfaceStyle.SOLID.key, drawn.surfaceStyle)
            assertTrue(drawn.disableBlur)
            assertFalse(drawn.animatedCanvas || drawn.lockScreenAnimated)
            assertEquals(before, saved.toJson().toString())
            assertEquals(saved, saved.resting(emptySet()))
            // Resting changes these four and nothing else.
            assertEquals(saved, drawn.copy(surfaceStyle = style.key, disableBlur = blurOff, animatedCanvas = moving, lockScreenAnimated = moving))
        }
    }

    @Test fun eachPauseRestsItsOwnThing() {
        val saved = AppSettings(surfaceStyle = MeloSurfaceStyle.GLASS.key, disableBlur = false, animatedCanvas = true)
        assertEquals(saved.copy(surfaceStyle = MeloSurfaceStyle.SOLID.key), saved.resting(setOf(PerformancePause.GLASS)))
        assertEquals(saved.copy(disableBlur = true), saved.resting(setOf(PerformancePause.BLUR)))
        assertEquals(saved.copy(animatedCanvas = false, lockScreenAnimated = false), saved.resting(setOf(PerformancePause.COVERS)))
        assertEquals(saved, saved.resting(setOf(PerformancePause.BACKGROUND, PerformancePause.BARS, PerformancePause.SCREEN)))
    }

    @Test fun theSettingIsKeptAndOldBackupsStillLoad() {
        val chosen = AppSettings(performanceMode = PERFORMANCE_ON, performanceKeeps = setOf("bars", "glass"))
        assertEquals(chosen, AppSettings.fromJson(JSONObject(chosen.toJson().toString())))
        val old = AppSettings().toJson().apply { remove("performanceMode"); remove("performanceKeeps") }
        assertEquals(AppSettings(), AppSettings.fromJson(JSONObject(old.toString())))
        assertEquals(AppSettings(), AppSettings.fromJson(JSONObject(AppSettings().toJson().put("performanceMode", "x").toString())))
        assertEquals(QuickThemes.matching(AppSettings()), QuickThemes.matching(chosen.copy()))
    }

    @Test fun solidLooksOfferNoGlassToPause() {
        assertFalse(PerformancePause.GLASS.concerns(MeloDesign.MATERIAL.key))
        assertFalse(PerformancePause.GLASS.concerns(MeloDesign.BRUTAL.key))
        assertTrue(PerformancePause.GLASS.concerns(MeloDesign.MELO.key))
        assertTrue(PerformancePause.BARS.concerns(MeloDesign.MATERIAL.key))
    }

    @Test fun theFastScreenRestsAndTheCalmOneStays() {
        val screen = ScreenAbility(listOf(60f, 120f).map { ScreenMode(1080, 2344, it) }, ScreenMode(1080, 2344, 60f))
        val limits = ScreenLimits(performance = true)
        assertEquals(NO_RATE, askedRate(screen, AppSettings.SCREEN_SPEED_HIGHEST, limits, inUse = true), 0f)
        assertEquals(60f, askedRate(screen, AppSettings.SCREEN_SPEED_60, limits, inUse = true), 0f)
        assertEquals(ScreenSpeedStatus.Kind.PERFORMANCE, screenSpeedStatus(screen, AppSettings.SCREEN_SPEED_HIGHEST, limits, 60f).kind)
    }

    @Test fun heatCountsFromTheLevelAskedFor() = runBlocking {
        assertEquals(listOf(false), flowOf(0, 1, 2).coolingDown(3).toList())
        assertEquals(listOf(false, true), flowOf(0, 3).coolingDown(3).toList())
    }
}
