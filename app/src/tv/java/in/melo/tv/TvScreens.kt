package `in`.melo.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.BuildConfig
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import `in`.melo.playback.AutoBridge
import androidx.media3.common.Player

// Shared pieces ------------------------------------------------------------------------------------

private data class TvShelfData(val title: String, val items: List<Music>)

/** A page of shelves that scrolls under the floating tab bar. */
@Composable
private fun TvShelfPage(
    shelves: List<TvShelfData>,
    actions: TvActions,
    loading: Boolean,
    emptyTitle: String,
    emptySubtitle: String? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val state = rememberLazyListState()
    TvChromeScrollEffect(state)
    val visible = shelves.filter { it.items.isNotEmpty() }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = TvDimensions.ContentTop, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(TvDimensions.ShelfSpacing),
    ) {
        if (header != null) item("header") { header() }
        if (visible.isEmpty()) {
            item("empty") {
                if (loading) {
                    Column(verticalArrangement = Arrangement.spacedBy(TvDimensions.ShelfSpacing)) {
                        repeat(2) { TvShelfPlaceholder() }
                    }
                } else {
                    TvEmptyState(title = emptyTitle, subtitle = emptySubtitle, modifier = Modifier.padding(top = 64.dp))
                }
            }
        }
        // Keyed by title, so a shelf arriving above (Recently played) doesn't reset the focused one.
        visible.distinctBy { it.title }.forEach { shelf ->
            item("shelf-${shelf.title}") {
                TvShelf(title = shelf.title, items = shelf.items, key = { it.id }) { music ->
                    TvMusicLockup(item = music, onClick = { actions.play(music) }, width = if (music.kind == MusicKind.Artist) 116.dp else 128.dp)
                }
            }
        }
    }
}

/** A labelled capsule button for a page's actions: Play, Shuffle, Radio, Like. */
@Composable
private fun TvActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .height(36.dp)
            .tvLift(interaction, CircleShape, focusedScale = 1.06f, elevation = 10.dp)
            .tvPlatter(interaction, resting = TvGlass.Fill)
            .tvClick(interaction, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (focused) TvGlass.OnPlatter else tint ?: TvGlass.TextPrimary)
        Text(label, style = TvType.Tab, color = if (focused) TvGlass.OnPlatter else TvGlass.TextPrimary, maxLines = 1)
    }
}

/** Whether [item] is liked: Spotify favourites, or a YouTube Music like the playback service knows of. */
@Composable
internal fun rememberLiked(model: MeloModel, item: Music?): Boolean {
    val favorites by model.favorites.collectAsState()
    val revision by AutoBridge.revision.collectAsState()
    if (item == null) return false
    return remember(item.id, favorites, revision) {
        item.id in favorites || AutoBridge.isFavorite?.invoke(item.id) == true
    }
}

// Home ---------------------------------------------------------------------------------------------

@Composable
fun TvHomeScreen(model: MeloModel, actions: TvActions) {
    LaunchedEffect(Unit) { model.refreshHome() }
    val recent by model.recent.collectAsState()
    val home by model.youTubeHome.collectAsState()
    val picks by model.homeRecommendations.collectAsState()
    val online by model.online.collectAsState()
    val details by model.details.collectAsState()
    // Artists picked from your history come without a photo: each is looked up once, as on the phone.
    LaunchedEffect(picks.youtubeArtists, online) {
        if (online) picks.youtubeArtists.filter { it.imageUrl.isNullOrBlank() && it.id !in model.details.value }
            .forEach { model.loadDetail(it) }
    }
    val artists = remember(picks.youtubeArtists, details) {
        picks.youtubeArtists.map { artist ->
            if (!artist.imageUrl.isNullOrBlank()) artist
            else details[artist.id]?.content?.item?.imageUrl?.let { artist.copy(imageUrl = it) } ?: artist
        }
    }
    val shelves = buildList {
        add(TvShelfData(stringResource(R.string.tv_recently_played), recent.take(20)))
        home.personalizedShelves.forEach { add(TvShelfData(it.title, it.items)) }
        add(TvShelfData(stringResource(R.string.tv_your_mixes), picks.youtubeMixes))
        add(TvShelfData(stringResource(R.string.tv_artists_for_you), artists))
    }
    TvShelfPage(
        shelves = shelves,
        actions = actions,
        loading = online && (home.personalizedLoading || picks.loading || home.personalizedShelves.isEmpty()),
        emptyTitle = stringResource(if (online) R.string.tv_home_empty else R.string.tv_offline),
    )
}

