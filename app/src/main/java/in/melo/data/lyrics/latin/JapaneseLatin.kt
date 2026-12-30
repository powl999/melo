/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

/** A piece of a Japanese sentence as the dictionary cuts it. */
internal class JapanesePiece(
    val from: Int,
    val surface: String,
    /** How it is said, in kana; null when the dictionary does not know it. */
    val reading: String?,
    /** Its part of speech and the kind within that, by the dictionary's own names. */
    val part: String,
    val kind: String = "",
) {
    val to: Int get() = from + surface.length
}

/** Cuts a Japanese sentence into pieces and gives how each is said. */
internal fun interface JapaneseReader {
    fun read(sentence: String): List<JapanesePiece>
}

/** Japanese with its kanji read, in words: "kimi no na wa". */
internal object JapaneseLatin {
    private const val PARTICLE = "助詞"
    private const val ENDING = "助動詞"
    private const val VERB = "動詞"
    private const val ADJECTIVE = "形容詞"
    private const val NOUN = "名詞"
    private const val PREFIX = "接頭詞"
    private const val SUFFIX = "接尾"
    private const val HELPER = "非自立"
    private const val NUMBER = "数"
    private const val SIGN = "記号"

    /** Endings the dictionary counts as particles, though they are said as part of the verb. */
    private val verbEndings = setOf("て", "で", "ば", "ちゃ", "じゃ", "たり", "だり", "ちゃあ", "つつ")
    private val copulas = setOf("です", "でし", "でしょ")

    fun write(source: String, pieces: List<JapanesePiece>, out: LatinBuilder) {
        val word = mutableListOf<JapanesePiece>()
        for (piece in pieces) {
            val said = piece.part != SIGN && (piece.reading != null || piece.surface.all(::isKana))
            if (word.isNotEmpty() && !(said && joins(word.last(), piece))) {
                writeWord(word, out)
                word.clear()
            }
            if (said) word += piece else copy(source, piece, out)
        }
        if (word.isNotEmpty()) writeWord(word, out)
    }

    /** Whether [next] is said as one word with [last]: "tabe" and "ta", but not "kimi" and "ga". */
    private fun joins(last: JapanesePiece, next: JapanesePiece): Boolean {
        val afterVerb = last.part == VERB || last.part == ADJECTIVE || last.part == ENDING
        val afterTe = last.part == PARTICLE && last.surface in verbEndings
        return when {
            last.part == PREFIX -> true
            next.part == ENDING -> afterVerb && next.surface !in copulas
            next.part == PARTICLE -> afterVerb && next.surface in verbEndings
            next.part == VERB && next.kind == SUFFIX -> true
            next.part == VERB && next.kind == HELPER -> afterVerb && !afterTe
            next.part == NOUN && next.kind == SUFFIX -> last.part == NOUN
            next.part == NOUN && next.kind == NUMBER -> last.kind == NUMBER
            next.part == ADJECTIVE && next.kind == SUFFIX -> true
            else -> false
        }
    }

    private fun writeWord(word: List<JapanesePiece>, out: LatinBuilder) {
        // The pieces are spelled together: a small tsu at the end of one doubles the next one's start.
        val readings = word.map(::saidAs)
        val reading = readings.joinToString("")
        val latin = LatinBuilder(reading).also { spelled ->
            val lone = word.singleOrNull()?.takeIf { it.part != PARTICLE && reading.length == 1 }
            when (lone?.let { reading[0] }) {
                'は' -> spelled.put(0, 1, "ha")
                'へ' -> spelled.put(0, 1, "he")
                else -> KanaLatin.write(reading, 0, reading.length, spelled)
            }
        }.build()
        var at = 0
        word.forEachIndexed { i, piece ->
            val said = readings[i]
            // Kana written out keep their own sound, so a line timed by the letter lights up by the letter.
            val surface = piece.surface.map(KanaLatin::hiragana)
            var head = 0
            while (head < minOf(surface.size, said.length) && surface[head] == said[head]) head++
            var tail = 0
            while (tail < minOf(surface.size, said.length) - head && surface[surface.size - 1 - tail] == said[said.length - 1 - tail]) tail++
            val middle = head until surface.size - tail
            var first = i == 0
            fun put(from: Int, to: Int, saidFrom: Int, saidTo: Int) {
                val text = latin.slice(at + saidFrom, at + saidTo)
                if (first) out.putWord(piece.from + from, piece.from + to, text) else out.put(piece.from + from, piece.from + to, text)
                first = false
            }
            // Sounds with no letter of their own go with the last letter before them.
            val spare = middle.isEmpty() && said.length > surface.size
            for (k in 0 until head) put(k, k + 1, k, if (spare && k == head - 1) said.length - tail else k + 1)
            if (!middle.isEmpty()) put(middle.first, middle.last + 1, head, said.length - tail)
            for (k in tail downTo 1) put(surface.size - k, surface.size - k + 1, if (spare && head == 0 && k == tail) 0 else said.length - k, said.length - k + 1)
            at += said.length
        }
    }

    /** In hiragana, with the particle は as the "wa" it is said. */
    private fun saidAs(piece: JapanesePiece): String {
        val kana = (piece.reading ?: piece.surface).map(KanaLatin::hiragana).joinToString("")
        return if (piece.part == PARTICLE && kana.length > 1 && piece.surface.endsWith("は")) kana.dropLast(1) + "わ" else kana
    }

    private fun copy(source: String, piece: JapanesePiece, out: LatinBuilder) {
        for (i in piece.from until piece.to) {
            val c = source[i]
            if (i == piece.from && c.isLetterOrDigit()) out.putWord(i, i + 1, c.toString()) else out.putMark(i, c)
        }
    }

    private fun isKana(c: Char) = KanaLatin.isMark(c) || KanaLatin.hiragana(c) in 'ぁ'..'ゖ'
}
