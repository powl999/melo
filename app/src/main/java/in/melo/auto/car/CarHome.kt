package `in`.melo.auto.car

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.CompositionLocalProvider
import `in`.melo.ui.glass.LocalAppBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.glassAccentFill
import `in`.melo.ui.glass.meloGlass
import `in`.melo.ui.glass.meloLightGlass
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

internal enum class CarTab { Home, Library, Queue }

/**
 * Melo's landscape interface for the car display: the menu in the column under Android Auto's
 * card, covers in a grid beside it, a slim player along the bottom.
 *
 * Everything scrolls vertically only: the car reports a drag's distance but not where it began,
 * so the drag is replayed from the middle of the content, which must be one vertical list.
 */
@Composable
internal fun CarHome(model: MeloModel, host: CarSurfaceHost, cardWidth: Dp, cardHeight: Dp, contentTop: Dp = 0.dp) {
    val tab by host.tab
    var open by host.opened
    val colors = MaterialTheme.colorScheme

    val song = model.ui.stablePlayerState.collectAsStateWithLifecycle().value.currentSong
    val backdrop = `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop()
    // The ground the glass samples: the playing song's cover, large and blurred, as in Melo's player.
    Box(Modifier.fillMaxSize().background(colors.background).layerBackdrop(backdrop)) {
        if (song?.albumArtUriString != null) {
            AsyncImage(song.albumArtUriString, null, Modifier.fillMaxSize().blur(72.dp), contentScale = ContentScale.Crop, alpha = 0.75f)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(colors.background.copy(alpha = 0.25f), colors.background.copy(alpha = 0.7f)))))
    }
    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
    var full by host.nowPlaying
    if (full) {
        // The player over the whole screen; its header sits beside Android Auto's card, like the tabs.
        CarNowPlayingFull(model, headerStart = if (cardHeight > 0.dp) cardWidth else 0.dp, headerHeight = maxOf(cardHeight, TAB_BAR_HEIGHT), headerEnd = contentTop, onQueue = { host.show(CarTab.Queue) }) { full = false }
        return@CompositionLocalProvider
    }
    val jam by `in`.melo.data.JamController.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // The tabs along the top, as Android Auto's own media apps have them: right of the card
            // beside Maps, clear of Android Auto's button (top right) in full screen.
            Row(
                Modifier.fillMaxWidth().height(maxOf(cardHeight, TAB_BAR_HEIGHT))
                    .padding(start = if (cardHeight > 0.dp) cardWidth + MeloLayout.Space3 else MeloLayout.Space4, end = contentTop + MeloLayout.Space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Melo's glass tab bar, its chosen tab on a glass pill.
                Row(Modifier.meloGlass(CircleShape).padding(MeloLayout.Space1), horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space1)) {
                TabItem(Icons.Rounded.Home, R.string.auto_home, tab == CarTab.Home && open == null) { host.show(CarTab.Home) }
                TabItem(Icons.Rounded.LibraryMusic, R.string.auto_library, tab == CarTab.Library && open == null) { host.show(CarTab.Library) }
                TabItem(Icons.AutoMirrored.Rounded.QueueMusic, R.string.auto_queue, tab == CarTab.Queue && open == null) { host.show(CarTab.Queue) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val current = open
                androidx.compose.runtime.LaunchedEffect(current) { if (current != null) host.lastOpened.value = current }
                when {
                    current != null -> CarCollection(model, current) { open = null }
                    tab == CarTab.Home -> CarHomeGrid(model) { open = it }
                    tab == CarTab.Library -> CarLibraryGrid(model) { open = it }
                    else -> CarQueue(model, host)
                }
            }
        }
        // How far the song is, always: a thin line along the bottom edge.
        val position by model.ui.currentPlaybackPosition.collectAsStateWithLifecycle()
        val playing = model.ui.stablePlayerState.collectAsStateWithLifecycle().value
        val length = playing.totalDuration.takeIf { it > 0 } ?: playing.currentSong?.duration ?: 0L
        if (playing.currentSong != null) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(colors.controlFill)) {
            Box(Modifier.fillMaxWidth(if (length > 0) (position.toFloat() / length).coerceIn(0f, 1f) else 0f).fillMaxHeight().background(colors.primary))
        }
        // Floating in the corner, as in Android Auto's media apps: the Jam and the playing song, which
        // opens the player over the whole screen (with the Jam's QR code once one is started).
        Row(Modifier.align(Alignment.BottomEnd).padding(MeloLayout.Space4), horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).meloGlass(RoundedCornerShape(MeloLayout.CornerCard))
                    .clickable { if (jam is `in`.melo.data.JamController.State.Off) `in`.melo.data.JamController.start(context); full = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Groups, androidx.compose.ui.res.stringResource(R.string.jam_start), Modifier.size(28.dp),
                    tint = if (jam is `in`.melo.data.JamController.State.Live) colors.primary else colors.onSurface)
            }
            if (song != null) Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(MeloLayout.CornerCard)).background(colors.controlFill).clickable { full = true },
            ) {
                if (song.albumArtUriString != null) AsyncImage(song.albumArtUriString, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
    }
}

@Composable
private fun TabItem(icon: ImageVector, label: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.height(48.dp).clip(CircleShape)
            .glassAccentFill(CircleShape, if (selected) colors.primary.copy(alpha = 0.28f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = MeloLayout.Space5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = if (selected) colors.primary else colors.onSurface)
        Spacer(Modifier.width(MeloLayout.Space2))
        Text(androidx.compose.ui.res.stringResource(label), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.primary else colors.onSurface, maxLines = 1)
    }
}

private val TAB_BAR_HEIGHT = 72.dp
private const val QUICK_PER_ROW = 3


// Grids ---------------------------------------------------------------------------------------

private sealed interface GridEntry {
    data class Header(val title: String) : GridEntry
    data class Cover(val item: Music) : GridEntry
    /** A compact card (cover and title side by side), two to a row: the quick picks on Home. */
    data class Quick(val item: Music) : GridEntry
    /** The quick picks, side by side across the whole width. */
    data class QuickRow(val items: List<Music>) : GridEntry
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
        quick.chunked(QUICK_PER_ROW).forEach { add(GridEntry.QuickRow(it)) }
        if (played.isNotEmpty()) {
            add(GridEntry.Header(stringResource(R.string.auto_recent)))
            played.forEachIndexed { index, track -> add(GridEntry.Played(track, played, index)) }
        }
        val more = playlists.filter { item -> quick.none { it.id == item.id } }
        if (more.isNotEmpty()) {
            add(GridEntry.Header(stringResource(R.string.auto_playlists)))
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
        add(GridEntry.Header(stringResource(R.string.auto_playlists)))
        add(GridEntry.Cover(likedSongs(context)))
        (local.map { it.asMusic() } + content?.playlists.orEmpty()).distinctBy { it.id }.forEach { add(GridEntry.Cover(it)) }
        if (!content?.albums.isNullOrEmpty()) {
            add(GridEntry.Header(stringResource(R.string.albums)))
            content.albums.forEach { add(GridEntry.Cover(it)) }
        }
        if (!content?.artists.isNullOrEmpty()) {
            add(GridEntry.Header(stringResource(R.string.auto_artists)))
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
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MeloLayout.Space4),
        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space4),
        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
    ) {
        items(entries, span = {
            when (it) {
                is GridEntry.Header, is GridEntry.QuickRow -> GridItemSpan(maxLineSpan)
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
                is GridEntry.QuickRow -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space4)) {
                    entry.items.forEach { item ->
                        Box(Modifier.weight(1f)) {
                            QuickCard(item) { if (item.kind == MusicKind.Track) model.play(listOf(item), 0) else onOpen(item) }
                        }
                    }
                    repeat(QUICK_PER_ROW - entry.items.size) { Spacer(Modifier.weight(1f)) }
                }
                is GridEntry.Quick -> QuickCard(entry.item) {
                    if (entry.item.kind == MusicKind.Track) model.play(listOf(entry.item), 0) else onOpen(entry.item)
                }
                is GridEntry.Played -> CoverTile(entry.track, onQueue = { model.player.addToQueue(listOf(entry.track)); `in`.melo.data.JamController.noteOwnAdd(entry.track.id) }) { model.play(entry.list, entry.index) }
            }
        }
    }
}

@Composable
private fun CoverTile(item: Music, onQueue: (() -> Unit)? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(MeloLayout.CornerCard)).clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(if (item.kind == MusicKind.Artist) CircleShape else RoundedCornerShape(MeloLayout.CornerCard))
                .background(colors.controlFill),
            contentAlignment = Alignment.Center,
        ) {
            Artwork(item, 40.dp)
            if (onQueue != null) QueueButton(onQueue, Modifier.align(Alignment.BottomEnd).padding(MeloLayout.Space2))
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
            if (liked) listOf(androidx.compose.ui.graphics.Color(0xFFAB47BC), androidx.compose.ui.graphics.Color(0xFFF06292))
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
        Modifier.fillMaxWidth().height(60.dp).meloLightGlass(RoundedCornerShape(MeloLayout.CornerCard), carriesText = true)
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
        else itemsIndexed(list) { index, track -> TrackRow(track, onQueue = { model.player.addToQueue(listOf(track)); `in`.melo.data.JamController.noteOwnAdd(track.id) }) { model.play(list, index) } }
    }
}

@Composable
private fun CarQueue(model: MeloModel, host: CarSurfaceHost) {
    val playback by model.player.state.collectAsStateWithLifecycle()
    val addedBy by `in`.melo.data.JamController.addedBy.collectAsStateWithLifecycle()
    val back by host.lastOpened
    val colors = MaterialTheme.colorScheme
    val current = playback.index
    // Songs the user (or a Jam's guest) added come right after the current one, then the list's own.
    val added = (current + 1..minOf(current + playback.queuedCount, playback.queue.lastIndex)).toList()
    val next = (current + 1 + added.size..playback.queue.lastIndex).toList()
    @Composable
    fun Header(text: Int) = Text(androidx.compose.ui.res.stringResource(text), fontSize = 20.sp, fontWeight = FontWeight.Bold,
        color = colors.onSurface, modifier = Modifier.padding(top = MeloLayout.Space4, bottom = MeloLayout.Space2))
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = MeloLayout.Space4, end = MeloLayout.Space4, bottom = 88.dp)) {
        // The way back to the playlist (or album) last opened, as a glass pill with its cover.
        back?.let { item ->
            item {
                Row(
                    Modifier.padding(top = MeloLayout.Space2).height(48.dp).meloGlass(CircleShape).clickable { host.reopen(item) }
                        .padding(start = MeloLayout.Space1, end = MeloLayout.Space4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape)) { Artwork(item, 20.dp) }
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.padding(start = MeloLayout.Space2).size(20.dp), tint = colors.onSurface)
                    Text(item.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = MeloLayout.Space2))
                }
            }
        }
        playback.queue.getOrNull(current)?.let { track ->
            item { Header(R.string.auto_now_playing) }
            item { TrackRow(track, current = true) { } }
        }
        if (added.isNotEmpty()) {
            item { Header(R.string.auto_added) }
            items(added.size) { n -> val index = added[n]
                TrackRow(playback.queue[index], addedBy = addedBy[playback.queue[index].id], onRemove = { model.player.removeAt(index) }) { model.player.seekToItem(index) } }
        }
        if (next.isNotEmpty()) {
            item { Header(R.string.auto_next_up) }
            items(next.size) { n -> val index = next[n]
                TrackRow(playback.queue[index], onRemove = { model.player.removeAt(index) }) {
                    // Jumping ahead in the list keeps the added songs, as in Spotify: they move to right after
                    // the song jumped to, in their order, instead of being skipped over.
                    repeat(added.size) { model.player.move(current + 1, index) }
                    model.player.seekToItem(index - added.size)
                } }
        }
    }
}

@Composable
private fun TrackRow(track: Music, current: Boolean = false, addedBy: `in`.melo.data.SpotifyJam.Member? = null, onQueue: (() -> Unit)? = null, onRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(MeloLayout.CornerCard))
            .glassAccentFill(RoundedCornerShape(MeloLayout.CornerCard), if (current) colors.primary.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent)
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
        // Who added it (in a Jam): their picture and name.
        if (addedBy != null) Row(Modifier.padding(end = MeloLayout.Space3), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(colors.controlFill), contentAlignment = Alignment.Center) {
                if (addedBy.imageUrl != null) AsyncImage(addedBy.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(addedBy.name.take(1), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            }
            Text(addedBy.name, fontSize = 14.sp, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = MeloLayout.Space2).width(110.dp))
        }
        if (onQueue != null) QueueButton(onQueue)
        if (onRemove != null) Box(
            Modifier.size(48.dp).clip(CircleShape).background(colors.controlFill).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, androidx.compose.ui.res.stringResource(R.string.auto_remove), Modifier.size(22.dp), tint = colors.onSurface) }
    }
}

/** Adds a song to the queue; shows a tick for a moment once it is in. */
@Composable
private fun QueueButton(onQueue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var added by remember { mutableStateOf(false) }
    LaunchedEffect(added) { if (added) { kotlinx.coroutines.delay(1_500); added = false } }
    Box(
        modifier.size(48.dp).clip(CircleShape).background(colors.controlFill).clickable { onQueue(); added = true },
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (added) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.PlaylistAdd, androidx.compose.ui.res.stringResource(R.string.auto_add_queue),
            Modifier.size(24.dp), tint = if (added) colors.primary else colors.onSurface)
    }
}

// Player --------------------------------------------------------------------------------------



/** Shuffle and repeat: no fill, the accent colour and a dot while on. */
@Composable
private fun ToggleButton(icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = if (on) colors.primary else colors.secondaryLabel)
        Box(Modifier.padding(top = 2.dp).size(4.dp).clip(CircleShape)
            .background(if (on) colors.primary else androidx.compose.ui.graphics.Color.Transparent))
    }
}

private fun time(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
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
