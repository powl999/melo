/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.sharedui.components.SEGMENT_ROW_GAP
import `in`.melo.sharedui.components.SegmentPlace
import `in`.melo.sharedui.components.segmentPlace
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign

/** Where the row being drawn falls in its group; a row outside any slot stands alone. */
val LocalRowPlace = compositionLocalOf { SegmentPlace.ONLY }

/** What a ruled row draws besides the line under it. */
class RowLines(
    /** The line over it, for the first row of a list. */
    val over: Boolean = false,
    /** The lines at its sides, for a list set in from the page's edges. */
    val sides: Boolean = false,
)

val LocalRowLines = compositionLocalOf { RowLines() }

private val PageEdge = 16.dp

/**
 * One item of a lazy list as row [index] of a group of [count], without gathering the rows into
 * one item: Google's segmented list, or Neo-Brutalism's ruled one, which runs to the page's edges.
 * The other themes draw [content] as it is.
 */
@Composable
fun RowSlot(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    /** The page edge, for a list that runs the full width; less where the list is inset already. */
    gutter: Dp = PageEdge,
    content: @Composable () -> Unit,
) {
    when {
        isMaterialDesign() -> Box(modifier.fillMaxWidth().padding(horizontal = gutter, vertical = SEGMENT_ROW_GAP / 2)) {
            CompositionLocalProvider(LocalRowPlace provides segmentPlace(index, count), content = content)
        }
        isBrutalDesign() -> Box(modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalRowLines provides RowLines(over = index == 0, sides = gutter < PageEdge), content = content)
        }
        else -> content()
    }
}
