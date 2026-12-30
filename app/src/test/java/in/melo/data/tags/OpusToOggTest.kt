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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpusToOggTest {
    private val tags = SongTags("केसरिया", "Arijit Singh", "Brahmāstra", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3))

    // A WebM file by hand ------------------------------------------------------------------------

    private fun hex(id: Long): ByteArray = id.toString(16).let { if (it.length % 2 == 1) "0$it" else it }.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun size(value: Int) = ByteBuffer.allocate(4).putInt(value or 0x10000000).array()
    private fun el(id: Long, vararg parts: ByteArray): ByteArray = hex(id) + size(parts.sumOf { it.size }) + join(*parts)
    private fun open(id: Long, vararg parts: ByteArray): ByteArray = hex(id) + byteArrayOf(0x01) + ByteArray(7) { -1 } + join(*parts)
    private fun join(vararg parts: ByteArray) = ByteArrayOutputStream().also { out -> parts.forEach(out::write) }.toByteArray()
    private fun num(value: Int) = ByteBuffer.allocate(4).putInt(value).array()
    private fun real(value: Double) = ByteBuffer.allocate(8).putDouble(value).array()

    private val opusHead = "OpusHead".toByteArray() + byteArrayOf(1, 2, 0x38, 1, 0x80.toByte(), 0xBB.toByte(), 0, 0, 0, 0, 0)
    private fun track(codec: String = "A_OPUS", head: ByteArray = opusHead, vararg more: ByteArray) =
        el(0xAE, el(0xD7, num(1)), el(0x83, num(2)), el(0x86, codec.toByteArray()), el(0x63A2, head), *more)
    private fun block(time: Int, body: ByteArray, lacing: Int = 0) =
        byteArrayOf(0x81.toByte(), (time shr 8).toByte(), time.toByte(), (lacing shl 1).toByte()) + body
    private fun simple(time: Int, packet: ByteArray) = el(0xA3, block(time, packet))
    private fun cluster(time: Int, vararg blocks: ByteArray) = el(0x1F43B675, el(0xE7, num(time)), *blocks)
    private fun webm(vararg rest: ByteArray, tracks: ByteArray = track(), seconds: Double? = null) = el(0x1A45DFA3, el(0x4282, "webm".toByteArray())) + el(
        0x18538067, el(0xEC, ByteArray(9)),
        el(0x1549A966, el(0x2AD7B1, num(1_000_000)), *(seconds?.let { arrayOf(el(0x4489, real(it * 1000))) } ?: emptyArray())),
        el(0x1654AE6B, tracks), *rest,
    )

    /** Twenty milliseconds of sound, as far as its first byte goes. */
    private fun packet(index: Int, size: Int = 60 + index % 300) = Random(index).nextBytes(size).also { it[0] = 0xFC.toByte() }

    // And the Ogg file read back -----------------------------------------------------------------

    private class Page(val flags: Int, val place: Long, val serial: Int, val number: Int, val pieces: List<Int>, val body: ByteArray)

    private fun pages(file: ByteArray): List<Page> {
        val out = ArrayList<Page>()
        var at = 0
        while (at < file.size) {
            assertEquals("OggS", String(file, at, 4))
            val head = ByteBuffer.wrap(file, at, file.size - at).slice().order(ByteOrder.LITTLE_ENDIAN)
            val pieces = List(file[at + 26].toInt() and 0xFF) { file[at + 27 + it].toInt() and 0xFF }
            val end = at + 27 + pieces.size + pieces.sum()
            val page = file.copyOfRange(at, end)
            for (i in 22..25) page[i] = 0
            assertEquals(slowSum(page), head.getInt(22))
            out += Page(file[at + 5].toInt(), head.getLong(6), head.getInt(14), head.getInt(18), pieces, file.copyOfRange(at + 27 + pieces.size, end))
            at = end
        }
        out.forEachIndexed { index, page -> assertEquals(index, page.number); assertEquals(out[0].serial, page.serial) }
        assertEquals(listOf(0), out.indices.filter { out[it].flags and 2 != 0 })
        assertEquals(listOf(out.lastIndex), out.indices.filter { out[it].flags and 4 != 0 })
        return out
    }

    /** The check sum bit by bit, as the format describes it. */
    private fun slowSum(page: ByteArray): Int {
        var sum = 0
        for (byte in page) for (bit in 7 downTo 0) {
            val carry = (sum ushr 31) xor ((byte.toInt() shr bit) and 1)
            sum = (sum shl 1) xor (if (carry == 1) 0x04C11DB7 else 0)
        }
        return sum
    }

    private fun packets(pages: List<Page>): List<ByteArray> {
        val out = ArrayList<ByteArray>()
        val now = ByteArrayOutputStream()
        for (page in pages) {
            assertEquals(now.size() > 0, page.flags and 1 != 0)
            var at = 0
            var ended = false
            for (piece in page.pieces) {
                now.write(page.body, at, piece); at += piece
                if (piece < 255) { out += now.toByteArray(); now.reset(); ended = true }
            }
            assertEquals(ended, page.place != -1L)
        }
        assertEquals(0, now.size())
        return out
    }

    private fun lines(packet: ByteArray): Map<String, String> {
        assertEquals("OpusTags", String(packet, 0, 8))
        val data = ByteBuffer.wrap(packet, 8, packet.size - 8).order(ByteOrder.LITTLE_ENDIAN)
        fun text() = ByteArray(data.getInt()).also(data::get).let { String(it) }
        text()
        val out = List(data.getInt()) { text() }.associate { it.substringBefore('=') to it.substringAfter('=') }
        assertEquals(0, data.remaining())
        return out
    }

    private fun ByteArray.reader() = { at: Long, count: Int -> copyOfRange(at.toInt(), at.toInt() + count) }
    private fun convert(file: ByteArray, tags: SongTags = this.tags): ByteArray? {
        val length = OpusToOgg.length(file.size.toLong(), tags, file.reader()) ?: return null
        val out = ByteArrayOutputStream()
        OpusToOgg.write(file.size.toLong(), tags, file.reader(), out)
        assertEquals(length, out.size().toLong())
        return out.toByteArray()
    }
    private fun sound(ogg: ByteArray) = packets(pages(ogg)).drop(2)
    private fun assertSame(expected: List<ByteArray>, got: List<ByteArray>) {
        assertEquals(expected.size, got.size)
        expected.indices.forEach { assertArrayEquals("packet $it", expected[it], got[it]) }
    }

    @Test fun soundIsTheSameAndTheTagsAreThere() {
        val sound = List(500, ::packet)
        val file = webm(*sound.chunked(50).mapIndexed { c, part ->
            cluster(c * 1000, *part.mapIndexed { i, it -> simple(i * 20, it) }.toTypedArray())
        }.toTypedArray(), seconds = 10.0)
        val pages = pages(convert(file)!!)
        val all = packets(pages)
        assertArrayEquals(opusHead, all[0])
        assertSame(sound, all.drop(2))
        val lines = lines(all[1])
        assertEquals("केसरिया", lines["TITLE"]); assertEquals("Arijit Singh", lines["ARTIST"]); assertEquals("Brahmāstra", lines["ALBUM"])
        val picture = Base64.getDecoder().decode(lines["METADATA_BLOCK_PICTURE"])
        assertEquals(3, ByteBuffer.wrap(picture).getInt())
        assertArrayEquals(tags.cover, picture.copyOfRange(picture.size - 5, picture.size))
        // The head stands alone, the sound starts a page of its own, and time only goes forward.
        assertEquals(1, pages[0].pieces.size)
        assertEquals(listOf(0L, 0L), pages.take(2).map { it.place })
        val places = pages.drop(2).map { it.place }
        assertEquals(places.sorted(), places)
        assertEquals(500 * 960L, places.last())
        assertTrue(places.zipWithNext().all { (a, b) -> b - a <= 48_000 } && places.first() <= 48_000)
    }

    @Test fun aLargeCoverGoesOverManyPages() {
        for (size in intArrayOf(300_000, 191_231)) {
            val cover = Random(1).nextBytes(size).also { it[0] = 0xFF.toByte(); it[1] = 0xD8.toByte() }
            val ogg = convert(webm(cluster(0, simple(0, packet(1)))), SongTags("A", "B", "", cover))!!
            assertTrue(pages(ogg).count { it.place == -1L } >= 3)
            val lines = lines(packets(pages(ogg))[1])
            val picture = Base64.getDecoder().decode(lines["METADATA_BLOCK_PICTURE"])
            assertArrayEquals(cover, picture.copyOfRange(picture.size - size, picture.size))
            assertNull(lines["ALBUM"])
        }
    }

    @Test fun packetsOfEveryLengthFitTheirPages() {
        val sound = listOf(1, 2, 254, 255, 256, 510, 511, 65_024, 65_025, 65_026, 70_000, 255, 3).mapIndexed { i, size -> packet(i, size).also { if (size == 1) it[0] = 0xF8.toByte() } }
        assertSame(sound, sound(convert(webm(cluster(0, *sound.mapIndexed { i, it -> simple(i * 20, it) }.toTypedArray())))!!))
    }

    @Test fun packetsThatShareABlockComeApart() {
        val sound = listOf(packet(1, 300), packet(2, 255), packet(3, 90), packet(4, 700))
        val xiph = byteArrayOf(3, -1, 45, -1, 0, 90) + join(*sound.toTypedArray())
        // 300, then 45 less, then 165 less, each as a size of two bytes.
        val ebml = byteArrayOf(3, 0x41, 0x2C, (0x40 or ((8191 - 45) shr 8)).toByte(), (8191 - 45).toByte(), (0x40 or ((8191 - 165) shr 8)).toByte(), (8191 - 165).toByte()) + join(*sound.toTypedArray())
        assertSame(sound, sound(convert(webm(cluster(0, el(0xA3, block(0, xiph, 1)))))!!))
        assertSame(sound, sound(convert(webm(cluster(0, el(0xA0, el(0xA1, block(0, ebml, 3))))))!!))
        val even = List(4) { packet(it, 80) }
        assertSame(even, sound(convert(webm(cluster(0, el(0xA3, block(0, byteArrayOf(3) + join(*even.toTypedArray()), 2)))))!!))
        assertNull(convert(webm(cluster(0, el(0xA3, block(0, byteArrayOf(3) + ByteArray(81), 2))))))
        assertNull(convert(webm(cluster(0, el(0xA3, block(0, byteArrayOf(3, -1, -1, -1, 9), 1))))))
    }

    @Test fun clustersThatDoNotSayTheirSizeAreRead() {
        val sound = List(6, ::packet)
        fun part(at: Int) = open(0x1F43B675, el(0xE7, num(at * 20)), *List(3) { simple(it * 20, sound[at + it]) }.toTypedArray())
        val file = el(0x1A45DFA3, el(0x4282, "webm".toByteArray())) + open(0x18538067, el(0x1654AE6B, track()), part(0), part(3), el(0x1C53BB6B, ByteArray(4)))
        assertSame(sound, sound(convert(file)!!))
    }

    @Test fun theCutAtTheEndIsKept() {
        fun file(discard: Int, at: Int = 2) = webm(cluster(0, *List(3) { i ->
            if (i == at) el(0xA0, el(0xA1, block(i * 20, packet(i))), el(0x75A2, num(discard))) else simple(i * 20, packet(i))
        }.toTypedArray()))
        assertEquals(3 * 960L - 480, pages(convert(file(10_000_000))!!).last().place)
        assertNull(convert(file(10_000_000, at = 1)))
        assertNull(convert(file(30_000_000)))
        assertNull(convert(file(-10_000_000)))
    }

    @Test fun whatIsNotPlainWholeOpusStaysAsItWas() {
        val one = cluster(0, simple(0, packet(1)))
        assertNotNull(convert(webm(one)))
        assertNull(convert(webm(one, tracks = track("A_VORBIS"))))
        assertNull(convert(webm(one, tracks = track("A_OPUS", opusHead, el(0x6D80, ByteArray(3))))))
        assertNull(convert(webm(one, tracks = track() + track())))
        assertNull(convert(webm(one, tracks = track(head = ByteArray(19)))))
        assertNull(convert(webm(one, seconds = 5.0)))
        assertNull(convert(webm(cluster(0, el(0xAF, ByteArray(9))))))
        assertNull(convert(webm(cluster(0, simple(0, byteArrayOf(0xFF.toByte(), 0))))))
        assertNull(convert(webm(cluster(0, simple(0, packet(1)), simple(400, packet(2))))))
        assertNull(convert(webm()))
        assertNull(convert(ByteArray(40)))
    }

    /** However a file is cut or bent, the answer is a whole Ogg file or none, and never an error. */
    @Test fun damageIsNeverAnError() {
        val file = Base64.getDecoder().decode(SMALL)
        for (cut in 1 until file.size step 7) OpusToOgg.length(cut.toLong(), tags, file.reader())
        val random = Random(7)
        repeat(3000) {
            val bent = file.copyOf().also { b -> repeat(1 + it % 3) { b[random.nextInt(b.size)] = random.nextInt().toByte() } }
            convert(bent)?.let { ogg -> pages(ogg) }
        }
    }

    /** Half a second written by another program, 312 samples to leave out at the start. */
    @Test fun aFileFromElsewhere() {
        val file = Base64.getDecoder().decode(SMALL)
        val pages = pages(convert(file)!!)
        val all = packets(pages)
        assertEquals(SMALL_PACKETS, all.size - 2)
        assertEquals("OpusHead", String(all[0], 0, 8))
        var at = 0
        for (packet in all.drop(2)) {
            at = (at..file.size - packet.size).first { i -> packet.indices.all { file[i + it] == packet[it] } } + packet.size
        }
        assertEquals(24_000L + 312, pages.last().place)
    }

    private companion object {
        const val SMALL_PACKETS = 26
        const val SMALL = 
            "GkXfo59ChoEBQveBAULygQRC84EIQoKEd2VibUKHgQRChYECGFOAZwEAAAAAAAktEU2bdLpNu4tTq4QVSalmU6yBoU27i1OrhBZUrmtTrIHYTbuMU6uEElTDZ1OsggFOTbuMU6uEHFO7" +
            "a1OsggkX7AEAAAAAAABZAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAV" +
            "SalmsirXsYMPQkBNgI1MYXZmNjMuMTYuMTAwV0GNTGF2ZjYzLjE2LjEwMESJiEB/wAAAAAAAFlSua/GuAQAAAAAAAGjXgQFzxYhC7/DLwITOQZyBACK1nIN1bmSIgQCGhkFfT1BVU1aq" +
            "g2MuoFa7hATEtACDgQIj44OEATEtAOGRn4EBtYhA53AAAAAAAGJkgSBV7oEAY6KTT3B1c0hlYWQBATgBgLsAAAAAABJUw2f9c3OgY8CAZ8iaRaOHRU5DT0RFUkSHjUxhdmY2My4xNi4x" +
            "MDBzc9djwItjxYhC7/DLwITOQWfIokWjh0VOQ09ERVJEh5VMYXZjNjMuMjQuMTAwIGxpYm9wdXNnyKFFo4hEVVJBVElPTkSHkzAwOjAwOjAwLjUwODAwMDAwMAAfQ7Z1R0HngQCj4YEA" +
            "AIB4gRaGEXb0dQAABghW4Y0/JafBaojmLW/KYgarPsPJEjTbU7QdKFJzCmJXjA6R9mvGEeMoo0KS7uRxEq5EPwjn4YRsuoNR7eOlwbEeZBbB1XTTonFl55EpAYBTFQWjvoEAFYB4m+WY" +
            "InpDFgp/ER2Co8ugzmY7Q45IofTC5PSUP22/MpMGP9vA5DuaJ47SlV96YXs7U9MPzbogf4lKo8GBACmAeJj+frUkYADwBODn76VFRtx/3JwaZxbXrz3B3J3yFsokTcNlBRaxfj9DjeDs" +
            "CbaZTYMhFuJDBt2XPjlxZ6PCgQA9gHiY/n61I9VWfUOY0EWMeJyctyHz01jf39JaYsFvdAHMGoqDxa45b54GKWUziN7NquXKJnS/jBe3pU0Vgktbo8aBAFGAeJj+frUkYABKeDM0BIFX" +
            "mlKZec+3hlyE6m9JcSgC6zk7YfmCj/18CyAveXbdQBb0jheO8BZ3ceWJ2wu1zRkPMbdgo8iBAGWAeJj+frUj1VZvoDrsOgCVKLjNboMQtvjASR4xiZTrKSGaxJjGkVqZMgMgvJElbPjK" +
            "9mdqYkT4f1Oe2ccxRp9e/9MnoWqjtYEAeYB4mP6/pP1ENtAcBeWbVJED/gUftp43S9EKhjkDtqc1jMbmW/uaF/aethMPzX+JuiBRo7iBAI2AeJj+dc5XJ5jw7RCMLOrFV5BMtkm3/uDy" +
            "2PHFGJrKSDZZq3I7w2IhrBX3qbiTBt05cZc+Z6PHgQChgHiY/n61JGAAU6H0hiaQVAxZXORoe7p66c7EsRqvj8gIBNPJRmF7v7H2G6VmSx5EwKsgaAYo36DkPYI1XoRHTRWCS1ujxYEA" +
            "tYB4mP5+tNvtZAfwcf3TrKR8lzeKgwlx8LuLLfRBBboNqMwbiyJvIjjwvJnoYbdJNhH0eJF9VnhW3a5pO2EZDzG3YKO9gQDJgHiY/n61JGAA77lT84M4oEwER89vDriuUhI8qabzTZ9B" +
            "xQKC9G3Ztiwz1w2ekqaZfLBh5ij/0yehaqPCgQDdgHiY/n61JGAAUBzPD+MmZJ8llIk16PURV3tkSOjiZtTNaUwWkx/OLphLUPtDFuqLB8Q8+MRjVbCFmbogf4lRo7uBAPGAeJj+dc6B" +
            "EVOcLwp/sGPiQ9Lv7elLtuvdhVlJsNb16OeY6gOwKCs2UPkEqz8gkCcSIsA5cZc+Z6OygQEFgHiY/n61JGAAU6IAPvhc9osAJBT3rQxUzgWn6MbbdE5cqW4oN/oxEdV6gktNFVujr4EB" +
            "GYB4mP5+tNvtZLjtZsQFidz2OQdcUNdrqIAhCfHwL0EYz6oXNAYgtTG3GQ9go6qBAS2AeJj+frXbNK3SAxdSe0KCs9xyhbZv5OahwLK3BHIMOh29J6H/02qjrIEBQYB4mP5+tNx4Dwff" +
            "d67fm6kT9IjTc+eRZyWkGTku1W3Yfm9qen+JuiBRo7KBAVWAeJj+dc8klbPOvMAiu8PQP6T+9J3e/YiXg//OZXzSraAD7kwf5OJDBt2XPjlxZ6PNgQFpgHiY/n61JGAAU6HxjAgtOqlx" +
            "rjx6Jmp/5EjUuSEVhj9hS86r17elgktNFVtk0hjHQegbW8MCzNiQ3bQpU9ueUmKa3zkUAyrwezaj0YEBfYD4sa3uf2oIyiPBpr/fE7F42z40W9fPfT4eYBS8Fd6lxAYVF3glEbYh/vSC" +
            "+zTmbHNTdMt3vTlTO75s2a7volloog9t6+QLwDgM5qKD7qPSgQGRgPixoaEfV/lsJtcflKQwAytO1l3aUyz+FSuR0mOSSWdp/D+ZFINfVQe96Im50bbmpmN7dbH2IzXtKrHmzaFCPUKW" +
            "WB/2GpFSLZIaIABv7qPSgQGlgPiv6SGmIjmlfW5H+zFEnRNOgnU5zSpuctyDGgw8Ea0JwwNi5MWlHNV475IUUfswvJTGxqi1xQQa8t1+1VpzRwPy7E+3w1tuHDo4lcaz7qPRgQG5gPix" +
            "rXNWA2PC20CZvH2CM5jJEyH0wJKENmX+XiUS0HIK33efLMsRYGrbJa0yWZ2HQvqsNcNs9QMbt9o3h+JdiG9pLJ9qkxaCU/feIuvuo9GBAc2A+LBFp/Z3ndFHBDJlhgku1oRWgPpo0Qo3" +
            "ZjZUFo6kmmqmB1NkkkU40FfbtNQuMVv2Hh8OiGYM+bmLsXl5gyZfP7zp0LNmV77l1TJCT+6j04EB4YD4sXKaO4XrkyK2L9r902yV3W7MvaXldh21smeK6cs7CbCmuWL/Uc4mCujbA/96" +
            "FdfeczKjMJfJuTH8yJKk95UV1n6rgY/MEdeeTEZ5HnvuoECGofqBAfUA+LTr89+x22VkevB3m3GMc5iydWLxYp0Jmcz2F4cqpRF5BLtpzJKWmjALrH5d4k7acCOPlrCLFOMHsed7/sNI" +
            "rrdZQ70sNZmhM0E4qFm4zzT2ujohHXmNnnQtvr7o4U38ng6KZzLO3kg88RpfpjNn+xJqslz2rZuBB3WihADN/mAcU7trkbuPs4EAt4r3gQHxggHQ8IED"
    }
}
