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
import `in`.melo.data.youtube.YTM_ARTIST_PREFIX
import `in`.melo.data.youtube.YTM_PLAYLIST_PREFIX
import `in`.melo.data.youtube.YouTubePages
import `in`.melo.data.youtube.youTubeVideoId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An artist Melo leaves out of what it suggests. Without an [id] (a YouTube channel, "UC…") the name decides. */
data class HiddenArtist(val name: String, val id: String? = null) {
    val key: String = ArtistCredits.key(name)

    /** Two artists can share a name, so the ids decide when both are known. */
    fun isSame(other: HiddenArtist): Boolean =
        if (id != null && other.id != null) id == other.id else key == other.key
}

/**
 * The artists hidden from suggestions: autoplay, Home, the dials, mixes, stations and the car's Home.
 * What the listener chose themselves is never filtered: playlists, albums, artist pages, pins,
 * search and the history. Nor is anything played in a shared room, which others hear too.
 *
 * A song belongs to its lead artist. One that only features a hidden artist is someone else's song and stays.
 */
object HiddenArtists {
    private val mutable = MutableStateFlow<List<HiddenArtist>>(emptyList())
    val list: StateFlow<List<HiddenArtist>> = mutable.asStateFlow()

    @Volatile private var loaded = false

    /** Whether a shared room is open. */
    internal var inRoom: () -> Boolean = { `in`.melo.together.Together.state.value.inRoom }

    /** Called by [LibraryPrefsStore], which keeps the list. */
    internal fun set(artists: List<HiddenArtist>) {
        loaded = true
        mutable.value = artists
    }

    /** Reads the list where the app's own screens have not, as when only the car is connected. */
    fun load(context: Context) {
        if (!loaded) LibraryPrefsStore(context)
    }

    /** Whether Melo may suggest [music]. */
    fun allows(music: Music): Boolean = hiding(music) == null

    /** Whether Melo may put [music] in the queue by itself; in a shared room it always may. */
    fun allowsNext(music: Music): Boolean = mutable.value.isEmpty() || inRoom() || allows(music)

    /** The entry of [hidden] that hides [music], or null. */
    fun hiding(music: Music, hidden: List<HiddenArtist> = mutable.value): HiddenArtist? {
        if (hidden.isEmpty()) return null
        val leads = leads(music, hidden)
        return hidden.firstOrNull { entry -> leads.any(entry::isSame) }
    }

    /** The artist "Hide this artist" hides for [music]; null for a playlist, a podcast or a song without a credit. */
    fun leadOf(music: Music): HiddenArtist? = leads(music, mutable.value).firstOrNull()

    /** Who [music] is by: its lead artist, and the credit's first name whole when that reads differently ("A & B"). */
    private fun leads(music: Music, hidden: List<HiddenArtist>): List<HiddenArtist> {
        if (music.showId != null) return emptyList()
        if (music.kind == MusicKind.Artist) return listOfNotNull(artist(music))
        if (music.kind != MusicKind.Track && music.kind != MusicKind.Album) return emptyList()
        val credits = when (music.kind) {
            MusicKind.Track -> listOf(trackTags(music.subtitle, "").artist)
            // An album's line can open with its type in the listener's language ("Álbum · Artist · 2024").
            else -> music.subtitle.split("·").map(String::trim)
        }.filter(String::isNotEmpty)
        val linked = YouTubePages.artistsBehind(music).firstNotNullOfOrNull(::artist)
        // Only some of a credit's names may be linked: the first link leads when the credit opens with it.
        val linkedLead = linked?.takeIf { lead -> credits.isEmpty() || credits.any { ArtistCredits.key(it).startsWith(lead.key) } }
        val named = credits.flatMap { credit -> names(credit, hidden) }
            .filterNot { linkedLead != null && it.key == linkedLead.key }
        return listOfNotNull(linkedLead) + named
    }

