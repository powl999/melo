/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** Radio and Mix rows carry "Artist • Album • Year": only the artist belongs in the subtitle. */
class YouTubeBylineTest {

    @Test
    fun queueBylineKeepsTheArtistGroupOnly() {
        val credit = YouTubePages.queueByline(runs("TLC", " • ", "Fanmail", " • ", "1999"))
        assertEquals("TLC", credit.artist)
        assertEquals("Fanmail", credit.album)
        assertEquals("1999", credit.year)
    }

    @Test
    fun queueBylineKeepsJointArtistsInOneCredit() {
        val credit = YouTubePages.queueByline(runs("A", " & ", "B", " • ", "Album", " • ", "2001"))
        assertEquals("A & B", credit.artist)
        assertEquals("Album", credit.album)
        assertEquals("2001", credit.year)
    }

    @Test
    fun queueBylineDropsTypeLabelsAndPlayCounts() {
        val credit = YouTubePages.queueByline(runs("Song", " • ", "TLC", " • ", "1.2M plays", " • ", "1999"))
        assertEquals("TLC", credit.artist)
        assertEquals("", credit.album)
        assertEquals("1999", credit.year)
    }

    @Test
    fun queueBylineNeverTakesALikeCountForTheAlbum() {
        val credit = YouTubePages.queueByline(runs("Rick Astley", " • ", "1.5B views", " • ", "229K likes"))
        assertEquals("Rick Astley", credit.artist)
        assertEquals("", credit.album)
        assertEquals("", YouTubePages.queueByline(runs("TLC", " • ", "1 like")).album)
    }

    @Test
    fun queueBylineWithoutAlbumStillReadsTheArtist() {
        val credit = YouTubePages.queueByline(runs("TLC"))
        assertEquals("TLC", credit.artist)
        assertEquals("", credit.album)
        assertEquals("", credit.year)
    }

    @Test
    fun queueRowsPutAlbumAndYearInTheirOwnFields() {
        val renderer = JSONObject().apply {
            put("videoId", "abc123")
            put("title", JSONObject().put("runs", runs("No Scrubs")))
            put("longBylineText", JSONObject().put("runs", runs("TLC", " • ", "Fanmail", " • ", "1999")))
            put("lengthText", JSONObject().put("simpleText", "3:34"))
        }
        val response = JSONObject().put("contents", JSONObject().put("playlistPanelVideoRenderer", renderer))
        val row = YouTubePages.watchQueueRows(response).single()
        assertEquals("TLC", row.subtitle)
        assertEquals("Fanmail", row.album)
        assertEquals("1999", row.note)
        assertEquals(214_000, row.durationMs)
    }

    @Test
    fun aQueueRowWithASongAndItsVideoIsTheSong() {
        fun half(id: String, length: String, type: String) = JSONObject().put("playlistPanelVideoRenderer", JSONObject()
            .put("videoId", id)
            .put("title", JSONObject().put("runs", runs("Track")))
            .put("longBylineText", JSONObject().put("runs", runs("Singer")))
            .put("lengthText", JSONObject().put("simpleText", length))
            .put("navigationEndpoint", JSONObject().put("watchEndpoint", JSONObject().put("watchEndpointMusicSupportedConfigs",
                JSONObject().put("watchEndpointMusicConfig", JSONObject().put("musicVideoType", type))))))
        fun pair(first: JSONObject, second: JSONObject) = JSONObject().put("playlistPanelVideoWrapperRenderer", JSONObject()
            .put("primaryRenderer", first)
            .put("counterpart", JSONArray().put(JSONObject().put("counterpartRenderer", second))))
        val song = half("song", "3:44", "MUSIC_VIDEO_TYPE_ATV")
        val video = half("video", "3:55", "MUSIC_VIDEO_TYPE_OMV")
        for (row in listOf(pair(video, song), pair(song, video))) {
            val only = YouTubePages.watchQueueRows(JSONObject().put("contents", JSONArray().put(row))).single()
            assertEquals("song", only.youTubeVideoId)
            assertEquals(224_000, only.durationMs)
        }
        // A track that exists only as a video still plays.
        val alone = YouTubePages.watchQueueRows(JSONObject().put("contents", JSONArray().put(video))).single()
        assertEquals("video", alone.youTubeVideoId)
        assertEquals(true, alone.isVideo)
        // A radio that begins on the song needs no other seed.
        assertEquals(null, YouTubePages.songBehindRadio(JSONObject().put("contents", JSONArray().put(song)), "song"))
    }

    @Test
    fun listRowsNeverTakeALikeCountForTheArtist() {
        val title = JSONObject().put("text", "Take Me to Your Heart")
            .put("navigationEndpoint", JSONObject().put("watchEndpoint", JSONObject().put("videoId", "abc123")))
        fun column(runs: JSONArray) = JSONObject().put("musicResponsiveListItemFlexColumnRenderer",
            JSONObject().put("text", JSONObject().put("runs", runs)))
        val renderer = JSONObject().put("flexColumns", JSONArray()
            .put(column(JSONArray().put(title)))
            .put(column(runs("Video", " • ", "229K likes", " • ", "3:33"))))
        val row = parseTrackRow(renderer)!!
        assertEquals("", row.subtitle)
        assertEquals("", row.album)
        assertEquals(213_000, row.durationMs)
    }

    private fun runs(vararg texts: String): JSONArray = JSONArray().apply {
        texts.forEach { put(JSONObject().put("text", it)) }
    }
}
