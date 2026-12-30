/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

/**
 * Hindi, Marathi, Nepali, Bengali, Assamese, Punjabi, Gujarati, Odia, Tamil, Telugu, Kannada and
 * Malayalam. Unicode lays these scripts' blocks out alike, 0x80 apart, so a letter is known by its
 * place in its block, and each script then has its own habits on top.
 */
internal object IndicLatin {
    private const val DEVANAGARI = 0x0900
    private const val BENGALI = 0x0980
    private const val GURMUKHI = 0x0A00
    private const val ODIA = 0x0B00
    private const val TAMIL = 0x0B80
    private const val TELUGU = 0x0C00
    private const val KANNADA = 0x0C80
    private const val MALAYALAM = 0x0D00

    // Places in a block.
    private const val CHANDRABINDU = 0x01
    private const val ANUSVARA = 0x02
    private const val VISARGA = 0x03
    private const val KA = 0x15
    private const val KHA = 0x16
    private const val GA = 0x17
    private const val NGA = 0x19
    private const val CA = 0x1A
    private const val CHA = 0x1B
    private const val JA = 0x1C
    private const val NYA = 0x1E
    private const val TTA = 0x1F
    private const val DDA = 0x21
    private const val DDHA = 0x22
    private const val NNA = 0x23
    private const val TA = 0x24
    private const val DHA = 0x27
    private const val NA = 0x28
    private const val NNNA = 0x29
    private const val PA = 0x2A
    private const val PHA = 0x2B
    private const val BA = 0x2C
    private const val BHA = 0x2D
    private const val MA = 0x2E
    private const val YA = 0x2F
    private const val RA = 0x30
    private const val RRA = 0x31
    private const val LA = 0x32
    private const val LLA = 0x33
    private const val VA = 0x35
    private const val SSA = 0x37
    private const val SA = 0x38
    private const val HA = 0x39
    private const val NUKTA = 0x3C
    private const val VIRAMA = 0x4D

    /** Added to a consonant that carries a dot, which gives it another sound. */
    private const val DOT = 0x100

    private val consonants: Map<Int, String> =
        "k kh g gh n ch chh j jh n t th d dh n t th d dh n n p ph b bh m y r r l l zh v sh sh s h"
            .split(' ').withIndex().associate { (i, latin) -> KA + i to latin } + mapOf(
            KA + DOT to "q", KHA + DOT to "kh", GA + DOT to "gh", JA + DOT to "z",
            DDA + DOT to "d", DDHA + DOT to "dh", PHA + DOT to "f", YA + DOT to "y", SA + DOT to "sh",
        )
    private val aspirated = setOf(KHA, 0x18, CHA, 0x1D, 0x20, DDHA, 0x25, DHA, PHA, BHA)
    private val vowels = mapOf(
        0x05 to "a", 0x06 to "aa", 0x07 to "i", 0x08 to "ee", 0x09 to "u", 0x0A to "oo", 0x0B to "ri",
        0x0D to "e", 0x0E to "e", 0x0F to "e", 0x10 to "ai", 0x11 to "o", 0x12 to "o", 0x13 to "o", 0x14 to "au",
        0x3E to "aa", 0x3F to "i", 0x40 to "ee", 0x41 to "u", 0x42 to "oo", 0x43 to "ri",
        0x45 to "e", 0x46 to "e", 0x47 to "e", 0x48 to "ai", 0x49 to "o", 0x4A to "o", 0x4B to "o", 0x4C to "au",
        0x57 to "au",
    )
    private val shortened = mapOf("aa" to "a", "ee" to "i", "oo" to "u")

    /** Short words everyone spells one way, whatever their letters say. */
    private val everyday = mapOf("वह" to "woh", "वो" to "wo", "यह" to "yeh", "हम" to "hum", "माँ" to "maa", "ॐ" to "om")

    fun blockOf(c: Char): Int = c.code and 0x7F.inv()

    private fun placeOf(c: Char): Int = c.code and 0x7F

    /** Full stops and digits stand between words rather than in them. */
    fun isSign(c: Char): Boolean = c == '\u0964' || c == '\u0965' || placeOf(c) in 0x66..0x6F

    fun sign(c: Char): String = if (c == '\u0964' || c == '\u0965') "." else (placeOf(c) - 0x66).toString()

    /** One written syllable: consonants run together, a vowel, and what follows it. */
    private class Syllable(val from: Int) {
        val onset = mutableListOf<Int>()
        var vowel = ""

        /** The vowel is the unwritten one every bare consonant carries, which speech may drop. */
        var inherent = false
        var nasal = false
        var after = ""
    }

    fun write(source: String, from: Int, to: Int, out: LatinBuilder) {
        everyday[source.substring(from, to)]?.let { return out.put(from, to, it) }
        val block = blockOf(source[from])
        val syllables = read(source, from, to, block)
        if (syllables.isEmpty()) return out.put(from, to, "")
        if (block < ODIA) dropUnsaid(syllables, block)
        syllables.forEachIndexed { i, syllable ->
            // Anything unread before the first syllable goes with it.
            val start = if (i == 0) from else syllable.from
            out.put(start, syllables.getOrNull(i + 1)?.from ?: to, spell(syllables, i, block))
        }
    }

