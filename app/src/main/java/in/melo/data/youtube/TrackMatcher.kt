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
import `in`.melo.data.decodePins
import `in`.melo.data.encodePins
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
        // Older matches may be another artist's song, or a music video where the song exists.
        // Nothing reads those stores any more, so nobody waits for them to go.
        val retired = context.applicationContext
        kotlin.concurrent.thread(name = "old-matches") { RETIRED_STORES.forEach { retired.deleteSharedPreferences(it) } }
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
        // With a song search unanswered, a video may only have won for want of the song: played, not kept.
        val certain = failure == null || chosen?.first?.isVideo == false
        val videoId = chosen?.first?.youTubeVideoId
            ?: failure?.let { throw it as? java.io.IOException ?: java.io.IOException("YouTube Music search failed.", it) }
            ?: return null
        if (certain) preferences?.edit { putString(query.key, videoId) }
        return videoId
    }

    /** Videos whose search was answered without a certain song, so they are not looked up again this session. */
    private val songless = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Songs found or read back this session, by video id. */
    private val songs = java.util.concurrent.ConcurrentHashMap<String, Music>()

    /** The song already found for the video [trackId], without asking YouTube Music. */
    fun knownSong(trackId: String): Music? {
        val id = trackId.removePrefix(YTM_TRACK_PREFIX)
        songs[id]?.let { return it }
        return known(SONG_KEY + id)?.let(::decodePins)?.firstOrNull()?.also { songs[id] = it }
    }

    /** Whether YouTube Music was asked for the song of [trackId] and has no certain one. */
    fun hasNoSong(trackId: String): Boolean = trackId.removePrefix(YTM_TRACK_PREFIX) in songless

    /** The video id of the catalogue song [video] is of; see [songBehind]. Blocking. */
    internal fun songOf(video: Music): String? = songBehind(video)?.youTubeVideoId

    /** The catalogue song a music video or upload is of, or null when none is certain. Blocking; found ones are kept. */
    internal fun songBehind(video: Music): Music? {
        val id = video.youTubeVideoId ?: return null
        knownSong(video.id)?.let { return it }
        if (id in songless) return null
        val query = songQuery(video)
        // A label's channel is no artist to search for; the video's own title often names the singer.
        val texts = listOf("${query.title.searchTitle()} ${primaryArtist(query.artists)}".trim(), video.title.replace(SEPARATORS, " ").trim()).distinct()
        for (text in texts) {
            val found = runCatching { YouTubeMusic.searchSongs(text) }.getOrNull() ?: return null
            val song = pickSong(video, found)?.takeIf { it.id != video.id } ?: continue
            songs[id] = song
            preferences?.edit { putString(SONG_KEY + id, encodePins(listOf(song))) }
            return song
        }
        songless += id
        return null
    }

    /**
     * What a video names, as a song would: "Artist - Title (Official Video) | Label" is "Title",
     * and so is `"Title" Film | Full Video Song`. The video's length is left out, since an intro or
     * a scene makes it differ from the song's.
     */
    internal fun songQuery(video: Music): MatchQuery {
        val head = video.title.replace(VIDEO_LABEL, "").split(BAR).firstOrNull { it.isNotBlank() }.orEmpty().trim()
        val lead = head.substringBefore(" - ", "")
        val byArtist = lead.isNotBlank() && artistSimilarity(video.subtitle, lead, "") >= 0.8
        val title = if (byArtist) head.substringAfter(" - ").trim() else head
        val quoted = QUOTED.find(title)?.groupValues?.get(1)?.trim()
        return MatchQuery(video.id, quoted ?: title.replace(VIDEO_TAIL, "").trim().ifEmpty { title }, video.subtitle, 0)
    }

    /**
     * The song of [songs] that [video] is of. Its credit may be the label's channel; then the video's
     * title has to name the song's artist instead. A clip or a loop of the song is not the song.
     */
    internal fun pickSong(video: Music, songs: List<Music>): Music? {
        val takes = takesIn(video.title)
        val fitting = songs.filter { !it.isVideo && takesIn(it.title) == takes && fits(video.durationMs, it.durationMs) }
        val query = songQuery(video)
        // Two live takes or two remixes are two recordings: only the very same title names the same one.
        if (takes.isNotEmpty()) {
            return pickSong(query, fitting.filter { normalize(it.title) == normalize(query.title) })
        }
        pickSong(query, fitting)?.let { return it }
        val named = normalize(video.title)
        return fitting.firstNotNullOfOrNull { song ->
            val artist = `in`.melo.data.ArtistCredits.candidates(song.subtitle).map(::normalize)
                .firstOrNull { it.count(Char::isLetter) > 2 && it != normalize(song.title) && named.containsWord(it) } ?: return@firstNotNullOfOrNull null
            val lead = query.title.substringBefore(" - ", "")
            val title = if (normalize(lead).containsWord(artist)) query.title.substringAfter(" - ").trim() else query.title
            song.takeIf { titleSimilarity(title, it.title) >= CERTAIN_TITLE }
        }
    }

    /** Whether a video this long can hold the whole song and little else. Either length may be unknown. */
    private fun fits(videoMs: Int, songMs: Int): Boolean =
        videoMs <= 0 || songMs <= 0 || videoMs.toDouble() / songMs in 0.6..2.0

    /** The best song of [songs] for [query], only when it is certain, and never the studio song for a live take or a remix. */
    internal fun pickSong(query: MatchQuery, songs: List<Music>): Music? {
        val takes = takesIn(query.title)
        // A title cut short by the video's own label must still hold the whole song title.
        return bestMatch(query, songs.filter { !it.isVideo && takesIn(it.title).containsAll(takes) }, emptyList())
            ?.takeIf { it.second >= CONFIDENT }?.first
    }

    private fun takesIn(title: String): Set<String> =
        normalize(title).let { text -> (VERSION_WORDS + OTHER_TAKES).filterTo(HashSet()) { it != "lyrics" && text.containsWord(it) } }

    fun forget(key: String) = preferences?.edit { remove(key) }

    /**
     * The candidate with the highest score, if it reaches [ACCEPTED]. An accepted song goes ahead of
     * every video, however well the video scores; only a song that is another take (a live version, a
     * remix) or runs at a clearly different length has to win on score.
     */
    fun bestMatch(query: MatchQuery, songs: List<Music>, videos: List<Music>): Pair<Music, Double>? {
        val scored = songs.map { it to score(query, it) + SONG_BONUS }.filter { it.second >= ACCEPTED }
        return scored.filter { (song, _) -> isPlainTake(query, song) }.maxByOrNull { it.second }
            ?: (scored + videos.map { it to score(query, it) }.filter { it.second >= ACCEPTED }).maxByOrNull { it.second }
    }

    private fun isPlainTake(query: MatchQuery, song: Music): Boolean =
        unwantedVersions(query, song) == 0 && durationSimilarity(query.durationMs, song.durationMs) > 0.0

    /** How many version marks [candidate] carries that the wanted track does not. */
    private fun unwantedVersions(query: MatchQuery, candidate: Music): Int {
        val wanted = normalize(query.title + " " + query.album)
        val found = normalize(candidate.title)
        return VERSION_WORDS.count { word -> found.containsWord(word) && !wanted.containsWord(word) }
    }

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
        total -= VERSION_PENALTY * unwantedVersions(query, candidate)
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
    private const val STORE = "youtube_matches_v3"
    private val RETIRED_STORES = listOf("youtube_matches", "youtube_matches_v2")
    private const val SONG_KEY = "song-behind:"
    /** How closely a song's title has to agree when only the video's own title vouches for the artist. */
    private const val CERTAIN_TITLE = 0.95
    private val BAR = Regex("""\s*[|｜]+\s*""")
    /** "Lyrical: Title", "Full Video: Title". */
    private val VIDEO_LABEL = Regex("""^\s*(?:(?:full|official|lyrical|lyrics?|music|video|audio|song)\s*)+[:|]\s*""", RegexOption.IGNORE_CASE)
    /** "Title Full Video Song", "Title Official Video 4K"; "Love Song" keeps its last word. */
    private val VIDEO_TAIL = Regex("""(?:\s+(?:full|official|lyrical|lyrics?|music))*\s+(?:(?:video|audio|lyrical|lyrics|full)(?:\s+songs?)?)(?:\s+(?:hd|4k|hq))*$""", RegexOption.IGNORE_CASE)
    private val QUOTED = Regex("""^["“']([^"”']{2,})["”'](?=\s|$)""")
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
    /** Marks only an upload's title carries: none of these is the song as it was released. */
    private val OTHER_TAKES = listOf(
        "unplugged", "reprise", "lofi", "mashup", "medley", "concert", "session", "sessions", "performance", "performs", "practice",
        "teaser", "trailer", "making", "jukebox", "jhankar", "boosted", "piano", "guitar", "ringtone", "female version", "male version",
        "8 d", "lo fi", "loop", "hour", "hours", "behind the scenes",
    )
    private val VERSION_WORDS = listOf(
        "live", "remix", "acoustic", "instrumental", "karaoke", "cover", "sped", "slowed", "nightcore",
        "8d", "reverb", "demo", "lyrics", "reaction", "tutorial", "lesson", "edit", "extended",
    )
}
