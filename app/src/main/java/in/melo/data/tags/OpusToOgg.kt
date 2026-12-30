/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.tags

import java.io.OutputStream

/**
 * Moves the Opus sound of a WebM file into an Ogg file, whose title, artist, album and cover other
 * players read. The packets of sound are the same, byte for byte and in the same order; only what
 * is around them is new.
 */
object OpusToOgg {
    /** The file laid out differently from what this knows, or damaged. */
    private class Unknown(what: String) : java.io.IOException(what)

    /**
     * How long the Ogg file of [tags] will be, or null when the WebM file of [length] bytes is
     * better left as it is: other sound than Opus, encrypted, or not whole. Goes through all of the
     * file, so [write] meets nothing new. [read] gives that many bytes from that place.
     */
    fun length(length: Long, tags: SongTags, read: (at: Long, count: Int) -> ByteArray): Long? {
        var size = 0L
        val count = object : OutputStream() {
            override fun write(b: Int) { size++ }
            override fun write(b: ByteArray, off: Int, len: Int) { size += len }
        }
        return try { write(length, tags, read, count); size } catch (_: Unknown) { null } catch (_: ArithmeticException) { null }
    }

    /** Writes the Ogg file to [sink], a page at a time. */
    fun write(length: Long, tags: SongTags, read: (at: Long, count: Int) -> ByteArray, sink: OutputStream) {
        val file = Input(length, read)
        val pages = OggPages(sink, serial = 0x4D656C6F xor length.toInt())
        var sound: Sound? = null
        var started = false
        var scale = 1_000_000L
        var said: Double? = null
        var cluster: Long? = null
        var seenHead = false
        var seenSegment = false
        // Segments and clusters are walked into rather than measured, so one that does not say its size is no different.
        while (file.at < length) {
            val id = file.id()
            val size = file.size()
            if (id == SEGMENT || id == CLUSTER) {
                if (id == SEGMENT) { if (seenSegment || !seenHead) throw Unknown("segments"); seenSegment = true }
                else { if (!seenSegment) throw Unknown("cluster outside"); cluster = null }
                continue
            }
            if (size == null || size > length - file.at) throw Unknown("size of ${id.toString(16)}")
            val end = file.at + size
            when (id) {
                HEAD -> { if (seenHead) throw Unknown("two heads"); seenHead = true; file.at = end }
                INFO -> {
                    file.children(end) { child, bytes ->
                        when (child) {
                            TIME_SCALE -> scale = file.number(bytes)
                            DURATION -> said = file.real(bytes)
                        }
                    }
                    if (scale !in 1..1_000_000_000L) throw Unknown("time scale")
                }
                TRACKS -> { if (sound != null) throw Unknown("two lists of tracks"); sound = track(file, end) }
                CLUSTER_TIME -> cluster = file.number(size)
                SIMPLE_BLOCK, BLOCK_GROUP -> {
                    val to = sound ?: throw Unknown("sound before its track")
                    val start = cluster ?: throw Unknown("a block without a time")
                    if (!started) {
                        started = true
                        pages.packet(to.head, 0); pages.flush()
                        val picture = tags.cover?.let(VorbisDetails::picture)
                        pages.packet("OpusTags".toByteArray() + VorbisDetails.comments(tags, picture), 0); pages.flush()
                    }
                    var discard = 0L
                    var block: ByteArray? = null
                    if (id == SIMPLE_BLOCK) block = file.block(size) else file.children(end) { child, bytes ->
                        when (child) {
                            BLOCK -> { if (block != null) throw Unknown("two blocks in a group"); block = file.block(bytes) }
                            DISCARD -> discard = file.signed(bytes)
                        }
                    }
                    to.take(block ?: throw Unknown("a group without a block"), start, scale, discard, pages)
                }
                // Lists of places, chapters and the like, which mean nothing in another file.
                SEEK_HEAD, CUES, CHAPTERS, TAGS, ATTACHMENTS, VOID, CHECKSUM, POSITION, BEFORE, SILENT -> file.at = end
                else -> throw Unknown("element ${id.toString(16)}")
            }
            if (file.at != end) throw Unknown("an element with another end")
        }
        val done = sound?.takeIf { started } ?: throw Unknown("no sound")
        done.finish(said?.let { it * scale / 1e9 }, pages)
    }

