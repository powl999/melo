/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.tags

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlacTagsTest {
    private val sound = byteArrayOf(0xFF.toByte(), 0xF8.toByte()) + ByteArray(50) { it.toByte() }
    private val stream = ByteArray(34) { (it + 1).toByte() }
    private val cover = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xC0.toByte(), 0, 17, 8, 1, 0xE0.toByte(), 2, 0x80.toByte(), 3)

    private fun flac(vararg blocks: Pair<Int, ByteArray>) = blocks.foldIndexed("fLaC".toByteArray()) { index, all, (type, block) ->
        all + ByteBuffer.allocate(4).putInt(block.size or ((if (index == blocks.lastIndex) type or 0x80 else type) shl 24)).array() + block
    } + sound
    private fun ByteArray.reader() = { at: Long, count: Int -> copyOfRange(at.toInt(), at.toInt() + count) }
    private fun patched(file: ByteArray, tags: SongTags): ByteArray {
        val patch = FlacTags.patch(file.size.toLong(), tags, file.reader())!!
        val out = file.copyOfRange(0, patch.from.toInt()) + patch.replacement + file.copyOfRange(patch.until.toInt(), file.size)
        assertEquals(file.size + patch.growth, out.size.toLong())
        return out
    }
    private fun blocks(file: ByteArray): List<Pair<Int, ByteArray>> {
        val out = ArrayList<Pair<Int, ByteArray>>()
        var at = 4
        while (true) {
            val head = ByteBuffer.wrap(file).getInt(at)
            val size = head and 0xFFFFFF
            out += (head ushr 24 and 0x7F) to file.copyOfRange(at + 4, at + 4 + size)
            at += 4 + size
            if (head < 0) break
        }
        assertArrayEquals(sound, file.copyOfRange(at, file.size))
        return out
    }
    private fun lines(block: ByteArray): List<String> {
        val data = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN)
        fun text() = String(ByteArray(data.getInt()).also(data::get))
        text()
        return List(data.getInt()) { text() }
    }

    @Test fun tagsComeAfterTheStreamAndTheSoundStays() {
        val blocks = blocks(patched(flac(0 to stream), SongTags("केसरिया", "Arijit Singh", "Brahmāstra", cover)))
        assertEquals(listOf(0, 4, 6), blocks.map { it.first })
        assertArrayEquals(stream, blocks[0].second)
        assertEquals(listOf("TITLE=केसरिया", "ARTIST=Arijit Singh", "ALBUM=Brahmāstra"), lines(blocks[1].second))
        val picture = ByteBuffer.wrap(blocks[2].second)
        assertEquals(3, picture.getInt())
        assertEquals("image/jpeg", String(ByteArray(picture.getInt()).also(picture::get)))
        assertEquals(listOf(0, 640, 480, 24, 0, cover.size), List(6) { picture.getInt() })
        assertArrayEquals(cover, ByteArray(picture.remaining()).also(picture::get))
    }

    @Test fun onlyBlocksOfTheSameKindGo() {
        val first = blocks(patched(flac(0 to stream), SongTags("Old", "Someone", "First", cover)))
        val gain = VorbisDetails.comments(SongTags("Old", "Someone", "First")).let { old ->
            val line = "REPLAYGAIN_TRACK_GAIN=-6.5 dB".toByteArray()
            ByteBuffer.allocate(old.size + 4 + line.size).order(ByteOrder.LITTLE_ENDIAN).put(old).putInt(line.size).put(line).also { it.putInt(8, 4) }.array()
        }
        val seek = ByteArray(18) { 9 }
        val file = flac(0 to stream, 3 to seek, 4 to gain, first[2], 2 to ByteArray(6) { 5 }, 1 to ByteArray(100))
        val blocks = blocks(patched(file, SongTags("New", "Singer", "", cover + 1)))
        assertEquals(listOf(0, 4, 6, 3, 2, 1), blocks.map { it.first })
        assertArrayEquals(seek, blocks[3].second)
        assertEquals(listOf("TITLE=New", "ARTIST=Singer", "ALBUM=First", "REPLAYGAIN_TRACK_GAIN=-6.5 dB"), lines(blocks[1].second))
        // Without a cover of its own, the one in the file stays.
        assertTrue(blocks(patched(file, SongTags("New", "Singer"))).any { it.first == 6 })
    }

    @Test fun whatDoesNotAddUpIsLeftAlone() {
        fun patch(file: ByteArray) = FlacTags.patch(file.size.toLong(), SongTags("A", "B"), file.reader())
        val file = flac(0 to stream, 1 to ByteArray(10))
        for (cut in 0 until file.size - sound.size + 2) assertNull(patch(file.copyOf(cut)))
        assertNull(patch(flac(4 to ByteArray(8))))
        assertNull(patch(flac(0 to stream, 0 to stream)))
        assertNull(patch(file.copyOf().also { it[file.size - sound.size] = 0 }))
    }
}
