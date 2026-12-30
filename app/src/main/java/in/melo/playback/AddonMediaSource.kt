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
import android.os.Handler
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.CompositeMediaSource
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.ForwardingTimeline
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import `in`.melo.data.addons.AddonClient
import `in`.melo.data.addons.ResolvedStream
import `in`.melo.data.addons.StreamTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** Which queue items are playing from an add-on right now, by media id. */
internal object AddonPlayback {
    val served = ConcurrentHashMap<String, ResolvedStream>()
}

/**
 * Builds the source an add-on answer plays through: a plain file, a DASH manifest
 * or an HLS playlist, read straight from the add-on's host and never cached as
 * the track's YouTube audio. Protected content is refused: no DRM session exists.
 */
@UnstableApi
internal class AddonStreamSources(context: Context) {
    // Through a shared cache, so a copy proved by a silent player is already on the device when the
    // real one switches to it: the switch then costs a decoder start rather than a new download.
    private val http = CacheDataSource.Factory()
        .setCache(AddonAudioCache.cache(context))
        .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(AddonClient.client))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    private val noDrm = { _: MediaItem -> DrmSessionManager.DRM_UNSUPPORTED }
    private var policy: LoadErrorHandlingPolicy? = null

    fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy) { this.policy = policy }

    fun create(original: MediaItem, resolved: ResolvedStream): MediaSource {
        val stream = resolved.stream
        val transport = stream.transport
        val item = original.buildUpon().setUri(Uri.parse(stream.url))
            .setMimeType(
                when (transport) {
                    StreamTransport.Dash -> MimeTypes.APPLICATION_MPD
                    StreamTransport.Hls -> MimeTypes.APPLICATION_M3U8
                    StreamTransport.File -> null
                },
            )
            // Each answer is its own file, keyed by its address: a shared key would mix it with the YouTube copy.
            .setCustomCacheKey(null)
            .build()
        val factory: MediaSource.Factory = when (transport) {
            StreamTransport.Dash -> DashMediaSource.Factory(http)
            StreamTransport.Hls -> HlsMediaSource.Factory(http)
            StreamTransport.File -> ProgressiveMediaSource.Factory(http)
        }
        factory.setDrmSessionManagerProvider(noDrm)
        policy?.let(factory::setLoadErrorHandlingPolicy)
        return factory.createMediaSource(item)
    }
}

/** Add-on audio heard lately, kept apart from the recent-audio cache and cleared by the system when space runs low. */
@UnstableApi
internal object AddonAudioCache {
    private const val LIMIT_BYTES = 300L * 1024 * 1024
    private var cache: SimpleCache? = null

    @Synchronized fun cache(context: Context): SimpleCache = cache ?: run {
        val app = context.applicationContext
        SimpleCache(java.io.File(app.cacheDir, "addon-audio"), LeastRecentlyUsedCacheEvictor(LIMIT_BYTES), AudioCache.database(app))
            .also { cache = it }
    }
}

/**
 * A queue item whose source is only known once something has answered. The lookup runs off the
 * playback thread; meanwhile the item reports no timeline, as any source still preparing does.
 */
@UnstableApi
internal abstract class DeferredMediaSource<T : Any>(protected val item: MediaItem) : CompositeMediaSource<Unit>() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lookup: Job? = null
    private var child: MediaSource? = null
    private var failure: IOException? = null

    /** Asks for the answer, off the playback thread. */
    protected abstract suspend fun look(): T?

    /** The source to play for [answer], on the playback thread; null reports [failureText]. */
    protected abstract fun sourceFor(answer: T?): MediaSource?

    protected open val failureText: String get() = "No stream for ${item.mediaId}"

    override fun getMediaItem(): MediaItem = item

    override fun canUpdateMediaItem(mediaItem: MediaItem): Boolean = false

    override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
        super.prepareSourceInternal(mediaTransferListener)
        val handler = Handler(Util.getCurrentOrMainLooper())
        lookup = scope.launch {
            val answer = runCatching { look() }
                .onFailure { Log.w(TAG, "lookup failed: ${it.message}") }
                .getOrNull()
            val asked = coroutineContext[Job]
            handler.post { attach(asked, answer) }
        }
    }

    private fun attach(asked: Job?, answer: T?) {
        // Released, or released and prepared again, while the lookup was answering.
        if (asked == null || lookup !== asked) return
        val source = sourceFor(answer)
        if (source == null) { failure = IOException(failureText); return }
        child = source
        prepareChildSource(Unit, source)
    }

    override fun maybeThrowSourceInfoRefreshError() {
        failure?.let { throw it }
        super.maybeThrowSourceInfoRefreshError()
    }

    override fun onChildSourceInfoRefreshed(childSourceId: Unit, mediaSource: MediaSource, newTimeline: Timeline) {
        // The child's item carries the address found; the queue keeps seeing its own.
        refreshSourceInfo(OwnItemTimeline(newTimeline, item))
    }

    private class OwnItemTimeline(timeline: Timeline, private val item: MediaItem) : ForwardingTimeline(timeline) {
        override fun getWindow(windowIndex: Int, window: Window, defaultPositionProjectionUs: Long): Window {
            super.getWindow(windowIndex, window, defaultPositionProjectionUs)
            window.mediaItem = item
            return window
        }
    }

    override fun createPeriod(id: MediaSource.MediaPeriodId, allocator: Allocator, startPositionUs: Long): MediaPeriod =
        checkNotNull(child).createPeriod(id, allocator, startPositionUs)

    override fun releasePeriod(mediaPeriod: MediaPeriod) {
        checkNotNull(child).releasePeriod(mediaPeriod)
    }

    override fun releaseSourceInternal() {
        lookup?.cancel()
        lookup = null
        failure = null
        // The answer may expire, so a later prepare asks again.
        child = null
        super.releaseSourceInternal()
    }

    private companion object { const val TAG = "MeloAddons" }
}

/**
 * A queue item an add-on is asked for. [resolve] returning null hands the item to [fallback],
 * which is how a track no add-on holds still plays.
 */
@UnstableApi
internal class AddonMediaSource(
    mediaItem: MediaItem,
    private val resolve: suspend () -> ResolvedStream?,
    private val streams: AddonStreamSources,
    private val fallback: (() -> MediaSource)?,
) : DeferredMediaSource<ResolvedStream>(mediaItem) {
    override suspend fun look(): ResolvedStream? = withTimeoutOrNull(RESOLVE_BUDGET_MS) { resolve() }

    override fun sourceFor(answer: ResolvedStream?): MediaSource? {
        if (answer != null) {
            AddonPlayback.served[item.mediaId] = answer
            return streams.create(item, answer)
        }
        if (fallback != null) AddonPlayback.served.remove(item.mediaId)
        return fallback?.invoke()
    }

    override val failureText: String get() = "No add-on stream for ${item.mediaId}"

    private companion object {
        /** Past this, the add-on is treated as not holding the track and the fallback plays. */
        const val RESOLVE_BUDGET_MS = 12_000L
    }
}
