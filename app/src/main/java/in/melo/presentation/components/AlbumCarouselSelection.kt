/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.ui.theme.brutalShadow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import `in`.melo.data.canvas.CanvasArtwork
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import coil.size.Size
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.CarouselStyle
import `in`.melo.presentation.components.scoped.PrefetchAlbumNeighbors
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import `in`.melo.presentation.utils.LocalReducedMotion

import `in`.melo.data.preferences.AlbumArtQuality

// ====== TIPOS/STATE DEL CARRUSEL (wrapper para mantener compatibilidad) ======

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberRoundedParallaxCarouselState(
    initialPage: Int,
    pageCount: () -> Int
): CarouselState = rememberCarouselState(initialItem = initialPage, itemCount = pageCount)

// ====== TU SECCIÓN: ACOPLADA AL NUEVO API ======

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumCarouselSection(
    currentSong: Song?,
    queue: ImmutableList<Song>,
    expansionFraction: Float,
    currentMediaItemIndex: Int = -1,
    requestedScrollIndex: Int? = null,
    onSongSelected: (Song, Int) -> Unit,
    onAlbumClick: (Song) -> Unit = {},
    modifier: Modifier = Modifier,
    carouselStyle: String = CarouselStyle.NO_PEEK,
    itemSpacing: Dp = 8.dp,
    albumArtQuality: AlbumArtQuality = AlbumArtQuality.MEDIUM,
    itemCornerRadius: Dp = 18.dp,
    /** A change of track the listener didn't swipe to dissolves the next cover in, instead of sliding. */
    coverMix: Boolean = false,
    /** Each cover fills the carousel's height, cropped, rather than staying square. */
    fillHeight: Boolean = false,
    /** The playing song's looping clip, drawn over its cover once its first frame is up. */
    canvas: CanvasArtwork? = null,
    /** Whether that clip runs; it holds its frame while the music is paused or the player is closed. */
    canvasPlaying: () -> Boolean = { false },
) {
    if (queue.isEmpty()) return

    // Mantiene compatibilidad con tu llamada actual
    val initialIndex = remember(currentSong?.id, currentMediaItemIndex, queue) {
        resolveCurrentQueueIndex(
            currentSong = currentSong,
            currentMediaItemIndex = currentMediaItemIndex,
            queue = queue
        )
    }

    val carouselState = rememberRoundedParallaxCarouselState(
        initialPage = initialIndex,
        pageCount = { queue.size }
    )

    // Snappy, critically-damped (no-overshoot) spring for programmatic skip scrolls.
    // The previous MotionScheme.expressive().defaultSpatialSpec was a slow, bouncy spring whose
    // long settle tail produced many frames of per-item measure/clip work, reading as "laggy".
    // A no-bounce spring snaps in and settles fast, matching the native feel of the open/close
    // animation while cutting the number of expensive carousel frames.
    val carouselAnimationSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    // Calculate target size based on quality
    val targetSize = remember(albumArtQuality) {
        if (albumArtQuality.maxSize == 0) SafeOriginalAlbumArtSize
        else Size(albumArtQuality.maxSize, albumArtQuality.maxSize)
    }

    // Player -> Carousel
    val currentSongIndex = remember(currentSong?.id, currentMediaItemIndex, queue) {
        resolveCurrentQueueIndex(
            currentSong = currentSong,
            currentMediaItemIndex = currentMediaItemIndex,
            queue = queue
        )
    }
    val requestedTargetIndex = remember(requestedScrollIndex, queue) {
        requestedScrollIndex?.takeIf { it in queue.indices }
    }
    val effectiveTargetIndex = requestedTargetIndex ?: currentSongIndex
    val carouselItemKeys = remember(queue) {
        buildQueueOccurrenceKeys(queue)
    }

    PrefetchAlbumNeighbors(
        isActive = expansionFraction > 0.08f,
        pagerState = carouselState.pagerState,
        queue = queue,
        radius = 1,
        targetSize = targetSize,
        anchorIndex = effectiveTargetIndex
    )
    var programmaticScrollInProgress by remember { mutableStateOf(false) }
    // The cover being mixed in over the current page, and how far it has come.
    val mixScope = rememberCoroutineScope()
    var mixJob by remember { mutableStateOf<Job?>(null) }
    var mixTarget by remember { mutableStateOf<Int?>(null) }
    var mixQueue by remember { mutableStateOf<ImmutableList<Song>?>(null) }
    var mixPattern by remember { mutableLongStateOf(0L) }
    val mixProgress = remember { Animatable(0f) }
    val reducedMotion = LocalReducedMotion.current
    var lastSettledSongId by remember { mutableStateOf(currentSong?.id) }

    // Track whether the *user* is actively dragging the carousel (via the pager's interaction
    // source) so we can tell a real swipe apart from our own programmatic skip/seek scrolls.
    var isUserDragging by remember { mutableStateOf(false) }
    var userDragSettlePending by remember { mutableStateOf(false) }
    LaunchedEffect(carouselState) {
        carouselState.pagerState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDragging = true
                    userDragSettlePending = true
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> isUserDragging = false
            }
        }
    }

    // Player -> Carousel. Retargets continuously: each press cancels the in-flight animation and
    // animates from the current position to the new target, so a rapid skip burst scrolls smoothly
    // through the albums instead of freezing. We only ever defer to an active *user* drag — never
    // to our own (cancelled) programmatic scroll, which is what previously caused the freeze: the
    // effect restarted on every press and then blocked waiting for the just-cancelled scroll to go
    // idle, so the carousel never advanced until the user stopped tapping.
    LaunchedEffect(effectiveTargetIndex, requestedTargetIndex, queue) {
        if (isUserDragging) {
            snapshotFlow { isUserDragging }.first { !it }
        }
        mixJob?.takeIf { it.isActive }?.let { running ->
            // The skip that started a mix and the player catching up with it ask for the same cover.
            if (mixTarget == effectiveTargetIndex && mixQueue === queue) {
                lastSettledSongId = currentSong?.id
                return@LaunchedEffect
            }
            // Another skip mid-mix: the half-mixed cover settles first, then the next one mixes in over it.
            running.cancelAndJoin()
        }

        val currentPage = carouselState.pagerState.currentPage
        if (currentPage != effectiveTargetIndex) {
            val isShiftOnly = currentSong?.id != null && 
                              currentSong.id == lastSettledSongId && 
                              requestedTargetIndex == null
            
            if (isShiftOnly) {
                // Same song moved to a new index: scroll instantly to maintain focus
                // and avoid showing the wrong item for the duration of an animation.
                carouselState.pagerState.scrollToPage(effectiveTargetIndex)
            } else if (coverMix && queue.getOrNull(effectiveTargetIndex) != null) {
                val target = effectiveTargetIndex
                mixTarget = target
                mixQueue = queue
                mixPattern += 1
                mixProgress.snapTo(0f)
                mixJob = mixScope.launch {
                    try {
                        mixProgress.animateTo(1f, tween(CoverMixTiming.DURATION_MS, easing = LinearEasing))
                    } finally {
                        // The page under the mixed-in cover becomes it, so dropping the cover shows no seam.
                        withContext(NonCancellable) { carouselState.pagerState.scrollToPage(target) }
                        mixTarget = null
                        mixQueue = null
                    }
                }
            } else {
                programmaticScrollInProgress = true
                try {
                    carouselState.animateScrollToItem(effectiveTargetIndex, animationSpec = carouselAnimationSpec)
                } finally {
                    programmaticScrollInProgress = false
                }
            }
        }
        lastSettledSongId = currentSong?.id
    }

    val hapticFeedback = LocalHapticFeedback.current
    // Carousel -> Player (cuando se detiene el scroll)
    LaunchedEffect(carouselState, currentSongIndex, queue) {
        snapshotFlow { carouselState.pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                // Only a settle that followed a real user drag changes the song. Programmatic
                // skip/seek scrolls (and their mid-burst cancellations) must not feed back into
                // the player — it already drove them — otherwise a rapid skip burst would fire
                // spurious selections and fight the optimistic carousel index.
                if (!userDragSettlePending) return@collect
                userDragSettlePending = false
                val settled = carouselState.pagerState.currentPage
                if (settled != currentSongIndex) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    queue.getOrNull(settled)?.let { onSongSelected(it, settled) }
                }
            }
    }

    val corner = itemCornerRadius
    // Neo-Brutalism frames each cover in ink on a hard shadow. The carousel clips every item to its
    // slot, so the cover gives up a shadow's width on the right and bottom of the slot and the
    // shadow fills that band, inside the clip.
    val brutalFrame = `in`.melo.ui.theme.isBrutalDesign() && !fillHeight
    val brutalInk = `in`.melo.presentation.brutal.Brutal.ink
    val brutalShade = `in`.melo.presentation.brutal.Brutal.shadow

    BoxWithConstraints(modifier = modifier) {
        val availableWidth = this.maxWidth

        RoundedHorizontalMultiBrowseCarousel(
            state = carouselState,
            modifier = Modifier.fillMaxSize(), // Fill the space provided by the parent's modifier
            itemSpacing = itemSpacing,
            itemCornerRadius = corner,
            suppressNoPeekSettleCorrection = requestedTargetIndex != null || programmaticScrollInProgress,
            carouselStyle = if (carouselState.pagerState.pageCount == 1) CarouselStyle.NO_PEEK else carouselStyle, // Handle single-item case
            carouselWidth = availableWidth, // Pass the full width for layout calculations
            itemKey = { index -> carouselItemKeys.getOrNull(index) ?: "queue_item_$index" },
            content = { index ->
                val song = queue[index]
                val isFocusedItem = carouselState.pagerState.currentPage == index
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (fillHeight) Modifier else Modifier.aspectRatio(1f))
                        .then(
                            if (brutalFrame) Modifier
                                .padding(end = `in`.melo.ui.theme.BrutalTokens.ShadowLarge, bottom = `in`.melo.ui.theme.BrutalTokens.ShadowLarge)
                                .brutalShadow(androidx.compose.ui.graphics.RectangleShape, brutalShade, `in`.melo.ui.theme.BrutalTokens.ShadowLarge)
                                .border(`in`.melo.ui.theme.BrutalTokens.Heavy, brutalInk)
                            else Modifier
                        )
                        .clickable(
                            enabled = isFocusedItem && song.albumId != -1L,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onAlbumClick(song) }
                        )
                ) { // Enforce 1:1 aspect ratio for the item itself
                    OptimizedAlbumArt(
                        uri = song.albumArtUriString,
                        title = song.title,
                        modifier = Modifier.fillMaxSize(),
                        targetSize = targetSize,
                        placeholderModel = if (song.albumArtUriString?.startsWith("telegram_art") == true) {
                             "${song.albumArtUriString}?quality=thumb"
                        } else null
                    )
                    val incoming = mixTarget?.takeIf { it != index && isFocusedItem && mixQueue === queue }
                        ?.let { queue.getOrNull(it) }
                    if (canvas != null && isFocusedItem && incoming == null && song.id == currentSong?.id) {
                        key(canvas.url) {
                            var rendered by remember { mutableStateOf(false) }
                            // Out of the way while the covers slide, so a swipe shows the next sleeve.
                            val visible = rendered && !carouselState.pagerState.isScrollInProgress
                            val clipAlpha by animateFloatAsState(
                                targetValue = if (visible) 1f else 0f,
                                animationSpec = tween(CANVAS_FADE_MS),
                                label = "canvasAlpha",
                            )
                            CanvasClipPlayer(
                                clip = canvas,
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = clipAlpha },
                                playing = canvasPlaying,
                                onFirstFrame = { rendered = true },
                            )
                        }
                    }
                    if (incoming != null) {
                        key(mixPattern) {
                            OptimizedAlbumArt(
                                uri = incoming.albumArtUriString,
                                title = incoming.title,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .coverMixReveal(
                                        revealed = { CoverMixTiming.reveal(mixProgress.value) },
                                        pattern = mixPattern,
                                        reducedMotion = reducedMotion,
                                    ),
                                targetSize = targetSize,
                            )
                        }
                    }
                }
            }
        )
    }
}

/** How long a clip takes to come in over its cover, or to give way to it. */
private const val CANVAS_FADE_MS = 450

private fun resolveCurrentQueueIndex(
    currentSong: Song?,
    currentMediaItemIndex: Int,
    queue: ImmutableList<Song>
): Int {
    val songId = currentSong?.id ?: return 0
    if (currentMediaItemIndex in queue.indices && queue[currentMediaItemIndex].id == songId) {
        return currentMediaItemIndex
    }
    return queue.indexOfFirst { it.id == songId }
        .takeIf { it >= 0 }
        ?: queue.indexOf(currentSong)
            .takeIf { it >= 0 }
        ?: 0
}

private fun buildQueueOccurrenceKeys(queue: ImmutableList<Song>): List<String> {
    val occurrencesBySongId = HashMap<String, Int>()
    return queue.mapIndexed { index, song ->
        val occurrence = occurrencesBySongId.getOrDefault(song.id, 0)
        occurrencesBySongId[song.id] = occurrence + 1
        "queue_carousel_${song.id}_${occurrence}_${song.albumArtUriString.orEmpty().hashCode()}_$index"
    }
}
