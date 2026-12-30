/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.repository

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.Inflater

/**
 * The word-timed files of QQ Music (QRC), NetEase (YRC), KuGou (KRC) and lrcmux, each rewritten as
 * enhanced LRC: `[line]<word>text`, with spaces kept where the service put them.
 */
internal object LyricsFormats {
    /** One timed piece of a line, in milliseconds from the start of the song. */
    private class Piece(val at: Long, val text: String)

    private val TIMED_LINE = Regex("^\\[(\\d+),\\d+](.*)$")
    private val QRC_WORD = Regex("(.*?)\\((\\d+),\\d+\\)")
    private val YRC_WORD = Regex("\\((\\d+),\\d+,-?\\d+\\)(.*?)(?=\\(\\d+,\\d+,-?\\d+\\)|$)")
    private val KRC_WORD = Regex("<(\\d+),\\d+,-?\\d+>([^<]*)")
    private val QRC_CONTENT = Regex("LyricContent=\"(.*?)\"\\s*/?>", RegexOption.DOT_MATCHES_ALL)
    private val OFFSET = Regex("\\[offset:\\s*([+-]?\\d+)\\s*]")

    /** The text goes before its time and times count from the start of the song. */
    fun qrcToLrc(document: String): String? {
        val content = QRC_CONTENT.find(document)?.groupValues?.get(1)?.let(::unescape) ?: document
        return timed(content) { _, body -> QRC_WORD.findAll(body).map { Piece(it.groupValues[2].toLong(), it.groupValues[1]) } }
            ?: content.takeIf { it.contains("[00:") }
    }

    /** The time goes before its text and counts from the start of the song. Credit lines are JSON and carry no words. */
    fun yrcToLrc(document: String): String? =
        timed(document) { _, body -> YRC_WORD.findAll(body).map { Piece(it.groupValues[1].toLong(), it.groupValues[2]) } }

    /** The time goes before its text and counts from the start of its line. */
    fun krcToLrc(document: String): String? =
        timed(document) { start, body -> KRC_WORD.findAll(body).map { Piece(start + it.groupValues[1].toLong(), it.groupValues[2]) } }

    private fun timed(document: String, pieces: (Long, String) -> Sequence<Piece>): String? {
        // As in LRC, a positive offset plays every line that much earlier.
        val offset = OFFSET.find(document)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return buildString {
            document.lineSequence().forEach { raw ->
                val line = TIMED_LINE.matchEntire(raw.trim()) ?: return@forEach
                val start = line.groupValues[1].toLongOrNull() ?: return@forEach
                appendLine(start - offset, pieces(start, line.groupValues[2]).map { Piece(it.at - offset, it.text) }.toList())
            }
        }.takeIf(String::isNotBlank)
    }

    /** lrcmux's JSON: lines with times in milliseconds, with words when it has them; untimed lines become plain text. */
    fun lrcmuxToLrc(lines: JSONArray): String? {
        val all = (0 until lines.length()).mapNotNull(lines::optJSONObject)
        if (all.none { it.has("start") }) {
            return all.joinToString("\n") { it.optString("text").trim() }.takeIf(String::isNotBlank)
        }
        return buildString {
            all.filter { it.has("start") }.forEach { line ->
                val start = line.optLong("start")
                val words = line.optJSONArray("words") ?: JSONArray()
                val pieces = (0 until words.length()).mapNotNull(words::optJSONObject)
                    .map { word: JSONObject -> Piece(word.optLong("start", start), word.optString("text")) }
                if (pieces.isNotEmpty()) appendLine(start, pieces)
                else line.optString("text").replace('\n', ' ').trim().takeIf(String::isNotEmpty)?.let { append('[').append(stamp(start)).append(']').append(it).append('\n') }
            }
        }.takeIf(String::isNotBlank)
    }

    private fun StringBuilder.appendLine(start: Long, pieces: List<Piece>) {
        if (pieces.all { it.text.isBlank() }) return
        append('[').append(stamp(start)).append(']')
        pieces.forEach { piece ->
            if (piece.text.isBlank()) append(piece.text) else append('<').append(stamp(piece.at)).append('>').append(piece.text)
        }
        while (isNotEmpty() && last() == ' ') setLength(length - 1)
        append('\n')
    }

