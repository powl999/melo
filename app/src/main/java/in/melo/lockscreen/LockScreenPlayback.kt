/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import `in`.melo.playback.AutoBridge
import `in`.melo.playback.AutoLibrary
import `in`.melo.playback.CarArtworkProvider
import kotlinx.coroutines.delay

/**
 * The playing service's player and library, lent to the lock screen player while the service runs.
 * Both live in one process, so this works with the app itself swiped away. Main thread only.
 */
internal class LockScreenLink(private val context: Context, val player: Player, private val library: AutoLibrary) {
    fun read(): LockSong? = player.currentMediaItem?.let { item ->
        LockSong(
            id = item.mediaId,
            title = item.mediaMetadata.title?.toString().orEmpty(),
            artist = item.mediaMetadata.artist?.toString().orEmpty(),
            artworkUrl = CarArtworkProvider.sourceOf(item.mediaMetadata.artworkUri),
            durationMs = player.duration.coerceAtLeast(0L),
            playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
            hasNext = player.hasNextMediaItem(),
            liked = library.liked(item),
            shuffle = library.shuffled(),
            repeat = player.repeatMode,
            item = item,
        )
    }

    fun toggle() {
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) return player.pause()
        // play() alone would leave a queue that has run out where it ended.
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        prepare()
        player.play()
    }

    fun next() {
        player.seekToNextMediaItem()
        prepare()
    }

    fun previous() {
        player.seekToPrevious()
        prepare()
    }

    fun seek(positionMs: Long) = player.seekTo(positionMs)
    fun like() = library.toggleLiked(player)
    fun shuffle() = library.toggleShuffled(player)
    fun repeat() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun prepare() {
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }
}

/** The playing song as the lock screen shows it. */
@Immutable
internal data class LockSong(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationMs: Long,
    val playing: Boolean,
    val hasNext: Boolean = true,
    /** Null for a song that cannot be liked. */
    val liked: Boolean? = null,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val item: MediaItem? = null,
)

@Composable
internal fun rememberLockSong(link: LockScreenLink): State<LockSong?> {
    val song = remember(link) { mutableStateOf(link.read()) }
    DisposableEffect(link) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                song.value = link.read()
            }
        }
        link.player.addListener(listener)
        onDispose { link.player.removeListener(listener) }
    }
    // Likes and shuffle are not the player's: their owner says when they change.
    LaunchedEffect(link) { AutoBridge.revision.collect { song.value = link.read() } }
    return song
}

/** Where the song is, followed only while the lock screen player is in front. */
@Composable
internal fun rememberLockPosition(link: LockScreenLink, song: LockSong?): LongState {
    val position = remember(link) { mutableLongStateOf(link.player.currentPosition) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(link, song?.id, song?.playing) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                position.longValue = link.player.currentPosition
                delay(if (song?.playing == true) POSITION_MS else IDLE_POSITION_MS)
            }
        }
    }
    return position
}

private const val POSITION_MS = 500L
/** Paused: only a seek from elsewhere can move it. */
private const val IDLE_POSITION_MS = 2_000L
