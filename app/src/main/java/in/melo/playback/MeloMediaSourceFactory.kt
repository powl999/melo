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
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.addons.AddonMatcher
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.sources.SourcePicks
import androidx.media3.exoplayer.offline.DownloadRequest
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

    override fun createMediaSource(item: MediaItem): MediaSource =
        // The listener's own pick comes before every rule below.
        if (SourcePicks.inEffect(item.mediaId) != null) PickedMediaSource(item, app, { openPicked(item, it) }, { usualSource(item) })
        else usualSource(item)

    private fun openPicked(item: MediaItem, copy: PickedCopy): MediaSource = when (copy) {
        is PickedCopy.Stream -> addonStreams.create(item, copy.stream)
        is PickedCopy.Video -> youtube.createMediaSource(copy.item)
        is PickedCopy.Kept -> keptFile(item, copy.request)
    }

    /** The copy Melo chooses by itself. */
    private fun usualSource(item: MediaItem): MediaSource {
        // Offline a file kept from an earlier pick still plays its song.
        DownloadCenter.usualFile(app, item.mediaId)?.takeIf { PickFiles.isPicked(it.customCacheKey) }?.let { return keptFile(item, it) }
        keptAddonFile(item, item.mediaId)?.let { return it }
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
                fallback = { youTubeSource(mediaItem) })
        }
        // A track YouTube Music refused asks the add-ons and JioSaavn first, then YouTube Music again.
        // So does every track while YouTube is turning this connection away, unless it is already on the device.
        val rescued = YouTubeRescue.isMarked(uri) || (`in`.melo.data.youtube.YouTubeBlock.active &&
            AddonResolver.anySource() && !runCatching { AudioCache.isAvailableOffline(app, mediaItem) }.getOrDefault(false))
        if (!NetworkMonitor.online.value || (!rescued && !AddonResolver.directStreamActive())) return youTubeSource(mediaItem)
        return AddonMediaSource(
            mediaItem,
            resolve = {
                // A downloaded track plays from the device: no request, and no add-on quota spent.
                if (isDownloaded(key)) null else AddonResolver.directStream(key, addonTargetFor(mediaItem), lossyFallback = true)
            },
            streams = addonStreams,
            fallback = { youTubeSource(mediaItem) },
        )
    }

    /** [item] from YouTube Music: a music video as its song when it has a certain one, anything else as it is. */
    private fun youTubeSource(item: MediaItem): MediaSource {
        val uri = item.localConfiguration?.uri
        if (uri == null || !SongFirst.isWanted(uri)) {
            // A kept copy of a video's song is read under the song's address.
            SongFirst.heard(item.mediaId, uri?.let(YouTubeUris::trackId))
            return youtube.createMediaSource(item)
        }
        return SongSource(item, ::kept) { song ->
            SongFirst.heard(item.mediaId, song?.id)
            if (song == null) youtube.createMediaSource(fullCopyIfKept(item.buildUpon().setUri(YouTubeUris.playing(uri, item.mediaId)).build()))
            else {
                val songItem = SongFirst.itemOf(item, song)
                keptAddonFile(songItem, song.id) ?: youtube.createMediaSource(fullCopyIfKept(songItem, song.id))
            }
        }
    }

    private fun kept(trackId: String): Boolean = runCatching { AudioCache.isUsualCopyKept(app, trackId) }.getOrDefault(false)

    /**
     * A track asked for at a capped quality still plays its full copy when one is already on the
     * device, downloaded or cached whole: it costs no data and sounds better. [trackId] is the
     * track the item is read as: a video's song is not the item's own.
     */
    private fun fullCopyIfKept(item: MediaItem, trackId: String = item.mediaId): MediaItem {
        val uri = item.localConfiguration?.uri ?: return item
        if (uri.scheme != YouTubeUris.SCHEME) return item
        // A download plays from the file it was kept as, whatever the streaming quality asks for.
        DownloadCenter.usualFile(app, trackId)?.takeUnless { PickFiles.isPicked(it.customCacheKey) }?.let { request ->
            val key = request.customCacheKey ?: return item
            // A video's download holds the video or its song, whichever it was made from.
            val file = request.uri.takeIf { it.scheme == YouTubeUris.SCHEME && it.authority == "track" }?.let(YouTubeUris::trackId)
            if (key == item.localConfiguration?.customCacheKey && !SongFirst.isWanted(uri)) return item
            val address = if (file != null) YouTubeUris.playing(uri, file) else uri
            return item.buildUpon().setUri(YouTubeUris.withCeiling(address, YouTubeUris.ceiling(request.uri))).setCustomCacheKey(key).build()
        }
        if (SongFirst.isWanted(uri) || YouTubeUris.ceiling(uri) == null || !kept(trackId)) return item
        return item.buildUpon().setUri(YouTubeUris.withCeiling(uri, null))
            .setCustomCacheKey(YouTubeUris.cacheKey(trackId)).build()
    }

    /** [trackId] downloaded from an add-on, read from the device whatever its queue item asks for. */
    private fun keptAddonFile(item: MediaItem, trackId: String): MediaSource? {
        val uri = item.localConfiguration?.uri ?: return null
        if (uri.scheme != YouTubeUris.SCHEME && AddonUris.parse(uri) == null) return null
        val request = DownloadCenter.usualFile(app, trackId)?.takeIf { isAddonFileKey(it.customCacheKey) } ?: return null
        return keptFile(item, request)
    }

    /** The finished download [request], read from the device. */
    private fun keptFile(item: MediaItem, request: DownloadRequest): MediaSource {
        val key = request.customCacheKey
        if (!isAddonFileKey(key)) return youtube.createMediaSource(item.buildUpon().setUri(request.uri).setCustomCacheKey(key).build())
        // The key alone finds the file, so the item keeps its own address in the queue.
        val kept = item.buildUpon().setCustomCacheKey(key).build()
        val factory = ProgressiveMediaSource.Factory(keptAddonFiles)
            .setDrmSessionManagerProvider { DrmSessionManager.DRM_UNSUPPORTED }
        policy?.let(factory::setLoadErrorHandlingPolicy)
        return factory.createMediaSource(kept)
    }

    private fun isDownloaded(trackId: String): Boolean = DownloadCenter.usualFile(app, trackId) != null
}

