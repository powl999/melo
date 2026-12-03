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
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.addons.AddonMatcher
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.addons.AddonUris

/**
 * YouTube Music streams (including matched Spotify tracks) and device files, both
 * progressive. The one addition is add-on streams: a row picked from an add-on, or,
 * with Direct Source Stream on, a YouTube-queued track an add-on holds. A track
 * downloaded from an add-on plays its kept file from the device.
 */
@UnstableApi
internal class MeloMediaSourceFactory(
    context: Context,
    private val files: MediaSource.Factory,
    private val youtube: MediaSource.Factory,
) : MediaSource.Factory {
    private val app = context.applicationContext
    private val addonStreams = AddonStreamSources(app)
    private var policy: LoadErrorHandlingPolicy? = null
    /** Reads downloaded add-on files only: a missing byte is an error, never a request. */
    private val keptAddonFiles by lazy {
        CacheDataSource.Factory().setCache(DownloadCenter.cache(app)).setCacheWriteDataSinkFactory(null)
    }

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory = this
    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory {
        files.setLoadErrorHandlingPolicy(policy); youtube.setLoadErrorHandlingPolicy(policy)
        addonStreams.setLoadErrorHandlingPolicy(policy)
        this.policy = policy
        return this
    }
    override fun getSupportedTypes(): IntArray = intArrayOf(C.CONTENT_TYPE_OTHER)

    override fun createMediaSource(item: MediaItem): MediaSource {
        keptAddonFile(item)?.let { return it }
        val mediaItem = fullCopyIfKept(item)
        val uri = mediaItem.localConfiguration?.uri
        AddonUris.parse(uri)?.let { (addonId, trackId) ->
            return AddonMediaSource(mediaItem, { AddonResolver.streamRow(addonId, trackId) }, addonStreams, fallback = null)
        }
        if (uri?.scheme != YouTubeUris.SCHEME) return files.createMediaSource(mediaItem)
        val key = mediaItem.mediaId
        // An item switched to a better copy while it played reads that copy, already proved;
        // once it is withdrawn the item reads YouTube Music again.
        if (LosslessUpgrade.isMarked(uri)) {
            return AddonMediaSource(mediaItem, { LosslessUpgrade.streamFor(key) }, addonStreams,
                fallback = { youtube.createMediaSource(mediaItem) })
        }
        if (!NetworkMonitor.online.value || !AddonResolver.directStreamActive()) return youtube.createMediaSource(mediaItem)
        return AddonMediaSource(
            mediaItem,
            resolve = {
                // A downloaded track plays from the device: no request, and no add-on quota spent.
                if (isDownloaded(key)) null else AddonResolver.directStream(key, addonTargetOf(mediaItem), lossyFallback = true)
            },
            streams = addonStreams,
            fallback = { youtube.createMediaSource(mediaItem) },
        )
    }

    /**
     * A track asked for at a capped quality still plays its full copy when one is already on the
     * device, downloaded or cached whole: it costs no data and sounds better.
     */
    private fun fullCopyIfKept(item: MediaItem): MediaItem {
        val uri = item.localConfiguration?.uri ?: return item
        if (uri.scheme != YouTubeUris.SCHEME) return item
        // A download plays from the file it was kept as, whatever the streaming quality asks for.
        downloadedRequest(item.mediaId)?.let { request ->
            val key = request.customCacheKey ?: return item
            if (key == item.localConfiguration?.customCacheKey) return item
            return item.buildUpon().setUri(YouTubeUris.withCeiling(uri, YouTubeUris.ceiling(request.uri))).setCustomCacheKey(key).build()
        }
        if (YouTubeUris.ceiling(uri) == null) return item
        val kept = runCatching { AudioCache.isAvailableOffline(app, item.mediaId) }.getOrDefault(false)
        if (!kept) return item
        return item.buildUpon().setUri(YouTubeUris.withCeiling(uri, null))
            .setCustomCacheKey(YouTubeUris.cacheKey(item.mediaId)).build()
    }

    /** A track downloaded from an add-on, read from the device whatever its queue item asks for. */
    private fun keptAddonFile(item: MediaItem): MediaSource? {
        val uri = item.localConfiguration?.uri ?: return null
        if (uri.scheme != YouTubeUris.SCHEME && AddonUris.parse(uri) == null) return null
        val request = downloadedRequest(item.mediaId) ?: return null
        val key = request.customCacheKey?.takeIf(DownloadCenter::isAddonFileKey) ?: return null
        // The key alone finds the file, so the item keeps its own address in the queue.
        val kept = item.buildUpon().setCustomCacheKey(key).build()
        val factory = ProgressiveMediaSource.Factory(keptAddonFiles)
            .setDrmSessionManagerProvider { DrmSessionManager.DRM_UNSUPPORTED }
        policy?.let(factory::setLoadErrorHandlingPolicy)
        return factory.createMediaSource(kept)
    }

    private fun isDownloaded(trackId: String): Boolean = downloadedRequest(trackId) != null

    private fun downloadedRequest(trackId: String) = runCatching {
        DownloadCenter.manager(app).downloadIndex.getDownload(trackId)?.takeIf { it.state == Download.STATE_COMPLETED }?.request
    }.getOrNull()
}

/** What an add-on is asked to find for a queued track: its credits, runtime and album. */
internal fun addonTargetOf(item: MediaItem): AddonMatcher.Target {
    val metadata = item.mediaMetadata
    val match = item.localConfiguration?.uri?.let(YouTubeUris::matchQuery)
    val durationMs = metadata.extras?.getInt("duration")?.takeIf { it > 0 } ?: match?.durationMs ?: 0
    return AddonMatcher.Target(
        title = metadata.title?.toString()?.ifBlank { null } ?: match?.title.orEmpty(),
        artist = metadata.artist?.toString()?.ifBlank { null } ?: match?.artists.orEmpty(),
        durationSec = (durationMs / 1000).takeIf { it > 0 },
        album = metadata.extras?.getString("album")?.ifBlank { null } ?: match?.album?.ifBlank { null },
    )
}
