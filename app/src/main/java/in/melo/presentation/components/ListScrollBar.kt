/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import `in`.melo.R
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * What the scroll bar says while it is dragged: the [label] of the row it stands at, or that row's
 * number where it has none. [count] rows can be reached now, of [total] once all are read.
 */
@Immutable
class ScrollLabels(val count: Int, val total: Int = count, val label: (Int) -> String? = { null })

/** A lazy list or grid as the scroll bar needs it. */
@Stable
private class ScrolledList(
    val moving: () -> Boolean,
    val view: () -> ScrollView?,
    val goTo: (ScrollTarget, ScrollView) -> Unit,
)

private fun LazyListState.scrolled(perRow: Int) = ScrolledList(
    moving = { isScrollInProgress },
    view = {
        val info = layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty()) null else scrollView(
            total = info.totalItemsCount,
            firstIndex = firstVisibleItemIndex, firstOffset = firstVisibleItemScrollOffset,
            firstSize = (items.firstOrNull { it.index == firstVisibleItemIndex } ?: items.first()).size,
            lastIndex = items.last().index, lastShown = info.viewportEndOffset - info.afterContentPadding - items.last().offset,
            lastSize = items.last().size, perRow = perRow,
        )
    },
    goTo = { target, view -> requestScrollToItem(target.index, (target.within * view.itemSize).roundToInt()) },
)

private fun LazyGridState.scrolled() = ScrolledList(
    moving = { isScrollInProgress },
    view = {
        val info = layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty()) null else {
            val across = items.maxOf { it.column } + 1
            val last = items.last()
            scrollView(
                total = info.totalItemsCount,
                firstIndex = firstVisibleItemIndex, firstOffset = firstVisibleItemScrollOffset, firstSize = items.first().size.height,
                lastIndex = last.index, lastShown = info.viewportEndOffset - info.afterContentPadding - last.offset.y,
                lastSize = last.size.height, across = across,
            )
        }
    },
    goTo = { target, view -> requestScrollToItem(target.index, (target.within * view.itemSize).roundToInt()) },
)

private const val LINGER_MS = 1200L

/**
 * The scroll bar of a long list, laid over its end edge. It shows while the list scrolls and fades
 * a moment later; held, it grows, follows the finger and says where the list will land. A list of a
 * few screens never shows it. [top] and [bottom] keep it clear of the bars over the list; [perRow]
 * is how many things one row of the list holds.
 */
@Composable
fun BoxScope.ListScrollBar(
    state: LazyListState, labels: ScrollLabels? = null, top: Dp = 0.dp, bottom: Dp = 0.dp, tint: Color = Color.Unspecified, perRow: Int = 1,
) = ScrollBar(remember(state, perRow) { state.scrolled(perRow) }, labels, top, bottom, tint)

/** The scroll bar of a long grid; see [ListScrollBar]. */
@Composable
fun BoxScope.GridScrollBar(state: LazyGridState, labels: ScrollLabels? = null, top: Dp = 0.dp, bottom: Dp = 0.dp) =
    ScrollBar(remember(state) { state.scrolled() }, labels, top, bottom, Color.Unspecified)

/** The bar's size, resting and held, and how far it stands from the edge. */
private class BarShape(val rest: Dp, val held: Dp, val length: Dp, val heldLength: Dp, val inset: Dp)

