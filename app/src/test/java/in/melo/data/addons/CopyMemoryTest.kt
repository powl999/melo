/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.addons

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

/** How long what a lookup learned stands, on a clock moved by hand. */
class CopyMemoryTest {
    private var now = 1_000_000L
    private val memory = CopyMemory { now }
    private val row = AddonTrack(id = "7")
    private val minute = 60_000L

    @Test fun aTrueMissStandsTenMinutes() {
        memory.miss("song", settled = true)
        now += 9 * minute
        assertEquals(minute, memory.missLeftMs("song"))
        now += minute
        assertEquals(0L, memory.missLeftMs("song"))
    }

    @Test fun aSourceThatWasNotHeardIsAskedAgainSoon() {
        memory.miss("song", settled = false)
        assertTrue(memory.missLeftMs("song") > 0)
        now += 20_000
        assertEquals(0L, memory.missLeftMs("song"))
    }

    @Test fun aLossyCopyIsNoLastWord() {
        memory.remember("flac", "muzo", row, lossy = false, settled = false)
        memory.remember("lossy", "jiosaavn", row, lossy = true, settled = true)
        memory.remember("hurried", "jiosaavn", row, lossy = true, settled = false)
        now += 20_000
        assertNull(memory.match("hurried"))
        assertNotNull(memory.match("lossy"))
        now += 10 * minute
        assertNull(memory.match("lossy"))
        now += 600 * minute
        assertEquals("7", memory.match("flac")?.row?.id)
    }

    @Test fun aRefusedRowIsForgottenAndPassedOverForAWhile() {
        memory.remember("song", "muzo", row, lossy = false, settled = true)
        memory.rest("song", "muzo", "7", CopyMemory.REFUSED_REST_MS)
        assertNull(memory.match("song"))
        assertTrue(memory.isResting("muzo", "7"))
        assertFalse(memory.isResting("muzo", "8"))
        assertFalse(memory.isResting("jiosaavn", "7"))
        now += CopyMemory.REFUSED_REST_MS
        assertFalse(memory.isResting("muzo", "7"))
    }

    @Test fun askingByHandWakesOnlyThatTracksRows() {
        memory.rest("song", "muzo", "7", CopyMemory.REFUSED_REST_MS)
        memory.rest("other", "muzo", "8", CopyMemory.REFUSED_REST_MS)
        memory.wake("song")
        assertFalse(memory.isResting("muzo", "7"))
        assertTrue(memory.isResting("muzo", "8"))
    }

    @Test fun aSourceAskingForABreakGetsIt() {
        memory.quiet("muzo", CopyMemory.QUIET_MS)
        assertTrue(memory.isQuiet("muzo"))
        assertFalse(memory.isQuiet("jiosaavn"))
        now += CopyMemory.QUIET_MS
        assertFalse(memory.isQuiet("muzo"))
    }

    @Test fun aRateLimitIsKeptForAsLongAsItSays() {
        assertEquals(500L, AddonClient.retryAfterMs(null, 0))
        assertEquals(1_000L, AddonClient.retryAfterMs(null, 1))
        assertEquals(3_000L, AddonClient.retryAfterMs("3", 0))
        assertEquals(600_000L, AddonClient.retryAfterMs("600", 0))
        assertEquals(CopyMemory.MOST_QUIET_MS, AddonClient.retryAfterMs("86400", 0))
    }

    @Test fun aNewLinkIsAskedForOnlyOnceTheOldAnswerIsDropped() = runBlocking {
        var asked = 0
        val calls = SharedCalls<Int>(60_000L, CoroutineScope(Dispatchers.Default))
        assertEquals(1, calls.get("7") { Result.success(++asked) }.getOrThrow())
        assertEquals(1, calls.get("7") { Result.success(++asked) }.getOrThrow())
        calls.forget("7")
        assertEquals(2, calls.get("7") { Result.success(++asked) }.getOrThrow())
    }

    @Test fun theLogTellsAMissFromAnAnswerThatNeverCame() {
        assertEquals("nothing found in 1 search(es)", AddonLook("A").apply { searched(0, 0, 0, 0) }.summary)
        assertEquals("no match among 15 row(s) from 1 search(es)", AddonLook("A").apply { searched(15, 0, 0, 0) }.summary)
        assertEquals("2 row(s) of the title and artist, all of another length", AddonLook("A").apply { searched(15, 2, 0, 0) }.summary)
        assertEquals("matched, but would not open (HTTP 404)",
            AddonLook("A").apply { searched(15, 2, 1, 0); notOpened("HTTP 404") }.summary)
        assertEquals("not heard (timed out)", AddonLook("A").apply { searched(0, 0, 0, 0); failed("timed out") }.summary)
    }

    @Test fun onlyAnAnswerWithNothingHeldBackSettlesIt() {
        assertTrue(AddonLook("A").apply { searched(15, 0, 0, 0) }.settled)
        assertFalse(AddonLook("A").apply { searched(0, 0, 0, 1) }.settled)
        assertFalse(AddonLook("A").apply { searched(15, 0, 0, 0); failed("HTTP 503") }.settled)
    }

    @Test fun aReasonNeverHoldsAnAddress() {
        assertEquals("timed out", reasonOf(SocketTimeoutException("https://h.example/muzo_key")))
        assertEquals("HTTP 503", reasonOf(IOException("search: HTTP 503")))
        assertEquals("IOException", reasonOf(IOException("Failed to connect to h.example/muzo_key")))
        assertEquals("unreadable answer", reasonOf(SerializationException("JSON input: https://h.example/muzo_key")))
    }
}
