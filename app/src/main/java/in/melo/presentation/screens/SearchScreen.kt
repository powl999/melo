/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.ui.theme.MeloMotion
import `in`.melo.ui.glass.MeloSegmentedControl
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.controlFill
import `in`.melo.SearchSource
import `in`.melo.ui.theme.MeloAlpha
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.presentation.components.meloPanel
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.R
import `in`.melo.MeloModel
import `in`.melo.searchKind
import `in`.melo.data.HiddenArtists
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.isPodcastSearchContainer
import `in`.melo.data.model.SearchFilterType
import `in`.melo.data.model.Song
import `in`.melo.data.model.toAlbum
import `in`.melo.data.model.toArtist
import `in`.melo.data.model.toPlaylist
import `in`.melo.data.model.toSong
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.MusicOptionsHost
import `in`.melo.presentation.components.SongOptionsHost
import `in`.melo.presentation.components.resolveMainScreenBottomGradientHeight
import `in`.melo.presentation.components.subcomps.EnhancedSongListItem
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.presentation.navigation.navigateToTopLevelSafely
import kotlinx.coroutines.flow.distinctUntilChanged
import `in`.melo.presentation.components.MeloSpinner

/** How many of each kind the All tab shows; its section title opens the tab with the rest. */
private const val ALL_SECTION_SIZE = 5

