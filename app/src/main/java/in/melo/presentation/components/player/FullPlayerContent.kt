/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import `in`.melo.presentation.brutal.ruleBelow
import `in`.melo.presentation.brutal.ruleAfter
import `in`.melo.presentation.brutal.ruleAbove
import `in`.melo.ui.theme.MeloMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import `in`.melo.presentation.components.SafeOriginalAlbumArtSize
import `in`.melo.presentation.components.CurrentLyricStrip
import `in`.melo.data.lyrics.latin.LatinLyricsMode
import `in`.melo.presentation.components.rememberShownLyrics
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.PlayerBackdrop
import `in`.melo.data.preferences.PlayerLook
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter
import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import `in`.melo.presentation.components.artworkBottomFade
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
// import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults // Removed
// import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState // Removed
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.stringResource
import androidx.media3.common.util.UnstableApi
import `in`.melo.R
import `in`.melo.presentation.components.CastBottomSheet
import `in`.melo.utils.LyricsUtils
import `in`.melo.utils.LyricsImportValidationResult
import `in`.melo.utils.LyricsImportSecurity
import `in`.melo.utils.LyricsImportFailureReason
import `in`.melo.presentation.viewmodel.LyricsSearchUiState
import `in`.melo.presentation.components.subcomps.FetchLyricsDialog
import `in`.melo.presentation.components.LyricsSheet
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.AlbumArtQuality
import `in`.melo.data.preferences.CarouselStyle
import `in`.melo.data.preferences.FullPlayerLoadingTweaks
import `in`.melo.presentation.components.AlbumCarouselSection
import `in`.melo.presentation.components.LocalMaterialTheme
import `in`.melo.presentation.viewmodel.PlayerSheetState
import `in`.melo.presentation.viewmodel.PlayerViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import `in`.melo.ui.theme.MeloTextSize

internal const val PREVIOUS_TRACK_RESTART_THRESHOLD_MS = 10_000L
internal const val SKIP_COMMAND_GUARD_MS = 96L

internal enum class SkipDirection { PREVIOUS, NEXT }

internal fun validateLyricsImport(context: Context, uri: Uri): LyricsImportValidationResult {
    val resolver = context.contentResolver
    var fileName = ""
    var fileSize: Long? = null
    resolver.query(uri, null, null, null, null)?.use { cursor ->
        val name = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        val size = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
            if (name != -1) fileName = cursor.getString(name)
            if (size != -1 && !cursor.isNull(size)) fileSize = cursor.getLong(size)
        }
    }
    return resolver.openInputStream(uri)?.use { input ->
        LyricsImportSecurity.validateImportedLyricsFile(fileName, resolver.getType(uri), input, fileSize)
    } ?: LyricsImportValidationResult.Invalid(LyricsImportFailureReason.EMPTY_CONTENT)
}

