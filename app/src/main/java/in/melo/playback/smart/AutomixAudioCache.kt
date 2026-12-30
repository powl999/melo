/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback.smart

import android.content.Context
import android.media.MediaDataSource
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import `in`.melo.playback.AudioCache
import `in`.melo.playback.DownloadCenter
import `in`.melo.playback.SongFirst
import `in`.melo.playback.YouTubeUris
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * The copies of a track's audio that AutoMix analysis may read: whatever the recent-audio cache
 * and downloads hold for it. Analysis never touches the network through this, except
 * [requestAnalysisHead], which fills the start of a track that has not been played yet.
 */
@UnstableApi
class AutomixAudioCache(
    context: Context,
    /** The YouTube chain playback reads through, so a head lands where playback will find it. */
    private val recent: CacheDataSource.Factory,
) {
    private val app = context.applicationContext

    data class Rendition(val key: String, val contentLength: Long, val cachedPrefix: Long) {
        val isComplete: Boolean get() = contentLength > 0 && cachedPrefix >= contentLength
    }

    private fun caches(): List<Cache> = listOf(AudioCache.cache(app), DownloadCenter.cache(app))

    /** Every copy of [uri]'s track on disk, smallest first. A capped stream is its own copy. */
    fun renditionsOf(uri: Uri): List<Rendition> {
        val base = baseKey(uri) ?: return emptyList()
        val songDownload = YouTubeUris.videoOf(uri)?.let { YouTubeUris.songDownloadKey(it.id, null) }
        // A picked video downloaded for its song is kept under a name of its own.
        val pickDownload = uri.getQueryParameter(`in`.melo.playback.PickedPlayback.PICKED_FOR)?.let { song ->
            uri.lastPathSegment?.let { `in`.melo.playback.PickFiles.videoKey(song, it, null) }
        }
        return (keysFor(base) + songDownload?.let(::keysFor).orEmpty() + pickDownload?.let(::keysFor).orEmpty()).distinct().mapNotNull { (cache, key) -> renditionFor(cache, key) }.sortedBy { it.contentLength }
    }

    /** The key the full-quality copy of [uri] is cached under. */
    fun cacheKeyOf(uri: Uri): String = baseKey(uri) ?: uri.toString()

    fun renditionDataSource(uri: Uri, rendition: Rendition): MediaDataSource {
        val cache = caches().firstOrNull { rendition.key in it.keys } ?: AudioCache.cache(app)
        return CacheMediaDataSource(
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(NoUpstream)
                .setCacheKeyFactory { rendition.key }
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource(),
            uri,
        )
    }

    private val headsInFlight = ConcurrentHashMap.newKeySet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Fetches the start of [uri]'s track into the recent cache, once at a time per track. */
    fun requestAnalysisHead(uri: Uri) {
        val trackId = YouTubeUris.trackId(uri) ?: return
        if (!headsInFlight.add(trackId)) return
        scope.launch {
            try {
                // A video plays as its song, so the song is what there is to measure.
                SongFirst.find(uri, SongFirst.PATIENT_MS)
                val playedId = SongFirst.playedId(app, uri) ?: return@launch
                val base = YouTubeUris.cacheKey(playedId)
                val plain = withoutOpusMarker(if (SongFirst.isWanted(uri)) YouTubeUris.withCeiling(YouTubeUris.playing(uri, playedId), null) else uri)
                val spec = DataSpec.Builder().setUri(plain).setKey(base).setLength(HEAD_BYTES).build()
                CacheWriter(recent.createDataSource(), spec, null, null).cache()
                renditionKeys.remove(base)
            } catch (error: Throwable) {
                Log.d(TAG, "Analysis head for $trackId failed: ${error.javaClass.simpleName}")
            } finally {
                headsInFlight.remove(trackId)
            }
        }
    }

    /**
     * Drops a copy that is complete on disk but does not decode to its end, so a clean one can be
     * fetched in its place. Nothing writes to a complete entry again, so left there it would stay
     * broken for good. The full copy is only ever removed from the recent-audio cache: a download
     * is the listener's own, and is never touched here.
     */
    fun discardBadRendition(uri: Uri, key: String): Boolean {
        val base = baseKey(uri) ?: return false
        var removed = false
        val from = if (key == base) listOf(AudioCache.cache(app)) else caches()
        from.filter { key in it.keys }.forEach { cache ->
            runCatching { cache.removeResource(key) }.onSuccess { removed = true }
        }
        if (removed) Log.i(TAG, "Discarded undecodable copy $key")
        renditionKeys.remove(base)
        return removed
    }

    private fun baseKey(uri: Uri): String? = SongFirst.playedId(app, uri)?.let { YouTubeUris.cacheKey(it) }

    private fun keysFor(base: String): List<Pair<Cache, String>> {
        val now = SystemClock.elapsedRealtime()
        renditionKeys[base]?.let { (at, keys) -> if (now - at < KEYS_TTL_MS) return keys }
        val keys = caches().flatMap { cache ->
            cache.keys.filter { it == base || it.startsWith("$base-") }.map { cache to it }
        }
        // An empty answer is never remembered: the next look is the one most likely to change.
        if (keys.isNotEmpty()) renditionKeys[base] = now to keys else renditionKeys.remove(base)
        return keys
    }

    private val renditionKeys = ConcurrentHashMap<String, Pair<Long, List<Pair<Cache, String>>>>()

    private fun renditionFor(cache: Cache, key: String): Rendition? {
        val contentLength = ContentMetadata.getContentLength(cache.getContentMetadata(key)).coerceAtLeast(0L)
        val probe = contentLength.takeIf { it > 0 } ?: HEAD_BYTES
        val prefix = cache.getCachedLength(key, 0, probe).coerceAtLeast(0L)
        return if (prefix <= 0L) null else Rendition(key, contentLength, prefix)
    }

    private fun withoutOpusMarker(uri: Uri): Uri {
        if (uri.getQueryParameter(AutomixAnalysisSource.OPUS_QUERY_PARAMETER) == null) return uri
        val builder = uri.buildUpon().clearQuery()
        uri.queryParameterNames.filter { it != AutomixAnalysisSource.OPUS_QUERY_PARAMETER }.forEach { name ->
            uri.getQueryParameters(name).forEach { builder.appendQueryParameter(name, it) }
        }
        return builder.build()
    }

    private object NoUpstream : DataSource.Factory {
        override fun createDataSource(): DataSource = object : DataSource {
            override fun addTransferListener(transferListener: TransferListener) {}
            override fun open(dataSpec: DataSpec): Long =
                throw IOException("AutoMix analysis reads only cached bytes")
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                throw IOException("AutoMix analysis reads only cached bytes")
            override fun getUri(): Uri? = null
            override fun close() {}
        }
    }

    /** A Media3 [DataSource] over cached bytes, as the [MediaDataSource] MediaExtractor reads. */
    private class CacheMediaDataSource(private val dataSource: DataSource, private val uri: Uri) : MediaDataSource() {
        private var isOpen = false
        private var openPosition = -1L

        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (size == 0) return 0
            if (!isOpen || position != openPosition) {
                closeUpstream()
                val available = try {
                    dataSource.open(DataSpec.Builder().setUri(uri).setPosition(position).build())
                } catch (error: IOException) {
                    return -1
                }
                isOpen = true
                openPosition = position
                if (available == 0L) return -1
            }
            val count = try {
                dataSource.read(buffer, offset, size)
            } catch (error: IOException) {
                closeUpstream()
                return -1
            }
            if (count == C.RESULT_END_OF_INPUT) {
                closeUpstream()
                return -1
            }
            openPosition += count
            return count
        }

        override fun getSize(): Long {
            closeUpstream()
            return try {
                dataSource.open(DataSpec(uri))
            } catch (error: IOException) {
                -1L
            } finally {
                closeUpstream()
            }
        }

        override fun close() = closeUpstream()

        private fun closeUpstream() {
            if (isOpen) runCatching { dataSource.close() }
            isOpen = false
            openPosition = -1L
        }
    }

    private companion object {
        const val TAG = "AutomixAudioCache"
        const val HEAD_BYTES = 16L * 1024 * 1024
        const val KEYS_TTL_MS = 5_000L
    }
}