    /** The one track of the file, which has to be plain Opus. */
    private fun track(file: Input, end: Long): Sound {
        var found: Sound? = null
        file.children(end) { child, bytes ->
            if (child != TRACK) return@children
            if (found != null) throw Unknown("more than one track")
            var number = 0L
            var type = 0L
            var codec = ""
            var head = ByteArray(0)
            file.children(file.at + bytes) { part, size ->
                when (part) {
                    TRACK_NUMBER -> number = file.number(size)
                    TRACK_TYPE -> type = file.number(size)
                    CODEC -> codec = String(file.block(size), Charsets.ISO_8859_1).trimEnd('\u0000')
                    CODEC_HEAD -> head = file.block(size)
                    ENCODINGS -> throw Unknown("encrypted or packed")
                }
            }
            if (type != SOUND || codec != "A_OPUS") throw Unknown("other sound than Opus")
            // The head an Ogg file starts with is kept in the track as it is.
            val whole = head.size >= 19 && String(head, 0, 8, Charsets.ISO_8859_1) == "OpusHead" && head[8].toInt() and 0xF0 == 0 &&
                head[9].toInt() != 0 && (head[18].toInt() == 0 || head.size >= 21 + (head[9].toInt() and 0xFF))
            if (!whole) throw Unknown("Opus head")
            found = Sound(number, head)
        }
        return found ?: throw Unknown("no track")
    }

    /** The sound as it goes by: one packet is held back, since the last one is written differently. */
    private class Sound(val number: Long, val head: ByteArray) {
        private var held: ByteArray? = null
        private var samples = 0L
        private var discarded = 0L
        private var first: Long? = null

        fun take(block: ByteArray, cluster: Long, scale: Long, discard: Long, pages: OggPages) {
            // Only the file's very end may be cut.
            if (discarded != 0L) throw Unknown("a cut in the middle")
            val input = Input(block.size.toLong()) { at, count -> block.copyOfRange(at.toInt(), at.toInt() + count) }
            if (input.size() != number) throw Unknown("another track")
            val time = cluster + ((input.byte() shl 8) or input.byte()).toShort()
            val lacing = (input.byte() shr 1) and 3
            val nanos = Math.multiplyExact(time, scale)
            val begin = first ?: nanos.also { first = it }
            // Sound that is missing would shift all that follows.
            if (kotlin.math.abs((nanos - begin) - samples * 1_000_000_000L / RATE) > MAX_GAP_NANOS) throw Unknown("a gap")
            for (size in sizes(input, lacing, block.size)) {
                val packet = block.copyOfRange(input.at.toInt(), input.at.toInt() + size)
                input.at += size
                held?.let { pages.sound(it, samples) }
                held = packet
                samples += samplesIn(packet)
            }
            if (discard != 0L) {
                discarded = (Math.multiplyExact(discard, RATE.toLong()) + 500_000_000L) / 1_000_000_000L
                if (discard < 0 || discarded > samplesIn(held!!)) throw Unknown("a cut longer than the packet")
            }
        }

        /** The sizes of the packets that share a block. */
        private fun sizes(input: Input, lacing: Int, whole: Int): List<Int> {
            if (lacing == 0) return listOf(whole - input.at.toInt()).also { if (it[0] <= 0) throw Unknown("an empty block") }
            val count = input.byte() + 1
            val sizes = ArrayList<Int>(count)
            when (lacing) {
                1 -> repeat(count - 1) {
                    var size = 0
                    do { val part = input.byte(); size += part } while (part == 255)
                    sizes += size
                }
                3 -> repeat(count - 1) { index ->
                    val size = if (index == 0) input.size() ?: throw Unknown("lacing") else sizes.last() + input.difference()
                    if (size !in 1..whole.toLong()) throw Unknown("lacing")
                    sizes += size.toInt()
                }
            }
            val left = whole - input.at.toInt()
            if (lacing == 2) { if (left % count != 0) throw Unknown("lacing"); repeat(count) { sizes += left / count } }
            else sizes += left - sizes.sum()
            if (sizes.any { it <= 0 } || sizes.sum() != left) throw Unknown("lacing")
            return sizes
        }

        fun finish(seconds: Double?, pages: OggPages) {
            val last = held ?: throw Unknown("no sound")
            // A download that lost its end says it is longer than it is.
            if (seconds != null && samples.toDouble() / RATE < seconds - MAX_SHORT_SECONDS) throw Unknown("the end is missing")
            pages.sound(last, samples - discarded)
            pages.flush(last = true)
        }
    }

