/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

enum class MusicKind(val label: String) {
    Track("Track"), Album("Album"), Playlist("Playlist"), Artist("Artist"), Radio("Radio")
}

data class Music(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: MusicKind,
    val artwork: Int = 0,
    val imageUrl: String? = null,
    val audio: Int? = null,
    val durationMs: Int = 0,
    val tracks: List<String> = emptyList(),
    val genre: String = "",
    val note: String = "",
    val album: String = "",
    /** Playable location of a local file; Spotify tracks resolve theirs from [id]. */
    val mediaUri: String? = null,
    /** Known audio format, shown when the quality setting is on. */
    val quality: String = "",
    val ownerUsername: String? = null,
    /** When a device file arrived on the phone, in milliseconds; 0 when not known. */
    val addedAt: Long = 0,
    /** A music video or a user's upload rather than the catalogue song: shown on search's Videos tab and marked there. */
    val isVideo: Boolean = false,
    /** Picked on search's Videos tab, so it plays as the video; any other video plays as its song when it has one. */
    val playAsVideo: Boolean = false,
    /** The podcast an episode was opened from, for its speed; null for music. */
    val showId: String? = null,
)

/**
 * Repairs a subtitle saved by an older Melo version: separators saved as parts of their own
 * are joined back ("A · & · B" reads "A & B"), and a track loses the card's "Song · " label,
 * as a track's subtitle is its artist credit.
 */
fun mendSavedSubtitle(subtitle: String, kind: MusicKind): String {
    if ("·" !in subtitle) return subtitle
    val joined = subtitle.replace(SPLIT_SEPARATOR) { match -> if (match.groupValues[1] == ",") ", " else " ${match.groupValues[1]} " }
    if (kind != MusicKind.Track) return joined
    val parts = joined.split("·").map(String::trim).filter(String::isNotEmpty)
    if (parts.firstOrNull()?.lowercase() !in CARD_TYPE_WORDS) return joined
    return parts.filterNot { it.lowercase() in CARD_TYPE_WORDS || CARD_TALLY.matches(it) || CARD_DURATION.matches(it) }
        .joinToString(" · ").ifEmpty { joined }
}

/**
 * The artist credit out of a card's subtitle parts ("Song", "A & B", "1.2M plays"): the first
 * part that is not a type label, a count or a duration.
 */
fun artistCreditOf(parts: List<String>): String =
    parts.map(String::trim).firstOrNull {
        it.isNotEmpty() && it.lowercase() !in CARD_TYPE_WORDS && !CARD_TALLY.matches(it) && !CARD_DURATION.matches(it)
    }.orEmpty()

/** A track's tags as other apps read them: who it is by and the album, each on its own. */
data class TrackTags(val artist: String, val album: String)

/**
 * What a media session and scrobblers are told about a track. A subtitle can carry more than
 * the artist ("A · Album · 2024"); only the artist credit goes in the artist field, and the part
 * after it fills in the album when the track names none.
 */
fun trackTags(subtitle: String, album: String): TrackTags {
    if ("·" !in subtitle) return TrackTags(subtitle.trim(), album)
    val parts = subtitle.split("·").map(String::trim).filter(String::isNotEmpty)
    val artist = artistCreditOf(parts).ifEmpty { subtitle.trim() }
    val fromSubtitle = parts.drop(parts.indexOf(artist) + 1).firstOrNull {
        it.lowercase() !in CARD_TYPE_WORDS && !CARD_TALLY.matches(it) && !CARD_DURATION.matches(it) && !YEAR.matches(it)
    }.orEmpty()
    return TrackTags(artist, album.ifBlank { fromSubtitle })
}

private val YEAR = Regex("(19|20)\\d{2}")
private val SPLIT_SEPARATOR = Regex("\\s*·\\s*(&|,|x|feat\\.|ft\\.)\\s*·\\s*")
private val CARD_TYPE_WORDS = setOf("song", "video", "album", "single", "ep", "artist", "playlist", "podcast", "episode")
/** A counted quantity ("12.4M plays", "13 songs"), never a name like "50 Cent". */
private val CARD_TALLY = Regex(
    "[\\d.,]+\\s*[KMB]?\\s+(plays|views|likes|songs|tracks|subscribers|hours?|minutes?|seconds?)\\b.*",
    RegexOption.IGNORE_CASE,
)
private val CARD_DURATION = Regex("\\d+:\\d{2}(:\\d{2})?")

/** Where a track's audio comes from. */
enum class MusicSource { Local, Spotify, YouTubeMusic, Addon }

val Music.source: MusicSource get() = musicSourceOf(id)

fun musicSourceOf(id: String): MusicSource = when {
    isLocalTrackId(id) -> MusicSource.Local
    `in`.melo.data.addons.AddonUris.isAddonTrack(id) -> MusicSource.Addon
    id.startsWith(`in`.melo.data.youtube.YTM_TRACK_PREFIX) || id.startsWith(`in`.melo.data.youtube.YTM_ALBUM_PREFIX) ||
        id.startsWith(`in`.melo.data.youtube.YTM_ARTIST_PREFIX) -> MusicSource.YouTubeMusic
    else -> MusicSource.Spotify
}
