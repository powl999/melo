/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

/** Everything that decides whether the player may stand over the lock screen right now. */
internal data class LockScreenSituation(
    val enabled: Boolean,
    val permitted: Boolean,
    val playing: Boolean,
    /** How long ago the music was paused; null when nothing was playing in this session. */
    val pausedForMs: Long? = null,
    val showWhenPaused: Boolean = false,
    val keyguardLocked: Boolean,
    /** Sent away for the rest of this lock. */
    val dismissed: Boolean = false,
    /** A call or an alarm has the screen. */
    val busy: Boolean = false,
    val visible: Boolean = false,
    /** A start was asked for and has not been answered yet. */
    val starting: Boolean = false,
)

internal enum class LockScreenDecision {
    SHOW,
    /** Everything else is right, but the phone has not locked yet: look again shortly. */
    WAIT_FOR_LOCK,
    STAY_AWAY,
}

internal object LockScreenPolicy {
    /** How long a paused song keeps its place on the lock screen. */
    const val PAUSED_FOR_MS = 10 * 60_000L

    fun decide(now: LockScreenSituation): LockScreenDecision = when {
        !now.enabled || !now.permitted -> LockScreenDecision.STAY_AWAY
        now.dismissed || now.busy || now.visible || now.starting -> LockScreenDecision.STAY_AWAY
        !now.playing && !pausedCounts(now) -> LockScreenDecision.STAY_AWAY
        !now.keyguardLocked -> LockScreenDecision.WAIT_FOR_LOCK
        else -> LockScreenDecision.SHOW
    }

    private fun pausedCounts(now: LockScreenSituation): Boolean =
        now.showWhenPaused && now.pausedForMs != null && now.pausedForMs <= PAUSED_FOR_MS
}
