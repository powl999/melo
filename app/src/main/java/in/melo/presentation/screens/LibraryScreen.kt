/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.presentation.components.MeloPullToRefreshBox
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloAlpha
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import `in`.melo.presentation.components.MeloLargeTopBar
import `in`.melo.presentation.components.MeloChip
import `in`.melo.presentation.components.barMaterialColor
import `in`.melo.ui.theme.separator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import `in`.melo.presentation.components.HomeGradientTopBar
import `in`.melo.presentation.components.fadeUnderBar
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ime
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.R
import `in`.melo.MeloModel
import `in`.melo.data.HomeLibrary
import `in`.melo.data.LocalLibrary
import `in`.melo.data.Music
import `in`.melo.data.model.LibraryTabId
import `in`.melo.data.model.Song
import `in`.melo.data.model.SortOption
import `in`.melo.data.Listening
import `in`.melo.data.model.toAlbum
import `in`.melo.data.model.toArtist
import `in`.melo.data.model.toPlaylist
import `in`.melo.data.model.toSong
import `in`.melo.presentation.components.AlbumGridItemRedesigned
import `in`.melo.presentation.components.AlbumListItem
import `in`.melo.presentation.components.ArtistListItem
import `in`.melo.presentation.components.LibrarySortBottomSheet
import `in`.melo.presentation.components.ListeningStatusCard
import `in`.melo.presentation.components.ListeningShelfPlaceholder
import `in`.melo.presentation.navigation.navigateToTopLevelSafely
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.MeloTopActionsCapsule
import `in`.melo.presentation.components.MeloProfileAccountButton
import `in`.melo.presentation.components.homePress
import `in`.melo.presentation.components.MusicOptionsHost
import `in`.melo.presentation.components.PlaylistItem
import `in`.melo.presentation.components.PlaylistNameDialog
import `in`.melo.presentation.components.SongOptionsHost
import `in`.melo.presentation.components.subcomps.EnhancedSongListItem
import `in`.melo.presentation.components.subcomps.LibraryActionRow
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.playback.DownloadedTrack
import `in`.melo.playback.CollectionProgress
import `in`.melo.playback.failedCount
import `in`.melo.playback.isRunning
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.data.MusicKind
import `in`.melo.utils.formatSongCount
import `in`.melo.utils.matchesWords
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.ui.theme.GoogleSansRounded
import `in`.melo.ui.theme.LocalMeloDarkTheme
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.pluralStringResource
import `in`.melo.data.LibrarySource
import `in`.melo.data.filteredBySources
import `in`.melo.data.inCustomOrder
import `in`.melo.data.librarySourceOf
import `in`.melo.data.movedInOrder
import `in`.melo.data.sortedForLibrary
import `in`.melo.presentation.components.GridScrollBar
import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.components.ScrollLabels
import `in`.melo.presentation.components.rememberSortLabels
import `in`.melo.data.sourceCounts
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import `in`.melo.presentation.components.MeloTextField

private val accountTabs = listOf(LibraryTabId.PLAYLISTS, LibraryTabId.LIKED, LibraryTabId.ALBUMS, LibraryTabId.ARTISTS, LibraryTabId.LOCAL, LibraryTabId.DOWNLOADS)
/** Without a Spotify account there are no liked songs, saved albums or followed artists. */
private val guestTabs = listOf(LibraryTabId.PLAYLISTS, LibraryTabId.LOCAL, LibraryTabId.DOWNLOADS)

/** Sections whose rows are songs, so they can be picked together. */
private val trackTabs = setOf(LibraryTabId.LIKED, LibraryTabId.LOCAL, LibraryTabId.DOWNLOADS)

/** Every song sort, for the sections that hold songs. */
private val songSorts = listOf(
    SortOption.RecentlyPlayed, SortOption.MostPlayed, SortOption.SongTitleAZ, SortOption.SongTitleZA,
    SortOption.SongArtist, SortOption.SongArtistDesc, SortOption.SongAlbum, SortOption.SongAlbumDesc,
    SortOption.SongDuration, SortOption.SongDurationAsc, SortOption.AlbumReleaseYear, SortOption.AlbumReleaseYearAsc,
)

/** The first option of a tab is what it opens with until another is chosen. */
private fun sortOptions(tab: LibraryTabId): List<SortOption> = when (tab) {
    // The user's own arrangement first; a list never arranged keeps its usual order.
    LibraryTabId.PLAYLISTS -> listOf(
        SortOption.PlaylistCustom, SortOption.SongDateAdded, SortOption.SongDateAddedAsc,
        SortOption.MostPlayed, SortOption.RecentlyPlayed, SortOption.PlaylistNameAZ, SortOption.PlaylistNameZA,
    )
    // What is listened to most comes first; anything never played keeps its usual place below.
    LibraryTabId.ALBUMS -> listOf(
        SortOption.MostPlayed, SortOption.RecentlyPlayed, SortOption.SongDateAdded, SortOption.SongDateAddedAsc,
        SortOption.SongDefaultOrder, SortOption.AlbumTitleAZ, SortOption.AlbumTitleZA,
        SortOption.AlbumArtist, SortOption.AlbumArtistDesc,
        SortOption.AlbumReleaseYear, SortOption.AlbumReleaseYearAsc,
    )
    LibraryTabId.ARTISTS -> listOf(
        SortOption.MostPlayed, SortOption.RecentlyPlayed, SortOption.SongDateAdded, SortOption.SongDateAddedAsc,
        SortOption.SongDefaultOrder, SortOption.ArtistNameAZ, SortOption.ArtistNameZA,
    )
    // Liked songs open newest-liked first; another sort reads them all first.
    LibraryTabId.LIKED -> listOf(SortOption.SongDefaultOrder) + songSorts
    LibraryTabId.DOWNLOADS -> emptyList()
    // Newest file first, so a song just downloaded is at the top, ready to play.
    LibraryTabId.LOCAL -> listOf(SortOption.SongDateAdded, SortOption.SongDateAddedAsc) + songSorts
}

private const val LIBRARY_SORT_PREFERENCES = "library_sort"

private fun Music.matchesLibrarySearch(query: String): Boolean =
    query.isBlank() || matchesWords(query, title, subtitle, album)

private fun List<Music>.matchingLibrarySearch(query: String): List<Music> =
    if (query.isBlank()) this else filter { it.matchesLibrarySearch(query) }

/**
 * [compute] run off the main thread whenever [keys] change; null until the first result. The last
 * result stays while the next is worked out, so a list never blinks empty.
 */
