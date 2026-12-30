/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import `in`.melo.data.model.Lyrics
import `in`.melo.data.model.SyncedWord
import `in`.melo.data.preferences.AppSettings
import `in`.melo.presentation.components.pickableLyricLines
import `in`.melo.utils.LyricsUtils
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LatinLyricsTest {
    private val wordTimed = LyricsUtils.parseLyrics(
        "[00:10.00]<00:10.00>तेरा <00:10.50>प्यार\n[00:12.00]<00:12.00>한<00:12.20>국<00:12.40>어 <00:12.80>노래\n[00:14.00]Hello",
    )

    @Test
    fun underKeepsTheLineAndItsTimings() {
        val shown = LatinLyrics.apply(wordTimed, LatinLyricsMode.Under).synced!!
        assertEquals(listOf("tera pyaar", "hangugeo norae", null), shown.map { it.romanization })
        assertEquals(wordTimed.synced!!.map { it.line to it.words }, shown.map { it.line to it.words })
    }

    @Test
    fun insteadKeepsEveryPieceOnItsMoment() {
        val shown = LatinLyrics.apply(wordTimed, LatinLyricsMode.Instead).synced!!
        assertEquals(listOf(10_000 to "tera", 10_500 to "pyaar"), shown[0].words!!.map { it.time to it.word })
        // Korean sounds carry across syllables, so the pieces are cut from the whole word.
        assertEquals(
            listOf(12_000 to "han", 12_200 to "gu", 12_400 to "geo", 12_800 to "norae"),
            shown[1].words!!.map { it.time to it.word },
        )
        assertEquals(listOf(true, false, false, true), shown[1].words!!.map { it.startsNewWord })
        assertEquals("Hello", shown[2].line)
        assertTrue(shown.all { it.romanization == null })
    }

    @Test
    fun aPieceSungIntoItsNeighbourIsDropped() {
        val words = listOf(SyncedWord(0, "き"), SyncedWord(200, "ゃ", startsNewWord = false), SyncedWord(400, "く", startsNewWord = false))
        assertEquals(
            listOf(SyncedWord(0, "kya"), SyncedWord(400, "ku", startsNewWord = false)),
            LatinLyrics.words(words, LatinWriter("")),
        )
    }

    @Test
    fun plainLyrics() {
        val lyrics = Lyrics(plain = listOf("दिल", "", "ok", "दिल\nheart"))
        val under = LatinLyrics.apply(lyrics, LatinLyricsMode.Under)
        assertEquals(lyrics.plain, under.plain)
        assertEquals(listOf("dil", null, null, "dil"), under.plainLatin)
        val instead = LatinLyrics.apply(lyrics, LatinLyricsMode.Instead)
        assertEquals(listOf("dil", "", "ok", "dil\nheart"), instead.plain)
        assertNull(instead.plainLatin)
    }

    @Test
    fun shareLinesCarryTheLatinLetters() {
        fun picked(lyrics: Lyrics, synced: Boolean) =
            pickableLyricLines(lyrics, synced, showTranslation = true, hasTranslated = false).map { it.text to it.subText }
        assertEquals("तेरा प्यार" to "tera pyaar", picked(LatinLyrics.apply(wordTimed, LatinLyricsMode.Under), true).first())
        assertEquals("tera pyaar" to null, picked(LatinLyrics.apply(wordTimed, LatinLyricsMode.Instead), true).first())
        val plain = Lyrics(plain = listOf("दिल"))
        assertEquals("दिल" to "dil", picked(LatinLyrics.apply(plain, LatinLyricsMode.Under), false).single())
    }

    @Test
    fun aTranslationStaysATranslation() {
        // A line that brought its own translation: the English is not taken for Latin letters.
        val lyrics = LyricsUtils.parseLyrics("[00:01.00]दिल\n[00:01.00]Heart")
        assertEquals("दिल" to "Heart", pickableLyricLines(lyrics, false, showTranslation = true, hasTranslated = true).single().let { it.text to it.subText })
    }

    @Test
    fun availableOnlyWhereSomethingChanges() = runBlocking {
        assertTrue(LatinLyrics.isAvailable(wordTimed))
        assertTrue(LatinLyrics.isAvailable(Lyrics(plain = listOf("hello", "мир"))))
        assertFalse(LatinLyrics.isAvailable(Lyrics(plain = listOf("hello", "我爱你"))))
        // Kanji can be read once their dictionary is here, so the choice is offered.
        assertTrue(LatinLyrics.isAvailable(Lyrics(plain = listOf("hello", "君の名は"))))
        assertFalse(LatinLyrics.isAvailable(Lyrics()))
        assertSame(wordTimed, LatinLyrics.shown(wordTimed, LatinLyricsMode.Off))
    }

    @Test
    fun offUntilChosenAndKept() {
        assertEquals(LatinLyricsMode.Off, LatinLyricsMode.of(AppSettings().lyricsLatin))
        assertEquals(LatinLyricsMode.Off, LatinLyricsMode.of("something newer"))
        val chosen = AppSettings(lyricsLatin = LatinLyricsMode.Instead.key)
        assertEquals(chosen.lyricsLatin, AppSettings.fromJson(JSONObject(chosen.toJson().toString())).lyricsLatin)
    }
}
