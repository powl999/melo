/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import `in`.melo.data.canvas.CanvasArtwork
import `in`.melo.data.canvas.CanvasRepository
import `in`.melo.data.model.Song

/**
 * The looping clip some releases publish alongside their cover, for [song], or null: a miss is the
 * normal answer.
 *
 * Keyed on the song's title and artist rather than its id, so another cut of the same song keeps the
 * clip playing instead of blanking back to the still cover and starting it again. A clip only stays
 * while it still answers to what is playing ([CanvasArtwork.matches]).
 *
 * [overCellular] off holds the clips back on a metered connection: a still cover is a few hundred
 * kilobytes once, a clip is a few megabytes, again for every track.
 */
@Composable
internal fun rememberPlayerCanvas(song: Song, enabled: Boolean, overCellular: Boolean, spotifyFirst: Boolean = false): CanvasArtwork? {
    val metered = rememberMeteredConnection()
    val allowed = enabled && (!metered || overCellular)
    var canvas by remember(song.title, song.artist) { mutableStateOf<CanvasArtwork?>(null) }
    LaunchedEffect(song.id, song.album, allowed, spotifyFirst) {
        if (!allowed) {
            canvas = null
            return@LaunchedEffect
        }
        // What is already settled paints at once: a reopened player, or a track coming round again.
        canvas = CanvasRepository.cachedForPlayer(song, spotifyFirst)
            ?: canvas?.takeIf { it.matches(song.title, song.artist, song.album.takeIf(String::isNotBlank)) }
        // Keep what an earlier pass found if this one comes back empty, rather than pulling a
        // playing clip out from under itself.
        canvas = CanvasRepository.canvasFor(song, spotifyFirst) ?: canvas
    }
    return canvas.takeIf { allowed }
}

/** Whether the connection in use is metered, following it as it changes. */
@Composable
private fun rememberMeteredConnection(): Boolean {
    val context = LocalContext.current
    val connectivity = remember(context) { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    var metered by remember(connectivity) { mutableStateOf(connectivity?.isActiveNetworkMetered ?: false) }
    DisposableEffect(connectivity) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            }
        }
        runCatching { connectivity?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { connectivity?.unregisterNetworkCallback(callback) } }
    }
    return metered
}