// Explore ------------------------------------------------------------------------------------------

@Composable
fun TvExploreScreen(model: MeloModel, actions: TvActions) {
    LaunchedEffect(Unit) { model.refreshYouTubeExplore() }
    val explore by model.youTubeExplore.collectAsState()
    val state = rememberLazyListState()
    TvChromeScrollEffect(state)
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = TvDimensions.ContentTop, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(TvDimensions.ShelfSpacing),
    ) {
        if (explore.sections.isEmpty()) {
            item("empty") {
                if (explore.loading || explore.error == null) TvShelfPlaceholder()
                else TvEmptyState(title = stringResource(R.string.tv_loading_failed), modifier = Modifier.padding(top = 64.dp))
            }
        }
        explore.sections.forEachIndexed { index, section ->
            item("section-$index") {
                TvShelf(title = section.title, items = section.categories, key = { it.key }) { category ->
                    TvCategoryCard(model, category) { actions.open(TvRoute.Category(category)) }
                }
            }
        }
    }
}

@Composable
private fun TvCategoryCard(model: MeloModel, category: YouTubeExploreCategory, onClick: () -> Unit) {
    LaunchedEffect(category.key) { if (category.imageUrl == null) model.loadYouTubeExploreArtwork(category) }
    val interaction = remember { MutableInteractionSource() }
    val stripe = category.stripeColor?.let { Color(it) } ?: TvGlass.Accent
    Box(
        modifier = Modifier
            .width(180.dp)
            .height(88.dp)
            .tvLift(interaction, RoundedCornerShape(10.dp))
            .background(TvGlass.Placeholder)
            .tvClick(interaction, onClick = onClick),
    ) {
        if (category.imageUrl != null) TvArtwork(url = category.imageUrl, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxSize())
        // The art often carries its own lettering: darken it so the category name reads first.
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.85f))),
            ),
        )
        Box(Modifier.width(5.dp).fillMaxSize().background(stripe))
        Text(
            category.title, style = TvType.Headline, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 10.dp, bottom = 10.dp),
        )
    }
}

@Composable
fun TvCategoryScreen(model: MeloModel, category: YouTubeExploreCategory, actions: TvActions) {
    LaunchedEffect(category.key) { model.selectYouTubeExploreCategory(category) }
    DisposableEffect(category.key) { onDispose { model.closeYouTubeExploreCategory() } }
    val explore by model.youTubeExplore.collectAsState()
    val mine = explore.selected?.key == category.key
    TvShelfPage(
        shelves = if (mine) explore.shelves.map { TvShelfData(it.title, it.items) } else emptyList(),
        actions = actions,
        loading = !mine || explore.loadingCategory,
        emptyTitle = explore.categoryError ?: stringResource(R.string.tv_loading_failed),
        header = { TvPageTitle(category.title) },
    )
}

@Composable
private fun TvPageTitle(title: String) {
    Text(
        title, style = TvType.LargeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = TvDimensions.SafeMarginHorizontal),
    )
}

// Library ------------------------------------------------------------------------------------------

@Composable
fun TvLibraryScreen(model: MeloModel, actions: TvActions) {
    LaunchedEffect(Unit) { model.refreshLibrary() }
    val library by model.library.collectAsState()
    val content = library.content
    val liked = model.ui.likedSongs
    val shelves = listOf(
        TvShelfData(stringResource(R.string.tv_playlists), if (content != null) listOf(liked) + content.playlists else emptyList()),
        TvShelfData(stringResource(R.string.tv_albums), content?.albums.orEmpty()),
        TvShelfData(stringResource(R.string.tv_artists), content?.artists.orEmpty()),
    )
    TvShelfPage(
        shelves = shelves,
        actions = actions,
        loading = library.loading,
        emptyTitle = stringResource(R.string.tv_library_empty),
        emptySubtitle = stringResource(R.string.tv_library_empty_hint),
    )
}

