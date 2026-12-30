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
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import `in`.melo.data.lyrics.latin.LatinLyrics
import `in`.melo.data.lyrics.latin.LatinLyricsMode
import `in`.melo.data.model.SyncedLine
import `in`.melo.data.model.toSong
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.lyricsProviderList
import `in`.melo.data.repository.LyricsRepository
import `in`.melo.playback.AutoBridge
import `in`.melo.playback.musicOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** A song's timed lines, and how far the user has shifted them for it. */
@Immutable
internal data class LockLines(val songId: String, val lines: List<SyncedLine>, val offsetMs: Long = 0L) {
    fun indexAt(positionMs: Long): Int = lines.indexOfLast { it.time <= positionMs + offsetMs }

    /** How long the line at [positionMs] still has, kept short enough to notice a seek. */
    fun waitAt(positionMs: Long, speed: Float): Long {
        val next = lines.getOrNull(indexAt(positionMs) + 1)?.time ?: return MAX_WAIT_MS
        return ((next - positionMs - offsetMs) / speed.coerceAtLeast(0.1f)).toLong().coerceIn(MIN_WAIT_MS, MAX_WAIT_MS)
    }

    private companion object {
        const val MIN_WAIT_MS = 40L
        const val MAX_WAIT_MS = 1_000L
    }
}

/** The song's timed lyrics, saved or fetched the way the lyrics screen does; null when it has none. */
@Composable
internal fun rememberLockLines(song: LockSong?, settings: AppSettings): LockLines? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var lines by remember(song?.id) { mutableStateOf<LockLines?>(null) }
    LaunchedEffect(song?.id, settings.lyricsProviders, settings.lyricsLatin) {
        // Asked for only once somebody is looking: songs that pass in a pocket fetch nothing.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (song != null && lines == null) lines = loadLines(context.applicationContext, song, settings)
        }
    }
    return lines
}

private suspend fun loadLines(context: Context, song: LockSong, settings: AppSettings): LockLines? = try {
    val repository = LyricsRepository(context)
    val found = repository.cached(song.id) ?: song.item?.let {
        repository.find(musicOf(it).toSong(), AutoBridge.lyricsSource?.invoke(), settings.lyricsProviderList())
    }
    found?.let { LatinLyrics.shown(it, LatinLyricsMode.of(settings.lyricsLatin)) }?.synced?.takeIf { it.isNotEmpty() }?.let {
        val shift = context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE).getInt("lyrics_offset_${song.id}", 0)
        LockLines(song.id, it, shift.toLong())
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Log.w("LockScreen", "lyrics failed", error)
    null
}

/** The line being sung. It wakes at each line rather than on every frame. */
@Composable
internal fun rememberLockLine(link: LockScreenLink, song: LockSong?, lines: LockLines?): Int {
    var index by remember(lines) { mutableIntStateOf(lines?.indexAt(link.player.currentPosition) ?: -1) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(link, lines, song?.playing) {
        if (lines == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val position = link.player.currentPosition
                index = lines.indexAt(position)
                delay(if (song?.playing == true) lines.waitAt(position, link.player.playbackParameters.speed) else 1_000L)
            }
        }
    }
    return index
}
