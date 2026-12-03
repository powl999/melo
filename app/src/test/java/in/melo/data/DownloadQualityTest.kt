/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import `in`.melo.data.preferences.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadQualityTest {
    @Test
    fun losslessIsADownloadRungAndUnknownKeysReadHigh() {
        assertEquals(AudioQuality.LOSSLESS, AudioQuality.ofDownload("lossless"))
        assertEquals(AudioQuality.LOSSLESS, AudioQuality.DownloadRungs.last())
        assertEquals(AudioQuality.HIGH, AudioQuality.ofDownload("very_high"))
        assertEquals(AudioQuality.HIGH, AudioQuality.ofDownload(""))
        assertEquals(AudioQuality.LOW, AudioQuality.ofDownload("low"))
    }

    @Test
    fun cappedRungsKeepTheirCeiling() {
        assertEquals(72_000L, AudioQuality.ofDownload("low").ceiling)
        assertEquals(136_000L, AudioQuality.ofDownload("normal").ceiling)
        assertNull(AudioQuality.ofDownload("high").ceiling)
        // Lossless without an add-on's file keeps the full YouTube Music file.
        assertNull(AudioQuality.ofDownload("lossless").ceiling)
    }

    @Test
    fun bothNetworksSurviveSaving() {
        val saved = AppSettings(downloadQualityWifi = "normal", downloadQualityMobile = "low")
        val read = AppSettings.fromJson(saved.toJson())
        assertEquals("normal", read.downloadQualityWifi)
        assertEquals("low", read.downloadQualityMobile)
    }
}
