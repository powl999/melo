/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics

import `in`.melo.data.model.Lyrics
import `in`.melo.data.model.SyncedLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class LyricsTranslationTest {
    @Test
    fun aChineseAnswerSplitsBackIntoItsLines() {
        // A zh-CN answer comes back with each marker closed by a second U+E000.
        val body = "\u4f60\u597d\n\uE0000001\uE000\n\u65e9\u4e0a\u597d\n\uE0000002\uE000\n[\u526f\u6b4c]"
        assertEquals(listOf("\u4f60\u597d", "\u65e9\u4e0a\u597d", "[\u526f\u6b4c]"), LyricsTranslation.splitMarked(body))
    }

    @Test
    fun otherAnswersStillSplit() {
        val body = "Bonjour\n\uE0000001\uE001\nIl fait beau aujourd'hui"
        assertEquals(listOf("Bonjour", "Il fait beau aujourd'hui"), LyricsTranslation.splitMarked(body))
    }

    @Test
    fun syncedLinesGetTheirTranslationAndBlankLinesKeepNone() {
        val lyrics = Lyrics(synced = listOf(SyncedLine(0, "Good morning"), SyncedLine(1000, ""), SyncedLine(2000, "See you soon")))
        val out = LyricsTranslation.apply(lyrics, listOf("Bonjour", null, "\u00c0 bient\u00f4t"))
        assertEquals("Bonjour", out.synced!![0].translation)
        assertNull(out.synced!![1].translation)
        assertEquals("\u00c0 bient\u00f4t", out.synced!![2].translation)
        assertEquals("Good morning", out.synced!![0].line)
    }

    @Test
    fun plainLyricsTranslateOnlyTheirFirstLine() {
        val lyrics = Lyrics(plain = listOf("Good morning\nan old translation", "See you soon"))
        assertEquals(listOf("Good morning", "See you soon"), LyricsTranslation.sourceLines(lyrics))
        val out = LyricsTranslation.apply(lyrics, listOf("Bonjour", "\u00c0 bient\u00f4t"))
        assertEquals(lyrics.plain, out.plain)
        assertEquals(listOf("Bonjour", "\u00c0 bient\u00f4t"), out.plainTranslations)
    }

    @Test
    fun theAppLanguageNamesChineseByScript() {
        assertEquals("zh-TW", LyricsTranslation.appTarget(Locale.forLanguageTag("zh-Hant")))
        assertEquals("zh-TW", LyricsTranslation.appTarget(Locale.forLanguageTag("zh-HK")))
        assertEquals("zh-CN", LyricsTranslation.appTarget(Locale.forLanguageTag("zh")))
        assertEquals("fr", LyricsTranslation.appTarget(Locale.forLanguageTag("fr-CA")))
    }
}
