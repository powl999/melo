/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.model.Song
import `in`.melo.data.model.toMusic
import `in`.melo.data.model.toSong
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.presentation.viewmodel.PlayerViewModel

/** The track sheet, wired for screens outside the player. */
@Composable
fun SongOptionsHost(
    ui: PlayerViewModel,
    navController: NavController,
    selected: Song?,
    context: List<Song>,
    queueName: String,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromDial: (() -> Unit)? = null,
    held: `in`.melo.sharedui.components.HeldItem? = null,
    onDismiss: () -> Unit,
) {
    val song = selected ?: return
    // Opened by a hold on a tile or row: lift it into the menu. A tap on "more" opens the sheet.
    val lifted = remember(selected) { held ?: `in`.melo.sharedui.components.LongPressOrigin.consume() }
    val saved by ui.model.favorites.collectAsStateWithLifecycle()
    val isFavorite = song.id in saved
    SongInfoBottomSheet(
        song = song.copy(isFavorite = isFavorite),
        isFavorite = isFavorite,
        playerViewModel = ui,
        onToggleFavorite = { ui.toggleFavoriteSpecificSong(song) },
        onDismiss = onDismiss,
        onPlaySong = {
            val queue = context.ifEmpty { listOf(song) }
            if (queue.size <= 1) ui.playTrack(song.toMusic()) else ui.playSongs(queue, song, queueName)
        },
        onAddToQueue = { ui.addSongToQueue(song) },
        onAddNextToQueue = { ui.addSongNextToQueue(song) },
        onNavigateToAlbum = { onDismiss(); ui.openAlbumOf(song) },
        onNavigateToArtist = { onDismiss(); ui.openArtistOf(song) },
        onStartRadio = { onDismiss(); ui.startRadio(song.toMusic()) { navController.openMusic(ui, it) } },
        onRemoveFromPlaylist = onRemoveFromPlaylist,
        onRemoveFromDial = onRemoveFromDial,
        held = lifted,
    )
}

/** The long-press menu of any library element: a track menu, or its album/artist/playlist menu. */
@Composable
fun MusicOptionsHost(
    ui: PlayerViewModel,
    navController: NavController,
    selected: Music?,
    onRemoveFromDial: (() -> Unit)? = null,
    /** The tile that was held, to lift into the menu; null opens the sheet. */
    held: `in`.melo.sharedui.components.HeldItem? = null,
    onDismiss: () -> Unit,
) {
    val item = selected ?: return
    val lifted = remember(selected) { held ?: `in`.melo.sharedui.components.LongPressOrigin.consume() }
    if (item.kind == MusicKind.Track) {
        val song = item.toSong()
        SongOptionsHost(ui, navController, song, listOf(song), item.title, null, onRemoveFromDial, lifted, onDismiss)
    } else {
        EntityOptionsSheet(
            item = item,
            playerViewModel = ui,
            onOpen = { navController.openMusic(ui, item) },
            onOpenArtist = { onDismiss(); ui.openArtistOfAlbum(item) },
            onStartRadio = { onDismiss(); ui.startRadio(item) { navController.openMusic(ui, it) } },
            onRemoveFromDial = onRemoveFromDial,
            held = lifted,
            onDismiss = onDismiss,
        )
    }
}