@androidx.annotation.OptIn(UnstableApi::class)
@SuppressLint("StateFlowValueCalledInComposition")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FullPlayerContent(
    currentSong: Song?,
    currentPlaybackQueue: ImmutableList<Song>,
    currentQueueSourceName: String,
    currentMediaItemIndex: Int = -1,
    isShuffleEnabled: Boolean,
    shuffleTransitionInProgress: Boolean,
    repeatMode: Int,
    allowRealtimeUpdates: Boolean = true,
    expansionFractionProvider: () -> Float,
    currentSheetState: PlayerSheetState,
    carouselStyle: String,
    loadingTweaks: FullPlayerLoadingTweaks,
    isSheetDragGestureActive: Boolean = false,
    playerViewModel: PlayerViewModel, // For stable state like totalDuration and lyrics
    // State Providers
    currentPositionProvider: () -> Long,
    isPlayingProvider: () -> Boolean,
    isBufferingProvider: () -> Boolean,
    playWhenReadyProvider: () -> Boolean,
    isFavoriteProvider: () -> Boolean,
    repeatModeProvider: () -> Int,
    isShuffleEnabledProvider: () -> Boolean,
    totalDurationProvider: () -> Long,
    // State
    isCastConnecting: Boolean = false,
    /** Composed out of sight ahead of time, so that opening the player is quick. */
    prewarmed: Boolean = false,
    // Event Handlers
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCollapse: () -> Unit,
    onShowQueueClicked: () -> Unit,
    onShowSongOptions: (Song) -> Unit = {},
    onQueueDragStart: () -> Unit,
    onQueueDrag: (Float) -> Unit,
    onQueueRelease: (Float, Float) -> Unit,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    var retainedSong by remember { mutableStateOf(currentSong) }
    LaunchedEffect(currentSong?.id) {
        if (currentSong != null) {
            retainedSong = currentSong
        }
    }

    val song = currentSong ?: retainedSong ?: return // Keep the player visible while transitioning
    var showSongInfoBottomSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var selectedLyricsMode by rememberSaveable(song.id) { mutableStateOf<Boolean?>(null) }
    var showOutputSheet by remember { mutableStateOf(false) }
    var showAudioPipeline by remember { mutableStateOf(false) }
    var changingSource by remember { mutableStateOf<Song?>(null) }
    var showFetchLyricsDialog by remember { mutableStateOf(false) }
    var saveLyricsLauncherContent by remember { mutableStateOf<String?>(null) }
    val lyricsSearchUiState by playerViewModel.lyricsSearchUiState.collectAsStateWithLifecycle()
    val lyricsSyncOffset by playerViewModel.lyricsSyncOffset.collectAsStateWithLifecycle()
    val isImmersiveTemporarilyDisabled by playerViewModel.isImmersiveTemporarilyDisabled.collectAsStateWithLifecycle()
    val appSettings by playerViewModel.settings.collectAsStateWithLifecycle()
    val look = PlayerLook.of(appSettings)
    val progressStyle = `in`.melo.data.preferences.DesignSettings.drawnProgressStyle(appSettings.playerProgressStyle, appSettings.designSystem)
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    // Google and Neo-Brutalism draw the player on one flat colour, with no artwork behind it.
    val artworkGradient = look.backdrop != PlayerBackdrop.NONE
    val stableForLyrics by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
    val currentLyrics = stableForLyrics.lyrics
    val context = LocalContext.current
    val lyricsImportScope = rememberCoroutineScope()
    val filePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        lyricsImportScope.launch {
            val validation = withContext(Dispatchers.IO) { validateLyricsImport(context, uri) }
            when (validation) {
                is LyricsImportValidationResult.Valid -> {
                    playerViewModel.importLyricsFromFile(validation.value)
                    showFetchLyricsDialog = false
                    showLyricsSheet = true
                }
                is LyricsImportValidationResult.Invalid -> playerViewModel.sendToast(LyricsImportSecurity.messageFor(validation.reason))
            }
        }
    }
    val saveLyricsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        val content = saveLyricsLauncherContent
        if (uri != null && content != null) lyricsImportScope.launch(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
        }
    }
    // Looked up with the song, not only when the lyrics open: the strip above the scrubber reads them.
    LaunchedEffect(song.id) { playerViewModel.loadLyricsForCurrentSong() }
    var lyricsLookedUp by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id, stableForLyrics.isLoadingLyrics, currentLyrics) {
        if (stableForLyrics.isLoadingLyrics || currentLyrics != null) lyricsLookedUp = true
    }
    LaunchedEffect(lyricsSearchUiState) {
        if (lyricsSearchUiState is LyricsSearchUiState.Success && showFetchLyricsDialog) {
            showFetchLyricsDialog = false
            showLyricsSheet = true
            playerViewModel.resetLyricsSearchState()
        }
    }
    val onLyricsClick = { showLyricsSheet = true }
    // The fold between the player and its lyrics: one eased movement each way.
    val lyricsMorph = remember { LyricsMorph(Animatable(0f)) }
    LaunchedEffect(showLyricsSheet) {
        lyricsMorph.progress.animateTo(
            targetValue = if (showLyricsSheet) 1f else 0f,
            animationSpec = tween(LYRICS_MORPH_MS, easing = FastOutSlowInEasing),
        )
    }
    val lyricsComposed by remember { derivedStateOf { showLyricsSheet || lyricsMorph.progress.value > 0f } }
    if (showFetchLyricsDialog) {
        FetchLyricsDialog(
            uiState = lyricsSearchUiState,
            currentSong = song,
            onConfirm = { forcePick -> playerViewModel.fetchLyricsForCurrentSong(forcePick) },
            onPickResult = { playerViewModel.acceptLyricsSearchResultForCurrentSong(it) },
            onManualSearch = { title, artist -> playerViewModel.searchLyricsManually(title, artist) },
            onDismiss = {
                showFetchLyricsDialog = false
                playerViewModel.resetLyricsSearchState()
            },
            onImport = { filePickerLauncher.launch(LyricsImportSecurity.pickerMimeTypes()) },
        )
    }
    var showArtistPicker by rememberSaveable { mutableStateOf(false) }
    
    // Single subscription — replaces 11 independent collectAsStateWithLifecycle calls.
    // distinctUntilChanged in the ViewModel ensures this only emits when something
    // actually changed, batching multiple rapid updates into one recomposition.
    val fullPlayerSlice by playerViewModel.fullPlayerSlice.collectAsStateWithLifecycle()
    val currentSongArtists = fullPlayerSlice.currentSongArtists
    val albumArtQuality = fullPlayerSlice.albumArtQuality
    val isRemotePlaybackActive = false
    val audioMetaText = fullPlayerSlice.audioMetaText
    val navigationBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val queueGestureBottomExclusion = maxOf(20.dp, navigationBarBottomInset + 8.dp)
    val queueGestureBottomExclusionPx = with(LocalDensity.current) {
        queueGestureBottomExclusion.toPx()
    }

    var totalDrag by remember { mutableStateOf(0f) }

    // totalDurationValue is derived from stablePlayerState, so it's fine.
    // OPTIMIZATION: Use passed provider instead of collecting flow
    val totalDurationValue = totalDurationProvider()

    val palette = playerPalette(artworkGradient)
    val playerOnBaseColor = palette.onBase
    val chromeDark = palette.chromeDark
    val chromeContent = palette.chromeContent
    val playerOnAccentColor = palette.onAccent
    val transportPlayPauseColors = palette.playPause
    val transportSkipButtonColors = palette.skip
    val progressActiveColor = if (google) LocalMaterialTheme.current.primary else palette.onBase
    val placeholderColor = palette.placeholder
    val placeholderOnColor = palette.placeholderOn

    val window = `in`.melo.sharedui.adaptive.currentWindowLayout
    val isLandscape = window.isWide
    // A tablet on its side: room for the top bar over a cover and its controls side by side.
    val bandedLandscape = isLandscape && isBandedLandscape(window.width, window.height)
    // A foldable half open like a laptop: the cover above the fold, the controls below it.
    val tabletopHinge = window.hinge?.takeIf { window.isTabletop }

    val onAlbumSongSelected: (Song, Int) -> Unit = { newSong, index ->
        playerViewModel.showAndPlaySong(
            song = newSong,
            contextSongs = currentPlaybackQueue,
            queueName = currentQueueSourceName,
            indexInQueue = index
        )
    }

    val onSongMetadataQueueClick = {
        showSongInfoBottomSheet = true
        onShowQueueClicked()
    }

    val onSongMetadataArtistClick = {
        val resolvedArtistId = currentSongArtists.firstOrNull { it.id != 0L && it.id != -1L }?.id
        when {
            currentSongArtists.size > 1 -> showArtistPicker = true
            resolvedArtistId != null -> playerViewModel.triggerArtistNavigationFromPlayer(resolvedArtistId)
            else -> playerViewModel.openArtistOf(song)
        }
    }

    var pendingCarouselIndex by remember { mutableStateOf<Int?>(null) }
    val currentQueueIndex = remember(song.id, currentMediaItemIndex, currentPlaybackQueue) {
        resolveQueueIndex(
            queue = currentPlaybackQueue,
            songId = song.id,
            currentMediaItemIndex = currentMediaItemIndex
        )
    }
    val skipRequests = remember {
        MutableSharedFlow<SkipDirection>(
            extraBufferCapacity = 16
        )
    }
    val latestQueue by rememberUpdatedState(currentPlaybackQueue)
    val latestSongId by rememberUpdatedState(song.id)
    val latestCurrentQueueIndex by rememberUpdatedState(currentQueueIndex)
    val latestRepeatMode by rememberUpdatedState(repeatMode)
    val latestIsRemotePlaybackActive by rememberUpdatedState(isRemotePlaybackActive)
    val latestCurrentPositionProvider by rememberUpdatedState(currentPositionProvider)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)

    LaunchedEffect(currentQueueIndex, pendingCarouselIndex) {
        if (pendingCarouselIndex == currentQueueIndex) {
            pendingCarouselIndex = null
        }
    }

    LaunchedEffect(pendingCarouselIndex, currentQueueIndex) {
        val targetIndex = pendingCarouselIndex ?: return@LaunchedEffect
        kotlinx.coroutines.delay(900)
        if (pendingCarouselIndex == targetIndex && currentQueueIndex != targetIndex) {
            pendingCarouselIndex = null
        }
    }

    LaunchedEffect(skipRequests) {
        skipRequests.collect { direction ->
            when (direction) {
                SkipDirection.NEXT -> latestOnNext()
                SkipDirection.PREVIOUS -> latestOnPrevious()
            }

            kotlinx.coroutines.delay(SKIP_COMMAND_GUARD_MS)
        }
    }

    fun predictSkipCarouselIndex(direction: SkipDirection): Int? {
        val queueSnapshot = latestQueue
        val baseIndex = pendingCarouselIndex
            ?: latestCurrentQueueIndex
            ?: queueSnapshot.indexOfFirst { it.id == latestSongId }.takeIf { it >= 0 }

        return when (direction) {
            SkipDirection.NEXT -> predictSkipNextCarouselIndex(
                currentIndex = baseIndex,
                queue = queueSnapshot,
                repeatMode = latestRepeatMode,
                isRemotePlaybackActive = latestIsRemotePlaybackActive
            )
            SkipDirection.PREVIOUS -> predictSkipPreviousCarouselIndex(
                currentIndex = baseIndex,
                queue = queueSnapshot,
                currentPositionMs = latestCurrentPositionProvider(),
                repeatMode = latestRepeatMode,
                isRemotePlaybackActive = latestIsRemotePlaybackActive
            )
        }
    }

    fun requestSkip(direction: SkipDirection) {
        val predictedTargetIndex = predictSkipCarouselIndex(direction)
        if (skipRequests.tryEmit(direction) && predictedTargetIndex != null) {
            pendingCarouselIndex = predictedTargetIndex
        }
    }

    val onNextWithOptimisticCarousel = {
        requestSkip(SkipDirection.NEXT)
        Unit
    }

    val onPreviousWithOptimisticCarousel = {
        requestSkip(SkipDirection.PREVIOUS)
        Unit
    }

    // Portrait on a phone-shaped screen only: on a wide one a full-width square would
    // leave no room for the controls under it, so the card stays.
    val fullBleedCover = look.fullCover && !isLandscape &&
        window.width <= window.height * FULL_BLEED_MAX_ASPECT
    val playerCanvas = rememberPlayerCanvas(
        song, appSettings.animatedCanvas && `in`.melo.presentation.utils.PerformancePause.COVERS !in `in`.melo.presentation.utils.LocalPerformancePauses.current, appSettings.canvasOverCellular,
        spotifyFirst = appSettings.preferredCanvas == AppSettings.CANVAS_SPOTIFY,
    )
    // On its side Neo-Brutalism's cover runs from edge to edge at the start, whatever the setting.
    val flushSideways = brutal && isLandscape && !bandedLandscape && tabletopHinge == null
    val canvasSheetState by rememberUpdatedState(currentSheetState)
    // The cover is recorded too, so a button over a full-bleed cover bends the cover, not what lies under it.
    val coverGlass = rememberLayerBackdrop()
    // Over a full-bleed cover the top buttons hold a shade inside their glass, so the ink reads on a pale sleeve.
    val chromeVeil = if (fullBleedCover && artworkGradient) Color.Black.copy(alpha = 0.22f) else Color.Transparent
    val albumCoverSection: @Composable (Modifier) -> Unit = { modifier ->
        CompositionLocalProvider(LocalPlayerGlassBackdrop provides null) {
        FullPlayerAlbumCoverSection(
            fullBleed = fullBleedCover || flushSideways,
            canvas = playerCanvas,
            canvasPlaying = { isPlayingProvider() && canvasSheetState == PlayerSheetState.EXPANDED },
            song = song,
            currentPlaybackQueue = currentPlaybackQueue,
            currentMediaItemIndex = currentQueueIndex ?: currentMediaItemIndex,
            carouselStyle = carouselStyle,
            loadingTweaks = loadingTweaks,
            isSheetDragGestureActive = isSheetDragGestureActive,
            expansionFractionProvider = expansionFractionProvider,
            currentSheetState = currentSheetState,
            isPlayingProvider = isPlayingProvider,
            playWhenReadyProvider = playWhenReadyProvider,
            placeholderColor = placeholderColor,
            placeholderOnColor = placeholderOnColor,
            albumArtQuality = albumArtQuality,
            coverMix = appSettings.albumCoverMix,
            requestedScrollIndex = pendingCarouselIndex,
            onSongSelected = onAlbumSongSelected,
            onAlbumClick = { albumSong -> playerViewModel.openAlbumOf(albumSong) },
            modifier = modifier.layerBackdrop(coverGlass)
        )
        }
    }

    // Melo Together: a listener's skip, seek, shuffle and repeat belong to the host.
    val togetherListening by `in`.melo.together.Together.state.collectAsStateWithLifecycle()
    val hostHoldsControls = togetherListening.following

    val roomHost = togetherListening.host?.displayName?.takeIf { hostHoldsControls }
    val playerProgressSection: @Composable () -> Unit = {
        CompositionLocalProvider(LocalHostHoldsControls provides hostHoldsControls) {
        Box(Modifier.graphicsLayer { alpha = if (hostHoldsControls && !brutal) HOST_ONLY_ALPHA else 1f }) {
        FullPlayerProgressSection(
            song = song,
            audioMetaText = audioMetaText,
            qualityUpgrading = fullPlayerSlice.qualityUpgrading,
            currentPositionProvider = currentPositionProvider,
            totalDurationValue = totalDurationValue,
            onSeek = onSeek,
            expansionFractionProvider = expansionFractionProvider,
            isPlayingProvider = isPlayingProvider,
            currentSheetState = currentSheetState,
            progressActiveColor = progressActiveColor,
            playerOnBaseColor = playerOnBaseColor,
            progressStyle = progressStyle,
            allowRealtimeUpdates = allowRealtimeUpdates,
            isSheetDragGestureActive = isSheetDragGestureActive,
            loadingTweaks = loadingTweaks,
            onAudioMetaClick = { showAudioPipeline = true },
            roomHost = roomHost?.let { stringResource(R.string.together_listening_with, it) },
            onRoomClick = { `in`.melo.presentation.screens.TogetherUi.show() },
        )
        }
        }
    }

    // The strip is one line, so Latin letters show there only when they take the line's place.
    val stripLatin = LatinLyricsMode.of(appSettings.lyricsLatin).takeIf { it == LatinLyricsMode.Instead } ?: LatinLyricsMode.Off
    val stripLyrics = rememberShownLyrics(currentLyrics, stripLatin)
    val lyricStripSection: @Composable () -> Unit = {
        CurrentLyricStrip(
            synced = stripLyrics?.synced,
            hasPlainLyrics = !currentLyrics?.plain.isNullOrEmpty(),
            loading = stableForLyrics.isLoadingLyrics || !lyricsLookedUp,
            trackKey = song.id,
            positionFlow = playerViewModel.currentPlaybackPosition,
            offsetMs = lyricsSyncOffset,
            isPlaying = stableForLyrics.isPlaying,
            durationMs = totalDurationValue,
            ink = playerOnBaseColor,
            onClick = onLyricsClick,
        )
    }

    val controlsSection: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.runtime.CompositionLocalProvider(LocalHostHoldsControls provides hostHoldsControls) {
            FullPlayerControlsSection(
                loadingTweaks = loadingTweaks,
                isSheetDragGestureActive = isSheetDragGestureActive,
                expansionFractionProvider = expansionFractionProvider,
                currentSheetState = currentSheetState,
                placeholderColor = placeholderColor,
                placeholderOnColor = placeholderOnColor,
                isPlayingProvider = isPlayingProvider,
                isBufferingProvider = isBufferingProvider,
                onPrevious = onPreviousWithOptimisticCarousel,
                onPlayPause = onPlayPause,
                onNext = onNextWithOptimisticCarousel,
                transportPlayPauseColors = transportPlayPauseColors,
                transportSkipColors = transportSkipButtonColors,
                isShuffleEnabledProvider = isShuffleEnabledProvider,
                shuffleTransitionInProgress = shuffleTransitionInProgress,
                repeatModeProvider = repeatModeProvider,
                isFavoriteProvider = isFavoriteProvider,
                onShuffleToggle = onShuffleToggle,
                onRepeatToggle = onRepeatToggle,
                onFavoriteToggle = onFavoriteToggle,
                autoplayOnProvider = { appSettings.autoplaySimilarSongs },
                onAutoplayToggle = { playerViewModel.updateSettings { it.copy(autoplaySimilarSongs = !it.autoplaySimilarSongs) } },
                toggleGap = LocalDeckSpread.current.transport,
            )
            }
            // In someone's room the caption says whose music this is, a tap away from the room.
            AudioStatsCaption(
                format = roomHost?.let { stringResource(R.string.together_listening_with, it) } ?: audioMetaText,
                ink = playerOnBaseColor,
                onClick = if (roomHost != null) ({ `in`.melo.presentation.screens.TogetherUi.show() }) else ({ showAudioPipeline = true }),
                // Keep the caption's line under the transport while the next track's format is
                // still empty; otherwise the deck shrinks for a beat and the controls jump.
                reserveSpace = appSettings.showPlayerFileInfo,
            )
        }
    }

    val portraitSongMetadataSection: @Composable () -> Unit = {
        FullPlayerSongMetadataSection(
            song = song,
            currentSongArtists = currentSongArtists,
            loadingTweaks = loadingTweaks,
            isSheetDragGestureActive = isSheetDragGestureActive,
            expansionFractionProvider = expansionFractionProvider,
            currentSheetState = currentSheetState,
            placeholderColor = placeholderColor,
            placeholderOnColor = placeholderOnColor,
            isLandscape = false,
            onLyricsClick = onLyricsClick,
            playerOnBaseColor = playerOnBaseColor,
            playerViewModel = playerViewModel,
            chipColor = playerOnAccentColor.copy(alpha = 0.8f),
            chipContentColor = chromeContent,
            onQueueClick = onSongMetadataQueueClick,
            onArtistClick = onSongMetadataArtistClick,
            isPlayingProvider = isPlayingProvider
        )
    }

    val landscapeSongMetadataSection: @Composable () -> Unit = {
        FullPlayerSongMetadataSection(
            song = song,
            currentSongArtists = currentSongArtists,
            loadingTweaks = loadingTweaks,
            isSheetDragGestureActive = isSheetDragGestureActive,
            expansionFractionProvider = expansionFractionProvider,
            currentSheetState = currentSheetState,
            placeholderColor = placeholderColor,
            placeholderOnColor = placeholderOnColor,
            isLandscape = true,
            onLyricsClick = onLyricsClick,
            playerOnBaseColor = playerOnBaseColor,
            playerViewModel = playerViewModel,
            chipColor = playerOnAccentColor.copy(alpha = 0.8f),
            chipContentColor = chromeContent,
            onQueueClick = onSongMetadataQueueClick,
            onArtistClick = onSongMetadataArtistClick,
            isPlayingProvider = isPlayingProvider
        )
    }

    // The collapse button, or in the side pane the button that grows the player over the pages and back.
    val dockedPlayer = `in`.melo.presentation.components.LocalDockedPlayer.current
    val collapseButton = when {
        dockedPlayer == null -> R.drawable.rounded_keyboard_arrow_down_24 to R.string.player_cd_collapse
        dockedPlayer.fullScreen -> R.drawable.rounded_fullscreen_exit_24 to R.string.player_cd_exit_full_screen
        else -> R.drawable.rounded_fullscreen_24 to R.string.player_cd_full_screen
    }

    // Landscape has no top bar: its buttons sit on the cover's top corners instead, white on a
    // shaded glass so they read on any sleeve. The queue already has its button by the title.
    val coverChromeVeil = Color.Black.copy(alpha = 0.28f)
    val landscapeCoverChrome: @Composable BoxScope.() -> Unit = {
        if (google) `in`.melo.presentation.material.GoogleCoverChrome(
            collapseIcon = collapseButton.first,
            collapseDescription = collapseButton.second,
            onCollapse = onCollapse,
            onCast = { showOutputSheet = true },
            onMenu = if (appSettings.showPlayerMenuButton) ({ onShowSongOptions(song.copy(duration = totalDurationProvider().takeIf { it > 0 } ?: song.duration)) }) else null,
        ) else if (brutal) `in`.melo.presentation.brutal.BrutalCoverKeys(
            collapseIcon = collapseButton.first,
            collapseDescription = collapseButton.second,
            onCollapse = onCollapse,
            onCast = { showOutputSheet = true },
            onMenu = if (appSettings.showPlayerMenuButton) ({ onShowSongOptions(song.copy(duration = totalDurationProvider().takeIf { it > 0 } ?: song.duration)) }) else null,
        ) else {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .size(42.dp)
                .playerDockGlass(CircleShape, dark = true, veil = coverChromeVeil)
                .clickable(onClick = onCollapse),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = meloPainter(collapseButton.first),
                contentDescription = stringResource(collapseButton.second),
                tint = Color.White
            )
        }
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(height = 42.dp, width = 50.dp)
                    .playerDockGlass(CircleShape, dark = true, veil = coverChromeVeil)
                    .clickable { showOutputSheet = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = meloPainter(R.drawable.rounded_cast_24),
                    contentDescription = stringResource(R.string.player_cd_cast),
                    tint = Color.White
                )
            }
            `in`.melo.auto.JamPhoneButton(
                Modifier.size(height = 42.dp, width = 50.dp).playerDockGlass(CircleShape, dark = true, veil = coverChromeVeil),
                Color.White
            )
            if (appSettings.showPlayerMenuButton) Box(
                modifier = Modifier
                    .size(42.dp)
                    .playerDockGlass(CircleShape, dark = true, veil = coverChromeVeil)
                    .clickable { onShowSongOptions(song.copy(duration = totalDurationProvider().takeIf { it > 0 } ?: song.duration)) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = MeloIcons.MoreVert,
                    contentDescription = stringResource(R.string.player_cd_more_options),
                    tint = Color.White
                )
            }
        }
        }
    }
    // Only the player on screen owns the status bar: not the copy composed ahead of time to warm it
    // up, nor one in a side pane with a page beside it.
    if (!prewarmed && dockedPlayer?.fullScreen != false) {
        // No clock or battery over the cover, its lyrics or its queue.
        if (appSettings.playerHideStatusBar) `in`.melo.ui.HideStatusBar { expansionFractionProvider() > 0.9f }
        // One dark shade lies behind all three in the Apple look, so icons that do show are white.
        if (look.backdrop == PlayerBackdrop.CALM) LightStatusIcons { expansionFractionProvider() > 0.9f }
    }
    if (google && fullBleedCover) LightStatusIcons { expansionFractionProvider() > 0.9f && lyricsMorph.progress.value < 0.5f && `in`.melo.presentation.components.QueueDeck.shown < 0.5f }

    // The artwork backdrop is recorded as it draws, so the player's buttons can be clear glass over it.
    val playerGlass = rememberLayerBackdrop()
    CompositionLocalProvider(LocalLyricsMorph provides lyricsMorph) {
    val playerAndCover = `in`.melo.ui.glass.backdrop.backdrops.rememberCombinedBackdrop(playerGlass, coverGlass)
    CompositionLocalProvider(LocalPlayerGlassBackdrop provides playerAndCover.takeIf { artworkGradient }) {
    Box(Modifier.fillMaxSize()) {
        if (artworkGradient) {
            // Pinned to the sheet while the player slides in (see LocalFullPlayerSlide).
            val slide = `in`.melo.presentation.components.scoped.LocalFullPlayerSlide.current
            val pinned = Modifier.matchParentSize().graphicsLayer { translationY = -slide() }
                .layerBackdrop(playerGlass)
            PlayerBackdropLayer(look.backdrop, song.albumArtUriString, pinned)
        }
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.pointerInput(currentSheetState, queueGestureBottomExclusionPx) {
            val queueDragActivationThresholdPx = 4.dp.toPx()
            val quickFlickVelocityThreshold = -520f

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // Check condition AFTER the down event occurs
                val isFullyExpanded = currentSheetState == PlayerSheetState.EXPANDED && expansionFractionProvider() >= 0.99f

                if (!isFullyExpanded) {
                    return@awaitEachGesture
                }

                val bottomGestureBoundaryY =
                    (size.height.toFloat() - queueGestureBottomExclusionPx).coerceAtLeast(0f)
                if (down.position.y >= bottomGestureBoundaryY) {
                    // Let the system Home/back gesture win near the bottom edge.
                    return@awaitEachGesture
                }

                // Proceed with gesture logic
                var dragConsumedByQueue = false
                val velocityTracker = VelocityTracker()
                var totalDrag = 0f
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                drag(down.id) { change ->
                    val dragAmount = change.positionChange().y
                    totalDrag += dragAmount
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val isDraggingUp = totalDrag < -queueDragActivationThresholdPx

                    if (isDraggingUp && !dragConsumedByQueue) {
                        dragConsumedByQueue = true
                        onQueueDragStart()
                    }

                    if (dragConsumedByQueue) {
                        change.consume()
                        onQueueDrag(dragAmount)
                    }
                }

                val velocity = velocityTracker.calculateVelocity().y
                if (dragConsumedByQueue) {
                    onQueueRelease(totalDrag, velocity)
                } else if (
                    totalDrag < -(queueDragActivationThresholdPx * 2f) &&
                    velocity < quickFlickVelocityThreshold
                ) {
                    // Treat short/fast upward flick as queue-open intent.
                    onQueueRelease(totalDrag, velocity)
                }
            }
        },
        topBar = {
            // MD3: TopAppBar 在竖屏时滑入，横屏时向上滑出淡出
            AnimatedVisibility(
                visible = !isLandscape || bandedLandscape || tabletopHinge != null,
                enter = fadeIn(animationSpec = tween(MeloMotion.Emphasised, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            initialOffsetY = { -it / 2 },
                            animationSpec = tween(MeloMotion.Emphasised, easing = FastOutSlowInEasing)
                        ),
                exit = fadeOut(animationSpec = tween(MeloMotion.Standard, easing = FastOutSlowInEasing)) +
                       slideOutVertically(
                           targetOffsetY = { -it / 2 },
                           animationSpec = tween(MeloMotion.Standard, easing = FastOutSlowInEasing)
                       )
            ) {
                val togetherRoom by `in`.melo.together.Together.state.collectAsStateWithLifecycle()
                PlayerTopBar(
                    alpha = { expansionFractionProvider().coerceIn(0f, 1f) },
                    collapseIcon = collapseButton.first,
                    collapseDescription = collapseButton.second,
                    chromeDark = chromeDark,
                    chromeContent = chromeContent,
                    chromeVeil = chromeVeil,
                    inTogetherRoom = togetherRoom.inRoom,
                    onCollapse = onCollapse,
                    onTogether = { `in`.melo.presentation.screens.TogetherUi.show() },
                    onCast = { showOutputSheet = true },
                    onQueue = {
                        showSongInfoBottomSheet = true
                        onShowQueueClicked()
                    },
                    onMenu = if (appSettings.showPlayerMenuButton) ({ onShowSongOptions(song.copy(duration = totalDurationProvider().takeIf { it > 0 } ?: song.duration)) }) else null,
                    overCover = fullBleedCover,
                )
            }
        }
    ) { paddingValues ->
        // MD3: 方向变化时先 alpha=0 再淡入新布局，避免双布局同时测量导致错位
        var contentVisible by remember(isLandscape) { mutableStateOf(false) }
        LaunchedEffect(isLandscape) { contentVisible = true }
        val contentAlpha by animateFloatAsState(
            targetValue = if (contentVisible) 1f else 0f,
            animationSpec = tween(durationMillis = MeloMotion.Emphasised, easing = FastOutSlowInEasing),
            label = "orientationAlpha"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha }
        ) {
            if (tabletopHinge != null) {
                FullPlayerTabletopContent(
                    paddingValues = paddingValues,
                    hinge = tabletopHinge,
                    albumCoverSection = albumCoverSection,
                    songMetadataSection = portraitSongMetadataSection,
                    lyricStripSection = lyricStripSection,
                    playerProgressSection = playerProgressSection,
                    controlsSection = controlsSection,
                )
            } else if (flushSideways) {
                `in`.melo.presentation.brutal.BrutalPlayerSideways(
                    cover = albumCoverSection,
                    keys = { Box(Modifier.fillMaxSize()) { landscapeCoverChrome() } },
                    names = landscapeSongMetadataSection,
                    sungLine = lyricStripSection,
                    seek = playerProgressSection,
                    controls = controlsSection,
                )
            } else if (isLandscape) {
                FullPlayerLandscapeContent(
                    paddingValues = paddingValues,
                    banded = bandedLandscape,
                    lyricStripSection = lyricStripSection,
                    albumCoverSection = albumCoverSection,
                    coverChrome = landscapeCoverChrome,
                    // With the top bar shown, its queue button stands in for the title row's.
                    songMetadataSection = if (bandedLandscape) portraitSongMetadataSection else landscapeSongMetadataSection,
                    playerProgressSection = playerProgressSection,
                    controlsSection = controlsSection
                )
            } else {
                FullPlayerPortraitContent(
                    paddingValues = paddingValues,
                    fullBleed = fullBleedCover,
                    albumCoverSection = albumCoverSection,
                    songMetadataSection = portraitSongMetadataSection,
                    lyricStripSection = lyricStripSection,
                    playerProgressSection = playerProgressSection,
                    controlsSection = controlsSection
                )
            }
        }
    }
    }
    }
    // The lyrics come in over the player as its cover and credits fold into their header, and
    // go back out the same way; the travelling copies are drawn over both.
    if (lyricsComposed) Box(Modifier.fillMaxSize().graphicsLayer { alpha = lyricsMorph.value() }) {
        LyricsSheet(
            stablePlayerStateFlow = playerViewModel.stablePlayerState,
            playbackPositionFlow = playerViewModel.currentPlaybackPosition,
            lyricsSearchUiState = lyricsSearchUiState,
            resetLyricsForCurrentSong = {
                showLyricsSheet = false
                playerViewModel.resetLyricsForCurrentSong()
            },
            onSearchLyrics = { forcePick -> playerViewModel.fetchLyricsForCurrentSong(forcePick) },
            onPickResult = { playerViewModel.acceptLyricsSearchResultForCurrentSong(it) },
            onManualSearch = { title, artist -> playerViewModel.searchLyricsManually(title, artist) },
            onImportLyrics = { filePickerLauncher.launch(LyricsImportSecurity.pickerMimeTypes()) },
            onDismissLyricsSearch = { playerViewModel.resetLyricsSearchState() },
            lyricsSyncOffset = lyricsSyncOffset,
            onLyricsSyncOffsetChange = { playerViewModel.setLyricsSyncOffset(song.id, it) },
            lyricsTextStyle = MaterialTheme.typography.titleLarge.let { if (google || brutal) it else it.copy(fontFamily = null) },
            progressStyle = progressStyle,
            // The lyrics take the player's artwork backdrop with them, a shade deeper so white
            // lines read on any cover.
            backdrop = if (artworkGradient) {
                { m ->
                    Box(m) {
                        PlayerBackdropLayer(look.backdrop, song.albumArtUriString, Modifier.matchParentSize())
                        // The one-shade backdrop is dark enough as it is, and stays the player's own.
                        if (look.backdrop != PlayerBackdrop.CALM) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.24f)))
                    }
                }
            } else null,
            colorScheme = LocalMaterialTheme.current,
            onBackClick = { showLyricsSheet = false },
            initialShowSyncedLyrics = selectedLyricsMode,
            onLyricsModeChanged = { selectedLyricsMode = it },
            onSaveLyricsToFile = { lyricSong, lyrics, preferSynced -> saveLyricsLauncherContent = LyricsUtils.toLrcString(lyrics, preferSynced); saveLyricsLauncher.launch(lyricSong.title + ".lrc") },
            onSeekTo = { playerViewModel.seekTo(it) },
            onPlayPause = { playerViewModel.playPause() },
            onNext = onNext,
            onPrev = onPrevious,
            immersiveLyricsEnabled = appSettings.immersiveLyrics,
            immersiveLyricsTimeout = appSettings.immersiveLyricsTimeoutMs,
            isImmersiveTemporarilyDisabled = isImmersiveTemporarilyDisabled,
            onSetImmersiveTemporarilyDisabled = { playerViewModel.setImmersiveTemporarilyDisabled(it) },
            isShuffleEnabled = isShuffleEnabled,
            repeatMode = repeatMode,
            isFavoriteProvider = isFavoriteProvider,
            onShuffleToggle = onShuffleToggle,
            onRepeatToggle = onRepeatToggle,
            onFavoriteToggle = onFavoriteToggle,
            animateIn = false,
            interactive = showLyricsSheet,
        )
    }
    if (lyricsComposed) {
        val lyricsInk = if (artworkGradient) Color.White else playerOnBaseColor
        LyricsMorphOverlay(
            morph = lyricsMorph,
            artModel = song.albumArtUriString,
            artTargetSize = remember(albumArtQuality) {
                if (albumArtQuality.maxSize == 0) SafeOriginalAlbumArtSize
                else coil.size.Size(albumArtQuality.maxSize, albumArtQuality.maxSize)
            },
            title = song.title.ifBlank { stringResource(R.string.common_unknown_track) },
            artist = song.displayArtist.ifBlank { stringResource(R.string.common_unknown_artist) },
            titleStyle = playerTitleStyle(),
            artistStyle = playerArtistStyle(),
            titleInk = playerOnBaseColor,
            artistInk = playerArtistInk(playerOnBaseColor),
            headerTitleStyle = TextStyle(fontSize = MeloTextSize.Title, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
            headerArtistStyle = TextStyle(fontSize = MeloTextSize.Emphasis, lineHeight = 19.sp),
            headerInk = lyricsInk,
            headerArtistInk = if (google) lyricsInk else lyricsInk.copy(alpha = 0.62f),
        )
    }
    // The AutoMix overview is not drawn here: it is mounted by the sheet after the queue, so it lies over it.
    }

    if (showOutputSheet) {
        CastBottomSheet(
            playerViewModel = playerViewModel,
            onDismiss = { showOutputSheet = false },
            onOpenAudioPipeline = { showOutputSheet = false; showAudioPipeline = true },
        )
    }

    if (showAudioPipeline) {
        `in`.melo.presentation.components.AudioPipelineDialog(
            onDismiss = { showAudioPipeline = false },
            onChangeSource = if (`in`.melo.data.sources.SourcePicks.canChange(song.id)) ({ showAudioPipeline = false; changingSource = song }) else null,
        )
    }
    changingSource?.let { `in`.melo.presentation.components.sources.ChangeSourceSheet(it, playerViewModel) { changingSource = null } }

    val artistPickerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    if (showArtistPicker && currentSongArtists.isNotEmpty()) {
        PlayerArtistPickerBottomSheet(
            song = song,
            artists = currentSongArtists,
            sheetState = artistPickerSheetState,
            onDismiss = { showArtistPicker = false },
            onArtistClick = { artist ->
                playerViewModel.triggerArtistNavigationFromPlayer(artist.id)
                showArtistPicker = false
            }
        )
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun FullPlayerAlbumCoverSection(
    song: Song,
    currentPlaybackQueue: ImmutableList<Song>,
    currentMediaItemIndex: Int,
    carouselStyle: String,
    loadingTweaks: FullPlayerLoadingTweaks,
    isSheetDragGestureActive: Boolean,
    expansionFractionProvider: () -> Float,
    currentSheetState: PlayerSheetState,
    isPlayingProvider: () -> Boolean,
    playWhenReadyProvider: () -> Boolean,
    placeholderColor: Color,
    placeholderOnColor: Color,
    albumArtQuality: AlbumArtQuality,
    requestedScrollIndex: Int?,
    onSongSelected: (Song, Int) -> Unit,
    onAlbumClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    /** Runs the cover the screen's width and dissolves its foot, instead of a rounded card. */
    fullBleed: Boolean = false,
    coverMix: Boolean = false,
    canvas: `in`.melo.data.canvas.CanvasArtwork? = null,
    canvasPlaying: () -> Boolean = { false },
) {
    val shouldDelay = loadingTweaks.delayAll || loadingTweaks.delayAlbumCarousel
    // A full-screen cover doesn't shrink: that would open bare backdrop down the screen's edges.
    val shouldApplyPausedScale = !fullBleed && !`in`.melo.ui.theme.isBrutalDesign() && !isPlayingProvider() && !playWhenReadyProvider()
    // Use a short deterministic tween instead of spring(StiffnessLow). The original
    // spring took ~1s to settle, producing ~60 frames of graphicsLayer invalidations
    // that overlapped with any subsequent sheet-collapse gesture. A 260 ms tween
    // finishes well before the user can start the next gesture, keeping the album
    // art's "pause squish" visible but removing the long tail of frame work.
    val albumArtScale by animateFloatAsState(
        targetValue = if (shouldApplyPausedScale) 0.95f else 1f,
        animationSpec = tween(durationMillis = MeloMotion.Standard, easing = FastOutSlowInEasing),
        label = "AlbumArtScale"
    )

    val morph = LocalLyricsMorph.current
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val restingCorner = if (fullBleed || brutal) 0.dp else if (google) `in`.melo.presentation.material.GoogleTokens.PlayerCoverCorner else 18.dp
    if (morph != null) SideEffect {
        morph.playerArtCorner = restingCorner
        morph.playerArtFades = fullBleed && !google && !brutal
    }
    val miniStartPx = LocalMiniCoverStartPx.current
    val cardInsetPx = with(LocalDensity.current) { 16.dp.toPx() }
    val sideways = `in`.melo.sharedui.adaptive.currentWindowLayout.isWide
    val heavy = `in`.melo.ui.theme.BrutalTokens.Heavy
    BoxWithConstraints(
        modifier = modifier
            // Where the lyrics fold starts from: the whole full-screen cover, or the card at
            // the centre of the carousel.
            .lyricsMorphPlayer(MorphPart.ART) { bounds ->
                if (fullBleed) bounds else {
                    val side = minOf(bounds.width, bounds.height - cardInsetPx)
                    Rect(bounds.center.x - side / 2f, bounds.center.y - side / 2f, bounds.center.x + side / 2f, bounds.center.y + side / 2f)
                }
            }
            .dockFlight(expansionFractionProvider, miniStartPx, restingCorner)
            // A cover from edge to edge stops at a hard line instead of fading into the page.
            .then(if (!brutal || !fullBleed) Modifier else if (sideways) Modifier.ruleAfter(heavy) else Modifier.ruleAbove(heavy).ruleBelow(heavy))
            .fillMaxWidth()
            // Neo-Brutalism's framed cover is given an exact square, which a margin here would cut into.
            .padding(vertical = if (fullBleed || brutal) 0.dp else 8.dp)
    ) {
        // Full screen, the cover takes whatever height it is given down to the deck, cropped to fill.
        val carouselHeight = if (fullBleed) {
            // The caller caps the height on a short screen. Use that cap even below the width:
            // forcing a full-width square there pushed the deck and its time labels off the bottom.
            if (constraints.hasBoundedHeight) maxHeight.coerceAtLeast(120.dp) else maxWidth
        } else when (carouselStyle) {
            CarouselStyle.NO_PEEK -> maxWidth
            CarouselStyle.ONE_PEEK -> maxWidth * 0.8f
            CarouselStyle.TWO_PEEK -> maxWidth * 0.6f
            else -> maxWidth * 0.8f
        }.let {
            // fork: on near-square screens (car pane, tablet split) a full-width card pushed the controls
            // off screen; leave room for header, title and controls
            if (fullBleed) it else minOf(it, (LocalConfiguration.current.screenHeightDp - 330).coerceAtLeast(160).dp)
        }

        DelayedContent(
            shouldDelay = shouldDelay,
            showPlaceholders = loadingTweaks.showPlaceholders,
            applyPlaceholderDelayOnClose = loadingTweaks.applyPlaceholdersOnClose,
            switchOnDragRelease = loadingTweaks.switchOnDragRelease,
            isSheetDragGestureActive = isSheetDragGestureActive,
            sharedBoundsModifier = Modifier.fillMaxWidth().height(carouselHeight),
            expansionFractionProvider = expansionFractionProvider,
            isExpandedOverride = currentSheetState == PlayerSheetState.EXPANDED,
            normalStartThreshold = 0.08f,
            delayAppearThreshold = loadingTweaks.contentAppearThresholdPercent / 100f,
            delayCloseThreshold = 1f - (loadingTweaks.contentCloseThresholdPercent / 100f),
            placeholder = {
                if (loadingTweaks.transparentPlaceholders) {
                    Box(
                        Modifier
                            .height(carouselHeight)
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = albumArtScale
                                scaleY = albumArtScale
                            }
                    )
                } else {
                    AlbumPlaceholder(
                        height = carouselHeight,
                        color = placeholderColor,
                        onColor = placeholderOnColor,
                        modifier = Modifier.graphicsLayer {
                            scaleX = albumArtScale
                            scaleY = albumArtScale
                        }
                    )
                }
            }
        ) {
            AlbumCarouselSection(
                currentSong = song,
                queue = currentPlaybackQueue,
                expansionFraction = 1f,
                currentMediaItemIndex = currentMediaItemIndex,
                requestedScrollIndex = requestedScrollIndex,
                onSongSelected = { newSong, index ->
                    if (newSong.id != song.id || index != currentMediaItemIndex) {
                        onSongSelected(newSong, index)
                    }
                },
                onAlbumClick = onAlbumClick,
                // Edge to edge, one cover at a time: a peek or a gap would read as a seam.
                carouselStyle = if (fullBleed) CarouselStyle.NO_PEEK else carouselStyle,
                itemSpacing = if (fullBleed) 0.dp else 8.dp,
                itemCornerRadius = when {
                    fullBleed -> 0.dp
                    google -> `in`.melo.presentation.material.GoogleTokens.PlayerCoverCorner
                    brutal -> `in`.melo.ui.theme.BrutalTokens.Corner
                    else -> 18.dp
                },
                fillHeight = fullBleed,
                modifier = Modifier
                    .height(carouselHeight)
                    .graphicsLayer {
                        scaleX = albumArtScale
                        scaleY = albumArtScale
                    }
                    // The foot fills back in as the cover flies down to the mini player.
                    .then(if (fullBleed && google) Modifier.clip(RoundedCornerShape(
                        bottomStart = `in`.melo.presentation.material.GoogleTokens.LargeCorner,
                        bottomEnd = `in`.melo.presentation.material.GoogleTokens.LargeCorner,
                    )) else if (fullBleed && !brutal) Modifier.artworkBottomFade(floor = { dockProgress(expansionFractionProvider()) }) else Modifier),
                albumArtQuality = albumArtQuality,
                coverMix = coverMix,
                canvas = canvas,
                canvasPlaying = canvasPlaying,
            )
        }
    }
}

