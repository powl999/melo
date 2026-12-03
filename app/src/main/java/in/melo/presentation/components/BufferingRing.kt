/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A transport glyph that waits for audio in place: while [buffering], the glyph stays where it is,
 * dimmed and drawn in a little, and a fine arc with a fading tail glides round it. The two states
 * ease into each other, so the button never swaps for a different picture.
 */
@Composable
fun BufferingGlyph(
    buffering: Boolean,
    color: Color,
    ringSize: Dp,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.5.dp,
    bufferingDescription: String? = null,
    glyph: @Composable () -> Unit,
) {
    val wait by animateFloatAsState(
        targetValue = if (buffering) 1f else 0f,
        animationSpec = tween(if (buffering) 320 else 240, easing = FastOutSlowInEasing),
        label = "bufferingGlyph",
    )
    val described = if (buffering && bufferingDescription != null) {
        Modifier.semantics { contentDescription = bufferingDescription }
    } else Modifier
    Box(modifier.then(described), contentAlignment = Alignment.Center) {
        Box(
            Modifier.graphicsLayer {
                val shrink = 1f - 0.22f * wait
                scaleX = shrink
                scaleY = shrink
                alpha = 1f - 0.55f * wait
            },
            contentAlignment = Alignment.Center,
        ) { glyph() }
        if (wait > 0f) {
            BufferingArc(
                color = color,
                strokeWidth = strokeWidth,
                modifier = Modifier.size(ringSize).graphicsLayer {
                    val grow = 0.86f + 0.14f * wait
                    scaleX = grow
                    scaleY = grow
                    alpha = wait
                },
            )
        }
    }
}

/**
 * The arc on its own: a faint track, and over it a stroke that fades in from its tail to a bright
 * round head. It turns at an even pace while its length breathes in and out.
 */
@Composable
fun BufferingArc(
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.5.dp,
) {
    val transition = rememberInfiniteTransition(label = "bufferingArc")
    val turn by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "turn",
    )
    val sweep by transition.animateFloat(
        initialValue = 70f, targetValue = 210f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep",
    )
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(color.copy(alpha = color.alpha * 0.14f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        val head = sweep / 360f
        // Clear at the tail, full at the head; the round cap past the head keeps the colour, the one
        // behind the tail falls in the clear end of the gradient.
        val tail = Brush.sweepGradient(
            0f to color.copy(alpha = 0f),
            head * 0.55f to color.copy(alpha = color.alpha * 0.45f),
            head to color,
            (head + 0.06f).coerceAtMost(0.97f) to color,
            1f to color.copy(alpha = 0f),
        )
        rotate(turn - 90f) {
            drawArc(tail, 0f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
