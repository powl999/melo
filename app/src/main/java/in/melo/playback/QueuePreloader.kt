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
import android.net.ConnectivityManager
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.StuckPlayerException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import `in`.melo.data.AudioIndex
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.isLocalTrack
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/** Reads the next queued tracks ahead into the recent cache, from YouTube Music. */
@UnstableApi
internal class QueuePreloader(
    context: Context,
    private val player: Player,
    private val scope: CoroutineScope,
    private val youtubeSources: CacheDataSource.Factory,
) : Player.Listener, AutoCloseable {
    private val app = context.applicationContext
    private val index = AudioIndex.get(app)
    private val settings = SettingsStore.get(app)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private var networkJob: Job? = null
    private var settingsJob: Job? = null
    private var connectionListener: AutoCloseable? = null
    private var job: Job? = null
    private var revision = 0L
    private var describedId: String? = null
    private var closed = false

    fun start() {
        player.addListener(this)
        connectionListener = NetworkMonitor.onConnectionsInvalidated {
            scope.launch { job?.cancel(); job = null; schedule() }
        }
        networkJob = scope.launch {
            NetworkMonitor.online.collect { online ->
                if (online) schedule() else { job?.cancel(); job = null }
            }
        }
        settingsJob = scope.launch {
            settings.settings.collect {
                // Respect Wi-Fi-only immediately, including a fill already in progress.
                job?.cancel(); job = null
                schedule()
            }
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { markPlayed(); schedule() }
    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) schedule()
    }
    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) { markPlayed(); schedule() }
    }

    private fun markPlayed() {
        val item = player.currentMediaItem ?: return
        if (describedId == item.mediaId || !player.isPlaying) return
        describedId = item.mediaId
        val track = musicOf(item).takeUnless(Music::isLocalTrack) ?: return
        scope.launch(Dispatchers.IO) {
            index.describe(track, played = true)
            // The file kept is the song's, so the cache list shows it under the song.
            SongFirst.heardInstead(track.id)?.let { index.describe(it, played = true) }
            // So is a picked video's.
            PickedPlayback.heard(track.id)?.asVideo()?.let { index.describe(it, played = true) }
        }
    }

    /** A queue change reprioritizes the next file; it never abandons the one being completed. */
    private fun schedule() {
        revision++
        if (closed || !NetworkMonitor.online.value || job?.isActive == true) return
        job = scope.launch {
            delay(SETTLE_MS)
            do {
                val observed = revision
                val s = settings.settings.value
                // Add-on copies play in place of YouTube, so reading YouTube ahead would be wasted data.
                if (!s.preloadUpcomingTracks || `in`.melo.data.addons.AddonResolver.directStreamActive()) return@launch
                // A queue put back from the last session waits unprepared until Play; read nothing for it yet.
                if (player.playbackState == Player.STATE_IDLE && !player.playWhenReady) return@launch
                val current = player.currentMediaItemIndex
                val items = if (current in 0 until player.mediaItemCount) {
                    preloadRange(current, player.mediaItemCount, s.preloadTracks).map { player.getMediaItemAt(it) }
                } else emptyList()
                // Read ahead here or by AutoMix's analysis, a coming track is listed in the cache by name.
                val coming = items.drop(1).map(::musicOf).filterNot(Music::isLocalTrack)
                withContext(Dispatchers.IO) { coming.forEach(index::describeIfUnnamed) }
                fillYouTube(items.drop(1).filter(::readsYouTube).take(MAX_YOUTUBE_AHEAD), s)
                withContext(Dispatchers.IO) { index.flush() }
            } while (revision != observed && currentCoroutineContext().isActive)
        }
    }

    /** Whether [item] is heard from YouTube: by its pick when it has one, else by its address. */
    private fun readsYouTube(item: MediaItem): Boolean =
        SourcePicks.inEffect(item.mediaId)?.isYouTube ?: YouTubeUris.isYouTube(item.localConfiguration?.uri)

    /** The next YouTube Music tracks of the queue, read ahead into the recent cache. */
    private suspend fun fillYouTube(items: List<MediaItem>, s: `in`.melo.data.preferences.AppSettings) {
        for (item in items) {
            if (!NetworkMonitor.online.value || (!s.preloadOnMobile && connectivity.isActiveNetworkMetered)) return
            val address = item.localConfiguration?.uri ?: continue
            // A video plays as its song, so the song's file is the one to read ahead.
            val pick = SourcePicks.inEffect(item.mediaId)
            val song = if (pick != null) pick.asVideo() else SongFirst.find(address)
            val available = withContext(Dispatchers.IO) {
                song?.let(index::describeIfUnnamed)
                AudioCache.isAvailableOffline(app, item)
            }
            if (available) continue
            val playing = if (pick != null) PickedPlayback.videoItem(app, item, pick) ?: continue else song?.let { SongFirst.itemOf(item, it) } ?: item
            val uri = playing.localConfiguration?.uri ?: continue
            val key = playing.localConfiguration?.customCacheKey ?: YouTubeUris.cacheKey(item.mediaId)
            val spec = DataSpec.Builder().setUri(uri).setKey(key).build()
            val writer = CacheWriter(youtubeSources.createDataSourceForDownloading(), spec, null, null)
            try { withContext(Dispatchers.IO) { runInterruptible { writer.cache() } } }
            catch (cancelled: CancellationException) { throw cancelled }
            // Played from the network when its turn comes; a track that cannot be read ahead is the
            // player's to report, never a reason to stop the app.
            catch (_: Exception) { }
            finally { writer.cancel() }
        }
    }

    override fun close() {
        closed = true
        job?.cancel(); networkJob?.cancel(); settingsJob?.cancel()
        connectionListener?.close()
        player.removeListener(this)
    }

    private companion object {
        const val SETTLE_MS = 1_000L
        /** Read-ahead stays short: anonymous YouTube traffic is rate-limited. */
        const val MAX_YOUTUBE_AHEAD = 2
    }
}

