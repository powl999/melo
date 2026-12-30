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
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.source.MediaSource
import `in`.melo.R
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.addons.ResolvedStream
import `in`.melo.data.sources.SourcePick
import `in`.melo.data.sources.SourcePicks
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * How a song plays from the copy its listener picked. The pick is opened as it is: no matching, length
 * or quality rule applies to it, as choosing it was the listener's answer to all of them. When it will
 * not open, the copy Melo would have chosen plays this time, the listener is told, and the pick stays.
 */
internal object PickedPlayback {
    /** On the address of a queue item whose pick changed, so Media3 builds a new source for it. */
    const val MARKER = "pick"
    /** A copy that would not open is left alone this long: enough for both decks to give way at once. */
    const val REST_MS = 45_000L
    /** Two copies this close in length are taken to line up, second for second. */
    private const val SAME_CUT_MS = 5_000L

    enum class Trouble { PLAYING, DOWNLOAD, KEEPS_TO_STREAMING, REPLACE }
    class Notice(val title: String, val trouble: Trouble, val source: String)

    private val mutableNotices = MutableSharedFlow<Notice>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val notices = mutableNotices.asSharedFlow()

    private class Failure(val pick: SourcePick, val at: Long)
    private val failures = ConcurrentHashMap<String, Failure>()
    /** Songs last heard from Melo's own choice although they have a pick, with that pick. */
    private val instead = ConcurrentHashMap<String, SourcePick>()

    fun message(context: Context, notice: Notice): String = when (notice.trouble) {
        Trouble.PLAYING -> context.getString(R.string.source_pick_not_playing, notice.title)
        Trouble.DOWNLOAD -> context.getString(R.string.source_pick_not_downloaded, notice.title)
        Trouble.KEEPS_TO_STREAMING -> context.getString(R.string.source_pick_no_downloads, notice.source, notice.title)
        Trouble.REPLACE -> context.getString(R.string.source_pick_not_replaced, notice.title)
    }

    fun announce(title: String, pick: SourcePick, trouble: Trouble) {
        mutableNotices.tryEmit(Notice(title, trouble, pick.sourceName.ifBlank { pick.sourceId }))
    }

    /** Records that [pick] would not play for [songId]; the listener hears of it once a rest. */
    fun failed(songId: String, title: String, pick: SourcePick) {
        val now = SystemClock.elapsedRealtime()
        val before = failures.put(songId, Failure(pick, now))
        if (before == null || before.pick != pick || now - before.at > REST_MS) announce(title, pick, Trouble.PLAYING)
    }

    fun isResting(songId: String, pick: SourcePick): Boolean =
        failures[songId]?.let { it.pick == pick && SystemClock.elapsedRealtime() - it.at <= REST_MS } == true

    fun answered(songId: String, pick: SourcePick, played: Boolean) {
        if (played) instead.remove(songId) else instead[songId] = pick
    }

    /** Lets a pick be tried again at once, when it was just chosen. */
    fun forget(songId: String) { failures.remove(songId); instead.remove(songId) }

    /** The pick [songId] is heard from; null without one, and while Melo's own choice stands in for it. */
    fun heard(songId: String): SourcePick? = SourcePicks.inEffect(songId)?.takeIf { instead[songId] != it }

    // ── Rules kept free of the player, so they can be tested ─────────────────

    /** [uri] made anew for another copy: the marks of an earlier switch or rescue belong to the old one. */
    fun remarked(uri: String, stamp: Int): String {
        val base = uri.substringBefore('?')
        val kept = uri.substringAfter('?', "").split('&')
            .filter { it.isNotEmpty() && it.substringBefore('=') !in setOf(MARKER, LosslessUpgrade.MARKER, YouTubeRescue.MARKER) }
        return base + "?" + (kept + "$MARKER=$stamp").joinToString("&")
    }