// Search -------------------------------------------------------------------------------------------

@Composable
fun TvSearchScreen(model: MeloModel, actions: TvActions) {
    val discovery by model.discovery.collectAsState()
    var query by rememberSaveable { mutableStateOfString(discovery.query) }
    val state = rememberLazyGridState()
    TvChromeScrollEffect(state)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(128.dp),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = TvDimensions.ContentTop, bottom = 48.dp,
            start = TvDimensions.SafeMarginHorizontal, end = TvDimensions.SafeMarginHorizontal,
        ),
        horizontalArrangement = Arrangement.spacedBy(TvDimensions.CardSpacing),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item("field", span = { GridItemSpan(maxLineSpan) }) {
            TvTextField(
                value = query,
                onValueChange = {
                    query = it
                    model.search(it)
                },
                placeholder = stringResource(R.string.tv_search_hint),
                leadingIcon = Icons.Rounded.Search,
                onImeAction = { model.search(query, debounce = false) },
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )
        }
        if (discovery.loading && discovery.results.isEmpty()) {
            item("loading", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) { TvActivityIndicator() }
            }
        } else if (query.isNotBlank() && discovery.results.isEmpty() && !discovery.loading) {
            item("none", span = { GridItemSpan(maxLineSpan) }) {
                TvEmptyState(title = stringResource(R.string.tv_no_results), subtitle = discovery.error, modifier = Modifier.padding(top = 48.dp))
            }
        }
        gridItemsIndexed(discovery.results, key = { index, item -> "${item.id}#$index" }) { _, item ->
            TvMusicLockup(item = item, onClick = { actions.play(item) }, width = 128.dp)
        }
    }
}

private fun mutableStateOfString(value: String) = androidx.compose.runtime.mutableStateOf(value)

// Detail -------------------------------------------------------------------------------------------