@Composable
internal fun FullPlayerPortraitContent(
    paddingValues: PaddingValues,
    albumCoverSection: @Composable (Modifier) -> Unit,
    songMetadataSection: @Composable () -> Unit,
    playerProgressSection: @Composable () -> Unit,
    controlsSection: @Composable () -> Unit,
    fullBleed: Boolean = false,
    lyricStripSection: @Composable () -> Unit = {},
) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalPlayerColumn(
            bars = paddingValues,
            fullCover = fullBleed,
            cover = albumCoverSection,
            names = songMetadataSection,
            sungLine = { BesideQueue(lyricStripSection) },
            seek = { QueueEdge(playerProgressSection) },
            controls = controlsSection,
        )
        return
    }
    if (fullBleed) {
        FullBleedPortraitContent(paddingValues, albumCoverSection) {
            PlayerDeck(songMetadataSection, lyricStripSection, playerProgressSection, controlsSection)
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        var deckHeightPx by remember { mutableIntStateOf(0) }
        // Keep the deck's own height on a short screen. A cover that is a full screen-width
        // square can push the scrubber and its time labels past the bottom edge; capping it
        // here leaves room for them instead of clipping the end of Now Playing.
        val coverMax = with(density) {
            val room = (maxHeight - paddingValues.calculateTopPadding() - paddingValues.calculateBottomPadding()).toPx()
            (room - deckHeightPx - 16.dp.toPx()).coerceAtLeast(0f).toDp()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(
                    horizontal = 24.dp,
                    vertical = 0.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceAround
        ) {
            // On a phone the cover runs the width and the cap rarely bites. Where it does, as in
            // the side player beside the pages, a width-wide card would crop the art to a band:
            // the cover stays a square as tall as the cap, centred, so the whole art shows.
            albumCoverSection(Modifier.heightIn(max = coverMax).then(Modifier.widthIn(max = coverMax)))
            Box(Modifier.onSizeChanged { deckHeightPx = it.height }) {
                PlayerDeck(songMetadataSection, lyricStripSection, playerProgressSection, controlsSection)
            }
        }
    }
}

/**
 * A foldable half open like a laptop: the cover sits square in the half above the fold, the
 * credits and controls in the half below, and nothing is drawn across the fold itself.
 */
@Composable
internal fun FullPlayerTabletopContent(
    paddingValues: PaddingValues,
    hinge: `in`.melo.sharedui.adaptive.HingeSpan,
    albumCoverSection: @Composable (Modifier) -> Unit,
    songMetadataSection: @Composable () -> Unit,
    lyricStripSection: @Composable () -> Unit,
    playerProgressSection: @Composable () -> Unit,
    controlsSection: @Composable () -> Unit,
) {
    // The fold is given in window coordinates, and the open player fills the window from its
    // top. The halves are sized for that resting place, not for where the sheet is while it
    // slides, so the cover keeps its size the whole way up.
    Column(Modifier.fillMaxSize()) {
        val upper = hinge.start.coerceAtLeast(0.dp)
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(upper)
                .padding(top = paddingValues.calculateTopPadding(), bottom = 8.dp)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight)
            albumCoverSection(Modifier.size(side))
        }
        Spacer(Modifier.height(hinge.end - hinge.start))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = paddingValues.calculateBottomPadding())
                .padding(horizontal = if (`in`.melo.ui.theme.isBrutalDesign()) 0.dp else 24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            PlayerDeck(songMetadataSection, lyricStripSection, playerProgressSection, controlsSection)
        }
    }
}

