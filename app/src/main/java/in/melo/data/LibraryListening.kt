/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

/** How much one library item has been listened to on this device: its plays and the latest one. */
data class Listening(val plays: Int = 0, val lastPlayed: Long = 0L) {
    operator fun plus(other: Listening) = Listening(plays + other.plays, maxOf(lastPlayed, other.lastPlayed))
}

private val ARTIST_SEPARATOR = Regex("\\s*(?:,|&|·|\\bfeat\\.?|\\bft\\.?|\\bx\\b)\\s*", RegexOption.IGNORE_CASE)

/** The names a song's artist credit holds, the whole credit included, as keys. */
internal fun artistKeys(credit: String): Set<String> {
    val whole = credit.trim().lowercase()
    if (whole.isEmpty()) return emptySet()
    return buildSet {
        add(whole)
        whole.split(ARTIST_SEPARATOR).map(String::trim).filter(String::isNotEmpty).forEach(::add)
    }
}

/**
 * Each of [items]'s listening in [history]. A track counts its own plays; a playlist, the plays of
 * its tracks; an album, the plays of its tracks, or when those are not known, of songs from an
 * album of its name; an artist, the plays of songs crediting them. [tracksOf] gives the ids of an
 * item's tracks, as far as they are known. Items never played are left out.
 */
fun listeningOf(
    items: List<Music>,
    history: List<HistoryEntry>,
    tracksOf: (Music) -> Set<String>,
): Map<String, Listening> {
    val byTrack = HashMap<String, Listening>()
    val byAlbum = HashMap<String, Listening>()
    val byArtist = HashMap<String, Listening>()
    history.forEach { entry ->
        val play = Listening(1, entry.playedAt)
        byTrack.merge(entry.track.id, play, Listening::plus)
        entry.track.album.trim().lowercase().takeIf(String::isNotEmpty)?.let { byAlbum.merge(it, play, Listening::plus) }
        artistKeys(entry.track.subtitle).forEach { byArtist.merge(it, play, Listening::plus) }
    }
    fun ofTracks(item: Music): Listening? = tracksOf(item).mapNotNull(byTrack::get).reduceOrNull(Listening::plus)
    val out = HashMap<String, Listening>()
    items.forEach { item ->
        val listening = when (item.kind) {
            MusicKind.Track -> byTrack[item.id]
            MusicKind.Artist -> byArtist[item.title.trim().lowercase()]
            MusicKind.Album -> ofTracks(item) ?: byAlbum[item.title.trim().lowercase()]
            MusicKind.Playlist, MusicKind.Radio -> ofTracks(item)
        }
        if (listening != null && listening.plays > 0) out[item.id] = listening
    }
    return out
}
