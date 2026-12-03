/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.canvas

import `in`.melo.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The looping covers a song can be shared over, one per source.
 *
 * Apple's motion sleeve and Spotify's Canvas are looked up side by side; the third choice is Tidal's
 * video cover, or the community index when Tidal has none. Every answer is re-checked against the
 * song, and answers, misses included, are remembered for the session.
 */
object CanvasRepository {
    private val cache = object : LinkedHashMap<String, Map<CanvasSource, CanvasArtwork>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Map<CanvasSource, CanvasArtwork>>) =
            size > CACHE_SIZE
    }
    private const val CACHE_SIZE = 64

    /** The clips already found for [song], if it was looked up this session. */
    fun cached(song: Song): Map<CanvasSource, CanvasArtwork>? =
        synchronized(cache) { cache["${song.id}|${song.title}|${song.artist}|${song.album}"] }

    suspend fun shareClipsFor(song: Song): Map<CanvasSource, CanvasArtwork> {
        if (song.isLocal && song.title.isBlank()) return emptyMap()
        val key = "${song.id}|${song.title}|${song.artist}|${song.album}"
        synchronized(cache) { cache[key] }?.let { return it }
        val found = lookUp(song)
        synchronized(cache) { cache[key] = found }
        return found
    }

    private suspend fun lookUp(song: Song): Map<CanvasSource, CanvasArtwork> = coroutineScope {
        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank()) return@coroutineScope emptyMap()
        val album = song.album.takeIf { it.isNotBlank() }
        fun CanvasArtwork?.ok() = this?.takeIf { it.matches(title, artist, album) }
        val apple = async(Dispatchers.IO) {
            runCatching { AppleMusicCanvas.search(title, artist, album) }.getOrNull().ok()
        }
        val spotify = async(Dispatchers.IO) {
            runCatching { SpotifyCanvas.search(song.id, title, artist) }.getOrNull().ok()
        }
        val other = async(Dispatchers.IO) {
            runCatching { TidalCanvas.search(title, artist, album) }.getOrNull().ok()
                ?: runCatching { CommunityCanvas.search(title, artist, album) }.getOrNull().ok()
        }
        buildMap {
            other.await()?.let { put(CanvasSource.OTHER, it) }
            apple.await()?.let { put(CanvasSource.APPLE, it) }
            spotify.await()?.let { put(CanvasSource.SPOTIFY, it) }
        }
    }

    /** The player's answers, one clip or none per song; misses are kept too, since a miss is the common answer. */
    private val playerCache = object : LinkedHashMap<String, Result>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Result>) = size > CACHE_SIZE
    }

    private class Result(val artwork: CanvasArtwork?)

    // Skipping through a queue asks for a clip per track. One at a time keeps four services' worth
    // of requests off the wire at once, and a track settled while it waited is answered from the cache.
    private val playerLock = Mutex()

    private fun playerKey(song: Song, spotifyFirst: Boolean) = "${song.id}|${song.title}|${song.artist}|$spotifyFirst"

    /** The player's clip for [song] if it was settled this session, without going near the network. */
    fun cachedForPlayer(song: Song, spotifyFirst: Boolean = false): CanvasArtwork? =
        synchronized(playerCache) { playerCache[playerKey(song, spotifyFirst)]?.artwork }

    /**
     * The clip to play over [song]'s cover in the player, or null when there isn't one. Never throws.
     *
     * The sources are asked in turn until one answers: Apple has the most, Tidal has square covers
     * on a lot of what Apple misses, the community index reaches back catalogue, and Spotify's
     * Canvas needs the signed-in session. [spotifyFirst] asks Spotify ahead of the rest, the
     * listener's choice; the others still answer when it has nothing. Clips already found for the
     * lyrics share are used first. A local file has no catalogue identity to search on, so it is a
     * miss without a request.
     */
    suspend fun canvasFor(song: Song, spotifyFirst: Boolean = false): CanvasArtwork? {
        if (song.isLocal) return null
        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank()) return null
        val key = playerKey(song, spotifyFirst)
        synchronized(playerCache) { playerCache[key] }?.let { return it.artwork }
        // The sources read the network as they go, so the lookup runs off the caller's thread.
        return playerLock.withLock { withContext(Dispatchers.IO) {
            synchronized(playerCache) { playerCache[key] }?.let { return@withContext it.artwork }
            val album = song.album.takeIf { it.isNotBlank() }
            fun CanvasArtwork?.ok() = this?.takeIf { it.matches(title, artist, album) }
            val order = if (spotifyFirst) {
                listOf(CanvasSource.SPOTIFY, CanvasSource.APPLE, CanvasSource.OTHER)
            } else {
                listOf(CanvasSource.APPLE, CanvasSource.OTHER, CanvasSource.SPOTIFY)
            }
            suspend fun ask(source: CanvasSource): CanvasArtwork? = when (source) {
                CanvasSource.APPLE -> runCatching { AppleMusicCanvas.search(title, artist, album) }.getOrNull().ok()
                CanvasSource.OTHER -> runCatching { TidalCanvas.search(title, artist, album) }.getOrNull().ok()
                    ?: runCatching { CommunityCanvas.search(title, artist, album) }.getOrNull().ok()
                CanvasSource.SPOTIFY -> runCatching { SpotifyCanvas.search(song.id, title, artist) }.getOrNull().ok()
            }
            // The share sheet's lookup asked every source, so its answer settles the order without a request.
            val shared = cached(song)
            val found = if (shared != null) order.firstNotNullOfOrNull { shared[it] }
            else order.firstNotNullOfOrNull { ask(it) }
            // A lookup called off part-way is no answer, and must not be kept as a miss.
            coroutineContext.ensureActive()
            synchronized(playerCache) { playerCache[key] = Result(found) }
            found
        } }
    }

    /** Upload noise such as "(Official Video)" or "| Movie Name" stripped from a title or credit. */
    internal fun String.cleaned(): String =
        replace(NOISE, "").substringBefore(" | ").replace(Regex("\\s+"), " ").trim()

    private val NOISE = Regex(
        "\\((?:from|official|lyrical|video|audio)[^)]*\\)|\\[[^]]*]|" +
            "\\b(?:official (?:video|audio|music video)|lyrical|full song|4k video)\\b",
        RegexOption.IGNORE_CASE,
    )
}
