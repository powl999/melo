package `in`.melo.data.addons

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The order a source is searched and its rows opened in, with doubles for both. */
class AddonLookupTest {
    private val target = AddonMatcher.Target("Gaana", "Singer", 200)
    private fun row(id: String, title: String = "Gaana", sec: Int? = 200, format: String = "flac", album: String = "") =
        AddonTrack(id = id, title = title, artist = "Singer", album = album, duration = sec?.toDouble(), format = format)
    private fun stream(row: AddonTrack, codec: String = "flac") =
        ResolvedStream("a", "A", row.id, AddonStream(url = "https://h.example/${row.id}", codec = codec, bitrate = if (codec == "flac") null else 256.0), row.durationSec)

    private suspend fun look(
        target: AddonMatcher.Target = this.target, idOfRecording: String? = null,
        search: suspend (String) -> List<AddonTrack>?, open: suspend (AddonTrack) -> ResolvedStream?,
    ) = AddonResolver.firstCopy(target, 5, "A", idOfRecording, search, open)?.second?.id

    @Test fun rowsThatDoNotOpenLeaveTheNextWordingToTry() = runTest {
        val asked = mutableListOf<String>()
        val found = look(
            search = { asked += it; if (asked.size == 1) listOf(row("dead")) else listOf(row("dead"), row("good")) },
            open = { if (it.id == "good") stream(it) else null },
        )
        assertEquals("good", found)
        assertEquals(listOf("gaana singer", "gaana"), asked)
    }

    @Test fun nothingUnderOneWordingLeavesTheNextToTry() = runTest {
        assertEquals("good", look(search = { if (it == "gaana") listOf(row("good")) else emptyList() }, open = { stream(it) }))
    }

    @Test fun anUnreachableSourceIsNotAskedAgain() = runTest {
        var asked = 0
        assertNull(look(search = { asked++; null }, open = { stream(it) }))
        assertEquals(1, asked)
    }

    @Test fun otherReleasesAreOpenedOnlyWhenTheClosestDoNot() = runTest {
        val own = row("own", format = "mp3", album = "Film")
        val other = row("other", album = "Collection")
        val wanted = target.copy(album = "Film")
        assertEquals("own", look(wanted, search = { listOf(other, own) }, open = { stream(it, if (it.id == "own") "aac" else "flac") }))
        assertEquals("other", look(wanted, search = { listOf(other, own) }, open = { if (it.id == "own") null else stream(it) }))
    }

    @Test fun moreThanThreeDeadRowsDoNotHideAGoodOne() = runTest {
        val dead = (1..3).map { row("dead$it") }
        assertEquals("good", look(search = { dead + row("good", sec = 204) }, open = { if (it.id == "good") stream(it) else null }))
    }

    @Test fun theWholeTitleGoesAheadOfAPartWhateverTheQuality() = runTest {
        val rows = listOf(row("part", title = "Kyunki Tum Gaana"), row("whole", title = "Tum Gaana", format = "mp3"))
        assertEquals("whole", look(AddonMatcher.Target("Tum Gaana", "Singer", 200), search = { rows }, open = { stream(it, if (it.id == "whole") "aac" else "flac") }))
    }

    @Test fun theRowUnderTheRecordingsOwnIdNeedsNoOtherProof() = runTest {
        assertEquals("abc", look(idOfRecording = "abc", search = { listOf(row("abc", title = "Written Another Way", sec = null)) }, open = { stream(it) }))
        assertNull(look(search = { listOf(row("abc", title = "Written Another Way", sec = null)) }, open = { stream(it) }))
    }

    @Test fun aWrongLengthListedUnderTheRecordingsOwnIdIsNotBelieved() {
        // Listed as 290 s while the file runs 368 s: the file counts, and with no measure the player decides.
        assertEquals(368, AddonResolver.copyLength(listed = 290, measured = 368, sameId = true))
        assertNull(AddonResolver.copyLength(listed = 290, measured = null, sameId = true))
        // Any other row is known by what it lists, or by its file when it lists nothing.
        assertEquals(290, AddonResolver.copyLength(listed = 290, measured = 368, sameId = false))
        assertEquals(368, AddonResolver.copyLength(listed = null, measured = 368, sameId = false))
    }

    @Test fun aWrongFileUnderTheRecordingsOwnIdLeavesTheOtherRowsToTry() = runTest {
        val rows = listOf(row("own", sec = 120), row("other"))
        assertEquals("own", look(idOfRecording = "own", search = { rows }, open = { stream(it) }))
        assertEquals("other", look(idOfRecording = "own", search = { rows }, open = { if (it.id == "own") null else stream(it) }))
    }

    @Test fun aFlacFileIsKnownByItsFirstBytes() {
        assertTrue(AddonResolver.isFlac("fLaC1234".toByteArray()))
        assertTrue(!AddonResolver.isFlac("ID3".toByteArray()))
    }
}