/** Moods and genres shown under Google's and Neo-Brutalism's old searches; the rest are on Explore. */
private const val BROWSE_TILES = 12

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    model: MeloModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
    onSearchBarActiveChange: (Boolean) -> Unit,
) {
    val ui = model.ui
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val discovery by model.discovery.collectAsStateWithLifecycle()
    // Hidden artists are still found; their rows say that they are hidden.
    val hiddenArtists by HiddenArtists.list.collectAsStateWithLifecycle()
    val hiddenLabel = stringResource(R.string.search_hidden)
    val history by ui.searchHistory.collectAsStateWithLifecycle()
    val visibleHistory = remember(history) { history.filterNot { it.isPodcastSearchContainer() } }
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val navBarCompactMode by ui.navBarCompactMode.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf(discovery.query) }
    val filter = discovery.activeFilter
    var selected by remember { mutableStateOf<Song?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val statusBarTopInset = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val colorScheme = MaterialTheme.colorScheme
    val appSettings by ui.settings.collectAsStateWithLifecycle()
    val showSources = appSettings.showSearchSources
    val searchSources = remember(discovery.spotifyEnabled, discovery.addonsEnabled) {
        SearchSource.entries.filter {
            it != SearchSource.Local && (it != SearchSource.Spotify || discovery.spotifyEnabled) && (it != SearchSource.Addons || discovery.addonsEnabled)
        }
    }
    val activeSourceIndex = searchSources.indexOf(discovery.activeSource).coerceAtLeast(0)
    val nextSource = searchSources[(activeSourceIndex + 1) % searchSources.size]
    val activeSourceLabel = stringResource(discovery.activeSource.labelRes())
    // The model already searched for the tab's kind; device and add-on results are narrowed here.
    // Videos keep to their own tab.
    val results = remember(discovery.results, filter) {
        val kind = filter.searchKind()
        discovery.results.filter {
            (kind == null || it.kind == kind) && it.isVideo == (filter == SearchFilterType.VIDEOS)
        }
    }
    // All: the closest match on its own card, then a few of each kind under its title.
    val topResult = if (filter == SearchFilterType.ALL) results.firstOrNull() else null
    val sections = remember(results, filter) {
        if (filter != SearchFilterType.ALL) emptyList()
        else listOf(
            SearchFilterType.SONGS to results.filter { it.kind == MusicKind.Track },
            SearchFilterType.ARTISTS to results.filter { it.kind == MusicKind.Artist },
            SearchFilterType.ALBUMS to results.filter { it.kind == MusicKind.Album },
            SearchFilterType.PLAYLISTS to results.filter {
                it.kind != MusicKind.Track && it.kind != MusicKind.Artist && it.kind != MusicKind.Album
            },
        ).map { (type, rows) -> type to rows.filter { it !== topResult }.take(ALL_SECTION_SIZE) }
            .filter { (_, rows) -> rows.isNotEmpty() }
    }
    val filters = remember(discovery.searchesYouTube) {
        SearchFilterType.entries.filter { it != SearchFilterType.VIDEOS || discovery.searchesYouTube }
    }
    // A new search, another source or another filter starts from the top. A list follows its first
    // visible row by key, so a state that is kept would carry the view to wherever that row landed.
    val listState = androidx.compose.runtime.saveable.rememberSaveable(
        discovery.query, discovery.activeSource, filter, saver = androidx.compose.foundation.lazy.LazyListState.Saver,
    ) { androidx.compose.foundation.lazy.LazyListState() }
    LaunchedEffect(Unit) {
        SearchFocus.requests.collect {
            SearchFocus.consume()
            // The field sits above the results, so it needs no scrolling to; it may not be
            // attached on the frame the page opens, so the focus is tried over a few frames.
            for (attempt in 0 until 10) {
                androidx.compose.runtime.withFrameNanos {}
                if (runCatching { searchFocus.requestFocus() }.isSuccess) { keyboard?.show(); break }
            }
        }
    }
    val open: (Music) -> Unit = {
        ui.rememberSearchResult(it)
        navController.openMusic(ui, it)
    }
    val playFromHistory: (Music) -> Unit = { item ->
        ui.rememberSearchResult(item)
        if (item.kind == MusicKind.Track) ui.playTrack(item)
        else navController.openMusic(ui, item)
    }
    var optionsFor by remember { mutableStateOf<Music?>(null) }
    val showOptions: (Music) -> Unit = {
        // The long-click handler of the card already vibrates.
        optionsFor = it
    }
    // Restarted when a page finishes too: a page that added nothing new (all of another kind, or
    // already shown) leaves the list as short as it was, and nothing would scroll to ask again.
    LaunchedEffect(listState, results.size, discovery.hasMore, discovery.loading) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last -> if (discovery.hasMore && last >= listState.layoutInfo.totalItemsCount - 6) model.searchNext() }
    }

    Box(Modifier.fillMaxSize().background(`in`.melo.presentation.components.pageBackground())) {
        Column(Modifier.fillMaxSize()) {
            val typed: (String) -> Unit = {
                searchQuery = it
                model.search(it)
            }
            val submit: () -> Unit = {
                model.search(searchQuery, false)
                keyboard?.hide()
            }
            val switchSource: () -> Unit = {
                keyboard?.hide()
                model.setSearchSource(nextSource)
            }
            val sourceLogo: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { logoSize ->
                    AnimatedContent(
                        targetState = discovery.activeSource,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(MeloMotion.Fast)) +
                                scaleIn(initialScale = 0.76f, animationSpec = tween(MeloMotion.Standard))) togetherWith
                                (fadeOut(animationSpec = tween(MeloMotion.Fast)) +
                                    scaleOut(targetScale = 0.76f, animationSpec = tween(MeloMotion.Fast)))
                        },
                        label = "Search source logo",
                    ) { source ->
                        Icon(
                            painter = meloPainter(source.iconRes()),
                            contentDescription = stringResource(R.string.search_source_picker_cd, activeSourceLabel),
                            tint = source.tint(),
                            modifier = Modifier.size(logoSize),
                        )
                    }
            }
            val chooseSource: (SearchSource) -> Unit = { model.setSearchSource(it) }
            if (brutal) `in`.melo.presentation.brutal.BrutalSearchBand(
                query = searchQuery, onQuery = typed, focus = searchFocus, onSubmit = submit, onSwitchSource = switchSource,
                sourceLogo = { sourceLogo(24.dp) },
                sources = if (searchQuery.isBlank() || !showSources) emptyList() else searchSources.map { source ->
                    `in`.melo.presentation.brutal.BrutalChoice(stringResource(source.labelRes()), source == discovery.activeSource) { chooseSource(source) }
                },
                filters = if (searchQuery.isBlank()) emptyList() else filters.map { type ->
                    `in`.melo.presentation.brutal.BrutalChoice(stringResource(type.labelRes()), type == filter) { model.setSearchFilter(type) }
                },
            )
            else if (google) `in`.melo.presentation.material.GoogleSearchField(
                query = searchQuery,
                onQueryChange = typed,
                placeholder = stringResource(R.string.search_placeholder),
                modifier = Modifier.padding(start = 16.dp, top = statusBarTopInset + 8.dp, end = 16.dp),
                focusRequester = searchFocus,
                onSubmit = submit,
            ) {
                // The source the search goes to: a tap moves on to the next.
                `in`.melo.presentation.material.GoogleIconButton(
                    switchSource,
                    colors = `in`.melo.presentation.material.googlePageControls().copy(container = colorScheme.secondaryContainer, content = colorScheme.onSecondaryContainer),
                ) { sourceLogo(20.dp) }
            } else Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = statusBarTopInset + 12.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                `in`.melo.sharedui.components.SearchField(
                    query = searchQuery,
                    onQueryChange = typed,
                    onSubmit = submit,
                    placeholder = stringResource(R.string.search_placeholder),
                    focusRequester = searchFocus,
                    modifier = Modifier.weight(1f),
                    shape = MeloLayout.PillShape,
                    height = `in`.melo.presentation.components.SearchFieldHeight,
                    surface = `in`.melo.presentation.components.searchFieldSurface(),
                )
                `in`.melo.presentation.components.MeloTonalIconButton(
                    onClick = switchSource
                ) {
                    sourceLogo(28.dp)
                }
            }

            // The page before a search runs its rows from edge to edge, as the lists of other pages do.
            Column(Modifier.fillMaxSize().padding(horizontal = if (google || brutal || searchQuery.isBlank()) 0.dp else 16.dp)) {
                if (searchQuery.isBlank()) {
                    val explore by model.youTubeExplore.collectAsStateWithLifecycle()
                    val online by model.online.collectAsStateWithLifecycle()
                    var asked by remember { mutableStateOf(false) }
                    LaunchedEffect(model, online) { model.refreshYouTubeExplore(); asked = true }
                    val moods = moodsState(explore, online, asked)
                    val openExplore = { navController.navigateToTopLevelSafely(`in`.melo.presentation.navigation.Screen.Explore.route) }
                    val openMood: (`in`.melo.data.YouTubeExploreCategory) -> Unit = { category -> model.selectYouTubeExploreCategory(category); openExplore() }
                    val seeAll = { navController.navigateSafely(`in`.melo.presentation.navigation.Screen.RecentSearches.route) }
                    val retry = { model.refreshYouTubeExplore(force = true) }
                    val idleBottom = paddingValues.calculateBottomPadding() + MiniPlayerHeight + 24.dp
                    val browse = remember(explore.sections) {
                        explore.sections.flatMap { it.categories }.distinctBy { it.key }.take(BROWSE_TILES)
                    }
                    if (brutal) `in`.melo.presentation.brutal.BrutalSearchIdle(
                        history = visibleHistory, browse = browse, moods = moods,
                        onOpen = playFromHistory, onDelete = ui::forgetSearch, onSeeAll = { seeAll() }, onClearAll = { ui.clearSearchHistory() },
                        onBrowse = openMood, onBrowseAll = { openExplore() },
                        unavailable = { MoodsUnavailable(online, explore.error, retry) }, bottomPadding = idleBottom,
                    ) else if (google) `in`.melo.presentation.material.GoogleSearchIdle(
                        history = visibleHistory, browse = browse, moods = moods,
                        onOpen = playFromHistory, onDelete = ui::forgetSearch, onSeeAll = { seeAll() }, onClearAll = { ui.clearSearchHistory() },
                        onBrowse = openMood, onBrowseAll = { openExplore() },
                        unavailable = { MoodsUnavailable(online, explore.error, retry) }, bottomPadding = idleBottom,
                    ) else SearchIdle(
                        history = visibleHistory, explore = explore, online = online, state = moods,
                        onOpen = playFromHistory, onDelete = ui::forgetSearch, onSeeAll = { seeAll() }, onClearAll = { ui.clearSearchHistory() },
                        onMood = openMood, onMoodVisible = model::loadYouTubeExploreArtwork, onAllMoods = { openExplore() },
                        onRetry = retry, bottomPadding = idleBottom,
                    )
                } else {
                    // All is the default; this optional row offers quick source switching.
                    if (showSources && !brutal) androidx.compose.foundation.layout.BoxWithConstraints(
                        Modifier.fillMaxWidth().padding(top = 8.dp, start = if (google) 16.dp else 8.dp, end = if (google) 16.dp else 8.dp)
                    ) {
                        val fits = maxWidth >= SOURCE_SEGMENT_MIN_WIDTH * searchSources.size
                        // Too narrow for every source at a readable width: the selector keeps that
                        // width and scrolls sideways.
                        androidx.compose.foundation.layout.Box(
                            if (fits) Modifier.fillMaxWidth()
                            else Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())
                        ) {
                            MeloSegmentedControl(
                                options = searchSources.map { stringResource(it.labelRes()) },
                                selectedIndex = searchSources.indexOf(discovery.activeSource),
                                onSelect = { model.setSearchSource(searchSources[it]) },
                                modifier = if (fits) Modifier
                                    else Modifier.width(SOURCE_SEGMENT_MIN_WIDTH * searchSources.size),
                            )
                        }
                    }
                    if (google) androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        items(filters, key = { it.name }) { type -> SearchFilterChip(type, filter, model::setSearchFilter) }
                    } else if (!brutal) FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        filters.forEach { type ->
                            SearchFilterChip(type, filter, model::setSearchFilter)
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        when {
                            discovery.error != null && results.isEmpty() && google -> `in`.melo.presentation.material.GoogleStateView(
                                MeloIcons.Search, stringResource(R.string.search_nothing_found), Modifier.padding(top = 48.dp),
                                message = discovery.error, action = stringResource(R.string.melo_retry), isError = true,
                                onAction = { model.search(searchQuery, false) },
                            )
                            discovery.error != null && results.isEmpty() && brutal -> `in`.melo.presentation.brutal.BrutalStateView(
                                MeloIcons.Search, stringResource(R.string.search_nothing_found), message = discovery.error,
                                action = stringResource(R.string.melo_retry), actionIcon = MeloIcons.Refresh,
                                accent = `in`.melo.presentation.brutal.brutalTabColor(`in`.melo.presentation.navigation.Screen.Search.route),
                                onAction = { model.search(searchQuery, false) },
                            )
                            discovery.error != null && results.isEmpty() -> Text(
                                discovery.error.orEmpty(),
                                Modifier.padding(24.dp),
                                color = MaterialTheme.colorScheme.error,
                            )
                            results.isEmpty() && discovery.loading && brutal -> `in`.melo.presentation.brutal.BrutalRowSkeleton(8)
                            results.isEmpty() && discovery.loading -> Box(Modifier.fillMaxSize().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
                                MeloSpinner()
                            }
                            results.isEmpty() -> EmptySearchResults(searchQuery = searchQuery, colorScheme = colorScheme)
                            else -> Box(Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        top = if (brutal) 0.dp else 8.dp,
                                        bottom = paddingValues.calculateBottomPadding() + MiniPlayerHeight + 24.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(if (google || brutal) 0.dp else 8.dp),
                                ) {
                                    // No keys: results of a search arrive from several sources and re-rank, and a list that is
                                    // at the top must stay there when they do, not follow the row it was showing.
                                    val row: @Composable (Music) -> Unit = { item ->
                                        when (item.kind) {
                                            MusicKind.Track -> {
                                                val song = item.toSong(item.id in saved)
                                                val current = stable.currentSong?.id == song.id
                                                EnhancedSongListItem(
                                                    song = song,
                                                    isPlaying = current && stable.isPlaying,
                                                    isCurrentSong = current,
                                                    onMoreOptionsClick = { selected = it },
                                                    onLongPress = { selected = song },
                                                    onClick = {
                                                        ui.rememberSearchResult(item)
                                                        ui.playTrack(item)
                                                    },
                                                    showSourceBadge = true,
                                                    tag = listOfNotNull(
                                                        stringResource(R.string.search_result_video).takeIf { item.isVideo },
                                                        hiddenLabel.takeIf { HiddenArtists.hiding(item, hiddenArtists) != null },
                                                    ).joinToString(" · ").ifEmpty { null },
                                                )
                                            }
                                            MusicKind.Album -> SearchResultAlbumItem(
                                                album = item.toAlbum(),
                                                hidden = HiddenArtists.hiding(item, hiddenArtists) != null,
                                                onOpenClick = { open(item) },
                                                onPlayClick = { ui.shuffleItem(item) },
                                                onLongPress = { showOptions(item) },
                                            )
                                            MusicKind.Artist -> SearchResultArtistItem(
                                                artist = item.toArtist(),
                                                hidden = HiddenArtists.hiding(item, hiddenArtists) != null,
                                                onOpenClick = { open(item) },
                                                onPlayClick = { ui.shuffleItem(item) },
                                                onLongPress = { showOptions(item) },
                                            )
                                            else -> SearchResultPlaylistItem(
                                                playlist = item.toPlaylist(),
                                                onOpenClick = { open(item) },
                                                onPlayClick = { ui.shuffleItem(item) },
                                                onLongPress = { showOptions(item) },
                                            )
                                        }
                                    }
                                    if (filter == SearchFilterType.ALL) {
                                        topResult?.let { top ->
                                            item(contentType = "top") {
                                                val play = {
                                                    ui.rememberSearchResult(top)
                                                    if (top.kind == MusicKind.Track) ui.playTrack(top) else ui.shuffleItem(top)
                                                }
                                                SearchTopResultCard(
                                                    title = top.title,
                                                    subtitle = when (top.kind) {
                                                        MusicKind.Artist -> stringResource(R.string.search_artist_kind)
                                                        MusicKind.Track, MusicKind.Album -> top.subtitle
                                                        else -> top.subtitle.ifBlank { stringResource(R.string.search_playlist_kind) }
                                                    }.let { if (HiddenArtists.hiding(top, hiddenArtists) != null) "$hiddenLabel · $it" else it },
                                                    imageModel = if (top.kind == MusicKind.Track) top.toSong().albumArtUriString else top.imageUrl,
                                                    round = top.kind == MusicKind.Artist,
                                                    onOpen = { if (top.kind == MusicKind.Track) play() else open(top) },
                                                    onPlay = play,
                                                    onMenu = { if (top.kind == MusicKind.Track) selected = top.toSong(top.id in saved) else showOptions(top) },
                                                )
                                            }
                                        }
                                        sections.forEach { (type, rows) ->
                                            item(contentType = "header") {
                                                SearchResultSectionHeader(
                                                    title = stringResource(type.labelRes()),
                                                    onOpen = { model.setSearchFilter(type) },
                                                )
                                            }
                                            itemsIndexed(rows, contentType = { _, item -> item.kind }) { at, item ->
                                                `in`.melo.presentation.components.RowSlot(at, rows.size) { row(item) }
                                            }
                                        }
                                    } else {
                                        itemsIndexed(results, contentType = { _, item -> item.kind }) { at, item ->
                                            `in`.melo.presentation.components.RowSlot(at, results.size) { row(item) }
                                        }
                                    }
                                }
                                ListScrollBar(listState, bottom = paddingValues.calculateBottomPadding() + MiniPlayerHeight)
                            }
                        }
                    }
                }
            }
        }
        if (!google && !`in`.melo.ui.theme.isBrutalDesign() && !`in`.melo.ui.glass.pagesUnderGlass()) Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(resolveMainScreenBottomGradientHeight(navBarCompactMode))
                .background(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.2f to Color.Transparent,
                            0.8f to MaterialTheme.colorScheme.surfaceContainerLowest,
                            1.0f to MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    )
                )
        )
    }
    SongOptionsHost(ui, navController, selected, emptyList(), searchQuery) { selected = null }
    MusicOptionsHost(ui, navController, optionsFor) { optionsFor = null }
}

