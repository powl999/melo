/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.presentation.components.LocalCompactLists
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.subcomps.LocalTrackQuality
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SourceBadge
import `in`.melo.presentation.components.TrackDownloadIndicator
import `in`.melo.presentation.components.TrackSwipeBox
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.BrutalTokens

/** A cover, or hatching with [icon] where there is none or it did not load. */
@Composable
fun BrutalCover(
    model: Any?,
    modifier: Modifier = Modifier,
    icon: ImageVector = MeloIcons.MusicNote,
    description: String? = null,
    /** How large it is drawn, so no more than that is decoded. */
    size: Dp? = null,
    circle: Boolean = false,
    iconSize: Dp = 22.dp,
    /** Which part of the picture stays where it is cropped. */
    alignment: Alignment = Alignment.Center,
) {
    var failed by remember(model) { mutableStateOf(false) }
    val shaped = if (circle) modifier.clip(CircleShape) else modifier
    if (model == null || (model as? String)?.isBlank() == true || failed) {
        Box(
            shaped.hatched().then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, Modifier.size(iconSize), Brutal.ink) }
        return
    }
    val px = with(LocalDensity.current) { (size ?: 200.dp).roundToPx() }
    SmartImage(
        model = model, contentDescription = description, modifier = shaped, targetSize = coil.size.Size(px, px),
        placeHolderBackgroundColor = Brutal.sunk,
        alignment = alignment, onError = { failed = true },
    )
}

/** The bars over the cover of what is playing. */
@Composable
fun BoxScope.PlayingOverCover(playing: Boolean) {
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.62f)), contentAlignment = Alignment.Center) {
        BrutalBars(playing, Modifier.size(26.dp, 22.dp), `in`.melo.ui.theme.BrutalPalette.Yellow)
    }
}

private val NumberWidth = 46.dp

/** A song's place in a list that is counted, before its cover. */
@Composable
fun RowNumber(text: String, modifier: Modifier = Modifier) {
    Box(modifier.width(NumberWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

/**
 * A song in a list. The one playing is yellow with bars over its cover; while songs are being
 * picked every row ends in a box to tick, and the row itself stays plain.
 */
@Composable
internal fun BrutalSongRow(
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
    val height = if (compact) BrutalRowCompactHeight else BrutalRowHeight
    if (isLoading) {
        BrutalRowSkeleton(1, modifier, height)
        return
    }
    TrackSwipeBox(song, BrutalTokens.shape(0.dp), modifier, enabled = swipeEnabled && !isSelectionMode, onRemove = onSwipeRemove) {
        BrutalRow(
            active = isCurrentSong,
            chosen = isSelected.takeIf { isSelectionMode },
            onClick = if (isSelectionMode) onLongPress else onClick,
            onLongClick = onLongPress,
            minHeight = height,
            endPadding = if (isSelectionMode) 14.dp else 0.dp,
            leadWidth = (if (trackNumber != null) NumberWidth else 0.dp) + if (showAlbumArt) height - BrutalTokens.Border else 0.dp,
            lead = {
                if (trackNumber != null) RowNumber(trackNumber.toString())
                if (showAlbumArt) RowLead(height - BrutalTokens.Border) {
                    BrutalCover(song.albumArtUriString, Modifier.fillMaxSize(), size = height)
                    if (isCurrentSong) PlayingOverCover(isPlaying)
                }
            },
        ) {
            Column(Modifier.weight(1f)) {
                val title = MaterialTheme.typography.run { if (compact) titleSmall else titleMedium }
                if (isCurrentSong && !isSelectionMode) AutoScrollingText(
                    text = song.title, style = title, gradientEdgeColor = Color.Black, gradientWidth = 1.dp, canScroll = isPlaying,
                )
                else Text(song.title, style = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val quiet = LocalBrutalFill.current.second()
                    if (showSourceBadge && LocalSourceBadges.current) SourceBadge(song.source, Modifier.padding(end = 8.dp), quiet)
                    if (tag != null) BrutalTag(tag, Modifier.padding(end = 8.dp))
                    TrackDownloadIndicator(song.id, song.title)
                    val under = supportingText ?: listOfNotNull(song.displayArtist, LocalTrackQuality.current(song)).filter { it.isNotBlank() }.joinToString(" · ")
                    if (under.isNotBlank()) Text(
                        under,
                        style = MaterialTheme.typography.bodySmall, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // With no cover to carry them, the bars stand at the end.
            if (isCurrentSong && !showAlbumArt) BrutalBars(isPlaying)
            if (showLength) `in`.melo.presentation.components.TrackLength(song, LocalBrutalFill.current.second())
            if (isSelectionMode) BrutalCheck(isSelected, number = selectionIndex?.takeIf { it >= 0 })
            else if (showMoreOptionsButton) BareKey(MeloIcons.MoreVert, stringResource(R.string.common_more_options_for, song.title), onMoreOptionsClick)
        }
    }
}

/** Anything else with a picture, a name and a line under it: an album, an artist, a playlist, a show. */
@Composable
internal fun BrutalArtworkRow(
    title: String,
    subtitle: String,
    image: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** An artist's picture. */
    round: Boolean = false,
    loading: Boolean = false,
    /** Given while items are being picked: whether this one is. */
    picked: Boolean? = null,
    selectionIndex: Int? = null,
    icon: ImageVector = if (round) MeloIcons.Person else MeloIcons.MusicNote,
    /** Beside the name: a folder, or where the item comes from. */
    badge: (@Composable () -> Unit)? = null,
    subtitleLines: Int = 1,
    /** Before the second line, such as a tick. */
    mark: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val compact = LocalCompactLists.current
    val height = if (compact) BrutalRowCompactHeight else BrutalRowHeight
    if (loading) {
        BrutalRowSkeleton(1, modifier, height)
        return
    }
    BrutalRow(
        modifier, chosen = picked, onClick = onClick, onLongClick = onLongClick, minHeight = height,
        endPadding = if (picked != null || trailing == null) 14.dp else 0.dp,
        leadWidth = height - BrutalTokens.Border,
        lead = {
            RowLead(height - BrutalTokens.Border) {
                BrutalCover(
                    image, if (round) Modifier.size(height - 14.dp).border(BrutalTokens.Border, Brutal.ink, CircleShape) else Modifier.fillMaxSize(),
                    icon, size = height, circle = round,
                )
            }
        },
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.run { if (compact) titleSmall else titleMedium },
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                badge?.invoke()
            }
            if (subtitle.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                mark?.invoke()
                Text(
                    subtitle, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(),
                    maxLines = subtitleLines, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (picked != null) BrutalCheck(picked, number = selectionIndex) else trailing?.invoke()
    }
}

/** An icon button with no line of its own, at the end of a row. It inverts while it is held. */
@Composable
fun BareKey(
    icon: ImageVector,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = BareKey(onClick, modifier, enabled) { Icon(icon, description, Modifier.size(22.dp)) }

@Composable
fun BareKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val ink = LocalContentColor.current
    val under = LocalBrutalFill.current.pressed().content
    Box(
        modifier
            .defaultMinSize(Brutal.Target, Brutal.Target)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (held && enabled) Modifier.background(ink) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (held && enabled) under else if (enabled) ink else ink.copy(alpha = `in`.melo.ui.theme.MeloAlpha.Disabled),
            content = content,
        )
    }
}

/** A small framed word in a row: "Video", a count. */
@Composable
fun BrutalTag(text: String, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    Text(
        text, modifier.framed(color = ink).padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1,
    )
}