/**
 * The credits, the line being sung, the scrubber and the transport as one block at its
 * natural height, so nothing opens up between the scrubber and the buttons under it.
 */
@Composable
private fun PlayerDeck(
    songMetadataSection: @Composable () -> Unit,
    lyricStripSection: @Composable () -> Unit,
    playerProgressSection: @Composable () -> Unit,
    controlsSection: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.align(Alignment.Start)) {
            songMetadataSection()
        }
        val spread = LocalDeckSpread.current
        Spacer(Modifier.height(4.dp + spread.title))
        BesideQueue(lyricStripSection)
        QueueEdge(playerProgressSection)
        Spacer(Modifier.height(4.dp + spread.transport))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            controlsSection()
        }
    }
}

/** The line being sung, which goes as the queue comes up over it. */
@Composable
private fun BesideQueue(lyricStripSection: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth().graphicsLayer { alpha = 1f - `in`.melo.presentation.components.QueueDeck.shown }) { lyricStripSection() }

/** The scrubber, whose top is where an open queue ends. */
@Composable
private fun QueueEdge(playerProgressSection: @Composable () -> Unit) {
    // A preview in Settings is not the player: it leaves the queue's line where the player put it.
    val preview = LocalPlayerPreview.current
    if (!preview) androidx.compose.runtime.DisposableEffect(Unit) { onDispose { `in`.melo.presentation.components.QueueDeck.topPx = 0f } }
    Box(
        if (preview) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().onGloballyPositioned {
            `in`.melo.presentation.components.QueueDeck.topPx = it.positionInRoot().y
        },
    ) { playerProgressSection() }
}