@Composable
private fun <T> rememberOffMain(vararg keys: Any?, compute: () -> T): T? {
    var value by remember { mutableStateOf<T?>(null) }
    val latest by androidx.compose.runtime.rememberUpdatedState(compute)
    LaunchedEffect(*keys) { value = withContext(Dispatchers.Default) { latest() } }
    return value
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(model: MeloModel, navController: NavHostController, paddingValues: PaddingValues) {
    val ui = model.ui
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val library by model.library.collectAsStateWithLifecycle()
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val discovery by model.discovery.collectAsStateWithLifecycle()
    val youTubeAccount by model.youTubeAccount.collectAsStateWithLifecycle()
    val spotifyProfile by model.spotifyAccountProfile.collectAsStateWithLifecycle()
    val libraryTabs = if (discovery.spotifyEnabled) accountTabs else guestTabs
    var savedTab by rememberSaveable { mutableStateOf(0) }
    val pagerState = rememberPagerState(initialPage = savedTab.coerceIn(0, libraryTabs.lastIndex)) { libraryTabs.size }
    val tabRowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val requestedTab by ui.requestedLibraryTab.collectAsStateWithLifecycle()
    // Null is the landing page; a section is one of the tabs opened as a page of its own.
    var sectionKey by rememberSaveable { mutableStateOf<String?>(null) }
    val section = libraryTabs.firstOrNull { it.storageKey == sectionKey }
    LaunchedEffect(requestedTab) {
        val requested = libraryTabs.indexOfFirst { it.storageKey == requestedTab }
        if (requested >= 0) {
            pagerState.requestScrollToPage(requested)
            sectionKey = libraryTabs[requested].storageKey
            ui.requestedLibraryTab.value = null
        }
    }
    val currentTab = libraryTabs[pagerState.currentPage.coerceIn(0, libraryTabs.lastIndex)]
    var librarySearchOpen by rememberSaveable { mutableStateOf(false) }
    var librarySearchQuery by rememberSaveable { mutableStateOf("") }
    val searchKeyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    // Picking songs: the ids picked, or null while not picking.
    var selection by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(librarySearchOpen) {
        if (librarySearchOpen) {
            runCatching { searchFocusRequester.requestFocus(); searchKeyboard?.show() }
        } else searchKeyboard?.hide()
    }
    LaunchedEffect(currentTab) { librarySearchQuery = ""; selection = null }
    BackHandler(enabled = selection != null) { selection = null }
    BackHandler(enabled = librarySearchOpen && selection == null) {
        librarySearchOpen = false
        librarySearchQuery = ""
        searchKeyboard?.hide()
    }
    BackHandler(enabled = section != null && !librarySearchOpen && selection == null) { sectionKey = null }
    LaunchedEffect(section) { if (section == null) { librarySearchOpen = false; librarySearchQuery = ""; selection = null } }
    var importing by remember { mutableStateOf(false) }
    // Each tab's sort is kept between launches, as iOS keeps a library's sort.
    val context = androidx.compose.ui.platform.LocalContext.current
    val sortPreferences = remember { context.getSharedPreferences(LIBRARY_SORT_PREFERENCES, android.content.Context.MODE_PRIVATE) }
    var sortKeys by remember {
        mutableStateOf(sortPreferences.all.mapNotNull { (tab, key) -> (key as? String)?.let { tab to it } }.toMap())
    }
    var albumsAsList by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var creatingPlaylist by remember { mutableStateOf(false) }
    val localPlaylists by model.localPlaylists.collectAsStateWithLifecycle()
    val youTubePlaylists by model.youTubePlaylists.collectAsStateWithLifecycle()
    val youTubeLoading by model.youTubeLoading.collectAsStateWithLifecycle()
    val localTracks by model.localTracks.collectAsStateWithLifecycle()
    val prefs by model.libraryPrefs.prefs.collectAsStateWithLifecycle()
    val scanning by model.localSync.scanning.collectAsStateWithLifecycle()
    val scanResult by model.localSync.result.collectAsStateWithLifecycle()
    val folderIds = prefs.folderLinks.keys
    val hidden = prefs.hiddenTracks.keys
    val localTitle = stringResource(R.string.library_tab_local)
    val downloads by ui.downloads.collectAsStateWithLifecycle()
    val downloadCollections by ui.downloadCollections.collectAsStateWithLifecycle()
    val downloadsTitle = stringResource(R.string.library_tab_downloads)
    val searchQuery = librarySearchQuery.trim()
    val content = library.content

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.distinctUntilChanged().collect { savedTab = it }
    }
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage in libraryTabs.indices) tabRowState.animateScrollToItem(pagerState.currentPage)
    }

    val options = remember(currentTab) { sortOptions(currentTab) }
    fun sortOf(tab: LibraryTabId): SortOption = sortOptions(tab).let { tabOptions ->
        tabOptions.firstOrNull { it.storageKey == sortKeys[tab.storageKey] } ?: tabOptions.firstOrNull() ?: SortOption.SongDefaultOrder
    }
    val selectedSort = options.firstOrNull { it.storageKey == sortKeys[currentTab.storageKey] } ?: options.firstOrNull()
    fun sourcesOf(tab: LibraryTabId): Set<LibrarySource> = prefs.sourceFilters[tab.storageKey].orEmpty()
    val history by model.listeningHistory.entries.collectAsStateWithLifecycle()
    var listening by remember { mutableStateOf(emptyMap<String, Listening>()) }
    LaunchedEffect(localPlaylists, youTubePlaylists, content?.playlists, content?.albums, content?.artists, content?.savedTracks, localTracks, history.size, history.firstOrNull()?.playedAt) {
        listening = model.libraryListening(
            localPlaylists.map { it.asMusic() } + youTubePlaylists + content?.playlists.orEmpty() +
                content?.albums.orEmpty() + content?.artists.orEmpty() + localTracks + content?.savedTracks.orEmpty(),
        )
    }

    val allPlaylists = remember(localPlaylists, youTubePlaylists, content?.playlists) {
        localPlaylists.map { it.asMusic() } + youTubePlaylists + content?.playlists.orEmpty()
    }
    // "Date added" for collections is when this Library first saw them.
    LaunchedEffect(allPlaylists, content?.albums, content?.artists, content != null || !discovery.spotifyEnabled) {
        if (content != null || !discovery.spotifyEnabled) {
            model.libraryPrefs.noteSeen((allPlaylists + content?.albums.orEmpty() + content?.artists.orEmpty()).map(Music::id))
        }
    }
    val playlistSort = sortOf(LibraryTabId.PLAYLISTS)
    val playlistSources = sourcesOf(LibraryTabId.PLAYLISTS)
    val filteredPlaylists = rememberOffMain(allPlaylists, searchQuery, playlistSort, playlistSources, folderIds, listening, prefs.firstSeen, prefs.playlistOrder) {
        allPlaylists.filteredBySources(playlistSources, folderIds)
            .sortedForLibrary(playlistSort, listening, prefs.firstSeen, prefs.playlistOrder).matchingLibrarySearch(searchQuery)
    }
    val albumSort = sortOf(LibraryTabId.ALBUMS)
    val albumSources = sourcesOf(LibraryTabId.ALBUMS)
    val filteredAlbums = rememberOffMain(content?.albums, searchQuery, albumSort, albumSources, listening, prefs.firstSeen) {
        content?.albums.orEmpty().filteredBySources(albumSources, folderIds)
            .sortedForLibrary(albumSort, listening, prefs.firstSeen).matchingLibrarySearch(searchQuery)
    }
    val artistSort = sortOf(LibraryTabId.ARTISTS)
    val artistSources = sourcesOf(LibraryTabId.ARTISTS)
    val filteredArtists = rememberOffMain(content?.artists, searchQuery, artistSort, artistSources, listening, prefs.firstSeen) {
        content?.artists.orEmpty().filteredBySources(artistSources, folderIds)
            .sortedForLibrary(artistSort, listening, prefs.firstSeen).matchingLibrarySearch(searchQuery)
    }
    val localSort = sortOf(LibraryTabId.LOCAL)
    val filteredLocalTracks = rememberOffMain(localTracks, searchQuery, localSort, listening, hidden) {
        localTracks.filterNot { it.id in hidden }.sortedForLibrary(localSort, listening).matchingLibrarySearch(searchQuery)
    }
    val likedSort = sortOf(LibraryTabId.LIKED)
    val likedSources = sourcesOf(LibraryTabId.LIKED)
    val filteredLikedTracks = rememberOffMain(content?.savedTracks, searchQuery, likedSort, likedSources, listening, hidden) {
        content?.savedTracks.orEmpty().filterNot { it.id in hidden }.filteredBySources(likedSources, folderIds)
            .sortedForLibrary(likedSort, listening).matchingLibrarySearch(searchQuery)
    }
    // A search, a sort or a filter over Liked songs needs all of them, not the pages read so far.
    val likedNeedsAll = searchQuery.isNotBlank() || likedSort != SortOption.SongDefaultOrder || likedSources.isNotEmpty()
    LaunchedEffect(likedNeedsAll, content?.savedTracksLoaded, content?.savedTrackUris?.size) {
        if (likedNeedsAll && content != null && content.savedTracksLoaded < content.savedTrackUris.size) {
            model.loadMoreSavedTracks()
        }
    }
    val downloadSources = sourcesOf(LibraryTabId.DOWNLOADS)
    val filteredDownloadCollections = remember(downloadCollections, searchQuery, downloadSources, hidden) {
        downloadCollections.values.sortedBy { it.collection.item.title.lowercase() }.filter { entry ->
            val item = entry.collection.item
            (downloadSources.isEmpty() || librarySourceOf(item, folderIds) in downloadSources) &&
                !(item.kind == MusicKind.Track && item.id in hidden) &&
                (item.matchesLibrarySearch(searchQuery) ||
                    (searchQuery.isNotBlank() && entry.collection.tracks.any { it.matchesLibrarySearch(searchQuery) }))
        }
    }

    // What each section holds before its source filter, for the counts in the filter sheet.
    val sourceCounts = remember(currentTab, allPlaylists, content?.albums, content?.artists, content?.savedTracks, downloadCollections, folderIds) {
        when (currentTab) {
            LibraryTabId.PLAYLISTS -> allPlaylists
            LibraryTabId.ALBUMS -> content?.albums.orEmpty()
            LibraryTabId.ARTISTS -> content?.artists.orEmpty()
            LibraryTabId.LIKED -> content?.savedTracks.orEmpty()
            LibraryTabId.DOWNLOADS -> downloadCollections.values.map { it.collection.item }
            LibraryTabId.LOCAL -> emptyList()
        }.sourceCounts(folderIds)
    }
    val currentSources = sourcesOf(currentTab)
    // A section of one source has nothing to filter, unless a filter left from before needs undoing.
    val canFilter = sourceCounts.size > 1 || currentSources.isNotEmpty()
    fun setSources(tab: LibraryTabId, sources: Set<LibrarySource>) = model.libraryPrefs.setSources(tab.storageKey, sources)

    // The songs the current section shows, which "Select all" picks.
    val visibleTracks: List<Music> = when (currentTab) {
        LibraryTabId.LIKED -> filteredLikedTracks.orEmpty()
        LibraryTabId.LOCAL -> filteredLocalTracks.orEmpty()
        LibraryTabId.DOWNLOADS -> filteredDownloadCollections.filter { it.collection.item.kind == MusicKind.Track }.map { it.collection.item }
        else -> emptyList()
    }
    val selectedTracks = remember(selection, visibleTracks) { selection?.let { ids -> visibleTracks.filter { it.id in ids } }.orEmpty() }
    val toggle: (String) -> Unit = { id -> selection = selection?.let { if (id in it) it - id else it + id } }
    var addingSelection by remember { mutableStateOf<List<Music>?>(null) }

    val open: (Music) -> Unit = { navController.openMusic(ui, it) }
    var optionsFor by remember { mutableStateOf<Music?>(null) }
    val pin: (Music) -> Unit = {
        // The long-click handler of the card already vibrates.
        optionsFor = it
    }

    val suggestions = remember(allPlaylists, content?.albums, content?.artists, listening) {
        (allPlaylists + content?.albums.orEmpty() + content?.artists.orEmpty())
            .sortedWith(compareByDescending<Music> { listening[it.id]?.lastPlayed ?: 0L }.thenByDescending { listening[it.id]?.plays ?: 0 })
            .take(GridMaxColumns * 2)
    }
    val recentlyPlayed = remember(history) { history.map { it.track }.distinctBy { it.id }.take(15) }
    val recentlyAdded = remember(localTracks, content?.savedTracks, hidden) {
        localTracks.filterNot { it.id in hidden }.sortedByDescending { it.addedAt }.take(15)
            .ifEmpty { content?.savedTracks.orEmpty().filterNot { it.id in hidden }.take(15) }
    }

    // A playlist made from a folder picked here, as the import dialog does.
    val failedImport = stringResource(R.string.import_failed)
    val folderPermissionDenied = stringResource(R.string.import_folder_permission)
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            try { navController.openMusic(ui, model.importFolder(uri)) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { model.showMessage((failure as? IllegalArgumentException)?.message ?: failedImport) }
        }
    }
    val folderPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { model.refreshLocalTracks(); folderPicker.launch(null) }
        else model.showMessage(folderPermissionDenied)
    }

    val spotifyName = stringResource(R.string.library_source_spotify)
    val youTubeName = stringResource(R.string.library_source_youtube)
    val refreshingSources = buildList {
        if (library.loading && content != null) add(spotifyName)
        if (youTubeLoading) add(youTubeName)
    }
    val storedBytes by ui.downloadsStoredBytes.collectAsStateWithLifecycle()
    val moreActions = LibraryMoreActions(
        onSelect = if (currentTab in trackTabs && visibleTracks.isNotEmpty()) ({ selection = emptySet() }) else null,
        onNewFolderPlaylist = if (currentTab == LibraryTabId.PLAYLISTS) ({
            if (model.localLibrary.hasPermission()) folderPicker.launch(null) else folderPermission.launch(LocalLibrary.PERMISSION)
        }) else null,
        onImport = if (currentTab == LibraryTabId.PLAYLISTS) ({ importing = true }) else null,
        onRefreshSpotify = if (discovery.spotifyEnabled) ({ model.refreshSpotifyLibrary() }) else null,
        onRefreshYouTube = if (youTubeAccount != null) ({ model.refreshYouTubeLibrary() }) else null,
        onRescan = { model.refreshLocalTracks(report = true) },
        onRefreshAll = model::refreshAllLibrary,
        onStorage = if (currentTab == LibraryTabId.DOWNLOADS) ({ navController.navigateSafely(Screen.DownloadedSongs.route) }) else null,
        stored = storedBytes.takeIf { it > 0 }?.let(::formatSize),
        onSettings = { navController.navigateSafely(Screen.SettingsCategory.createRoute("library")) },
    )

    val gradientColors = if (LocalMeloDarkTheme.current) {
        listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = MeloAlpha.Tertiary), Color.Transparent)
    } else {
        listOf(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = MeloAlpha.Divider), Color.Transparent)
    }
    val gradientBrush = remember(gradientColors) { Brush.verticalGradient(colors = gradientColors) }
    val headerContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = MeloAlpha.Disabled)

    // The large "Library" title shrinks into a small one on a see-through bar as the
    // shelves scroll; the tab chips stay pinned under it on the same material.
    // Each section opens with its title large.
    val sectionBar = if (google || brutal) androidx.compose.runtime.key(sectionKey) { androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior() } else null
    val toggleSearch: () -> Unit = {
        if (librarySearchOpen) {
            librarySearchOpen = false
            librarySearchQuery = ""
            searchKeyboard?.hide()
        } else librarySearchOpen = true
    }
    val shuffleSection: () -> Unit = shuffle@{
        if (currentTab == LibraryTabId.DOWNLOADS) {
            ui.playSongsShuffled(downloads.values.filter { it.isComplete && it.track.id !in hidden && it.track.matchesLibrarySearch(searchQuery) }.map { it.track.toSong() }, downloadsTitle)
            return@shuffle
        }
        if (currentTab == LibraryTabId.LOCAL) {
            ui.playSongsShuffled(filteredLocalTracks.orEmpty().map { it.toSong() }, localTitle)
            return@shuffle
        }
        if (content == null) return@shuffle
        when (currentTab) {
            LibraryTabId.LIKED -> ui.playSongsShuffled(filteredLikedTracks.orEmpty().map { it.toSong() }, ui.likedSongs.title)
            LibraryTabId.ALBUMS -> filteredAlbums.orEmpty().randomOrNull()?.let(ui::shuffleItem)
            LibraryTabId.ARTISTS -> filteredArtists.orEmpty().randomOrNull()?.let(ui::shuffleItem)
            else -> Unit
        }
    }
    val downloadsTab: @Composable () -> Unit = {
        DownloadsTab(
            ui, navController, downloadsTitle,
            paddingValues.calculateBottomPadding() + MiniPlayerHeight + 24.dp + if (selection != null && !brutal) 72.dp else 0.dp,
            filteredDownloadCollections, searchQuery, selection, toggle,
            filtered = downloadSources.isNotEmpty(), onClearFilter = { setSources(LibraryTabId.DOWNLOADS, emptySet()) }, onBrowse = { sectionKey = null },
        )
    }
    val landingState = rememberLazyListState()
    val pickAll: () -> Unit = { selection = visibleTracks.mapTo(HashSet(), Music::id) }
    // The same title bar as Home, Explore and Podcasts: large title beside the actions,
    // staying put (and full size) while the shelves scroll under it.
    val tabBar: @Composable () -> Unit = {
        HomeGradientTopBar(
            tab = Screen.Library.route,
            onSettingsClick = { navController.navigateSafely(Screen.Settings.route) },
            onHistoryClick = { navController.navigateSafely(Screen.History.route) },
            profileImageUrl = youTubeAccount?.photoUrl,
            profileName = youTubeAccount?.name,
            profileHandle = youTubeAccount?.handle,
            spotifyConnected = discovery.spotifyEnabled,
            spotifyProfile = spotifyProfile,
            onProfileClick = { navController.navigateSafely(Screen.SettingsCategory.createRoute("account")) },
            transparentContainer = true,
            settingsButtonDirect = true,
            title = stringResource(section?.titleRes ?: R.string.library_screen_title),
        )
    }
    Scaffold(
        modifier = Modifier
            .background(brush = gradientBrush)
            .then(if (sectionBar != null && section != null) Modifier.nestedScroll(sectionBar.nestedScrollConnection) else Modifier),
        containerColor = `in`.melo.presentation.components.pageBackground(),
        floatingActionButton = {
            // Material 3: a new playlist is the Playlists tab's primary action, so it gets the FAB.
            if (`in`.melo.ui.theme.isMaterialDesign() && section != null && currentTab == LibraryTabId.PLAYLISTS && selection == null) {
                // It sits above the mini player only while one is showing.
                val fabHasSong by model.ui.derivedHasSong.collectAsStateWithLifecycle()
                `in`.melo.presentation.material.GoogleFabMenu(
                    description = stringResource(R.string.library_cd_create_new_playlist),
                    actions = listOf(
                        `in`.melo.presentation.material.GoogleQuickAction(MeloIcons.Link, stringResource(R.string.playlist_import)) { importing = true },
                        `in`.melo.presentation.material.GoogleQuickAction(MeloIcons.Add, stringResource(R.string.spotify_playlist_new)) { creatingPlaylist = true },
                    ),
                    modifier = Modifier.padding(
                        bottom = paddingValues.calculateBottomPadding() + if (fabHasSong) MiniPlayerHeight else 0.dp
                    ),
                )
            }
        },
        topBar = {
            // No fill behind the header: the list starts below it, so nothing ever runs under it.
            val accent = `in`.melo.presentation.brutal.brutalTabColor(Screen.Library.route)
            if (brutal && section == null) `in`.melo.presentation.brutal.BrutalStatusStrip(accent, { landingState.canScrollBackward })
            else if (brutal && selection != null) `in`.melo.presentation.brutal.BrutalPickingBand(
                count = selectedTracks.size,
                allPicked = selectedTracks.size >= visibleTracks.size,
                onPickAll = pickAll,
                onPickNone = { selection = emptySet() },
                onDone = { selection = null },
            )
            else if (brutal && section != null && sectionBar != null) `in`.melo.presentation.brutal.BrutalSectionBand(
                title = stringResource(section.titleRes),
                accent = accent,
                onBack = { sectionKey = null },
                onSearch = toggleSearch,
                onSort = if (options.isNotEmpty() || canFilter) ({ showSortSheet = true }) else null,
                onMore = { showMoreMenu = true },
                moreMenu = { LibraryMoreMenu(showMoreMenu, moreActions) { showMoreMenu = false } },
                search = if (librarySearchOpen) `in`.melo.presentation.brutal.BrutalSectionSearch(
                    librarySearchQuery, { librarySearchQuery = it }, searchFocusRequester, { searchKeyboard?.hide() },
                ) else null,
                onShuffle = if (currentTab != LibraryTabId.PLAYLISTS) shuffleSection else null,
                filter = LibrarySource.entries.filter { it in currentSources }.map { it.label() }.joinToString(", ").ifEmpty { null },
                onFilter = { showSortSheet = true },
                onClearFilter = { setSources(currentTab, emptySet()) },
                onNew = if (currentTab == LibraryTabId.PLAYLISTS) ({ creatingPlaylist = true }) else null,
                onImport = { importing = true },
                scroll = sectionBar,
            )
            else if (sectionBar != null && section != null) androidx.compose.runtime.CompositionLocalProvider(`in`.melo.presentation.material.LocalPageBar provides sectionBar) {
                `in`.melo.presentation.material.GoogleSectionBar(
                    title = stringResource(section.titleRes),
                    picked = if (selection != null) selectedTracks.size else null,
                    allPicked = selectedTracks.size >= visibleTracks.size,
                    onBack = { sectionKey = null },
                    onSearch = toggleSearch,
                    onSort = if (options.isNotEmpty() || canFilter) ({ showSortSheet = true }) else null,
                    sorted = currentSources.isNotEmpty(),
                    onMore = { showMoreMenu = true },
                    moreMenu = { LibraryMoreMenu(showMoreMenu, moreActions) { showMoreMenu = false } },
                    onPickAll = pickAll,
                    onPickNone = { selection = emptySet() },
                    onDonePicking = { selection = null },
                )
            } else Column {
                tabBar()
            }
        }
    ) { inner ->
        val bottomPadding = paddingValues.calculateBottomPadding() + MiniPlayerHeight + 24.dp
        Box(Modifier.padding(top = if (section == null) 0.dp else inner.calculateTopPadding()).fillMaxSize()) {
            Column(Modifier.background(if (`in`.melo.presentation.components.LocalAmbientBackground.current) Color.Transparent else headerContainerColor).fillMaxSize()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = `in`.melo.presentation.components.pageBackground(),
                    shape = androidx.compose.ui.graphics.RectangleShape
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (section != null && !google && !brutal) androidx.compose.animation.Crossfade(selection != null, label = "libraryHeader") { picking ->
                            if (picking) SelectionHeader(
                                count = selectedTracks.size,
                                total = visibleTracks.size,
                                onSelectAll = pickAll,
                                onClearAll = { selection = emptySet() },
                                onDone = { selection = null },
                            ) else Row(
                                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LibraryActionRow(
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                                    onMainActionClick = {
                                        if (currentTab == LibraryTabId.PLAYLISTS) { creatingPlaylist = true; return@LibraryActionRow }
                                        shuffleSection()
                                    },
                                    iconRotation = 0f,
                                    showSearchButton = true,
                                    isSearchOpen = librarySearchOpen,
                                    onSearchClick = toggleSearch,
                                    showSortButton = options.isNotEmpty() || canFilter,
                                    onSortClick = { showSortSheet = true },
                                    isPlaylistTab = currentTab == LibraryTabId.PLAYLISTS,
                                    // Import moved into the "more" menu, beside the folder playlist.
                                    showImportButton = false,
                                    onImportM3uClick = { importing = true },
                                    isShuffleEnabled = stable.isShuffleEnabled,
                                    sortBadge = currentSources.isNotEmpty(),
                                    onMoreClick = { showMoreMenu = true },
                                    moreMenu = { LibraryMoreMenu(showMoreMenu, moreActions) { showMoreMenu = false } },
                                )
                            }
                        }
                        if (section != null) {
                            if (google) {
                                val names = LibrarySource.entries.filter { it in currentSources }.map { it.label() }
                                if (selection == null) `in`.melo.presentation.material.GoogleSectionActions(
                                    onShuffle = if (currentTab != LibraryTabId.PLAYLISTS) shuffleSection else null,
                                    filter = names.joinToString(", ").ifEmpty { null },
                                    onFilter = { showSortSheet = true },
                                    onClearFilter = { setSources(currentTab, emptySet()) },
                                )
                            } else if (!brutal) ActiveFilterCapsule(
                                sources = currentSources,
                                onOpen = { showSortSheet = true },
                                onClear = { setSources(currentTab, emptySet()) },
                            )
                            LibraryStatusLine(refreshingSources, scanning, scanResult, model.localSync::clearResult)
                        }
                        // Neo-Brutalism has its field in the band.
                        if (librarySearchOpen && !brutal) {
                            if (google) `in`.melo.presentation.material.GoogleSearchField(
                                query = librarySearchQuery,
                                onQueryChange = { librarySearchQuery = it },
                                placeholder = stringResource(R.string.library_search_hint, stringResource(currentTab.titleRes)),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                                focusRequester = searchFocusRequester,
                                onSubmit = { searchKeyboard?.hide() },
                            ) else MeloTextField(
                                value = librarySearchQuery,
                                onValueChange = { librarySearchQuery = it },
                                modifier = Modifier.fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                                    .focusRequester(searchFocusRequester),
                                singleLine = true,
                                label = {
                                    Text(
                                        stringResource(R.string.library_search_hint, stringResource(currentTab.titleRes)),
                                        maxLines = 1,
                                    )
                                },
                                leadingIcon = { Icon(MeloIcons.Search, contentDescription = null) },
                                trailingIcon = if (librarySearchQuery.isNotEmpty()) ({
                                    Box(
                                        modifier = Modifier.size(48.dp).clickable(role = Role.Button) { librarySearchQuery = "" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            MeloIcons.Close,
                                            contentDescription = stringResource(R.string.playlist_filter_clear),
                                        )
                                    }
                                }) else null,
                                shape = MeloLayout.PillShape,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { searchKeyboard?.hide() }),
                            )
                        }
                        // Room under the last row for the selection capsule over the mini player.
                        val listBottom = if (selection != null && !brutal) bottomPadding + 72.dp else bottomPadding
                        MeloPullToRefreshBox(
                            isRefreshing = ((library.loading || youTubeLoading) && content != null) || scanning,
                            onRefresh = model::refreshAllLibrary,
                            modifier = Modifier.fillMaxSize(),
                            indicatorTop = inner.calculateTopPadding(),
                        ) {
                            if (section == null) {
                                LibraryLanding(
                                    ui = ui,
                                    band = tabBar,
                                    state = landingState,
                                    tabs = libraryTabs,
                                    suggestions = suggestions,
                                    recentlyPlayed = recentlyPlayed,
                                    recentlyAdded = recentlyAdded,
                                    bottom = bottomPadding,
                                    top = inner.calculateTopPadding(),
                                    onOpenSection = { tab ->
                                        pagerState.requestScrollToPage(libraryTabs.indexOf(tab))
                                        sectionKey = tab.storageKey
                                    },
                                    onImport = { importing = true },
                                    onOpen = open,
                                    onLongPress = pin,
                                    counts = mapOf(
                                        LibraryTabId.PLAYLISTS to allPlaylists.size,
                                        LibraryTabId.LIKED to (content?.savedTrackCount ?: 0),
                                        LibraryTabId.ALBUMS to content?.albums.orEmpty().size,
                                        LibraryTabId.ARTISTS to content?.artists.orEmpty().size,
                                        LibraryTabId.LOCAL to localTracks.size,
                                        LibraryTabId.DOWNLOADS to downloadCollections.size,
                                    ),
                                )
                            } else if (currentTab == LibraryTabId.DOWNLOADS && content == null) {
                                downloadsTab()
                            } else if (content == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (library.loading) ListeningShelfPlaceholder()
                                    else ListeningStatusCard(
                                        stringResource(R.string.melo_library_error_title),
                                        library.error ?: stringResource(R.string.lib_unavailable),
                                        stringResource(R.string.melo_retry), model::refreshLibrary,
                                        Modifier.padding(24.dp)
                                    )
                                }
                            } else {
                                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), userScrollEnabled = false) { page ->
                                    val tab = libraryTabs[page]
                                    val isEmpty = when (tab) {
                                        LibraryTabId.PLAYLISTS -> allPlaylists.isEmpty()
                                        LibraryTabId.LIKED -> content.savedTrackCount == 0
                                        LibraryTabId.ALBUMS -> content.albums.isEmpty()
                                        LibraryTabId.ARTISTS -> content.artists.isEmpty()
                                        else -> false
                                    }
                                    // Null while the section's list is first worked out: show nothing rather than "empty".
                                    val shown: List<Any>? = when (tab) {
                                        LibraryTabId.PLAYLISTS -> filteredPlaylists
                                        LibraryTabId.LIKED -> filteredLikedTracks
                                        LibraryTabId.ALBUMS -> filteredAlbums
                                        LibraryTabId.ARTISTS -> filteredArtists
                                        LibraryTabId.DOWNLOADS -> filteredDownloadCollections
                                        LibraryTabId.LOCAL -> filteredLocalTracks
                                    }
                                    val stillReading = tab == LibraryTabId.LIKED && content.savedTracksLoaded < content.savedTrackUris.size
                                    val filterHidesAll = tab != LibraryTabId.DOWNLOADS && sourcesOf(tab).isNotEmpty() && shown?.isEmpty() == true && !stillReading
                                    if (shown == null && !isEmpty) {
                                        Box(Modifier.fillMaxSize())
                                    } else if (searchQuery.isNotBlank() && shown?.isEmpty() == true && !stillReading && tab != LibraryTabId.DOWNLOADS &&
                                        !(tab == LibraryTabId.LOCAL && !model.localLibrary.hasPermission())) {
                                        LibrarySearchEmptyState(searchQuery, Modifier.fillMaxSize())
                                    } else if (isEmpty) {
                                        ListeningStatusCard(
                                            stringResource(R.string.melo_empty_library_title),
                                            stringResource(if (tab == LibraryTabId.PLAYLISTS) R.string.melo_empty_playlists_body else R.string.melo_empty_library_body),
                                            stringResource(if (tab == LibraryTabId.PLAYLISTS) R.string.melo_create_playlist else R.string.melo_discover),
                                            { if (tab == LibraryTabId.PLAYLISTS) creatingPlaylist = true
                                              else navController.navigateToTopLevelSafely(Screen.Search.route) },
                                            Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                                        )
                                    } else if (filterHidesAll) {
                                        ListeningStatusCard(
                                            stringResource(R.string.library_filter_empty_title),
                                            stringResource(R.string.library_filter_empty_body),
                                            stringResource(R.string.library_filter_clear),
                                            { setSources(tab, emptySet()) },
                                            Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                                        )
                                    } else androidx.compose.runtime.key(sortOf(tab).storageKey) { when (tab) {
                                        // Keyed on the sort: a new sort starts the list from its top.
                                        LibraryTabId.PLAYLISTS -> PlaylistsTab(
                                            playlists = filteredPlaylists.orEmpty(),
                                            labels = rememberSortLabels(filteredPlaylists.orEmpty(), playlistSort, prefs.firstSeen),
                                            reorderable = playlistSort == SortOption.PlaylistCustom,
                                            folderIds = folderIds,
                                            bottom = listBottom, open = open, onLongPress = pin,
                                            onMove = { visible, from, to ->
                                                val full = allPlaylists.inCustomOrder(model.libraryPrefs.prefs.value.playlistOrder).map(Music::id)
                                                model.libraryPrefs.setPlaylistOrder(movedInOrder(full, visible, from, to))
                                            },
                                        )
                                        LibraryTabId.LIKED -> LikedTab(model, ui, navController, content, filteredLikedTracks.orEmpty(),
                                            rememberSortLabels(filteredLikedTracks.orEmpty(), likedSort, count = if (searchQuery.isBlank() && likedSources.isEmpty()) content.savedTrackUris.size else 0), listBottom, searchQuery, likedNeedsAll, selection, toggle)
                                        LibraryTabId.ALBUMS -> AlbumsTab(filteredAlbums.orEmpty(), rememberSortLabels(filteredAlbums.orEmpty(), albumSort, prefs.firstSeen), albumsAsList, ui, listBottom, open, pin)
                                        LibraryTabId.ARTISTS -> ArtistsTab(filteredArtists.orEmpty(), rememberSortLabels(filteredArtists.orEmpty(), artistSort, prefs.firstSeen), listBottom, open, pin)
                                        LibraryTabId.DOWNLOADS -> downloadsTab()
                                        LibraryTabId.LOCAL -> LocalTab(model, ui, navController, filteredLocalTracks.orEmpty(), rememberSortLabels(filteredLocalTracks.orEmpty(), localSort), localTitle, listBottom, searchQuery, selection, toggle)
                                    } }
                                }
                            }
                        }
                    }
                }
            }
            // What can be done with the picked songs, floating over the list above the mini player.
            val removeLabel = when (currentTab) {
                LibraryTabId.LIKED -> stringResource(R.string.library_bulk_remove_liked)
                LibraryTabId.DOWNLOADS -> stringResource(R.string.library_bulk_remove_download)
                else -> null
            }
            val bulkActions = buildList {
                add(BulkAction(stringResource(R.string.library_bulk_add_playlist), MeloIcons.PlaylistAdd) { addingSelection = selectedTracks })
                add(BulkAction(stringResource(R.string.library_bulk_queue), MeloIcons.QueueMusic) {
                    ui.addTracksToQueue(selectedTracks); selection = null
                })
                if (currentTab == LibraryTabId.LIKED) add(BulkAction(stringResource(R.string.library_bulk_download), MeloIcons.Download) {
                    ui.downloadTracks(selectedTracks); selection = null
                })
                if (currentTab != LibraryTabId.DOWNLOADS) add(BulkAction(stringResource(R.string.library_bulk_hide), MeloIcons.VisibilityOff) {
                    model.libraryPrefs.hide(selectedTracks)
                    ui.sendToast(context.resources.getQuantityString(R.plurals.library_bulk_hidden, selectedTracks.size, selectedTracks.size))
                    selection = null
                })
                if (removeLabel != null) add(BulkAction(removeLabel, MeloIcons.Delete, destructive = true) {
                    val picked = selectedTracks
                    if (currentTab == LibraryTabId.LIKED) picked.forEach(model::toggleFavorite)
                    else picked.forEach(ui::removeDownloads)
                    ui.sendToast(context.resources.getQuantityString(R.plurals.library_bulk_removed, picked.size, picked.size))
                    selection = null
                })
            }
            SelectionActionCapsule(
                visible = selection != null,
                enabled = selectedTracks.isNotEmpty(),
                actions = bulkActions,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = paddingValues.calculateBottomPadding() + if (brutal) 0.dp else MiniPlayerHeight + 12.dp),
            )
        }
    }

    MusicOptionsHost(ui, navController, optionsFor) { optionsFor = null }
    addingSelection?.let { picked ->
        `in`.melo.presentation.components.AddToLocalPlaylistSheet(
            item = Music("library:selection", pluralStringResource(R.plurals.library_selected_count, picked.size, picked.size), "", MusicKind.Track),
            ui = ui,
            tracks = picked,
            onDismiss = { addingSelection = null; selection = null },
        )
    }
    if (importing) `in`.melo.presentation.components.ImportPlaylistDialog(model, onDismiss = { importing = false }) { imported ->
        importing = false
        navController.openMusic(ui, imported)
    }
    if (creatingPlaylist) `in`.melo.presentation.components.SpotifyPlaylistEditor(model, onDismiss = { creatingPlaylist = false },
        onSaved = { created -> created?.let { ui.register(it); navController.openMusic(ui, it) } })

    if (showSortSheet && (options.isNotEmpty() || canFilter)) {
        LibrarySortBottomSheet(
            title = stringResource(if (canFilter) R.string.library_sort_filter_title else R.string.library_cd_sort_options),
            options = options,
            selectedOption = selectedSort,
            onDismiss = { showSortSheet = false },
            onOptionSelected = { option ->
                sortKeys = sortKeys + (currentTab.storageKey to option.storageKey)
                sortPreferences.edit().putString(currentTab.storageKey, option.storageKey).apply()
            },
            showViewToggle = currentTab == LibraryTabId.ALBUMS,
            viewSectionTitle = stringResource(R.string.view_section),
            viewToggleLabel = stringResource(R.string.view_as_list),
            viewToggleChecked = albumsAsList,
            onViewToggleChange = { albumsAsList = it },
            sourceToggleContent = if (canFilter) ({
                SourceFilterRows(sourceCounts, currentSources) { setSources(currentTab, it) }
            }) else null,
        )
    }
}

