/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.MediaSource
import `in`.melo.data.Music
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.model.Song
import `in`.melo.data.model.toMusic
import `in`.melo.data.youtube.TrackMatcher
import `in`.melo.together.Together
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays the song in place of its music video. The queue, the likes and the history keep the
 * video's id; only the audio is the song's, read and cached under the song's own name so the two
 * files are never mixed. A video without a certain song plays as it is, and so does one picked on
 * search's Videos tab. In a shared room every device has to play the same file, so there the video
 * plays too.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal object SongFirst {
    /** How long a tap may wait for the song before the video plays. */
    const val TAP_MS = 2_500L
    /** For work nobody is waiting on. */
    const val PATIENT_MS = 15_000L
    private const val TAG = "MeloSongFirst"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lookups = ConcurrentHashMap<String, Deferred<Music?>>()
    /** The track each video was last read as, when that is its song. */
    private val heard = ConcurrentHashMap<String, String>()

    /** Whether [track] is a video that should play as its song: any but one picked as a video. */
    fun playsAsSong(track: Music): Boolean = track.isVideo && !track.playAsVideo

    fun isWanted(uri: Uri?): Boolean =
        YouTubeUris.videoOf(uri)?.let { it.id !in refused } == true && !Together.state.value.inRoom

    /** Videos whose song YouTube Music will not play, for this session. */
    private val refused = ConcurrentHashMap.newKeySet<String>()

    /** Gives [mediaId]'s video back when its song cannot be played; false when no song was playing for it. */
    fun giveUpSong(mediaId: String): Boolean {
        if (heard.remove(mediaId) == null) return false
        return refused.add(mediaId)
    }

    fun isRefused(mediaId: String): Boolean = mediaId in refused

    /** The song of the video at [uri], when it was found before. */
    fun known(uri: Uri?): Music? = if (isWanted(uri)) YouTubeUris.videoOf(uri)?.let { TrackMatcher.knownSong(it.id) } else null

    /**
     * The song of the video at [uri], looked up when it is not known yet. A lookup that outlives
     * [budgetMs] carries on, so the next play knows the answer.
     */
    suspend fun find(uri: Uri?, budgetMs: Long = TAP_MS): Music? {
        if (!isWanted(uri)) return null
        val video = YouTubeUris.videoOf(uri) ?: return null
        TrackMatcher.knownSong(video.id)?.let { return it }
        if (TrackMatcher.hasNoSong(video.id) || !NetworkMonitor.online.value) return null
        val lookup = lookups.computeIfAbsent(video.id) { scope.async { runCatching { TrackMatcher.songBehind(video) }.getOrNull() } }
        lookup.invokeOnCompletion { lookups.remove(video.id, lookup) }
        return withTimeoutOrNull(budgetMs) { lookup.await() }
            .also { song ->
                Log.i(TAG, when {
                    song != null -> "'${video.title}' plays as the song '${song.title}'"
                    lookup.isCompleted -> "no certain song for '${video.title}' by ${video.subtitle}"
                    else -> "'${video.title}' by ${video.subtitle}: its song took over ${budgetMs}ms to find; the video plays"
                })
            }
    }

    /**
     * Whether the song plays rather than the video. Without a connection the copy on the device
     * decides, the song's first.
     */
    fun songPlays(online: Boolean, songKept: Boolean, videoKept: Boolean): Boolean = online || songKept || !videoKept

    /** [item] read as [song]: the song's address and cache name, at the quality the item asks for. */
    fun itemOf(item: MediaItem, song: Music): MediaItem {
        val uri = checkNotNull(item.localConfiguration).uri
        return item.buildUpon().setUri(YouTubeUris.playing(uri, song.id))
            .setCustomCacheKey(YouTubeUris.cacheKey(song.id, YouTubeUris.ceiling(uri))).build()
    }

    /** The address [uri] is read from: its song's for a video, once looked up. */
    suspend fun addressOf(uri: Uri): Uri = find(uri)?.let { YouTubeUris.playing(uri, it.id) } ?: uri

    /** The track whose file [uri] plays, or null while a video's song is still undecided. */
    fun playedId(context: Context, uri: Uri): String? {
        val id = YouTubeUris.trackId(uri) ?: return null
        if (!isWanted(uri)) return id
        val download = DownloadCenter.finished(context, id)?.takeUnless { PickFiles.isPicked(it.customCacheKey) }?.uri
        if (download != null && YouTubeUris.isYouTube(download)) return YouTubeUris.trackId(download)
        return known(uri)?.id ?: id.takeIf(TrackMatcher::hasNoSong)
    }

    /** How long the song of the video at [uri] is, when known. */
    fun lengthSeconds(uri: Uri): Double? = known(uri)?.durationMs?.takeIf { it > 0 }?.let { it / 1000.0 }

    /** Records that [mediaId] is now read as [trackId]. */
    fun heard(mediaId: String, trackId: String?) {
        if (trackId == null || trackId == mediaId) heard.remove(mediaId) else heard[mediaId] = trackId
    }

    /** The track whose file [mediaId] was last read from: its song's for a video, else itself. */
    fun heardId(mediaId: String): String = heard[mediaId] ?: mediaId

    /** The song heard in place of [mediaId], or null when it plays as itself. */
    fun heardInstead(mediaId: String): Music? = heard[mediaId]?.let { id -> TrackMatcher.knownSong(mediaId)?.takeIf { it.id == id } }

    /** [song] named and timed as what is heard, under its own id: lyrics timed to the song fit, the video's do not. */
    suspend fun describe(song: Song): Song {
        val found = find(runCatching { YouTubeUris.of(song.toMusic()) }.getOrNull()) ?: return song
        return song.copy(title = found.title, artist = found.subtitle, album = found.album,
            duration = found.durationMs.takeIf { it > 0 }?.toLong() ?: song.duration)
    }
}

/** A music video waiting for its song. Once decided, preparing again keeps to the same file. */
@UnstableApi
internal class SongSource(
    mediaItem: MediaItem,
    private val kept: (String) -> Boolean,
    private val source: (Music?) -> MediaSource,
) : DeferredMediaSource<Music>(mediaItem) {
    @Volatile private var decided = false
    private var song: Music? = null

    override suspend fun look(): Music? {
        if (decided) return song.takeUnless { SongFirst.isRefused(item.mediaId) }
        val found = SongFirst.find(item.localConfiguration?.uri)
            ?.takeIf { SongFirst.songPlays(NetworkMonitor.online.value, kept(it.id), kept(item.mediaId)) }
        song = found
        decided = true
        return found
    }

    override fun sourceFor(answer: Music?): MediaSource = source(answer)
}
