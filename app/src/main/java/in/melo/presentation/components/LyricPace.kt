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

/**
 * When the lyrics have something to draw. [restMs] is how much of the song goes by, from a moment
 * in it, before anything next moves: 0 while something is moving, and a new frame is wanted at once.
 */
internal fun interface LyricPace {
    fun restMs(atMs: Long): Long

    companion object {
        val EveryFrame = LyricPace { 0L }
    }
}

/** Still outside [windows], the stretches of the song (both ends included) in which something moves. */
internal class LyricWindows(windows: List<LongRange>) : LyricPace {
    private val merged: List<LongRange> = buildList {
        for (window in windows.filterNot { it.isEmpty() }.sortedBy { it.first }) {
            val last = lastOrNull()
            if (last != null && window.first <= last.last + 1) {
                if (window.last > last.last) this[lastIndex] = last.first..window.last
            } else add(window)
        }
    }

    override fun restMs(atMs: Long): Long {
        var low = 0
        var high = merged.size
        // The first window that has not ended yet.
        while (low < high) {
            val middle = (low + high) ushr 1
            if (merged[middle].last < atMs) low = middle + 1 else high = middle
        }
        val next = merged.getOrNull(low) ?: return Long.MAX_VALUE
        return (next.first - atMs).coerceAtLeast(0L)
    }
}

/** Where the playhead is: [anchorMs] as it was reported, carried on by the time since at [speed]. */
internal fun carriedPosition(anchorMs: Long, sinceNanos: Long, speed: Float): Long =
    anchorMs + (sinceNanos / 1_000_000.0 * speed).toLong()

/** Real time until [restMs] of the song has gone by at [speed]. */
internal fun realRestMs(restMs: Long, speed: Float): Long =
    if (restMs >= FAR_OFF_MS) FAR_OFF_MS else (restMs / speed.coerceAtLeast(0.1f)).toLong().coerceIn(1L, FAR_OFF_MS)

/** Looked at again at least this often, however far off the next line is. */
private const val FAR_OFF_MS = 60_000L

/**
 * The full lyrics' pace: each line while it is swept, and the run-up of [leadMs] before every line,
 * in which the list sets off for it.
 */
internal fun listPace(lines: List<SyncedLine>, swept: List<SweptLine>, leadMs: Long): LyricPace = LyricWindows(
    buildList {
        lines.forEachIndexed { index, line ->
            val start = line.time.toLong()
            add(start - leadMs..start)
            val moving = swept[index]
            if (moving.hasWords) add(moving.animatesFromMs..moving.animatesUntilMs)
        }
    },
)