    /** How much sound a packet holds, at 48 kHz, by its first byte or two. */
    internal fun samplesIn(packet: ByteArray): Int {
        val first = packet[0].toInt() and 0xFF
        val kind = first shr 3
        val frame = when {
            kind < 12 -> SPEECH[kind and 3]
            kind < 16 -> SPEECH[kind and 1]
            else -> 120 shl (kind and 3)
        }
        val frames = when (first and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (packet.size < 2) 0 else packet[1].toInt() and 0x3F
        }
        val samples = frame * frames
        if (samples !in 1..5760) throw Unknown("a packet of no known length")
        return samples
    }

    /** Reads a file from front to back, a good piece at a time. */
    private class Input(private val length: Long, private val read: (Long, Int) -> ByteArray) {
        var at = 0L
        private var piece = ByteArray(0)
        private var start = 0L

        fun byte(): Int {
            if (at < start || at >= start + piece.size) {
                if (at >= length) throw Unknown("the file ends early")
                piece = read(at, minOf(PIECE, length - at).toInt())
                start = at
            }
            return piece[(at++ - start).toInt()].toInt() and 0xFF
        }

        fun block(size: Long): ByteArray {
            if (size !in 0..MAX_BLOCK || size > length - at) throw Unknown("a block of $size bytes")
            val out = ByteArray(size.toInt())
            var done = 0
            while (done < out.size) {
                out[done++] = byte().toByte()
                val ready = minOf(start + piece.size - at, (out.size - done).toLong()).toInt()
                piece.copyInto(out, done, (at - start).toInt(), (at - start).toInt() + ready)
                done += ready; at += ready
            }
            return out
        }

        fun id(): Long {
            val first = byte()
            val width = Integer.numberOfLeadingZeros(first) - 23
            if (width > 4) throw Unknown("an id")
            var value = first.toLong()
            repeat(width - 1) { value = (value shl 8) or byte().toLong() }
            return value
        }

        /** A size, or null for one the file leaves open. */
        fun size(): Long? = sized().let { (value, width) -> value.takeIf { it != (1L shl (7 * width)) - 1 } }

        /** How much one laced packet is larger than the one before it. */
        fun difference(): Long = sized().let { (value, width) -> value - ((1L shl (7 * width - 1)) - 1) }

        private fun sized(): Pair<Long, Int> {
            val first = byte()
            val width = Integer.numberOfLeadingZeros(first) - 23
            if (width > 8) throw Unknown("a size")
            var value = (first and ((1 shl (8 - width)) - 1)).toLong()
            repeat(width - 1) { value = (value shl 8) or byte().toLong() }
            return value to width
        }

        fun number(size: Long): Long {
            if (size !in 0..8) throw Unknown("a number")
            var value = 0L
            repeat(size.toInt()) { value = (value shl 8) or byte().toLong() }
            if (value < 0) throw Unknown("a number")
            return value
        }

        fun signed(size: Long): Long {
            if (size !in 1..8) throw Unknown("a number")
            var value = byte().toByte().toLong()
            repeat(size.toInt() - 1) { value = (value shl 8) or byte().toLong() }
            return value
        }

        fun real(size: Long): Double = when (size) {
            4L -> java.lang.Float.intBitsToFloat(number(4).toInt()).toDouble()
            8L -> java.lang.Double.longBitsToDouble(number(8))
            else -> throw Unknown("a number")
        }.also { if (!it.isFinite() || it < 0) throw Unknown("a number") }

        /** Each element up to [end]. What [each] does not read is stepped over. */
        fun children(end: Long, each: (id: Long, size: Long) -> Unit) {
            if (end > length) throw Unknown("an element past the end")
            while (at < end) {
                val id = id()
                val size = size() ?: throw Unknown("an open size inside")
                val next = at + size
                if (size > end - at) throw Unknown("an element past its parent")
                each(id, size)
                if (at > next) throw Unknown("an element with another end")
                at = next
            }
            if (at != end) throw Unknown("an element with another end")
        }
    }

    private val SPEECH = intArrayOf(480, 960, 1920, 2880)
    private const val RATE = 48_000
    /** Times are kept in whole milliseconds, and some writers start a little off. */
    private const val MAX_GAP_NANOS = 100_000_000L
    private const val MAX_SHORT_SECONDS = 1.0
    private const val PIECE = 128L * 1024
    private const val MAX_BLOCK = 4L * 1024 * 1024

