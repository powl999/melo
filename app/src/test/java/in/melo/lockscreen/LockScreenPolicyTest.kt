/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenPolicyTest {
    private val ready = LockScreenSituation(enabled = true, permitted = true, playing = true, keyguardLocked = true)

    private fun check(expected: LockScreenDecision, now: LockScreenSituation) =
        assertEquals("$now", expected, LockScreenPolicy.decide(now))

    @Test fun playingOnALockedPhoneShows() = check(LockScreenDecision.SHOW, ready)

    @Test fun offOrNotAllowedNeverShows() {
        check(LockScreenDecision.STAY_AWAY, ready.copy(enabled = false))
        check(LockScreenDecision.STAY_AWAY, ready.copy(permitted = false))
    }

    @Test fun callsAlarmsAndTheUsersNoWin() {
        check(LockScreenDecision.STAY_AWAY, ready.copy(busy = true))
        check(LockScreenDecision.STAY_AWAY, ready.copy(dismissed = true))
    }

    @Test fun oneAtATime() {
        check(LockScreenDecision.STAY_AWAY, ready.copy(visible = true))
        check(LockScreenDecision.STAY_AWAY, ready.copy(starting = true))
    }

    @Test fun aPhoneThatLocksLateIsWaitedFor() {
        check(LockScreenDecision.WAIT_FOR_LOCK, ready.copy(keyguardLocked = false))
        check(LockScreenDecision.STAY_AWAY, ready.copy(keyguardLocked = false, playing = false))
    }

    @Test fun pausedShowsOnlyWhenAskedForAndOnlyForAWhile() {
        val paused = ready.copy(playing = false, pausedForMs = 1_000)
        check(LockScreenDecision.STAY_AWAY, paused)
        check(LockScreenDecision.SHOW, paused.copy(showWhenPaused = true))
        check(LockScreenDecision.STAY_AWAY, paused.copy(showWhenPaused = true, pausedForMs = LockScreenPolicy.PAUSED_FOR_MS + 1))
        check(LockScreenDecision.STAY_AWAY, paused.copy(showWhenPaused = true, pausedForMs = null))
    }
}
