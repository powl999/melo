/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import `in`.melo.data.repository.LyricsFormats
import `in`.melo.data.repository.LyricsMatching
import `in`.melo.data.repository.LyricsMatching.Candidate
import `in`.melo.data.repository.LyricsQuery
import `in`.melo.data.repository.QrcCipher
import `in`.melo.data.repository.firstWordTimed
import `in`.melo.utils.LyricsUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.DeflaterOutputStream

class LyricsFormatsTest {
    private fun deflate(text: String) = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(text.toByteArray()) } }.toByteArray()
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02X".format(it) }

    @Test fun qqBlocksOpenToWhatTheServiceMeant() {
        // The first block of a real file. Every compressed text starts with 78 and a check digit.
        val opened = QrcCipher.open("974AF30BA8959C90".chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        assertEquals(0x78, opened[0].toInt())
        assertEquals(0, ((opened[0].toInt() and 0xFF) * 256 + (opened[1].toInt() and 0xFF)) % 31)
    }

    @Test fun qqFileBecomesWords() {
        val document = "<?xml version=\"1.0\"?><QrcInfos><LyricInfo LyricCount=\"1\"><Lyric_1 LyricType=\"1\" LyricContent=\"[ti:Test]\n" +
            "[0,900]Test(0,300) - (300,100)Band(400,500)\n[1000,900]Words(1000,300)：(1300,50)Someone(1350,500)\n" +
            "[5000,1200]Green (5000,400)&quot;tea&quot; (5400,300)(hot)(5700,500)\n\"/></LyricInfo></QrcInfos>"
        val plain = deflate(document)
        val file = hex(QrcCipher.close(plain.copyOf((plain.size + 7) / 8 * 8)))
        val opened = LyricsFormats.openQrc(file)
        assertEquals(document, opened)
        val lrc = LyricsMatching.withoutCredits(LyricsFormats.qrcToLrc(opened!!)!!, LyricsQuery("Test", "Band", "", 10))
        assertEquals("[00:05.000]<00:05.000>Green <00:05.400>\"tea\" <00:05.700>(hot)", lrc)
        assertEquals(listOf("Green", "\"tea\"", "(hot)"), LyricsUtils.parseLyrics(lrc).synced!!.single().words!!.map { it.word })
        assertNull(LyricsFormats.openQrc("not a file"))
        assertNull(LyricsFormats.openQrc("00".repeat(16)))
    }

    @Test fun netEaseAndKuGouFilesBecomeWords() {
        assertEquals("[00:01.000]<00:01.000>Green <00:01.200>tea\n",
            LyricsFormats.yrcToLrc("{\"t\":0,\"c\":[{\"tx\":\"Words: \"}]}\n[1000,900](1000,200,0)Green (1200,700,0)tea\n"))
        assertNull(LyricsFormats.yrcToLrc("{\"t\":0,\"c\":[]}"))
        val krc = "[ti:Test]\n[offset:500]\n[1500,900]<0,200,0>Green <200,700,0>tea\n"
        assertEquals("[00:01.000]<00:01.000>Green <00:01.200>tea\n", LyricsFormats.krcToLrc(krc))
        val mask = "@Gaw^2tGQ61-".toByteArray() + byteArrayOf(0xCE.toByte(), 0xD2.toByte(), 0x6E, 0x69)
        val masked = "krc1".toByteArray() + deflate(krc).mapIndexed { i, b -> (b.toInt() xor mask[i % 16].toInt()).toByte() }
        assertEquals(krc, LyricsFormats.openKrc(masked))
        assertNull(LyricsFormats.openKrc("krc1broken".toByteArray()))
    }

    @Test fun lrcmuxKeepsWordsLinesAndPlainText() {
        assertEquals("[00:01.000]<00:01.000>Green <00:01.200>tea\n[00:03.000]Line only\n", LyricsFormats.lrcmuxToLrc(JSONArray(
            """[{"text":"Green tea","start":1000,"words":[{"text":"Green ","start":1000},{"text":"tea","start":1200}]},{"text":"Line only","start":3000},{"text":"","start":4000}]""")))
        assertEquals("One\nTwo", LyricsFormats.lrcmuxToLrc(JSONArray("""[{"text":"One"},{"text":"Two"}]""")))
        assertNull(LyricsFormats.lrcmuxToLrc(JSONArray()))
    }

    @Test fun lateSourcesAreAskedOnlyWithoutWordTimings() = runBlocking {
        val line = "[00:01.00]Green tea"
        val word = "[00:01.00]<00:01.00>Green <00:01.20>tea"
        var asked = 0
        val late: List<suspend () -> String?> = listOf({ asked++; "[00:02.00]<00:02.00>Late" })
        assertEquals(word, firstWordTimed(listOf({ line }, { word }), late)?.first)
        assertEquals(0, asked)
        // Only lines so far: they are shown at once, and the late source's words replace them.
        var shown = 0
        assertEquals("[00:02.00]<00:02.00>Late", firstWordTimed(listOf({ error("down") }, { line }), late, { shown++ })?.first)
        assertEquals(1, asked)
        assertEquals(1, shown)
        // An early source that hangs does not hold the late ones back.
        assertEquals("[00:02.00]<00:02.00>Late", withTimeout(5_000) {
            firstWordTimed(listOf({ delay(300); null }), late, lateMs = 20) }?.first)
        assertEquals(line, firstWordTimed(listOf({ "Green tea" }, { line }), listOf({ null }))?.first)
        assertNull(firstWordTimed(emptyList(), listOf({ null })))
    }

    @Test fun matchesAcrossScriptsOnlyWithTheSameLength() {
        val query = LyricsQuery("晴天", "Jay Chou", "", 269)
        assertEquals("1", LyricsMatching.pick(listOf(Candidate("1", "晴天", "周杰伦", 269.4)), query))
        assertNull(LyricsMatching.pick(listOf(Candidate("1", "晴天", "周杰伦", -1.0)), query))
        assertNull(LyricsMatching.pick(listOf(Candidate("1", "晴天", "Another Singer", 269.0)), query))
        assertNull(LyricsMatching.pick(listOf(Candidate("1", "晴天 (Live)", "周杰伦", 269.0)), query))
        assertEquals("2", LyricsMatching.pick(listOf(Candidate("1", "Song", "A", 182.0), Candidate("2", "Song", "A, B", 180.2)), LyricsQuery("Song", "B, A", "", 180)))
    }
}
