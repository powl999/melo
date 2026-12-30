/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.subcomps

import `in`.melo.presentation.components.meloTagSurface
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.artworkOutline
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.pressedFill
import `in`.melo.ui.theme.secondaryLabel
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.IconButton
import `in`.melo.ui.theme.MeloAlpha
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import coil.size.Size
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.sharedui.components.ShimmerBox
import androidx.compose.ui.res.stringResource
import `in`.melo.R
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.TrackDownloadIndicator
import `in`.melo.ui.theme.MeloLayout

/** Resolves the audio quality to show on a row; returns null while the setting is off. */
val LocalTrackQuality = androidx.compose.runtime.staticCompositionLocalOf<(Song) -> String?> { { null } }

@Immutable
private data class EnhancedSongAnimationTarget(
    val isHighlighted: Boolean = false,
    val isSelected: Boolean = false
)

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}

/**
 * Enhanced song list item with multi-selection support.
 * 
 * @param song The song to display
 * @param isPlaying Whether this song is currently playing
 * @param isCurrentSong Whether this is the current song in the queue (may be paused)
 * @param isLoading Whether to show loading shimmer state
 * @param showAlbumArt Whether to show the album art
 * @param albumArtSize Size of the album art thumbnail when shown
 * @param customShape Optional custom shape for the surface
 * @param isSelected Whether this item is selected in multi-selection mode
 * @param isSelectionMode Whether multi-selection mode is active
 * @param onLongPress Callback for long press gesture; without one, a long press opens the ⋮ menu
 * @param onMoreOptionsClick Callback for more options button
 * @param onClick Callback for tap gesture
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedSongListItem(
    modifier: Modifier = Modifier,
    song: Song,
    isPlaying: Boolean,
    isCurrentSong: Boolean = false,
    isLoading: Boolean = false,
    showAlbumArt: Boolean = true,
    albumArtSize: Dp = 50.dp,
    customShape: androidx.compose.ui.graphics.Shape? = null,
    containerColorOverride: Color? = null,
    isSelected: Boolean = false,
    selectionIndex: Int? = null,
    isSelectionMode: Boolean = false,
    showMoreOptionsButton: Boolean = true,
    /** Shows where the track comes from, when the source badges setting is on. */
    showSourceBadge: Boolean = false,
    /** Allows the swipe action "Remove from playlist" on this row. */
    onSwipeRemove: (() -> Unit)? = null,
    swipeEnabled: Boolean = true,
    /** Replaces the artist line, such as a play count on an artist page. */
    supportingText: String? = null,
    /** Shows this number where the artwork would be, as on an album's track list. */
    trackNumber: Int? = null,
    /** A small label before the artist line, such as "Video" on a search result. */
    tag: String? = null,
    /** Shows how long the song is, before its menu. */
    showLength: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onMoreOptionsClick: (Song) -> Unit,
    onClick: () -> Unit
) {
    val longPress: () -> Unit = onLongPress ?: { onMoreOptionsClick(song) }
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleSongRow(
            song = song, isPlaying = isPlaying, isCurrentSong = isCurrentSong, isLoading = isLoading, showAlbumArt = showAlbumArt,
            isSelected = isSelected, selectionIndex = selectionIndex, isSelectionMode = isSelectionMode,
            showMoreOptionsButton = showMoreOptionsButton, showSourceBadge = showSourceBadge, onSwipeRemove = onSwipeRemove,
            swipeEnabled = swipeEnabled, supportingText = supportingText, trackNumber = trackNumber, tag = tag, showLength = showLength,
            onLongPress = longPress, onMoreOptionsClick = { onMoreOptionsClick(song) }, onClick = onClick, modifier = modifier,
        )
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalSongRow(
            song = song, isPlaying = isPlaying, isCurrentSong = isCurrentSong, isLoading = isLoading, showAlbumArt = showAlbumArt,
            isSelected = isSelected, selectionIndex = selectionIndex, isSelectionMode = isSelectionMode,
            showMoreOptionsButton = showMoreOptionsButton, showSourceBadge = showSourceBadge, onSwipeRemove = onSwipeRemove,
            swipeEnabled = swipeEnabled, supportingText = supportingText, trackNumber = trackNumber, tag = tag, showLength = showLength,
            onLongPress = longPress, onMoreOptionsClick = { onMoreOptionsClick(song) }, onClick = onClick, modifier = modifier,
        )
        return
    }
    val compact = `in`.melo.presentation.components.LocalCompactLists.current
    val albumArtSize = if (compact && albumArtSize == 50.dp) 38.dp else albumArtSize
    val rowPadding = if (compact) 6.dp else 8.dp
    val albumArtTargetSizePx = with(LocalDensity.current) { albumArtSize.roundToPx() }
    val isHighlighted = isCurrentSong && !isLoading
    val transition = updateTransition(
        targetState = EnhancedSongAnimationTarget(
            isHighlighted = isHighlighted,
            isSelected = isSelected
        ),
        label = "EnhancedSongListItemTransition"
    )

    // Share one transition across the item and derive the visual properties from a
    // couple of progress values instead of animating each color/radius independently.
    val highlightProgress by transition.animateFloat(
        transitionSpec = { `in`.melo.ui.theme.MeloMotion.emphasisedSpec() },
        label = "highlightProgress"
    ) { state ->
        if (state.isHighlighted) 1f else 0f
    }
    val selectionVisualProgress by transition.animateFloat(
        transitionSpec = { `in`.melo.ui.theme.MeloMotion.standardSpec() },
        label = "selectionVisualProgress"
    ) { state ->
        if (state.isSelected) 1f else 0f
    }
    val selectionScaleProgress by transition.animateFloat(
        transitionSpec = {
            `in`.melo.ui.theme.MeloMotion.pressSpec()
        },
        label = "selectionScaleProgress"
    ) { state ->
        if (state.isSelected) 1f else 0f
    }

    val animatedCornerRadius = if (compact) 10.dp else 12.dp
    // Row artwork is small, so it takes the small artwork corner.
    val animatedAlbumCornerRadius = `in`.melo.ui.theme.MeloLayout.CornerSmall
    val selectionScale = lerpFloat(1f, 0.98f, selectionScaleProgress)
    val selectionBorderWidth = lerpDp(0.dp, 1.5.dp, selectionVisualProgress)

    val surfaceShape = remember(animatedCornerRadius, customShape, isHighlighted) {
        if (customShape != null && !isHighlighted) {
            customShape
        } else {
            RoundedCornerShape(animatedCornerRadius)
        }
    }

    val albumShape = remember(animatedAlbumCornerRadius) {
        RoundedCornerShape(animatedAlbumCornerRadius)
    }

    val colors = MaterialTheme.colorScheme
    val baseContainerColor = containerColorOverride ?: Color.Transparent
    // The playing row is not filled in: it is marked by bars over its artwork and a
    // heavier title. A selected row takes a quiet pressed fill.
    // Neo-Brutalism does fill it: the playing row is a yellow card outlined in ink (other rows stay
    // plain, so a long list doesn't turn into a wall of boxes).
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val brutalPlayingFill = `in`.melo.ui.glass.brutalSelectedFill()
    val restingColor = if (brutal) lerpColor(baseContainerColor, brutalPlayingFill, highlightProgress) else baseContainerColor
    val containerColor = lerpColor(restingColor, colors.pressedFill.compositeOver(colors.surface), selectionVisualProgress)
    val contentColor = colors.label
    val secondaryContentColor = colors.secondaryLabel

    val selectionBorderColor = lerpColor(colors.primary.copy(alpha = 0f), colors.primary, selectionVisualProgress)
    val selectionOverlayColor = lerpColor(
        Color.Transparent,
        colors.primary.copy(alpha = MeloAlpha.Secondary),
        selectionVisualProgress
    )
    val selectionOverlayContentColor = lerpColor(
        Color.Transparent,
        colors.onPrimary,
        selectionVisualProgress
    )
    val showSelectionDecoration = selectionVisualProgress > 0.001f

    if (isLoading) {
        // Shimmer Placeholder Layout
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(surfaceShape),
            shape = surfaceShape,
            color = containerColorOverride ?: colors.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MeloLayout.Space4, vertical = rowPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if(showAlbumArt) {
                    ShimmerBox(
                        modifier = Modifier
                            .size(albumArtSize)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if(showAlbumArt) 0.dp else 4.dp)
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(20.dp)
                            .clip(MeloLayout.ArtworkShape)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(16.dp)
                            .clip(MeloLayout.ArtworkShape)
                    )
                    Spacer(modifier = Modifier.height(MeloLayout.Space1))
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.3f)
                            .height(16.dp)
                            .clip(MeloLayout.ArtworkShape)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                ShimmerBox(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )
            }
        }
    } else {
        // Actual Song Item Layout
        `in`.melo.presentation.components.TrackSwipeBox(song, surfaceShape, modifier.fillMaxWidth(),
            enabled = swipeEnabled && !isSelectionMode, onRemove = onSwipeRemove) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .scale(selectionScale)
                .clip(surfaceShape)
                .then(
                    if (showSelectionDecoration) {
                        Modifier.border(
                            width = selectionBorderWidth,
                            color = selectionBorderColor,
                            shape = surfaceShape
                        )
                    } else if (brutal && highlightProgress > 0f) {
                        Modifier.border(
                            width = `in`.melo.ui.theme.BrutalTokens.Border,
                            color = colors.outline.copy(alpha = highlightProgress),
                            shape = surfaceShape
                        )
                    } else {
                        Modifier
                    }
                )
                .longPressMenuClickable(
                    // In selection mode a tap toggles the selection.
                    onClick = { if (isSelectionMode) longPress() else onClick() },
                    onLongClick = longPress,
                ),
            shape = surfaceShape,
            color = containerColor,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (compact) 48.dp else 56.dp)
                    .padding(horizontal = MeloLayout.Space4, vertical = rowPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showAlbumArt) {
                    Box(
                        modifier = Modifier
                            .size(albumArtSize)
                            .background(MaterialTheme.colorScheme.surfaceVariant, albumShape)
                            .artworkOutline(albumShape)
                    ) {
                        SmartImage(
                            model = song.albumArtUriString,
                            contentDescription = song.title,
                            shape = albumShape,
                            targetSize = Size(albumArtTargetSizePx, albumArtTargetSizePx),
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isCurrentSong && !isSelectionMode) {
                            Box(
                                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * highlightProgress), albumShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlayingEqIcon(
                                    modifier = Modifier.size(width = 18.dp, height = 16.dp),
                                    color = Color.White.copy(alpha = highlightProgress),
                                    isPlaying = isPlaying,
                                )
                            }
                        }
                        
                        // Selection check overlay on album art
                        if (showSelectionDecoration) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        color = selectionOverlayColor,
                                        shape = albumShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectionIndex != null && selectionIndex >= 0) {
                                    Text(
                                        text = selectionIndex.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = selectionOverlayContentColor
                                    )
                                } else {
                                    Icon(
                                        imageVector = MeloIcons.CheckCircle,
                                        contentDescription = stringResource(R.string.common_selected),
                                        tint = selectionOverlayContentColor,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(`in`.melo.ui.theme.MeloLayout.RowArtGap))
                } else if (trackNumber != null) {
                    // An album's rows are numbered, in place of artwork; the playing one shows its bars.
                    Box(Modifier.width(36.dp), contentAlignment = Alignment.CenterStart) {
                        if (isCurrentSong && !isSelectionMode) {
                            PlayingEqIcon(
                                modifier = Modifier.size(width = 18.dp, height = 16.dp),
                                color = colors.primary,
                                isPlaying = isPlaying,
                            )
                        } else {
                            Text(
                                text = trackNumber.toString(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = secondaryContentColor,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                ) {
                    if (isHighlighted && !isSelectionMode) {
                        AutoScrollingText(
                            text = song.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            gradientEdgeColor = if (brutal) containerColor.compositeOver(colors.background)
                                else containerColorOverride ?: colors.background,
                            canScroll = isPlaying,
                        )

                    } else {
                        Text(
                            text = song.title,
                            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            color = contentColor,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showSourceBadge && `in`.melo.presentation.components.LocalSourceBadges.current) {
                            `in`.melo.presentation.components.SourceBadge(song.source, Modifier.padding(end = MeloLayout.Space2), secondaryContentColor)
                        }
                        if (tag != null) Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryContentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(end = MeloLayout.Space2)
                                .meloTagSurface(androidx.compose.foundation.shape.RoundedCornerShape(MeloLayout.CornerTiny))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                        TrackDownloadIndicator(song.id, song.title)
                        val under = supportingText ?: listOfNotNull(song.displayArtist, LocalTrackQuality.current(song))
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        // With nothing to say under it, the title stands in the middle of the row.
                        if (under.isNotBlank()) Text(
                            text = under,
                            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            color = secondaryContentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                // With artwork the bars sit on it; without, they keep their place at the end.
                val showPlayingIndicator = isCurrentSong && !isSelectionMode && !showAlbumArt && trackNumber == null
                val showTrailingAction = showMoreOptionsButton && !isSelectionMode

                if (showLength) `in`.melo.presentation.components.TrackLength(song, secondaryContentColor)
                if (showPlayingIndicator) {
                     PlayingEqIcon(
                         modifier = Modifier
                             .padding(start = 8.dp)
                             .size(width = 18.dp, height = 16.dp),
                         color = contentColor,
                         isPlaying = isPlaying
                     )
                }

                if (showPlayingIndicator || showTrailingAction) {
                    Spacer(modifier = Modifier.width(`in`.melo.ui.theme.MeloLayout.Space2))
                }

                if (showTrailingAction) {
                    // A bare "more" glyph hanging into the row's end padding.
                    `in`.melo.presentation.components.MeloRowIconButton(
                        onClick = { onMoreOptionsClick(song) },
                        modifier = Modifier
                            .size(`in`.melo.ui.theme.MeloLayout.ControlVisual)
                            .offset(x = `in`.melo.ui.theme.MeloLayout.Space2)
                    ) {
                        Icon(
                            imageVector = MeloIcons.MoreHoriz,
                            contentDescription = stringResource(R.string.common_more_options_for, song.title),
                            tint = contentColor,
                            modifier = Modifier.size(`in`.melo.ui.theme.MeloLayout.IconDefault)
                        )
                    }
                }
            }
        }
        }
    }
}
