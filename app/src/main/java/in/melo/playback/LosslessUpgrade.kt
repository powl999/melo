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
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.addons.ResolvedStream
import `in`.melo.data.addons.StreamFormat
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Switching a playing track from YouTube Music's copy to an add-on's better one.
 *
 * Playback never waits for this: a track starts on whatever answers fast, and the
 * better copy is looked for while it plays. The switch costs a short break in the
 * audio, so every check here leans towards not switching: the copy has to be the
 * same recording (its length within the listener's tolerance of the length the
 * decoder reports, or of the catalogue's when another cut is playing), genuinely better (lossless, or a much higher
 * bitrate), and proved playable by a silent player before it is heard.
 *
 * How the switch reaches the player: the queue item is replaced by the same item
 * with a [MARKER] on its address. The marker makes Media3 build a new source for
 * it, and [MeloMediaSourceFactory] reads the proved copy from [streamFor] instead
 * of asking an add-on again.
 */
internal object LosslessUpgrade {
    const val MARKER = "upgrade"

    /** A lossy copy has to be at least this much better to be worth a break in the audio. */
    const val MIN_GAIN_KBPS = 96
    /** Below this much of the track left, a switch would cost more than it brings. */
    const val MIN_REMAINING_MS = 20_000L
    /** What YouTube Music's Opus usually runs at, when the decoder does not say. */
    const val YOUTUBE_KBPS = 160
    /** A playing length this far from the catalogue's is another cut (a video edit), not the track. */
    const val SEVERE_DRIFT_SEC = 20
    /** Past this much of a wrong cut, the right one waits for the next play instead of starting over. */
    const val START_OVER_WITHIN_MS = 30_000L

    private val mutableSearching = MutableStateFlow<String?>(null)
    /** The track a better copy is being looked for, while that runs. */
    val searching: StateFlow<String?> = mutableSearching.asStateFlow()

    private val mutableOfferable = MutableStateFlow<String?>(null)
    /** The playing track, while it is on YouTube Music's copy and an add-on could do better. */
    val offerable: StateFlow<String?> = mutableOfferable.asStateFlow()

    internal val requests = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Looks for a better copy of [mediaId] now, whatever the setting says: the listener asked. */
    fun askByHand(mediaId: String) {
        requests.tryEmit(mediaId)
    }

    /** The proved copy each switched item plays, read (not taken) at every prepare. */
    private val switched = ConcurrentHashMap<String, ResolvedStream>()

    fun streamFor(mediaId: String): ResolvedStream? = switched[mediaId]

    fun isMarked(uri: Uri?): Boolean = uri?.getQueryParameter(MARKER) != null

    // ── The rules, kept free of the player so they can be tested ─────────────

    /** Whether [candidate] is worth a break in the audio over a copy running at [playingKbps]. */
    fun worthSwapping(candidate: StreamFormat, playingKbps: Int?): Boolean {
        if (candidate.isLossless == true) return true
        val gain = (candidate.kbps ?: return false) - (playingKbps ?: YOUTUBE_KBPS)
        return gain >= MIN_GAIN_KBPS
    }

    /**
     * The lengths a copy may have, in seconds: the catalogue's, and the playing one's when that is
     * near enough to be the same track. A playing length far from the catalogue's is another cut
     * (a video edit), and then only the catalogue's names the recording wanted.
     */
    fun targetLengths(catalogueSec: Int?, playingSec: Int?): Pair<Int?, Int?> = when {
        catalogueSec == null -> playingSec to null
        playingSec == null || abs(catalogueSec - playingSec) > SEVERE_DRIFT_SEC -> catalogueSec to null
        else -> catalogueSec to playingSec
    }

    /** How a copy takes over from what plays. */
    enum class Takeover {
        /** The same cut: it goes on from the same second. */
        InPlace,
        /** The right recording while another cut plays: the seconds do not line up, so it starts over. */
        FromStart,
        /** The right recording, but too far into the other cut to start over: it waits for the next play. */
        NextPlay,
        /** Neither length agrees: another recording. */
        Refused,
    }

