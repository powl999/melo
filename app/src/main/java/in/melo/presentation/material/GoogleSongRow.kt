/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.presentation.components.LocalCompactLists
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SourceBadge
import `in`.melo.presentation.components.TrackDownloadIndicator
import `in`.melo.presentation.components.TrackSwipeBox
import `in`.melo.presentation.components.subcomps.LocalTrackQuality
import `in`.melo.presentation.components.subcomps.PlayingEqIcon
import `in`.melo.presentation.icons.MeloIcons

/**
 * A song in a list under the Google theme. The playing song takes the secondary container and
 * full corners, with its bars over the cover; a chosen one swaps its cover for a check.
 */
@Composable
internal fun GoogleSongRow(
    song: Song,
    isPlaying: Boolean,
    isCurrentSong: Boolean,
    isLoading: Boolean,
    showAlbumArt: Boolean,
    isSelected: Boolean,
    selectionIndex: Int?,
    isSelectionMode: Boolean,
    showMoreOptionsButton: Boolean,
    showSourceBadge: Boolean,
    onSwipeRemove: (() -> Unit)?,
    swipeEnabled: Boolean,
    supportingText: String?,
    trackNumber: Int?,
    tag: String?,
    showLength: Boolean,
    onLongPress: () -> Unit,
    onMoreOptionsClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact = LocalCompactLists.current
    val minHeight = if (compact) GoogleTokens.RowCompactHeight else GoogleTokens.RowMinHeight
    val cover = if (compact) GoogleTokens.RowCoverCompact else GoogleTokens.RowCover
    if (isLoading) {
        GoogleSkeleton(modifier.fillMaxSize().then(Modifier.size(minHeight)), googleRowShape())
        return
    }
    val active = isSelected || (isCurrentSong && !isSelectionMode)
    TrackSwipeBox(song, googleRowShape(active = active), modifier, enabled = swipeEnabled && !isSelectionMode, onRemove = onSwipeRemove) {
        GoogleRow(
            active = active,
            chosen = isSelected.takeIf { isSelectionMode },
            onClick = if (isSelectionMode) onLongPress else onClick,
            onLongClick = onLongPress,
            minHeight = minHeight,
        ) {
            if (isSelected) Box(
                Modifier.size(cover).clip(GoogleTokens.Round).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                if (selectionIndex != null && selectionIndex >= 0) Text(
                    selectionIndex.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary,
                ) else Icon(MeloIcons.Check, stringResource(R.string.common_selected), tint = MaterialTheme.colorScheme.onPrimary)
            } else if (showAlbumArt) Box(Modifier.size(cover)) {
                val px = with(LocalDensity.current) { cover.roundToPx() }
                SmartImage(
                    model = song.albumArtUriString, contentDescription = null, shape = GoogleTokens.Cover,
                    targetSize = Size(px, px), modifier = Modifier.fillMaxSize(),
                )
                if (isCurrentSong && !isSelectionMode) Box(
                    Modifier.fillMaxSize().clip(GoogleTokens.Cover).background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) { PlayingEqIcon(Modifier.size(width = 18.dp, height = 16.dp), color = Color.White, isPlaying = isPlaying) }
            } else if (trackNumber != null) Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                if (isCurrentSong && !isSelectionMode) PlayingEqIcon(
                    Modifier.size(width = 18.dp, height = 16.dp), color = MaterialTheme.colorScheme.onSecondaryContainer, isPlaying = isPlaying,
                ) else Text(trackNumber.toString(), style = MaterialTheme.typography.bodyLarge, color = googleSupportingColor(active), maxLines = 1)
            }
            Column(Modifier.weight(1f)) {
                val title = MaterialTheme.typography.run { if (compact) bodyMedium else bodyLarge }.copy(fontWeight = FontWeight.Medium)
                if (active && isCurrentSong) AutoScrollingText(
                    text = song.title, style = title, gradientEdgeColor = MaterialTheme.colorScheme.secondaryContainer,
                    canScroll = isPlaying,
                ) else Text(song.title, style = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val quiet = googleSupportingColor(active)
                    if (showSourceBadge && LocalSourceBadges.current) SourceBadge(song.source, Modifier.padding(end = 8.dp), quiet)
                    if (tag != null) Text(
                        tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer, maxLines = 1,
                        modifier = Modifier.padding(end = 8.dp).clip(GoogleTokens.Round)
                            .background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                    TrackDownloadIndicator(song.id, song.title)
                    val under = supportingText ?: listOfNotNull(song.displayArtist, LocalTrackQuality.current(song)).filter { it.isNotBlank() }.joinToString(" · ")
                    if (under.isNotBlank()) Text(
                        under,
                        style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                        color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // With no cover or number to carry them, the bars stand at the end.
            if (isCurrentSong && !isSelectionMode && !showAlbumArt && trackNumber == null) PlayingEqIcon(
                Modifier.size(width = 18.dp, height = 16.dp), color = MaterialTheme.colorScheme.onSecondaryContainer, isPlaying = isPlaying,
            )
            if (showLength) `in`.melo.presentation.components.TrackLength(song, googleSupportingColor(active))
            if (showMoreOptionsButton && !isSelectionMode) IconButton(onClick = onMoreOptionsClick) {
                Icon(MeloIcons.MoreVert, stringResource(R.string.common_more_options_for, song.title), tint = googleSupportingColor(active))
            }
        }
    }
}
