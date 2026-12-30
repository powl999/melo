/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube.innertubex

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When repeated crashes in the cipher solver switch it off for a while. */
class CipherSolverGuardTest {
    private val hour = 60L * 60 * 1000

    @Test
    fun oneCrashDoesNotPauseTheSolver() {
        assertEquals(0L, CipherSolverGuard.pausedUntil(listOf(10 * hour), 11 * hour))
    }

    @Test
    fun twoCrashesInADayPauseItForADay() {
        val until = CipherSolverGuard.pausedUntil(listOf(10 * hour, 12 * hour), 13 * hour)
        assertEquals(12 * hour + 24 * hour, until)
    }

    @Test
    fun crashesFromDaysAgoAreForgotten() {
        assertEquals(0L, CipherSolverGuard.pausedUntil(listOf(1 * hour, 2 * hour), 100 * hour))
        assertEquals(listOf(90 * hour), CipherSolverGuard.recentCrashes(listOf(1 * hour, 90 * hour), 100 * hour))
    }

    @Test
    fun thePauseEndsAfterADay() {
        val history = listOf(10 * hour, 12 * hour)
        val until = CipherSolverGuard.pausedUntil(history, 13 * hour)
        // Past its end the crashes are older than the window, so nothing pauses it any more.
        assertEquals(0L, CipherSolverGuard.pausedUntil(history, until + 1))
    }

    @Test
    fun onlyACrashCounts() {
        assertTrue(CipherSolverGuard.countsAsCrash(ApplicationExitInfo.REASON_CRASH_NATIVE))
        assertTrue(CipherSolverGuard.countsAsCrash(null))
        // An update, the app swiped away, and the system taking the memory back.
        assertFalse(CipherSolverGuard.countsAsCrash(ApplicationExitInfo.REASON_PACKAGE_UPDATED))
        assertFalse(CipherSolverGuard.countsAsCrash(ApplicationExitInfo.REASON_USER_REQUESTED))
        assertFalse(CipherSolverGuard.countsAsCrash(ApplicationExitInfo.REASON_LOW_MEMORY))
        assertFalse(CipherSolverGuard.countsAsCrash(ApplicationExitInfo.REASON_OTHER))
    }
}