/** Brings playback back by itself when the network does, and moves on to what is on the device without it. */
@UnstableApi
internal class PlaybackRecovery(
    context: Context,
    private val player: Player,
    private val scope: CoroutineScope,
) : Player.Listener, AutoCloseable {
    private val app = context.applicationContext
    private var attempts = 0
    private var lastFailureAt = 0L
    private var retry: Job? = null

    fun start() {
        player.addListener(this)
        scope.launch {
            NetworkMonitor.online.collect { online ->
                if (online && player.playerError != null) { attempts = 0; player.prepare() }
            }
        }
    }

    // READY alone does not reset the count: a track that fails after its clear lead-in becomes READY
    // again at every retry, and would otherwise stop and restart forever.
    override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) { attempts = 0; stuckReopens = 0; pickReopens = 0 }

    override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) skippedInARow = 0 }

    override fun onPlayerError(error: PlaybackException) {
        retry?.cancel()
        // A player that stopped making progress was not refused: it is opened again where it
        // stopped, apart from the network retries, and never handed to another source for it.
        stuckRecovery(error, stuckReopens)?.let { action -> if (player.playWhenReady) { recoverStuck(action); return } }
        if (player.playWhenReady && pickGaveWay(error)) return
        if (player.playWhenReady && rescueElsewhere(error)) return
        // The song in a video's place cannot be played (a region lock, say): the video still can.
        if (player.playWhenReady && permanentYouTubeFailure(error) != null &&
            player.currentMediaItem?.let { SongFirst.giveUpSong(it.mediaId) } == true) {
            retry = scope.launch { if (player.playerError != null) player.prepare() }
            return
        }
        permanentYouTubeFailure(error)?.let { failure -> if (player.playWhenReady) { skipUnplayable(failure); return } }
        // A file that has gone is not a network fault: waiting and asking again cannot bring it back.
        if (player.playWhenReady && isMissingLocalFile(error.errorCode, player.currentMediaItem?.localConfiguration?.uri?.scheme)) {
            skipMissingFile()
            return
        }
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastFailureAt > STABLE_PLAYBACK_MS) attempts = 0
        lastFailureAt = now
        if (AudioOutputPolicy.isDecoderFailure(error) && !AudioOutputPolicy.softwareDecodersOnly) {
            // Retrying the same decoder fails the same way; the software one is slower but dependable.
            AudioOutputPolicy.softwareDecodersOnly = true
            `in`.melo.data.diagnostics.DiagnosticLog.record("decoder", "software decoders after ${error.errorCodeName}")
            `in`.melo.data.CrashReporting.nonFatal("decoder fallback: ${error.errorCodeName}", error)
            if (player.playWhenReady) retry = scope.launch { if (player.playerError != null) player.prepare() }
            return
        }
        if (!player.playWhenReady) return
        if (!NetworkMonitor.online.value) { skipToAvailable(); return }
        if (attempts >= MAX_ATTEMPTS || (!error.isConnectionFailure() && !error.hasTimeout())) return
        attempts++
        retry = scope.launch {
            delay(attempts * RETRY_STEP_MS)
            if (player.playerError != null) player.prepare()
        }
    }

    private var skippedInARow = 0
    private var stuckReopens = 0
    private var pickReopens = 0

    /**
     * A picked copy that stopped is opened again, and past [PickedPlayback.reopens] gives way to the copy
     * Melo chooses by itself. A decoder fault is left to the software decoder first.
     */
    private fun pickGaveWay(error: PlaybackException): Boolean {
        val item = player.currentMediaItem ?: return false
        val pick = PickedPlayback.heard(item.mediaId) ?: return false
        if (AudioOutputPolicy.isDecoderFailure(error) && !AudioOutputPolicy.softwareDecodersOnly) return false
        val online = NetworkMonitor.online.value
        // Offline another copy on the device can carry on; without one the queue moves on as usual.
        if (!online && !AudioCache.isAvailableOffline(app, item.mediaId)) return false
        val allowed = if (online) PickedPlayback.reopens(permanentYouTubeFailure(error) != null, isDroppedConnection(error)) else 0
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        val again = pickReopens < allowed
        if (again) pickReopens++ else PickedPlayback.failed(item.mediaId, item.mediaMetadata.title?.toString().orEmpty(), pick)
        android.util.Log.w("MeloRecovery", "picked copy stopped (${error.errorCodeName}); ${if (again) "opening it again" else "playing the usual one"}")
        val usualMs = item.mediaMetadata.extras?.getInt("duration")?.toLong()
        val start = if (again) position else PickedPlayback.startAt(position, player.duration, usualMs)
        retry = scope.launch {
            if (again) delay(pickReopens * RETRY_STEP_MS)
            if (player.currentMediaItemIndex != index || player.playerError == null) return@launch
            player.seekTo(index, start)
            player.prepare()
        }
        return true
    }

    private fun recoverStuck(action: StuckRecovery) {
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        `in`.melo.data.diagnostics.DiagnosticLog.record("stuck", "${action.name.lowercase()} at ${position / 1000}s")
        if (action == StuckRecovery.Reopen) stuckReopens++
        retry = scope.launch {
            delay(RETRY_STEP_MS)
            if (player.currentMediaItemIndex != index || player.playerError == null || !player.playWhenReady) return@launch
            when (action) {
                StuckRecovery.Reopen -> player.seekTo(index, position)
                // Past its own end, or stuck again at every reopening: the next track plays instead.
                StuckRecovery.Next -> if (player.hasNextMediaItem()) player.seekToNextMediaItem() else return@launch
            }
            player.prepare()
        }
    }

    /**
     * Asks every other source for a track YouTube Music would not play, once per queue item:
     * see [YouTubeRescue]. Not for a decoder fault or while offline, and not when the add-ons
     * were already asked first because Direct Source Stream is on.
     */
    private fun rescueElsewhere(error: PlaybackException): Boolean {
        if (!NetworkMonitor.online.value || AudioOutputPolicy.isDecoderFailure(error)) return false
        val item = player.currentMediaItem ?: return false
        val uri = item.localConfiguration?.uri ?: return false
        if (!YouTubeUris.isYouTube(uri) || LosslessUpgrade.isMarked(uri) || YouTubeRescue.isMarked(uri)) return false
        if (`in`.melo.data.addons.AddonResolver.directStreamActive() || !`in`.melo.data.addons.AddonResolver.anySource()) return false
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        `in`.melo.data.diagnostics.DiagnosticLog.record("rescue", "YouTube refused ${error.errorCodeName}; asking add-ons")
        android.util.Log.i("MeloRecovery", "YouTube refused '${item.mediaMetadata.title}'; asking the add-ons")
        player.replaceMediaItem(index, item.buildUpon().setUri(YouTubeRescue.markedUri(uri.toString())).build())
        player.seekTo(index, position)
        player.prepare()
        return true
    }

    /**
     * Moves past a track YouTube will never play, telling the listener why. Every other listener hears
     * the error first, so a copy that falls back to YouTube is left to do so. A queue of nothing but
     * such tracks stops after [MAX_SKIPS_IN_A_ROW] rather than running through all of it.
     */
    private fun skipUnplayable(failure: `in`.melo.data.youtube.YouTubeFailure) {
        val index = player.currentMediaItemIndex
        val (reason, claimant) = PlaybackSkips.reasonOf(failure)
        val skip = PlaybackSkips.Skip(player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty(), reason, claimant)
        `in`.melo.data.diagnostics.DiagnosticLog.record("skip", "reason=${reason.name.lowercase()} status=${failure.status}")
        // A takedown, a claim or a region lock is the video's own state, not a fault in Melo:
        // only a refusal with no reason Melo recognises is worth a report.
        if (reason == PlaybackSkips.Reason.UNAVAILABLE) {
            `in`.melo.data.CrashReporting.nonFatal("track skipped: ${reason.name.lowercase()}", failure)
        }
        retry = scope.launch {
            delay(SKIP_SETTLE_MS)
            if (player.currentMediaItemIndex != index || player.playerError == null) return@launch
            PlaybackSkips.announce(skip)
            if (++skippedInARow > MAX_SKIPS_IN_A_ROW || !player.hasNextMediaItem()) return@launch
            player.seekToNextMediaItem()
            player.prepare()
        }
    }

    /** Moves past a local track whose file is gone, so the queue carries on instead of stopping on it. */
    private fun skipMissingFile() {
        val index = player.currentMediaItemIndex
        `in`.melo.data.diagnostics.DiagnosticLog.record("skip", "reason=missing_file")
        retry = scope.launch {
            delay(SKIP_SETTLE_MS)
            if (player.currentMediaItemIndex != index || player.playerError == null) return@launch
            if (++skippedInARow > MAX_SKIPS_IN_A_ROW || !player.hasNextMediaItem()) return@launch
            player.seekToNextMediaItem()
            player.prepare()
        }
    }

    private fun skipToAvailable() {
        val current = player.currentMediaItemIndex
        val targets = (current + 1 until player.mediaItemCount).map { it to player.getMediaItemAt(it) }
        retry = scope.launch {
            for ((position, item) in targets) {
                if (player.currentMediaItemIndex != current || NetworkMonitor.online.value) return@launch
                if (YouTubeUris.isYouTube(item.localConfiguration?.uri) &&
                    !withContext(Dispatchers.IO) { AudioCache.isAvailableOffline(app, item) }) continue
                if (player.currentMediaItemIndex != current || player.playerError == null || !player.playWhenReady) return@launch
                player.seekToDefaultPosition(position)
                player.prepare()
                return@launch
            }
        }
    }

    private fun PlaybackException.isConnectionFailure() = errorCode in PlaybackException.ERROR_CODE_IO_UNSPECIFIED..PlaybackException.ERROR_CODE_IO_NO_PERMISSION ||
        errorCode == PlaybackException.ERROR_CODE_TIMEOUT

    private fun Throwable.hasTimeout(): Boolean = generateSequence(this) { it.cause }
        .take(12).any { it is java.util.concurrent.TimeoutException }

    override fun close() {
        retry?.cancel()
        player.removeListener(this)
    }

    private companion object {
        const val MAX_ATTEMPTS = 4
        const val MAX_SKIPS_IN_A_ROW = 10
        const val SKIP_SETTLE_MS = 300L
        const val RETRY_STEP_MS = 1_500L
        const val STABLE_PLAYBACK_MS = 60_000L
    }
}

