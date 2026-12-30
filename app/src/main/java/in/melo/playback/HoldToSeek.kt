/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

/**
 * Turns a held Next or Previous into seeking. A car sends a held button as the same press again and
 * again, so a press that follows another within [WINDOW_MS] counts as the button still being down.
 *
 * The first press has skipped by then, since nothing tells it from a tap. The second one goes back
 * to the song and place the hold started from, and each one after it moves on by [STEP_MS].
 */
internal class HoldToSeek {
    enum class Direction { Back, Ahead }

    /** A place in the queue; [durationMs] is 0 while the length is unknown. */
    data class Place(val index: Int, val mediaId: String?, val positionMs: Long, val durationMs: Long)

    private var last: Direction? = null
    private var lastAt = 0L
    private var origin: Place? = null
    private var holding = false

    /**
     * A press at [atMs] with the player at [now]: where to go instead of skipping, or null to skip.
     * [repeated] is a key that says itself that it is still down.
     */
    fun onPress(direction: Direction, atMs: Long, now: Place, repeated: Boolean = false): Place? {
        val held = direction == last && (repeated || atMs - lastAt in 0..WINDOW_MS)
        last = direction
        lastAt = atMs
        if (!held) {
            origin = now
            holding = false
            return null
        }
        val from = (if (holding) now else origin) ?: now
        holding = true
        return from.copy(positionMs = moved(from, direction))
    }

    private fun moved(from: Place, direction: Direction): Long {
        if (direction == Direction.Back) return (from.positionMs - STEP_MS).coerceAtLeast(0L)
        val ahead = from.positionMs + STEP_MS
        // Holding Next stops short of the end, so it never turns into a skip.
        return if (from.durationMs <= 0L) ahead else ahead.coerceAtMost((from.durationMs - END_GAP_MS).coerceAtLeast(from.positionMs))
    }

    companion object {
        const val WINDOW_MS = 400L
        const val STEP_MS = 5_000L
        const val END_GAP_MS = 3_000L
    }
}
