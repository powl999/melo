/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.jiosaavn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class JioSaavnTest {
    @Test
    fun rewritesTo320OnlyWhenTheCatalogueHasIt() {
        val url = "https://aac.saavncdn.com/123/abc_96.mp4"
        assertEquals(SaavnStream("https://aac.saavncdn.com/123/abc_320.mp4", 320), selectBestSaavnStream(url, true))
        assertEquals(SaavnStream(url, 96), selectBestSaavnStream(url, false))
    }

    @Test
    fun keepsTheQueryAfterTheFileName() {
        val best = selectBestSaavnStream("https://aac.saavncdn.com/1/x_160.mp4?token=t&exp=9", true)
        assertEquals("https://aac.saavncdn.com/1/x_320.mp4?token=t&exp=9", best?.url)
        assertEquals(320, best?.kbps)
    }

    @Test
    fun anUnknownAddressClaimsNoBitrate() {
        assertEquals(SaavnStream("https://example.org/a.mp4", null), selectBestSaavnStream("https://example.org/a.mp4", true))
        assertNull(selectBestSaavnStream("", true))
    }

    @Test
    fun explicitRowsComeFirstAndTheRestKeepTheirOrder() {
        val rows = listOf(SaavnSong(id = "a"), SaavnSong(id = "b", explicitContent = "1"), SaavnSong(id = "c"))
        assertEquals(listOf("b", "a", "c"), prioritizeExplicit(rows).map { it.id })
    }

    @Test
    fun decryptsTheMediaAddress() {
        val plain = "https://aac.saavncdn.com/1/x_96.mp4"
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec("38346591".toByteArray(), "DES"))
        val encrypted = Base64.getEncoder().encodeToString(cipher.doFinal(plain.toByteArray()))
        assertEquals(plain, JioSaavn.decrypt(encrypted))
    }

    @Test
    fun artworkIsTheLargeCoverOverHttps() {
        assertEquals("https://c.saavncdn.com/1/x-500x500.jpg", saavnArtwork("http://c.saavncdn.com/1/x-150x150.jpg"))
        assertNull(saavnArtwork(""))
    }

    @Test
    fun rowsCarryTheUnescapedTitleAndLength() {
        val row = JioSaavn.rowOf(SaavnSong(id = "x", title = "Rock &amp; Roll &quot;Live&quot;",
            moreInfo = SaavnMoreInfo(duration = "245", has320 = "true",
                artistMap = SaavnArtistMap(listOf(SaavnArtist(name = "A"), SaavnArtist(name = "B"))))))
        assertEquals("Rock & Roll \"Live\"", row.title)
        assertEquals("A, B", row.artist)
        assertEquals(245, row.durationSec)
        assertEquals("320 kbps", row.audioQuality)
    }
}