    private fun read(source: String, from: Int, to: Int, block: Int): List<Syllable> {
        val syllables = mutableListOf<Syllable>()
        fun begin(at: Int) = Syllable(at).also(syllables::add)
        var joined = false
        var doubled = false
        for (at in from until to) {
            if (blockOf(source[at]) != block) continue
            val place = placeOf(source[at])
            val last = syllables.lastOrNull()
            val consonant = when {
                place in KA..HA -> place
                // Assamese has its own r and w.
                block == BENGALI && place == 0x70 -> RA
                block == BENGALI && place == 0x71 -> VA
                else -> null
            }
            // Letters written without a vowel of their own.
            val vowelless = when {
                block == BENGALI && place == 0x4E -> TA
                block == MALAYALAM && place in 0x7A..0x7F -> listOf(NNA, NA, RA, LA, LLA, KA)[place - 0x7A]
                else -> null
            }
            when {
                consonant != null -> {
                    val syllable = if (joined && last != null) last else begin(at)
                    if (doubled) syllable.onset += if (consonant in aspirated) consonant - 1 else consonant
                    syllable.onset += consonant
                    syllable.vowel = if (block == BENGALI) "o" else "a"
                    syllable.inherent = true
                    joined = false
                    doubled = false
                }
                vowelless != null -> {
                    begin(at).onset += vowelless
                    joined = false
                }
                place == NUKTA -> last?.onset?.let { if (it.isNotEmpty() && it.last() < DOT) it[it.lastIndex] += DOT }
                place == VIRAMA -> if (last != null && last.onset.isNotEmpty()) {
                    last.vowel = ""
                    last.inherent = false
                    joined = true
                }
                place in vowels && place < KA -> {
                    begin(at).vowel = vowelOf(place, block)
                    joined = false
                }
                place in vowels -> if (last != null) {
                    last.vowel = vowelOf(place, block)
                    last.inherent = false
                }
                block == GURMUKHI && place == 0x71 -> doubled = true
                block == GURMUKHI && place == 0x70 -> last?.nasal = true
                block == BENGALI && place == ANUSVARA -> if (last != null) last.after += "ng"
                place == CHANDRABINDU || place == ANUSVARA -> last?.nasal = true
                // Tamil writes f as a p with this mark before it.
                block == TAMIL && place == VISARGA -> if (at + 1 < to && placeOf(source[at + 1]) == PA) {
                    begin(at).onset += VISARGA
                    joined = true
                }
                place == VISARGA -> if (last != null) last.after += "h"
            }
        }
        return syllables
    }

    private fun vowelOf(place: Int, block: Int): String {
        val vowel = vowels.getValue(place)
        return when {
            block == BENGALI && place == 0x05 -> "o"
            block == BENGALI -> shortened[vowel] ?: vowel
            vowel == "ri" && (block == TELUGU || block == KANNADA) -> "ru"
            else -> vowel
        }
    }

    /**
     * Northern speech leaves many unwritten vowels out: at the end of a word ("dil"), and inside
     * it between a syllable with a vowel and another ("ladki"). Southern scripts mark the missing
     * ones themselves.
     */
    private fun dropUnsaid(syllables: List<Syllable>, block: Int) {
        val last = syllables.last()
        if (syllables.size > 1 && last.inherent && !last.nasal && last.after.isEmpty() && !endsHeavy(last, block)) last.vowel = ""
        for (i in syllables.size - 2 downTo 1) {
            val before = syllables[i - 1]
            val here = syllables[i]
            val next = syllables[i + 1]
            val open = before.vowel.isNotEmpty() && !before.nasal && before.after.isEmpty()
            val single = here.onset.size == 1 && !here.nasal && here.after.isEmpty()
            if (!here.inherent || !open || !single || next.onset.size != 1 || next.vowel.isEmpty()) continue
            // Bengali keeps more of them: "kokhono", but "tomra" and "bolte".
            if (block == BENGALI && next.vowel != "a" && next.onset[0] !in bengaliEndings) continue
            here.vowel = ""
        }
    }

    /** The consonants of Bengali verb endings: -te, -be, -chhe. */
    private val bengaliEndings = setOf(TA, BA, CHA)

    /** Clusters that cannot be said without a vowel after them: "satya", "chandra", "krishna". */
    private fun endsHeavy(syllable: Syllable, block: Int): Boolean {
        if (syllable.onset.size < 2) return false
        if (block == BENGALI) return true
        val (first, second) = syllable.onset.takeLast(2)
        return when (second) {
            YA, VA -> first != second
            RA -> first in TTA..DHA && first != NNA
            NNA -> first == SSA
            else -> false
        }
    }

