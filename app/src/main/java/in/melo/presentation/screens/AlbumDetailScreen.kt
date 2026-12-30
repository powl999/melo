/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop
import androidx.compose.foundation.layout.size
import `in`.melo.ui.glass.pressShade
import `in`.melo.ui.glass.pressSink
import `in`.melo.ui.glass.rememberPressDent
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.data.source
import `in`.melo.presentation.utils.shareMusic
import `in`.melo.presentation.utils.spotifyShareUrl
import androidx.compose.foundation.layout.FlowRow
import `in`.melo.ui.theme.MeloStatusBarStyle
import `in`.melo.utils.formatSongCount
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImagePainter
import coil.size.Size
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.data.Music
import `in`.melo.data.model.toMusic
import `in`.melo.data.model.toSong
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import `in`.melo.sharedui.components.ShelfRow
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.MeloIconButton
import `in`.melo.presentation.components.SongOptionsHost
import `in`.melo.presentation.components.subcomps.EnhancedSongListItem
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.ui.theme.LocalMeloDarkTheme
import `in`.melo.utils.shapes.RoundedStarShape
import androidx.compose.foundation.lazy.itemsIndexed
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.data.model.Album
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.presentation.components.MeloSpinner


@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumDetailScreen(
    model: MeloModel,
    navController: NavHostController,
    albumId: Long,
) {
    val ui = model.ui
    val playerViewModel = ui
    val item = remember(albumId) { ui.entity(albumId) }
    if (item == null) {
        LaunchedEffect(Unit) { navController.popBackStack() }
        return
    }
    val details by model.details.collectAsStateWithLifecycle()
    val pins by model.pins.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    val stablePlayerState by ui.stablePlayerState.collectAsStateWithLifecycle()
    LaunchedEffect(item.id) { model.loadDetail(item) }
    val detail = details[item.id]
    val current = detail?.content?.item ?: item
    var moreBy by remember(albumId) { mutableStateOf<Pair<Music, List<Music>>?>(null) }
    var optionsFor by remember { mutableStateOf<Music?>(null) }
    var selectedSong by remember { mutableStateOf<Song?>(null) }
    val songs = remember(detail?.content?.tracks, saved) {
        detail?.content?.tracks.orEmpty().map { it.toSong(it.id in saved) }
    }
    val listState = rememberLazyListState()
    val entrance = rememberEntranceRun(listState)
    val context = androidx.compose.ui.platform.LocalContext.current
    // YouTube Music albums cannot be saved to Spotify or seed a Spotify radio.
    val spotifyAlbum = current.source == `in`.melo.data.MusicSource.Spotify
    val isSaved = current.id in saved
    val isPinned = pins.any { it.id == current.id }
    val download = downloadAction(ui, current)
    val saveToMusic = musicFolderAction(ui, current)
    val menuActions = buildList {
        add(download)
        saveToMusic?.let(::add)
        if (spotifyAlbum) add(ActionSpec(`in`.melo.data.preferences.DetailAction.SAVE,
            if (isSaved) MeloIcons.Favorite else MeloIcons.FavoriteBorder,
            stringResource(if (isSaved) R.string.saved_remove else R.string.saved_add), { model.toggleFavorite(current) }, selected = isSaved))
        add(ActionSpec(`in`.melo.data.preferences.DetailAction.PIN,
            if (isPinned) MeloIcons.PushPinFill else MeloIcons.PushPin,
            stringResource(if (isPinned) R.string.pin_remove else R.string.pin_add_home), { ui.togglePin(current) }, selected = isPinned))
        if (spotifyAlbum) add(ActionSpec(`in`.melo.data.preferences.DetailAction.RADIO, MeloIcons.Radio, stringResource(R.string.radio_related),
            { ui.startRadio(current) { navController.openMusic(ui, it) } }))
        if (current.spotifyShareUrl() != null) add(ActionSpec(`in`.melo.data.preferences.DetailAction.SHARE, MeloIcons.Share,
            stringResource(R.string.share_item, current.title), { context.shareMusic(current) }))
    }
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val apple = `in`.melo.ui.theme.isAppleDesign()
    // The Apple, Google and Neo-Brutalist looks keep the star in the bar, beside the menu.
    val star: (@Composable () -> Unit)? = if (spotifyAlbum) ({
        GlassCircleButton(
            icon = if (isSaved) MeloIcons.Star else MeloIcons.StarBorder,
            contentDescription = stringResource(if (isSaved) R.string.saved_remove else R.string.saved_add),
            onClick = { model.toggleFavorite(current) },
            size = 50.dp,
            iconSize = 24.dp,
        )
    }) else null
    CollectionDetailLayout(current, detail?.content?.total ?: songs.size, ui, navController, listState,
        trailing = {
            if (google || brutal || star == null) { if (google || brutal) star?.invoke(); DetailMoreMenu(`in`.melo.data.preferences.DetailPage.ALBUM, menuActions, ui) }
            else androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (apple) star()
                DetailMoreMenu(`in`.melo.data.preferences.DetailPage.ALBUM, menuActions, ui)
            }
        },
        runtime = remember(detail?.content) { `in`.melo.utils.listLength(detail?.content?.tracks.orEmpty().map(Music::durationMs), detail?.content?.total ?: 0) },
        plain = if (detail?.content == null || !current.imageUrl.isNullOrBlank()) null else remember { PlainHead(MeloIcons.Album) },
        labels = remember(songs.size) { `in`.melo.presentation.components.ScrollLabels(songs.size) }) {
        item(key = "album_actions") {
          Column(Modifier.pageEntrance(0, entrance)) {
            // Play loads the tracks itself, so it waits only on an album that came back empty.
            if (apple) PlainHeadControls({ ui.playItem(current) }, { ui.shuffleItem(current) }, detail?.content == null || songs.isNotEmpty(), null)
            else DetailPlayRow(onPlay = { ui.playItem(current) }, onShuffle = { ui.shuffleItem(current) },
                enabled = detail?.content == null || songs.isNotEmpty(),
                trailing = star.takeIf { !google && !brutal })
            `in`.melo.presentation.components.CollectionDownloadProgress(ui, current)
          }
        }
        if (google && detail?.error != null) item {
            `in`.melo.presentation.material.GoogleStateView(MeloIcons.Album, detail.error, action = stringResource(R.string.melo_retry), isError = true) { model.loadDetail(item, refresh = true) }
        }
        if (brutal && detail?.error != null) item {
            `in`.melo.presentation.brutal.BrutalStateView(MeloIcons.Album, detail.error, action = stringResource(R.string.melo_retry)) { model.loadDetail(item, refresh = true) }
        }
        if (!google && !brutal && detail?.error != null) item { Text(detail.error, color = MaterialTheme.colorScheme.error) }
        if (songs.isEmpty() && detail?.loading != false) item {
            if (google) `in`.melo.presentation.material.GoogleRowSkeleton(6)
            else if (brutal) `in`.melo.presentation.brutal.BrutalRowSkeleton(6)
            else Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { MeloSpinner() }
        }
        itemsIndexed(songs, key = { index, song -> "album:$index:${song.id}" }, contentType = { _, _ -> "album_song" }) { index, song ->
            val isCurrent = stablePlayerState.currentSong?.id == song.id
            `in`.melo.presentation.components.RowSlot(index, songs.size) { EnhancedSongListItem(modifier = Modifier.pageEntrance(index + 1, entrance), song = song, isCurrentSong = isCurrent, trackNumber = index + 1, showLength = true,
                // The album's own artist is named once, at the top of the page.
                supportingText = if (song.displayArtist == current.subtitle) `in`.melo.presentation.components.subcomps.LocalTrackQuality.current(song).orEmpty() else null,
                isPlaying = isCurrent && stablePlayerState.isPlaying, showAlbumArt = false,
                onMoreOptionsClick = { selectedSong = it }, onLongPress = { selectedSong = song },
                onClick = { ui.playSongs(songs, song, current.title) }) }
        }
        if (songs.isNotEmpty()) item(key = "album_more_by") {
            // Read only once the end of the list is near, so an album costs nothing more to open.
            LaunchedEffect(current.id) { if (moreBy == null) moreBy = model.moreByArtistOf(songs.first().toMusic(), current) }
            moreBy?.let { (artist, releases) ->
                Column(Modifier.padding(top = 16.dp)) {
                    ArtistShelfHeader(stringResource(R.string.album_more_by, artist.title), releases.size) {
                        navController.navigateSafely(Screen.ArtistReleases.createRoute(ui.register(artist), `in`.melo.data.ReleaseSection.ALL))
                    }
                    if (brutal) ArtistShelf(releases, false, { navController.openMusic(ui, it) }) { optionsFor = it }
                    else ShelfRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(releases, key = Music::id) { release ->
                            ShelfCard(release, round = false, Modifier.width(SHELF_CARD_WIDTH), { navController.openMusic(ui, release) }, { optionsFor = release })
                        }
                    }
                }
            }
        }
    }
    `in`.melo.presentation.components.MusicOptionsHost(ui, navController, optionsFor) { optionsFor = null }
    SongOptionsHost(ui, navController, selectedSong, songs, current.title) { selectedSong = null }
}