private val SOURCE_SEGMENT_MIN_WIDTH = 92.dp

private fun SearchFilterType.labelRes(): Int = when (this) {
    SearchFilterType.ALL -> R.string.common_all
    SearchFilterType.SONGS -> R.string.library_tab_songs
    SearchFilterType.VIDEOS -> R.string.search_filter_videos
    SearchFilterType.ALBUMS -> R.string.library_tab_albums
    SearchFilterType.ARTISTS -> R.string.library_tab_artists
    SearchFilterType.PLAYLISTS -> R.string.library_tab_playlists
}

private fun SearchSource.labelRes(): Int = when (this) {
    SearchSource.All -> R.string.search_source_all
    SearchSource.Spotify -> R.string.search_source_spotify
    SearchSource.YouTubeMusic -> R.string.search_source_youtube_short
    SearchSource.Local -> R.string.search_source_device
    SearchSource.Addons -> R.string.search_source_addons
}

private fun SearchSource.iconRes(): Int = when (this) {
    SearchSource.All -> R.drawable.ic_melo_mark
    SearchSource.Spotify -> R.drawable.ic_source_spotify
    SearchSource.YouTubeMusic -> R.drawable.ic_source_youtube_music
    SearchSource.Local -> R.drawable.rounded_library_music_24
    SearchSource.Addons -> R.drawable.outline_high_quality_24
}

@Composable
private fun SearchSource.tint(): Color = when (this) {
    SearchSource.All -> MaterialTheme.colorScheme.primary
    SearchSource.Spotify -> Color(0xFF1DB954)
    SearchSource.YouTubeMusic -> Color(0xFFFF0033)
    SearchSource.Local -> MaterialTheme.colorScheme.onSurfaceVariant
    SearchSource.Addons -> MaterialTheme.colorScheme.tertiary
}

/** Asks the search screen to put the cursor in its field: a tap on the open Search tab, or a hold on it. */
object SearchFocus {
    // Replayed once, so a request made while the page is still opening is picked up when it lands.
    private val pending = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 1)
    val requests: kotlinx.coroutines.flow.SharedFlow<Unit> get() = pending

    fun request() { pending.tryEmit(Unit) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    internal fun consume() = pending.resetReplayCache()
}