    fun takeover(copyMs: Long, playingMs: Long, catalogueSec: Int?, positionMs: Long, slackSec: Int): Takeover {
        val slackMs = slackSec * 1000L
        return when {
            playingMs <= 0 && catalogueSec == null -> Takeover.InPlace
            playingMs > 0 && abs(copyMs - playingMs) <= slackMs -> Takeover.InPlace
            catalogueSec == null || abs(copyMs / 1000 - catalogueSec) > slackSec -> Takeover.Refused
            playingMs <= 0 -> Takeover.InPlace
            positionMs <= START_OVER_WITHIN_MS -> Takeover.FromStart
            else -> Takeover.NextPlay
        }
    }

    fun enoughLeft(positionMs: Long, durationMs: Long): Boolean =
        durationMs <= 0 || durationMs - positionMs >= MIN_REMAINING_MS

    fun markedUri(uri: String): String = if ('?' in uri) "$uri&$MARKER=1" else "$uri?$MARKER=1"

    fun unmarkedUri(uri: String): String =
        uri.replace("&$MARKER=1", "").replace("?$MARKER=1&", "?").replace("?$MARKER=1", "")

    /** A start this near the beginning is a new play, when the item only looks replaced. */
    private const val NEW_PLAY_WITHIN_MS = 3_000L

    /**
     * Whether a transition is a new play of its track, which gets a new look. Tapping a song sets a new
     * queue, which the player reports ([replaced]) like Melo's own exchange of one copy for another; those
     * exchanges are told apart by what the item carries ([ownExchange]), and players rebuilt for another
     * output by the same track going on from where it was.
     */
    fun isNewPlay(replaced: Boolean, ownExchange: Boolean, sameTrack: Boolean, positionMs: Long): Boolean = when {
        !replaced -> true
        ownExchange -> false
        else -> !sameTrack || positionMs <= NEW_PLAY_WITHIN_MS
    }

    /** On an item put back on YouTube Music's copy, so the exchange is not taken for a new play. */
    val PUT_BACK = Any()

    // ── State shared with the player below ───────────────────────────────────

    internal fun setSearching(mediaId: String?) { mutableSearching.value = mediaId }
    internal fun setOfferable(mediaId: String?) { mutableOfferable.value = mediaId }
    internal fun switchTo(mediaId: String, stream: ResolvedStream) { switched[mediaId] = stream }
    internal fun withdraw(mediaId: String) { switched.remove(mediaId) }
}

/**
 * Watches the player and makes the switches [LosslessUpgrade] describes. Lives
 * with the playback service; everything it touches on the player runs on Main.
 */
