/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceCatalogueCountryTest {
    @Test fun networkCountryTakesPriorityOverSimTimezoneAndLanguage() {
        assertEquals("IN", deviceCatalogueCountry(listOf("in", "gb", "US", "FR")))
    }

    @Test fun wifiOnlyDeviceUsesTheFirstAvailableCountry() {
        assertEquals("IN", deviceCatalogueCountry(listOf(null, "", "IN", "US")))
        assertEquals("FR", deviceCatalogueCountry(listOf(null, null, "001", " fr ")))
    }

    @Test fun invalidOrAbsentValuesUseTheExistingDiscoveryFallback() {
        assertEquals("IN", deviceCatalogueCountry(listOf(null, "", "001", "U1", "IND")))
        assertEquals("IN", deviceCatalogueCountry(emptyList()))
    }

    @Test fun regionsYouTubeDoesNotServeFallThroughToTheNextClue() {
        // An Iranian SIM on a VPN with an English (US) phone: YouTube answers 400 to gl=IR.
        assertEquals("US", deviceCatalogueCountry(listOf("ir", "ir", "IR", "US", "US")))
        assertEquals("IN", deviceCatalogueCountry(listOf("CU", "KP", "SY", "CN")))
    }

    @Test fun languagesYouTubeDoesNotTakeBecomeEnglish() {
        assertEquals("fa", catalogueLanguageFor("fa"))
        assertEquals("in", catalogueLanguageFor("in"))
        assertEquals("en", catalogueLanguageFor("ckb"))
        assertEquals("en", catalogueLanguageFor("so"))
        assertEquals("en", catalogueLanguageFor(null))
    }
}
