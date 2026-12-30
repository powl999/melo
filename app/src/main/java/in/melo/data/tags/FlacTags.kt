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

/** Writes a song's title, artist, album and cover into a FLAC file. The sound is not touched. */
object FlacTags {
    /**
     * The patch that puts [tags] into a file of [length] bytes, or null when its blocks do not add
     * up. Blocks of other kinds stay, and so do a cover and details [tags] has nothing for. [read]
     * gives that many bytes from that place.
     */
    fun patch(length: Long, tags: SongTags, read: (at: Long, count: Int) -> ByteArray): FilePatch? {
        if (length < FIRST + HEADER || String(read(0, 4), Charsets.ISO_8859_1) != "fLaC") return null
        val others = ArrayList<Pair<Int, ByteArray>>()
        var stream: ByteArray? = null
        var details: ByteArray? = null
        var at = FIRST
        var last = false
        while (!last) {
            if (at + HEADER > length) return null
            val head = read(at, HEADER)
            last = head[0].toInt() and 0x80 != 0
            val type = head[0].toInt() and 0x7F
            val size = (1..3).fold(0) { sum, i -> (sum shl 8) or (head[i].toInt() and 0xFF) }
            if (at + HEADER + size > length || at + size > MAX_BLOCKS || type == INVALID) return null
            // The stream's own description is always the first block, and there is one of it.
            if ((type == STREAM) != (stream == null)) return null
            when {
                type == STREAM -> stream = read(at + HEADER, size)
                type == COMMENTS -> if (details == null) details = read(at + HEADER, size)
                type == PICTURE && tags.cover != null -> Unit
                else -> others += type to read(at + HEADER, size)
            }
            at += HEADER + size
        }
        // Sound follows, and every frame of it starts with the same fourteen bits.
        if (at + 2 > length) return null
        val sync = read(at, 2)
        if (sync[0] != 0xFF.toByte() || sync[1].toInt() and 0xFC != 0xF8) return null
        val picture = tags.cover?.let(VorbisDetails::picture)
        val blocks = listOfNotNull(STREAM to stream!!, COMMENTS to VorbisDetails.comments(tags, old = details), picture?.let { PICTURE to it }) + others
        val out = ByteArrayOutputStream()
        blocks.forEachIndexed { index, (type, block) ->
            if (block.size >= 1 shl 24) return null
            out.write(if (index == blocks.lastIndex) type or 0x80 else type)
            for (shift in intArrayOf(16, 8, 0)) out.write(block.size ushr shift)
            out.write(block)
        }
        return FilePatch(FIRST, at, out.toByteArray())
    }

    private const val FIRST = 4L
    private const val HEADER = 4
    private const val STREAM = 0
    private const val COMMENTS = 4
    private const val PICTURE = 6
    private const val INVALID = 127
    /** All of it is held in memory, so there is an end to what is taken on. */
    private const val MAX_BLOCKS = 24L * 1024 * 1024
}
