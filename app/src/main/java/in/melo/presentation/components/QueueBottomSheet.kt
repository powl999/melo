/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.layout.statusBarsPadding
import `in`.melo.presentation.brutal.ruleBelow
import `in`.melo.presentation.brutal.ruleBefore
import `in`.melo.ui.theme.brutalShadow
import androidx.compose.foundation.border

import `in`.melo.ui.theme.MeloMotion
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.glass.meloGlass
import `in`.melo.ui.glass.menuScrimColor
import `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import `in`.melo.ui.theme.controlFill
import `in`.melo.data.model.toMusic
import `in`.melo.data.youtube.youTubeVideoId
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.MeloAlpha
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.subcomps.PlayingEqIcon
import `in`.melo.presentation.components.player.AnimatedPlaybackControls
import `in`.melo.presentation.viewmodel.PlayerUiState
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.presentation.utils.LocalAppHapticsConfig
import `in`.melo.presentation.utils.performAppCompatHapticFeedback
import `in`.melo.ui.theme.GoogleSansRounded
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import `in`.melo.presentation.components.scoped.QueueItemDismissGestureHandler
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import coil.size.Size
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.RandomAccess
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlin.math.abs
import `in`.melo.ui.theme.MeloLayout

private data class QueueUndoBarProjection(
    val isVisible: Boolean = false,
    val removedSongTitle: String = ""
)

private fun PlayerUiState.toQueueUndoBarProjection(): QueueUndoBarProjection =
    QueueUndoBarProjection(
        isVisible = showQueueItemUndoBar,
        removedSongTitle = lastRemovedQueueSong?.title.orEmpty()
    )

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun QueueBottomSheet(
    viewModel: PlayerViewModel,
    queue: List<Song>,
    currentQueueSourceName: String,
    currentSongId: String?,
    currentMediaItemIndex: Int = -1,
    isVisible: Boolean,
    isPlaying: Boolean,
    repeatMode: Int,
    isShuffleOn: Boolean,
    onDismiss: () -> Unit,
    onSongInfoClick: (Song) -> Unit,
    onPlaySong: (Song, Int) -> Unit,
    onRemoveSong: (String, Int) -> Unit,
    onReorder: (from: Int, to: Int) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onClearQueue: () -> Unit,
    activeTimerValueDisplay: androidx.compose.runtime.State<String?>,
    activeTimerDurationMinutes: androidx.compose.runtime.State<Int?>,
    isEndOfTrackTimerActive: androidx.compose.runtime.State<Boolean>,
    onSetPredefinedTimer: (minutes: Int) -> Unit,
    onSetEndOfTrackTimer: (enable: Boolean) -> Unit,
    onOpenCustomTimePicker: () -> Unit,
    onCancelTimer: () -> Unit,
    onQueueDragStart: () -> Unit,
    onQueueDrag: (Float) -> Unit,
    onQueueRelease: (Float, Float) -> Unit,
    predictiveBackProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    predictiveBackSwipeEdge: androidx.compose.runtime.State<Int?>,
    queueSheetOffset: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = MeloLayout.SheetShape,
) {
    val colors = MaterialTheme.colorScheme
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    var showTimerOptions by rememberSaveable { mutableStateOf(false) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showClearQueueDialog by remember { mutableStateOf(false) }
    // Hoist resource strings at composition time so they react to locale changes
    // and can be safely captured in onClick lambdas.
    val queueNamedSuffixTemplate = stringResource(R.string.queue_save_playlist_named)
    val queueCurrentLabel = stringResource(R.string.queue_save_playlist_current)

    LaunchedEffect(isVisible) {
        if (!isVisible) {
            showTimerOptions = false
            showSpeed = false
            showClearQueueDialog = false
        }
    }

    // Use the real player index from MediaController if available to resolve duplicates.
    // Fall back to ID search only if index is invalid (-1).
    val currentSongIndex = remember(queue, currentSongId, currentMediaItemIndex) {
        if (currentMediaItemIndex in queue.indices && queue[currentMediaItemIndex].id == currentSongId) {
            currentMediaItemIndex
        } else {
            queue.indexOfFirst { it.id == currentSongId }
        }
    }

    val speed = rememberSpeedOf(queue.getOrNull(currentSongIndex))

    // Read show queue history preference
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val queuedState = remember(viewModel) { viewModel.queuedCount }.collectAsStateWithLifecycle()
    val canRefreshRecommendations by remember(viewModel) { viewModel.canRefreshRecommendations }.collectAsStateWithLifecycle()
    val autoplayFromId by remember(viewModel) { viewModel.autoplayFromId }.collectAsStateWithLifecycle()
    val isRefreshingRecommendations by remember(viewModel) { viewModel.isRefreshingRecommendations }.collectAsStateWithLifecycle()
    val showQueueHistory = settingsState.showQueueHistory

    // The list holds a window of the queue around the playing song: up to
    // QUEUE_HISTORY_SHOWN played songs above it (when history is on), every song added by hand,
    // QUEUE_CONTEXT_SHOWN songs of the album or playlist and QUEUE_AUTOPLAY_SHOWN autoplay songs.
    // Scrolling to the foot of the list lets more in. The window is one run of the queue, so a
    // row's place in it plus queueIndexOffset is always its place in the queue.
    val queueIndexOffset = when {
        currentSongIndex < 0 -> 0
        showQueueHistory -> (currentSongIndex - QUEUE_HISTORY_SHOWN).coerceAtLeast(0)
        else -> currentSongIndex
    }
    val queuedCountNow = queuedState.value
    // Where the album or playlist begins after the songs added by hand, and where autoplay's begin.
    val contextStart = if (currentSongIndex < 0) 0 else (currentSongIndex + 1 + queuedCountNow).coerceIn(0, queue.size)
    val autoplayStart = remember(queue, contextStart, autoplayFromId) {
        val id = autoplayFromId
        if (id == null) queue.size
        else (contextStart until queue.size).firstOrNull { queue[it].id == id } ?: queue.size
    }
    var contextShown by remember(currentSongId) { mutableIntStateOf(QUEUE_CONTEXT_SHOWN) }
    var autoplayShown by remember(currentSongId) { mutableIntStateOf(QUEUE_AUTOPLAY_SHOWN) }
    val displayEnd = if (contextStart + contextShown < autoplayStart) {
        contextStart + contextShown
    } else {
        (autoplayStart + autoplayShown).coerceAtMost(queue.size)
    }.coerceIn(queueIndexOffset, queue.size)

    // Use subList when possible to avoid copying large queues.
    val displaySongs = remember(queue, queueIndexOffset, displayEnd) {
        if (queueIndexOffset == 0 && displayEnd == queue.size) {
            queue
        } else if (queue is RandomAccess) {
            queue.subList(queueIndexOffset, displayEnd)
        } else {
            queue.subList(queueIndexOffset, displayEnd).toList()
        }
    }

    // Calculate the display index of the current song (depends on whether we show history or not).
    val currentSongDisplayIndex = remember(currentSongIndex, queueIndexOffset) {
        if (currentSongIndex < 0) -1 else currentSongIndex - queueIndexOffset
    }

    val autoplayHeading: @Composable (Modifier) -> Unit = { headingModifier ->
        QueueAutoplaySection(
            enabled = settingsState.autoplaySimilarSongs,
            seedVideoId = queue.getOrNull(currentSongIndex)?.toMusic()?.youTubeVideoId,
            onStyle = viewModel::chooseAutoplayStyle,
            onSwitch = { viewModel.updateSettings { it.copy(autoplaySimilarSongs = !it.autoplaySimilarSongs) } },
            modifier = headingModifier,
        )
    }
    val listState = rememberLazyListState()
    val queueCoroutineScope = rememberCoroutineScope()
    val displaySongCount = displaySongs.size

    // Local order used only while previewing a drag reorder.
    var reorderPreviewOrder by remember { mutableStateOf<List<Int>?>(null) }
    var reorderPreviewKeys by remember { mutableStateOf<List<Long>?>(null) }
    var reorderPreviewBaseQueue by remember { mutableStateOf<List<Song>?>(null) }
    var pendingReorderExpectedIds by remember { mutableStateOf<List<String>?>(null) }
    var pendingReorderGraceUpdates by remember { mutableIntStateOf(0) }

    // Stable keys for queue rows to prevent state recycling glitches on remove/reorder.
    // Start empty so opening the sheet does not eagerly allocate IDs/keys for the entire queue.
    var committedDisplaySongIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var committedDisplayKeys by remember { mutableStateOf<List<Long>>(emptyList()) }
    val reducedMotion = `in`.melo.presentation.utils.rememberReducedMotion()
    var nextStableQueueItemKey by remember { mutableLongStateOf(0L) }

    // Track queue order by content (not list identity) to avoid clearing preview
    // when upstream emits equivalent list instances during drag.
    var reorderPreviewQueueSignature by remember { mutableStateOf<Int?>(null) }
    val displaySongsSignature = remember(displaySongs, queueIndexOffset) {
        (queueIndexOffset * 31) + System.identityHashCode(displaySongs)
    }

    // --- REORDER STATE ---
    var lastMovedFrom by remember { mutableStateOf<Int?>(null) }
    var lastMovedTo by remember { mutableStateOf<Int?>(null) }
    var reorderHandleInUse by remember { mutableStateOf(false) }
    val updatedReorderHandleInUse by rememberUpdatedState(reorderHandleInUse)

    val reorderableState = rememberReorderableLazyListState(
        lazyListState = listState,
        onMove = { from, to ->
            if (reorderPreviewOrder == null) {
                reorderPreviewBaseQueue = queue
            }
            val currentOrder = reorderPreviewOrder
                ?: List(displaySongCount) { queueIndexOffset + it }
            val currentKeys = reorderPreviewKeys
                ?: committedDisplayKeys.takeIf { it.size == displaySongCount }
                ?: List(displaySongCount) { (queueIndexOffset + it).toLong() }

            val keyToLocalIndex = HashMap<Long, Int>(displaySongCount).apply {
                for (index in 0 until displaySongCount) {
                    val stableKey = currentKeys.getOrNull(index) ?: (queueIndexOffset + index).toLong()
                    put(stableKey, index)
                }
            }

            fun resolveKeyToIndex(key: Any?): Int? {
                val stableKey = key as? Long ?: return null
                keyToLocalIndex[stableKey]?.let { return it }
                val defaultIndex = (stableKey - queueIndexOffset).toInt()
                return defaultIndex.takeIf { it in 0 until displaySongCount }
            }

            val fromLocalIndex = resolveKeyToIndex(from.key) ?: return@rememberReorderableLazyListState
            val toLocalIndex = resolveKeyToIndex(to.key) ?: return@rememberReorderableLazyListState
            if (fromLocalIndex == toLocalIndex) return@rememberReorderableLazyListState
            // Only the songs still to come move: none goes above the playing song or into what has played.
            val playingAt = currentSongIndex - queueIndexOffset
            if (playingAt >= 0 && (toLocalIndex <= playingAt || fromLocalIndex <= playingAt)) return@rememberReorderableLazyListState

            reorderPreviewOrder = currentOrder.toMutableList().apply {
                add(toLocalIndex, removeAt(fromLocalIndex))
            }
            reorderPreviewKeys = currentKeys.toMutableList().apply {
                add(toLocalIndex, removeAt(fromLocalIndex))
            }
            if (lastMovedFrom == null) {
                lastMovedFrom = fromLocalIndex
            }
            lastMovedTo = toLocalIndex
        },
    )
    val isReordering by remember {
        derivedStateOf { reorderableState.isAnyItemDragging }
    }
    val updatedIsReordering by rememberUpdatedState(isReordering)

    fun remapCommittedKeysForDisplay(newSongs: List<Song>) {
        // Fast path: common queue-skip case where display list is just a suffix of previous display list.
        if (committedDisplaySongIds.isNotEmpty() && newSongs.isNotEmpty()) {
            val firstNewId = newSongs.first().id
            val startIndex = committedDisplaySongIds.indexOf(firstNewId)
            if (startIndex >= 0 && startIndex + newSongs.size <= committedDisplaySongIds.size) {
                var suffixMatches = true
                for (i in newSongs.indices) {
                    if (committedDisplaySongIds[startIndex + i] != newSongs[i].id) {
                        suffixMatches = false
                        break
                    }
                }
                if (suffixMatches) {
                    committedDisplaySongIds = committedDisplaySongIds.subList(startIndex, startIndex + newSongs.size).toList()
                    committedDisplayKeys = committedDisplayKeys.subList(startIndex, startIndex + newSongs.size).toList()
                    return
                }
            }
        }

        val reusableKeysBySongId = mutableMapOf<String, ArrayDeque<Long>>()
        committedDisplaySongIds.forEachIndexed { index, songId ->
            val key = committedDisplayKeys.getOrNull(index) ?: return@forEachIndexed
            reusableKeysBySongId.getOrPut(songId) { ArrayDeque() }.addLast(key)
        }

        var nextKey = nextStableQueueItemKey
        if (committedDisplaySongIds.isEmpty() && committedDisplayKeys.isEmpty()) {
            nextKey = queueIndexOffset.toLong()
        }
        val newKeys = ArrayList<Long>(newSongs.size)
        newSongs.forEach { song ->
            val bucket = reusableKeysBySongId[song.id]
            val reusedKey = if (bucket != null && bucket.isNotEmpty()) bucket.removeFirst() else null
            if (reusedKey != null) {
                newKeys.add(reusedKey)
            } else {
                newKeys.add(nextKey)
                nextKey++
            }
        }

        committedDisplaySongIds = newSongs.map { it.id }
        committedDisplayKeys = newKeys
        nextStableQueueItemKey = nextKey
    }

    // Reset local reorder preview only when the queue truly changes to something new.
    if (reorderPreviewQueueSignature != displaySongsSignature) {
        val expectedIds = pendingReorderExpectedIds
        var isProcessed = false

        if (expectedIds != null) {
            val currentDisplayIds = displaySongs.map { it.id }
            if (currentDisplayIds == expectedIds) {
                reorderPreviewKeys
                    ?.takeIf { it.size == displaySongs.size }
                    ?.let { previewKeys ->
                        committedDisplaySongIds = currentDisplayIds
                        committedDisplayKeys = previewKeys
                    }
                reorderPreviewOrder = null
                reorderPreviewKeys = null
                reorderPreviewBaseQueue = null
                pendingReorderExpectedIds = null
                pendingReorderGraceUpdates = 0
                remapCommittedKeysForDisplay(displaySongs)
                reorderPreviewQueueSignature = displaySongsSignature
                isProcessed = true
            } else if (reorderPreviewOrder != null && pendingReorderGraceUpdates > 0) {
                pendingReorderGraceUpdates -= 1
                reorderPreviewQueueSignature = displaySongsSignature
                isProcessed = true
            } else {
                pendingReorderExpectedIds = null
                pendingReorderGraceUpdates = 0
                reorderPreviewOrder = null
                reorderPreviewKeys = null
                reorderPreviewBaseQueue = null
            }
        }

        if (!isProcessed) {
            if (reorderPreviewQueueSignature != null) {
                // Queue data changed from external source - safe to clear preview
                reorderPreviewOrder = null
                reorderPreviewKeys = null
                reorderPreviewBaseQueue = null
            }
            remapCommittedKeysForDisplay(displaySongs)
            reorderPreviewQueueSignature = displaySongsSignature
        }
    }

    // Only jump to current song when the actual current song changes (e.g. track skip).
    // This prevents annoying jumps when adding/removing other items in the queue.
    var isFirstScrollByCurrentSongId by remember(currentSongId) { mutableStateOf(true) }

    LaunchedEffect(currentSongId) {
        if (!isReordering && !reorderHandleInUse && currentSongDisplayIndex in 0 until displaySongCount) {
            // The playing song has no row: the list opens on the songs after it, the played ones above.
            val target = if (currentSongDisplayIndex > 0) 1 + currentSongDisplayIndex else 0
            val firstVisible = listState.firstVisibleItemIndex
            if (firstVisible != target) {
                if (isFirstScrollByCurrentSongId || abs(target - firstVisible) > 20) {
                    listState.scrollToItem(target)
                } else {
                    listState.animateScrollToItem(target)
                }
            }
            isFirstScrollByCurrentSongId = false
        }
    }

    val canDragSheetFromList by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    val updatedCanDragSheet by rememberUpdatedState(canDragSheetFromList)
    var draggingSheetFromList by remember { mutableStateOf(false) }
    var listDragAccumulated by remember { mutableStateOf(0f) }
    val view = LocalView.current
    val appHapticsConfig = LocalAppHapticsConfig.current

    val updatedOnQueueDragStart by rememberUpdatedState(onQueueDragStart)
    val updatedOnQueueDrag by rememberUpdatedState(onQueueDrag)
    val updatedOnQueueRelease by rememberUpdatedState(onQueueRelease)

    val isAnyItemDragging = reorderableState.isAnyItemDragging
    var wasDragging by remember { mutableStateOf(false) }

    if (wasDragging && !isAnyItemDragging) {
        wasDragging = false
        val fromIndex = lastMovedFrom
        val toIndex = lastMovedTo

        lastMovedFrom = null
        lastMovedTo = null

        if (fromIndex != null && toIndex != null) {
            // Convert display indices to queue indices by adding the offset
            val fromQueueIndex = fromIndex + queueIndexOffset
            val toQueueIndex = toIndex + queueIndexOffset

            val fromWithinQueue = fromQueueIndex in queue.indices
            val toWithinQueue = toQueueIndex in queue.indices

            if (fromWithinQueue && toWithinQueue && fromQueueIndex != toQueueIndex) {
                val previewBase = reorderPreviewBaseQueue ?: queue
                val expectedIds = reorderPreviewOrder
                    ?.mapNotNull { previewBase.getOrNull(it)?.id }
                    ?.takeIf { it.size == displaySongCount }
                pendingReorderExpectedIds = expectedIds
                pendingReorderGraceUpdates = if (expectedIds != null) 6 else 0
                // Keep reorderPreviewOrder alive so items don't snap back
                // while we wait for the new queue data to propagate.
                onReorder(fromQueueIndex, toQueueIndex)
            } else {
                reorderPreviewOrder = null
                reorderPreviewKeys = null
                reorderPreviewBaseQueue = null
                pendingReorderExpectedIds = null
                pendingReorderGraceUpdates = 0
            }
        } else {
            reorderPreviewOrder = null
            reorderPreviewKeys = null
            reorderPreviewBaseQueue = null
            pendingReorderExpectedIds = null
            pendingReorderGraceUpdates = 0
        }
    } else if (isAnyItemDragging) {
        wasDragging = true
    }

    val activeKeys = reorderPreviewKeys
        ?: committedDisplayKeys.takeIf { it.size == displaySongCount }
    val activeSongSource = reorderPreviewBaseQueue ?: queue
    fun activeQueueIndexAt(index: Int): Int =
        reorderPreviewOrder?.getOrNull(index) ?: (queueIndexOffset + index)

    fun activeKeyAt(index: Int): Long =
        activeKeys?.getOrNull(index) ?: (queueIndexOffset + index).toLong()

    // The list's entries in order: a song by its place in displaySongs, or a heading by its key.
    // The playing song has no row: the header above the list shows it. Google's and Neo-Brutalism's
    // lists have it too, in its place.
    val autoplayOn = settingsState.autoplaySimilarSongs
    val queuedHeadingAt = if (currentSongDisplayIndex >= 0 && queuedCountNow > 0) currentSongDisplayIndex + 1 else -1
    val autoplayHeadingAt = when {
        autoplayStart < displayEnd -> autoplayStart - queueIndexOffset
        // Autoplay is on and its songs are on their way: the heading waits at the foot of the list.
        // Neo-Brutalism's heading has autoplay's switch, so it stands there while autoplay is off too.
        (autoplayOn || brutal) && displayEnd >= queue.size && currentSongIndex >= 0 -> displaySongCount
        else -> -1
    }
    // Neo-Brutalism names where the album or playlist goes on after the songs added by hand.
    val contextHeadingAt = if (brutal && queuedCountNow > 0 && contextStart < autoplayStart && currentQueueSourceName.isNotBlank()) contextStart - queueIndexOffset else -1
    val queueEntries = remember(displaySongCount, currentSongDisplayIndex, queuedHeadingAt, autoplayHeadingAt, google, brutal, contextHeadingAt) {
        buildList<Any> {
            for (i in 0 until displaySongCount) {
                if (i == contextHeadingAt) add(QUEUE_KEY_CONTEXT_HEADING)
                if (i == queuedHeadingAt) add(QUEUE_KEY_QUEUED_HEADING)
                if (i == autoplayHeadingAt) add(QUEUE_KEY_AUTOPLAY_HEADING)
                if (google || brutal || i != currentSongDisplayIndex) add(i)
            }
            if (autoplayHeadingAt == displaySongCount) add(QUEUE_KEY_AUTOPLAY_HEADING)
        }
    }
    // Google draws the runs between headings as groups of rows. The album or playlist starts one of its
    // own after the songs added by hand.
    val contextRow = contextStart - queueIndexOffset
    val rowPlaces = remember(queueEntries, contextRow, queuedCountNow) {
        `in`.melo.presentation.material.googleRowPlaces(
            count = queueEntries.size,
            isRow = { queueEntries[it] is Int },
            startsGroup = { queuedCountNow > 0 && queueEntries[it] == contextRow },
        )
    }
    // The list opens where the songs to come begin, with what has played above it.
    val playedShown = currentSongDisplayIndex.coerceAtLeast(0)
    val upNextLazyIndex = if (playedShown > 0) 1 + playedShown else 0

    val useLightweightQueueListShape by remember {
        derivedStateOf {
            listState.isScrollInProgress ||
                draggingSheetFromList ||
                isReordering ||
                reorderHandleInUse
        }
    }
    val queueListShape = remember(useLightweightQueueListShape, `in`.melo.ui.theme.MeloDesign.active) {
        if (`in`.melo.ui.theme.MeloDesign.material || `in`.melo.ui.theme.MeloDesign.brutal) {
            // The panel around the list has the corners, or nothing has.
            androidx.compose.ui.graphics.RectangleShape
        } else if (useLightweightQueueListShape) {
            RoundedCornerShape(topStart = `in`.melo.ui.theme.meloCorner(26.dp), topEnd = `in`.melo.ui.theme.meloCorner(26.dp))
        } else {
            (`in`.melo.ui.theme.meloSquircle(
                cornerRadiusTR = 26.dp,
                smoothnessAsPercentTR = 60,
                cornerRadiusTL = 26.dp,
                smoothnessAsPercentTL = 60,
                cornerRadiusBR = 0.dp,
                smoothnessAsPercentBR = 60,
                cornerRadiusBL = 0.dp,
                smoothnessAsPercentBL = 60
            ))
        }
    }

    fun finalizeListDrag(velocity: Float = 0f) {
        if (draggingSheetFromList) {
            updatedOnQueueRelease(listDragAccumulated, velocity)
            draggingSheetFromList = false
            listDragAccumulated = 0f
        }
    }

    val listDragConnection = remember(updatedCanDragSheet) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (updatedIsReordering || updatedReorderHandleInUse) return Offset.Zero

                if (draggingSheetFromList) {
                    // While dragging the sheet from the list, keep consuming vertical
                    // movement in BOTH directions so an upward drag can pull the sheet
                    // back up and cancel the gesture (like a normal bottom sheet).
                    // Only once the sheet is fully expanded again do we release control
                    // back to the list so it can scroll its contents.
                    if (available.y < 0f && queueSheetOffset.value <= 0.5f) {
                        finalizeListDrag()
                        return Offset.Zero
                    }
                    listDragAccumulated += available.y
                    updatedOnQueueDrag(available.y)
                    return available
                }

                if (available.y > 0 && updatedCanDragSheet) {
                    if (!draggingSheetFromList) {
                        draggingSheetFromList = true
                        listDragAccumulated = 0f
                        updatedOnQueueDragStart()
                    }
                    listDragAccumulated += available.y
                    updatedOnQueueDrag(available.y)
                    return Offset(0f, available.y)
                }

                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (updatedIsReordering || updatedReorderHandleInUse) return Velocity.Zero

                if (draggingSheetFromList && available.y < 0f) {
                    finalizeListDrag(available.y)
                    return Velocity.Zero
                }

                if (available.y > 0 && updatedCanDragSheet) {
                    if (!draggingSheetFromList) {
                        draggingSheetFromList = true
                        listDragAccumulated = 0f
                        updatedOnQueueDragStart()
                    }
                    updatedOnQueueRelease(listDragAccumulated, available.y)
                    draggingSheetFromList = false
                    listDragAccumulated = 0f
                    return available
                }
                return Velocity.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (updatedIsReordering || updatedReorderHandleInUse) return Offset.Zero

                if (draggingSheetFromList && source == NestedScrollSource.UserInput && available.y != 0f) {
                    listDragAccumulated += available.y
                    updatedOnQueueDrag(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (updatedIsReordering || updatedReorderHandleInUse) return Velocity.Zero

                if (draggingSheetFromList) return available.also { finalizeListDrag(available.y) }
                return Velocity.Zero
            }
        }
    }

    val directSheetDragModifier =
        if (updatedIsReordering || updatedReorderHandleInUse) {
            Modifier
        } else {
            Modifier.pointerInput(updatedOnQueueDragStart, updatedOnQueueDrag, updatedOnQueueRelease) {
                var dragTotal = 0f
                val dragVelocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        dragTotal = 0f
                        dragVelocityTracker.resetTracking()
                        updatedOnQueueDragStart()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragTotal += dragAmount
                        dragVelocityTracker.addPosition(change.uptimeMillis, change.position)
                        updatedOnQueueDrag(dragAmount)
                    },
                    onDragEnd = {
                        val velocity = dragVelocityTracker.calculateVelocity().y
                        updatedOnQueueRelease(dragTotal, velocity)
                    },
                    onDragCancel = {
                        val velocity = dragVelocityTracker.calculateVelocity().y
                        updatedOnQueueRelease(dragTotal, velocity)
                    }
                )
            }
        }

    // The queue's own rows, recorded for the glass controls floating over them.
    val queueBackdrop = rememberLayerBackdrop()
    Surface(
        modifier = modifier
            .graphicsLayer {
                val p = predictiveBackProgress.value
                val offsetVal = queueSheetOffset.value
                val y = offsetVal.roundToInt()
                
                if (p > 0f) {
                    val scale = 1f - (p * 0.1f)
                    scaleX = scale
                    scaleY = scale
                    translationY = p * 80.dp.toPx()
                    
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                        pivotFractionX = 0.5f,
                        pivotFractionY = 1.0f
                    )
                    
                    val cornerRadius = androidx.compose.ui.unit.lerp(28.dp, 48.dp, p)
                    clip = true
                    this.shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
                } else if (y < 0) {
                    val h = size.height
                    if (h > 0f) {
                        scaleY = (h - y) / h
                        scaleX = 1f
                        translationY = 0f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                            pivotFractionX = 0.5f,
                            pivotFractionY = 1.0f
                        )
                    }
                } else {
                    scaleX = 1f
                    scaleY = 1f
                    translationY = 0f
                }
            },
        shape = shape,
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(Modifier.layerBackdrop(queueBackdrop)) {
                val headerTopPadding = WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding() + 10.dp
                val nowPlaying = queue.getOrNull(currentSongIndex)
                val nowPlayingFavorite by viewModel.isCurrentSongFavorite.collectAsStateWithLifecycle()

                val locate: () -> Unit = {
                        if (currentSongDisplayIndex in 0..<displaySongCount) {
                            queueCoroutineScope.launch {
                                val firstVisible = listState.firstVisibleItemIndex
                                if (abs(upNextLazyIndex - firstVisible) > 20) {
                                    listState.scrollToItem(upNextLazyIndex)
                                } else {
                                    listState.animateScrollToItem(upNextLazyIndex)
                                }
                            }
                        }
                    }
                val songList: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
                if (displaySongCount == 0) {
                    Box(
                        modifier         = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // The queue sits on the darkened cover, so its text is white, as in the rows (ink on
                        // Neo-Brutalism's paper; see queueInk).
                        Text(
                            stringResource(R.string.queue_empty_label),
                            color = queueInk(0.75f)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(shape = queueListShape)
                                    .then(
                                        if (isReordering || reorderHandleInUse) {
                                            Modifier
                                        } else {
                                            Modifier.nestedScroll(listDragConnection)
                                        }
                                    ),
                                userScrollEnabled = !(isReordering || reorderHandleInUse),
                                verticalArrangement = Arrangement.spacedBy(if (google || brutal) 0.dp else 2.dp),
                                contentPadding = PaddingValues(
                                    start = 0.dp,
                                    end = 0.dp,
                                    bottom = 16.dp
                                )
                            ) {
                                item("queue_top_spacer") {
                                    Spacer(modifier = Modifier.height(if (brutal) 0.dp else MeloLayout.Space2))
                                }

                                items(
                                    count = queueEntries.size,
                                    key = { at -> queueEntries[at].let { entry -> if (entry is Int) activeKeyAt(entry) else entry } },
                                    contentType = { at -> queueEntries[at].let { entry -> if (entry is Int) "queue_song" else entry } }
                                ) { at ->
                                    val entry = queueEntries[at]
                                    // The headings are rows of their own, so a song picked up carries none with it.
                                    if (entry == QUEUE_KEY_QUEUED_HEADING) {
                                        QueueSectionHeading(
                                            stringResource(R.string.queue_section_queued),
                                            modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                                        ) {
                                            QueueSectionClear(onClick = {
                                                // Only this section: the songs added to the queue by hand.
                                                val from = (currentSongIndex + 1).coerceIn(0, queue.size)
                                                val to = (from + queuedCountNow).coerceAtMost(queue.size)
                                                // From the bottom up, so each row's place still holds as the rows go.
                                                for (row in (to - 1) downTo from) onRemoveSong(queue[row].id, row)
                                            })
                                        }
                                        return@items
                                    }
                                    if (entry == QUEUE_KEY_CONTEXT_HEADING) {
                                        QueueSectionHeading(
                                            stringResource(R.string.queue_section_next_from, currentQueueSourceName),
                                            modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                                        )
                                        return@items
                                    }
                                    if (entry == QUEUE_KEY_AUTOPLAY_HEADING) {
                                        autoplayHeading(if (reducedMotion) Modifier else Modifier.animateItem())
                                        return@items
                                    }
                                    val index = entry as Int
                                    val queueIndex = activeQueueIndexAt(index)
                                    if (queueIndex !in activeSongSource.indices) return@items
                                    val itemStableKey = activeKeyAt(index)
                                    val song = activeSongSource[queueIndex]
                                    val canReorder = index > currentSongDisplayIndex
                                    ReorderableItem(
                                        state = reorderableState,
                                        key = itemStableKey,
                                        enabled = canReorder,
                                        animateItemModifier = when {
                                            reducedMotion -> Modifier
                                            isReordering || reorderHandleInUse || reorderPreviewOrder != null -> Modifier.animateItem(
                                                placementSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                            else -> Modifier.animateItem(
                                                fadeInSpec = tween(durationMillis = MeloMotion.Fast),
                                                fadeOutSpec = tween(durationMillis = MeloMotion.Fast),
                                                placementSpec = tween(durationMillis = MeloMotion.Fast)
                                            )
                                        }
                                    ) { isDragging ->
                                        val scale by animateFloatAsState(
                                            targetValue = if (isDragging && !reducedMotion && !brutal) 1.01f else 1f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            label = "scaleAnimation"
                                        )

                                        // For screen readers, which cannot drag or swipe.
                                        val moves = if ((google || brutal) && canReorder) Modifier.queueRowActions(
                                            onMoveUp = if (index - 1 > currentSongDisplayIndex) ({ onReorder(queueIndex, queueIndex - 1) }) else null,
                                            onMoveDown = if (index + 1 < displaySongCount) ({ onReorder(queueIndex, queueIndex + 1) }) else null,
                                            onRemove = { onRemoveSong(song.id, queueIndex) },
                                        ) else Modifier
                                        val newGroup = google && at > 0 && queuedCountNow > 0 && index == contextRow
                                        `in`.melo.presentation.material.GoogleQueueSlot(rowPlaces[at], if (newGroup) 12.dp else 0.dp) {
                                        Column(Modifier.fillMaxWidth()) {
                                        QueuePlaylistSongItem(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 0.dp)
                                                .then(moves)
                                                .graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                    // What has played steps back.
                                                    if (google && index < currentSongDisplayIndex) alpha = 0.6f
                                                },
                                            onClick = { onPlaySong(song, queueIndex) },
                                            song = song,
                                            number = queueIndex + 1,
                                            played = index < currentSongDisplayIndex,
                                            isCurrentSong = index == currentSongDisplayIndex,
                                            isPlaying = isPlaying && isVisible,
                                            isDragging = isDragging,
                                            onRemoveClick = { onRemoveSong(song.id, queueIndex) },
                                            isReorderModeEnabled = false,
                                            isDragHandleVisible = canReorder,
                                            isRemoveButtonVisible = false,
                                            enableSwipeToDismiss = canReorder,
                                            swipeStateIdentity = itemStableKey,
                                            onDismissSong = { onRemoveSong(song.id, queueIndex) },
                                            isFromPlaylist = true,
                                            onMoreOptionsClick = { onSongInfoClick(song) },
                                            dragHandle = {
                                                `in`.melo.presentation.components.MeloRowIconButton(
                                                    onClick = {},
                                                    modifier = Modifier
                                                        .draggableHandle(
                                                            onDragStarted = {
                                                                draggingSheetFromList = false
                                                                reorderHandleInUse = true
                                                                performAppCompatHapticFeedback(
                                                                    view,
                                                                    appHapticsConfig,
                                                                    HapticFeedbackConstantsCompat.GESTURE_START
                                                                )
                                                            },
                                                            onDragStopped = {
                                                                reorderHandleInUse = false
                                                                performAppCompatHapticFeedback(
                                                                    view,
                                                                    appHapticsConfig,
                                                                    HapticFeedbackConstantsCompat.GESTURE_END
                                                                )
                                                            }
                                                        )
                                                        .size(if (google || brutal) 48.dp else 40.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (google || brutal) MeloIcons.DragHandle else MeloIcons.DragIndicator,
                                                        contentDescription = stringResource(R.string.queue_cd_reorder_song),
                                                        tint = if (brutal) colors.outline else queueInk(0.4f),
                                                        modifier = Modifier.size(if (google || brutal) 24.dp else 20.dp)
                                                    )
                                                }
                                            }
                                        )
                                        }
                                        }
                                    }
                                }
                                item("queue_more") {
                                    // The foot of the list: reached, it lets the next songs of the queue in,
                                    // then asks autoplay for more once every song in the queue is shown.
                                    LaunchedEffect(displayEnd, queue.size, autoplayStart, isReordering, reorderPreviewOrder == null) {
                                        if (isReordering || reorderPreviewOrder != null) return@LaunchedEffect
                                        when {
                                            displayEnd >= queue.size -> viewModel.loadMoreAutoplay()
                                            contextStart + contextShown < autoplayStart -> contextShown += QUEUE_CONTEXT_SHOWN
                                            else -> autoplayShown += QUEUE_AUTOPLAY_SHOWN
                                        }
                                    }
                                    Spacer(Modifier.height(1.dp))
                                }
                            }
                            ListScrollBar(listState, remember(displaySongCount) { ScrollLabels(displaySongCount) }, tint = if (google || brutal) Color.Unspecified else queueInk(0.6f))
                        }
                    }
                }
                }
                if (google) {
                    val nowPlayingRow: @Composable () -> Unit = {
                        if (nowPlaying != null) `in`.melo.presentation.material.GoogleQueueNowPlaying(
                            song = nowPlaying,
                            liked = nowPlayingFavorite,
                            onBackToPlayer = onDismiss,
                            onLike = { viewModel.toggleFavoriteSpecificSong(nowPlaying) },
                            onOptions = { onSongInfoClick(nowPlaying) },
                            modifier = directSheetDragModifier,
                        )
                    }
                    val tools: @Composable () -> Unit = {
                        `in`.melo.presentation.material.GoogleQueueBar(
                            canRefresh = canRefreshRecommendations,
                            refreshing = isRefreshingRecommendations,
                            timerOn = activeTimerValueDisplay.value != null,
                            onLocate = locate,
                            onRefresh = { viewModel.refreshRecommendations() },
                            onTimer = { showTimerOptions = true },
                            speed = speed,
                            onSpeed = { showSpeed = true },
                            onClear = { showClearQueueDialog = true },
                            modifier = directSheetDragModifier,
                        )
                    }
                    // On its side the phone has no height to spare: the song and tools stand beside the list.
                    if (isLandscapeQueue()) Row(
                        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(vertical = 8.dp),
                    ) {
                        Column(Modifier.width(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            nowPlayingRow()
                            CompositionLocalProvider(LocalContentColor provides colors.onPrimaryContainer) { tools() }
                        }
                        Surface(Modifier.weight(1f).fillMaxHeight().padding(end = 8.dp), `in`.melo.presentation.material.GoogleTokens.Large, colors.surfaceContainerLow) {
                            Column { songList() }
                        }
                    } else {
                        Box(Modifier.padding(top = headerTopPadding, bottom = 12.dp)) { nowPlayingRow() }
                        Surface(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp), `in`.melo.presentation.material.GoogleTokens.Large, colors.surfaceContainerLow) {
                            Column {
                                Box(Modifier.fillMaxWidth().then(directSheetDragModifier), contentAlignment = Alignment.Center) {
                                    Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(width = 32.dp, height = 4.dp).background(colors.onSurfaceVariant, CircleShape))
                                }
                                tools()
                                songList()
                            }
                        }
                    }
                } else if (brutal) {
                    val page = Modifier.background(colors.background)
                    val tools: @Composable () -> Unit = {
                        `in`.melo.presentation.brutal.BrutalQueueTools(
                            canRefresh = canRefreshRecommendations,
                            refreshing = isRefreshingRecommendations,
                            timerOn = activeTimerValueDisplay.value != null,
                            onRefresh = { viewModel.refreshRecommendations() },
                            onTimer = { showTimerOptions = true },
                            speed = speed,
                            onSpeed = { showSpeed = true },
                            onClear = { showClearQueueDialog = true },
                        )
                    }
                    val like = { nowPlaying?.let(viewModel::toggleFavoriteSpecificSong); Unit }
                    val options = { nowPlaying?.let(onSongInfoClick); Unit }
                    if (isLandscapeQueue()) Row(Modifier.fillMaxSize().then(page).windowInsetsPadding(WindowInsets.safeDrawing)) {
                        `in`.melo.presentation.brutal.BrutalQueueSide(
                            nowPlaying, nowPlayingFavorite, onDismiss, like, options,
                            Modifier.width(296.dp).then(directSheetDragModifier), tools,
                        )
                        Column(Modifier.weight(1f).fillMaxHeight().ruleBefore(colors.outline, `in`.melo.ui.theme.BrutalTokens.Heavy).padding(start = `in`.melo.ui.theme.BrutalTokens.Heavy).background(colors.surfaceContainer)) {
                            `in`.melo.presentation.brutal.BrutalQueueBar(locate, directSheetDragModifier)
                            songList()
                        }
                    } else Column(Modifier.fillMaxSize().then(page).statusBarsPadding()) {
                        if (nowPlaying != null) `in`.melo.presentation.brutal.BrutalQueueNowPlaying(
                            nowPlaying, nowPlayingFavorite, onDismiss, like, options, directSheetDragModifier,
                        )
                        Column(Modifier.weight(1f).fillMaxWidth().background(colors.surfaceContainer).ruleBelow(`in`.melo.ui.theme.BrutalTokens.Heavy)) {
                            `in`.melo.presentation.brutal.BrutalQueueBar(locate, directSheetDragModifier, tools)
                            songList()
                        }
                    }
                } else {
                QueueHeaderSection(
                    currentSong = nowPlaying,
                    isFavorite = nowPlayingFavorite,
                    queueSourceName = currentQueueSourceName,
                    queueCount = displaySongCount,
                    canRefreshRecommendations = canRefreshRecommendations,
                    isRefreshingRecommendations = isRefreshingRecommendations,
                    isTimerActive = activeTimerValueDisplay.value != null,
                    topPadding = headerTopPadding,
                    onToggleFavorite = { nowPlaying?.let(viewModel::toggleFavoriteSpecificSong) },
                    onSongOptions = { nowPlaying?.let(onSongInfoClick) },
                    onRefreshRecommendations = { viewModel.refreshRecommendations() },
                    onTimerClick = { showTimerOptions = true },
                    speed = speed,
                    onSpeedClick = { showSpeed = true },
                    onClear = { showClearQueueDialog = true },
                    onBackToPlayer = onDismiss,
                    onLocateCurrentSong = locate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(directSheetDragModifier)
                )

                songList()
                }
            }

            val queueUndoBarState by remember(viewModel) {
                viewModel.playerUiState
                    .map { it.toQueueUndoBarProjection() }
                    .distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = QueueUndoBarProjection())
            AnimatedVisibility(
                visible = queueUndoBarState.isVisible,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = 16.dp
                    )
                    .zIndex(50f),
                enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it })
            ) {
                // The same notice as every other passing message in the app.
                Box(Modifier.meloNoticeSurface(MeloLayout.PanelShape)) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = queueUndoBarState.removedSongTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = meloNoticeInk(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.queue_song_removed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = meloNoticeInk().copy(alpha = MeloAlpha.Secondary),
                        )
                        MeloButton(
                            text = stringResource(R.string.common_undo),
                            onClick = { viewModel.undoRemoveSongFromQueue() },
                            size = MeloButtonSize.Medium,
                            style = MeloButtonStyle.Text,
                            contentColor = meloNoticeAccent(),
                        )
                    }
                }
            }
        }

        if (showSpeed) queue.getOrNull(currentSongIndex)?.let { SpeedSheet(it) { showSpeed = false } }

        if (showTimerOptions) {
            val playCountValue by viewModel.playCount.collectAsStateWithLifecycle()
            TimerOptionsBottomSheet(
                onPlayCounter = viewModel::playCounted,
                activeTimerValueDisplay = activeTimerValueDisplay.value,
                activeTimerDurationMinutes = activeTimerDurationMinutes.value,
                playCount = playCountValue,
                isEndOfTrackTimerActive = isEndOfTrackTimerActive.value,
                onDismiss = { showTimerOptions = false },
                onSetPredefinedTimer = onSetPredefinedTimer,
                onSetEndOfTrackTimer = onSetEndOfTrackTimer,
                onOpenCustomTimePicker = onOpenCustomTimePicker,
                onCancelCountedPlay = viewModel::cancelCountedPlay,
                onCancelTimer = onCancelTimer
            )
        }

        if (showClearQueueDialog) {
            MeloAlertDialog(
                onDismissRequest = { showClearQueueDialog = false },
                title = { Text(stringResource(R.string.queue_dialog_clear_queue_title)) },
                text = { Text(stringResource(R.string.queue_dialog_clear_queue_message)) },
                confirmButton = {
                    MeloButton(
                        text = stringResource(R.string.common_clear),
                        onClick = {
                            onClearQueue()
                            showClearQueueDialog = false
                        },
                        size = MeloButtonSize.Medium,
                    )
                },
                dismissButton = {
                    MeloButton(
                        text = stringResource(R.string.common_cancel),
                        onClick = { showClearQueueDialog = false },
                        size = MeloButtonSize.Medium,
                        style = MeloButtonStyle.Text,
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueToolbarMenuButton(
    text: String,
    icon: ImageVector,
    contentColor: Color,
    backdrop: LayerBackdrop?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .widthIn(min = 184.dp, max = 260.dp)
            .heightIn(min = 48.dp)
            .wrapContentWidth()
            .clip(MeloLayout.PanelShape)
            .meloGlass(MeloLayout.PanelShape, carriesText = true, backdrop = backdrop, underlay = menuScrimColor())
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = MeloLayout.PanelShape,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space4)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = contentColor
            )
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor
            )
        }
    }
}

/**
 * The colour the queue writes in at [alpha]: white on the darkened cover it sits on, or under
 * Google and Neo-Brutalism, whose queues lie on a plain surface, the theme's ink.
 */
@Composable
internal fun queueInk(alpha: Float = 1f): Color {
    val google = `in`.melo.ui.theme.isMaterialDesign()
    if (!google && !`in`.melo.ui.theme.isBrutalDesign()) return Color.White.copy(alpha = alpha)
    // On paper a faded ink reads too faint, so the quieter text takes the theme's secondary ink.
    val scheme = MaterialTheme.colorScheme
    return when {
        alpha >= 0.9f -> scheme.onSurface
        google || alpha >= 0.4f -> scheme.onSurfaceVariant
        else -> scheme.onSurface.copy(alpha = alpha)
    }
}

/** A section title in the list, white on the player's backdrop, with an optional action at the end. */
@Composable
private fun QueueSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalGroupStrip(title, modifier, trailing?.let { end -> { end() } })
        return
    }
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleGroupLabel(title, modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp)) { trailing?.invoke() }
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = queueInk(0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
private fun QueueSectionClear(onClick: () -> Unit) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        androidx.compose.material3.TextButton(onClick) { Text(stringResource(R.string.common_clear)) }
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalTextKey(stringResource(R.string.common_clear), onClick)
        return
    }
    Text(
        text = stringResource(R.string.common_clear),
        style = MaterialTheme.typography.labelLarge,
        color = queueInk(0.75f),
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun QueueHeaderSection(
    currentSong: Song?,
    isFavorite: Boolean,
    queueSourceName: String,
    queueCount: Int,
    canRefreshRecommendations: Boolean,
    isRefreshingRecommendations: Boolean,
    isTimerActive: Boolean,
    topPadding: Dp,
    onToggleFavorite: () -> Unit,
    onSongOptions: () -> Unit,
    onRefreshRecommendations: () -> Unit,
    onTimerClick: () -> Unit,
    speed: Int,
    onSpeedClick: () -> Unit,
    onClear: () -> Unit,
    onLocateCurrentSong: () -> Unit = {},
    onBackToPlayer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val appHapticsConfig = LocalAppHapticsConfig.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topPadding, bottom = 4.dp)
    ) {
        if (currentSong != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onBackToPlayer,
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartImage(
                    model = currentSong.albumArtUriString,
                    contentDescription = currentSong.title,
                    shape = `in`.melo.ui.theme.meloRounded(6.dp),
                    targetSize = Size(168, 168),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        currentSong.title,
                        style = MaterialTheme.typography.titleMedium,
                        // White like the artist under it: the header is on the darkened cover in light mode too.
                        color = queueInk(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        currentSong.displayArtist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = queueInk(0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                `in`.melo.presentation.components.MeloRowIconButton(onClick = onToggleFavorite) {
                    Icon(
                        // The same heart as the player's own button under Google.
                        imageVector = if (`in`.melo.ui.theme.isMaterialDesign()) {
                            if (isFavorite) MeloIcons.Favorite else MeloIcons.FavoriteBorder
                        } else if (isFavorite) MeloIcons.Star else MeloIcons.StarBorder,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites
                        ),
                        tint = if (isFavorite) colors.primary else queueInk(0.75f)
                    )
                }
                `in`.melo.presentation.components.MeloRowIconButton(onClick = onSongOptions) {
                    Icon(
                        imageVector = MeloIcons.MoreVert,
                        contentDescription = stringResource(R.string.player_cd_more_options),
                        tint = queueInk(0.75f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    modifier = Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        performAppCompatHapticFeedback(
                            view,
                            appHapticsConfig,
                            HapticFeedbackConstantsCompat.GESTURE_START
                        )
                        onLocateCurrentSong()
                    },
                    text = stringResource(R.string.queue_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = queueInk()
                )
                // Just "Queue": the list itself shows what is lined up.
            }
            if (canRefreshRecommendations) {
                val refreshLabel = stringResource(R.string.queue_cd_refresh_recommendations)
                `in`.melo.presentation.components.MeloRowIconButton(
                    onClick = onRefreshRecommendations,
                    enabled = !isRefreshingRecommendations,
                    modifier = Modifier.semantics { contentDescription = refreshLabel }
                ) {
                    if (isRefreshingRecommendations) {
                        MeloSpinner(modifier = Modifier.size(20.dp))
                    } else {
                        Icon(MeloIcons.Refresh, contentDescription = null, tint = queueInk(0.75f))
                    }
                }
            }
            if (speed != `in`.melo.data.preferences.SPEED_NORMAL) SpeedPill(speed, onSpeedClick)
            `in`.melo.presentation.components.MeloRowIconButton(onClick = onTimerClick) {
                Icon(
                    MeloIcons.Timer,
                    contentDescription = stringResource(R.string.queue_cd_sleep_timer_action),
                    tint = if (isTimerActive) colors.primary else queueInk(0.75f)
                )
            }
            val clearLabel = stringResource(R.string.queue_action_clear_queue)
            `in`.melo.presentation.components.MeloRowIconButton(
                onClick = onClear,
                modifier = Modifier.semantics { contentDescription = clearLabel }
            ) {
                Icon(MeloIcons.ClearAll, contentDescription = null, tint = queueInk(0.75f))
            }
        }
    }
}

/** What a drag or a swipe does to a row, by name for a screen reader. */
@Composable
private fun Modifier.queueRowActions(onMoveUp: (() -> Unit)?, onMoveDown: (() -> Unit)?, onRemove: () -> Unit): Modifier {
    val up = stringResource(R.string.shelf_move_up)
    val down = stringResource(R.string.shelf_move_down)
    val remove = stringResource(R.string.remove_from_queue)
    return semantics {
        customActions = listOfNotNull(
            onMoveUp?.let { androidx.compose.ui.semantics.CustomAccessibilityAction(up) { it(); true } },
            onMoveDown?.let { androidx.compose.ui.semantics.CustomAccessibilityAction(down) { it(); true } },
            androidx.compose.ui.semantics.CustomAccessibilityAction(remove) { onRemove(); true },
        )
    }
}

/** A window wider than tall, where the queue's header and toolbar draw smaller to leave the rows room. */
@Composable
private fun isLandscapeQueue(): Boolean = `in`.melo.sharedui.adaptive.currentWindowLayout.isWide

@Composable
private fun QueueSourceBadge(
    queueSourceName: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.widthIn(max = 190.dp),
        shape = CircleShape,
        color = colors.controlFill,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = MeloIcons.QueueMusic,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colors.onSurfaceVariant
            )
            Text(
                text = queueSourceName.ifBlank { stringResource(R.string.queue_source_fallback_label) },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.onSurfaceVariant,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QueueControlsToolbar(
    isShuffleOn: Boolean,
    repeatMode: Int,
    isTimerActive: androidx.compose.runtime.State<Boolean>,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onTimerClick: () -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier
) {
    val activeColors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    )
    val inactiveColors = meloTonalIconColors()

    Surface(
        modifier = modifier.fillMaxHeight().clip(MeloLayout.PillShape)
            .meloGlass(MeloLayout.PillShape, backdrop = backdrop),
        shape = MeloLayout.PillShape,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            MeloTonalIconButton(
                onClick = onToggleShuffle,
                colors = if (isShuffleOn) activeColors else inactiveColors,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = MeloIcons.Shuffle,
                    contentDescription = stringResource(R.string.queue_cd_toggle_shuffle_action),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            MeloTonalIconButton(
                onClick = onToggleRepeat,
                colors = if (repeatMode != Player.REPEAT_MODE_OFF) activeColors else inactiveColors,
                modifier = Modifier.size(48.dp)
            ) {
                val repeatIcon = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> MeloIcons.RepeatOne
                    else -> MeloIcons.Repeat
                }
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = stringResource(R.string.queue_cd_toggle_repeat_action),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            MeloTonalIconButton(
                onClick = onTimerClick,
                colors = if (isTimerActive.value) activeColors else inactiveColors,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = MeloIcons.Timer,
                    contentDescription = stringResource(R.string.queue_cd_sleep_timer_action),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveQueueAsPlaylistSheet(
    songs: List<Song>,
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Set<String>) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val animatedAlbumCornerRadius = 60.dp
    val albumShape = remember(animatedAlbumCornerRadius, `in`.melo.ui.theme.MeloDesign.active) {
        (if (`in`.melo.ui.theme.MeloDesign.material) `in`.melo.ui.theme.materialCornerShape(animatedAlbumCornerRadius) else `in`.melo.ui.theme.meloSquircle(
            cornerRadiusTL = animatedAlbumCornerRadius,
            smoothnessAsPercentTR = 60,
            cornerRadiusTR = animatedAlbumCornerRadius,
            smoothnessAsPercentBR = 60,
            cornerRadiusBL = animatedAlbumCornerRadius,
            smoothnessAsPercentBL = 60,
            cornerRadiusBR = animatedAlbumCornerRadius,
            smoothnessAsPercentTL = 60
        ))
    }

    var playlistName by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(defaultName, selection = TextRange(defaultName.length)))
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val selectedSongIds = remember(songs) {
        mutableStateMapOf<String, Boolean>().apply {
            songs.forEach { put(it.id, true) }
        }
    }

    val filteredSongs = remember(searchQuery, songs) {
        if (searchQuery.isBlank()) songs
        else songs.filter {
            it.title.contains(searchQuery, true) || it.artist.contains(searchQuery, true)
        }
    }

    val hasSelection by remember {
        derivedStateOf { selectedSongIds.any { it.value } }
    }
    val allSelected by remember {
        derivedStateOf { selectedSongIds.isNotEmpty() && selectedSongIds.all { it.value } }
    }

    LaunchedEffect(Unit) {
        delay(250)
        focusRequester.requestFocus()
    }

    BackHandler(onBack = { onDismiss() })

    Dialog(
        onDismissRequest = { onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = sheetColor(),
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column {
                        MeloTopBar(
                            title = {
                                if (`in`.melo.ui.theme.isMaterialDesign()) Text(stringResource(R.string.queue_save_as_playlist_sheet_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                else Text(
                                    modifier = Modifier.padding(start = 4.dp),
                                    text = stringResource(R.string.queue_save_as_playlist_sheet_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                MeloTonalIconButton(
                                    modifier = Modifier.padding(start = 8.dp),
                                    onClick = { onDismiss() },
                                    colors = meloTonalIconColors()
                                ) {
                                    Icon(MeloIcons.Close, contentDescription = stringResource(R.string.common_close))
                                }
                            },
                            actions = {
                                val animatedContainerColor by animateColorAsState(
                                    targetValue = if (allSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    label = "selectBtnContainer"
                                )
                                val animatedContentColor by animateColorAsState(
                                    targetValue = if (allSelected) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface,
                                    label = "selectBtnContent"
                                )
                                val animatedCornerPercent by animateIntAsState(
                                    targetValue = if (allSelected) 50 else 15,
                                    label = "selectBtnShape"
                                )

                                Surface(
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .height(40.dp)
                                        .clickable {
                                            if (allSelected) {
                                                selectedSongIds.keys.forEach {
                                                    selectedSongIds[it] = false
                                                }
                                            } else {
                                                selectedSongIds.keys.forEach {
                                                    selectedSongIds[it] = true
                                                }
                                            }
                                        },
                                    shape = RoundedCornerShape(animatedCornerPercent),
                                    color = animatedContainerColor,
                                    contentColor = animatedContentColor
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (allSelected) MeloIcons.RemoveDone else MeloIcons.DoneAll,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (allSelected) {
                                                stringResource(R.string.queue_save_as_playlist_deselect_all)
                                            } else {
                                                stringResource(R.string.common_select_all)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            },
                            containerColor = sheetColor(),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(sheetColor())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MeloTextField(
                                value = playlistName,
                                onValueChange = { playlistName = it },
                                label = { Text(stringResource(R.string.queue_save_as_playlist_name_label)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                                shape = MeloLayout.PanelShape,
                                singleLine = true)

                            MeloTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.queue_save_as_playlist_search_placeholder)) },
                                leadingIcon = {
                                    Icon(
                                        MeloIcons.Search,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        `in`.melo.presentation.components.MeloRowIconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                MeloIcons.Clear,
                                                contentDescription = stringResource(R.string.common_clear_search)
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                                singleLine = true)
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = MeloAlpha.Disabled)
                        )
                    }
                },
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.ime)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(16.dp)
                    ) {
                        // A bar floating over the page, in the same material as the tab bar.
                        Box(Modifier.fillMaxWidth().meloBarMaterial(CircleShape)) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp)
                                ) {
                                    Text(
                                        text = pluralStringResource(
                                            R.plurals.queue_save_as_playlist_n_songs_selected,
                                            selectedSongIds.count { it.value },
                                            selectedSongIds.count { it.value }
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = if (playlistName.text.isNotBlank()) {
                                            stringResource(
                                                R.string.queue_save_as_playlist_format,
                                                playlistName.text
                                            )
                                        } else {
                                            stringResource(R.string.queue_save_as_playlist_name_placeholder)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(
                                            alpha = MeloAlpha.Secondary
                                        )
                                    )
                                }

                                MeloButton(
                                    text = stringResource(R.string.common_save),
                                    onClick = {
                                        if (hasSelection) {
                                            val finalName =
                                                playlistName.text.ifBlank { defaultName }
                                            val chosenIds = selectedSongIds
                                                .filterValues { it }
                                                .keys
                                            onConfirm(finalName, chosenIds)
                                            onDismiss()
                                        }
                                    },
                                    enabled = hasSelection,
                                    size = MeloButtonSize.Medium,
                                    icon = MeloIcons.Check,
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding()
                        )
                        .consumeWindowInsets(innerPadding)
                        .imePadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredSongs.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = MeloIcons.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = MeloAlpha.Scrim),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.queue_save_as_playlist_search_no_match,
                                        searchQuery
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filteredSongs, key = { it.id }) { song ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .clickable {
                                        val currentSelection = selectedSongIds[song.id] ?: false
                                        selectedSongIds[song.id] = !currentSelection
                                    }
                                    .background(
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = MeloLayout.Space3, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MeloCheckbox(
                                    checked = selectedSongIds[song.id] ?: false,
                                    onCheckedChange = { isChecked ->
                                        selectedSongIds[song.id] = isChecked
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            CircleShape
                                        )
                                ) {
                                    SmartImage(
                                        model = song.albumArtUriString,
                                        contentDescription = song.title,
                                        shape = albumShape,
                                        targetSize = Size(168, 168),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        song.displayArtist,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
fun QueuePlaylistSongItem(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean? = null,
    /** Its place in the queue, and whether it has been played. */
    number: Int = 0,
    played: Boolean = false,
    isDragging: Boolean,
    onRemoveClick: () -> Unit,
    dragHandle: @Composable () -> Unit,
    isReorderModeEnabled: Boolean,
    onMoreOptionsClick: (song: Song) -> Unit,
    isDragHandleVisible: Boolean,
    isRemoveButtonVisible: Boolean,
    enableSwipeToDismiss: Boolean = false,
    swipeStateIdentity: Long = 0L,
    onDismissSong: () -> Unit = {},
    isFromPlaylist: Boolean
) {
    val colors = MaterialTheme.colorScheme

    val cornerRadius by animateDpAsState(
        targetValue = 8.dp,
        label = "cornerRadiusAnimation"
    )

    // Neo-Brutalism marks the playing row as the yellow sticker the song lists use, outlined in
    // ink, and lifts a dragged one on a hard shadow rather than a soft one.
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val brutalInk = colors.outline
    val brutalPlayingFill = `in`.melo.ui.glass.brutalSelectedFill()
    val itemShape = RoundedCornerShape(if (brutal) `in`.melo.ui.theme.meloCorner(cornerRadius) else cornerRadius)

    val albumCornerRadius by animateDpAsState(
        targetValue = 6.dp,
        label = "cornerRadiusAnimation"
    )

    val albumShape = RoundedCornerShape(albumCornerRadius)

    val elevation by animateDpAsState(
        targetValue = if (isDragging) 4.dp else 0.dp,
        label = "elevationAnimation"
    )

    val backgroundColor by animateColorAsState(
        targetValue = when {
            brutal && isDragging -> colors.surfaceContainer
            brutal && isCurrentSong -> brutalPlayingFill
            isDragging -> queueInk(0.10f)
            isCurrentSong -> queueInk(0.06f)
            else -> Color.Transparent
        },
        label = "queueRowBackground"
    )
    val mvContainerColor = Color.Transparent
    val mvContentColor = queueInk(0.55f)
    val hapticView = LocalView.current
    val appHapticsConfig = LocalAppHapticsConfig.current
    val dismissScope = rememberCoroutineScope()
    val dismissEnabled = enableSwipeToDismiss && !isDragging
    val density = LocalDensity.current

    val dismissOffsetAnimatable = remember(swipeStateIdentity) { Animatable(0f) }
    var itemWidthPx by remember { mutableStateOf(0f) }

    val dismissHandler = remember(swipeStateIdentity, dismissEnabled, itemWidthPx) {
        if (dismissEnabled && itemWidthPx > 0f) {
            QueueItemDismissGestureHandler(
                scope = dismissScope,
                density = density,
                hapticView = hapticView,
                appHapticsConfig = appHapticsConfig,
                offsetAnimatable = dismissOffsetAnimatable,
                itemWidthPx = itemWidthPx,
                onDismiss = onDismissSong
            )
        } else null
    }

    val isSwipeTargeted = dismissHandler?.isInDismissZone == true
    val currentOffsetPx = dismissOffsetAnimatable.value
    val revealWidthPx = (-currentOffsetPx).coerceAtLeast(0f)
    val revealProgress = if (density.density > 0f) {
        (revealWidthPx / (56.dp.value * density.density)).coerceIn(0f, 1f)
    } else 0f

    val dismissBackgroundColor by animateColorAsState(
        targetValue = if (isSwipeTargeted) colors.errorContainer else colors.errorContainer.copy(alpha = MeloAlpha.Secondary),
        animationSpec = tween(durationMillis = MeloMotion.Fast),
        label = "dismissBackgroundColor"
    )
    val dismissIconAlpha by animateFloatAsState(
        targetValue = revealProgress * if (isSwipeTargeted) 1f else 0.88f,
        animationSpec = tween(durationMillis = MeloMotion.Fast),
        label = "dismissIconAlpha"
    )
    val dismissIconScale by animateFloatAsState(
        targetValue = if (isSwipeTargeted) 1.08f else 0.95f,
        animationSpec = tween(durationMillis = MeloMotion.Fast),
        label = "dismissIconScale"
    )

    var surfaceHeightPx by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                val measuredWidth = coordinates.size.width.toFloat()
                if (measuredWidth != itemWidthPx) itemWidthPx = measuredWidth
            }
    ) {
        if (revealWidthPx > 0f && surfaceHeightPx > 0f) {
            val revealWidthDp = with(density) { revealWidthPx.toDp() }
            val surfaceHeightDp = with(density) { surfaceHeightPx.toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = if (brutal) 0.dp else 12.dp)
                    .height(surfaceHeightDp)
                    .width(revealWidthDp)
                    .clip(if (brutal) androidx.compose.ui.graphics.RectangleShape else CircleShape)
                    .background(if (brutal) colors.error else dismissBackgroundColor),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    painter = meloPainter(R.drawable.rounded_close_24),
                    contentDescription = stringResource(R.string.queue_cd_dismiss_song),
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .graphicsLayer {
                            alpha = dismissIconAlpha
                            scaleX = dismissIconScale
                            scaleY = dismissIconScale
                        },
                    tint = if (brutal) colors.onError else colors.onErrorContainer
                )
            }
        }

        val dismissGestureModifier = if (dismissEnabled && dismissHandler != null) {
            Modifier.pointerInput(swipeStateIdentity, dismissHandler) {
                detectHorizontalDragGestures(
                    onDragStart = { dismissHandler.onDragStart() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dismissHandler.onHorizontalDrag(dragAmount)
                    },
                    onDragEnd = { dismissHandler.onDragEnd() },
                    onDragCancel = { dismissHandler.onDragCancel() }
                )
            }
        } else Modifier

        if (`in`.melo.ui.theme.isMaterialDesign()) `in`.melo.presentation.material.GoogleQueueRow(
            song = song,
            isCurrentSong = isCurrentSong,
            isPlaying = isPlaying == true,
            isDragging = isDragging,
            enabled = currentOffsetPx == 0f,
            onClick = onClick,
            onMore = { onMoreOptionsClick(song) },
            dragHandle = if (isDragHandleVisible) dragHandle else null,
            modifier = Modifier
                .graphicsLayer { translationX = currentOffsetPx }
                .onGloballyPositioned { coordinates ->
                    val h = coordinates.size.height.toFloat()
                    if (h != surfaceHeightPx) surfaceHeightPx = h
                },
            gestures = dismissGestureModifier,
        ) else if (brutal) `in`.melo.presentation.brutal.BrutalQueueRow(
            song = song,
            number = number,
            isCurrentSong = isCurrentSong,
            isPlaying = isPlaying == true,
            played = played,
            isDragging = isDragging,
            enabled = currentOffsetPx == 0f,
            onClick = onClick,
            onMore = { onMoreOptionsClick(song) },
            dragHandle = if (isDragHandleVisible) dragHandle else null,
            modifier = Modifier
                .graphicsLayer { translationX = currentOffsetPx }
                .onGloballyPositioned { coordinates ->
                    val h = coordinates.size.height.toFloat()
                    if (h != surfaceHeightPx) surfaceHeightPx = h
                },
            gestures = dismissGestureModifier,
        ) else Surface(
            modifier = Modifier
                .graphicsLayer { translationX = currentOffsetPx }
                .onGloballyPositioned { coordinates ->
                    val h = coordinates.size.height.toFloat()
                    if (h != surfaceHeightPx) surfaceHeightPx = h
                }
                .padding(horizontal = 12.dp)
                .then(
                    if (brutal && isDragging) Modifier.brutalShadow(itemShape, brutalInk, `in`.melo.ui.theme.BrutalTokens.ShadowSmall)
                    else Modifier
                )
                .clip(itemShape)
                .then(
                    if (brutal && (isDragging || isCurrentSong)) Modifier.border(`in`.melo.ui.theme.BrutalTokens.Border, brutalInk, itemShape)
                    else Modifier
                )
                .clickable(
                    enabled = currentOffsetPx == 0f
                ) {
                    onClick()
                },
            shape = itemShape,
            color = backgroundColor,
            shadowElevation = if (brutal) 0.dp else elevation
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 0.dp,
                    end = 0.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .then(dismissGestureModifier),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.width(4.dp))

                    Box(contentAlignment = Alignment.Center) {
                        SmartImage(
                            model = song.albumArtUriString,
                            shape = albumShape,
                            contentDescription = stringResource(R.string.common_album_art_for_title, song.title),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(albumShape),
                            contentScale = ContentScale.Crop,
                            targetSize = SmartImageCompactListTargetSize
                        )
                        if (isCurrentSong && isPlaying != null) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(albumShape)
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                PlayingEqIcon(
                                    modifier = Modifier.size(width = 18.dp, height = 16.dp),
                                    color = Color.White,
                                    isPlaying = isPlaying
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (isCurrentSong) queueInk() else queueInk(0.92f),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            song.displayArtist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = queueInk(0.55f)
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    if (isFromPlaylist) {
                        MeloFilledIconButton(
                            onClick = { onMoreOptionsClick(song) },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = mvContainerColor,
                                contentColor = mvContentColor
                            ),
                            modifier = Modifier
                                .size(36.dp)
                                .padding(end = MeloLayout.Space4)
                        ) {
                            Icon(
                                imageVector = MeloIcons.MoreHoriz,
                                contentDescription = stringResource(
                                    R.string.queue_more_options_for_song,
                                    song.title
                                ),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = isRemoveButtonVisible && !enableSwipeToDismiss) {
                        MeloFilledIconButton(
                            onClick = onRemoveClick,
                            colors = meloTonalIconColors(),
                            modifier = Modifier
                                .width(40.dp)
                                .height(40.dp)
                                .padding(start = 4.dp, end = 8.dp)
                        ) {
                            Icon(
                                modifier = Modifier.size(18.dp),
                                painter = meloPainter(R.drawable.rounded_close_24),
                                contentDescription = stringResource(R.string.queue_cd_remove_from_playlist),
                            )
                        }
                    }
                }
                AnimatedVisibility(visible = isDragHandleVisible) {
                    dragHandle()
                }
            }
        }
    }
}

/** How much of the queue its list shows at first, around the playing song. */
private const val QUEUE_HISTORY_SHOWN = 25
private const val QUEUE_CONTEXT_SHOWN = 25
private const val QUEUE_AUTOPLAY_SHOWN = 10
private const val QUEUE_KEY_QUEUED_HEADING = "queue_heading_queued"
private const val QUEUE_KEY_CONTEXT_HEADING = "queue_heading_context"
private const val QUEUE_KEY_AUTOPLAY_HEADING = "queue_heading_autoplay"