/** Retries at a steady pace: a lost connection usually comes back within seconds, and fails again just as fast. */
@UnstableApi
internal class ResilientLoadPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        // A track YouTube Music does not have, or refuses to every client, will not appear by retrying.
        if (permanentYouTubeFailure(loadErrorInfo.exception) != null) return C.TIME_UNSET
        // Nor will YouTube's bot check, while another source can be asked instead.
        if (`in`.melo.data.youtube.YouTubeBlock.isBotCheck(loadErrorInfo.exception) &&
            `in`.melo.data.addons.AddonResolver.anySource()) return C.TIME_UNSET
        val base = super.getRetryDelayMsFor(loadErrorInfo)
        return if (base == C.TIME_UNSET) base else minOf(base, MAX_RETRY_DELAY_MS)
    }
    override fun getMinimumLoadableRetryCount(dataType: Int): Int = if (NetworkMonitor.online.value) ONLINE_RETRIES else OFFLINE_RETRIES

    private companion object {
        const val MAX_RETRY_DELAY_MS = 2_000L
        const val ONLINE_RETRIES = 6
        const val OFFLINE_RETRIES = 1
    }
}

private val PERMANENT_YOUTUBE_FAILURES = setOf("NO_MATCH", "NO_AUDIO_FORMAT", "ALL_CLIENTS_EXCLUDED", "UNPLAYABLE", "ERROR", "LOGIN_REQUIRED")

