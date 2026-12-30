/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstUseTest {
    @Test fun aCallerThatComesFirstDoesTheWorkItself() {
        val runs = AtomicInteger()
        val use = FirstUse { runs.incrementAndGet() }
        assertEquals(0, runs.get())
        use.ready()
        use.ready()
        assertEquals(1, runs.get())
    }

    @Test fun aCallerThatComesMeanwhileWaitsForAllOfIt() {
        val started = CountDownLatch(1)
        val goOn = CountDownLatch(1)
        val runs = AtomicInteger()
        var kept = ""
        val use = FirstUse {
            runs.incrementAndGet()
            kept = "half"
            started.countDown()
            goOn.await(5, TimeUnit.SECONDS)
            kept = "whole"
        }
        val threads = Executors.newFixedThreadPool(9)
        try {
            threads.submit { use.ready() }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val seen = List(8) { threads.submit<String> { use.ready(); kept } }
            Thread.sleep(50)
            assertFalse(seen.any { it.isDone })
            goOn.countDown()
            seen.forEach { assertEquals("whole", it.get(5, TimeUnit.SECONDS)) }
            assertEquals(1, runs.get())
        } finally { threads.shutdownNow() }
    }

    /** Before the app has started nothing is known, and asking does not settle that for good. */
    @Test fun theAccountCanBeAskedBeforeTheAppHasStarted() {
        val account = `in`.melo.data.youtube.YouTubeAccount
        assertFalse(account.signedIn)
        assertEquals(null, account.info.value)
        assertTrue(account.accounts.value.isEmpty())
        assertEquals(null, account.activeId.value)
    }
}