/** Neo-Brutalism's rows begin right under the band's line. */
@Composable
private fun listTop(): Dp = if (`in`.melo.ui.theme.isBrutalDesign()) 0.dp else 4.dp

@Composable
private fun PlaylistsTab(
    playlists: List<Music>,
    labels: ScrollLabels,
    reorderable: Boolean,
    folderIds: Set<String>,
    bottom: Dp,
    open: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
    onMove: (visible: List<String>, from: Int, to: Int) -> Unit,
) {
    // The rows move under the finger at once; the order is saved as they do.
    var rows by remember(playlists) { mutableStateOf(playlists) }
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val start = rows.indexOfFirst { it.id == from.key }
        val end = rows.indexOfFirst { it.id == to.key }
        if (start < 0 || end < 0) return@rememberReorderableLazyListState
        onMove(rows.map(Music::id), start, end)
        rows = rows.toMutableList().apply { add(end, removeAt(start)) }
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = listTop(), bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
        ) {
            if (reorderable && rows.size > 1) item(key = "reorder_hint") {
                Text(
                    stringResource(R.string.library_reorder_hint),
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(rows, key = { _, item -> item.id }, contentType = { _, item -> item.kind }) { index, item ->
                ReorderableItem(reorderState, key = item.id, enabled = reorderable) { dragging ->
                    `in`.melo.presentation.components.RowSlot(index, rows.size) {
                    val lift by androidx.compose.animation.core.animateDpAsState(if (dragging && !`in`.melo.ui.theme.isBrutalDesign()) 6.dp else 0.dp, label = "playlistLift")
                    Surface(
                        color = if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                        shadowElevation = lift,
                        shape = MeloLayout.CardShape,
                    ) {
                        PlaylistItem(
                            playlist = item.toPlaylist(),
                            onClick = { open(item) },
                            onLongPress = { onLongPress(item) },
                            isFolder = item.id in folderIds,
                            trailing = if (reorderable) ({
                                Box(
                                    Modifier.size(if (`in`.melo.ui.theme.isMaterialDesign() || `in`.melo.ui.theme.isBrutalDesign()) 48.dp else 40.dp).draggableHandle(
                                        onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(MeloIcons.DragHandle, stringResource(R.string.reorder), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }) else null,
                        )
                    }
                    }
                }
            }
        }
        ListScrollBar(listState, labels, bottom = bottom)
    }
}

@Composable
private fun AlbumsTab(
    albums: List<Music>,
    labels: ScrollLabels,
    asList: Boolean,
    ui: PlayerViewModel,
    bottom: Dp,
    open: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
) {
    if (!asList && `in`.melo.ui.theme.isBrutalDesign()) `in`.melo.presentation.brutal.BrutalLazyGrid(brutalCards(albums, ui, open, onLongPress), bottom, labels = labels)
    else if (asList) {
        val listState = rememberLazyListState()
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = listTop(), bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
            ) {
                itemsIndexed(albums, key = { _, item -> item.id }, contentType = { _, _ -> "album" }) { index, item ->
                    `in`.melo.presentation.components.RowSlot(index, albums.size) {
                        AlbumListItem(
                            album = item.toAlbum(),
                            albumColorSchemePairFlow = ui.getAlbumColorSchemeFlow(item.imageUrl.orEmpty()),
                            onClick = { open(item) },
                            onLongPress = { onLongPress(item) },
                        )
                    }
                }
            }
            ListScrollBar(listState, labels, bottom = bottom)
        }
    } else {
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        Box(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = MeloLayout.Space4, end = MeloLayout.Space4, top = 4.dp, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(if (`in`.melo.presentation.components.LocalCompactLists.current) 8.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(if (`in`.melo.presentation.components.LocalCompactLists.current) 8.dp else 14.dp),
            ) {
                items(albums, key = Music::id) { item ->
                    AlbumGridItemRedesigned(
                        album = item.toAlbum(),
                        albumColorSchemePairFlow = ui.getAlbumColorSchemeFlow(item.imageUrl.orEmpty()),
                        onClick = { open(item) },
                        onLongPress = { onLongPress(item) },
                    )
                }
            }
            GridScrollBar(gridState, labels, bottom = bottom)
        }
    }
}

@Composable
private fun ArtistsTab(artists: List<Music>, labels: ScrollLabels, bottom: Dp, open: (Music) -> Unit, onLongPress: (Music) -> Unit) {
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = listTop(), bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
        ) {
            itemsIndexed(artists, key = { _, item -> item.id }, contentType = { _, _ -> "artist" }) { index, item ->
                `in`.melo.presentation.components.RowSlot(index, artists.size) {
                    ArtistListItem(artist = item.toArtist(), onClick = { open(item) }, onLongPress = { onLongPress(item) })
                }
            }
        }
        ListScrollBar(listState, labels, bottom = bottom)
    }
}

