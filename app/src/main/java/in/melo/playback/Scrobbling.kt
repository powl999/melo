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
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.scrobbling.ListenBrainz
import `in`.melo.data.scrobbling.ScrobbleAccounts
import `in`.melo.data.scrobbling.ScrobbleRetry
import `in`.melo.data.scrobbling.ScrobbleService
import `in`.melo.data.scrobbling.primaryArtist
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Reports listens to every connected scrobbling service.
 *
 * A track counts once it has played for half its length or three minutes, whichever comes
 * first (both adjustable), and only for tracks longer than the minimum. The clock pauses with
 * playback, so skipping around a paused track does not count as listening. A counted listen goes
 * into the durable queue at once; delivery happens there, never on the player's time.
 */
internal class Scrobbling(
    private val context: Context,
    private val player: Player,
    private val scope: CoroutineScope,
) : AutoCloseable {
    private val settings = SettingsStore.get(context)
    private val accounts = ScrobbleAccounts.get(context)

    private var timer: Job? = null
    private var remainingMs = 0L
    private var timerStartedAt = 0L
    private var current: Listen? = null

    private data class Listen(
        val mediaId: String,
        val artist: String,
        val track: String,
        val album: String?,
        val durationSeconds: Int,
        val startedAtSeconds: Long,
        var counted: Boolean = false,
    )

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // A repeat of the same track is a new listen.
            stopTimer()
            current = null
            if (player.isPlaying) begin()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                val listen = current
                if (listen == null || listen.mediaId != player.currentMediaItem?.mediaId) begin() else resume(listen)
            } else {
                pause()
            }
        }

        // The duration is often unknown when the track starts; a timer that could not be set
        // then is set once it is known.
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY && player.isPlaying && current == null) begin()
        }
    }

    fun start() {
        player.addListener(listener)
        if (player.isPlaying) begin()
        // Listens queued while offline or before a restart.
        ScrobbleRetry.flushAsync()
    }

    private fun begin() {
        if (accounts.active().isEmpty()) return
        val item = player.currentMediaItem ?: return
        val meta = item.mediaMetadata
        val title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: return
        val rawArtist = meta.artist?.toString()?.takeIf { it.isNotBlank() } ?: return
        val durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }
            ?: meta.extras?.getInt("duration")?.toLong()?.takeIf { it > 0 } ?: return
        val s = settings.settings.value
        val listen = Listen(
            mediaId = item.mediaId,
            artist = if (s.scrobblePrimaryArtistOnly) rawArtist.primaryArtist() else rawArtist,
            track = title,
            album = meta.extras?.getString("album")?.takeIf { it.isNotBlank() } ?: meta.albumTitle?.toString(),
            durationSeconds = (durationMs / 1000).toInt(),
            // Its start, less what has already played: resuming mid-track still dates it right.
            startedAtSeconds = (System.currentTimeMillis() - player.currentPosition.coerceAtLeast(0)) / 1000,
        )
        current = listen
        if (s.scrobbleNowPlaying) nowPlaying(listen)
        if (listen.durationSeconds <= s.scrobbleMinDuration) return
        val threshold = (listen.durationSeconds * 1000L * s.scrobbleDelayPercent).roundToLong()
        remainingMs = min(threshold, s.scrobbleDelaySeconds * 1000L) - player.currentPosition.coerceAtLeast(0)
        resume(listen)
    }

    private fun resume(listen: Listen) {
        if (listen.counted || listen.durationSeconds <= settings.settings.value.scrobbleMinDuration) return
        timer?.cancel()
        if (remainingMs <= 0) {
            count(listen)
            return
        }
        timerStartedAt = System.currentTimeMillis()
        timer = scope.launch {
            delay(remainingMs)
            remainingMs = 0
            timerStartedAt = 0
            count(listen)
        }
    }

    private fun pause() {
        timer?.cancel()
        timer = null
        if (timerStartedAt != 0L) {
            remainingMs = (remainingMs - (System.currentTimeMillis() - timerStartedAt)).coerceAtLeast(0)
            timerStartedAt = 0L
        }
    }

    private fun stopTimer() {
        timer?.cancel()
        timer = null
        remainingMs = 0
        timerStartedAt = 0
    }

    private fun count(listen: Listen) {
        if (listen.counted) return
        listen.counted = true
        val targets = accounts.active()
        scope.launch(Dispatchers.IO) {
            for (account in targets) {
                try {
                    ScrobbleRetry.submit(account, listen.artist, listen.track, listen.album, listen.durationSeconds, listen.startedAtSeconds)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (failure: Exception) {
                    Log.w(TAG, "could not queue a ${account.service.label} listen: ${failure.javaClass.simpleName}")
                }
            }
        }
    }

    /** Best effort: a missed now-playing is not worth a retry. */
    private fun nowPlaying(listen: Listen) {
        if (settings.settings.value.offlineMode || !NetworkMonitor.online.value) return
        val targets = accounts.active()
        scope.launch(Dispatchers.IO) {
            for (account in targets) {
                runCatching {
                    if (account.service == ScrobbleService.LISTENBRAINZ) {
                        ListenBrainz.submitPlayingNow(account.secret, listen.artist, listen.track, listen.album, listen.durationSeconds * 1000L)
                    } else {
                        account.lastFm()?.updateNowPlaying(account.secret, listen.artist, listen.track, listen.album, listen.durationSeconds)
                    }
                }
            }
        }
    }

    override fun close() {
        player.removeListener(listener)
        stopTimer()
    }

    private companion object {
        const val TAG = "MeloScrobble"
    }
}
