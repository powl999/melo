/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarOptionsTest {
    private val fresh = AppSettings()

    @Test fun aNewInstallKeepsTheTabsAndButtonsTheCarAlwaysHad() {
        assertEquals(listOf(CarTab.Home, CarTab.Liked, CarTab.Playlists, CarTab.Library), fresh.carTabList())
        assertEquals(listOf(CarButton.Like, CarButton.Shuffle, CarButton.Repeat, CarButton.Radio), fresh.carButtonList())
        assertFalse(fresh.carHoldToSeek)
        assertTrue(fresh.screenOnCars.isEmpty())
    }

    @Test fun libraryListsEverythingWithoutATab() {
        assertEquals(
            listOf(CarTab.Queue, CarTab.Recent, CarTab.Podcasts, CarTab.Audiobooks, CarTab.Downloads, CarTab.Albums, CarTab.Artists),
            fresh.carLibraryList(),
        )
        val changed = fresh.withCarTab(CarTab.Home, false).withCarTab(CarTab.Podcasts, true)
        assertEquals(listOf(CarTab.Liked, CarTab.Playlists, CarTab.Library, CarTab.Podcasts), changed.carTabList())
        assertTrue(CarTab.Home in changed.carLibraryList())
        assertFalse(CarTab.Podcasts in changed.carLibraryList())
    }

    @Test fun aFullScreenTakesNoFifthTabAndTheLastOneStays() {
        assertEquals(fresh.carTabList(), fresh.withCarTab(CarTab.Queue, true).carTabList())
        val one = CarTab.entries.fold(fresh) { s, tab -> if (tab == CarTab.Liked) s else s.withCarTab(tab, false) }
        assertEquals(listOf(CarTab.Liked), one.carTabList())
        assertEquals(listOf(CarTab.Liked), one.withCarTab(CarTab.Liked, false).carTabList())
    }

    @Test fun aTabSwitchedOffInMeloLeavesTheCar() {
        val podcastsOnly = fresh.copy(carTabs = "podcasts")
        assertEquals(listOf(CarTab.Podcasts), podcastsOnly.carTabList())
        assertEquals(fresh.carTabList(), podcastsOnly.copy(podcastsEnabled = false).carTabList())
        assertFalse(CarTab.Audiobooks in fresh.copy(audiobooksEnabled = false).carLibraryList())
    }

    @Test fun tabsAndButtonsMoveWithinTheirList() {
        assertEquals(listOf(CarTab.Liked, CarTab.Home, CarTab.Playlists, CarTab.Library), fresh.withCarTabMoved(CarTab.Home, 1).carTabList())
        assertEquals(fresh.carTabList(), fresh.withCarTabMoved(CarTab.Home, -1).carTabList())
        assertEquals(CarButton.Shuffle, fresh.withCarButtonMoved(CarButton.Like, 1).carButtonList().first())
    }

    @Test fun everyButtonCanBeOff() {
        val none = CarButton.entries.fold(fresh) { s, button -> s.withCarButton(button, false) }
        assertTrue(none.carButtonList().isEmpty())
        assertTrue(AppSettings.fromJson(none.toJson()).carButtonList().isEmpty())
    }

    @Test fun choicesSurviveBeingSavedAndUnknownNamesAreLeftOut() {
        val changed = fresh.withCarTabMoved(CarTab.Library, -1).withCarButton(CarButton.SkipAhead, true)
            .withScreenOnCar("My Car", true).copy(carHoldToSeek = true)
        val read = AppSettings.fromJson(changed.toJson())
        assertEquals(changed.carTabList(), read.carTabList())
        assertEquals(changed.carButtonList(), read.carButtonList())
        assertEquals(listOf("My Car"), read.screenOnCars)
        assertTrue(read.carHoldToSeek)
        assertEquals(listOf(CarTab.Queue), fresh.copy(carTabs = "radio, queue,queue").carTabList())
    }
}