@Composable
private fun LikedTab(
    model: MeloModel,
    ui: PlayerViewModel,
    navController: NavHostController,
    content: HomeLibrary,
    tracks: List<Music>,
    labels: ScrollLabels,
    bottom: Dp,
    searchQuery: String,
    readingAll: Boolean,
    selection: Set<String>?,
    onToggle: (String) -> Unit,
) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    val downloadCollections by ui.downloadCollections.collectAsStateWithLifecycle()
    val library by model.library.collectAsStateWithLifecycle()
    val songs = remember(tracks, saved) { tracks.map { it.toSong(it.id in saved) } }
    var selected by remember { mutableStateOf<Song?>(null) }
    val listState = rememberLazyListState()
    val moreToRead = content.savedTracksLoaded < content.savedTrackUris.size
    LaunchedEffect(listState, content.savedTracksLoaded, content.savedTrackUris.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (!readingAll && last >= songs.size - 12 && moreToRead) model.loadMoreSavedTracks()
            }
    }
    if (readingAll && songs.isEmpty() && moreToRead) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { MeloSpinner() }
    } else if (searchQuery.isBlank() && songs.isEmpty() && content.savedTrackUris.isNotEmpty() &&
        library.error != null && !library.loading) {
        // The saved-track URIs are known but Spotify refused their metadata: say so and retry,
        // instead of leaving an empty list that looks like an empty library.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ListeningStatusCard(
                stringResource(R.string.melo_library_error_title),
                library.error ?: stringResource(R.string.lib_unavailable),
                stringResource(R.string.melo_retry), model::refreshLibrary,
                Modifier.padding(24.dp),
            )
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = listTop(), bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
            ) {
                if (searchQuery.isBlank() && selection == null && songs.isNotEmpty() && ui.likedSongs.id !in downloadCollections) {
                    item(key = "liked_download_all") {
                        if (`in`.melo.ui.theme.isBrutalDesign()) `in`.melo.presentation.brutal.BrutalPageLine(
                            MeloIcons.DownloadForOffline, stringResource(R.string.download_all), { ui.downloadItem(ui.likedSongs) },
                        ) else TextButton(
                            onClick = { ui.downloadItem(ui.likedSongs) },
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            Icon(MeloIcons.DownloadForOffline, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.download_all))
                        }
                    }
                }
                itemsIndexed(songs, key = { index, song -> "$index-${song.id}" }, contentType = { _, _ -> "song" }) { index, song ->
                    val current = stable.currentSong?.id == song.id
                    `in`.melo.presentation.components.RowSlot(index, songs.size) { EnhancedSongListItem(
                        song = song,
                        isPlaying = current && stable.isPlaying,
                        isCurrentSong = current,
                        isSelectionMode = selection != null,
                        isSelected = selection?.contains(song.id) == true,
                        onMoreOptionsClick = { selected = it },
                        onLongPress = { if (selection != null) onToggle(song.id) else selected = song },
                        onClick = { if (selection != null) onToggle(song.id) else ui.playSongs(songs, song, ui.likedSongs.title) },
                    ) }
                }
                // Pages still being read for a sort or filter: say so at the list's end.
                if (readingAll && moreToRead) item(key = "liked_reading") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { MeloSpinner() }
                }
            }
            ListScrollBar(listState, labels, bottom = bottom)
        }
    }
    SongOptionsHost(ui, navController, selected, songs, ui.likedSongs.title) { selected = null }
}