    private const val HEAD = 0x1A45DFA3L
    private const val SEGMENT = 0x18538067L
    private const val INFO = 0x1549A966L
    private const val TIME_SCALE = 0x2AD7B1L
    private const val DURATION = 0x4489L
    private const val TRACKS = 0x1654AE6BL
    private const val TRACK = 0xAEL
    private const val TRACK_NUMBER = 0xD7L
    private const val TRACK_TYPE = 0x83L
    private const val SOUND = 2L
    private const val CODEC = 0x86L
    private const val CODEC_HEAD = 0x63A2L
    private const val ENCODINGS = 0x6D80L
    private const val CLUSTER = 0x1F43B675L
    private const val CLUSTER_TIME = 0xE7L
    private const val SIMPLE_BLOCK = 0xA3L
    private const val BLOCK_GROUP = 0xA0L
    private const val BLOCK = 0xA1L
    private const val DISCARD = 0x75A2L
    private const val SEEK_HEAD = 0x114D9B74L
    private const val CUES = 0x1C53BB6BL
    private const val CHAPTERS = 0x1043A770L
    private const val TAGS = 0x1254C367L
    private const val ATTACHMENTS = 0x1941A469L
    private const val VOID = 0xECL
    private const val CHECKSUM = 0xBFL
    private const val POSITION = 0xA7L
    private const val BEFORE = 0xABL
    private const val SILENT = 0x5854L
}

/** Lays packets out as the pages of an Ogg file. */
internal class OggPages(private val sink: OutputStream, private val serial: Int) {
    private val pieces = ByteArray(255)
    private var count = 0
    private val body = java.io.ByteArrayOutputStream()
    private var place = NONE
    private var begun = false
    private var goesOn = false
    private var number = 0
    private var pageStart = 0L
    private var before = 0L

    /** A packet of sound, after which [samples] have gone by. A page holds about a second. */
    fun sound(packet: ByteArray, samples: Long) {
        if (count > 0 && (count + packet.size / 255 + 1 > pieces.size || samples - pageStart > SECOND)) flush()
        if (count == 0) pageStart = before
        packet(packet, samples)
        before = samples
    }

    /** A packet that ends at [samples]. A long one goes on over as many pages as it takes. */
    fun packet(packet: ByteArray, samples: Long) {
        var at = 0
        while (true) {
            if (count == pieces.size) { flush(); goesOn = at > 0 }
            val size = minOf(255, packet.size - at)
            pieces[count++] = size.toByte()
            body.write(packet, at, size)
            at += size
            if (size < 255) break
        }
        place = samples
    }

    fun flush(last: Boolean = false) {
        if (count == 0) return
        val page = ByteArray(27 + count + body.size())
        "OggS".toByteArray().copyInto(page)
        page[5] = ((if (goesOn) 1 else 0) or (if (begun) 0 else 2) or (if (last) 4 else 0)).toByte()
        // A page in which no packet ends has no place in time.
        for (i in 0 until 8) page[6 + i] = (place ushr (8 * i)).toByte()
        for (i in 0 until 4) { page[14 + i] = (serial ushr (8 * i)).toByte(); page[18 + i] = (number ushr (8 * i)).toByte() }
        page[26] = count.toByte()
        pieces.copyInto(page, 27, 0, count)
        body.toByteArray().copyInto(page, 27 + count)
        val sum = checksum(page)
        for (i in 0 until 4) page[22 + i] = (sum ushr (8 * i)).toByte()
        sink.write(page, 0, page.size)
        count = 0; body.reset(); place = NONE; begun = true; goesOn = false; number++
    }

    companion object {
        private const val NONE = -1L
        private const val SECOND = 48_000L
        private val TABLE = IntArray(256) { start ->
            (0 until 8).fold(start shl 24) { value, _ -> if (value < 0) (value shl 1) xor 0x04C11DB7 else value shl 1 }
        }

        /** Ogg's own check sum over a page whose sum is still zero. */
        fun checksum(page: ByteArray): Int = page.fold(0) { sum, byte -> (sum shl 8) xor TABLE[((sum ushr 24) xor byte.toInt()) and 0xFF] }
    }
}
