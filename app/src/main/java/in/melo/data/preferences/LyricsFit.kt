/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import kotlin.math.roundToInt

/** How small and how large the lyrics' words go, in hundredths of their own size. */
const val LYRICS_TEXT_MIN = 80
const val LYRICS_TEXT_MAX = 160
const val LYRICS_TEXT_STEP = 10

/** The largest they go on the lock screen, where the clock needs its room. */
const val LOCK_LYRICS_TEXT_MAX = 120

const val LYRICS_SPACING_CLOSE = "close"
const val LYRICS_SPACING_NORMAL = "normal"
const val LYRICS_SPACING_WIDE = "wide"
val LYRICS_SPACINGS = listOf(LYRICS_SPACING_CLOSE, LYRICS_SPACING_NORMAL, LYRICS_SPACING_WIDE)

/** [percent] at the nearest size the lyrics come in. */
fun lyricsTextStep(percent: Float): Int =
    if (percent.isNaN()) 100
    else (percent.coerceIn(LYRICS_TEXT_MIN.toFloat(), LYRICS_TEXT_MAX.toFloat()) / LYRICS_TEXT_STEP).roundToInt() * LYRICS_TEXT_STEP

/** The size of the lock screen's lyrics for the size chosen for the lyrics page. */
fun lockLyricsScale(percent: Int): Float = lyricsTextStep(percent.toFloat()).coerceAtMost(LOCK_LYRICS_TEXT_MAX) / 100f

/**
 * The room round the lyrics' lines. [lineHeight] is the share of their usual height the rows of one
 * line stand at; the rest is the space over and under a line, in dp, for the timed lyrics, for the
 * plain ones, and for the plain ones in Neo-Brutalism, whose lines are blocks.
 */
class LyricsRoom(val lineHeight: Float, val timed: Float, val plain: Float, val plainBlock: Float) {
    companion object {
        private val Close = LyricsRoom(0.93f, 0f, 8f, 4f)
        private val Normal = LyricsRoom(1f, 2f, 16f, 8f)
        private val Wide = LyricsRoom(1.15f, 10f, 28f, 14f)

        fun of(spacing: String): LyricsRoom = when (spacing) {
            LYRICS_SPACING_CLOSE -> Close
            LYRICS_SPACING_WIDE -> Wide
            else -> Normal
        }
    }
}