@Composable
private fun LocalTab(
    model: MeloModel,
    ui: PlayerViewModel,
    navController: NavHostController,
    tracks: List<Music>,
    labels: ScrollLabels,
    title: String,
    bottom: Dp,
    searchQuery: String,
    selection: Set<String>?,
    onToggle: (String) -> Unit,
) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(model.localLibrary.hasPermission()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (granted) model.refreshLocalTracks(report = true)
    }
    val songs = remember(tracks) { tracks.map { it.toSong() } }
    var selected by remember { mutableStateOf<Song?>(null) }
    when {
        !allowed && `in`.melo.ui.theme.isMaterialDesign() -> `in`.melo.presentation.material.GoogleStateView(
            MeloIcons.Folder, stringResource(R.string.local_permission_title), Modifier.padding(top = 48.dp),
            action = stringResource(R.string.local_permission_action), onAction = { request.launch(LocalLibrary.PERMISSION) },
        )
        !allowed && `in`.melo.ui.theme.isBrutalDesign() -> `in`.melo.presentation.brutal.BrutalStateView(
            MeloIcons.Folder, stringResource(R.string.local_permission_title),
            action = stringResource(R.string.local_permission_action), onAction = { request.launch(LocalLibrary.PERMISSION) },
        )
        !allowed -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.local_permission_title), style = MaterialTheme.typography.titleMedium)
            `in`.melo.presentation.components.MeloButton(
                text = stringResource(R.string.local_permission_action),
                onClick = { request.launch(LocalLibrary.PERMISSION) },
                modifier = Modifier.padding(top = 16.dp),
                size = `in`.melo.presentation.components.MeloButtonSize.Medium,
            )
        }
        songs.isEmpty() -> {
            if (searchQuery.isNotBlank()) LibrarySearchEmptyState(searchQuery, Modifier.fillMaxSize())
            else if (`in`.melo.ui.theme.isMaterialDesign()) `in`.melo.presentation.material.GoogleStateView(MeloIcons.Folder, stringResource(R.string.local_empty), Modifier.padding(top = 48.dp))
            else if (`in`.melo.ui.theme.isBrutalDesign()) `in`.melo.presentation.brutal.BrutalStateView(MeloIcons.Folder, stringResource(R.string.local_empty))
            else Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.local_empty))
            }
        }
        else -> Box(Modifier.fillMaxSize()) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = listTop(), bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { index, song ->
                    val current = stable.currentSong?.id == song.id
                    `in`.melo.presentation.components.RowSlot(index, songs.size) { EnhancedSongListItem(
                        song = song,
                        isPlaying = current && stable.isPlaying,
                        isCurrentSong = current,
                        isSelectionMode = selection != null,
                        isSelected = selection?.contains(song.id) == true,
                        onMoreOptionsClick = { selected = it },
                        onLongPress = { if (selection != null) onToggle(song.id) else selected = song },
                        onClick = { if (selection != null) onToggle(song.id) else ui.playSongs(songs, song, title) },
                    ) }
                }
            }
            ListScrollBar(listState, labels, bottom = bottom)
        }
    }
    SongOptionsHost(ui, navController, selected, songs, title) { selected = null }
}

