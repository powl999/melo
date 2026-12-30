/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import `in`.melo.data.model.SyncedLine
import `in`.melo.data.settings.MixSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/**
 * The line to wait for next when timing the lyrics by ear: the first with words at least
 * [aheadMs] after [fromMs] in the lyrics' own time, or -1 when none is left.
 */
internal fun tapTarget(lines: List<SyncedLine>, fromMs: Long, aheadMs: Long): Int =
    lines.indexOfFirst { it.time >= fromMs + aheadMs && sanitizeLyricLineText(it.line).isNotBlank() }

/** How far the lyrics have to move for a line at [lineMs] to start where the song was at [playheadMs]. */
internal fun tappedOffset(lineMs: Long, playheadMs: Long): Int = (lineMs - playheadMs).toInt()

/** The middle of [taps], to the hundredth of a second: one early or late tap doesn't pull it away. */
internal fun settledOffset(taps: List<Int>): Int {
    val sorted = taps.sorted()
    return Math.round(sorted[sorted.size / 2] / 10f) * 10
}

/** How many lines are tapped before the timing is set. */
internal const val TAPS_WANTED = 3

/** Long enough to read a line before it is sung, even with lyrics a few seconds late. */
private const val FIRST_AHEAD_MS = 4_000L
/** From one line to the next, close enough to go on tapping in step with the song. */
private const val NEXT_AHEAD_MS = 2_500L
/** How long after a line's time its tap is still waited for. */
private const val MISSED_AFTER_MS = 8_000L

/** Timing the lyrics by ear: which line is waited for, the taps so far and what came of them. */
@Stable
internal class LyricTapTiming(
    private val lines: List<SyncedLine>,
    private val playhead: () -> Long,
    private val offset: () -> Int,
    private val setOffset: (Int) -> Unit,
) {
    class Outcome(val before: Int, val after: Int)

    val hasTiming: Boolean get() = lines.isNotEmpty()

    /** The song is standing still, so there is nothing to tap along to. */
    var paused by mutableStateOf(false)
        internal set

    /** The line waited for, or -1. */
    var target by mutableStateOf(-1)
        private set
    var running by mutableStateOf(false)
        private set
    var taps by mutableStateOf(emptyList<Int>())
        private set
    private var outcome by mutableStateOf<Outcome?>(null)

    /** What the taps came to, while the timing still stands where they put it. */
    val done: Outcome? get() = outcome?.takeIf { it.after == offset() }

    val targetText: String get() = lines.getOrNull(target)?.let { sanitizeLyricLineText(it.line) }.orEmpty()
    val left: Int get() = TAPS_WANTED - taps.size

    /** Where the lyrics would be now, going by the last tap once there is one. */
    private fun shown(): Long = playhead() + (taps.lastOrNull() ?: offset())

    fun start() {
        if (!hasTiming || paused) return
        outcome = null
        taps = emptyList()
        target = tapTarget(lines, shown(), FIRST_AHEAD_MS)
        running = true
    }

    /** The line waited for starts, [agoMs] before now. */
    fun tap(agoMs: Long = 0L) {
        val line = lines.getOrNull(target) ?: return
        if (!running || paused) return
        taps = taps + tappedOffset(line.time.toLong(), playhead() - agoMs)
        if (taps.size < TAPS_WANTED) {
            target = tapTarget(lines, line.time.toLong(), NEXT_AHEAD_MS)
            return
        }
        val before = offset()
        val after = settledOffset(taps)
        stop()
        setOffset(after)
        outcome = Outcome(before, after)
    }

    fun stop() {
        running = false
        target = -1
        taps = emptyList()
    }

    fun undo() {
        outcome?.let { setOffset(it.before) }
        outcome = null
    }

    /** Moves on from a line that went by without a tap, and follows the song when it is moved back. */
    fun follow() {
        if (!running || paused) return
        val now = shown()
        val ahead = tapTarget(lines, now, FIRST_AHEAD_MS)
        val missed = target < 0 || now > lines[target].time + MISSED_AFTER_MS
        if (missed || ahead in 0 until target) target = ahead
    }
}

/** The timing by ear of [lines], kept until the song or its lyrics change. */
@Composable
internal fun rememberLyricTapTiming(
    songId: String?,
    lines: List<SyncedLine>?,
    positionFlow: StateFlow<Long>,
    offsetMs: Int,
    isPlaying: Boolean,
    onOffsetChange: (Int) -> Unit,
): LyricTapTiming {
    val offset = androidx.compose.runtime.rememberUpdatedState(offsetMs)
    val change = androidx.compose.runtime.rememberUpdatedState(onOffsetChange)
    // The player tells where it is a few times a second; a tap needs it closer than that.
    val report = remember(positionFlow) { longArrayOf(positionFlow.value, System.nanoTime()) }
    val timing = remember(songId, lines, positionFlow) {
        LyricTapTiming(
            lines.orEmpty(),
            { carriedPosition(report[0], System.nanoTime() - report[1], MixSettings.playbackSpeed.value) },
            { offset.value },
            { change.value(it) },
        )
    }
    LaunchedEffect(timing, isPlaying) {
        timing.paused = !isPlaying
        positionFlow.collect { report[0] = it; report[1] = System.nanoTime() }
    }
    LaunchedEffect(timing, timing.running, isPlaying) {
        while (timing.running && isPlaying) {
            delay(FOLLOW_EVERY_MS)
            timing.follow()
        }
    }
    return timing
}

private const val FOLLOW_EVERY_MS = 250L
