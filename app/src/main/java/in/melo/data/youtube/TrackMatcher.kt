/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import android.content.Context
import androidx.core.content.edit
import `in`.melo.data.Music
import java.text.Normalizer

/** What is known of a track that has to be found on YouTube Music. */
data class MatchQuery(val key: String, val title: String, val artists: String, val durationMs: Int, val album: String = "")

/**
 * Finds the YouTube Music recording of a track known by title, artists and duration: a Spotify track
 * played without a Spotify account. Matches are kept on the device, so a track is looked up once.
 */
object TrackMatcher {
    private var app: Context? = null
    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        // Matches kept before another artist's song stopped being accepted may be such a song.
        RETIRED_STORES.forEach { context.applicationContext.deleteSharedPreferences(it) }
    }
    private val preferences get() = app?.getSharedPreferences(STORE, Context.MODE_PRIVATE)

    fun known(key: String): String? = preferences?.getString(key, null)

    /** Blocking: searches the songs and the videos shelves, then keeps the best scored candidate. */
    fun resolve(query: MatchQuery): String? {
        known(query.key)?.let { return it }
        val title = query.title.searchTitle()
        val artist = primaryArtist(query.artists)
        var failure: Throwable? = null
        fun songs(text: String) = runCatching { YouTubeMusic.searchSongs(text) }
            .onFailure { failure = failure ?: it }.getOrDefault(emptyList())
        fun videos(text: String) = runCatching { YouTubeMusic.searchVideos(text) }
            .onFailure { failure = failure ?: it }.getOrDefault(emptyList())

        val text = "$title $artist".trim()
        val found = songs(text)
        var chosen = bestMatch(query, found, emptyList()).takeIf { it != null && it.second >= CONFIDENT }
        if (chosen == null) chosen = bestMatch(query, found, videos(text))
        // An artist credit can be wrong — a featured name in front, a translated name, a remix
        // credit — while the title still names the recording. Ask for it on its own before
        // deciding the track is missing, so an imperfect credit does not skip a playable song.
        if (chosen == null && artist.isNotBlank()) {
            val titleHits = songs(title)
            chosen = bestMatch(query, titleHits, emptyList()).takeIf { it != null && it.second >= CONFIDENT }
                ?: bestMatch(query, titleHits, videos(title))
        }
        // A search that never got an answer is a connection problem, not proof the song is missing:
        // reported as "not found", the player would skip it for good instead of trying again.
        val videoId = chosen?.first?.youTubeVideoId
            ?: failure?.let { throw it as? java.io.IOException ?: java.io.IOException("YouTube Music search failed.", it) }
            ?: return null
        preferences?.edit { putString(query.key, videoId) }
        return videoId
    }

    fun forget(key: String) = preferences?.edit { remove(key) }

    /** The candidate with the highest score, if it reaches [ACCEPTED]. Songs get a small advantage over videos. */
    fun bestMatch(query: MatchQuery, songs: List<Music>, videos: List<Music>): Pair<Music, Double>? =
        (songs.map { it to score(query, it) + SONG_BONUS } + videos.map { it to score(query, it) })
            .filter { it.second >= ACCEPTED }
            .maxByOrNull { it.second }

    /**
     * 0..1: title (45 %), artist (35 %) and duration (20 %), minus versions the original is not.
     * A candidate by someone else entirely scores 0, however close its title and length.
     */
    fun score(query: MatchQuery, candidate: Music): Double {
        val title = titleSimilarity(query.title, candidate.title)
        if (title < MIN_TITLE) return 0.0
        val artist = artistSimilarity(query.artists, candidate.subtitle, candidate.title)
        val duration = durationSimilarity(query.durationMs, candidate.durationMs)
        if (artist < MIN_ARTIST && !confirmedWithoutArtist(query, candidate, duration)) return 0.0
        var total = 0.45 * title + 0.35 * artist + 0.20 * duration
        val wanted = normalize(query.title + " " + query.album)
        val found = normalize(candidate.title)
        VERSION_WORDS.forEach { word -> if (found.containsWord(word) && !wanted.containsWord(word)) total -= VERSION_PENALTY }
        if (query.durationMs > 0 && candidate.durationMs > 0 && kotlin.math.abs(query.durationMs - candidate.durationMs) > 60_000) total -= 0.2
        // Same album name: most likely the same release of the recording.
        if (query.album.isNotBlank() && normalize(query.album) == normalize(candidate.album)) total += ALBUM_BONUS
        return total.coerceIn(0.0, 1.0)
    }

    internal fun titleSimilarity(wanted: String, found: String): Double {
        val a = normalize(wanted.coreTitle())
        if (a.isEmpty()) return 0.0
        // A video title often wraps the song title: "Artist - Title (Official Video)".
        val bare = found.replace(PARENTHETICALS, " ")
        val forms = listOf(found.coreTitle(), bare, bare.substringAfter(" - ", "")).map(::normalize).filter(String::isNotEmpty).distinct()
        return forms.maxOfOrNull { b ->
            if (a == b) return 1.0
            val tokens = tokenSimilarity(a, b)
            val edit = 1.0 - levenshtein(a, b).toDouble() / maxOf(a.length, b.length)
            val contained = if (b.containsWord(a)) 0.9 else 0.0
            maxOf(tokens, edit, contained)
        } ?: 0.0
    }

    internal fun artistSimilarity(wanted: String, found: String, foundTitle: String): Double {
        val names = `in`.melo.data.ArtistCredits.candidates(wanted).map { normalize(it) }.filter(String::isNotEmpty)
        if (names.isEmpty()) return 0.5
        val channel = normalize(found.replace(CHANNEL_NOISE, " "))
        val haystack = "$channel ${normalize(foundTitle)}"
        val primary = names.first()
        return when {
            channel.isNotEmpty() && (channel == primary || haystack.containsWord(primary) || channel.replace(" ", "") == primary.replace(" ", "")) -> 1.0
            names.any { haystack.containsWord(it) } -> 0.8
            else -> tokenSimilarity(primary, channel) * 0.8
        }
    }

    /**
     * Whether a candidate whose artist shares nothing with the credit can still be the track:
     * it is on the same album, or its artist is written in another script (a translated name
     * cannot be compared letter by letter) and its length matches.
     */
    private fun confirmedWithoutArtist(query: MatchQuery, candidate: Music, duration: Double): Boolean {
        if (query.album.isNotBlank() && normalize(query.album) == normalize(candidate.album)) return true
        val credit = scriptsOf(query.artists)
        val channel = scriptsOf(candidate.subtitle.replace(CHANNEL_NOISE, " "))
        val translated = credit.isNotEmpty() && channel.isNotEmpty() && credit.intersect(channel).isEmpty()
        return translated && query.durationMs > 0 && candidate.durationMs > 0 && duration >= TRANSLATED_DURATION
    }

    private fun scriptsOf(text: String): Set<Character.UnicodeScript> = text.codePoints()
        .filter(Character::isLetter)
        .mapToObj { Character.UnicodeScript.of(it) }
        .collect(java.util.stream.Collectors.toSet())

    internal fun durationSimilarity(wanted: Int, found: Int): Double {
        if (wanted <= 0 || found <= 0) return 0.5
        val seconds = kotlin.math.abs(wanted - found) / 1000.0
        return when {
            seconds <= 2 -> 1.0
            seconds >= 30 -> 0.0
            else -> 1.0 - (seconds - 2) / 28
        }
    }

    internal fun normalize(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(MARKS, "")
        .replace("&", " and ")
        .replace(SEPARATORS, " ")
        .trim()

    /** "Song - Remastered 2011", "Song (feat. X)" and "Song [Live]" all compare as "Song". */
    internal fun String.coreTitle(): String = replace(PARENTHETICALS, " ")
        .replace(DASH_SUFFIX, " ")
        .replace(FEATURING, " ")
        .trim().ifEmpty { this }

    private fun String.searchTitle(): String = coreTitle()
    private fun primaryArtist(artists: String): String = `in`.melo.data.ArtistCredits.primary(artists)

    private fun String.containsWord(word: String): Boolean =
        word.isNotEmpty() && (" $this ").contains(" $word ")

    private fun tokenSimilarity(a: String, b: String): Double {
        val first = a.split(' ').filter(String::isNotEmpty).toSet()
        val second = b.split(' ').filter(String::isNotEmpty).toSet()
        if (first.isEmpty() || second.isEmpty()) return 0.0
        return (first intersect second).size.toDouble() / (first union second).size
    }

    private fun levenshtein(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            previous = current
        }
        return previous[b.length]
    }

    private val PARENTHETICALS = Regex("""[(\[][^)\]]*[)\]]""")
    // Compiled once: normalize runs for every local file and every candidate.
    private val CHANNEL_NOISE = Regex("(?i)vevo|- topic|official")
    private val MARKS = Regex("\\p{Mn}+")
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")
    private val DASH_SUFFIX = Regex("""\s+-\s+.*$""")
    private val FEATURING = Regex("""(?i)\s(feat|ft)\.?\s.*$""")
    private const val STORE = "youtube_matches_v2"
    private val RETIRED_STORES = listOf("youtube_matches")
    private const val ACCEPTED = 0.55

    /** [LikedSync] saves a match only at this confidence too. */
    internal const val CONFIDENT = 0.8
    private const val MIN_TITLE = 0.45
    /** Below this the artist shares no word with the credit: someone else's song. */
    private const val MIN_ARTIST = 0.1
    /** Within about five seconds, for an artist name that cannot be compared. */
    private const val TRANSLATED_DURATION = 0.9
    private const val SONG_BONUS = 0.05
    private const val ALBUM_BONUS = 0.05
    private const val VERSION_PENALTY = 0.25
    private val VERSION_WORDS = listOf(
        "live", "remix", "acoustic", "instrumental", "karaoke", "cover", "sped", "slowed", "nightcore",
        "8d", "reverb", "demo", "lyrics", "reaction", "tutorial", "lesson", "edit", "extended",
    )
}
