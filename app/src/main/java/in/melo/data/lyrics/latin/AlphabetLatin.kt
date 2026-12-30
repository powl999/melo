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

private fun letterTable(pairs: String): Map<Char, String> = pairs.split(' ').chunked(2)
    .associate { (letter, latin) -> letter.single() to if (latin == "-") "" else latin }

/** The languages written in Cyrillic say some letters differently, so each has its own table. */
internal class CyrillicLatin private constructor(
    private val letters: Map<Char, String>,
    /** е is said "ye" at the start of a word and after a vowel. */
    private val softE: Boolean,
) {
    fun write(source: String, from: Int, to: Int, out: LatinBuilder) {
        for (at in from until to) {
            val low = source[at].lowercaseChar()
            val before = if (at > from) source[at - 1].lowercaseChar() else null
            val latin = when {
                low == 'е' && softE && (before == null || before in VOWELS_AND_SIGNS) -> "ye"
                // "novy", not "novyy".
                low == 'й' && letters[before] == "y" -> ""
                else -> letters[low] ?: source[at].toString()
            }
            out.put(at, at + 1, capitalsOf(source, at, latin))
        }
    }

    companion object {
        private const val VOWELS_AND_SIGNS = "аеёиоуыэюяіїєўъь"

        private val russian = letterTable(
            "а a б b в v г g д d е e ё yo ж zh з z и i й y к k л l м m н n о o п p р r с s т t у u ф f х kh " +
                "ц ts ч ch ш sh щ shch ъ - ы y ь - э e ю yu я ya і i ї yi є ye ґ g ў w ј j " +
                // Kazakh, Tatar, Kyrgyz and Mongolian letters.
                "ә a қ q ғ gh ң ng ү u ұ u ө o һ h җ j",
        )
        private val ukrainian = russian + letterTable("г h и y")
        private val belarusian = russian + letterTable("г h")
        private val bulgarian = russian + letterTable("щ sht ъ a х h")

        /** Serbian and Macedonian, in the Latin letters their speakers use. */
        private val southern = russian + letterTable("ж ž ч č ш š ц c х h љ lj њ nj ћ ć ђ đ џ dž ј j ѓ gj ќ kj ѕ dz")

        fun of(song: String): CyrillicLatin {
            val text = song.lowercase()
            fun has(letters: String) = text.any { it in letters }
            val hardSignIsVowel = text.indices.any { at -> text[at] == 'ъ' && text.getOrNull(at + 1)?.let { it in "еёюя" } != true }
            return when {
                has("ђћџљњјѓќѕ") -> CyrillicLatin(southern, softE = false)
                has("ў") -> CyrillicLatin(belarusian, softE = true)
                has("әқғңүұө") -> CyrillicLatin(russian, softE = true)
                has("їєґ") || (has("і") && !has("ыэё")) -> CyrillicLatin(ukrainian, softE = false)
                hardSignIsVowel && !has("ыэё") -> CyrillicLatin(bulgarian, softE = false)
                else -> CyrillicLatin(russian, softE = true)
            }
        }
    }
}

/** Greek as it is said today: "agapi", "boro", "efharisto". */
internal object GreekLatin {
    private val letters = letterTable(
        "α a β v γ g δ d ε e ζ z η i θ th ι i κ k λ l μ m ν n ξ x ο o π p ρ r σ s ς s τ t υ y φ f χ h ψ ps ω o",
    )

    /** Pairs said as one sound. */
    private val pairs = mapOf(
        "ου" to "ou", "αι" to "e", "ει" to "i", "οι" to "i", "υι" to "i",
        "γγ" to "ng", "γξ" to "nx", "γχ" to "nch",
    )
    private const val VOICELESS = "θκξπσςτφχψ"

    fun write(source: String, from: Int, to: Int, out: LatinBuilder) {
        val word = List(to - from) { Letter(source[from + it]) }
        var at = 0
        while (at < word.size) {
            val pair = word.getOrNull(at + 1)?.let { pairOf(word, at, it) }
            val length = if (pair != null) 2 else 1
            val latin = pair ?: letters[word[at].base] ?: source[from + at].toString()
            out.put(from + at, from + at + length, capitalsOf(source, from + at, latin))
            at += length
        }
    }

    private fun pairOf(word: List<Letter>, at: Int, next: Letter): String? {
        val here = word[at]
        // An accent on the first vowel, or two dots on the second, keeps the two apart: "tsai".
        if (here.accented || next.dotted) return null
        val pair = "${here.base}${next.base}"
        return pairs[pair] ?: when (pair) {
            "αυ", "ευ", "ηυ" -> {
                val after = word.getOrNull(at + 2)?.base
                letters.getValue(here.base) + if (after == null || after in VOICELESS) "f" else "v"
            }
            "μπ" -> if (at == 0) "b" else "mp"
            "ντ" -> if (at == 0) "d" else "nt"
            "γκ" -> if (at == 0) "g" else "gk"
            else -> null
        }
    }

    /** A letter apart from its marks. */
    private class Letter(c: Char) {
        private val parts = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
        val base = parts[0].lowercaseChar()
        val dotted = '\u0308' in parts
        val accented = parts.any { it == '\u0301' || it == '\u0300' || it == '\u0342' }
    }
}
