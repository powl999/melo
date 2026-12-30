/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal


import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.theme.BrutalTokens
import kotlinx.coroutines.delay

/** A number going from 0 up to [count], one step every [millis]; it stays at 0 with animations off. */
@Composable
private fun stepping(count: Int, millis: Long): Int {
    var at by remember { mutableIntStateOf(0) }
    val still = LocalReducedMotion.current
    LaunchedEffect(still, count) {
        while (!still) { delay(millis); at = (at + 1) % count }
    }
    return if (still) 0 else at
}

/** How far something has come: a block filling up. With no [progress] a part of it steps along. */
@Composable
fun BrutalMeter(progress: (() -> Float)?, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val ink = Brutal.ink
    val at = if (progress == null) stepping(METER_STEPS, 180) else 0
    val cell = Brutal.cell
    Canvas(modifier.height(height).background(cell).framed()) {
        val part = if (progress != null) size.width * progress().coerceIn(0f, 1f) else size.width / METER_STEPS
        val from = if (progress != null) 0f else part * at
        drawRect(ink, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - from - part else from, 0f), Size(part, size.height))
    }
}

private const val METER_STEPS = 5

/** A wait in a small place: three bars filling in turn. */
@Composable
fun BrutalSpinner(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val at = stepping(3, 200)
    Canvas(modifier.defaultMinSize(12.dp, 12.dp)) {
        val side = size.minDimension
        val bar = side / 4f
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        for (index in 0 until 3) {
            val height = if (index == at) side * 0.9f else side * 0.4f
            drawRect(color, Offset(left + index * bar * 1.5f, top + (side - height) / 2), Size(bar, height))
        }
    }
}

/** A download's progress in a small place: a square filling from the bottom. */
@Composable
fun BrutalFillMark(progress: () -> Float, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier.defaultMinSize(18.dp, 18.dp)) {
        val line = 2.dp.toPx()
        val side = size.minDimension
        val origin = Offset((size.width - side) / 2, (size.height - side) / 2)
        val inner = side - line * 2
        val filled = inner * progress().coerceIn(0f, 1f)
        drawRect(color, origin + Offset(line / 2, line / 2), Size(side - line, side - line), style = androidx.compose.ui.graphics.drawscope.Stroke(line))
        drawRect(color, origin + Offset(line, line + inner - filled), Size(inner, filled))
    }
}

/** The bar at the lower edge of a page's band: it fills as the page is pulled and steps along while it loads. */
@Composable
fun BrutalRefreshBar(refreshing: Boolean, pull: () -> Float, modifier: Modifier = Modifier) {
    val ink = Brutal.ink
    val at = if (refreshing) stepping(METER_STEPS, 180) else 0
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val part = if (refreshing) size.width / METER_STEPS else size.width * pull().coerceIn(0f, 1f)
        val from = if (refreshing) part * at else 0f
        drawRect(ink, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - from - part else from, 0f), Size(part, size.height))
    }
}

/** The track of a slider or a seek bar: 22dp, solid up to the value. */
@Composable
fun BrutalTrack(fraction: () -> Float, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ink = Brutal.ink
    val cell = Brutal.cell
    Box(
        modifier.fillMaxWidth().height(22.dp).then(if (enabled) Modifier.background(cell) else Modifier.hatched()).framed(BrutalTokens.Heavy)
            .drawBehind {
                val width = size.width * fraction().coerceIn(0f, 1f)
                drawRect(ink, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f), Size(width, size.height))
            },
    )
}

/** The block on a [BrutalTrack]. */
@Composable
fun BrutalHandle(modifier: Modifier = Modifier, enabled: Boolean = true) {
    val cell = Brutal.cell
    if (enabled) Box(modifier.size(12.dp, 34.dp).background(cell).framed(BrutalTokens.Heavy)) else Spacer(modifier.size(12.dp, 34.dp))
}
