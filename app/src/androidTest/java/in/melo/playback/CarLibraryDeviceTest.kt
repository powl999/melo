/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.ComponentName
import android.os.Bundle
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import `in`.melo.data.librivox.AudiobookProgress
import `in`.melo.data.librivox.LibriVox
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.CarTab
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.preferences.withCarTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * Melo browsed and played as a car does it, through the playback service: the tabs, the queue, a
 * podcast, an audiobook and a voice request, each with decoded signal. Run with `-e car true` in an
 * installation of its own (`-PmeloTestApplicationId`); network required.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class CarLibraryDeviceTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var browser: MediaBrowser

    private suspend fun <T> main(block: () -> T): T = withContext(Dispatchers.Main) { block() }
    private suspend fun <T> await(future: ListenableFuture<T>): T = withContext(Dispatchers.IO) { future.get(40, TimeUnit.SECONDS) }
    private suspend fun children(id: String): List<MediaItem> = await(main { browser.getChildren(id, 0, Int.MAX_VALUE, null) }).value.orEmpty()
    private fun List<MediaItem>.titles() = map { it.mediaMetadata.title?.toString() }

    private var asked: String? = null

    /** Fresh sound of what was asked for: the session has put its own items in place of the row, and plays them. */
    private suspend fun signal(label: String) {
        withTimeout(60_000) {
            while (main { browser.currentMediaItem.let { it == null || it.mediaId == asked } || !browser.isPlaying }) {
                val error = main { browser.playerError }
                check(error == null) { "$label: ${error?.errorCodeName} ${error?.message}" }
                delay(100)
            }
        }
        val before = PlaybackDiagnostics.nonSilentBuffers.get()
        withTimeout(60_000) {
            while (PlaybackDiagnostics.nonSilentBuffers.get() < before + 20) {
                val error = main { browser.playerError }
                check(error == null) { "$label: ${error?.errorCodeName} ${error?.message}" }
                delay(100)
            }
        }
        Log.i(TAG, "$label PCM OK")
    }

    private suspend fun play(item: MediaItem) = main {
        asked = item.mediaId
        browser.setMediaItem(item); browser.prepare(); browser.play()
    }

    @Test fun browsesAndPlaysAsACar(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("car") == "true")
        val settings = SettingsStore.get(app)
        settings.update { AppSettings() }
        browser = await(main { MediaBrowser.Builder(app, SessionToken(app, ComponentName(app, MeloPlaybackService::class.java))).buildAsync() })
        try {
            assertEquals(listOf(AutoLibrary.HOME, AutoLibrary.LIKED, AutoLibrary.PLAYLISTS, AutoLibrary.LIBRARY), children(AutoLibrary.ROOT).map { it.mediaId })
            val library = children(AutoLibrary.LIBRARY)
            Log.i(TAG, "library=${library.titles()}")
            assertTrue(library.map { it.mediaId }.containsAll(listOf(AutoLibrary.QUEUE, AutoLibrary.PODCASTS, AutoLibrary.AUDIOBOOKS)))

            settings.update { it.withCarTab(CarTab.Home, false).withCarTab(CarTab.Podcasts, true) }
            assertEquals(listOf(AutoLibrary.LIKED, AutoLibrary.PLAYLISTS, AutoLibrary.LIBRARY, AutoLibrary.PODCASTS), children(AutoLibrary.ROOT).map { it.mediaId })
            assertFalse(AutoLibrary.PODCASTS in children(AutoLibrary.LIBRARY).map { it.mediaId })

            // A podcast: a show opened from the tab, its second episode played in order.
            val podcasts = children(AutoLibrary.PODCASTS)
            Log.i(TAG, "podcasts=${podcasts.size} ${podcasts.take(5).titles()}")
            val show = podcasts.first { it.mediaMetadata.isBrowsable == true }
            val episodes = children(show.mediaId)
            Log.i(TAG, "show=${show.mediaMetadata.title} episodes=${episodes.size}")
            assertTrue(episodes.size > 1)
            CarQueue.ensureShuffleOn(app)
            play(episodes[1])
            signal("podcast")
            assertFalse(CarQueue.shuffleOn(app))
            assertEquals(episodes[1].mediaMetadata.title.toString(), main { browser.currentMediaItem?.mediaMetadata?.title.toString() })

            // The queue starts at the playing row, and a later row plays on from there.
            val queue = children(AutoLibrary.QUEUE)
            Log.i(TAG, "queue=${queue.size}")
            assertEquals(episodes[1].mediaMetadata.title.toString(), queue.first().mediaMetadata.title.toString())
            if (queue.size > 1) {
                val count = main { browser.mediaItemCount }
                play(queue[1])
                signal("queue row")
                assertEquals(queue[1].mediaMetadata.title.toString(), main { browser.currentMediaItem?.mediaMetadata?.title.toString() })
                assertEquals(count, main { browser.mediaItemCount })
            }
            val from = main { browser.currentPosition }
            await(main { browser.sendCustomCommand(SessionCommand(AutoLibrary.COMMAND_AHEAD, Bundle.EMPTY), Bundle.EMPTY) })
            signal("ahead 30 seconds")
            val moved = main { browser.currentPosition } - from
            Log.i(TAG, "ahead moved=$moved")
            assertTrue("moved $moved", moved in 29_000..45_000)

            // An audiobook: its second chapter, the place kept while it plays, and going on from it.
            val books = children(AutoLibrary.AUDIOBOOKS)
            Log.i(TAG, "books=${books.size} ${books.take(3).titles()}")
            val book = books.first()
            app.contentResolver.openInputStream(checkNotNull(book.mediaMetadata.artworkUri))!!.use { assertTrue("cover", it.read() >= 0) }
            val chapters = children(book.mediaId)
            Log.i(TAG, "book=${book.mediaMetadata.title} chapters=${chapters.size}")
            play(chapters[1])
            signal("audiobook")
            delay(12_000)
            val playing = checkNotNull(main { browser.currentMediaItem?.mediaId })
            val (bookId, file) = checkNotNull(LibriVox.chapterOf(playing))
            val mark = checkNotNull(AudiobookProgress.of(app, bookId))
            Log.i(TAG, "bookmark=${mark.fileName} at ${mark.positionMs}")
            assertEquals(file, mark.fileName)
            assertTrue("bookmark ${mark.positionMs}", mark.positionMs > 3_000)
            main { browser.pause() }
            delay(500)
            val resume = children(book.mediaId).first()
            Log.i(TAG, "resume=${resume.mediaMetadata.title}")
            assertEquals(chapters.size + 1, children(book.mediaId).size)
            play(resume)
            signal("audiobook resumed")
            assertEquals(playing, main { browser.currentMediaItem?.mediaId })
            assertTrue(main { browser.currentPosition } > 3_000)

            // "Play the album Discovery by Daft Punk" plays the album, not a mix of results.
            play(MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("Discovery by Daft Punk")
                .setExtras(Bundle().apply {
                    putString("android.intent.extra.focus", "vnd.android.cursor.item/album")
                    putString("android.intent.extra.album", "Discovery"); putString("android.intent.extra.artist", "Daft Punk")
                }).build()).build())
            signal("voice album")
            val asked = main { (0 until browser.mediaItemCount).map { browser.getMediaItemAt(it).mediaMetadata.title.toString() } }
            Log.i(TAG, "voice album=$asked")
            assertTrue(asked.first().contains("One More Time", ignoreCase = true) && asked.any { it.contains("Aerodynamic", ignoreCase = true) })
        } finally {
            main { browser.stop(); browser.clearMediaItems(); browser.release() }
            settings.update { AppSettings() }
        }
    }

    private companion object { const val TAG = "MeloCarTest" }
}
