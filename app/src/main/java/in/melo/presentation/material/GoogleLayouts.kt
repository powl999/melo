/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.components.DIAL_SLOT_BLANK
import `in`.melo.presentation.components.DIAL_SLOT_HISTORY
import `in`.melo.presentation.components.DIAL_SLOT_LUCKY
import `in`.melo.presentation.components.dialSlots
import `in`.melo.sharedui.adaptive.PagesLaneMinWidth
import `in`.melo.sharedui.components.SegmentPlace
import `in`.melo.sharedui.components.segmentPlace

/*
 * The Google theme's layout rules, as plain functions so they can be tested without a screen.
 */

/** Where the tabs are drawn. */
enum class GoogleNavigation { BAR, RAIL }

val GoogleRailWidth: Dp = 80.dp

/** From this width a window holds a rail beside its pages. */
val GoogleRailMinWindow: Dp = 600.dp

/**
 * A rail on a wide window or a phone on its side ([short]), the bottom bar otherwise. With the side
 * player docked ([pane] wide) the rail appears only while the pages keep [PagesLaneMinWidth].
 */
fun googleNavigation(window: Dp, short: Boolean, pane: Dp?): GoogleNavigation = when {
    pane != null -> if (window - pane - GoogleRailWidth >= PagesLaneMinWidth) GoogleNavigation.RAIL else GoogleNavigation.BAR
    short || window >= GoogleRailMinWindow -> GoogleNavigation.RAIL
    else -> GoogleNavigation.BAR
}

/** How a page of the Google Speed Dial is laid out. */
enum class GoogleDialShape {
    /** The large tile and two square ones on top, the compact tiles under them. */
    UPRIGHT,

    /** The large and square tiles at the start, the compact ones beside them. */
    WIDE,
}

val GoogleDialWideLane: Dp = 720.dp
val GoogleDialMaxWidth: Dp = 840.dp
val GoogleDialHeroMaxHeight: Dp = 240.dp

/** [lane] is the full width the pages have, margins included. */
fun googleDialShape(lane: Dp, short: Boolean): GoogleDialShape =
    if (short || lane >= GoogleDialWideLane) GoogleDialShape.WIDE else GoogleDialShape.UPRIGHT

/** The large tile and the two square ones that lead every page. */
const val GOOGLE_DIAL_LEAD = 3

/** Rows of compact tiles for the "rows" setting: today's four rows make three here, three make two. */
fun googleDialPillRows(rows: Int): Int = (rows - 1).coerceIn(2, 3)

/** Places on a page: nine for four rows, seven for three. */
fun googleDialPageSize(rows: Int): Int = GOOGLE_DIAL_LEAD + googleDialPillRows(rows) * 2

/** Suggestions stop at this many pages; pins add as many as they need. */
const val GOOGLE_DIAL_MAX_PAGES = 4

const val GOOGLE_SLOT_BLANK = DIAL_SLOT_BLANK
const val GOOGLE_SLOT_LUCKY = DIAL_SLOT_LUCKY
const val GOOGLE_SLOT_HISTORY = DIAL_SLOT_HISTORY

/** What is in each place of the Google Speed Dial: [dialSlots] on its pages, always ending on a full one where it can. */
fun googleDialSlots(
    count: Int,
    lucky: Boolean,
    history: Boolean,
    rows: Int,
    isPinned: (Int) -> Boolean = { false },
): IntArray {
    val page = googleDialPageSize(rows)
    val actions = (if (lucky) 1 else 0) + (if (history) 1 else 0)
    return dialSlots(count, lucky, history, page, most = page * GOOGLE_DIAL_MAX_PAGES - actions, trim = true, isPinned)
}

/**
 * Where each entry of a mixed list falls in its group of rows. [isRow] is false for a heading,
 * which has no place and ends the group above it; [startsGroup] begins a new group at a row.
 */
fun googleRowPlaces(count: Int, isRow: (Int) -> Boolean, startsGroup: (Int) -> Boolean = { false }): List<SegmentPlace?> {
    val places = arrayOfNulls<SegmentPlace>(count)
    var at = 0
    while (at < count) {
        if (!isRow(at)) { at++; continue }
        var end = at + 1
        while (end < count && isRow(end) && !startsGroup(end)) end++
        for (row in at until end) places[row] = segmentPlace(row - at, end - at)
        at = end
    }
    return places.asList()
}

/** A page of the Speed Dial: the entries in its large and square tiles, and what its compact tiles hold. */
class GoogleDialPage(val lead: List<Int>, val compact: List<Int>)

/** Splits a page's [slots]. The dice and History are always compact, and an empty place is not drawn. */
fun googleDialPage(slots: List<Int>): GoogleDialPage {
    val lead = slots.take(GOOGLE_DIAL_LEAD).takeWhile { it >= 0 }
    return GoogleDialPage(lead, slots.drop(lead.size).filter { it != GOOGLE_SLOT_BLANK })
}
