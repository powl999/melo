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

/** What a song's file says about itself. */
class SongTags(val title: String, val artist: String, val album: String = "", val cover: ByteArray? = null)

/** A file with one part of it exchanged: [replacement] stands where the bytes from [from] until [until] were. */
class FilePatch(val from: Long, val until: Long, val replacement: ByteArray) {
    /** How much longer the file gets. */
    val growth: Long get() = replacement.size - (until - from)
}

/**
 * Writes a song's title, artist, album and cover into an M4A file, without touching its sound.
 * The details live in the file's index (`moov`), which gets one box more; where the sound comes
 * after the index, the places the index points at move along with it.
 */
object Mp4Tags {
    /**
     * The patch that puts [tags] into a file of [length] bytes, or null when they are better left
     * out: the file has details already, or is laid out in a way this does not know. [read] gives
     * that many bytes from that place.
     */
    fun patch(length: Long, tags: SongTags, read: (at: Long, count: Int) -> ByteArray): FilePatch? {
        val items = items(tags)
        if (items.isEmpty()) return null
        var at = 0L
        var index: Box? = null
        var fragment: Box? = null
        while (at + SMALL_HEADER <= length) {
            val box = readHeader(at, length, read) ?: return null
            when (box.type) {
                // Its first offset counts from its own end, so an index after it may not grow.
                "sidx" -> if (index == null) return null
                "moov" -> index = box
                "moof" -> fragment = box
            }
            // The first fragment says how all of them point at their sound.
            if (fragment != null) break
            at = box.end
        }
        val moov = index ?: return null
        if (moov.size > MAX_INDEX) return null
        if (fragment != null && (fragment.start < moov.start || !pointsWithinItself(fragment, read) || hasFragmentTable(length, read))) return null
        val old = read(moov.start, moov.size.toInt())
        val body = old.copyOfRange(moov.header, old.size)
        val children = split(body) ?: return null
        val details = children.firstOrNull { typeAt(body, it.first) == "udta" }
        if (details != null) {
            val inside = body.copyOfRange(details.first + SMALL_HEADER, details.last + 1)
            // Some writers end this box with four zero bytes, which are not a box.
            val known = split(inside.dropZeroTail()) ?: return null
            if (known.any { typeAt(inside, it.first) == "meta" }) return null
        }
        val meta = metaBox(items)
        val before = children.filter { it != details }.map { body.copyOfRange(it.first, it.last + 1) }
        val udta = box("udta", details?.let { body.copyOfRange(it.first + SMALL_HEADER, it.last + 1).dropZeroTail() } ?: ByteArray(0), meta)
        val fresh = box("moov", *before.toTypedArray(), udta)
        val growth = fresh.size - old.size
        if (!movePointers(fresh, SMALL_HEADER, fresh.size, moov.start, growth)) return null
        return FilePatch(moov.start, moov.end, fresh)
    }

    private class Box(val start: Long, val type: String, val size: Long, val header: Int) {
        val end: Long get() = start + size
    }

    private fun readHeader(at: Long, length: Long, read: (Long, Int) -> ByteArray): Box? {
        val head = read(at, SMALL_HEADER)
        val type = typeAt(head, 0)
        if (type.any { it.code !in 32..126 && it.code != 0xA9 }) return null
        return when (val size = head.uint(0)) {
            0L -> Box(at, type, length - at, SMALL_HEADER)
            1L -> {
                if (at + WIDE_HEADER > length) return null
                Box(at, type, read(at + SMALL_HEADER, 8).long(0), WIDE_HEADER)
            }
            else -> Box(at, type, size, SMALL_HEADER)
        }.takeIf { it.size >= it.header && it.end <= length }
    }

    /** Whether a fragment finds its sound from its own start. One that counts from the file's start would have to be rewritten. */
    private fun pointsWithinItself(moof: Box, read: (Long, Int) -> ByteArray): Boolean {
        if (moof.size > MAX_INDEX) return false
        val body = read(moof.start, moof.size.toInt()).let { it.copyOfRange(moof.header, it.size) }
        val tracks = split(body) ?: return false
        return tracks.filter { typeAt(body, it.first) == "traf" }.all { track ->
            val inside = body.copyOfRange(track.first + SMALL_HEADER, track.last + 1)
            val parts = split(inside) ?: return false
            parts.filter { typeAt(inside, it.first) == "tfhd" }.all { it.last - it.first >= 11 && inside[it.first + 11].toInt() and 1 == 0 }
        }
    }

    /** Whether the file ends with a table of where its fragments are, counted from the file's start. */
    private fun hasFragmentTable(length: Long, read: (Long, Int) -> ByteArray): Boolean =
        length >= 16 && typeAt(read(length - 16, 16), 0) == "mfro"

