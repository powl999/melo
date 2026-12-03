/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class YouTubeAccountIdTest {
    @Test
    fun theSameChannelKeepsOneId() {
        assertEquals(accountId(YouTubeAccountInfo("Ana", "@Ana")), accountId(YouTubeAccountInfo("Ana B.", " @ana ")))
    }

    @Test
    fun brandChannelsAreSeparateAccounts() {
        assertNotEquals(accountId(YouTubeAccountInfo("Ana", "@ana")), accountId(YouTubeAccountInfo("Ana", "@anamusic")))
    }

    @Test
    fun anAccountWithoutHandleUsesItsName() {
        assertEquals("name:ana", accountId(YouTubeAccountInfo(" Ana ", "")))
    }
}