/** True inside the player preview in Settings, which must not touch the real player's shared state. */
internal val LocalPlayerPreview = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Widest screen, as a share of its height, on which the cover can run full width. */
private const val FULL_BLEED_MAX_ASPECT = 0.62f

/** The strip between the status bar and the top of the square cover. */
private val FULL_BLEED_TOP_STRIP = 40.dp

/** Between the square cover's foot and the title; the cover's dissolve runs halfway into it. */
private val FULL_BLEED_TITLE_GAP = 20.dp

/** The most a tall screen adds around the transport, split evenly above and below it. */
private val FULL_BLEED_SPREAD_MAX = 48.dp

/** The room left under the full-screen player's deck. */
private val FULL_BLEED_DECK_FOOT = 12.dp

/** Height a tall screen hands the deck: around the transport, and under the title. */
internal data class DeckSpread(val transport: Dp = 0.dp, val title: Dp = 0.dp)

internal val LocalDeckSpread = compositionLocalOf { DeckSpread() }

/**
 * The cover as a full-width square under the top bar, never stretched, so nothing is cut off its
 * sides; the backdrop runs from the screen's top edge to just past it. The deck sits at the foot.
 * Height a tall screen has spare goes first to the gaps around the transport, up to
 * [FULL_BLEED_SPREAD_MAX], then half above the cover and half under the title, so the
 * cover and the credits stay together in the middle of what is left.
 */
