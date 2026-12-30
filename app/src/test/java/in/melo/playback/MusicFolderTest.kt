/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.MediaStoreFolder
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.isOwnCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicFolderTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test fun aFileIsKnownByWhatItStartsWith() {
        assertEquals(SoundFile.M4A, SoundFile.of(bytes(0, 0, 0, 24) + "ftypdash".toByteArray()))
        assertEquals(SoundFile.MATROSKA, SoundFile.of(bytes(0x1A, 0x45, 0xDF, 0xA3, 1)))
        assertEquals(SoundFile.OGG, SoundFile.of("OggS....".toByteArray()))
        assertEquals(SoundFile.FLAC, SoundFile.of("fLaC....".toByteArray()))
        assertEquals(SoundFile.WAV, SoundFile.of("RIFF....WAVEfmt ".toByteArray()))
        assertEquals(SoundFile.MP3, SoundFile.of("ID3.....".toByteArray()))
        assertEquals(SoundFile.MP3, SoundFile.of(bytes(0xFF, 0xFB, 0x90, 0)))
        assertEquals(SoundFile.AAC, SoundFile.of(bytes(0xFF, 0xF1, 0x50, 0)))
        assertEquals(SoundFile.AAC, SoundFile.of(bytes(0xFF, 0xF9, 0x50, 0)))
        assertNull(SoundFile.of("<html>".toByteArray()))
        assertNull(SoundFile.of(ByteArray(0)))
    }

    @Test fun namesHoldWhatAFileNameCan() {
        assertEquals("AC DC - Live At Home", soundFileName("Live: At/Home?", "AC/DC"))
        assertEquals("Band - Song Name", soundFileName("  Song \n Name ", " Band "))
        assertEquals("Band - Title", soundFileName("Title...", "Band"))
        // A name that starts with a dot would be hidden.
        assertEquals("hidden", soundFileName(".hidden", ""))
        assertEquals("Only Artist", soundFileName("", "Only Artist"))
        assertEquals("Melo", soundFileName("???", " "))
    }

    @Test fun otherScriptsKeepTheirJoinersAndLoseTheirMarks() {
        val joined = "\u0915\u094D\u200D\u0937"
        assertEquals("A - $joined", soundFileName(joined, "A"))
        assertEquals("\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645", soundFileName("\u202B\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645\u202C", ""))
    }

    @Test fun aLongNameLeavesRoomAndCutsNoLetterInTwo() {
        for (letter in listOf("a", "\u0915", "\uD83C\uDFB5")) {
            val name = soundFileName(letter.repeat(400), "Band")
            assertTrue(name.toByteArray().size in 100..180)
            assertEquals(name, String(name.toByteArray()))
        }
    }

    @Test fun whatIsRememberedComesBack() {
        val memory = MusicFolderMemory(
            listOf(MusicFolderCopy("spotify:track:1", "A - B.m4a", 10, "content://media/external_primary/audio/media/7")),
            since = 5, writing = "content://x", tries = mapOf("a" to 2),
        )
        assertEquals(memory, MusicFolderMemory.decode(memory.encode()))
        assertEquals(MusicFolderMemory(), MusicFolderMemory.decode("not json"))
        assertEquals(MusicFolderMemory(), MusicFolderMemory.decode(MusicFolderMemory().encode()))
    }

    @Test fun onlyNewDownloadsAreSavedByThemselves() {
        fun download(id: String, at: Long, complete: Boolean = true) =
            DownloadedTrack(Music(id, id, "", MusicKind.Track), complete, if (complete) 100f else 40f, completedAtMs = at)
        val downloads = listOf(download("old", 50), download("new", 150), download("half", 0, false), download("saved", 160), download("again", 300), download("tried", 170))
        val memory = MusicFolderMemory(
            copies = listOf(MusicFolderCopy("saved", "s.m4a", 160, "x"), MusicFolderCopy("again", "a.m4a", 120, "y")),
            since = 100, tries = mapOf("tried" to MAX_TRIES),
        )
        // A song downloaded again, in another quality, is another file.
        assertEquals(listOf("new", "again"), waitingForMusicFolder(downloads, memory).map { it.track.id })
        assertTrue(waitingForMusicFolder(downloads, memory.copy(since = 0)).isEmpty())
    }

    @Test fun onlyMelosOwnFilesAreLeftOutOfTheScan() {
        val names = setOf("A - B.m4a")
        assertTrue(isOwnCopy(MediaStoreFolder("external_primary", "Music/Melo/"), "A - B.m4a", names))
        assertFalse(isOwnCopy(MediaStoreFolder("external_primary", "Music/Melo/"), "Other.m4a", names))
        assertFalse(isOwnCopy(MediaStoreFolder("external_primary", "Music/"), "A - B.m4a", names))
        assertFalse(isOwnCopy(MediaStoreFolder("1234-5678", "Music/Melo/"), "A - B.m4a", names))
        assertFalse(isOwnCopy(null, "A - B.m4a", names))
    }

    @Test fun anAddOnsFileNamesItsAddOn() {
        val key = addonFileKey("abc123", "spotify:track:1")
        assertEquals("abc123", addonOf(key, "spotify:track:1"))
        assertNull(addonOf(key, "spotify:track:2"))
        assertNull(addonOf("youtube:1", "1"))
    }

    @Test fun onlyFilesThatNameTheirSongCountAsNamed() {
        assertEquals(true, SoundFile.MP3.namesItsSong("ID3".toByteArray() + ByteArray(20)))
        assertEquals(false, SoundFile.MP3.namesItsSong(byteArrayOf(-1, -5, 0)))
        assertEquals(true, SoundFile.OGG.namesItsSong("OggS OpusTags Title=Song".toByteArray()))
        assertEquals(false, SoundFile.OGG.namesItsSong("OggS OpusTags".toByteArray()))
        listOf(SoundFile.MATROSKA, SoundFile.WAV, SoundFile.AAC, SoundFile.M4A, SoundFile.FLAC).forEach { assertEquals(false, it.namesItsSong(ByteArray(2))) }
    }
}