@UnstableApi
internal class LosslessUpgrader(
    private val context: Context,
    private val player: Player,
    private val scope: CoroutineScope,
    /** The audio format of the deck the session is on. */
    private val audioFormat: () -> androidx.media3.common.Format? = { null },
    /** A crossfade or AutoMix blend is running, which a switch's seek would cut short. */
    private val blending: () -> Boolean = { false },
) : Player.Listener, AutoCloseable {
    private val settings = SettingsStore.get(context)
    private val streams = AddonStreamSources(context)
    private var job: Job? = null
    private var jobFor: String? = null
    private var watch: Job? = null
    /** Tracks that have had their look this play, whatever it found. */
    private val asked = mutableSetOf<String>()
    /** Tracks whose switch broke playback: not switched again this play. */
    private val refused = mutableSetOf<String>()
    /** Copies proved and then not used because the queue moved on, kept for a return. */
    private val shelved = mutableMapOf<String, ResolvedStream>()
    /** How often each switched copy has been opened again after a dropped connection, this play. */
    private val reopened = mutableMapOf<String, Int>()
    private var collector: Job? = null
    /** The track the last transition was to. */
    private var lastId: String? = null

    fun start() {
        player.addListener(this)
        collector = scope.launch { LosslessUpgrade.requests.collect(::askedByHand) }
        scope.launch { settings.settings.collect { updateOffer(); consider() } }
        scope.launch { NetworkMonitor.online.collect { updateOffer(); if (it) consider() } }
        // Moving between Wi-Fi and mobile data changes which quality applies, mid-track included.
        scope.launch { NetworkMonitor.metered.collect { asked.clear(); updateOffer(); consider() } }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val id = mediaItem?.mediaId
        val local = mediaItem?.localConfiguration
        val switched = LosslessUpgrade.isMarked(local?.uri)
        val rescued = YouTubeRescue.isMarked(local?.uri)
        // A new play of a track gets a new look; its switched copy belongs to the old play.
        if (id != null && !switched && LosslessUpgrade.isNewPlay(
                replaced = reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED,
                ownExchange = rescued || local?.tag === LosslessUpgrade.PUT_BACK,
                sameTrack = id == lastId, positionMs = player.currentPosition,
            )) {
            asked -= id; reopened -= id; refused -= id
            // It watched the switched copy of the play before.
            watch?.cancel()
            // The add-on copy of the last play is not what this one plays, unless add-ons are asked first anyway.
            if (!rescued && PickedPlayback.heard(id) == null && !AddonResolver.directStreamActive() && !`in`.melo.data.youtube.YouTubeBlock.active) AddonPlayback.served.remove(id)
        }
        lastId = id
        if (id != jobFor) cancelJob()
        updateOffer()
        consider()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        updateOffer()
        if (isPlaying) consider()
    }

    override fun onPlayerError(error: PlaybackException) {
        val item = player.currentMediaItem ?: return
        if (!LosslessUpgrade.isMarked(item.localConfiguration?.uri)) return
        // A dropped connection, such as a move from Wi-Fi to mobile data, says nothing against the copy:
        // it is opened again where it stopped before giving way to YouTube Music.
        val id = item.mediaId
        val tries = reopened[id] ?: 0
        if (NetworkMonitor.online.value && isDroppedConnection(error) && tries < MAX_REOPENS) {
            reopened[id] = tries + 1
            val at = player.currentPosition
            Log.w(TAG, "switched copy of $id lost its connection (${error.errorCodeName}); opening it again")
            scope.launch {
                delay(REOPEN_STEP_MS * (tries + 1))
                if (player.currentMediaItem?.mediaId != id || player.playerError == null) return@launch
                player.seekTo(at)
                player.prepare()
            }
            return
        }
        val refusal = refusalOf(error)
        Log.w(TAG, "switched copy of ${item.mediaId} failed (${refusal.why}); back to YouTube Music")
        revert(item, player.currentPosition, refusal)
    }

    private fun currentIsYouTubeCopy(): MediaItem? {
        val item = player.currentMediaItem ?: return null
        val uri = item.localConfiguration?.uri
        if (!YouTubeUris.isYouTube(uri) || LosslessUpgrade.isMarked(uri)) return null
        // The listener chose this copy, so nothing is better.
        if (SourcePicks.inEffect(item.mediaId) != null) return null
        // Direct Source Stream already plays this one from an add-on.
        if (AddonPlayback.served.containsKey(item.mediaId)) return null
        return item
    }

    private fun canAsk(): Boolean =
        NetworkMonitor.online.value && (AddonResolver.playbackAddons().isNotEmpty() || AddonResolver.jioSaavnOn())

    private fun updateOffer() {
        val item = currentIsYouTubeCopy()
        LosslessUpgrade.setOfferable(item?.mediaId?.takeIf { canAsk() && it !in refused })
    }

    private fun consider(byHand: Boolean = false) {
        if (!byHand && (!settings.settings.value.losslessUpgrade || !player.isPlaying)) return
        // Only the Lossless rung asks add-ons on its own; the lower rungs are chosen to save data.
        if (!byHand && `in`.melo.data.AudioQuality.current(context, settings.settings.value) !=
            `in`.melo.data.AudioQuality.LOSSLESS) return
        val item = currentIsYouTubeCopy() ?: return
        val id = item.mediaId
        if (!canAsk() || id in refused || (!byHand && id in asked)) return
        if (job?.isActive == true) {
            if (jobFor == id) return
            cancelJob()
        }
        jobFor = id
        job = scope.launch { lookAndSwitch(item, byHand) }
    }

    private fun askedByHand(mediaId: String) {
        if (player.currentMediaItem?.mediaId != mediaId) return
        asked -= mediaId
        refused -= mediaId
        AddonResolver.forgetMiss(mediaId)
        if (jobFor == mediaId && job?.isActive == true) return
        consider(byHand = true)
    }

    private fun cancelJob() {
        job?.cancel()
        job = null
        jobFor = null
        LosslessUpgrade.setSearching(null)
    }

    private suspend fun lookAndSwitch(item: MediaItem, byHand: Boolean) {
        val id = item.mediaId
        LosslessUpgrade.setSearching(id)
        var answered = false
        try {
            // The decoder's length is the one thing here that is measured rather than claimed.
            val playingMs = withTimeoutOrNull(DURATION_SETTLE_MS) {
                while (true) {
                    val ms = player.takeIf { it.currentMediaItem?.mediaId == id }?.duration ?: return@withTimeoutOrNull null
                    if (ms > 0) return@withTimeoutOrNull ms
                    delay(STEP_MS)
                }
                @Suppress("UNREACHABLE_CODE") null
            }
            val playingSec = playingMs?.let { ((it + 500) / 1000).toInt() }
            val slack = AddonResolver.lengthToleranceSec()
            val target = addonTargetOf(item).let {
                val (wanted, also) = LosslessUpgrade.targetLengths(it.durationSec, playingSec)
                it.copy(durationSec = wanted, playingSec = also)
            }
            val playingKbps = audioFormat()?.bitrate?.takeIf { it > 0 }?.let { it / 1000 }

            suspend fun prove(copy: ResolvedStream): CopyTrial<Proof> {
                if (!LosslessUpgrade.worthSwapping(copy.format, playingKbps)) {
                    Log.d(TAG, "'${target.title}': ${copy.format.summary} is not worth a switch over ${playingKbps ?: "~${LosslessUpgrade.YOUTUBE_KBPS}"} kbps")
                    return CopyTrial.Enough
                }
                val at = player.currentPosition
                // What the row states decides early; the audition measures the file itself.
                when (copy.durationSec?.let { LosslessUpgrade.takeover(it * 1000L, playingMs ?: 0L, target.durationSec, at, slack) }) {
                    LosslessUpgrade.Takeover.Refused -> {
                        Log.d(TAG, "'${target.title}': copy runs ${copy.durationSec}s against ${target.durationSec}s, outside ±${slack}s")
                        return CopyTrial.Refused(CopyRefusal("another length"))
                    }
                    LosslessUpgrade.Takeover.NextPlay -> { keepForNextPlay(id, copy, target.title); return CopyTrial.Enough }
                    else -> Unit
                }
                if (!LosslessUpgrade.enoughLeft(at, player.duration)) {
                    Log.d(TAG, "'${target.title}': too little of the track left to switch")
                    return CopyTrial.Enough
                }
                return audition(item, copy, at, playingMs ?: 0L, target.durationSec, slack)
            }
            val (found, proved) = CopyTrials.run(
                first = shelved.remove(id),
                find = {
                    withContext(Dispatchers.IO) { AddonResolver.directStream(id, target, lossyFallback = true, lengthCheckedLater = true) }
                        .also { if (it == null) Log.d(TAG, "no add-on copy of '${target.title}' to switch to") }
                },
                prove = { answered = true; prove(it) },
                renew = { copy ->
                    Log.d(TAG, "'${target.title}': asking ${copy.addonName} for a new link")
                    withContext(Dispatchers.IO) { AddonResolver.renewed(id, copy, target) }
                },
                reject = { copy, refusal ->
                    Log.d(TAG, "'${target.title}': ${copy.addonName}'s row is left alone for a while (${refusal.why})")
                    AddonResolver.reject(id, copy, refusal.status, refusal.passing, refusal.retryAfterMs)
                },
                stillWanted = { NetworkMonitor.online.value && player.currentMediaItem?.mediaId == id },
            ).also { answered = true } ?: return
            if (proved.takeover == LosslessUpgrade.Takeover.NextPlay) { keepForNextPlay(id, found, target.title); return }
            // The switch seeks, and a blend reads a seek as the listener's own: the tail of the
            // track being left would be cut off mid-fade. It waits for the blend to finish.
            if (blending()) {
                Log.d(TAG, "'${target.title}': proved during a transition; switching once it ends")
                withTimeoutOrNull(BLEND_WAIT_MS) { while (blending()) delay(STEP_MS) }
                if (blending()) return
            }
            // The queue may have moved on while the copy was proved.
            val now = player.currentMediaItem
            if (now?.mediaId != id || LosslessUpgrade.isMarked(now.localConfiguration?.uri)) {
                shelved[id] = found
                Log.d(TAG, "'${target.title}': proved, but the queue moved on; kept for a return")
                return
            }
            if (!LosslessUpgrade.enoughLeft(player.currentPosition, player.duration)) return
            if (proved.takeover == LosslessUpgrade.Takeover.FromStart && player.currentPosition > LosslessUpgrade.START_OVER_WITHIN_MS) {
                keepForNextPlay(id, found, target.title)
                return
            }
            switch(now, found, slack, proved)
        } finally {
            // A look cut short by the queue moving on learned nothing; only an answer counts.
            if (answered) asked += id
            if (LosslessUpgrade.searching.value == id) LosslessUpgrade.setSearching(null)
            updateOffer()
        }
    }

    /** The right recording found while another cut plays, too late to start it over: used at once next time. */
    private fun keepForNextPlay(id: String, found: ResolvedStream, title: String) {
        shelved[id] = found
        Log.d(TAG, "'$title': another cut is playing and is too far in to start over; the copy is kept for the next play")
    }

    /** A copy that proved itself: its measured length, how it takes over and how far it is buffered. */
    private class Proof(val lengthMs: Long, val takeover: LosslessUpgrade.Takeover, val bufferedTo: Long)

    /**
     * Plays the copy silently from [at] until it has proved itself: it opens, its
     * length agrees, a lossless promise decodes as lossless, and it buffers ahead.
     * Refused when it failed any of that.
     */
    private suspend fun audition(item: MediaItem, stream: ResolvedStream, at: Long, playingMs: Long, catalogueSec: Int?, slackSec: Int): CopyTrial<Proof> {
        var startsOver = false
        val started = android.os.SystemClock.elapsedRealtime()
        val audition = ExoPlayer.Builder(context).build().apply {
            volume = 0f
            playWhenReady = false
            setMediaSource(streams.create(item, stream))
            seekTo(at)
            prepare()
        }
        try {
            fun refused(why: String) = CopyTrial.Refused(CopyRefusal(why))
            return withTimeoutOrNull<CopyTrial<Proof>?>(AUDITION_MS) {
                while (true) {
                    audition.playerError?.let {
                        val refusal = refusalOf(it)
                        Log.w(TAG, "copy from ${stream.addonName} refused before it was heard: ${refusal.why}")
                        return@withTimeoutOrNull CopyTrial.Refused(refusal)
                    }
                    if (audition.playbackState == Player.STATE_ENDED) return@withTimeoutOrNull refused("over before it was heard")
                    val length = audition.duration
                    if (audition.playbackState == Player.STATE_READY && length > 0) {
                        val takeover = if (startsOver) LosslessUpgrade.Takeover.FromStart
                            else LosslessUpgrade.takeover(length, playingMs, catalogueSec, player.currentPosition, slackSec)
                        if (takeover == LosslessUpgrade.Takeover.Refused) {
                            Log.w(TAG, "copy from ${stream.addonName} runs ${length}ms against ${playingMs}ms; refused")
                            return@withTimeoutOrNull refused("another length")
                        }
                        if (takeover == LosslessUpgrade.Takeover.NextPlay) return@withTimeoutOrNull CopyTrial.Proved(Proof(length, takeover, 0L))
                        if (takeover == LosslessUpgrade.Takeover.FromStart && !startsOver) {
                            startsOver = true
                            audition.seekTo(0L)
                            delay(STEP_MS)
                            continue
                        }
                        val mime = audition.audioFormat?.sampleMimeType
                        if (mime != null && stream.format.isLossless == true && !isLosslessMime(mime)) {
                            Log.w(TAG, "copy from ${stream.addonName} promised lossless and decoded $mime; refused")
                            return@withTimeoutOrNull refused("not lossless")
                        }
                        val wanted = (if (startsOver) 0L else player.currentPosition) + PREBUFFER_MS
                        if (audition.bufferedPosition >= wanted || audition.bufferedPercentage >= 100) {
                            Log.d(TAG, "copy from ${stream.addonName} proved in ${android.os.SystemClock.elapsedRealtime() - started}ms")
                            return@withTimeoutOrNull CopyTrial.Proved(Proof(length, takeover, audition.bufferedPosition))
                        }
                    }
                    delay(STEP_MS)
                }
                @Suppress("UNREACHABLE_CODE") null
            } ?: CopyTrial.Refused(CopyRefusal("too slow", passing = true)).also {
                Log.d(TAG, "copy from ${stream.addonName} did not prove itself in ${AUDITION_MS / 1000}s")
            }
        } finally {
            withContext(NonCancellable) { audition.release() }
        }
    }

    private fun switch(item: MediaItem, stream: ResolvedStream, slackSec: Int, proof: Proof) {
        val index = player.currentMediaItemIndex
        val original = item.localConfiguration?.uri?.toString() ?: return
        val heardTo = player.currentPosition
        val position = if (proof.takeover == LosslessUpgrade.Takeover.FromStart) 0L else heardTo
        LosslessUpgrade.switchTo(item.mediaId, stream)
        player.replaceMediaItem(index, item.buildUpon().setUri(LosslessUpgrade.markedUri(original)).build())
        player.seekTo(index, position)
        player.prepare()
        Log.i(TAG, "switched '${item.mediaMetadata.title}' to ${stream.addonName} at ${stream.format.summary}, " +
            "at ${position}ms (proved through ${proof.bufferedTo}ms)")
        watchSwitch(item.mediaId, heardTo, proof.lengthMs, slackSec)
    }

    /** The switched copy has to report the length it proved once it plays; otherwise what played before is put back. */
    private fun watchSwitch(mediaId: String, position: Long, provedMs: Long, slackSec: Int) {
        watch?.cancel()
        watch = scope.launch {
            val agreed = withTimeoutOrNull(PROVE_MS) {
                while (true) {
                    if (player.currentMediaItem?.mediaId != mediaId) return@withTimeoutOrNull true
                    val now = player.duration
                    if (player.playbackState == Player.STATE_READY && now > 0) {
                        return@withTimeoutOrNull abs(now - provedMs) <= slackSec * 1000L
                    }
                    if (player.playbackState == Player.STATE_ENDED) return@withTimeoutOrNull false
                    delay(STEP_MS)
                }
                @Suppress("UNREACHABLE_CODE") false
            }
            if (agreed == true) return@launch
            val item = player.currentMediaItem?.takeIf { it.mediaId == mediaId } ?: return@launch
            Log.w(TAG, "switched copy of $mediaId reports ${player.duration}ms against ${provedMs}ms; put back")
            revert(item, position, CopyRefusal("another length"))
        }
    }

    private fun revert(item: MediaItem, position: Long, refusal: CopyRefusal) {
        val uri = item.localConfiguration?.uri?.toString() ?: return
        refused += item.mediaId
        LosslessUpgrade.streamFor(item.mediaId)?.let { AddonResolver.reject(item.mediaId, it, refusal.status, refusal.passing, refusal.retryAfterMs) }
        LosslessUpgrade.withdraw(item.mediaId)
        AddonPlayback.served.remove(item.mediaId)
        val index = player.currentMediaItemIndex
        player.replaceMediaItem(index, item.buildUpon().setUri(LosslessUpgrade.unmarkedUri(uri)).setTag(LosslessUpgrade.PUT_BACK).build())
        player.seekTo(index, position)
        player.prepare()
        updateOffer()
    }

    override fun close() {
        cancelJob()
        watch?.cancel()
        collector?.cancel()
        player.removeListener(this)
        LosslessUpgrade.setOfferable(null)
    }

    private companion object {
        const val TAG = "MeloUpgrade"
        const val DURATION_SETTLE_MS = 8_000L
        const val STEP_MS = 200L
        const val AUDITION_MS = 25_000L
        const val PREBUFFER_MS = 12_000L
        const val PROVE_MS = 10_000L
        const val BLEND_WAIT_MS = 20_000L
        const val MAX_REOPENS = 3
        const val REOPEN_STEP_MS = 1_500L
        /** What the player says went wrong, with the status the server answered but never the address. */
        fun refusalOf(error: PlaybackException): CopyRefusal {
            val answer = generateSequence<Throwable>(error) { it.cause }.take(8)
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
                ?: return CopyRefusal(error.errorCodeName, passing = isDroppedConnection(error))
            val wait = answer.headerFields.entries.firstOrNull { it.key.equals("Retry-After", ignoreCase = true) }?.value?.firstOrNull()
            return CopyRefusal("HTTP ${answer.responseCode}", answer.responseCode, wait?.trim()?.toLongOrNull()?.times(1000))
        }

        fun isLosslessMime(mime: String) = mime == MimeTypes.AUDIO_FLAC || mime == MimeTypes.AUDIO_ALAC ||
            mime == MimeTypes.AUDIO_RAW || mime == MimeTypes.AUDIO_WAV
    }
}