@Composable
private fun FullBleedPortraitContent(
    paddingValues: PaddingValues,
    albumCoverSection: @Composable (Modifier) -> Unit,
    deck: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottomPad = paddingValues.calculateBottomPadding()
        // The deck's height without anything granted to it, so what is granted next never
        // feeds back into what is measured.
        var naturalDeckPx by remember { mutableIntStateOf(0) }
        val squareBottom = statusTop + FULL_BLEED_TOP_STRIP + maxWidth
        // On a screen too short for the whole square and the deck, give the deck its height
        // first: the scrubber and time labels sit at the bottom of it and were the part lost
        // when the cover took a full screen-width square.
        val deckHeight = with(density) { naturalDeckPx.toDp() }
        val coverBottom = if (naturalDeckPx == 0) squareBottom else minOf(
            squareBottom,
            (maxHeight - bottomPad - FULL_BLEED_DECK_FOOT - FULL_BLEED_TITLE_GAP - deckHeight)
                .coerceAtLeast(statusTop + FULL_BLEED_TOP_STRIP + 120.dp),
        )
        val (halfSpreadPx, titleExtraPx) = with(density) {
            val slackPx = if (naturalDeckPx == 0) 0 else (
                (maxHeight - bottomPad - FULL_BLEED_DECK_FOOT - coverBottom - FULL_BLEED_TITLE_GAP).roundToPx() -
                    naturalDeckPx
                ).coerceAtLeast(0)
            val half = minOf(slackPx, FULL_BLEED_SPREAD_MAX.roundToPx()) / 2
            // What the transport can't use goes between the cover and the title, so the cover
            // stays the square it is rather than growing and cropping in further.
            half to slackPx - half * 2
        }
        val grantedPx = halfSpreadPx * 2 + titleExtraPx
        val spread = with(density) { DeckSpread(transport = halfSpreadPx.toDp(), title = titleExtraPx.toDp()) }
        if (`in`.melo.ui.theme.isMaterialDesign()) {
            // The cover ends in its own corners, with a flat shade behind the clock alone.
            albumCoverSection(Modifier.height(coverBottom))
            Box(Modifier.fillMaxWidth().height(statusTop).background(LocalMaterialTheme.current.scrim.copy(alpha = 0.55f)))
        } else albumCoverSection(Modifier.height(coverBottom + FULL_BLEED_TITLE_GAP / 2))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomPad)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            CompositionLocalProvider(LocalDeckSpread provides spread) {
                Box(Modifier.fillMaxWidth().onSizeChanged { naturalDeckPx = it.height - grantedPx }) { deck() }
            }
            Spacer(Modifier.height(FULL_BLEED_DECK_FOOT))
        }
    }
}

