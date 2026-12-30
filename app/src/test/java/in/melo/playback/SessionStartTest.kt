/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 */
package `in`.melo.playback

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a play press owes the system, and how large a cover it is given. */
class SessionStartTest {
    @Test fun onlyAPlayPressPutsTheNoticeUp() {
        listOf(KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK).forEach {
            assertTrue(StartNotice.startsPlayback(KeyEvent.ACTION_DOWN, it))
            assertFalse(StartNotice.startsPlayback(KeyEvent.ACTION_UP, it))
        }
        listOf(KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_STOP).forEach {
            assertFalse(StartNotice.startsPlayback(KeyEvent.ACTION_DOWN, it))
        }
    }

    @Test fun aCoverNeverGoesAboveThePhonesOwnLimit() {
        assertEquals(640, coverLimit(session = 880, system = 640))
        assertEquals(880, coverLimit(session = 880, system = 960))
        assertEquals(880, coverLimit(session = 880, system = 0))
    }
}
