/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.addons.AddonStream
import `in`.melo.data.addons.ResolvedStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is tried after a copy was refused, with doubles for the add-ons and the silent player. */
class CopyTrialsTest {
    private fun copy(addon: String, row: String, link: String = row) =
        ResolvedStream(addon, addon, row, AddonStream(url = "https://h.example/$link"), 200)

    private val opened = mutableListOf<String>()
    private val renewed = mutableListOf<String>()
    private val rejected = mutableListOf<String>()

    /** [shelf] is what the lookup would answer, best first; [answers] the status each link gives, null for one that plays. */
    private suspend fun run(
        shelf: List<ResolvedStream>, answers: Map<String, Int?>, links: Map<String, String> = emptyMap(), wanted: () -> Boolean = { true },
    ): String? = CopyTrials.run<String>(
        first = null,
        find = { shelf.firstOrNull { it.trackId !in rejected } },
        prove = { copy ->
            val link = copy.stream.url.substringAfterLast('/')
            opened += link
            answers[link]?.let { CopyTrial.Refused(CopyRefusal("HTTP $it", it)) } ?: CopyTrial.Proved(link)
        },
        renew = { copy -> renewed += copy.trackId; copy(copy.addonId, copy.trackId, links[copy.trackId] ?: copy.trackId) },
        reject = { copy, _ -> rejected += copy.trackId },
        stillWanted = wanted,
    )?.second

    private val shelf = listOf(copy("muzo", "m1"), copy("muzo", "m2"), copy("other", "o1"), copy("jiosaavn", "j1"))

    @Test fun anExpiredLinkIsAskedForOnceMore() = runTest {
        assertEquals("m1new", run(shelf, mapOf("m1" to 403), links = mapOf("m1" to "m1new")))
        assertEquals(emptyList<String>(), rejected)
    }

    @Test fun theNextRowThenTheNextAddonThenTheLossyOne() = runTest {
        assertEquals("j1", run(shelf, mapOf("m1" to 416, "m2" to 416, "o1" to 416)))
        assertEquals(listOf("m1", "m2", "o1", "j1"), opened)
        assertEquals(listOf("m1", "m2", "o1"), rejected)
        assertEquals(emptyList<String>(), renewed)
    }

    @Test fun aFreshLinkThatFailsTooEndsThatRow() = runTest {
        assertEquals("m2", run(shelf, mapOf("m1" to 403, "m1new" to 403), links = mapOf("m1" to "m1new")))
        assertEquals(listOf("m1", "m1new", "m2"), opened)
        assertEquals(listOf("m1"), renewed)
    }

    @Test fun theSameLinkAgainIsNotOpenedAgain() = runTest {
        assertEquals("m2", run(shelf, mapOf("m1" to 403)))
        assertEquals(listOf("m1", "m2"), opened)
    }

    @Test fun aServerAskingForABreakIsNotAskedForAnotherLink() = runTest {
        assertEquals("m2", run(shelf, mapOf("m1" to 429)))
        assertEquals(emptyList<String>(), renewed)
        assertFalse(CopyTrials.mayHaveExpired(429))
        assertFalse(CopyTrials.mayHaveExpired(null))
        assertTrue(CopyTrials.mayHaveExpired(410) && CopyTrials.mayHaveExpired(503))
    }

    @Test fun theTriesAreCounted() = runTest {
        val dead = (1..9).map { copy("muzo", "d$it") }
        assertNull(run(dead, dead.associate { it.trackId to 416 }))
        assertEquals(CopyTrials.MOST, opened.size)
        assertEquals(CopyTrials.MOST, rejected.size)
    }

    @Test fun aSongThatIsOverIsNotHeldAgainstTheCopy() = runTest {
        assertNull(run(shelf, mapOf("m1" to 403), wanted = { false }))
        assertEquals(listOf("m1"), opened)
        assertEquals(emptyList<String>(), rejected)
    }
}