@Composable
internal fun FullPlayerLandscapeContent(
    paddingValues: PaddingValues,
    banded: Boolean = false,
    lyricStripSection: @Composable () -> Unit = {},
    albumCoverSection: @Composable (Modifier) -> Unit,
    songMetadataSection: @Composable () -> Unit,
    playerProgressSection: @Composable () -> Unit,
    controlsSection: @Composable () -> Unit,
    coverChrome: @Composable BoxScope.() -> Unit = {},
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
    // The cover is a square as wide as its half. On a phone on its side the row fills the
    // screen and the buttons sit on the cover. On a tablet ([banded]) the top bar carries the
    // buttons and the player is a band as tall as the cover, centred, so nothing is pinned to
    // the top over a gap.
    val coverBand = minOf((maxWidth - LANDSCAPE_PANE_GAP) / 2 + LANDSCAPE_COVER_PADDING * 2, maxHeight)
    Row(
        modifier = if (banded) Modifier.fillMaxWidth().height(coverBand) else Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .weight(1f)
        ) {
            albumCoverSection(Modifier.fillMaxHeight())
            // Over the card, which sits under the section's 8dp top padding.
            if (!banded) Box(Modifier.matchParentSize().padding(vertical = 8.dp)) { coverChrome() }
        }
        Spacer(Modifier.width(LANDSCAPE_PANE_GAP))
        if (banded) Column(
            // As portrait stacks them: the title, its lyric line, the scrubber and the controls
            // held together, centred beside the cover.
            modifier = Modifier.fillMaxHeight().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            songMetadataSection()
            Spacer(Modifier.height(4.dp))
            lyricStripSection()
            Spacer(Modifier.height(BANDED_STACK_GAP))
            playerProgressSection()
            Spacer(Modifier.height(BANDED_STACK_GAP))
            controlsSection()
        } else Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            songMetadataSection()
            lyricStripSection()
            playerProgressSection()
            controlsSection()
        }
    }
    }
}

