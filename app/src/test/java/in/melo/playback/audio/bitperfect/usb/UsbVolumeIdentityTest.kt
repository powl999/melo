/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback.audio.bitperfect.usb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsbVolumeIdentityTest {
    @Test
    fun serialIdentityIsStableAndNamespaced() {
        assertEquals("serial:DAC-123", UsbVolumeIdentity.stableKey("DAC-123"))
        assertEquals("serial:DAC-123", UsbVolumeIdentity.stableKey(" DAC-123 "))
    }

    @Test
    fun missingSerialNeverFallsBackToModelIdentity() {
        assertNull(UsbVolumeIdentity.stableKey(null))
        assertNull(UsbVolumeIdentity.stableKey("  "))
    }
}
