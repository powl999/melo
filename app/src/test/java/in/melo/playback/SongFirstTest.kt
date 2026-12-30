/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.HomeLibrary
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.decodeLibrary
import `in`.melo.data.decodePins
import `in`.melo.data.encodeLibrary
import `in`.melo.data.encodePins
import `in`.melo.data.model.toMusic
import `in`.melo.data.model.toSong
import `in`.melo.data.youtube.YouTubePages
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongFirstTest {
    private val video = Music("ytm:track:vid", "Song (Official Video)", "Artist", MusicKind.Track, durationMs = 250_000, isVideo = true)
    private val picked = video.copy(playAsVideo = true)

    @Test fun onlyAVideoPickedAsOneStaysAVideo() {
        assertTrue(SongFirst.playsAsSong(video))
        assertFalse(SongFirst.playsAsSong(picked))
        assertFalse(SongFirst.playsAsSong(video.copy(isVideo = false)))
    }

    @Test fun aVideoIsStillKnownAsOneAfterEveryWayItIsStored() {
        assertEquals(video, video.toSong().toMusic())
        assertEquals(picked, picked.toSong().toMusic())
        assertEquals(listOf(video, picked), LastQueue.decodeTracks(LastQueue.encodeTracks(listOf(video, picked))))
        // Saved rows remember a video as one; that it was picked on the Videos tab belongs to that play alone.
        assertEquals(listOf(video, video), decodePins(encodePins(listOf(video, picked))))
        assertEquals(listOf(video), decodeLibrary(encodeLibrary(HomeLibrary(emptyList(), emptyList(), emptyList(), listOf(video), savedTrackCount = 1)))!!.savedTracks)
    }

    @Test fun theSongAndTheVideoNeverShareAFile() {
        val keys = listOf(
            YouTubeUris.cacheKey("ytm:track:vid", null), YouTubeUris.cacheKey("ytm:track:song", null),
            YouTubeUris.songDownloadKey("ytm:track:vid", null), YouTubeUris.songDownloadKey("ytm:track:other", null),
            YouTubeUris.cacheKey("ytm:track:vid", 136_000L), YouTubeUris.songDownloadKey("ytm:track:vid", 136_000L),
        )
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.all(AudioCache::isAudioKey))
    }

    @Test fun offlineTheCopyOnTheDevicePlays() {
        assertTrue(SongFirst.songPlays(online = true, songKept = false, videoKept = true))
        assertFalse(SongFirst.songPlays(online = false, songKept = false, videoKept = true))
        assertTrue(SongFirst.songPlays(online = false, songKept = true, videoKept = true))
    }

    @Test fun whatIsHeardIsLookedUpUnderTheSong() {
        SongFirst.heard("ytm:track:vid", "ytm:track:song")
        assertEquals("ytm:track:song", SongFirst.heardId("ytm:track:vid"))
        SongFirst.heard("ytm:track:vid", "ytm:track:vid")
        assertEquals("ytm:track:vid", SongFirst.heardId("ytm:track:vid"))
    }

    @Test fun aSongThatCannotPlayGivesTheVideoBackOnce() {
        assertFalse(SongFirst.giveUpSong("ytm:track:plain"))
        SongFirst.heard("ytm:track:locked", "ytm:track:lockedsong")
        assertTrue(SongFirst.giveUpSong("ytm:track:locked"))
        assertTrue(SongFirst.isRefused("ytm:track:locked"))
        assertEquals("ytm:track:locked", SongFirst.heardId("ytm:track:locked"))
        assertFalse(SongFirst.giveUpSong("ytm:track:locked"))
    }

    @Test fun aHomeCardSaysWhetherItIsAVideo() {
        fun card(id: String, type: String) = JSONObject().put("musicTwoRowItemRenderer", JSONObject()
            .put("title", JSONObject().put("runs", JSONArray().put(JSONObject().put("text", "Title $id"))))
            .put("subtitle", JSONObject().put("runs", JSONArray().put(JSONObject().put("text", "Artist"))))
            .put("navigationEndpoint", JSONObject().put("watchEndpoint", JSONObject().put("videoId", id)
                .put("watchEndpointMusicSupportedConfigs", JSONObject().put("watchEndpointMusicConfig", JSONObject().put("musicVideoType", type))))))
        val shelf = JSONObject().put("musicCarouselShelfRenderer", JSONObject()
            .put("header", JSONObject().put("musicCarouselShelfBasicHeaderRenderer", JSONObject()
                .put("title", JSONObject().put("runs", JSONArray().put(JSONObject().put("text", "Shelf"))))))
            .put("contents", JSONArray().put(card("a", "MUSIC_VIDEO_TYPE_ATV")).put(card("b", "MUSIC_VIDEO_TYPE_OMV")).put(card("c", "MUSIC_VIDEO_TYPE_UGC"))))
        val response = JSONObject().put("contents", JSONObject().put("singleColumnBrowseResultsRenderer", JSONObject().put("tabs", JSONArray().put(JSONObject()
            .put("tabRenderer", JSONObject().put("content", JSONObject().put("sectionListRenderer", JSONObject().put("contents", JSONArray().put(shelf)))))))))
        assertEquals(listOf(false, true, true), YouTubePages.homePage(response).shelves.flatMap { it.items }.map(Music::isVideo))
        assertNotEquals(0, YouTubePages.homePage(response).shelves.size)
    }
}
