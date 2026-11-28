package `in`.melo.auto.car

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.controlFill
import `in`.melo.ui.theme.secondaryLabel
import `in`.melo.ui.theme.selectedFill
import kotlinx.coroutines.launch

private enum class CarTab { Home, Library, Queue }

/**
 * Melo's landscape interface for the car display: the menu in the column under Android Auto's
 * card, covers in a grid beside it, a slim player along the bottom.
 *
 * Everything scrolls vertically only: the car reports a drag's distance but not where it began,
 * so the drag is replayed from the middle of the content, which must be one vertical list.
 */
@Composable
internal fun CarHome(model: MeloModel, cardWidth: Dp, cardHeight: Dp) {
    var tab by remember { mutableStateOf(CarTab.Home) }
    var open by remember { mutableStateOf<Music?>(null) }
    val colors = MaterialTheme.colorScheme

    Row(Modifier.fillMaxSize().background(colors.background)) {
        // The column under the card: the menu, as wide as the card above it.
        Column(
            Modifier.width(cardWidth).fillMaxHeight().padding(top = cardHeight + MeloLayout.Space3, start = MeloLayout.Space3, end = MeloLayout.Space3),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        ) {
            MenuItem(Icons.Rounded.Home, R.string.auto_home, tab == CarTab.Home && open == null) { tab = CarTab.Home; open = null }
            MenuItem(Icons.Rounded.LibraryMusic, R.string.auto_library, tab == CarTab.Library && open == null) { tab = CarTab.Library; open = null }
            MenuItem(Icons.AutoMirrored.Rounded.QueueMusic, R.string.auto_queue, tab == CarTab.Queue && open == null) { tab = CarTab.Queue; open = null }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val current = open
                when {
                    current != null -> CarCollection(model, current) { open = null }
                    tab == CarTab.Home -> CarHomeGrid(model) { open = it }
                    tab == CarTab.Library -> CarLibraryGrid(model) { open = it }
                    else -> CarQueue(model)
                }
            }
            CarPlayerBar(model)
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(MeloLayout.CornerCard))
            .background(if (selected) colors.selectedFill else colors.controlFill).clickable(onClick = onClick)
            .padding(horizontal = MeloLayout.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = if (selected) colors.primary else colors.onSurface)
        Spacer(Modifier.width(MeloLayout.Space3))
        Text(androidx.compose.ui.res.stringResource(label), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            color = colors.onSurface, maxLines = 1)
    }
}

// Grids ---------------------------------------------------------------------------------------

private sealed interface GridEntry {
    data class Header(val title: String) : GridEntry
    data class Cover(val item: Music) : GridEntry
    /** A compact card (cover and title side by side), two to a row: the quick picks on Home. */
    data class Quick(val item: Music) : GridEntry
    /** A song from the history: plays the history from there. */
    data class Played(val track: Music, val list: List<Music>, val index: Int) : GridEntry
}

@Composable
private fun CarHomeGrid(model: MeloModel, onOpen: (Music) -> Unit) {
    val pins by model.pins.collectAsStateWithLifecycle()
    val library by model.library.collectAsStateWithLifecycle()
    val local by model.localPlaylists.collectAsStateWithLifecycle()
    val history by model.listeningHistory.entries.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { model.listeningHistory.load() }
        if (library.content == null && !library.loading) model.refreshLibrary()
    }
    val played = history.map { it.track }.filter { it.kind == MusicKind.Track }.distinctBy { it.id }.take(18)
    val playlists = (local.map { it.asMusic() } + library.content?.playlists.orEmpty()).distinctBy { it.id }
    val quick = (listOf(likedSongs(context)) + pins + playlists).distinctBy { it.id }.take(6)
    val entries = buildList {
        quick.forEach { add(GridEntry.Quick(it)) }
        if (played.isNotEmpty()) {
            add(GridEntry.Header(context.getString(R.string.auto_recent)))
            played.forEachIndexed { index, track -> add(GridEntry.Played(track, played, index)) }
        }
        val more = playlists.filter { item -> quick.none { it.id == item.id } }
        if (more.isNotEmpty()) {
            add(GridEntry.Header(context.getString(R.string.auto_playlists)))
            more.take(18).forEach { add(GridEntry.Cover(it)) }
        }
    }
    CoverGrid(model, entries, onOpen)
}