/** The name over a group of rows in Downloads. */
@Composable
private fun GroupHeading(text: String) {
    if (`in`.melo.ui.theme.isMaterialDesign()) `in`.melo.presentation.material.GoogleGroupLabel(text, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp))
    else if (`in`.melo.ui.theme.isBrutalDesign()) `in`.melo.presentation.brutal.BrutalGroupStrip(text)
    else Text(text, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
}

/** The Downloaded section: what is going on, then the playlists, albums and songs kept on the device. */
@Composable
private fun DownloadsTab(
    ui: PlayerViewModel,
    navController: NavHostController,
    title: String,
    bottom: Dp,
    entries: List<CollectionProgress>,
    searchQuery: String,
    selection: Set<String>?,
    onToggle: (String) -> Unit,
    /** Whether a source filter is what leaves things out. */
    filtered: Boolean,
    onClearFilter: () -> Unit,
    onBrowse: () -> Unit,
) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val singles = entries.filter { it.collection.item.kind == MusicKind.Track }
    val songs = singles.filter { it.isComplete }.map { it.collection.item.toSong() }
    var selected by remember { mutableStateOf<Song?>(null) }
    var options by remember { mutableStateOf<Music?>(null) }
    val activity = `in`.melo.presentation.components.rememberDownloadActivity(ui)
    val busy = selection == null && (!activity.isEmpty || `in`.melo.presentation.components.musicFolderSpeaks())
    if (entries.isEmpty() && !busy) {
        NothingDownloaded(searchQuery, filtered, onClearFilter, onBrowse, Modifier.fillMaxSize())
        return
    }
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = listTop(), bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
        ) {
            if (busy) item(key = "activity") { `in`.melo.presentation.components.DownloadActivityCard(ui, activity) }
            if (entries.isEmpty()) item(key = "nothing") { NothingDownloaded(searchQuery, filtered, onClearFilter, onBrowse, Modifier.fillMaxWidth()) }
            // Only songs can be picked, so while they are, the lists make room.
            val groups = if (selection != null) emptyList() else listOf(
                R.string.library_tab_playlists to entries.filter { it.collection.item.kind != MusicKind.Track && it.collection.item.kind != MusicKind.Album },
                R.string.library_tab_albums to entries.filter { it.collection.item.kind == MusicKind.Album },
            )
            groups.forEach { (heading, group) ->
                if (group.isNotEmpty()) item(key = "heading:$heading") {
                    GroupHeading(stringResource(heading))
                }
                itemsIndexed(group, key = { _, entry -> entry.collection.item.id }, contentType = { _, entry -> entry.collection.item.kind }) { index, entry ->
                    val item = entry.collection.item
                    `in`.melo.presentation.components.RowSlot(index, group.size) {
                        DownloadedCollectionRow(ui, entry, onOpen = { navController.openMusic(ui, item) }, onMenu = { options = item })
                    }
                }
            }
            if (singles.isNotEmpty() && selection == null) item(key = "single_heading") {
                GroupHeading(stringResource(R.string.library_tab_songs))
            }
            itemsIndexed(singles, key = { _, entry -> entry.collection.item.id }, contentType = { _, _ -> "song" }) { index, entry ->
                val song = entry.collection.item.toSong()
                val current = stable.currentSong?.id == song.id
                `in`.melo.presentation.components.RowSlot(index, singles.size) {
                    EnhancedSongListItem(song = song, isPlaying = current && stable.isPlaying, isCurrentSong = current,
                        isSelectionMode = selection != null, isSelected = selection?.contains(song.id) == true,
                        onMoreOptionsClick = { selected = it },
                        onLongPress = { if (selection != null) onToggle(song.id) else selected = song },
                        onClick = { if (selection != null) onToggle(song.id) else if (entry.isComplete) ui.playSongs(songs, song, title) })
                }
            }
        }
        ListScrollBar(listState, bottom = bottom)
    }
    SongOptionsHost(ui, navController, selected, songs, title) { selected = null }
    MusicOptionsHost(ui, navController, options) { options = null }
}