    fun stamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0)
        return String.format(Locale.ROOT, "%02d:%02d.%03d", safe / 60_000, safe / 1000 % 60, safe % 1000)
    }

    private fun unescape(value: String): String = value.replace("&quot;", "\"").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&#10;", "\n").replace("&#13;", "").replace("&amp;", "&")

    /** A KuGou file: four bytes of name, then a compressed text under a repeating 16 byte mask. */
    fun openKrc(file: ByteArray): String? {
        if (file.size < 5) return null
        return inflate(ByteArray(file.size - 4) { (file[it + 4].toInt() xor KRC_MASK[it % KRC_MASK.size]).toByte() })
    }

    /** A QQ Music lyric: hexadecimal, enciphered in blocks of eight bytes, then compressed. */
    fun openQrc(hex: String): String? {
        if (hex.length < 16 || hex.length % 16 != 0 || hex.any { Character.digit(it, 16) < 0 }) return null
        val bytes = ByteArray(hex.length / 2) { (Character.digit(hex[it * 2], 16) * 16 + Character.digit(hex[it * 2 + 1], 16)).toByte() }
        return inflate(QrcCipher.open(bytes))
    }

    private fun inflate(data: ByteArray): String? {
        val inflater = Inflater()
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream(data.size * 4)
            val buffer = ByteArray(8192)
            while (!inflater.finished()) {
                val read = inflater.inflate(buffer)
                if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) return null
                out.write(buffer, 0, read)
                if (out.size() > MAX_TEXT) return null
            }
            out.toString("UTF-8").removePrefix("\uFEFF")
        } catch (_: java.util.zip.DataFormatException) { null } finally { inflater.end() }
    }

    /** Far beyond any song's lyrics; a file that grows past it is not one. */
    private const val MAX_TEXT = 2_000_000
    private val KRC_MASK = intArrayOf(0x40, 0x47, 0x61, 0x77, 0x5E, 0x32, 0x74, 0x47, 0x51, 0x36, 0x31, 0x2D, 0xCE, 0xD2, 0x6E, 0x69)
}

/**
 * The block cipher on QQ Music's lyrics: triple DES (open, close, open) that differs from the
 * standard, and so from the platform's own, in three places. Each half of a block is read with its
 * lowest byte first, the second half of the key is read one bit further along, and two S-box
 * entries are changed.
 */
internal object QrcCipher {
    private val KEY = "!@#)(*$%123ZXC!@!@#)(NHL".toByteArray(Charsets.US_ASCII)

    private val START = bits("58 50 42 34 26 18 10 2 60 52 44 36 28 20 12 4 62 54 46 38 30 22 14 6 64 56 48 40 32 24 16 8 " +
        "57 49 41 33 25 17 9 1 59 51 43 35 27 19 11 3 61 53 45 37 29 21 13 5 63 55 47 39 31 23 15 7")
    private val END = IntArray(64).also { end -> START.forEachIndexed { to, from -> end[from] = to } }
    private val WIDEN = bits("32 1 2 3 4 5 4 5 6 7 8 9 8 9 10 11 12 13 12 13 14 15 16 17 16 17 18 19 20 21 20 21 22 23 24 25 24 25 26 27 28 29 28 29 30 31 32 1")
    private val MIX = bits("16 7 20 21 29 12 28 17 1 15 23 26 5 18 31 10 2 8 24 14 32 27 3 9 19 13 30 6 22 11 4 25")
    private val KEY_START = bits("57 49 41 33 25 17 9 1 58 50 42 34 26 18 10 2 59 51 43 35 27 19 11 3 60 52 44 36 " +
        "63 55 47 39 31 23 15 7 62 54 46 38 30 22 14 6 61 53 45 37 29 21 13 5 28 20 12 4")
    private val KEY_PICK = bits("14 17 11 24 1 5 3 28 15 6 21 10 23 19 12 4 26 8 16 7 27 20 13 2 " +
        "41 52 31 37 47 55 30 40 51 45 33 48 44 49 39 56 34 53 46 42 50 36 29 32")
    private val TURNS = intArrayOf(1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1)