    /** Where a new copy takes over: the same second when both run equally long, the start otherwise. */
    fun startAt(positionMs: Long, playingMs: Long, newMs: Long?): Long =
        if (newMs == null || newMs <= 0 || playingMs <= 0 || abs(newMs - playingMs) <= SAME_CUT_MS) positionMs.coerceAtLeast(0) else 0L

    /** How often a pick that stopped is opened again before Melo's own choice plays. */
    fun reopens(refusedForGood: Boolean, connectionDropped: Boolean): Int = when {
        refusedForGood -> 0
        connectionDropped -> 3
        // An address that ran out is replaced by opening the row again.
        else -> 1
    }

    // ── Addresses ────────────────────────────────────────────────────────────

    /** The address of a picked video, at the quality [item] asks for. */
    fun videoUri(context: Context, item: MediaItem?, pick: SourcePick): Uri {
        val uri = item?.localConfiguration?.uri
        val address = Uri.parse("${YouTubeUris.SCHEME}://track/${pick.rowId}")
        val ceiling = if (YouTubeUris.isYouTube(uri)) YouTubeUris.ceiling(uri!!) else `in`.melo.data.AudioQuality.current(
            context, `in`.melo.data.preferences.SettingsStore.get(context).settings.value,
        ).ceiling
        return YouTubeUris.withCeiling(address, ceiling)
    }

    /**
     * [item] read as the picked video, under the name the caches know that video by. Null for a pick from
     * an add-on. A whole copy on the device is read whatever quality was asked for.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun videoItem(context: Context, item: MediaItem, pick: SourcePick): MediaItem? {
        val video = pick.videoTrackId ?: return null
        // The video downloaded as a song of its own serves as well.
        DownloadCenter.finished(context, video)?.takeIf {
            !PickFiles.isPicked(it.customCacheKey) && PickFiles.holds(it.customCacheKey, it.uri.toString(), video, pick)
        }?.let { return item.buildUpon().setUri(it.uri).setCustomCacheKey(it.customCacheKey).build() }
        val asked = videoUri(context, item, pick)
        val address = if (YouTubeUris.ceiling(asked) != null && AudioCache.isOwnCopyKept(context, video)) YouTubeUris.withCeiling(asked, null) else asked
        return item.buildUpon().setUri(address).setCustomCacheKey(YouTubeUris.cacheKey(video, YouTubeUris.ceiling(address))).build()
    }

    // ── AutoMix ──────────────────────────────────────────────────────────────

    /** On the address of a picked video that is measured, naming the song it was picked for. */
    const val PICKED_FOR = "for"

    /** The name a song's measurements are kept under: another copy has beats and a length of its own. */
    fun analysisId(songId: String): String = analysisId(songId, heard(songId))

    fun analysisId(songId: String, pick: SourcePick?): String = if (pick == null) songId else "$songId#${pick.sourceId}:${pick.rowId}"

    /** What AutoMix measures for [item], or null for a picked add-on row, whose audio it cannot read. */
    fun analysisUri(context: Context, item: MediaItem): Uri? {
        val pick = heard(item.mediaId) ?: return item.localConfiguration?.uri
        if (!pick.isYouTube) return null
        return videoUri(context, item, pick).buildUpon().appendQueryParameter(PICKED_FOR, item.mediaId).build()
    }
}

/** What a pick came to: the file on the device, the video, or an add-on's stream. */
@UnstableApi
internal sealed interface PickedCopy {
    class Kept(val request: DownloadRequest) : PickedCopy
    class Video(val item: MediaItem) : PickedCopy
    class Stream(val stream: ResolvedStream) : PickedCopy
}