@Composable
private fun CarLibraryGrid(model: MeloModel, onOpen: (Music) -> Unit) {
    val library by model.library.collectAsStateWithLifecycle()
    val local by model.localPlaylists.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val content = library.content
    val entries = buildList {
        add(GridEntry.Header(context.getString(R.string.auto_playlists)))
        add(GridEntry.Cover(likedSongs(context)))
        (local.map { it.asMusic() } + content?.playlists.orEmpty()).distinctBy { it.id }.forEach { add(GridEntry.Cover(it)) }
        if (!content?.albums.isNullOrEmpty()) {
            add(GridEntry.Header(context.getString(R.string.albums)))
            content.albums.forEach { add(GridEntry.Cover(it)) }
        }
        if (!content?.artists.isNullOrEmpty()) {
            add(GridEntry.Header(context.getString(R.string.auto_artists)))
            content.artists.forEach { add(GridEntry.Cover(it)) }
        }
    }
    CoverGrid(model, entries, onOpen)
}

private fun likedSongs(context: android.content.Context) =
    Music(MeloModel.LIKED_SONGS, context.getString(R.string.auto_liked), "", MusicKind.Playlist)

@Composable
private fun CoverGrid(model: MeloModel, entries: List<GridEntry>, onOpen: (Music) -> Unit) {
    val scope = rememberCoroutineScope()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MeloLayout.Space4),
        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space4),
        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
    ) {
        items(entries, span = {
            when (it) {
                is GridEntry.Header -> GridItemSpan(maxLineSpan)
                is GridEntry.Quick -> GridItemSpan((maxLineSpan / 2).coerceAtLeast(1))
                else -> GridItemSpan(1)
            }
        }) { entry ->
            when (entry) {
                is GridEntry.Header -> Text(entry.title, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = MeloLayout.Space2))
                is GridEntry.Cover -> CoverTile(entry.item) {
                    // A single song plays at once; anything else opens.
                    if (entry.item.kind == MusicKind.Track) scope.launch { model.play(listOf(entry.item), 0) } else onOpen(entry.item)
                }
                is GridEntry.Quick -> QuickCard(entry.item) {
                    if (entry.item.kind == MusicKind.Track) model.play(listOf(entry.item), 0) else onOpen(entry.item)
                }
                is GridEntry.Played -> CoverTile(entry.track) { model.play(entry.list, entry.index) }
            }
        }
    }
}

@Composable
private fun CoverTile(item: Music, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(MeloLayout.CornerCard)).clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(if (item.kind == MusicKind.Artist) CircleShape else RoundedCornerShape(MeloLayout.CornerCard))
                .background(colors.controlFill),
            contentAlignment = Alignment.Center,
        ) {
            Artwork(item, 40.dp)
        }
        Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = MeloLayout.Space2))
        if (item.subtitle.isNotBlank()) Text(item.subtitle, fontSize = 12.sp, color = colors.secondaryLabel, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** A cover, or Melo's gradient with a sign where there is none (liked songs, empty playlists). */
@Composable
private fun Artwork(item: Music, iconSize: Dp) {
    if (item.imageUrl != null) {
        AsyncImage(item.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        return
    }
    val liked = item.id == MeloModel.LIKED_SONGS
    Box(
        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(
            if (liked) listOf(`in`.melo.ui.theme.BrandPurplePrimary, `in`.melo.ui.theme.BrandPink)
            else listOf(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.surfaceContainerHigh))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.MusicNote, null, Modifier.size(iconSize),
            tint = if (liked) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.secondaryLabel)
    }
}

@Composable
private fun QuickCard(item: Music, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(MeloLayout.CornerCard)).background(colors.controlFill)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(60.dp)) { Artwork(item, 26.dp) }
        Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = MeloLayout.Space3))
    }
}