/** The YouTube failure in [error]'s causes that retrying will not change, if there is one. */
internal fun permanentYouTubeFailure(error: Throwable): `in`.melo.data.youtube.YouTubeFailure? =
    generateSequence(error) { it.cause }.take(12)
        .filterIsInstance<`in`.melo.data.youtube.YouTubeFailure>().firstOrNull()
        ?.takeIf { it.status in PERMANENT_YOUTUBE_FAILURES }

/** The extra holding a track's full subtitle; the artist field carries only its artist credit. */
internal const val SUBTITLE = "subtitle"
/** The extras holding [Music.isVideo] and [Music.playAsVideo]. */
internal const val IS_VIDEO = "isVideo"
internal const val PLAY_AS_VIDEO = "playAsVideo"

internal fun musicOf(item: MediaItem) = Music(item.mediaId, item.mediaMetadata.title?.toString().orEmpty(),
    item.mediaMetadata.extras?.getString(SUBTITLE) ?: item.mediaMetadata.artist?.toString().orEmpty(), MusicKind.Track, imageUrl = `in`.melo.playback.CarArtworkProvider.sourceOf(item.mediaMetadata.artworkUri),
    durationMs = item.mediaMetadata.extras?.getInt("duration") ?: 0, artwork = item.mediaMetadata.extras?.getInt("artwork") ?: 0,
    album = item.mediaMetadata.extras?.getString("album").orEmpty(), mediaUri = item.mediaMetadata.extras?.getString("mediaUri"),
    quality = item.mediaMetadata.extras?.getString("quality").orEmpty(),
    isVideo = item.mediaMetadata.extras?.getBoolean(IS_VIDEO) == true, playAsVideo = item.mediaMetadata.extras?.getBoolean(PLAY_AS_VIDEO) == true,
    showId = item.mediaMetadata.extras?.getString(SHOW_ID))

