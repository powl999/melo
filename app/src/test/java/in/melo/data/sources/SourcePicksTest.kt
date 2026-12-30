/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.sources

import `in`.melo.data.BackupUnknown
import `in`.melo.data.addons.AddonTrack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcePicksTest {
    private val song = "spotify:track:A"
    private val row = SourcePick("shop", "r/1", "Song \"live\"", "Singer", 201, "Shop")
    private val video = SourcePick(SourcePick.YOUTUBE, "vid12345678", "Song", "Singer", null, "YouTube Music")

    @Test fun `a pick is kept, read back and cleared`() {
        var file: String? = null
        val store = SourcePickStore({ file }, { file = it })
        store.set(song, row)
        store.set("ytm:track:B", video)
        assertEquals(mapOf(song to row, "ytm:track:B" to video), SourcePickStore({ file }, {}).picks.value)
        store.set(song, null)
        assertEquals(mapOf("ytm:track:B" to video), SourcePickStore({ file }, {}).picks.value)
    }

    @Test fun `choosing the same again writes nothing`() {
        var writes = 0
        val store = SourcePickStore({ null }, { writes++ })
        store.set(song, row); store.set(song, row.copy()); store.set("other", null)
        assertEquals(1, writes)
    }

    @Test fun `a damaged file is no picks, and a damaged pick is left out`() {
        assertTrue(SourcePickStore.decode("{\"a\":").isEmpty())
        val some = """{"a":{"row":"1"},"b":{"source":"s"},"c":7,"d":{"source":"s","row":"1"}}"""
        assertEquals(mapOf("d" to SourcePick("s", "1", "", "", null)), SourcePickStore.decode(some))
    }

    @Test fun `no address is ever written`() {
        assertEquals(setOf("source", "row", "title", "artist", "name", "seconds"),
            JSONObject(SourcePickStore.encode(mapOf(song to row))).getJSONObject(song).keys().asSequence().toSet())
    }

    @Test fun `picks go through a backup, and an older one leaves them alone`() {
        val backup = JSONObject().put("format", "melo").put("sourcePicks", JSONObject(SourcePickStore.encode(mapOf(song to row))))
        val (known, unknown) = BackupUnknown.split(backup)
        assertEquals(0, unknown.length())
        assertEquals(mapOf(song to row), SourcePickStore.decode(known.getJSONObject("sourcePicks").toString()))
        assertNull(BackupUnknown.split(JSONObject("""{"format":"melo"}""")).first.optJSONObject("sourcePicks"))
    }

    @Test fun `only songs with other copies can change theirs`() {
        assertTrue(SourcePicks.canChange("ytm:track:abc"))
        assertTrue(SourcePicks.canChange("spotify:track:abc"))
        assertFalse(SourcePicks.canChange("spotify:episode:abc"))
        assertFalse(SourcePicks.canChange("local:track:7"))
    }

    @Test fun `a copy is the same by its source and row alone`() {
        assertTrue(row.isSameCopy(row.copy(title = "Renamed", durationSec = null)))
        assertFalse(row.isSameCopy(row.copy(sourceId = "other")))
        assertFalse(row.isSameCopy(null))
        assertEquals("ytm:track:vid12345678", video.videoTrackId)
        assertNull(row.videoTrackId)
    }

    @Test fun `each source answers on its own`() = runBlocking {
        val slow = CompletableDeferred<List<SourceRow>>()
        val job = kotlinx.coroutines.SupervisorJob()
        val search = SourceSearch(kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined + job)) { listOf(
            SourceSearch.Source("slow", "Slow") { slow.await() },
            SourceSearch.Source("broken", "Broken") { error("refused") },
            SourceSearch.Source("down", "Down") { null },
            SourceSearch.Source("empty", "Empty") { emptyList() },
            SourceSearch.Source("quick", "Quick") { listOf(SourceRow(row), SourceRow(row)) },
        ) }
        search.search(" song ")
        assertEquals(
            listOf(SourceAnswer.Looking, SourceAnswer.Failed, SourceAnswer.Failed, SourceAnswer.Nothing, SourceAnswer.Rows(listOf(SourceRow(row)))),
            search.groups.value.map { it.answer },
        )
        slow.complete(listOf(SourceRow(video)))
        assertEquals(SourceAnswer.Rows(listOf(SourceRow(video))), search.groups.value.first().answer)
        job.cancel()
    }

    @Test fun `the same words are asked once, and only the source that failed again`() {
        val asked = mutableListOf<String>()
        val search = SourceSearch(kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined)) { listOf(
            SourceSearch.Source("a", "A") { asked += "a:$it"; listOf(SourceRow(row)) },
        ) }
        search.search("song"); search.search("song "); search.search("")
        assertEquals(listOf("a:song"), asked)
        search.search("other")
        assertEquals(listOf("a:song", "a:other"), asked)
        search.retry("a")
        assertEquals(3, asked.size)
    }

    @Test fun `a row states the quality its source states`() {
        val track = AddonTrack("1", "Song", "Singer", duration = 200.0, audioQuality = "320kbps")
        assertEquals(320, SourceSearch.rowOf("s", "S", track).kbps)
        assertNull(SourceSearch.rowOf("s", "S", track).quality)
    }
}
