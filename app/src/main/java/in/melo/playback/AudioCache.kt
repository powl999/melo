/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.sources.SourcePicks
import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.SimpleCache
import `in`.melo.data.AudioIndex
import `in`.melo.data.Music
import `in`.melo.data.audioFileHex
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.youtube.TrackMatcher
import java.io.File
import java.util.TreeSet

/** A track of the recent audio cache, as the settings list shows it. */
data class CachedAudio(val track: Music, val sizeBytes: Long, val expectedBytes: Long, val lastPlayedMs: Long) {
    val isComplete: Boolean get() = expectedBytes > 0 && sizeBytes >= expectedBytes
}

/**
 * Keeps what was recently listened to exactly as the service delivers it: encrypted segments in the
 * app's private storage, read back through the normal native playback path.
 */
@UnstableApi
object AudioCache {
    /** A file's signature changes while its content never does. */
    val keys = CacheKeyFactory { spec: DataSpec ->
        spec.key ?: audioFileHex(spec.uri.path)?.let { "$AUDIO_KEY$it" } ?: spec.uri.toString()
    }
    private var database: DatabaseProvider? = null
    private var cache: SimpleCache? = null
    private var evictor: WholeTrackEvictor? = null

    @Synchronized internal fun database(context: Context): DatabaseProvider =
        database ?: StandaloneDatabaseProvider(context.applicationContext).also { database = it }

    @Synchronized fun cache(context: Context): SimpleCache = cache ?: run {
        val app = context.applicationContext
        val limit = SettingsStore.get(app).settings.value.audioCacheLimitMb * BYTES_PER_MB
        val created = WholeTrackEvictor(limit).also { evictor = it }
        SimpleCache(File(app.noBackupFilesDir, "recent-audio"), created, database(app)).also { cache = it }
    }

    fun setLimit(context: Context, megabytes: Int) {
        val current = cache(context)
        evictor?.limit = megabytes * BYTES_PER_MB
        synchronized(current) { evictor?.trim(current) }
    }

    fun usedBytes(context: Context): Long = cache(context).cacheSpace

    internal fun key(hex: String) = "$AUDIO_KEY$hex"
    internal fun isAudioKey(key: String) = key.startsWith(AUDIO_KEY)

    /** Bytes held for a file, in this cache and among downloads. */
    private fun cachedBytes(context: Context, hex: String, expected: Long): Long {
        val length = if (expected > 0) expected else Long.MAX_VALUE
        val recent = cache(context).getCachedBytes(key(hex), 0, length)
        val kept = DownloadCenter.cache(context).getCachedBytes(key(hex), 0, length)
        return maxOf(recent.coerceAtLeast(0), kept.coerceAtLeast(0))
    }

    internal fun cachedBytesOfFile(context: Context, hex: String): Long = cachedBytes(context, hex, 0)

    /** Bytes of a file among downloads only. */
    internal fun downloadedBytesOfFile(context: Context, hex: String): Long =
        DownloadCenter.cache(context).getCachedBytes(key(hex), 0, Long.MAX_VALUE).coerceAtLeast(0)

    /** True when the whole file can be read back without the service. */
    fun isAvailableOffline(context: Context, trackId: String): Boolean {
        val pick = SourcePicks.inEffect(trackId) ?: return isUsualCopyKept(context, trackId)
        val online = `in`.melo.data.NetworkMonitor.online.value
        // Online a song plays from its pick, so only that copy counts. Offline any copy does.
        DownloadCenter.finished(context, trackId)
            ?.takeIf { PickFiles.mayPlay(it.customCacheKey, it.uri.toString(), trackId, pick, online) }?.let { return true }
        if (pick.videoTrackId?.let { isUsualCopyKept(context, it) } == true) return true
        return !online && isUsualCopyKept(context, trackId)
    }

    /** True when the copy of [trackId] Melo chooses by itself is on the device whole. */
    internal fun isUsualCopyKept(context: Context, trackId: String): Boolean =
        // A finished download counts whatever quality it was kept at; a capped one has no index file.
        DownloadCenter.usualFile(context, trackId) != null || isOwnCopyKept(context, trackId)

    /** True when [trackId]'s own file, at full quality, is on the device whole. */
    internal fun isOwnCopyKept(context: Context, trackId: String): Boolean {
        val file = AudioIndex.get(context).record(trackId)?.file ?: return false
        return isFileComplete(context, file.hex, file.expectedBytes)
    }

    /** True when what [item] plays, a video's song included, can be read back without the service. */
    internal fun isAvailableOffline(context: Context, item: androidx.media3.common.MediaItem): Boolean {
        val uri = item.localConfiguration?.uri
        if (SourcePicks.inEffect(item.mediaId) != null) return isAvailableOffline(context, item.mediaId)
        if (!SongFirst.isWanted(uri) || DownloadCenter.finished(context, item.mediaId) != null) return isAvailableOffline(context, item.mediaId)
        val song = SongFirst.known(uri)
        if (song != null && isAvailableOffline(context, song.id)) return true
        // Offline the video's own copy still plays; online its song is fetched instead.
        val playsVideo = !`in`.melo.data.NetworkMonitor.online.value || TrackMatcher.hasNoSong(item.mediaId)
        return playsVideo && isAvailableOffline(context, item.mediaId)
    }

