/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.components.LocalRowPlace
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.subcomps.PlayingEqIcon
import `in`.melo.presentation.icons.MeloIcons

/** The song the queue belongs to, on the player's own colour: back to the player, like and options. */
@Composable
internal fun GoogleQueueNowPlaying(
    song: Song,
    liked: Boolean,
    onBackToPlayer: () -> Unit,
    onLike: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
) = CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(GoogleTokens.Cover)
                .clickable(onClickLabel = stringResource(R.string.lyrics_return_to_player), role = Role.Button, onClick = onBackToPlayer),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmartImage(song.albumArtUriString, contentDescription = null, shape = GoogleTokens.Cover, modifier = Modifier.size(GoogleTokens.RowCover))
            GooglePlainText(song.title, song.displayArtist, Modifier.weight(1f))
        }
        IconButton(onLike) {
            Icon(
                if (liked) MeloIcons.Favorite else MeloIcons.FavoriteBorder,
                stringResource(if (liked) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites),
            )
        }
        IconButton(onOptions) { Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options)) }
    }
}

/** The queue panel's own bar. Its title finds the playing song in the list. */
@Composable
internal fun GoogleQueueBar(
    canRefresh: Boolean,
    refreshing: Boolean,
    timerOn: Boolean,
    onLocate: () -> Unit,
    onRefresh: () -> Unit,
    onTimer: () -> Unit,
    speed: Int,
    onSpeed: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f).heightIn(min = GoogleTokens.Target).clip(GoogleTokens.Cover).clickable(role = Role.Button, onClick = onLocate),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(stringResource(R.string.queue_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
        }
        if (canRefresh) {
            val label = stringResource(R.string.queue_cd_refresh_recommendations)
            IconButton(onRefresh, Modifier.semantics { contentDescription = label }, enabled = !refreshing) {
                if (refreshing) MeloSpinner(Modifier.size(20.dp)) else Icon(MeloIcons.Refresh, null, tint = scheme.onSurfaceVariant)
            }
        }
        if (speed != `in`.melo.data.preferences.SPEED_NORMAL) `in`.melo.presentation.components.SpeedPill(speed, onSpeed)
        IconButton(
            onTimer,
            colors = if (timerOn) IconButtonDefaults.iconButtonColors(scheme.primary, scheme.onPrimary)
            else IconButtonDefaults.iconButtonColors(contentColor = scheme.onSurfaceVariant),
        ) { Icon(MeloIcons.Timer, stringResource(R.string.queue_cd_sleep_timer_action)) }
        IconButton(onClear) { Icon(MeloIcons.ClearAll, stringResource(R.string.queue_action_clear_queue), tint = scheme.onSurfaceVariant) }
    }
}

/** A song in the queue. [gestures] takes the swipe that removes it, over everything but the handle. */
@Composable
internal fun GoogleQueueRow(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    dragHandle: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    gestures: Modifier = Modifier,
) {
    GoogleRow(
        modifier = modifier,
        active = isCurrentSong || isDragging,
        onClick = { if (enabled) onClick() },
    ) {
        Row(
            Modifier.weight(1f).then(gestures),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(GoogleTokens.RowCover)) {
                SmartImage(song.albumArtUriString, contentDescription = null, shape = GoogleTokens.Cover, modifier = Modifier.fillMaxSize())
                if (isCurrentSong) Box(
                    Modifier.fillMaxSize().clip(GoogleTokens.Cover).background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) { PlayingEqIcon(Modifier.size(width = 18.dp, height = 16.dp), color = Color.White, isPlaying = isPlaying) }
            }
            GoogleRowText(song.title, song.displayArtist, active = isCurrentSong || isDragging)
        }
        Row {
            IconButton(onMore) {
                Icon(MeloIcons.MoreVert, stringResource(R.string.queue_more_options_for_song, song.title), tint = googleSupportingColor(isCurrentSong || isDragging))
            }
            dragHandle?.invoke()
        }
    }
}

/** A title and its second line in the colour around them, for a header on a coloured page. */
@Composable
internal fun GooglePlainText(title: String, supporting: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (supporting.isNotBlank()) Text(supporting, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A queue row's place in its group, [gap] apart from the group above; other themes draw it as it is. */
@Composable
internal fun GoogleQueueSlot(place: `in`.melo.sharedui.components.SegmentPlace?, gap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    if (place == null || !`in`.melo.ui.theme.isMaterialDesign()) {
        content()
        return
    }
    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = gap + `in`.melo.sharedui.components.SEGMENT_ROW_GAP / 2, bottom = `in`.melo.sharedui.components.SEGMENT_ROW_GAP / 2)) {
        CompositionLocalProvider(LocalRowPlace provides place, content = content)
    }
}