    private fun names(credit: String, hidden: List<HiddenArtist>): List<HiddenArtist> {
        val whole = ArtistCredits.primary(credit).takeIf(String::isNotBlank) ?: return emptyList()
        val sides = ArtistCredits.candidates(whole)
        val known = YouTubePages.linkedArtistKeys
        // "A & B" is two artists only when both are known on their own and the pair is not.
        if (sides.size < 2 || ArtistCredits.key(whole) in known) return listOf(HiddenArtist(whole))
        val alone = sides.map(ArtistCredits::key).filterTo(HashSet()) { side -> side in known || hidden.any { it.key == side } }
        return listOf(HiddenArtist(ArtistCredits.primary(whole, alone)), HiddenArtist(whole)).distinct()
    }

    private fun artist(item: Music): HiddenArtist? {
        val name = item.title.trim().removeSuffix(" - Topic").takeIf(String::isNotBlank) ?: return null
        return HiddenArtist(name, item.id.takeIf { it.startsWith(YTM_ARTIST_PREFIX) }
            ?.removePrefix(YTM_ARTIST_PREFIX)?.removePrefix("MPLA")?.takeIf { it.startsWith("UC") })
    }

    // What each place shows -----------------------------------------------------------------------

    /** Home's shelves without the hidden artists; a shelf left empty goes. */
    fun shelves(shelves: List<YouTubeHomeShelf>): List<YouTubeHomeShelf> =
        if (mutable.value.isEmpty()) shelves
        else shelves.mapNotNull { shelf -> shelf.copy(items = shelf.items.filter(::allows)).takeIf { it.items.isNotEmpty() } }

    /** Home's picks and artists. [HomeRecommendationState.youtubeRecent] is history, so it stays whole. */
    fun recommendations(state: HomeRecommendationState): HomeRecommendationState =
        if (mutable.value.isEmpty()) state
        else state.copy(picks = state.picks.mapNotNull(::pick), youtubeArtists = state.youtubeArtists.filter(::allows))

    /** A card made around a hidden artist goes; one that only names them as similar loses the name and picture. */
    private fun pick(pick: HomeRecommendationPick): HomeRecommendationPick? {
        val artist = pick.artistName?.let { Music(YTM_ARTIST_PREFIX + pick.artistBrowseId.orEmpty(), it, "", MusicKind.Artist) }
        if (artist?.let(::allows) == false || !allows(pick.item)) return null
        if (pick.type != HomeRecommendationType.ARTIST_AND_SIMILAR || pick.subtitle.isBlank()) return pick
        val similar = pick.subtitle.split(" · ")
        val kept = similar.indices.filter { allows(Music("", similar[it], "", MusicKind.Artist)) }
        if (kept.size == similar.size) return pick
        return pick.copy(
            subtitle = kept.joinToString(" · ") { similar[it] },
            // The artist's own picture comes first, then one for each name.
            artworkUrls = if (pick.artworkUrls.size == similar.size + 1) pick.artworkUrls.take(1) + kept.map { pick.artworkUrls[it + 1] }
                else pick.artworkUrls.take(1),
        )
    }

    /** Whether [item] may fill a dial: not taken off it ([removed]) and not by a hidden artist. Pins don't ask. */
    fun onDial(item: Music, removed: Set<String>): Boolean = item.id !in removed && allows(item)

    /** The songs of a station that starts on [seed], which itself always plays. */
    fun station(tracks: List<Music>, seed: Music): List<Music> {
        if (mutable.value.isEmpty()) return tracks
        val video = seed.youTubeVideoId
        return tracks.filter { it.id == seed.id || (video != null && it.youTubeVideoId == video) || allowsNext(it) }.ifEmpty { tracks }
    }

    /** The songs of [collection] to show and play: a mix the service made is a suggestion, any other list is the listener's choice. */
    fun songsOf(collection: Music, tracks: List<Music>): List<Music> =
        if (mutable.value.isEmpty() || !isServiceMix(collection)) tracks else tracks.filter(::allowsNext)

    /** A mix or radio YouTube Music generates, or one Spotify makes for the listener; never a playlist only called a mix. */
    internal fun isServiceMix(item: Music): Boolean {
        if (item.kind != MusicKind.Playlist) return false
        if (!item.id.startsWith(YTM_PLAYLIST_PREFIX)) return MixesDial.isSpotifyMix(item)
        val id = item.id.removePrefix(YTM_PLAYLIST_PREFIX).removePrefix("VL")
        // "RDCLAK" ids are playlists put together by editors.
        return id.startsWith("RD") && !id.startsWith("RDCLAK")
    }
}
