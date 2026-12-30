/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Looks for the counts an artist's page lacks. The page asks on its own a few times and a tap asks
 * once more. A look that is cancelled, as when the page starts to load again, counts for nothing:
 * the next one starts over, and the badge goes on loading in between.
 */
internal class ArtistStatLookup(
    private val timeoutMs: Long = 10_000L,
    /** The least time a look shows its placeholder, however quick the answer. */
    private val minimumMs: Long = 700L,
    private val tries: Int = 3,
    private val gapMs: Long = 1_500L,
    private val ask: suspend () -> Pair<Long?, Long?>?,
) {
    var found by mutableStateOf<Pair<Long?, Long?>?>(null)
        private set
    private var running by mutableStateOf(false)
    /** The page's own tries ran to their end. */
    private var settled by mutableStateOf(false)
    /** A cancelled look can end after the next one began, and must not end that one's turn. */
    private var turn = 0

    val isLooking: Boolean get() = running || !settled

    /** The page's own tries: done once, however often it is called. */
    suspend fun lookOnItsOwn() {
        if (settled) return
        for (attempt in 0 until tries) {
            if (attempt > 0) delay(gapMs)
            look()
            if (found?.first != null && found?.second != null) break
        }
        settled = true
    }

    suspend fun lookAgain() { if (!running) look() }

    private suspend fun look() {
        val mine = ++turn
        running = true
        val started = System.nanoTime()
        try {
            withTimeoutOrNull(timeoutMs) { ask() }?.let { found = it }
            delay((minimumMs - (System.nanoTime() - started) / 1_000_000).coerceAtLeast(0L))
        } finally {
            if (turn == mine) running = false
        }
    }
}
