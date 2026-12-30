/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.ui.unit.dp
import `in`.melo.presentation.components.foldedTabFootprint
import `in`.melo.presentation.components.foldedTabGap
import `in`.melo.presentation.components.miniPlayerBottomSpacer
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.resolveNavBarContentHeight
import `in`.melo.presentation.components.scoped.dialPanelCorner
import `in`.melo.presentation.components.splitNavBarWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The console's numbers: the tab row and the mini player joined at the bottom of the window. */
class BrutalConsoleTest {
    @Test fun theTabRowIsOneHeightWithOrWithoutNames() {
        assertEquals(56.dp, resolveNavBarContentHeight(compactMode = false, brutal = true))
        assertEquals(56.dp, resolveNavBarContentHeight(compactMode = true, brutal = true))
    }

    @Test fun theMiniPlayerStandsOnTheRowAndFoldsOntoIt() {
        for (inset in listOf(0.dp, 24.dp, 48.dp)) {
            val row = resolveNavBarContentHeight(false, brutal = true)
            // Open: straight on top of the tab row, so the two take 112 together.
            assertEquals(112.dp + inset, row + inset + miniPlayerBottomSpacer(true) + MiniPlayerHeight)
            // Folded: the main screen's own formula lands it exactly in the row.
            assertEquals(inset, inset + row / 2 - MiniPlayerHeight / 2 - miniPlayerBottomSpacer(true))
        }
    }

    @Test fun foldedAndOnItsSideTheCellsTouchTheMiniPlayer() {
        assertEquals(64.dp, foldedTabFootprint(true))
        assertEquals(0.dp, foldedTabGap(true))
        assertEquals(256.dp, splitNavBarWidth(4, brutal = true))
    }

    @Test fun theSheetStaysSquareAllTheWay() {
        for (step in 0..10) assertEquals(0.dp, dialPanelCorner(16.dp, step / 10f, brutal = true))
    }

    @Test fun theOtherLooksKeepTheirNumbers() {
        assertEquals(80.dp, resolveNavBarContentHeight(false, brutal = false))
        assertEquals(64.dp, resolveNavBarContentHeight(true, brutal = false))
        assertEquals(8.dp, miniPlayerBottomSpacer(false))
        assertEquals(64.dp, foldedTabFootprint(false))
        assertEquals(8.dp, foldedTabGap(false))
        assertEquals(264.dp, splitNavBarWidth(4, brutal = false))
        assertEquals(22.dp, dialPanelCorner(16.dp, 0.8f, brutal = false))
    }

    @Test fun openCellsShareTheWholeWidthWithoutHoles() {
        for (width in listOf(1080, 1079, 720)) for (count in 1..5) for (before in listOf(0, 90)) {
            val cells = tabCells(count, 0, width, 192, 0f, before, 90)
            assertEquals(0, cells.first().x)
            assertEquals(width, cells.last().let { it.x + it.width })
            cells.zipWithNext { a, b -> assertEquals(a.x + a.width, b.x) }
        }
    }

    @Test fun foldingLeavesOnlyTheCurrentCellInTheBar() {
        for (current in 0..3) {
            for (step in 0..20) tabCells(4, current, 1080, 192, step / 20f).zipWithNext { a, b -> assertEquals(a.x + a.width, b.x) }
            val done = tabCells(4, current, 1080, 192, 1f)
            assertEquals(TabCell(0, 192), done[current])
            assertEquals(192, consoleTabsWidth(1080, 4, 192, 1f, split = false))
            done.forEachIndexed { i, cell -> if (i != current) assertTrue(cell.x + cell.width <= 0 || cell.x >= 192) }
        }
    }

    @Test fun onItsSideTheBarNarrowsToItsCells() {
        assertEquals(2340, consoleTabsWidth(2340, 4, 192, 0f, split = true))
        assertEquals(90 + 768, consoleTabsWidth(2340, 4, 192, 1f, split = true, before = 90))
    }

    @Test fun aTabKeepsItsColourWhereverItStands() {
        val routes = listOf("home", "search", "library", "podcasts")
        assertEquals(4, routes.map { brutalTabColor(it) }.toSet().size)
        assertTrue(brutalTabColor("settings") == null && brutalTabColor(null) == null)
    }
}
