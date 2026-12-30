/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import `in`.melo.data.youtube.TrackMatcher
import `in`.melo.data.youtube.youTubeVideoId
import java.util.Locale
import kotlinx.coroutines.CancellationException

/**
 * Chooses which of the songs a radio names are worth queueing after what is already there.
 *
 * Two problems it solves: YouTube's radios carry the same recording twice (the audio and its music
 * video are separate ids with near identical titles), so songs are matched on a normalised title and
 * a shared artist and not on the id alone; and a radio leans hard on the seed's own artist, so one
 * artist may add only a few songs to a batch.
 */
internal object AutoplayQueue {
    /** Songs queued ahead of the playing one by one top-up. */
    const val BATCH = 10

    /** Songs a freshly started station begins with. */
    const val INITIAL_STATION = 24

    /** No more than this many songs by one artist in a batch. */
    private const val PER_ARTIST_LIMIT = 2

    /** The artist the station was seeded on gets more room, but not the run of it. */
    private const val SEED_ARTIST_LIMIT = 4

    /** How many stations around the hidden artists' songs are tried for one batch. */
    private const val WIDER_STATIONS = 3

    /** Tracks the listener rated down: radios and autoplay never queue them. */
    @Volatile var disliked: Set<String> = emptySet()

    /** The part of [candidates] to add after [existing]: nothing queued, nothing repeated, at most [limit]. */
    fun extend(existing: List<Music>, candidates: List<Music>, limit: Int): List<Music> {
        val taken = existing.toMutableList()
        val perArtist = HashMap<String, Int>()
        val seedArtists = existing.lastOrNull()?.let { artistSet(it.subtitle) }.orEmpty()
        val out = ArrayList<Music>()
        for (candidate in candidates) {
            if (out.size >= limit) break
            if (candidate.kind != MusicKind.Track || candidate.isLocalTrack) continue
            if (candidate.id.substringBefore('?') in disliked) continue
            if (!HiddenArtists.allowsNext(candidate)) continue
            if (taken.any { isSameRecording(it, candidate) }) continue
            val artists = artistSet(candidate.subtitle)
            val key = artists.minOrNull()
            if (key != null) {
                val cap = if (artists.any { it in seedArtists }) SEED_ARTIST_LIMIT else PER_ARTIST_LIMIT
                val used = perArtist[key] ?: 0
                if (used >= cap) continue
                perArtist[key] = used + 1
            }
            taken += candidate
            out += candidate
        }
        return out
    }

    /**
     * One batch of up to [limit] songs from the stations of [seeds], in turn, without what [existing] or
     * [excluded] (ids) already hold. When [HiddenArtists] is what left nothing, the stations around them
     * are read instead and, failing those, songs from [history], so the music goes on.
     */
    suspend fun fill(
        seeds: List<Music>,
        existing: List<Music>,
        excluded: Set<String>,
        limit: Int,
        station: suspend (Music) -> List<Music>,
        history: () -> List<Music>,
    ): List<Music> {
        val fresh = ArrayList<Music>()
        val named = ArrayList<Music>()
        suspend fun take(seed: Music) {
            val songs = station(seed)
            named += songs
            fresh += extend(existing + fresh, songs, limit - fresh.size).filter { it.id !in excluded }
        }
        for (seed in seeds) {
            take(seed)
            if (fresh.size >= limit) return fresh
        }
        if (fresh.isNotEmpty() || named.all(HiddenArtists::allowsNext)) return fresh
        // Songs the listener may hear first; a hidden artist's own neighbours are the last to ask.
        val (allowed, hidden) = (named + existing.asReversed())
            .filter { song -> song.kind == MusicKind.Track && !song.isLocalTrack && seeds.none { it.id == song.id } }
            .distinctBy(Music::id)
            .partition(HiddenArtists::allowsNext)
        for (seed in (allowed + hidden).take(WIDER_STATIONS)) {
            try { take(seed) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
            if (fresh.isNotEmpty()) return fresh
        }
        return extend(existing, history().filter { it.id !in excluded }.shuffled(), limit)
    }

    /** Whether two entries are the same recording; the audio and video cuts of a track differ in id. */
    fun isSameRecording(a: Music, b: Music): Boolean {
        if (a.id == b.id) return true
        val left = a.youTubeVideoId
        if (left != null && left == b.youTubeVideoId) return true
        // A video whose song is known is that song, however differently the two are titled.
        if (a.isVideo && TrackMatcher.knownSong(a.id)?.id == b.id || b.isVideo && TrackMatcher.knownSong(b.id)?.id == a.id) return true
        val title = normalisedTitle(a.title)
        if (title.isEmpty() || title != normalisedTitle(b.title)) return false
        val first = artistSet(a.subtitle)
        val second = artistSet(b.subtitle)
        return first.isEmpty() || second.isEmpty() || first.any { it in second }
    }

    /** `Kesariya (From "Brahmastra") | Official Video` and `Kesariya` are one recording. Remix and cover markers stay. */
    fun normalisedTitle(raw: String): String = raw.lowercase(Locale.ROOT)
        .substringBefore(" | ")
        .replace(NOISE, " ")
        .replace(PUNCTUATION, " ")
        .replace(SPACES, " ")
        .trim()

    /** The cast behind a credit, split out so billing order stops mattering. */
    private fun artistSet(raw: String): Set<String> = raw.lowercase(Locale.ROOT)
        .replace(TOPIC, " ")
        .split(",", "&", "·", "•", ";", " feat", " ft.", " ft ", " x ", " with ")
        .map { it.replace(PUNCTUATION, " ").replace(SPACES, " ").trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    private val NOISE = Regex(
        """\((?:official|lyric|lyrics|lyrical|audio|video|visuali[sz]er|full song|hd|4k)[^)]*\)""" +
            """|\(from[^)]*\)""" +
            """|\[[^]]*]""" +
            """|\b(?:official (?:video|audio|music video)|lyrical video|full video|4k video)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val TOPIC = Regex("""\s*-\s*topic\b""", RegexOption.IGNORE_CASE)
    private val PUNCTUATION = Regex("""[^\p{L}\p{N}]+""")
    private val SPACES = Regex("""\s+""")
}
