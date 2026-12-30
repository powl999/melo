/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import org.junit.Assert.*
import org.junit.Test

class DownloadActivityTest {
    private val one = Music("spotify:track:one", "One", "Artist", MusicKind.Track)
    private val two = one.copy(id = "spotify:track:two", title = "Two")
    private val list = Music("spotify:playlist:list", "List", "Someone", MusicKind.Playlist)
    private val done = DownloadedTrack(one, true, 100f, 1000, 1000)
    private val broken = DownloadedTrack(two, false, 10f, failed = true)
    private fun request(item: Music, tracks: List<Music>, downloads: Map<String, DownloadedTrack>) =
        collectionProgress(DownloadCollection(item, tracks), downloads)

    @Test fun nothingGoingOnIsEmpty() {
        val downloads = mapOf(one.id to done)
        assertTrue(downloadActivity(listOf(request(list, listOf(one), downloads)), downloads, emptyList()).isEmpty)
    }

    @Test fun aFailedSongStopsCountingAsRunning() {
        val downloads = mapOf(one.id to done, two.id to broken)
        val request = request(list, listOf(one, two), downloads)
        assertEquals(1, request.failedCount(downloads))
        assertFalse(request.isRunning(downloads))
        val activity = downloadActivity(listOf(request), downloads, emptyList())
        assertTrue(activity.running.isEmpty())
        assertEquals(listOf(list), activity.toRetry)
    }

    @Test fun aSongTwoRequestsShareFailsOnce() {
        val downloads = mapOf(two.id to broken)
        val activity = downloadActivity(listOf(request(list, listOf(two), downloads), request(two, listOf(two), downloads)), downloads, emptyList())
        assertEquals(1, activity.failed.size)
    }

    @Test fun progressIsCountedByTheSong() {
        val downloads = mapOf(one.id to done, two.id to DownloadedTrack(two, false, 50f))
        val activity = downloadActivity(listOf(request(list, listOf(one, one, one, two), downloads), request(two, listOf(two), downloads)), downloads, emptyList())
        assertEquals(2, activity.running.size)
        assertEquals((87 * 4 + 50) / 5, activity.percent)
    }

    @Test fun whatIsStillBeingLookedUpIsRunningOnce() {
        val downloads = mapOf(two.id to DownloadedTrack(two, false, 50f))
        val activity = downloadActivity(listOf(request(two, listOf(two), downloads)), downloads, listOf(two, list))
        assertEquals(listOf(two, list), activity.running.map { it.item })
        assertEquals(0, activity.running.last().total)
    }

    @Test fun givingUpOneSongKeepsTheOthersAndDropsEmptyRequests() {
        val records = mapOf(list.id to DownloadCollection(list, listOf(one, two)), two.id to DownloadCollection(two, listOf(two)))
        assertEquals(mapOf(list.id to DownloadCollection(list, listOf(one))), withoutTrack(records, two.id))
    }
}
