/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import `in`.melo.data.model.SyncedWord
import com.atilika.kuromoji.TokenizerBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chinese with a small table of sounds, and Japanese with the dictionary people download. */
class EastAsianLatinTest {
    private val sounds = HanSounds { c ->
        val at = "我的月亮代表心爱你乐绿女没有觉睡大长夜".indexOf(c)
        "wo de yue liang dai biao xin ai ni le lü nü mei you jue shui da zhang ye".split(' ').getOrNull(at).takeIf { at >= 0 }
    }

    private fun check(writer: (String) -> LatinWriter, vararg lines: Pair<String, String>) {
        val wrong = lines.mapNotNull { (from, expected) ->
            val latin = writer(from).write(from)
            assertEquals(latin.text, latin.source.indices.joinToString("") { latin.slice(it, it + 1) })
            if (latin.text == expected) null else "$from: ${latin.text}, expected $expected"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun chinese() = check(
        { LatinWriter(it, sounds) { null } },
        "月亮代表我的心" to "yue liang dai biao wo de xin", "我爱你，baby" to "wo ai ni, baby", "我爱你 baby" to "wo ai ni baby",
        "love我" to "love wo", "音乐" to "yin yue", "长夜" to "chang ye", "长大" to "zhang da", "绿" to "lü", "睡觉（我）" to "shui jiao (wo)",
        "사랑我" to "sarang我",
    )

    @Test
    fun aFewKanaDoNotMakeAChineseSongJapanese() {
        val song = "我の心\n月亮代表我的心\n我爱你"
        assertEquals("wo no xin", LatinWriter(song, sounds) { null }.write("我の心").text)
        assertEquals("wo ai ni", LatinWriter(song, sounds) { null }.write("我爱你").text)
        assertFalse(LatinWriter(song, sounds) { null }.needsDictionary)
    }

    @Test
    fun tonesGoAndTheDotsStay() =
        assertEquals("lü nü hao yi", HanSounds.withoutTone("lǜ nǚ hǎo yī"))

    @Test
    fun japanese() = check(
        { LatinWriter("$it\n愛してる", sounds) { reader } },
        "君の名は" to "kimi no na wa", "愛してる" to "aishiteru", "夜に駆ける" to "yoru ni kakeru", "君が好きだ" to "kimi ga suki da",
        "言った" to "itta", "待って" to "matte", "忘れられない" to "wasurerarenai", "夢ならばどれほどよかったでしょう" to "yume naraba dorehodo yokatta deshou",
        "空を見上げて" to "sora o miagete", "愛してる baby" to "aishiteru baby", "きっとまた会える" to "kitto mata aeru",
        "東京、大阪。" to "toukyou, oosaka.", "歯" to "ha", "hello" to "hello",
    )

    @Test
    fun aLineOfKanjiAloneIsReadAsTheSongIs() =
        assertEquals("sekai", LatinWriter("世界\n君を愛してる", sounds) { reader }.write("世界").text)

    @Test
    fun withoutTheDictionaryKanjiStay() {
        val writer = LatinWriter("愛してる\nさくら", sounds) { null }
        assertEquals("愛してる", writer.write("愛してる").text)
        assertEquals("sakura", writer.write("さくら").text)
        assertTrue(writer.needsDictionary)
    }

    @Test
    fun timedPiecesKeepTheirMomentsAndGetTheirSpaces() {
        val chinese = listOf("我", "爱", "你").mapIndexed { i, c -> SyncedWord(i * 100, c, startsNewWord = i == 0) }
        assertEquals(
            listOf(SyncedWord(0, "wo"), SyncedWord(100, "ai"), SyncedWord(200, "ni")),
            LatinLyrics.words(chinese, LatinWriter("我爱你", sounds) { null }),
        )
        val japanese = listOf("食", "べ", "た", "い").mapIndexed { i, c -> SyncedWord(i * 100, c, startsNewWord = i == 0) }
        assertEquals(
            listOf(SyncedWord(0, "ta"), SyncedWord(100, "be", startsNewWord = false), SyncedWord(200, "ta", startsNewWord = false), SyncedWord(300, "i", startsNewWord = false)),
            LatinLyrics.words(japanese, LatinWriter("食べたい", sounds) { reader }),
        )
    }

    private companion object {
        val reader by lazy {
            DictionaryReader { name -> TokenizerBase::class.java.classLoader!!.getResourceAsStream(JapaneseDictionary.FOLDER + name)!! }
        }
    }
}
