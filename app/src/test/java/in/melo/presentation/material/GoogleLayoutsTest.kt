/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.ui.unit.dp
import `in`.melo.sharedui.adaptive.sidePaneWidth
import `in`.melo.sharedui.adaptive.windowLayoutOf
import `in`.melo.sharedui.components.SegmentPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleLayoutsTest {
    private fun navigation(width: Int, height: Int): GoogleNavigation {
        val window = windowLayoutOf(width.dp, height.dp)
        return googleNavigation(window.width, short = window.isShortAndWide, pane = sidePaneWidth(window))
    }

    @Test fun phonesKeepTheBarAndWideWindowsGetTheRail() {
        assertEquals(GoogleNavigation.BAR, navigation(360, 780))
        assertEquals(GoogleNavigation.BAR, navigation(411, 891))
        assertEquals(GoogleNavigation.RAIL, navigation(600, 960))
        assertEquals(GoogleNavigation.RAIL, navigation(780, 360))
    }

    @Test fun theRailNeverSqueezesThePagesBesideTheSidePlayer() {
        assertEquals(GoogleNavigation.BAR, navigation(840, 720))
        assertEquals(GoogleNavigation.BAR, navigation(879, 720))
        assertEquals(GoogleNavigation.RAIL, navigation(880, 720))
        assertEquals(GoogleNavigation.RAIL, navigation(1000, 720))
        assertEquals(GoogleNavigation.RAIL, navigation(1920, 1080))
    }

    @Test fun theDialGoesSideBySideOnShortOrWideLanes() {
        listOf(360, 440, 520, 688, 719).forEach { assertEquals(GoogleDialShape.UPRIGHT, googleDialShape(it.dp, short = false)) }
        listOf(720, 1320).forEach { assertEquals(GoogleDialShape.WIDE, googleDialShape(it.dp, short = false)) }
        listOf(560, 700).forEach { assertEquals(GoogleDialShape.WIDE, googleDialShape(it.dp, short = true)) }
    }

    @Test fun everyPinIsOnTheDialOnceAndInOrder() {
        for (pins in listOf(0, 1, 2, 3, 9, 25, 31, 34, 40)) for (rows in 3..4) for (lucky in listOf(true, false)) for (history in listOf(true, false)) {
            val slots = googleDialSlots(pins, lucky, history, rows) { true }
            val label = "$pins pins, $rows rows, dice $lucky, history $history"
            assertEquals(label, (0 until pins).toList(), slots.filter { it >= 0 })
            assertEquals(label, if (lucky) 1 else 0, slots.count { it == GOOGLE_SLOT_LUCKY })
            assertEquals(label, if (history) 1 else 0, slots.count { it == GOOGLE_SLOT_HISTORY })
        }
    }

    @Test fun suggestionsFillWholePagesAndHoldAsMuchAsTheOtherDial() {
        assertEquals(34, googleDialSlots(60, lucky = true, history = true, rows = 4).count { it >= 0 })
        assertTrue(googleDialSlots(60, lucky = true, history = true, rows = 3).count { it >= 0 } >= 25)
        // Ten suggestions and two actions do not fill a second page of nine, so only one page shows.
        val slots = googleDialSlots(10, lucky = true, history = true, rows = 4)
        assertEquals(9, slots.size)
        assertEquals(7, slots.count { it >= 0 })
    }

    @Test fun pinsAreKeptWhenALastPageIsTrimmed() {
        val slots = googleDialSlots(12, lucky = true, history = true, rows = 4) { it < 10 }
        assertTrue(slots.toList().containsAll((0 until 10).toList()))
    }

    @Test fun theActionsKeepTheirPlaces() {
        val one = googleDialSlots(7, lucky = true, history = true, rows = 4)
        assertEquals(listOf(GOOGLE_SLOT_HISTORY, GOOGLE_SLOT_LUCKY), one.takeLast(2))
        val two = googleDialSlots(16, lucky = true, history = true, rows = 4)
        assertEquals(18, two.size)
        assertEquals(GOOGLE_SLOT_LUCKY, two[8])
        assertEquals(GOOGLE_SLOT_HISTORY, two.last())
        assertEquals(0, two.count { it == GOOGLE_SLOT_BLANK })
        assertEquals(0, googleDialSlots(0, lucky = false, history = false, rows = 4).size)
    }

    @Test fun headingsAndNewGroupsEndTheRowsAboveThem() {
        // Two played, the playing one, a heading, two queued, then the album in a group of its own.
        val entries = listOf(0, 1, 2, "queued", 3, 4, 5, "autoplay", 6)
        val places = googleRowPlaces(entries.size, isRow = { entries[it] is Int }, startsGroup = { entries[it] == 5 })
        assertEquals(
            listOf(
                SegmentPlace.FIRST, SegmentPlace.MIDDLE, SegmentPlace.LAST, null,
                SegmentPlace.FIRST, SegmentPlace.LAST, SegmentPlace.ONLY, null, SegmentPlace.ONLY,
            ),
            places,
        )
        assertEquals(emptyList<SegmentPlace?>(), googleRowPlaces(0, isRow = { true }))
    }

    @Test
    fun aDialPageLeadsWithItsFirstEntriesAndDropsBlanks() {
        val full = googleDialPage(listOf(0, 1, 2, 3, 4, GOOGLE_SLOT_LUCKY, GOOGLE_SLOT_HISTORY))
        assertEquals(listOf(0, 1, 2), full.lead)
        assertEquals(listOf(3, 4, GOOGLE_SLOT_LUCKY, GOOGLE_SLOT_HISTORY), full.compact)
        val short = googleDialPage(listOf(0, GOOGLE_SLOT_BLANK, GOOGLE_SLOT_BLANK, GOOGLE_SLOT_LUCKY))
        assertEquals(listOf(0), short.lead)
        assertEquals(listOf(GOOGLE_SLOT_LUCKY), short.compact)
        val actionsOnly = googleDialPage(listOf(GOOGLE_SLOT_LUCKY, GOOGLE_SLOT_HISTORY))
        assertEquals(emptyList<Int>(), actionsOnly.lead)
        assertEquals(listOf(GOOGLE_SLOT_LUCKY, GOOGLE_SLOT_HISTORY), actionsOnly.compact)
    }
}