@Composable
fun TvDetailScreen(model: MeloModel, item: Music, actions: TvActions) {
    LaunchedEffect(item.id) { model.loadDetail(item) }
    val details by model.details.collectAsState()
    val detail = details[item.id]
    val content = detail?.content
    val head = content?.item ?: item
    val tracks = content?.tracks.orEmpty()
    val playback by model.player.state.collectAsState()
    val liked = rememberLiked(model, head)
    val state = rememberLazyListState()
    TvChromeScrollEffect(state)
    val playAt: (Int) -> Unit = { index ->
        if (tracks.isNotEmpty()) {
            // The song already playing is not started over: picking it brings up Now Playing.
            val current = model.player.state.value
            if (current.track?.id != tracks.getOrNull(index)?.id) model.play(tracks, index)
            else if (!current.playing) model.player.toggle()
            actions.openNowPlaying()
        }
    }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = TvDimensions.ContentTop + 8.dp, bottom = 48.dp),
    ) {
        item("header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = TvDimensions.SafeMarginHorizontal),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                TvArtwork(
                    url = head.imageUrl,
                    shape = if (head.kind == MusicKind.Artist) CircleShape else RoundedCornerShape(12.dp),
                    modifier = Modifier.size(190.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(head.kind.label, style = TvType.Caption, color = TvGlass.TextSecondary)
                    Text(head.title, style = TvType.LargeTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (head.subtitle.isNotBlank()) {
                        Text(head.subtitle, style = TvType.Body, color = TvGlass.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.focusGroup(),
                    ) {
                        TvActionButton(stringResource(R.string.tv_play), Icons.Rounded.PlayArrow, onClick = {
                            if (playback.shuffle) model.player.shuffle()
                            playAt(0)
                        }, modifier = Modifier.tvInitialFocus())
                        TvActionButton(stringResource(R.string.tv_shuffle), Icons.Rounded.Shuffle, onClick = {
                            if (!playback.shuffle) model.player.shuffle()
                            playAt(0)
                        })
                        if (tracks.isNotEmpty()) {
                            TvActionButton(stringResource(R.string.tv_radio), Icons.Rounded.Radio, onClick = {
                                model.playWithRadio(tracks.first())
                                actions.openNowPlaying()
                            })
                        }
                        if (head.id != MeloModel.LIKED_SONGS && head.kind != MusicKind.Playlist) {
                            TvActionButton(
                                stringResource(R.string.tv_like),
                                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                onClick = { model.toggleFavorite(head) },
                                tint = if (liked) TvGlass.Accent else null,
                            )
                        }
                    }
                }
            }
        }
        item("songs-title") {
            Spacer(Modifier.height(28.dp))
            if (tracks.isNotEmpty()) TvShelfTitle(stringResource(R.string.tv_songs), modifier = Modifier.padding(bottom = 8.dp))
        }
        if (tracks.isEmpty()) {
            item("songs-empty") {
                Box(Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
                    when {
                        detail?.error != null -> TvEmptyState(title = stringResource(R.string.tv_loading_failed), subtitle = detail.error)
                        detail?.loading != false -> TvActivityIndicator()
                        else -> TvEmptyState(title = stringResource(R.string.tv_no_results))
                    }
                }
            }
        }
        itemsIndexed(tracks, key = { index, track -> "${track.id}#$index" }) { index, track ->
            TvSongRow(
                song = track,
                onClick = { playAt(index) },
                number = if (head.kind == MusicKind.Album) index + 1 else null,
                isCurrent = playback.track?.id == track.id,
                isPlaying = playback.track?.id == track.id && playback.playing,
                modifier = Modifier.padding(horizontal = TvDimensions.SafeMarginHorizontal - 12.dp),
            )
        }
        val related = content?.related.orEmpty()
        if (related.isNotEmpty()) {
            item("related") {
                Spacer(Modifier.height(TvDimensions.ShelfSpacing))
                TvShelf(title = stringResource(R.string.tv_related), items = related, key = { it.id }) { music ->
                    TvMusicLockup(item = music, onClick = { actions.play(music) })
                }
            }
        }
    }
}

// Settings -----------------------------------------------------------------------------------------

@Composable
fun TvSettingsScreen(model: MeloModel) {
    TvChromePinned()
    val context = LocalContext.current
    val account by model.youTubeAccount.collectAsState()
    val playback by model.player.state.collectAsState()
    val state = rememberLazyListState()
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize().padding(horizontal = 160.dp),
        contentPadding = PaddingValues(top = TvDimensions.ContentTop + 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { TvListHeader(stringResource(R.string.tv_settings_account)) }
        item {
            TvListRow(
                title = account?.name ?: stringResource(R.string.tv_account_guest),
                subtitle = account?.handle?.takeIf { it.isNotBlank() },
                onClick = {},
            )
        }
        item { TvListHeader(stringResource(R.string.tv_settings_playback)) }
        item {
            TvListRow(
                title = stringResource(R.string.tv_shuffle),
                value = stringResource(if (playback.shuffle) R.string.car_shuffle_on else R.string.car_shuffle_off),
                onClick = { model.player.shuffle() },
            )
        }
        item {
            TvListRow(
                title = stringResource(R.string.tv_repeat),
                value = stringResource(
                    when (playback.repeat) {
                        Player.REPEAT_MODE_ONE -> R.string.car_repeat_one
                        Player.REPEAT_MODE_ALL -> R.string.car_repeat_all
                        else -> R.string.car_repeat_off
                    },
                ),
                onClick = { model.player.repeat() },
            )
        }
        item { TvListRow(title = stringResource(R.string.tv_refresh_home), onClick = { model.refreshHome() }) }
        item { TvListHeader(stringResource(R.string.tv_settings_about)) }
        item { TvListRow(title = stringResource(R.string.tv_version), value = BuildConfig.VERSION_NAME, onClick = {}) }
        item {
            TvListRow(
                title = stringResource(R.string.tv_check_updates),
                onClick = { `in`.melo.update.AppUpdater.get(context).check(manual = true) },
            )
        }
    }
}
