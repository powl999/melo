/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import `in`.melo.data.preferences.AppSettings.Companion.TAB_EXPLORE
import `in`.melo.data.preferences.AppSettings.Companion.TAB_HOME
import `in`.melo.data.preferences.AppSettings.Companion.TAB_LIBRARY
import `in`.melo.data.preferences.AppSettings.Companion.TAB_PODCASTS
import `in`.melo.data.preferences.AppSettings.Companion.TAB_SEARCH
import org.junit.Assert.assertEquals
import org.junit.Test

class NavTabsTest {
    @Test fun exploreIsOffTheBarByDefault() {
        assertEquals(listOf(TAB_HOME, TAB_SEARCH, TAB_LIBRARY, TAB_PODCASTS), AppSettings().navBarTabs())
    }

    @Test fun startFallsBackToTheFirstTabWhenTheChosenOneIsOff() {
        assertEquals(TAB_HOME, AppSettings(defaultTab = TAB_EXPLORE).startTab())
        assertEquals(TAB_EXPLORE, AppSettings(defaultTab = TAB_EXPLORE).withNavTabShown(TAB_EXPLORE, true).startTab())
    }

    @Test fun movingSwapsNeighboursAndStopsAtTheEnds() {
        val moved = AppSettings().withNavTabMoved(TAB_LIBRARY, -1)
        assertEquals(listOf(TAB_HOME, TAB_LIBRARY, TAB_SEARCH, TAB_PODCASTS), moved.navBarTabs())
        assertEquals(moved, moved.withNavTabMoved(TAB_HOME, -1))
    }

    @Test fun homeAndLibraryCannotBeHidden() {
        val s = AppSettings().withNavTabShown(TAB_HOME, false).withNavTabShown(TAB_LIBRARY, false)
        assertEquals(listOf(TAB_HOME, TAB_SEARCH, TAB_LIBRARY, TAB_PODCASTS), s.navBarTabs())
    }

    @Test fun spokenWordTabGoesWhenBothAreOff() {
        val s = AppSettings(podcastsEnabled = false, audiobooksEnabled = false)
        assertEquals(listOf(TAB_HOME, TAB_SEARCH, TAB_LIBRARY), s.navBarTabs())
        assertEquals(listOf(TAB_HOME, TAB_SEARCH, TAB_LIBRARY, TAB_PODCASTS), s.copy(audiobooksEnabled = true).navBarTabs())
    }

    @Test fun savedSettingsKeepTheBar() {
        val s = AppSettings().withNavTabMoved(TAB_PODCASTS, -2).withNavTabShown(TAB_SEARCH, false).copy(podcastsEnabled = false)
        assertEquals(s.navBarTabs(), AppSettings.fromJson(s.toJson()).navBarTabs())
        assertEquals(false, AppSettings.fromJson(s.toJson()).podcastsEnabled)
    }
}