/** A downloaded playlist or album: how many songs, or how far it is and what is missing. */
@Composable
private fun DownloadedCollectionRow(ui: PlayerViewModel, entry: CollectionProgress, onOpen: () -> Unit, onMenu: () -> Unit) {
    val item = entry.collection.item
    val downloads by ui.downloads.collectAsStateWithLifecycle()
    val failed = remember(entry, downloads) { entry.failedCount(downloads) }
    val running = remember(entry, downloads) { entry.isRunning(downloads) }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val line = when {
        entry.isComplete -> listOfNotNull(formatSongCount(entry.total), item.subtitle.takeIf { item.kind == MusicKind.Album && it.isNotBlank() }).joinToString(" · ")
        running -> stringResource(if (entry.paused) R.string.downloads_row_waiting else R.string.downloads_row_running, entry.completed, entry.total)
        failed > 0 -> stringResource(R.string.downloads_row_failed, entry.completed, entry.total, failed)
        else -> formatSongCount(entry.total)
    }
    `in`.melo.presentation.components.LibraryArtworkRow(
        title = item.title, subtitle = line, image = item.imageUrl, shape = MeloLayout.ArtworkShape,
        loading = false, selected = false, selectionIndex = null, onClick = onOpen, onLongPress = onMenu,
        mark = if (entry.isComplete) ({ Icon(MeloIcons.Check, stringResource(R.string.library_tab_downloads), Modifier.size(14.dp), tint = quiet) }) else null,
        trailing = {
            if (failed > 0 && !running) MeloButton(
                stringResource(R.string.downloads_retry), { ui.retryDownloads(listOf(item)) }, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
            )
            `in`.melo.presentation.components.MeloRowIconButton(onMenu) {
                Icon(MeloIcons.MoreVert, stringResource(R.string.common_more_options_for, item.title), tint = quiet)
            }
        },
    )
}

