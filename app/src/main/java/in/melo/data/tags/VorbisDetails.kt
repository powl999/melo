/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.tags

import java.io.ByteArrayOutputStream

/** The details FLAC and Ogg files share: lines of "NAME=value", and a cover as a block of its own. */
internal object VorbisDetails {
    /**
     * The details of [tags] as a block. Of the [old] block the other lines stay, such as the
     * loudness, and so does who made the file.
     */
    fun comments(tags: SongTags, picture: ByteArray? = null, old: ByteArray? = null): ByteArray {
        val known = old?.let(::read)
        val fresh = buildList {
            if (tags.title.isNotBlank()) add("TITLE" to tags.title)
            if (tags.artist.isNotBlank()) add("ARTIST" to tags.artist)
            if (tags.album.isNotBlank()) add("ALBUM" to tags.album)
            if (picture != null) add(PICTURE to java.util.Base64.getEncoder().encodeToString(picture))
        }
        val names = fresh.mapTo(HashSet()) { it.first }
        val lines = fresh.map { "${it.first}=${it.second}".toByteArray() } +
            known?.second.orEmpty().filter { String(it, Charsets.ISO_8859_1).substringBefore('=').uppercase(java.util.Locale.ROOT) !in names }
        val out = ByteArrayOutputStream()
        fun text(bytes: ByteArray) { out.write(little(bytes.size)); out.write(bytes) }
        text(known?.first ?: "Melo".toByteArray())
        out.write(little(lines.size))
        lines.forEach(::text)
        return out.toByteArray()
    }

    /** A cover as FLAC keeps one: what it is, how large, and the picture itself. */
    fun picture(cover: ByteArray): ByteArray {
        val png = cover.size > 24 && cover[0] == 0x89.toByte() && cover[1] == 'P'.code.toByte()
        val (width, height) = if (png) wide(cover, 16) to wide(cover, 20) else jpegSize(cover)
        val out = ByteArrayOutputStream(cover.size + 64)
        val mime = (if (png) "image/png" else "image/jpeg").toByteArray()
        out.write(big(FRONT_COVER)); out.write(big(mime.size)); out.write(mime)
        out.write(big(0)) // no description
        out.write(big(width)); out.write(big(height)); out.write(big(if (width > 0) 24 else 0))
        out.write(big(0)) // not a picture with a palette
        out.write(big(cover.size)); out.write(cover)
        return out.toByteArray()
    }

    /** Who made the file, and its lines; null when the block does not add up. */
    private fun read(block: ByteArray): Pair<ByteArray, List<ByteArray>>? {
        var at = 0
        fun number(): Int? = if (at + 4 > block.size) null else (0 until 4).fold(0) { sum, i -> sum or ((block[at + i].toInt() and 0xFF) shl (8 * i)) }.also { at += 4 }
        fun text(): ByteArray? {
            val size = number() ?: return null
            if (size < 0 || size > block.size - at) return null
            return block.copyOfRange(at, at + size).also { at += size }
        }
        val maker = text() ?: return null
        val count = number() ?: return null
        if (count < 0 || count > block.size / 4) return null
        return maker to List(count) { text() ?: return null }
    }

    /** Width and height out of a JPEG's frame header, or zeros, which stand for "not said". */
    private fun jpegSize(cover: ByteArray): Pair<Int, Int> {
        fun byte(at: Int) = cover[at].toInt() and 0xFF
        var at = 2
        while (at + 9 <= cover.size && byte(at) == 0xFF) {
            val marker = byte(at + 1)
            if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                return ((byte(at + 7) shl 8) or byte(at + 8)) to ((byte(at + 5) shl 8) or byte(at + 6))
            }
            at += 2 + ((byte(at + 2) shl 8) or byte(at + 3))
        }
        return 0 to 0
    }

    private fun wide(bytes: ByteArray, at: Int) = (0 until 4).fold(0) { sum, i -> (sum shl 8) or (bytes[at + i].toInt() and 0xFF) }
    private fun big(value: Int) = ByteArray(4) { (value ushr (24 - 8 * it)).toByte() }
    private fun little(value: Int) = ByteArray(4) { (value ushr (8 * it)).toByte() }

    private const val PICTURE = "METADATA_BLOCK_PICTURE"
    private const val FRONT_COVER = 3
}