    private fun spell(syllables: List<Syllable>, i: Int, block: Int): String {
        val syllable = syllables[i]
        val next = syllables.getOrNull(i + 1)
        val onset = if (block == TAMIL) tamil(syllable, i == 0) else onset(syllable.onset, i == 0, block)
        var vowel = syllable.vowel
        if (next == null) {
            // Long vowels are written short at the end ("tera", "nahin"), except in the south's
            // one-syllable words ("nee").
            val follows = i > 0 || (syllable.onset.isNotEmpty() && block < TAMIL)
            if (follows && (!syllable.nasal || vowel == "ee")) vowel = shortened[vowel] ?: vowel
            if (syllable.nasal && vowel == "e") vowel = "ei"
        } else if (next.onset.isEmpty() && !syllable.nasal && (vowel == "i" || vowel == "ee") &&
            next.vowel != "ee" && next.vowel.take(1).let { it == "a" || it == "e" || it == "o" }
        ) {
            // An i glides into the vowel after it: "chaahiye".
            vowel = "iy"
        }
        return onset + vowel + nasal(syllable, next, block) + syllable.after
    }

    private fun nasal(syllable: Syllable, next: Syllable?, block: Int): String {
        if (!syllable.nasal) return ""
        val follows = next?.onset?.firstOrNull() ?: return if (block > TAMIL) "m" else "n"
        return if (follows in PA..MA) "m" else "n"
    }

    private fun onset(letters: List<Int>, first: Boolean, block: Int): String = buildString {
        var k = 0
        while (k < letters.size) {
            val pair = letters.getOrNull(k + 1)?.let { pairOf(letters[k], it, first && k == 0, block) }
            append(pair ?: single(letters, k, first, block))
            k += if (pair != null) 2 else 1
        }
    }

    /** Two joined consonants said as something other than one after the other. */
    private fun pairOf(letter: Int, next: Int, first: Boolean, block: Int): String? = when {
        letter == JA && next == NYA -> if (block < ODIA) "gy" else "jn"
        letter == CA && next == CHA -> "chh"
        letter == CA && next == CA -> "cch"
        block == BENGALI && letter == KA && next == SSA -> if (first) "kh" else "kkh"
        block != MALAYALAM -> null
        letter == NGA && next == NGA -> "ng"
        letter == NYA && next == NYA -> "nj"
        letter == RRA && next == RRA -> "tt"
        letter == NA && next == RRA -> "nt"
        letter == TA && next == TA -> "th"
        else -> null
    }

    private fun single(letters: List<Int>, k: Int, first: Boolean, block: Int): String {
        val letter = letters[k]
        return when {
            // Joined under another letter, Bengali y stays a y and b is mostly not said.
            block == BENGALI && letter == YA -> if (k > 0) "y" else "j"
            block == BENGALI && letter == BA && k > 0 && letters[k - 1] !in setOf(MA, BA, RA, LA) -> ""
            block == BENGALI && (letter == DDA + DOT || letter == DDHA + DOT) -> "r"
            block == ODIA && letter == YA -> "j"
            block == MALAYALAM && letter == TA -> "th"
            // Alone inside a word it is soft: "chilarude", "kandu".
            block == MALAYALAM && letter == TTA && !first && letters.getOrNull(k + 1) != TTA &&
                (k == 0 || letters[k - 1] == NNA) -> "d"
            block == MALAYALAM && letter == NYA && letters.size == 1 -> "nj"
            else -> consonants[letter] ?: consonants[letter % DOT].orEmpty()
        }
    }

    /**
     * Tamil has one letter for a hard and a soft sound. It is hard at the start of a word, doubled,
     * after another hard one, or with no vowel after it, and soft everywhere else: "kaadhal", "pakkam", "anbu".
     */
    private fun tamil(syllable: Syllable, first: Boolean): String = buildString {
        val letters = syllable.onset
        val closed = syllable.vowel.isEmpty()
        var k = 0
        while (k < letters.size) {
            val letter = letters[k]
            val next = letters.getOrNull(k + 1)
            if (letter == VISARGA) {
                append("f")
                k += 2
            } else if (next == letter) {
                append(tamilDoubled[letter] ?: consonants[letter].orEmpty().repeat(2))
                k += 2
            } else {
                append(tamilSingle(letter, letters.getOrNull(k - 1), first || closed))
                k++
            }
        }
    }

    private fun tamilSingle(letter: Int, before: Int?, alone: Boolean): String {
        val afterHard = before in tamilHard
        val hard = afterHard || (before == null && alone)
        return when (letter) {
            KA -> if (hard) "k" else "g"
            CA -> if (before == NYA) "j" else if (afterHard) "ch" else "s"
            TTA -> if (hard) "t" else "d"
            TA -> if (hard) "th" else "dh"
            PA -> if (hard) "p" else "b"
            RRA -> if (before == NNNA) "dr" else "r"
            else -> consonants[letter].orEmpty()
        }
    }

    private val tamilHard = setOf(KA, CA, TTA, TA, PA, RRA)
    private val tamilDoubled = mapOf(
        KA to "kk", CA to "cch", TTA to "tt", TA to "th", PA to "pp", RRA to "tr", NYA to "nj", NGA to "ng",
    )
}