    /** The boxes of [bytes], one after another, or null when they do not add up. */
    private fun split(bytes: ByteArray): List<IntRange>? {
        val out = ArrayList<IntRange>()
        var at = 0
        while (at < bytes.size) {
            if (at + SMALL_HEADER > bytes.size) return null
            val size = bytes.uint(at)
            if (size < SMALL_HEADER || at + size > bytes.size) return null
            out += at until (at + size.toInt())
            at += size.toInt()
        }
        return out
    }

    /** Moves every place in the index that lies after it by [growth]; false when one no longer fits. */
    private fun movePointers(bytes: ByteArray, from: Int, until: Int, indexStart: Long, growth: Int): Boolean {
        var at = from
        while (at + SMALL_HEADER <= until) {
            val size = bytes.uint(at)
            if (size < SMALL_HEADER || at + size > until) return false
            val end = at + size.toInt()
            when (typeAt(bytes, at)) {
                "trak", "mdia", "minf", "stbl" -> if (!movePointers(bytes, at + SMALL_HEADER, end, indexStart, growth)) return false
                "stco" -> for (place in entries(bytes, at, end, 4) ?: return false) {
                    val old = bytes.uint(place)
                    if (old <= indexStart) continue
                    if (old + growth > 0xFFFFFFFFL) return false
                    bytes.putInt(place, (old + growth).toInt())
                }
                "co64" -> for (place in entries(bytes, at, end, 8) ?: return false) {
                    val old = bytes.long(place)
                    if (old > indexStart) bytes.putLong(place, old + growth)
                }
            }
            at = end
        }
        return at == until
    }

    private fun entries(bytes: ByteArray, at: Int, end: Int, width: Int): IntProgression? {
        if (at + 16 > end) return null
        val count = bytes.uint(at + 12)
        if (at + 16 + count * width > end) return null
        return (at + 16) until (at + 16 + (count * width).toInt()) step width
    }

    private fun items(tags: SongTags): ByteArray {
        val out = ByteArrayOutputStream()
        fun text(name: String, value: String) { if (value.isNotBlank()) out.write(box(name, box("data", int(1), int(0), value.trim().toByteArray()))) }
        text("\u00A9nam", tags.title)
        text("\u00A9ART", tags.artist)
        text("\u00A9alb", tags.album)
        tags.cover?.let { picture ->
            val kind = when {
                picture.size > 3 && picture[0] == 0xFF.toByte() && picture[1] == 0xD8.toByte() -> 13
                picture.size > 8 && picture[0] == 0x89.toByte() && picture[1] == 'P'.code.toByte() -> 14
                else -> return@let
            }
            out.write(box("covr", box("data", int(kind), int(0), picture)))
        }
        return out.toByteArray()
    }

    private fun metaBox(items: ByteArray): ByteArray = box(
        "meta", int(0),
        box("hdlr", int(0), int(0), "mdir".toByteArray(Charsets.ISO_8859_1), "appl".toByteArray(Charsets.ISO_8859_1), int(0), int(0), ByteArray(1)),
        box("ilst", items),
    )

    private fun box(type: String, vararg parts: ByteArray): ByteArray {
        val size = SMALL_HEADER + parts.sumOf { it.size }
        val out = ByteArray(size)
        out.putInt(0, size)
        type.toByteArray(Charsets.ISO_8859_1).copyInto(out, 4)
        var at = SMALL_HEADER
        parts.forEach { it.copyInto(out, at); at += it.size }
        return out
    }

    private fun typeAt(bytes: ByteArray, at: Int): String = String(bytes, at + 4, 4, Charsets.ISO_8859_1)
    private fun ByteArray.dropZeroTail(): ByteArray =
        if (size >= 4 && (size - 4 until size).all { this[it] == 0.toByte() } && split(this) == null) copyOf(size - 4) else this
    private fun int(value: Int): ByteArray = ByteArray(4).also { it.putInt(0, value) }
    private fun ByteArray.uint(at: Int): Long =
        (0 until 4).fold(0L) { sum, i -> (sum shl 8) or (this[at + i].toLong() and 0xFF) }
    private fun ByteArray.long(at: Int): Long =
        (0 until 8).fold(0L) { sum, i -> (sum shl 8) or (this[at + i].toLong() and 0xFF) }
    private fun ByteArray.putInt(at: Int, value: Int) { for (i in 0 until 4) this[at + i] = (value ushr (24 - 8 * i)).toByte() }
    private fun ByteArray.putLong(at: Int, value: Long) { for (i in 0 until 8) this[at + i] = (value ushr (56 - 8 * i)).toByte() }

    private const val SMALL_HEADER = 8
    private const val WIDE_HEADER = 16
    private const val MAX_INDEX = 24L * 1024 * 1024
}
