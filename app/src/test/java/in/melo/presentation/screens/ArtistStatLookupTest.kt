/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistStatLookupTest {
    private fun lookup(ask: suspend () -> Pair<Long?, Long?>?) = ArtistStatLookup(minimumMs = 0, gapMs = 0, ask = ask)

    @Test fun `a cancelled look counts for nothing and the next one looks again`() = runBlocking {
        var asked = 0
        val stats = lookup { if (++asked == 1) CompletableDeferred<Pair<Long?, Long?>?>().await() else 5L to 6L }
        val first = launch(start = CoroutineStart.UNDISPATCHED) { stats.lookOnItsOwn() }
        first.cancelAndJoin()
        assertTrue(stats.isLooking)
        stats.lookOnItsOwn()
        assertEquals(2, asked)
        assertEquals(5L to 6L, stats.found)
        assertFalse(stats.isLooking)
    }

    @Test fun `a cancelled request that ends late does not end the new look`() = runBlocking {
        var asked = 0
        val old = CompletableDeferred<Unit>()
        val new = CompletableDeferred<Pair<Long?, Long?>?>()
        val stats = lookup { if (++asked == 1) { withContext(NonCancellable) { old.await() }; null } else new.await() }
        val first = launch(start = CoroutineStart.UNDISPATCHED) { stats.lookOnItsOwn() }
        first.cancel()
        val second = launch(start = CoroutineStart.UNDISPATCHED) { stats.lookOnItsOwn() }
        assertEquals(2, asked)
        old.complete(Unit); first.join()
        assertTrue(stats.isLooking)
        new.complete(1L to 2L); second.join()
        assertEquals(1L to 2L, stats.found)
        assertFalse(stats.isLooking)
    }

    @Test fun `cancelled between tries, all of them are made again`() = runBlocking {
        var asked = 0
        val stats = lookup { if (++asked == 2) CompletableDeferred<Pair<Long?, Long?>?>().await() else null }
        val first = launch(start = CoroutineStart.UNDISPATCHED) { stats.lookOnItsOwn() }
        while (asked < 2) kotlinx.coroutines.yield()
        first.cancelAndJoin()
        assertTrue(stats.isLooking)
        stats.lookOnItsOwn()
        assertEquals(5, asked)
    }

    @Test fun `three empty answers fail, and a tap looks again`() = runBlocking {
        var asked = 0
        val stats = lookup { if (++asked < 4) null else 1L to null }
        stats.lookOnItsOwn()
        assertEquals(3, asked)
        assertFalse(stats.isLooking)
        stats.lookOnItsOwn()
        assertEquals(3, asked)
        stats.lookAgain()
        assertEquals(1L to null, stats.found)
        assertFalse(stats.isLooking)
    }

    @Test fun `a request that never answers fails by its own timeout`() = runBlocking {
        val stats = ArtistStatLookup(timeoutMs = 5, minimumMs = 0, tries = 1, gapMs = 0) { CompletableDeferred<Pair<Long?, Long?>?>().await() }
        stats.lookOnItsOwn()
        assertFalse(stats.isLooking)
    }
}