/** The gap between the landscape player's cover and its controls. */
private val LANDSCAPE_PANE_GAP = 9.dp

/** The cover section's padding above and below its card. */
private val LANDSCAPE_COVER_PADDING = 8.dp

/** The gap between the title block, the scrubber and the controls on a tablet on its side. */
private val BANDED_STACK_GAP = 16.dp

/** Room kept for the top bar and the system bars over and under the cover's band. */
private val BANDED_CHROME_ALLOWANCE = 120.dp

/**
 * Whether a window [width] by [height] lays the landscape player out as a band: the side
 * padding (24dp each side) and a half-width cover, plus the top bar, still fit the height.
 * True for a tablet on its side, false for a phone on its side.
 */
internal fun isBandedLandscape(width: Dp, height: Dp): Boolean =
    (width - 48.dp - LANDSCAPE_PANE_GAP) / 2 + LANDSCAPE_COVER_PADDING * 2 + BANDED_CHROME_ALLOWANCE <= height


/** White status bar icons while [on]: over a full-screen cover, whatever the app's theme. */
@Composable
private fun LightStatusIcons(on: () -> Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    val window = androidx.activity.compose.LocalActivity.current?.window ?: return
    val light by remember { derivedStateOf(on) }
    if (light) androidx.compose.runtime.DisposableEffect(window) {
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

/** The player's inks and button colours, from the player scheme in [LocalMaterialTheme]. */
internal data class PlayerPalette(
    val onBase: Color,
    val chromeDark: Boolean,
    val chromeContent: Color,
    val onAccent: Color,
    val playPause: TransportButtonColors,
    val skip: TransportButtonColors,
    val placeholder: Color,
    val placeholderOn: Color,
)

/**
 * The player's colours. Over the artwork backdrop the ink is white with a cast of the cover's
 * hue, changing with each cover; on a plain theme it is the scheme's own. The top buttons wear
 * the dock's glass and its ink.
 */
@Composable
internal fun playerPalette(artworkGradient: Boolean): PlayerPalette {
    val scheme = LocalMaterialTheme.current
    val onBase = if (artworkGradient) rememberPlayerInk() else scheme.onPrimaryContainer
    return PlayerPalette(
        onBase = onBase,
        chromeDark = scheme.surface.luminance() < 0.5f,
        chromeContent = when {
            // Google's buttons sit on a tonal container of the player scheme, so they take its ink.
            `in`.melo.ui.theme.isMaterialDesign() -> scheme.onSurface
            artworkGradient -> onBase
            else -> scheme.onSurface
        },
        onAccent = scheme.onPrimary,
        playPause = expressivePlayPauseButtonColors(scheme),
        skip = TransportButtonColors(container = scheme.primary, content = scheme.onPrimary),
        placeholder = onBase.copy(alpha = 0.1f),
        placeholderOn = onBase.copy(alpha = 0.2f),
    )
}

/**
 * The player's top bar: the collapse button, "Now playing", and the Together, cast, queue and
 * options buttons. [onMenu] null leaves the options button out.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerTopBar(
    alpha: () -> Float,
    collapseIcon: Int,
    collapseDescription: Int,
    chromeDark: Boolean,
    chromeContent: Color,
    chromeVeil: Color,
    inTogetherRoom: Boolean,
    onCollapse: () -> Unit,
    onTogether: () -> Unit,
    onCast: () -> Unit,
    onQueue: () -> Unit,
    onMenu: (() -> Unit)?,
    /** The cover runs from edge to edge under the bar. */
    overCover: Boolean = false,
) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalPlayerBar(
            overCover, collapseIcon, collapseDescription, inTogetherRoom, onCollapse, onTogether, onCast, onQueue, onMenu,
            Modifier.graphicsLayer { this.alpha = alpha() },
        )
        return
    }
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GooglePlayerBar(
            collapseIcon, collapseDescription, inTogetherRoom, onCollapse, onTogether, onCast, onQueue, onMenu,
            Modifier.graphicsLayer { this.alpha = alpha() },
        )
        return
    }
    TopAppBar(
        modifier = Modifier.graphicsLayer { this.alpha = alpha() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = LocalMaterialTheme.current.onPrimaryContainer,
        ),
        title = {
            Text(
                modifier = Modifier.padding(start = 18.dp),
                text = stringResource(R.string.player_now_playing),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLargeEmphasized,
                fontWeight = FontWeight.SemiBold
            )
        },
        navigationIcon = {
            // 14dp of padding before the 42dp button, the button at the end.
            Box(
                modifier = Modifier.width(56.dp).height(42.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .playerDockGlass(CircleShape, chromeDark, veil = chromeVeil)
                        .clickable(onClick = onCollapse),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = meloPainter(collapseIcon),
                        contentDescription = stringResource(collapseDescription),
                        tint = chromeContent
                    )
                }
            }
        },
        actions = {
            Row(
                modifier = Modifier.padding(end = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Fork: the Spotify Jam (in.melo.auto.JamPhone); lost in the 1.6.0 merge, back (Paul 17.12.)
                `in`.melo.auto.JamPhoneButton(Modifier.size(height = 42.dp, width = 50.dp).playerDockGlass(CircleShape, chromeDark, veil = chromeVeil), chromeContent)
                // Melo Together: listening in a room shows here, a tap away from the room.
                if (inTogetherRoom) Box(
                    modifier = Modifier
                        .size(height = 42.dp, width = 50.dp)
                        .playerDockGlass(CircleShape, chromeDark, veil = chromeVeil)
                        .clickable(onClick = onTogether),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = meloPainter(R.drawable.rounded_group_24),
                        contentDescription = stringResource(R.string.together_title),
                        tint = `in`.melo.ui.theme.meloPositiveColor
                    )
                }
                Box(
                    modifier = Modifier
                        .size(height = 42.dp, width = 50.dp)
                        .playerDockGlass(CircleShape, chromeDark, veil = chromeVeil)
                        .clickable(onClick = onCast),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = meloPainter(R.drawable.rounded_cast_24),
                        contentDescription = stringResource(R.string.player_cd_cast),
                        tint = chromeContent
                    )
                }
                Box(
                    modifier = Modifier
                        .size(height = 42.dp, width = 50.dp)
                        .playerDockGlass(CircleShape, chromeDark, veil = chromeVeil)
                        .clickable(onClick = onQueue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = meloPainter(R.drawable.rounded_queue_music_24),
                        contentDescription = stringResource(R.string.player_cd_open_queue),
                        tint = chromeContent
                    )
                }
                if (onMenu != null) Box(
                    modifier = Modifier
                        .size(42.dp)
                        .playerDockGlass(CircleShape, chromeDark, veil = chromeVeil)
                        .clickable(onClick = onMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MeloIcons.MoreVert,
                        contentDescription = stringResource(R.string.player_cd_more_options),
                        tint = chromeContent
                    )
                }
            }
        }
    )
}