/** A song with a pick. It asks for the pick each time it is prepared, and gives way once it is refused. */
@UnstableApi
internal class PickedMediaSource(
    mediaItem: MediaItem,
    private val context: Context,
    private val open: (PickedCopy) -> MediaSource,
    private val usual: () -> MediaSource,
) : DeferredMediaSource<PickedCopy>(mediaItem) {
    /** The pick this play has given up on, so a later prepare does not go back to it mid-song. */
    @Volatile private var gaveUp: SourcePick? = null

    override suspend fun look(): PickedCopy? {
        val id = item.mediaId
        val pick = SourcePicks.inEffect(id) ?: return null
        if (gaveUp == pick) return null
        val found = if (PickedPlayback.isResting(id, pick)) null else find(id, pick)
        PickedPlayback.answered(id, pick, played = found != null)
        if (found == null) {
            gaveUp = pick
            if (!PickedPlayback.isResting(id, pick)) PickedPlayback.failed(id, item.mediaMetadata.title?.toString().orEmpty(), pick)
        }
        return found
    }

    private suspend fun find(id: String, pick: SourcePick): PickedCopy? {
        DownloadCenter.finished(context, id)?.takeIf { PickFiles.holds(it.customCacheKey, it.uri.toString(), id, pick) }
            ?.let { return PickedCopy.Kept(it) }
        val online = NetworkMonitor.online.value
        if (pick.isYouTube) {
            // Offline only a whole copy will do: half a song would stop in the middle.
            if (!online && !AudioCache.isUsualCopyKept(context, checkNotNull(pick.videoTrackId))) return null
            return PickedPlayback.videoItem(context, item, pick)?.let(PickedCopy::Video)
        }
        if (!online) return null
        return withTimeoutOrNull(OPEN_MS) { runCatching { AddonResolver.openPick(pick.sourceId, pick.rowId) }.getOrNull() }?.let(PickedCopy::Stream)
    }

    override fun sourceFor(answer: PickedCopy?): MediaSource {
        val id = item.mediaId
        if (answer is PickedCopy.Stream) AddonPlayback.served[id] = answer.stream else AddonPlayback.served.remove(id)
        SongFirst.heard(id, SourcePicks.of(id)?.videoTrackId.takeIf { answer != null && answer !is PickedCopy.Stream })
        return if (answer == null) usual() else open(answer)
    }

    private companion object { const val OPEN_MS = 12_000L }
}

/** Puts a newly picked copy in place of what plays and of what waits in the queue. Runs on Main. */
@UnstableApi
internal class PickSwitcher(
    private val player: Player,
    private val scope: CoroutineScope,
    private val blending: () -> Boolean,
) : AutoCloseable {
    private var job: Job? = null
    private var stamp = 0

    fun start() {
        job = scope.launch { SourcePicks.changes.collect { id -> apply(id) } }
    }

    private suspend fun apply(id: String) {
        // The switch seeks, and a blend reads a seek as the listener's own.
        withTimeoutOrNull(BLEND_WAIT_MS) { while (blending()) delay(STEP_MS) }
        LosslessUpgrade.withdraw(id)
        AddonPlayback.served.remove(id)
        SongFirst.heard(id, null)
        PickedPlayback.forget(id)
        stamp++
        val current = player.currentMediaItemIndex
        for (index in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(index)
            val uri = item.localConfiguration?.uri ?: continue
            if (item.mediaId != id) continue
            val fresh = item.buildUpon().setUri(PickedPlayback.remarked(uri.toString(), stamp)).build()
            if (index != current) { player.replaceMediaItem(index, fresh); continue }
            val at = player.currentPosition
            val length = SourcePicks.of(id)?.durationSec?.times(1000L) ?: item.mediaMetadata.extras?.getInt("duration")?.toLong()
            val start = PickedPlayback.startAt(at, player.duration, length)
            val waiting = player.playbackState == Player.STATE_IDLE && !player.playWhenReady
            player.replaceMediaItem(index, fresh)
            player.seekTo(index, start)
            if (!waiting) player.prepare()
            Log.i("MeloPick", "the playing song changed source at ${start}ms")
        }
    }

    override fun close() { job?.cancel() }

    private companion object {
        const val BLEND_WAIT_MS = 20_000L
        const val STEP_MS = 200L
    }
}

/** Whether [error] is a lost or slow connection, which says nothing against the copy that was playing. */
@UnstableApi
internal fun isDroppedConnection(error: PlaybackException): Boolean = error.errorCode in setOf(
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_TIMEOUT,
)