/** [addonTargetOf], once a video's song has been looked for. */
internal suspend fun addonTargetFor(item: MediaItem): AddonMatcher.Target {
    SongFirst.find(item.localConfiguration?.uri)
    return addonTargetOf(item)
}

/** What an add-on is asked to find for a queued track: its credits, runtime and album. */
internal fun addonTargetOf(item: MediaItem): AddonMatcher.Target {
    // A video is asked for as its song: the video's length and title are not the recording's.
    SongFirst.known(item.localConfiguration?.uri)?.let { song ->
        return AddonMatcher.Target(song.title, song.subtitle, (song.durationMs / 1000).takeIf { it > 0 }, song.album.ifBlank { null },
            videoId = `in`.melo.data.muzo.MuzoCatalogue.videoIdOf(song.id))
    }
    val metadata = item.mediaMetadata
    val match = item.localConfiguration?.uri?.let(YouTubeUris::matchQuery)
    val durationMs = metadata.extras?.getInt("duration")?.takeIf { it > 0 } ?: match?.durationMs ?: 0
    return AddonMatcher.Target(
        title = metadata.title?.toString()?.ifBlank { null } ?: match?.title.orEmpty(),
        artist = metadata.artist?.toString()?.ifBlank { null } ?: match?.artists.orEmpty(),
        durationSec = (durationMs / 1000).takeIf { it > 0 },
        album = metadata.extras?.getString("album")?.ifBlank { null } ?: match?.album?.ifBlank { null },
        videoId = `in`.melo.data.muzo.MuzoCatalogue.videoIdOf(item.mediaId),
    )
}
