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
 * Keeps a pick that has to be looked up first from starting once the listener has moved on: they
 * paused, played something else or picked again while it was being found. Main thread only.
 */
class LateStarts {
    private var latest = 0

    /** A pick begins its lookup. The answer says, once it is found, whether it may still play. */
    fun wait(): () -> Boolean {
        val mine = ++latest
        return { mine == latest }
    }

    /** The listener paused, stopped or started something: whatever is still being looked up stays silent. */
    fun movedOn() { latest++ }
}