@Composable
private fun BoxScope.ScrollBar(list: ScrolledList, labels: ScrollLabels?, top: Dp, bottom: Dp, tint: Color) {
    val long by remember(list) { derivedStateOf { list.view()?.isLong == true } }
    if (!long) return
    var held by remember { mutableStateOf(false) }
    var lit by remember { mutableStateOf(false) }
    LaunchedEffect(list) {
        snapshotFlow { held || list.moving() }.collectLatest { active ->
            if (active) lit = true
            else if (lit) { delay(LINGER_MS); lit = false }
        }
    }
    val reduced = LocalReducedMotion.current
    val shown by animateFloatAsState(if (lit) 1f else 0f, if (reduced) snap() else tween(if (lit) 120 else 320), label = "scrollBar")
    val grown by animateFloatAsState(if (held) 1f else 0f, if (reduced) snap() else tween(150), label = "scrollBarHeld")
    // Not there at all while faded out, so the rows under it take every touch.
    val present by remember { derivedStateOf { lit || shown > 0f } }
    if (!present) return

    val apple = isAppleDesign()
    val google = isMaterialDesign()
    val brutal = isBrutalDesign()
    val colors = MaterialTheme.colorScheme
    val shape = when {
        brutal -> BarShape(10.dp, 22.dp, 44.dp, 50.dp, 0.dp)
        google -> BarShape(6.dp, 20.dp, 44.dp, 52.dp, 4.dp)
        apple -> BarShape(3.dp, 8.dp, 44.dp, 50.dp, 3.dp)
        else -> BarShape(4.dp, 9.dp, 44.dp, 50.dp, 4.dp)
    }
    val rest = when {
        tint != Color.Unspecified -> tint
        brutal -> colors.outline
        apple -> colors.onSurfaceVariant.copy(alpha = 0.7f)
        google -> colors.primary
        else -> colors.primary.copy(alpha = 0.6f)
    }
    val full = when {
        tint != Color.Unspecified -> tint
        brutal -> BrutalPalette.Yellow
        apple -> colors.onSurfaceVariant
        else -> colors.primary
    }
    val density = LocalDensity.current
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val touch = with(density) { ThumbLength.roundToPx() }
    var room by remember { mutableIntStateOf(0) }
    var dragged by remember { mutableFloatStateOf(0f) }
    // Read as the bar is placed, so a scroll moves it without composing it again.
    val thumbTop = { ((if (held) dragged else list.view()?.fraction ?: 0f) * (room - touch).coerceAtLeast(0)).roundToInt() }
    val currentRoom by rememberUpdatedState(room)

    Box(
        Modifier.matchParentSize().padding(top = top + 4.dp, bottom = bottom + 4.dp).onSizeChanged { room = it.height }
            .graphicsLayer { alpha = shown }.clearAndSetSemantics {},
    ) {
        if (held && labels != null && labels.count > 0) ScrollBubble(
            labels, { dragged },
            Modifier.align(Alignment.TopEnd)
                .offset { IntOffset(if (ltr) -BubbleGap.roundToPx() else BubbleGap.roundToPx(), thumbTop()) },
        )
        Box(
            Modifier.align(Alignment.TopEnd).offset { IntOffset(0, thumbTop()) }.size(TouchWidth, ThumbLength)
                .systemGestureExclusion()
                .pointerInput(list) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val view = list.view() ?: return@awaitEachGesture
                        down.consume()
                        dragged = view.fraction
                        held = true
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val travel = (currentRoom - touch).coerceAtLeast(1)
                                // The thumb moves under the finger, so its own place is added back.
                                val wanted = thumbTop() + change.position.y - down.position.y
                                val next = (wanted / travel).coerceIn(0f, 1f)
                                if (next != dragged) {
                                    dragged = next
                                    list.view()?.let { list.goTo(it.at(next), it) }
                                }
                                change.consume()
                            }
                        } finally {
                            held = false
                        }
                    }
                }
                .drawBehind {
                    val width = lerp(shape.rest.toPx(), shape.held.toPx(), grown)
                    val length = lerp(shape.length.toPx(), shape.heldLength.toPx(), grown).coerceAtMost(size.height)
                    val x = if (ltr) size.width - shape.inset.toPx() - width else shape.inset.toPx()
                    val at = Offset(x, (size.height - length) / 2)
                    val area = Size(width, length)
                    if (brutal) {
                        drawRect(if (grown > 0f) colors.outline else rest, at, area)
                        val line = BrutalTokens.Border.toPx()
                        if (grown > 0f) drawRect(lerp(rest, full, grown), at + Offset(line, line), Size((width - line * 2).coerceAtLeast(0f), length - line * 2))
                    } else drawRoundRect(lerp(rest, full, grown), at, area, CornerRadius(width / 2))
                },
        )
    }
}

private val ThumbLength = 52.dp
private val TouchWidth = 26.dp
private val BubbleGap = 40.dp

/** Where the list will land, beside the finger. */
@Composable
private fun ScrollBubble(labels: ScrollLabels, fraction: () -> Float, modifier: Modifier) {
    val current by rememberUpdatedState(labels)
    val row by remember { derivedStateOf { rowAt(fraction(), current.count) } }
    val word = labels.label(row)
    val text = word ?: stringResource(R.string.scroll_position, row + 1, maxOf(labels.total, labels.count))
    val haptics = LocalHapticFeedback.current
    var last by remember { mutableStateOf(word) }
    LaunchedEffect(word) {
        if (word != last && word != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        last = word
    }
    val colors = MaterialTheme.colorScheme
    // One letter stands large; a month or a number is a line of text.
    val style = if (text.length <= 2) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium
    val room = Modifier.sizeIn(minWidth = ThumbLength, minHeight = ThumbLength)
    val words: @Composable (Color) -> Unit = { ink ->
        Text(text, Modifier.padding(horizontal = 14.dp), style = style, fontWeight = FontWeight.Bold, color = ink, maxLines = 1, softWrap = false)
    }
    when {
        isBrutalDesign() -> Box(
            modifier.drawBehind { drawRect(colors.outline, Offset(BrutalTokens.Shadow.toPx(), BrutalTokens.Shadow.toPx())) }
                .background(BrutalPalette.Yellow).border(BrutalTokens.Border, colors.outline).then(room),
            contentAlignment = Alignment.Center,
        ) { words(BrutalPalette.Ink) }
        isMaterialDesign() -> Box(
            modifier.background(colors.primary, RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12, bottomStartPercent = 50)).then(room),
            contentAlignment = Alignment.Center,
        ) { words(colors.onPrimary) }
        else -> {
            val shape = if (isAppleDesign()) MeloLayout.CardShape else MeloLayout.PanelShape
            Box(modifier.shadow(6.dp, shape).background(colors.inverseSurface, shape).then(room), contentAlignment = Alignment.Center) {
                words(colors.inverseOnSurface)
            }
        }
    }
}