/** Why there is nothing to show under Downloaded, and what to do about it. */
@Composable
private fun NothingDownloaded(searchQuery: String, filtered: Boolean, onClearFilter: () -> Unit, onBrowse: () -> Unit, modifier: Modifier) {
    if (searchQuery.isNotBlank()) LibrarySearchEmptyState(searchQuery, modifier)
    else if (filtered) ListeningStatusCard(
        stringResource(R.string.library_filter_empty_title), stringResource(R.string.library_filter_empty_body),
        stringResource(R.string.library_filter_clear), onClearFilter, Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
    )
    else `in`.melo.presentation.components.MeloMessageState(
        title = stringResource(R.string.downloads_empty_title), modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
        message = stringResource(R.string.downloads_empty_body), icon = MeloIcons.Download,
        action = stringResource(R.string.downloads_browse), onAction = onBrowse,
    )
}

@Composable
private fun LibrarySearchEmptyState(query: String, modifier: Modifier = Modifier) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleStateView(MeloIcons.Search, stringResource(R.string.library_search_no_results, query), Modifier.padding(top = 32.dp),
            message = stringResource(R.string.library_search_no_results_body))
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalStateView(MeloIcons.Search, stringResource(R.string.library_search_no_results, query),
            message = stringResource(R.string.library_search_no_results_body))
        return
    }
    val imeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    Box(
        modifier.padding(24.dp),
        contentAlignment = if (imeVisible) Alignment.TopCenter else Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(top = if (imeVisible) 16.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                MeloIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.library_search_no_results, query),
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                stringResource(R.string.library_search_no_results_body),
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
