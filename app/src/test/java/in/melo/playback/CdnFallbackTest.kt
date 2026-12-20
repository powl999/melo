package `in`.melo.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException

class CdnFallbackTest {
    private val url = "https://rr4---sn-2oh0j5-53.googlevideo.com/videoplayback?expire=1&mn=sn-2oh0j5-53%2Csn-4g5lznek&itag=251"

    @Test
    fun alternativesAreTheOtherNodesThenTheRedirector() {
        assertEquals(
            listOf(
                "https://rr4---sn-4g5lznek.googlevideo.com/videoplayback?expire=1&mn=sn-2oh0j5-53%2Csn-4g5lznek&itag=251",
                "https://redirector.googlevideo.com/videoplayback?expire=1&mn=sn-2oh0j5-53%2Csn-4g5lznek&itag=251",
            ),
            CdnFallback.alternatives(url),
        )
    }

    @Test
    fun otherHostsHaveNoAlternatives() {
        assertEquals(emptyList<String>(), CdnFallback.alternatives("https://example.com/a.webm"))
    }

    @Test
    fun aDeadHostIsSkippedNextTime() {
        val other = "https://rr2---sn-aaaa.googlevideo.com/videoplayback?mn=sn-aaaa,sn-bbbb"
        assertEquals(other, CdnFallback.preferred(other))
        CdnFallback.markDead(other)
        assertEquals("https://rr2---sn-bbbb.googlevideo.com/videoplayback?mn=sn-aaaa,sn-bbbb", CdnFallback.preferred(other))
    }

    @Test
    fun onlyConnectFailuresCountAsUnreachable() {
        assertTrue(CdnFallback.isUnreachable(java.io.IOException(SocketTimeoutException("failed to connect to host"))))
        assertTrue(CdnFallback.isUnreachable(java.io.IOException(java.net.ConnectException("refused"))))
        assertFalse(CdnFallback.isUnreachable(java.io.IOException(SocketTimeoutException("timeout"))))
        assertFalse(CdnFallback.isUnreachable(java.io.IOException("other")))
    }
}