    /** Check contiguous coverage, not just an aggregate byte count that might hide a hole. */
    internal fun isFileComplete(context: Context, hex: String, expected: Long): Boolean = expected > 0 &&
        (cache(context).isCached(key(hex), 0, expected) || DownloadCenter.cache(context).isCached(key(hex), 0, expected))

    /** Every track with audio in this cache, most recently listened to first. */
    fun entries(context: Context): List<CachedAudio> {
        val current = cache(context)
        val keys = current.keys
        return AudioIndex.get(context).all().mapNotNull { record ->
            record.file?.let { file ->
                val size = current.getCachedBytes(key(file.hex), 0, if (file.expectedBytes > 0) file.expectedBytes else Long.MAX_VALUE)
                if (size > 0) return@mapNotNull CachedAudio(record.track, size, file.expectedBytes, record.lastPlayedMs)
            }
            // A stream played at Low or Normal is a capped file with no index entry of its own.
            val capped = cappedKeys(keys, record.track.id)
                .map { it to current.getCachedBytes(it, 0, Long.MAX_VALUE).coerceAtLeast(0) }
                .maxByOrNull { it.second }?.takeIf { it.second > 0 } ?: return@mapNotNull null
            val expected = androidx.media3.datasource.cache.ContentMetadata.getContentLength(current.getContentMetadata(capped.first))
            CachedAudio(record.track, capped.second, expected.coerceAtLeast(0), record.lastPlayedMs)
        }.sortedByDescending(CachedAudio::lastPlayedMs)
    }

    fun remove(context: Context, trackIds: Collection<String>) {
        val index = AudioIndex.get(context)
        val current = cache(context)
        val keys = current.keys
        trackIds.forEach { id ->
            index.record(id)?.file?.let { current.removeResource(key(it.hex)) }
            cappedKeys(keys, id).forEach(current::removeResource)
            index.forget(id)
        }
        index.flush()
    }

    /** The capped copies of a track: [YouTubeUris.cacheKey] names each after the full file and its ceiling. */
    internal fun cappedKeys(keys: Collection<String>, trackId: String): List<String> {
        if (!trackId.startsWith("ytm:") && !trackId.startsWith("spotify:")) return emptyList()
        val prefix = YouTubeUris.cacheKey(trackId) + "-"
        return keys.filter { it.startsWith(prefix) }
    }

    fun clear(context: Context) = remove(context, entries(context).map { it.track.id })

    private const val AUDIO_KEY = "audio:"
    private const val BYTES_PER_MB = 1024L * 1024
}

/** Chooses write-through or read-only recent-cache playback for each new source. */
@UnstableApi
internal class RecentAudioDataSourceFactory(
    context: Context,
    private val writable: DataSource.Factory,
    private val readOnly: DataSource.Factory,
) : DataSource.Factory {
    private val settings = SettingsStore.get(context.applicationContext)

    override fun createDataSource(): DataSource =
        if (settings.settings.value.cachePlayedTracks) writable.createDataSource() else readOnly.createDataSource()
}

/**
 * Least recently used first, one whole track at a time: half a track is of no use without network,
 * while the size setting can be changed at any moment.
 */
@UnstableApi
private class WholeTrackEvictor(@Volatile var limit: Long) : CacheEvictor {
    private val spans = TreeSet<CacheSpan> { first, second ->
        val byTime = first.lastTouchTimestamp.compareTo(second.lastTouchTimestamp)
        if (byTime != 0) byTime else first.compareTo(second)
    }
    private var size = 0L

    override fun requiresCacheSpanTouches() = true
    override fun onCacheInitialized() = Unit
    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        if (length != androidx.media3.common.C.LENGTH_UNSET.toLong()) evict(cache, length, key)
    }
    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        spans.add(span)
        size += span.length
        evict(cache, 0, span.key)
    }
    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        spans.remove(span)
        size -= span.length
    }
    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        onSpanRemoved(cache, oldSpan)
        onSpanAdded(cache, newSpan)
    }
    fun trim(cache: Cache) = evict(cache, 0, null)
    private fun evict(cache: Cache, required: Long, writing: String?) {
        while (size + required > limit) {
            // The track being written would otherwise evict itself, however long it is.
            val oldest = spans.firstOrNull { it.key != writing } ?: return
            cache.getCachedSpans(oldest.key).toList().forEach(cache::removeSpan)
            if (oldest in spans) spans.remove(oldest)
        }
    }
}
