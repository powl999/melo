/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback.audio.bitperfect

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BitPerfectVerificationTest {

    @Test
    fun `direct USB and AAudio exclusive are independently verified`() {
        assertTrue(driverIsIndependentlyVerified(BitPerfectDriver.USB_DIRECT))
        assertTrue(driverIsIndependentlyVerified(BitPerfectDriver.AAUDIO_EXCLUSIVE))
    }

    @Test
    fun `the Android mixer path is not independently verified`() {
        assertFalse(driverIsIndependentlyVerified(BitPerfectDriver.ANDROID_MIXER))
    }
}
