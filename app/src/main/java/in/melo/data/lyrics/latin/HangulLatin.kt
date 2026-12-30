/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

/** Korean in the Revised Romanization, spelled as it is said where one syllable meets the next. */
internal object HangulLatin {
    private const val FIRST = 0xAC00
    private const val VOWELS = 21
    private const val FINALS = 28

    private val onsets = "g kk n d tt r m b pp s ss - j jj ch k t p h".split(' ').map { if (it == "-") "" else it }
    private val vowels = "a ae ya yae eo e yeo ye o wa wae oe yo u wo we wi yu eu ui i".split(' ')

    /**
     * A final consonant: how it sounds when closed, and before a vowel the part that [stays] and
     * the part that [moves] on to start the next syllable.
     */
    private class Final(val closed: String, val stays: String, val moves: String, val hasH: Boolean = false)

    private val finals = listOf(
        Final("", "", ""),
        Final("k", "", "g"), Final("k", "", "kk"), Final("k", "k", "s"), // ㄱ ㄲ ㄳ
        Final("n", "", "n"), Final("n", "n", "j"), Final("n", "", "n", hasH = true), // ㄴ ㄵ ㄶ
        Final("t", "", "d"), Final("l", "", "r"), Final("k", "l", "g"), // ㄷ ㄹ ㄺ
        Final("m", "l", "m"), Final("l", "l", "b"), Final("l", "l", "s"), // ㄻ ㄼ ㄽ
        Final("l", "l", "t"), Final("p", "l", "p"), Final("l", "", "r", hasH = true), // ㄾ ㄿ ㅀ
        Final("m", "", "m"), Final("p", "", "b"), Final("p", "p", "s"), // ㅁ ㅂ ㅄ
        Final("t", "", "s"), Final("t", "", "ss"), Final("ng", "ng", ""), // ㅅ ㅆ ㅇ
        Final("t", "", "j"), Final("t", "", "ch"), Final("k", "", "k"), // ㅈ ㅊ ㅋ
        Final("t", "", "t"), Final("p", "", "p"), Final("t", "", "", hasH = true), // ㅌ ㅍ ㅎ
    )
    private const val RIEUL_GIYEOK = 9
    private val aspirated = mapOf("g" to "k", "d" to "t", "j" to "ch")
    private val nasalOf = mapOf("k" to "ng", "t" to "n", "p" to "m")

    fun write(source: String, from: Int, to: Int, out: LatinBuilder) {
        var onset = onsets[(source[from].code - FIRST) / (VOWELS * FINALS)]
        for (at in from until to) {
            val code = source[at].code - FIRST
            val vowel = vowelOf(code)
            val final = code % FINALS
            if (at + 1 == to) {
                out.put(at, at + 1, onset + vowel + finals[final].closed)
                return
            }
            val next = source[at + 1].code - FIRST
            val (coda, nextOnset) = meet(final, onsets[next / (VOWELS * FINALS)], vowelOf(next))
            out.put(at, at + 1, onset + vowel + coda)
            onset = nextOnset
        }
    }

    private fun vowelOf(code: Int): String = vowels[code % (VOWELS * FINALS) / FINALS]

    /** What [final] and the [onset] after it turn into when said together. */
    private fun meet(final: Int, onset: String, vowel: String): Pair<String, String> {
        val f = finals[final]
        val closed = f.closed
        return when {
            final == 0 -> "" to onset
            onset == "" -> f.stays to when {
                // "gachi", "haedoji": ㄷ and ㅌ soften before i.
                vowel == "i" && f.moves == "d" -> "j"
                vowel == "i" && f.moves == "t" -> "ch"
                else -> f.moves
            }
            // ㅎ hardens the consonant after it and is not heard itself: "joko", "anko".
            f.hasH && (onset in aspirated || onset == "s") ->
                (if (closed == "t") "" else closed) to (aspirated[onset] ?: onset)
            onset == "h" && f.moves == "j" -> f.stays to "ch"
            onset == "r" -> when (closed) {
                "n", "l" -> "l" to "l"
                else -> (nasalOf[closed] ?: closed) to "n"
            }
            onset == "n" && closed == "l" -> "l" to "l"
            onset == "n" || onset == "m" -> (nasalOf[closed] ?: closed) to onset
            // "ilgo": ㄺ keeps its l before another g.
            final == RIEUL_GIYEOK && onset == "g" -> "l" to onset
            else -> closed to onset
        }
    }
}
