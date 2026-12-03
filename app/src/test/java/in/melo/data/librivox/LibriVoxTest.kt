/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.librivox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibriVoxTest {
    private val metadata = """
        {"metadata": {"identifier": "pride_and_prejudice_librivox", "title": "Pride and Prejudice (version 1)",
          "creator": "Jane Austen", "runtime": "13:06:44", "language": "eng",
          "description": "<em>Pride</em> &amp; Prejudice.<br />(Summary from Wikipedia)"},
         "files": [
          {"name": "prideandprejudice_04-05_austen.mp3", "format": "VBR MP3", "title": "Chapters 4-5", "track": "2/37", "length": "865.41"},
          {"name": "prideandprejudice_01-03_austen_64kb.mp3", "format": "64Kbps MP3", "title": "Chapters 1-3", "length": "18:52"},
          {"name": "prideandprejudice_01-03_austen.mp3", "format": "VBR MP3", "title": "Chapters 1-3", "track": "1/37", "length": "1133.07"},
          {"name": "prideandprejudice_04-05_austen_64kb.mp3", "format": "64Kbps MP3", "title": "Chapters 4-5", "length": "14:25"},
          {"name": "pride_and_prejudice_librivox.png", "format": "PNG"}
         ]}
    """.trimIndent()

    @Test
    fun aBookPlaysItsOriginalEncodeInTrackOrder() {
        val book = LibriVox.parseBook("pride_and_prejudice_librivox", metadata)!!
        assertEquals(listOf("prideandprejudice_01-03_austen.mp3", "prideandprejudice_04-05_austen.mp3"), book.chapters.map { it.fileName })
        assertEquals(listOf("Chapters 1-3", "Chapters 4-5"), book.chapters.map { it.title })
        assertEquals(listOf(1133, 865), book.chapters.map { it.durationSec })
        assertEquals("Jane Austen", book.author)
        assertEquals("Pride & Prejudice.\n(Summary from Wikipedia)", book.description)
    }

    @Test
    fun withoutTheOriginalTheSmallerCopyIsUsed() {
        val only64 = metadata.replace("\"VBR MP3\"", "\"Item Tile\"")
        val book = LibriVox.parseBook("pride_and_prejudice_librivox", only64)!!
        assertTrue(book.chapters.all { it.fileName.endsWith("_64kb.mp3") })
        assertEquals(listOf(1132, 865), book.chapters.map { it.durationSec })
    }

    @Test
    fun anItemWithoutAudioIsNoBook() {
        assertNull(LibriVox.parseBook("x", """{"metadata": {"title": "x"}, "files": [{"name": "a.pdf"}]}"""))
        assertNull(LibriVox.parseBook("x", "{}"))
    }

    @Test
    fun chaptersAreQueuedAsLibriVoxRowsThatOpenWithoutAskingTheNetwork() {
        val book = LibriVox.parseBook("pride_and_prejudice_librivox", metadata)!!
        val first = book.tracks().first()
        assertEquals("addon:librivox:pride_and_prejudice_librivox/prideandprejudice_01-03_austen.mp3", first.id)
        assertEquals("Pride and Prejudice (version 1)", first.album)
        assertEquals("pride_and_prejudice_librivox" to "prideandprejudice_01-03_austen.mp3", LibriVox.chapterOf(first.id))
        val stream = LibriVox.stream("pride_and_prejudice_librivox/prideandprejudice_01-03_austen.mp3")!!
        assertEquals("https://archive.org/download/pride_and_prejudice_librivox/prideandprejudice_01-03_austen.mp3", stream.url)
    }

    @Test
    fun namesThatLeaveTheItemAreRefused() {
        assertNull(LibriVox.stream("book/../other/x.mp3"))
        assertNull(LibriVox.stream("../x.mp3"))
        assertNull(LibriVox.stream("book/notes.txt"))
        assertNull(LibriVox.stream("bad id/x.mp3"))
        assertNull(LibriVox.chapterOf("addon:jiosaavn:abc"))
        assertEquals("https://archive.org/download/book/disc%201/a%20b.mp3", LibriVox.streamUrl("book", "disc 1/a b.mp3"))
    }

    @Test
    fun lengthsComeInSecondsOrAsAClock() {
        assertEquals(1133, LibriVox.parseLength("1133.07"))
        assertEquals(1132, LibriVox.parseLength("18:52"))
        assertEquals(3723, LibriVox.parseLength("1:02:03"))
        assertNull(LibriVox.parseLength(""))
        assertNull(LibriVox.parseLength("soon"))
    }

    @Test
    fun searchAsksForTitleOrAuthorWithPlainWords() {
        assertEquals("collection:librivoxaudio AND mediatype:audio", LibriVox.searchQuery("  "))
        assertEquals(
            "collection:librivoxaudio AND mediatype:audio AND (title:(sherlock AND holmes) OR creator:(sherlock AND holmes))",
            LibriVox.searchQuery("Sherlock: Holmes*)"),
        )
    }

    @Test
    fun searchRowsKeepTheirOrderAndSayWhetherMoreRemain() {
        val body = """{"response": {"numFound": 146, "docs": [
            {"identifier": "adventures_holmes", "title": "The Adventures of Sherlock Holmes", "creator": "Sir Arthur Conan Doyle", "runtime": "10:17:59"},
            {"identifier": "two_authors", "title": ["Short Stories"], "creator": ["A", "B"]},
            {"identifier": "../bad", "title": "Bad"}]}}"""
        val page = LibriVox.parseSearch(body, page = 1)
        assertEquals(listOf("adventures_holmes", "two_authors"), page.books.map { it.id })
        assertEquals("A, B", page.books[1].author)
        assertTrue(page.hasMore)
        assertFalse(LibriVox.parseSearch(body, page = 5).hasMore)
    }

    @Test
    fun bookmarksSurviveBeingWrittenDown() {
        val mark = AudiobookBookmark(AudiobookSummary("b", "Title", "Author", "1:00:00"), "c.mp3", 61_000, 5)
        assertEquals(listOf(mark), AudiobookProgress.decode(AudiobookProgress.encode(listOf(mark))))
    }
}