// Lists ---------------------------------------------------------------------------------------

@Composable
private fun CarCollection(model: MeloModel, item: Music, onBack: () -> Unit) {
    var tracks by remember(item.id) { mutableStateOf<List<Music>?>(null) }
    LaunchedEffect(item.id) { tracks = runCatching { model.tracksOf(item) }.getOrDefault(emptyList()).filter { it.kind == MusicKind.Track } }
    val colors = MaterialTheme.colorScheme
    val list = tracks
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(MeloLayout.Space4)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = MeloLayout.Space3)) {
                RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, 48.dp, onClick = onBack)
                Spacer(Modifier.width(MeloLayout.Space3))
                Text(item.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (!list.isNullOrEmpty()) {
                    RoundButton(Icons.Rounded.Shuffle, 48.dp) { model.play(list.shuffled(), 0) }
                    Spacer(Modifier.width(MeloLayout.Space2))
                    RoundButton(Icons.Rounded.PlayArrow, 48.dp, filled = true) { model.play(list, 0) }
                }
            }
        }
        if (list == null) item { Text("…", fontSize = 20.sp, color = colors.secondaryLabel) }
        else itemsIndexed(list) { index, track -> TrackRow(track) { model.play(list, index) } }
    }
}

@Composable
private fun CarQueue(model: MeloModel) {
    val playback by model.player.state.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(MeloLayout.Space4)) {
        itemsIndexed(playback.queue) { index, track ->
            TrackRow(track, current = index == playback.index) { model.player.seekToItem(index) }
        }
    }
}

@Composable
private fun TrackRow(track: Music, current: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(MeloLayout.CornerCard))
            .background(if (current) colors.selectedFill else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = MeloLayout.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(MeloLayout.CornerArtwork)).background(colors.controlFill), contentAlignment = Alignment.Center) {
            if (track.imageUrl != null) AsyncImage(track.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, tint = colors.secondaryLabel)
        }
        Spacer(Modifier.width(MeloLayout.Space3))
        Column(Modifier.weight(1f)) {
            Text(track.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (current) colors.primary else colors.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.subtitle, fontSize = 14.sp, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// Player --------------------------------------------------------------------------------------

@Composable
private fun CarPlayerBar(model: MeloModel) {
    val ui = model.ui
    val state by ui.stablePlayerState.collectAsStateWithLifecycle()
    val position by ui.currentPlaybackPosition.collectAsStateWithLifecycle()
    val song = state.currentSong ?: return
    val colors = MaterialTheme.colorScheme
    val duration = state.totalDuration.takeIf { it > 0 } ?: song.duration
    Column(
        Modifier.fillMaxWidth().padding(MeloLayout.Space3).clip(RoundedCornerShape(MeloLayout.CornerPanel))
            .background(colors.surfaceContainerHigh),
    ) {
        Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = MeloLayout.Space3), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(MeloLayout.CornerArtwork)).background(colors.controlFill)) {
                if (song.albumArtUriString != null) AsyncImage(song.albumArtUriString, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Spacer(Modifier.width(MeloLayout.Space3))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, fontSize = 14.sp, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundButton(Icons.Rounded.SkipPrevious, 48.dp) { ui.previousSong() }
            Spacer(Modifier.width(MeloLayout.Space2))
            RoundButton(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 52.dp, filled = true) { ui.playPause() }
            Spacer(Modifier.width(MeloLayout.Space2))
            RoundButton(Icons.Rounded.SkipNext, 48.dp) { ui.nextSong() }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.controlFill)) {
            val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(colors.primary))
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, size: Dp, filled: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(CircleShape).background(if (filled) colors.primary else colors.controlFill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.55f), tint = if (filled) colors.onPrimary else colors.onSurface)
    }
}
