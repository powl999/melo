/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import `in`.melo.data.youtube.YTM_ARTIST_PREFIX
import `in`.melo.data.youtube.YTM_PLAYLIST_PREFIX
import `in`.melo.data.youtube.YTM_TRACK_PREFIX
import `in`.melo.data.youtube.YouTubePages
import `in`.melo.data.youtube.YouTubeRelations
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HiddenArtistsTest {
    @Before fun start() { HiddenArtists.inRoom = { false } }
    @After fun reset() {
        HiddenArtists.set(emptyList())
        HiddenArtists.inRoom = { `in`.melo.together.Together.state.value.inRoom }
        YouTubePages.linkedArtistKeys.clear()
    }

    private var next = 0
    private fun track(artist: String, title: String = "Song ${++next}", id: String = "hide%07d".format(++next)) =
        Music(YTM_TRACK_PREFIX + id, title, artist, MusicKind.Track)
    private fun artist(name: String, id: String = "UC$name") = Music(YTM_ARTIST_PREFIX + id, name, "Artist", MusicKind.Artist)
    private fun linked(artist: String, vararg links: Music) = track(artist).also {
        YouTubePages.remember(it.id.removePrefix(YTM_TRACK_PREFIX), YouTubeRelations(null, links.toList()))
    }
    private fun hide(vararg artists: HiddenArtist) = HiddenArtists.set(artists.toList())

    @Test fun `nothing is hidden by default`() {
        assertTrue(HiddenArtists.allows(track("Aurora")))
    }

    @Test fun `a name is matched without case, accents or album`() {
        hide(HiddenArtist("Beyoncé"))
        assertFalse(HiddenArtists.allows(track("BEYONCE")))
        assertFalse(HiddenArtists.allows(track("Beyoncé · Renaissance")))
        assertFalse(HiddenArtists.allows(Music("spotify:track:1", "Halo", "Beyoncé", MusicKind.Track)))
        assertTrue(HiddenArtists.allows(track("Beyond")))
    }

    @Test fun `ids decide between two artists of one name`() {
        hide(HiddenArtist("Aurora", "UCone"))
        assertFalse(HiddenArtists.allows(linked("Aurora", artist("Aurora", "UCone"))))
        assertTrue(HiddenArtists.allows(linked("Aurora", artist("Aurora", "UCtwo"))))
        // Without links the name is all there is.
        assertFalse(HiddenArtists.allows(track("Aurora")))
        assertTrue(HiddenArtists.allows(artist("Aurora", "UCtwo")))
        assertFalse(HiddenArtists.allows(artist("AURORA (Norway)", "UCone")))
    }

    @Test fun `a hidden guest does not hide another artist's song`() {
        hide(HiddenArtist("Drake"))
        assertTrue(HiddenArtists.allows(track("Rihanna, Drake")))
        assertTrue(HiddenArtists.allows(track("Rihanna feat. Drake")))
        assertFalse(HiddenArtists.allows(track("Drake, Rihanna")))
        assertFalse(HiddenArtists.allows(track("Drake feat. Rihanna")))
    }

    @Test fun `A and B are two artists only when both are known`() {
        hide(HiddenArtist("Simon"))
        assertTrue(HiddenArtists.allows(track("Simon & Garfunkel")))
        hide(HiddenArtist("Zayn"))
        assertTrue(HiddenArtists.allows(track("Zayn & Sia")))
        linked("Sia", artist("Sia"))
        assertFalse(HiddenArtists.allows(track("Zayn & Sia")))
        assertTrue(HiddenArtists.allows(track("Sia & Zayn")))
        // A pair with a page of its own stays one artist.
        linked("Zayn & Sia", artist("Zayn & Sia"))
        assertTrue(HiddenArtists.allows(track("Zayn & Sia")))
    }

    @Test fun `hiding a pair hides that pair alone`() {
        hide(HiddenArtist("Simon & Garfunkel"))
        assertFalse(HiddenArtists.allows(track("Simon & Garfunkel")))
        assertTrue(HiddenArtists.allows(track("Garfunkel")))
    }

    @Test fun `the id is kept when the row has it`() {
        assertEquals(HiddenArtist("Aurora", "UCone"), HiddenArtists.leadOf(linked("Aurora, Guest", artist("Aurora", "UCone"), artist("Guest"))))
        assertEquals(HiddenArtist("Aurora"), HiddenArtists.leadOf(track("Aurora, Guest")))
        assertEquals(HiddenArtist("Aurora", "UCone"), HiddenArtists.leadOf(artist("Aurora", "MPLAUCone")))
        assertNull(HiddenArtists.leadOf(track("")))
        assertNull(HiddenArtists.leadOf(track("Host").copy(showId = "show")))
        assertNull(HiddenArtists.leadOf(Music("spotify:playlist:1", "Aurora", "Aurora", MusicKind.Playlist)))
    }

    @Test fun `albums are matched past their type`() {
        hide(HiddenArtist("Aurora"))
        assertFalse(HiddenArtists.allows(Music("ytm:album:1", "Infections", "Álbum · Aurora · 2016", MusicKind.Album)))
        assertTrue(HiddenArtists.allows(Music("ytm:album:2", "Aurora", "Album · Someone", MusicKind.Album)))
        assertTrue(HiddenArtists.allows(Music("ytm:album:3", "Infections", "", MusicKind.Album)))
    }

    @Test fun `hiding is saved, and undo suggests the artist again`() {
        val context = MemoryContext()
        val store = LibraryPrefsStore(context)
        val aurora = HiddenArtist("Aurora", "UCone")
        store.hideArtist(HiddenArtist("Drake"))
        store.hideArtist(aurora)
        store.hideArtist(HiddenArtist("aurora"))
        assertEquals(listOf(HiddenArtist("Drake"), aurora), HiddenArtists.list.value)
        assertFalse(HiddenArtists.allows(track("Aurora")))
        // The next start reads them back.
        HiddenArtists.set(emptyList())
        assertEquals(listOf(HiddenArtist("Drake"), aurora), LibraryPrefsStore(context).prefs.value.hiddenArtists)
        assertFalse(HiddenArtists.allows(track("Aurora")))
        store.showArtist(aurora)
        assertTrue(HiddenArtists.allows(track("Aurora")))
        assertFalse(HiddenArtists.allows(track("Drake")))
        assertEquals(listOf(HiddenArtist("Drake")), LibraryPrefsStore(context).prefs.value.hiddenArtists)
    }

    // One for each place that suggests -------------------------------------------------------------

    @Test fun `autoplay leaves them out`() {
        hide(HiddenArtist("Drake"))
        val kept = track("Sia")
        assertEquals(listOf(kept), AutoplayQueue.extend(emptyList(), listOf(track("Drake"), kept), 10))
    }

    @Test fun `a shared room is never filtered`() {
        hide(HiddenArtist("Drake"))
        HiddenArtists.inRoom = { true }
        val song = track("Drake")
        assertEquals(listOf(song), AutoplayQueue.extend(emptyList(), listOf(song), 10))
        assertEquals(listOf(song), HiddenArtists.station(listOf(song), track("Sia")))
    }

    @Test fun `autoplay widens to a neighbouring station instead of running dry`() = runBlocking {
        hide(HiddenArtist("Drake"))
        val seed = track("Sia")
        val theirs = track("Drake")
        val wider = track("Lorde")
        val asked = ArrayList<Music>()
        val batch = AutoplayQueue.fill(listOf(seed), listOf(seed), emptySet(), 10, { asked += it; if (it == seed) listOf(theirs) else listOf(wider, theirs) }) { emptyList() }
        assertEquals(listOf(wider), batch)
        assertEquals(listOf(seed, theirs), asked)
    }

    @Test fun `autoplay falls back on the history when every station is theirs`() = runBlocking {
        hide(HiddenArtist("Drake"))
        val seed = track("Sia")
        val heard = track("Lorde")
        val batch = AutoplayQueue.fill(listOf(seed), listOf(seed), emptySet(), 10, { listOf(track("Drake")) }) { listOf(track("Drake"), heard, seed) }
        assertEquals(listOf(heard), batch)
    }

    @Test fun `autoplay does not widen for any other reason`() = runBlocking {
        hide(HiddenArtist("Drake"))
        val seed = track("Sia")
        var asked = 0
        val batch = AutoplayQueue.fill(listOf(seed), listOf(seed), emptySet(), 10, { asked++; listOf(seed) }) { listOf(track("Lorde")) }
        assertEquals(emptyList<Music>(), batch)
        assertEquals(1, asked)
    }

    @Test fun `autoplay still takes seeds in turn up to its limit`() = runBlocking {
        val seeds = listOf(track("One"), track("Two"), track("Three"))
        val stations = seeds.associateWith { seed -> List(3) { track("${seed.subtitle} $it") } }
        val skipped = stations.getValue(seeds[0])[0]
        val batch = AutoplayQueue.fill(seeds, seeds, setOf(skipped.id), 4, { stations.getValue(it) }) { emptyList() }
        assertEquals(stations.getValue(seeds[0]).drop(1) + stations.getValue(seeds[1]).take(2), batch)
    }

    @Test fun `Home's shelves lose them, and an emptied shelf goes`() {
        hide(HiddenArtist("Drake"))
        val kept = track("Sia")
        val shelves = listOf(
            YouTubeHomeShelf("Quick picks", listOf(track("Drake"), kept)),
            YouTubeHomeShelf("Drake", listOf(track("Drake"), artist("Drake"))),
        )
        assertEquals(listOf(YouTubeHomeShelf("Quick picks", listOf(kept))), HiddenArtists.shelves(shelves))
    }

    @Test fun `Home's cards lose them, and the history stays`() {
        hide(HiddenArtist("Drake", "UCdrake"))
        val drake = HomeRecommendationPick(artist("Drake", "UCdrake"), HomeRecommendationType.FEATURED_ARTIST, artistName = "Drake", artistBrowseId = "UCdrake")
        val similar = HomeRecommendationPick(
            artist("Sia"), HomeRecommendationType.ARTIST_AND_SIMILAR, "Sia", "Drake · Lorde", listOf("sia", "drake", "lorde"), "Sia", "UCSia",
        )
        val state = HomeRecommendationState(picks = listOf(drake, similar), youtubeRecent = listOf(track("Drake")), youtubeArtists = listOf(artist("Drake", "UCdrake")))
        val shown = HiddenArtists.recommendations(state)
        assertEquals(listOf("Lorde"), shown.picks.map { it.subtitle })
        assertEquals(listOf("sia", "lorde"), shown.picks.single().artworkUrls)
        assertEquals(state.youtubeRecent, shown.youtubeRecent)
        assertEquals(emptyList<Music>(), shown.youtubeArtists)
    }

    @Test fun `the dials lose them, except a pin`() {
        hide(HiddenArtist("Drake"))
        val gone = track("Sia")
        assertFalse(HiddenArtists.onDial(track("Drake"), emptySet()))
        assertFalse(HiddenArtists.onDial(gone, setOf(gone.id)))
        assertTrue(HiddenArtists.onDial(track("Sia"), setOf(gone.id)))
        val pin = artist("Drake")
        val sia = artist("Sia")
        assertEquals(listOf(sia), ArtistDialFill.tiles(emptyList(), listOf(pin, sia), listOf(pin), listOf(pin), listOf(pin)))
        assertEquals(listOf(pin, sia), ArtistDialFill.tiles(listOf(pin), listOf(pin, sia), emptyList(), emptyList(), emptyList()))
    }

    @Test fun `mixes a service made lose them, own lists never`() {
        hide(HiddenArtist("Drake"))
        val songs = listOf(track("Drake"), track("Sia"))
        val left = songs.drop(1)
        fun list(id: String, title: String = "List", owner: String? = null) = Music(id, title, "", MusicKind.Playlist, ownerUsername = owner)
        assertEquals(left, HiddenArtists.songsOf(list(YTM_PLAYLIST_PREFIX + "RDTMAK5uy"), songs))
        assertEquals(left, HiddenArtists.songsOf(list("spotify:playlist:1", "Daily Mix 1", "spotify"), songs))
        assertEquals(songs, HiddenArtists.songsOf(list(YTM_PLAYLIST_PREFIX + "PLmine", "My mix"), songs))
        assertEquals(songs, HiddenArtists.songsOf(list(YTM_PLAYLIST_PREFIX + "RDCLAK5uy"), songs))
        assertEquals(songs, HiddenArtists.songsOf(list("spotify:playlist:2", "Daily Mix 1", "someone"), songs))
        assertEquals(songs, HiddenArtists.songsOf(list("local:playlist:3", "Mix"), songs))
        assertEquals(songs, HiddenArtists.songsOf(Music("ytm:album:1", "Album", "Drake", MusicKind.Album), songs))
        assertEquals(songs, HiddenArtists.songsOf(artist("Drake"), songs))
    }

    @Test fun `a station keeps the song it starts on`() {
        hide(HiddenArtist("Drake"))
        val seed = track("Drake")
        val other = track("Sia")
        assertEquals(listOf(seed, other), HiddenArtists.station(listOf(seed, track("Drake"), other), seed))
    }

    /** Holds the strings the store writes, and nothing else. */
    private class MemoryContext : ContextWrapper(null) {
        private val values = HashMap<String, String?>()
        private val editor: SharedPreferences.Editor = fake { method, args ->
            if (method == "putString") values[args[0] as String] = args[1] as String?
            if (method == "apply") null else self()
        }
        private val preferences: SharedPreferences = fake { method, args ->
            when (method) { "getString" -> values[args[0]] ?: args[1]; "edit" -> editor; else -> null }
        }
        private fun self() = editor
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
    }
}

private inline fun <reified T : Any> fake(crossinline call: (String, Array<out Any?>) -> Any?): T =
    T::class.java.cast(Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
        call(method.name, args.orEmpty())
    })!!
