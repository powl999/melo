/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import java.text.Normalizer

/** Japanese kana in Hepburn spelling. */
internal object KanaLatin {
    private const val SMALL_TSU = 'っ'
    private const val N = 'ん'
    private const val LONG = 'ー'
    private const val HALF_LONG = '\uFF70'
    private const val HALF_VOICED = '\uFF9E'
    private const val HALF_PLOSIVE = '\uFF9F'

    private val kana: Map<Char, String> = buildMap {
        fun row(letters: String, latin: String) = letters.toList().zip(latin.split(' ')).forEach { (c, l) -> put(c, l) }
        row("あいうえおぁぃぅぇぉ", "a i u e o a i u e o")
        row("かきくけこがぎぐげご", "ka ki ku ke ko ga gi gu ge go")
        row("さしすせそざじずぜぞ", "sa shi su se so za ji zu ze zo")
        row("たちつてとだぢづでど", "ta chi tsu te to da ji zu de do")
        row("なにぬねの", "na ni nu ne no")
        row("はひふへほばびぶべぼぱぴぷぺぽ", "ha hi fu he ho ba bi bu be bo pa pi pu pe po")
        row("まみむめも", "ma mi mu me mo")
        row("やゆよゃゅょ", "ya yu yo ya yu yo")
        row("らりるれろ", "ra ri ru re ro")
        row("わゎゐゑをんゔゕゖ", "wa wa i e o n vu ka ke")
    }

    /** Sounds foreign words are written with, and a small vowel after them: "fa", "ti", "che". */
    private val foreignStems = setOf("fu", "vu", "te", "de", "to", "do", "shi", "chi", "ji", "tsu")

    /** Marks that belong to the kana before them. */
    fun isMark(c: Char) = c == LONG || c == HALF_VOICED || c == HALF_PLOSIVE

    fun write(source: String, from: Int, to: Int, out: LatinBuilder) {
        val word = String(CharArray(to - from) { hiragana(source[from + it]) })
        // Alone, は and へ are particles, said "wa" and "e"; は also ends the greetings.
        if (word == "は" || word == "へ") return out.put(from, to, if (word == "は") "wa" else "e")
        val greeting = word.endsWith("こんにちは") || word.endsWith("こんばんは")
        var vowel = ""
        var at = 0
        while (at < word.length) {
            val c = word[at]
            var length = 1
            val latin = when (c) {
                LONG -> vowel
                SMALL_TSU -> doubled(word.getOrNull(at + 1))
                N -> if (word.getOrNull(at + 1)?.let { sound(it).first() in "aiueoy" } == true) "n'" else "n"
                else -> {
                    val mark = word.getOrNull(at + 1)
                    val voiced = mark == HALF_VOICED || mark == HALF_PLOSIVE
                    if (voiced) length++
                    val plain = sound(if (voiced) voice(c, mark == HALF_PLOSIVE) else c)
                    val glided = word.getOrNull(at + length)?.let { glide(plain, it) }
                    if (glided != null) length++
                    if (greeting && at == word.lastIndex) "wa" else glided ?: plain
                }
            }
            out.put(from + at, from + at + length, latin)
            vowel = latin.takeLast(1).takeIf { it.isNotEmpty() && it in "aiueo" }.orEmpty()
            at += length
        }
    }

    /** One kana on its own. */
    fun sound(c: Char): String = kana[c] ?: c.toString()

    /** The small tsu doubles the consonant after it, which for ch is a t: "kitto", "matchi". */
    private fun doubled(next: Char?): String {
        val first = next?.let { sound(it).first() } ?: return ""
        return when {
            first == 'c' -> "t"
            first in 'a'..'z' && first !in "aiueon" -> first.toString()
            else -> ""
        }
    }

    /** [latin] said as one with the [small] kana after it: ki and small ya are "kya". */
    private fun glide(latin: String, small: Char): String? {
        val stem = latin.dropLast(1)
        return when (small) {
            'ゃ', 'ゅ', 'ょ' -> when {
                stem == "sh" || stem == "ch" || stem == "j" -> stem + sound(small).drop(1)
                latin.length > 1 && (latin.endsWith("i") || latin in foreignStems) -> stem + sound(small)
                else -> null
            }
            'ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ' -> when {
                latin == "u" && small in "ぃぇぉ" -> "w" + sound(small)
                latin in foreignStems -> stem + sound(small)
                else -> null
            }
            else -> null
        }
    }

    /** Katakana, full and half width, read as hiragana. */
    fun hiragana(c: Char): Char = when (c) {
        HALF_LONG -> LONG
        in '\uFF66'..'\uFF9D' -> hiragana(Normalizer.normalize(c.toString(), Normalizer.Form.NFKC)[0])
        in '\u30A1'..'\u30F6' -> c - 0x60
        else -> c
    }

    private fun voice(c: Char, plosive: Boolean): Char =
        Normalizer.normalize("$c${if (plosive) '\u309A' else '\u3099'}", Normalizer.Form.NFC)[0]
}
