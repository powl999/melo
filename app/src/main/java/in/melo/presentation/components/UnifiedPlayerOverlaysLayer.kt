/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import android.util.Log
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import `in`.melo.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import `in`.melo.data.model.Song
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.presentation.viewmodel.StablePlayerState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

@Composable
internal fun UnifiedPlayerQueueLayer(
    shouldRenderLayer: Boolean,
    keepQueueSheetWarm: Boolean,
    albumColorScheme: ColorScheme,
    queueScrimAlpha: Float,
    showQueueSheet: Boolean,
    isQueueCollapsing: Boolean,
    queueHiddenOffsetPx: Float,
    queueSheetOffset: Animatable<Float, AnimationVector1D>,
    queueSheetHeightPx: Float,
    onQueueSheetHeightPxChange: (Float) -> Unit,
    playerViewModel: PlayerViewModel,
    currentPlaybackQueue: ImmutableList<Song>,
    currentQueueSourceName: String,
    currentMediaItemIndex: Int,
    infrequentPlayerState: StablePlayerState,
    activeTimerValueDisplay: State<String?>,
    activeTimerDurationMinutes: State<Int?>,
    isEndOfTrackTimerActive: State<Boolean>,
    onDismissQueue: () -> Unit,
    onSongInfoClick: (Song) -> Unit,
    onPlaySong: (Song, Int) -> Unit,
    onRemoveSong: (String, Int) -> Unit,
    onReorder: (Int, Int) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onClearQueue: () -> Unit,
    onSetPredefinedTimer: (Int) -> Unit,
    onSetEndOfTrackTimer: (Boolean) -> Unit,
    onOpenCustomTimePicker: () -> Unit,
    onCancelTimer: () -> Unit,
    onQueueDragStart: () -> Unit,
    onQueueDrag: (Float) -> Unit,
    onQueueRelease: (Float, Float) -> Unit,
    queuePredictiveBackProgress: Animatable<Float, AnimationVector1D>,
    queuePredictiveBackSwipeEdge: State<Int?>
) {
    if (!shouldRenderLayer) return

    val deckTopPx = QueueDeck.topPx
    val coverModifier = if (deckTopPx > 0f) {
        Modifier.fillMaxWidth().height(with(androidx.compose.ui.platform.LocalDensity.current) { deckTopPx.toDp() })
    } else {
        Modifier.fillMaxSize()
    }
    val queueSettings by playerViewModel.settings.collectAsStateWithLifecycle()
    // How far the queue is in: 0 hidden, 1 open.
    val queueShown: () -> Float = {
        val height = queueSheetHeightPx
        if (height <= 0f) 0f else (1f - queueSheetOffset.value / height).coerceIn(0f, 1f)
    }
    LaunchedEffect(queueSheetOffset, queueSheetHeightPx, showQueueSheet, isQueueCollapsing) {
        androidx.compose.runtime.snapshotFlow { if (showQueueSheet || isQueueCollapsing) queueShown() else 0f }
            .collect { QueueDeck.shown = it }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { QueueDeck.shown = 0f } }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val screenHeight = maxHeight
      // The sheet fills this box, so the box gives its height without the queue being composed
      // while hidden (at launch that was the longest frame before the first one shown).
      Box(modifier = coverModifier.clipToBounds().onSizeChanged { size ->
          val measuredHeight = size.height.toFloat()
          if (queueSheetHeightPx != measuredHeight) onQueueSheetHeightPxChange(measuredHeight)
      }) {
        if (showQueueSheet || isQueueCollapsing) {
            // The same backdrop the player draws, laid out at the player's full height so the
            // two meet at the scrubber without a seam: the cover and its credits go, the deck stays.
            val backdropModifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(screenHeight)
                .graphicsLayer { alpha = queueShown() }
            val artwork = infrequentPlayerState.currentSong?.albumArtUriString
            val queueBackdrop = `in`.melo.data.preferences.PlayerLook.of(queueSettings).queueBackdrop
            // A player of one plain colour: its queue lies on the same sheet of it.
            if (queueBackdrop == `in`.melo.data.preferences.PlayerBackdrop.NONE) {
                Box(backdropModifier.background(albumColorScheme.primaryContainer))
            } else {
                `in`.melo.presentation.components.player.PlayerBackdropLayer(queueBackdrop, artwork, backdropModifier)
            }
        }

        if (showQueueSheet || keepQueueSheetWarm) {
            MaterialTheme(
                colorScheme = albumColorScheme,
                typography = MaterialTheme.typography,
                shapes = MaterialTheme.shapes
            ) {
                QueueBottomSheet(
                    viewModel = playerViewModel,
                    modifier = Modifier
                        .fillMaxSize()
                        // Hidden but kept warm: out of the way so it takes no touches meant for the player.
                        .offset {
                            IntOffset(0, if (showQueueSheet || isQueueCollapsing) 0 else queueHiddenOffsetPx.roundToInt().coerceAtLeast(0))
                        }
                        .graphicsLayer {
                            val shown = queueShown()
                            alpha = if (showQueueSheet || isQueueCollapsing) shown else 0f
                            translationY = (1f - shown) * 26.dp.toPx()
                        },
                    queue = currentPlaybackQueue,
                    currentQueueSourceName = currentQueueSourceName,
                    currentSongId = infrequentPlayerState.currentSong?.id,
                    currentMediaItemIndex = currentMediaItemIndex,
                    isVisible = showQueueSheet,
                    isPlaying = infrequentPlayerState.isPlaying,
                    onDismiss = onDismissQueue,
                    onSongInfoClick = onSongInfoClick,
                    onPlaySong = onPlaySong,
                    onRemoveSong = onRemoveSong,
                    onReorder = onReorder,
                    repeatMode = infrequentPlayerState.repeatMode,
                    isShuffleOn = infrequentPlayerState.isShuffleEnabled,
                    onToggleRepeat = onToggleRepeat,
                    onToggleShuffle = onToggleShuffle,
                    onClearQueue = onClearQueue,
                    activeTimerValueDisplay = activeTimerValueDisplay,
                    activeTimerDurationMinutes = activeTimerDurationMinutes,
                        isEndOfTrackTimerActive = isEndOfTrackTimerActive,
                    onSetPredefinedTimer = onSetPredefinedTimer,
                    onSetEndOfTrackTimer = onSetEndOfTrackTimer,
                    onOpenCustomTimePicker = onOpenCustomTimePicker,
                    onCancelTimer = onCancelTimer,
                    onQueueDragStart = onQueueDragStart,
                    onQueueDrag = onQueueDrag,
                    onQueueRelease = onQueueRelease,
                    predictiveBackProgress = queuePredictiveBackProgress,
                    predictiveBackSwipeEdge = queuePredictiveBackSwipeEdge,
                    queueSheetOffset = queueSheetOffset
                )
            }
        }
      }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun UnifiedPlayerSongInfoLayer(
    selectedSongForInfo: Song?,
    albumColorScheme: ColorScheme,
    playerViewModel: PlayerViewModel,
    currentPlaybackQueueProvider: () -> ImmutableList<Song>,
    currentQueueSourceNameProvider: () -> String,
    onDismissSongInfo: () -> Unit,
    onNavigateToAlbum: (Song) -> Unit,
    onNavigateToArtist: (Song) -> Unit,
    onStartRadio: (Song) -> Unit,
) {
    // The sheets opened from the song menu outlive the menu, which closes behind them.
    var showAudioEffects by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val timerValue by playerViewModel.activeTimerValueDisplay.collectAsStateWithLifecycle()
    val timerMinutes by playerViewModel.activeTimerDurationMinutes.collectAsStateWithLifecycle()
    val endOfTrackTimer by playerViewModel.isEndOfTrackTimerActive.collectAsStateWithLifecycle()
    val playCount by playerViewModel.playCount.collectAsStateWithLifecycle()
    var changingSource by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Song?>(null) }
    if (showAudioEffects) {
        val playingNow by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
        AudioPipelineDialog(
            onDismiss = { showAudioEffects = false },
            onChangeSource = playingNow.currentSong?.takeIf { `in`.melo.data.sources.SourcePicks.canChange(it.id) }
                ?.let { song -> { showAudioEffects = false; changingSource = song } },
        )
    }
    changingSource?.let { `in`.melo.presentation.components.sources.ChangeSourceSheet(it, playerViewModel) { changingSource = null } }
    selectedSongForInfo?.let { staticSong ->
        val favorites by playerViewModel.model.favorites.collectAsStateWithLifecycle()
        val liveSong = staticSong.copy(isFavorite = staticSong.id in favorites)
        val playing by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
        val automix by `in`.melo.data.settings.MixSettings.smartFadeEnabled.collectAsStateWithLifecycle()
        val settingsStore = `in`.melo.data.preferences.SettingsStore.get(androidx.compose.ui.platform.LocalContext.current)
        val settings by settingsStore.settings.collectAsStateWithLifecycle()
        val speed = rememberSpeedOf(liveSong)
        val lyricsOffset by playerViewModel.lyricsSyncOffset.collectAsStateWithLifecycle()
        val speedHold = rememberSpeedHold()
        MaterialTheme(
            colorScheme = albumColorScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes
        ) {
            SongInfoBottomSheet(
                song = liveSong,
                isFavorite = liveSong.isFavorite,
                playerViewModel = playerViewModel,
                onToggleFavorite = { playerViewModel.toggleFavoriteSpecificSong(liveSong) },
                onDismiss = onDismissSongInfo,
                onPlaySong = {
                    playerViewModel.showAndPlaySong(
                        song = liveSong,
                        contextSongs = currentPlaybackQueueProvider(),
                        queueName = currentQueueSourceNameProvider()
                    )
                },
                onAddToQueue = { playerViewModel.addSongToQueue(liveSong) },
                onAddNextToQueue = { playerViewModel.addSongNextToQueue(liveSong) },
                onNavigateToAlbum = { onNavigateToAlbum(liveSong) },
                onNavigateToArtist = { onNavigateToArtist(liveSong) },
                onStartRadio = { onStartRadio(liveSong) },
                // The playing track (the full player's ⋮ button) is not removed from the queue from here.
                removeFromListTrigger = if (playing.currentSong?.id == liveSong.id) null else ({
                    playerViewModel.removeSongFromQueue(liveSong.id)
                    onDismissSongInfo()
                }),
                // The popup lives in the player and lays the next transition out on its own.
                onAutomixOverview = if (automix && playing.currentSong?.id == liveSong.id) ({
                    `in`.melo.presentation.components.player.MixViewRequest.open = true
                }) else null,
                // Only over the playing track, where the clip it changes is on screen.
                preferredCanvas = settings.preferredCanvas.takeIf { settings.animatedCanvas && `in`.melo.presentation.utils.PerformancePause.COVERS !in `in`.melo.presentation.utils.LocalPerformancePauses.current && playing.currentSong?.id == liveSong.id },
                onPreferredCanvasChange = { choice -> settingsStore.update { it.copy(preferredCanvas = choice) } },
                // The rest of the player's options, over the track that is playing.
                sleepTimerPage = { close ->
                    SleepTimerContent(
                        onPlayCounter = playerViewModel::playCounted,
                        activeTimerValueDisplay = timerValue,
                        activeTimerDurationMinutes = timerMinutes,
                        playCount = playCount,
                        isEndOfTrackTimerActive = endOfTrackTimer,
                        onDismiss = close,
                        onCancelCountedPlay = playerViewModel::cancelCountedPlay,
                        onSetPredefinedTimer = playerViewModel::setSleepTimer,
                        onSetEndOfTrackTimer = playerViewModel::setEndOfTrackTimer,
                        onCancelTimer = playerViewModel::cancelSleepTimer,
                        showHeader = false,
                    )
                },
                sleepTimerValue = timerValue,
                speedPage = if (playing.currentSong?.id == liveSong.id) ({ SpeedPanel(liveSong) }) else null,
                speedValue = if (speedHold == null) speedLabel(speed) else null,
                speedOff = speedHoldReason(speedHold),
                onAudioEffects = { showAudioEffects = true },
                lyricsOffsetMillis = lyricsOffset,
                lyricsOffsetPage = if (playing.currentSong?.id == liveSong.id) ({
                    val offset by playerViewModel.lyricsSyncOffset.collectAsStateWithLifecycle()
                    val onScreen by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
                    val setOffset: (Int) -> Unit = { value -> playerViewModel.setLyricsSyncOffset(liveSong.id, value) }
                    LyricsSyncControls(
                        offsetMillis = offset,
                        onOffsetChange = setOffset,
                        tap = rememberLyricTapTiming(
                            liveSong.id, onScreen.lyrics?.synced, playerViewModel.currentPlaybackPosition, offset,
                            onScreen.isPlaying && !onScreen.isBuffering, setOffset,
                        ),
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onAccentColor = MaterialTheme.colorScheme.onPrimary,
                        onBackgroundColor = MaterialTheme.colorScheme.onSurface,
                    )
                }) else null,
                onResetLyrics = if (playing.currentSong?.id == liveSong.id) ({ playerViewModel.resetLyricsForCurrentSong() }) else null,
                automixEnabled = if (playing.currentSong?.id == liveSong.id) settings.automixEnabled else null,
                onToggleAutomix = { settingsStore.update { it.copy(automixEnabled = !it.automixEnabled) } },
                asMenu = playing.currentSong?.id == liveSong.id,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun UnifiedPlayerQueueAndSongInfoHost(
    shouldRenderHost: Boolean,
    keepQueueSheetWarm: Boolean,
    isQueueTelemetryActive: Boolean,
    albumColorScheme: ColorScheme,
    queueScrimAlpha: Float,
    showQueueSheet: Boolean,
    isQueueCollapsing: Boolean,
    queueHiddenOffsetPx: Float,
    queueSheetOffset: Animatable<Float, AnimationVector1D>,
    queueSheetHeightPx: Float,
    onQueueSheetHeightPxChange: (Float) -> Unit,
    currentQueueSourceName: String,
    infrequentPlayerState: StablePlayerState,
    playerViewModel: PlayerViewModel,
    selectedSongForInfo: Song?,
    onSelectedSongForInfoChange: (Song?) -> Unit,
    onAnimateQueueSheet: (Boolean) -> Unit,
    onBeginQueueDrag: () -> Unit,
    onDragQueueBy: (Float) -> Unit,
    onEndQueueDrag: (Float, Float) -> Unit,
    onNavigateToAlbum: (Song) -> Unit,
    onNavigateToArtist: (Song) -> Unit,
    onStartRadio: (Song) -> Unit,
    queuePredictiveBackProgress: Animatable<Float, AnimationVector1D>,
    queuePredictiveBackSwipeEdge: State<Int?>
) {
    if (!shouldRenderHost) return

    // Scoped queue collection: only the queue sheet / song-info host observes
    // the queue. The outer player sheet no longer recomposes on queue changes.
    val currentPlaybackQueue by playerViewModel.queueFlow.collectAsStateWithLifecycle()
    val latestPlaybackQueue = rememberUpdatedState(currentPlaybackQueue)
    val latestQueueSourceName = rememberUpdatedState(currentQueueSourceName)
    val inactiveTimerValueDisplayState = rememberUpdatedState<String?>(null)
    val inactiveTimerDurationMinutesState = rememberUpdatedState<Int?>(null)
    val inactiveEndOfTrackTimerActiveState = rememberUpdatedState(false)
    val activeTimerValueDisplay: State<String?> =
        if (isQueueTelemetryActive) {
            playerViewModel.activeTimerValueDisplay.collectAsStateWithLifecycle()
        } else {
            inactiveTimerValueDisplayState
        }
    val activeTimerDurationMinutes: State<Int?> =
        if (isQueueTelemetryActive) {
            playerViewModel.activeTimerDurationMinutes.collectAsStateWithLifecycle()
        } else {
            inactiveTimerDurationMinutesState
        }
    val isEndOfTrackTimerActive: State<Boolean> =
        if (isQueueTelemetryActive) {
            playerViewModel.isEndOfTrackTimerActive.collectAsStateWithLifecycle()
        } else {
            inactiveEndOfTrackTimerActiveState
        }

    CompositionLocalProvider(
        LocalMaterialTheme provides albumColorScheme
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val onDismissQueueRequest = remember(onAnimateQueueSheet) { { onAnimateQueueSheet(false) } }
            val onQueueSongInfoClick = remember(onSelectedSongForInfoChange) {
                { song: Song -> onSelectedSongForInfoChange(song) }
            }
            val onPlayQueueSong = remember(playerViewModel) {
                { song: Song, index: Int ->
                    playerViewModel.showAndPlaySong(
                        song = song,
                        contextSongs = latestPlaybackQueue.value,
                        queueName = latestQueueSourceName.value,
                        indexInQueue = index
                    )
                }
            }
            val onRemoveQueueSong = remember(playerViewModel) {
                { id: String, index: Int -> playerViewModel.removeSongFromQueue(id, index) }
            }
            val onReorderQueue = remember(playerViewModel) {
                { from: Int, to: Int -> playerViewModel.reorderQueueItem(from, to) }
            }
            val onToggleRepeat = remember(playerViewModel) { { playerViewModel.cycleRepeatMode() } }
            val onToggleShuffle = remember(playerViewModel) { { playerViewModel.toggleShuffle() } }
            val onClearQueue = remember(playerViewModel) { { playerViewModel.clearQueueExceptCurrent() } }
            val onSetPredefinedTimer = remember(playerViewModel) {
                { minutes: Int -> playerViewModel.setSleepTimer(minutes) }
            }
            val onSetEndOfTrackTimer = remember(playerViewModel) {
                { enable: Boolean -> playerViewModel.setEndOfTrackTimer(enable) }
            }
            val onOpenCustomTimePicker: () -> Unit = remember {
                { Log.d("TimerOptions", "OpenCustomTimePicker clicked") }
            }
            val onCancelTimer = remember(playerViewModel) { { playerViewModel.cancelSleepTimer() } }
            val onQueueStartDrag = remember(onBeginQueueDrag) { { onBeginQueueDrag() } }
            val onQueueDrag = remember(onDragQueueBy) { { drag: Float -> onDragQueueBy(drag) } }
            val onQueueRelease = remember(onEndQueueDrag) {
                { drag: Float, vel: Float -> onEndQueueDrag(drag, vel) }
            }
            val playbackQueueProvider = remember {
                { latestPlaybackQueue.value }
            }
            val queueSourceNameProvider = remember {
                { latestQueueSourceName.value }
            }

            UnifiedPlayerQueueLayer(
                shouldRenderLayer = true,
                keepQueueSheetWarm = keepQueueSheetWarm,
                albumColorScheme = albumColorScheme,
                queueScrimAlpha = queueScrimAlpha,
                showQueueSheet = showQueueSheet,
                isQueueCollapsing = isQueueCollapsing,
                queueHiddenOffsetPx = queueHiddenOffsetPx,
                queueSheetOffset = queueSheetOffset,
                queueSheetHeightPx = queueSheetHeightPx,
                onQueueSheetHeightPxChange = onQueueSheetHeightPxChange,
                playerViewModel = playerViewModel,
                currentPlaybackQueue = currentPlaybackQueue,
                currentQueueSourceName = currentQueueSourceName,
                currentMediaItemIndex = infrequentPlayerState.currentMediaItemIndex,
                infrequentPlayerState = infrequentPlayerState,
                activeTimerValueDisplay = activeTimerValueDisplay,
                activeTimerDurationMinutes = activeTimerDurationMinutes,
                isEndOfTrackTimerActive = isEndOfTrackTimerActive,
                onDismissQueue = onDismissQueueRequest,
                onSongInfoClick = onQueueSongInfoClick,
                onPlaySong = onPlayQueueSong,
                onRemoveSong = onRemoveQueueSong,
                onReorder = onReorderQueue,
                onToggleRepeat = onToggleRepeat,
                onToggleShuffle = onToggleShuffle,
                onClearQueue = onClearQueue,
                onSetPredefinedTimer = onSetPredefinedTimer,
                onSetEndOfTrackTimer = onSetEndOfTrackTimer,
                onOpenCustomTimePicker = onOpenCustomTimePicker,
                onCancelTimer = onCancelTimer,
                onQueueDragStart = onQueueStartDrag,
                onQueueDrag = onQueueDrag,
                onQueueRelease = onQueueRelease,
                queuePredictiveBackProgress = queuePredictiveBackProgress,
                queuePredictiveBackSwipeEdge = queuePredictiveBackSwipeEdge
            )

            UnifiedPlayerSongInfoLayer(
                selectedSongForInfo = selectedSongForInfo,
                albumColorScheme = albumColorScheme,
                playerViewModel = playerViewModel,
                currentPlaybackQueueProvider = playbackQueueProvider,
                currentQueueSourceNameProvider = queueSourceNameProvider,
                onDismissSongInfo = { onSelectedSongForInfoChange(null) },
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onStartRadio = onStartRadio
            )
        }
    }
}

