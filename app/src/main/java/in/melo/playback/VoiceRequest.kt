/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.provider.MediaStore
import `in`.melo.data.Music
import java.text.Normalizer

/**
 * What "play … on Melo" asked for. The assistant sends the words it heard, and, when it understood
 * them, whether they name a song, an artist, an album or a playlist.
 */
internal data class VoiceRequest(
    val focus: Focus,
    val query: String,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playlist: String = "",
) {
    enum class Focus { Anything, Song, Artist, Album, Playlist }

    /** The name to look for: the field the request is about, or all the words when that is missing. */
    val name: String get() = when (focus) {
        Focus.Song -> title
        Focus.Artist -> artist
        Focus.Album -> album
        Focus.Playlist -> playlist
        Focus.Anything -> query
    }.ifBlank { query }

    /** What to search for: an album or song is looked up with its artist, as two can share a name. */
    val searchText: String get() = when (focus) {
        Focus.Song, Focus.Album -> listOf(name, artist).filter(String::isNotBlank).distinct().joinToString(" ")
        else -> name
    }

    companion object {
        /** [extra] reads one text of the request's extras. */
        fun of(query: String, extra: (String) -> String?): VoiceRequest {
            fun text(key: String) = extra(key)?.trim().orEmpty()
            val focus = when (extra(MediaStore.EXTRA_MEDIA_FOCUS)) {
                "vnd.android.cursor.item/audio" -> Focus.Song
                "vnd.android.cursor.item/artist" -> Focus.Artist
                "vnd.android.cursor.item/album" -> Focus.Album
                "vnd.android.cursor.item/playlist" -> Focus.Playlist
                else -> Focus.Anything
            }
            return VoiceRequest(
                focus, query.trim(),
                title = text("android.intent.extra.title"), artist = text("android.intent.extra.artist"),
                album = text("android.intent.extra.album"), playlist = text("android.intent.extra.playlist"),
            )
        }

        /** The one of [items] that [name] means, by [artist] when one was named; null when none carries the name. */
        fun best(items: List<Music>, name: String, artist: String = ""): Music? {
            val scored = items.map { it to score(name, it.title) }.filter { it.second > 0 }
            val byArtist = if (artist.isBlank()) emptyList() else scored.filter { score(artist, it.first.subtitle) > 0 }
            return byArtist.ifEmpty { scored }.maxByOrNull { it.second }?.first
        }

        /** 3 for the same name, 2 when [found] starts with it, 1 when it holds it as whole words, 0 otherwise. */
        internal fun score(wanted: String, found: String): Int {
            val a = plain(wanted)
            val b = plain(found)
            return when {
                a.isEmpty() || b.isEmpty() -> 0
                a == b -> 3
                b.startsWith("$a ") -> 2
                " $b ".contains(" $a ") -> 1
                else -> 0
            }
        }

        /** Lower case, without accents or punctuation: how a name is said rather than how it is written. */
        private fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(ACCENTS, "").lowercase().replace(APOSTROPHES, "").replace(NOT_WORDS, " ").trim()

        // Only the accents of Latin, Greek and Cyrillic: the marks of Indian scripts are vowels.
        private val ACCENTS = Regex("[\\u0300-\\u036F]")
        private val APOSTROPHES = Regex("['\\u2019]")
        private val NOT_WORDS = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    }
}
