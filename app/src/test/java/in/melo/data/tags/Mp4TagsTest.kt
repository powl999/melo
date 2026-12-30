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
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp4TagsTest {
    private val tags = SongTags("केसरिया", "Arijit Singh", "Brahmāstra", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3))

    private fun box(type: String, vararg parts: ByteArray): ByteArray {
        val size = 8 + parts.sumOf { it.size }
        val out = ByteBuffer.allocate(size).putInt(size).put(type.toByteArray(Charsets.ISO_8859_1))
        parts.forEach { out.put(it) }
        return out.array()
    }
    private fun ints(vararg values: Int): ByteArray = ByteBuffer.allocate(values.size * 4).also { b -> values.forEach { b.putInt(it) } }.array()
    private fun longs(vararg values: Long): ByteArray = ByteBuffer.allocate(values.size * 8).also { b -> values.forEach { b.putLong(it) } }.array()
    private fun index(vararg table: ByteArray, extra: ByteArray = ByteArray(0)) =
        box("moov", box("mvhd", ByteArray(100)), box("trak", box("mdia", box("minf", box("stbl", *table)))), extra)

    private fun ByteArray.reader() = { at: Long, count: Int -> copyOfRange(at.toInt(), at.toInt() + count) }
    private fun apply(file: ByteArray, patch: FilePatch) =
        file.copyOfRange(0, patch.from.toInt()) + patch.replacement + file.copyOfRange(patch.until.toInt(), file.size)
    private fun find(file: ByteArray, type: String): Int =
        String(file, Charsets.ISO_8859_1).indexOf(type).also { assertTrue("no $type", it >= 0) }

    @Test fun theSoundIsFoundWhereItMovedTo() {
        val sound = ByteArray(64) { (it + 1).toByte() }
        val head = box("ftyp", ints(1, 2))
        val size = index(box("stco", ints(0, 2, 0, 0)), box("co64", ints(0, 1), longs(0))).size
        val start = head.size + size + 8
        val file = head + index(box("stco", ints(0, 2, start, start + 16)), box("co64", ints(0, 1), longs(start + 32L))) + box("mdat", sound)
        val patch = Mp4Tags.patch(file.size.toLong(), tags, file.reader())!!
        val out = apply(file, patch)
        assertEquals(file.size + patch.growth, out.size.toLong())
        val stco = find(out, "stco")
        val first = ByteBuffer.wrap(out).getInt(stco + 12)
        val second = ByteBuffer.wrap(out).getInt(stco + 16)
        val third = ByteBuffer.wrap(out).getLong(find(out, "co64") + 12)
        assertEquals(1, out[first].toInt())
        assertEquals(17, out[second].toInt())
        assertEquals(33, out[third.toInt()].toInt())
        // The index says its own size, so the sound's box still follows it.
        assertEquals(find(out, "mdat") - 4, (patch.from + ByteBuffer.wrap(out).getInt(patch.from.toInt())).toInt())
    }

    @Test fun titleArtistAlbumAndCoverAreInTheFile() {
        val file = box("ftyp", ints(1)) + index() + box("mdat", ByteArray(8))
        val out = apply(file, Mp4Tags.patch(file.size.toLong(), tags, file.reader())!!)
        val name = find(out, "\u00A9nam")
        val data = ByteBuffer.wrap(out)
        assertEquals("data", String(out, name + 8, 4))
        assertEquals(1, data.getInt(name + 12))
        val length = data.getInt(name + 4) - 16
        assertEquals("केसरिया", String(out, name + 20, length, Charsets.UTF_8))
        val cover = find(out, "covr")
        assertEquals(13, data.getInt(cover + 12))
        assertArrayEquals(tags.cover, out.copyOfRange(cover + 20, cover + 25))
        assertTrue(find(out, "udta") < find(out, "meta") && find(out, "meta") < find(out, "ilst"))
    }

    @Test fun soundBeforeTheIndexStaysWhereItIs() {
        val head = box("ftyp", ints(1)) + box("mdat", ByteArray(32) { it.toByte() })
        val file = head + index(box("stco", ints(0, 1, 20)))
        val out = apply(file, Mp4Tags.patch(file.size.toLong(), tags, file.reader())!!)
        assertEquals(20, ByteBuffer.wrap(out).getInt(find(out, "stco") + 12))
        assertArrayEquals(head, out.copyOf(head.size))
    }

    @Test fun aFileInFragmentsTakesThemWhenItsFragmentsPointWithinThemselves() {
        fun fragment(flags: Int) = box("moof", box("mfhd", ints(0, 1)), box("traf", box("tfhd", ints(flags, 1, 0, 0)))) + box("mdat", ByteArray(16))
        fun patchOf(file: ByteArray) = Mp4Tags.patch(file.size.toLong(), tags, file.reader())
        val start = box("ftyp", ints(1)) + index(box("stco", ints(0, 0)))
        val sidx = box("sidx", ByteArray(24))
        assertNotNull(patchOf(start + sidx + fragment(0x020000) + fragment(0x020000)))
        assertNull(patchOf(start + fragment(0x000001)))
        assertNull(patchOf(start + fragment(0x020000) + box("mfra", box("mfro", ints(0, 24)))))
        assertNull(patchOf(box("ftyp", ints(1)) + sidx + index() + fragment(0x020000)))
    }

    @Test fun detailsAlreadyThereAreLeftAlone() {
        val file = box("ftyp", ints(1)) + index(extra = box("udta", box("meta", ints(0), box("ilst")))) + box("mdat", ByteArray(8))
        assertNull(Mp4Tags.patch(file.size.toLong(), tags, file.reader()))
        // Something else in that box is kept beside the new details.
        val other = box("ftyp", ints(1)) + index(extra = box("udta", box("name", ByteArray(3)))) + box("mdat", ByteArray(8))
        val out = apply(other, Mp4Tags.patch(other.size.toLong(), tags, other.reader())!!)
        find(out, "name"); find(out, "ilst")
        assertEquals(1, String(out, Charsets.ISO_8859_1).split("udta").size - 1)
    }

    @Test fun aBrokenFileIsLeftAlone() {
        val broken = box("ftyp", ints(1)) + ints(9_999) + "moov".toByteArray() + ByteArray(12)
        assertNull(Mp4Tags.patch(broken.size.toLong(), tags, broken.reader()))
        assertNull(Mp4Tags.patch(0, tags, ByteArray(0).reader()))
        val table = box("ftyp", ints(1)) + index(box("stco", ints(0, 50, 1))) + box("mdat", ByteArray(8))
        assertNull(Mp4Tags.patch(table.size.toLong(), tags, table.reader()))
        val fine = box("ftyp", ints(1)) + index()
        assertNull(Mp4Tags.patch(fine.size.toLong(), SongTags("", ""), fine.reader()))
    }
}