    /** Eight boxes of four rows of sixteen, one hexadecimal digit each. */
    private val BOXES = arrayOf(
        "E4D12FB83A6C5907" + "0F74E2D1A6CB9538" + "41E8D62BFC973A50" + "FC8249175B3EA06D",
        "F18E6B34972DC05A" + "3D47F28FC01A69B5" + "0E7BA4D158C6932F" + "D8A13F42B67C05E9",
        "A09E63F51DC7B428" + "D709346A285ECBF1" + "D6498F30B12C5AE7" + "1AD069874FE3B52C",
        "7DE3069A1285BC4F" + "D8B56F03472C1AE9" + "A690CB7DF13E5284" + "3F06AAD8945BC72E",
        "2C417AB6853FD0E9" + "EB2C47D150FA3986" + "421BAD78F9C5630E" + "B8C71E2D6F09A453",
        "C1AF92680D34E75B" + "AF427C9561DE0B38" + "9EF528C3704A1DB6" + "432C95FABE17608D",
        "4B2EF08D3C975A61" + "D0B7491AE35C2F86" + "14BDC37EAF680592" + "6BD814A7950FE23C",
        "D2846FB1A93E50C7" + "1FD8A374C56B0E92" + "7B419CE206ADF358" + "21E74A8DFC90356B",
    ).map { box -> IntArray(64) { Character.digit(box[it], 16) } }

    private val KEYS: List<List<BooleanArray>> by lazy { listOf(keys(16).reversed(), keys(8), keys(0).reversed()) }

    fun open(data: ByteArray): ByteArray = run(data, KEYS)

    /** The reverse of [open], which the tests need to write a file of their own. */
    fun close(data: ByteArray): ByteArray = run(data, KEYS.reversed().map { it.reversed() })

    private fun run(data: ByteArray, passes: List<List<BooleanArray>>): ByteArray {
        val out = ByteArray(data.size / 8 * 8)
        for (at in out.indices step 8) {
            var block = read(data, at)
            passes.forEach { block = pass(block, it) }
            for (bit in 0 until 64) if (block[bit]) {
                val index = at + byteOf(bit)
                out[index] = (out[index].toInt() or (0x80 ushr (bit % 8))).toByte()
            }
        }
        return out
    }

    private fun pass(block: BooleanArray, rounds: List<BooleanArray>): BooleanArray {
        var left = BooleanArray(32) { block[START[it]] }
        var right = BooleanArray(32) { block[START[it + 32]] }
        rounds.forEach { key ->
            val mixed = scramble(right, key)
            val next = BooleanArray(32) { left[it] != mixed[it] }
            left = right
            right = next
        }
        // The halves of the last round are not swapped back.
        return BooleanArray(64) { val from = END[it]; if (from < 32) right[from] else left[from - 32] }
    }

    private fun scramble(half: BooleanArray, key: BooleanArray): BooleanArray {
        val boxed = BooleanArray(32)
        for (box in 0 until 8) {
            fun bit(n: Int) = if (half[WIDEN[box * 6 + n]] != key[box * 6 + n]) 1 else 0
            val row = bit(0) * 2 + bit(5)
            val column = bit(1) * 8 + bit(2) * 4 + bit(3) * 2 + bit(4)
            val value = BOXES[box][row * 16 + column]
            for (n in 0 until 4) boxed[box * 4 + n] = value and (8 ushr n) != 0
        }
        return BooleanArray(32) { boxed[MIX[it]] }
    }

    private fun keys(from: Int): List<BooleanArray> {
        val key = read(KEY, from)
        val picked = BooleanArray(56) { key[KEY_START[it]] }
        var turn = 0
        return TURNS.map { step ->
            turn += step
            BooleanArray(48) { n ->
                if (n < 24) picked[(KEY_PICK[n] + turn) % 28]
                else (KEY_PICK[n] - 27).let { at -> at < 28 && picked[28 + (at + turn) % 28] }
            }
        }
    }

    private fun byteOf(bit: Int) = bit / 32 * 4 + 3 - bit % 32 / 8
    private fun read(data: ByteArray, at: Int) = BooleanArray(64) { data[at + byteOf(it)].toInt() and (0x80 ushr (it % 8)) != 0 }
    private fun bits(list: String): IntArray = list.split(' ').map { it.toInt() - 1 }.toIntArray()
}
