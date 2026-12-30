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
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.sources.SourcePick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Plays a copy to listen to before it is picked, on a player of its own: the queue is not touched. Main thread only. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class SourcePreview(context: Context, private val scope: CoroutineScope) {
    enum class Phase { LOADING, PLAYING, FAILED }
    data class State(val pick: SourcePick, val phase: Phase)

    private val app = context.applicationContext
    private val mutable = MutableStateFlow<State?>(null)
    val state = mutable.asStateFlow()
    private var player: ExoPlayer? = null
    private var job: Job? = null

    fun play(pick: SourcePick) {
        stop()
        mutable.value = State(pick, Phase.LOADING)
        job = scope.launch {
            val source = runCatching { sourceOf(pick) }.getOrNull()
            if (source == null) { fail(pick); return@launch }
            player = ExoPlayer.Builder(app).build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
                setHandleAudioBecomingNoisy(true)
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) mutable.value = State(pick, Phase.PLAYING)
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_ENDED) stop() }
                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        // A call, another app or headphones pulled out ends the preview.
                        if (!playWhenReady && reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) stop()
                    }
                    override fun onPlayerError(error: PlaybackException) = fail(pick)
                })
                setMediaSource(source)
                playWhenReady = true
                prepare()
            }
        }
    }

    private suspend fun sourceOf(pick: SourcePick): androidx.media3.exoplayer.source.MediaSource? {
        val item = MediaItem.Builder().setMediaId("preview").setUri(Uri.EMPTY).build()
        if (pick.isYouTube) {
            val video = PickedPlayback.videoItem(app, item, pick) ?: return null
            return ProgressiveMediaSource.Factory(MeloPlaybackService.youTubeCacheChain(app).kept).createMediaSource(video)
        }
        val found = withTimeoutOrNull(OPEN_MS) { withContext(Dispatchers.IO) { AddonResolver.openPick(pick.sourceId, pick.rowId) } } ?: return null
        return AddonStreamSources(app).create(item, found)
    }

    private fun fail(pick: SourcePick) {
        release()
        mutable.value = State(pick, Phase.FAILED)
    }

    fun stop() {
        job?.cancel()
        job = null
        release()
        mutable.value = null
    }

    private fun release() {
        // Cleared first: releasing reports to the listeners, which must not find it again.
        val old = player
        player = null
        old?.release()
    }

    private companion object { const val OPEN_MS = 12_000L }
}