/** The queue length never expands the prefetch window beyond twenty following tracks. */
internal fun preloadRange(current: Int, count: Int, following: Int): IntRange =
    if (current !in 0 until count) IntRange.EMPTY else current..minOf(current + following.coerceIn(0, 20), count - 1)

/** What [PlaybackRecovery] does about a player that stopped because it stopped making progress. */
internal enum class StuckRecovery { Reopen, Next }

/** How often a stuck track is opened again at the same place before the next one plays instead. */
internal const val MAX_STUCK_REOPENS = 3

/**
 * The way back from [error] when the player gave up because playback stopped advancing, or null
 * for any other error. A track still playing past its own length has ended; any other stall is
 * opened again where it stopped, [MAX_STUCK_REOPENS] times, then moves on. A player held back on
 * purpose (by an unsuitable output, say) is left alone.
 */
@UnstableApi
internal fun stuckRecovery(error: PlaybackException, reopened: Int): StuckRecovery? {
    val stuck = generateSequence<Throwable>(error) { it.cause }.take(8)
        .filterIsInstance<StuckPlayerException>().firstOrNull() ?: return null
    return when {
        stuck.stuckType == StuckPlayerException.STUCK_SUPPRESSED -> null
        stuck.stuckType == StuckPlayerException.STUCK_PLAYING_NOT_ENDING -> StuckRecovery.Next
        reopened < MAX_STUCK_REOPENS -> StuckRecovery.Reopen
        else -> StuckRecovery.Next
    }
}

/** Whether [errorCode] on an item with this address [scheme] means a local file that is no longer there. */
internal fun isMissingLocalFile(errorCode: Int, scheme: String?): Boolean =
    errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND && (scheme == "content" || scheme == "file")
