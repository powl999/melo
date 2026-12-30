/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import `in`.melo.data.preferences.LYRICS_TEXT_MAX
import `in`.melo.data.preferences.LYRICS_TEXT_MIN
import `in`.melo.data.preferences.LYRICS_TEXT_STEP
import `in`.melo.data.preferences.lyricsTextStep
import `in`.melo.ui.glass.MeloSlider

/** The size two fingers have drawn the lyrics to: [start] times [zoom], at the nearest step. */
internal fun pinchedLyricsText(start: Int, zoom: Float): Int = lyricsTextStep(start * zoom)

/**
 * Two fingers make the lyrics larger or smaller. Both have to come down before either moves:
 * a finger that is already scrolling the lines goes on scrolling when another joins it. From then
 * on nothing under the fingers hears them, so no line is pressed and nothing scrolls.
 *
 * [onSize] is called for each step passed, and [onDone] once the fingers lift.
 */
@Composable
internal fun Modifier.pinchLyricsText(size: () -> Int, onSize: (Int) -> Unit, onDone: () -> Unit): Modifier {
    val currentSize by rememberUpdatedState(size)
    val currentOnSize by rememberUpdatedState(onSize)
    val currentOnDone by rememberUpdatedState(onDone)
    return pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // One finger so far: a second one may still join while it stands still.
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == first.id } ?: return@awaitEachGesture
                if (!change.pressed || (change.position - first.position).getDistance() > slop) return@awaitEachGesture
                if (event.changes.count { it.pressed } > 1) {
                    event.changes.forEach { it.consume() }
                    break
                }
            }
            val start = currentSize()
            var shown = start
            var zoom = 1f
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } > 1) {
                        zoom *= event.calculateZoom()
                        val next = pinchedLyricsText(start, zoom)
                        if (next != shown) {
                            shown = next
                            currentOnSize(next)
                        }
                    }
                    event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
                }
            } finally {
                currentOnDone()
            }
        }
    }
}

/** The stops between the smallest and the largest size. */
internal const val LyricsTextStops = (LYRICS_TEXT_MAX - LYRICS_TEXT_MIN) / LYRICS_TEXT_STEP - 1

/** The size of the lyrics' words, in the steps the pinch goes by. */
@Composable
internal fun LyricsTextSlider(size: Int, onSize: (Int) -> Unit, activeColor: Color, modifier: Modifier = Modifier) = MeloSlider(
    value = size.toFloat(),
    onValueChange = { value -> lyricsTextStep(value).let { if (it != size) onSize(it) } },
    modifier = modifier,
    valueRange = LYRICS_TEXT_MIN.toFloat()..LYRICS_TEXT_MAX.toFloat(),
    steps = LyricsTextStops,
    activeColor = activeColor,
)
