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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.brutalShadow

/** A song across the top of its queue or its lyrics: its cover, its name and artist, and [keys]. Tapping the song goes back to the player. */
@Composable
internal fun BrutalSongHeader(
    onBackToPlayer: () -> Unit,
    cover: @Composable () -> Unit,
    names: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    keys: @Composable RowScope.() -> Unit,
) = Row(modifier.fillMaxWidth().background(Brutal.page).ruleBelow(BrutalTokens.Heavy).padding(bottom = BrutalTokens.Heavy), verticalAlignment = Alignment.CenterVertically) {
    CompositionLocalProvider(LocalContentColor provides Brutal.ink) {
        Row(
            Modifier.weight(1f).clickable(
                remember { MutableInteractionSource() }, indication = null,
                onClickLabel = stringResource(R.string.lyrics_return_to_player), role = Role.Button, onClick = onBackToPlayer,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.ruleAfter().size(HeaderCover + BrutalTokens.Border, HeaderCover).padding(end = BrutalTokens.Border)) { cover() }
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)) { names() }
        }
        BrutalKeys(Modifier.padding(end = 12.dp), keys)
    }
}

internal val HeaderCover = 57.dp

@Composable
internal fun BrutalQueueNowPlaying(
    song: Song,
    liked: Boolean,
    onBackToPlayer: () -> Unit,
    onLike: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
) = BrutalSongHeader(
    onBackToPlayer,
    cover = { BrutalCover(song.albumArtUriString, Modifier.fillMaxSize(), size = HeaderCover) },
    names = {
        StretchText(song.title, BrutalNames.Header, Modifier.fillMaxWidth(), Brutal.ink)
        Text(song.displayArtist, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    },
    modifier = modifier,
) { SongKeys(liked, onLike, onOptions) }

@Composable
private fun SongKeys(liked: Boolean, onLike: () -> Unit, onOptions: () -> Unit) {
    BrutalIconKey(
        if (liked) MeloIcons.Favorite else MeloIcons.FavoriteBorder,
        stringResource(if (liked) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites), onLike,
    )
    BrutalIconKey(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options), onOptions)
}

/** The queue's name, which finds the playing song in the list, and what can be done to the whole of it. */
@Composable
internal fun BrutalQueueBar(onLocate: () -> Unit, modifier: Modifier = Modifier, keys: (@Composable () -> Unit)? = null) = Row(
    modifier.fillMaxWidth().background(Brutal.cell).ruleBelow().heightIn(min = 64.dp).padding(start = Brutal.Edge, end = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Box(
        Modifier.weight(1f).heightIn(min = Brutal.Target)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onLocate),
        contentAlignment = Alignment.CenterStart,
    ) { StretchText(stringResource(R.string.queue_title), BrutalNames.Large, Modifier.fillMaxWidth(), Brutal.ink, heading = true) }
    keys?.invoke()
}

@Composable
internal fun BrutalQueueTools(
    canRefresh: Boolean,
    refreshing: Boolean,
    timerOn: Boolean,
    onRefresh: () -> Unit,
    onTimer: () -> Unit,
    speed: Int,
    onSpeed: () -> Unit,
    onClear: () -> Unit,
) = BrutalKeys {
    if (canRefresh) BrutalKey(onRefresh, enabled = !refreshing, description = stringResource(R.string.queue_cd_refresh_recommendations)) {
        if (refreshing) BrutalSpinner(Modifier.size(20.dp)) else Icon(MeloIcons.Refresh, null, Modifier.size(22.dp))
    }
    if (speed != `in`.melo.data.preferences.SPEED_NORMAL) BrutalKey(
        onSpeed, Modifier.width(56.dp), fill = BrutalFill.CHOSEN,
        description = stringResource(R.string.queue_cd_speed, `in`.melo.data.preferences.speedNumber(speed, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])),
    ) { NarrowingText(`in`.melo.presentation.components.speedLabel(speed), MaterialTheme.typography.titleSmall, Modifier.padding(horizontal = 2.dp), twoLines = false) }
    BrutalIconKey(
        MeloIcons.Timer, stringResource(R.string.queue_cd_sleep_timer_action), onTimer,
        fill = if (timerOn) BrutalFill.CHOSEN else BrutalFill.CELL, chosen = timerOn,
    )
    BrutalIconKey(MeloIcons.ClearAll, stringResource(R.string.queue_action_clear_queue), onClear)
}

/** Beside the queue on a phone on its side: the playing song and everything that is over the list upright. */
@Composable
internal fun BrutalQueueSide(
    song: Song?,
    liked: Boolean,
    onBackToPlayer: () -> Unit,
    onLike: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
    tools: @Composable () -> Unit,
) = Column(modifier.fillMaxHeight().padding(vertical = 12.dp, horizontal = Brutal.Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (song != null) Column(
        Modifier.weight(1f).fillMaxWidth().clickable(
            remember { MutableInteractionSource() }, indication = null,
            onClickLabel = stringResource(R.string.lyrics_return_to_player), role = Role.Button, onClick = onBackToPlayer,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BrutalCover(song.albumArtUriString, Modifier.weight(1f, fill = false).heightIn(max = 110.dp).aspectRatio(1f).framed(BrutalTokens.Heavy), size = 110.dp)
        StretchText(song.title, BrutalNames.Small, Modifier.fillMaxWidth(), Brutal.ink)
        Text(song.displayArtist, style = MaterialTheme.typography.titleSmall, color = Brutal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else Box(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        tools()
        if (song != null) BrutalKeys { SongKeys(liked, onLike, onOptions) }
    }
}

/**
 * A song in the queue, with its place in it. The playing one is yellow; what has [played] steps back.
 * [gestures] takes the swipe that removes it, over everything but the keys at the end.
 */
@Composable
internal fun BrutalQueueRow(
    song: Song,
    number: Int,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    played: Boolean,
    isDragging: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    dragHandle: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    gestures: Modifier = Modifier,
) {
    val coverWidth = BrutalRowHeight - BrutalTokens.Border
    BrutalRow(
        modifier = if (isDragging) modifier.brutalShadow(BrutalTokens.shape(0.dp), Brutal.shadow) else modifier,
        active = isCurrentSong,
        ruleOver = isDragging,
        onClick = { if (enabled) onClick() },
        leadWidth = QueueNumber + coverWidth,
        endPadding = 0.dp,
        lead = {
            Row(gestures) {
                Box(Modifier.fillMaxHeight().size(QueueNumber, BrutalRowHeight), contentAlignment = Alignment.Center) {
                    Text(number.toString(), style = MaterialTheme.typography.titleSmall, maxLines = 1, color = if (played) Brutal.second else LocalContentColor.current)
                }
                RowLead(coverWidth, Modifier.ruleBefore(Brutal.ink)) {
                    BrutalCover(song.albumArtUriString, Modifier.fillMaxSize().alpha(if (played) 0.62f else 1f), size = BrutalRowHeight)
                    if (isCurrentSong) PlayingOverCover(isPlaying)
                }
            }
        },
    ) {
        Column(Modifier.weight(1f).then(gestures)) {
            val title = MaterialTheme.typography.titleMedium
            if (isCurrentSong) AutoScrollingText(
                text = song.title, style = title, gradientEdgeColor = androidx.compose.ui.graphics.Color.Black, gradientWidth = 1.dp, canScroll = isPlaying,
            )
            else Text(song.title, style = title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (played) Brutal.second else LocalContentColor.current)
            Text(
                song.displayArtist, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Row {
            BareKey(MeloIcons.MoreVert, stringResource(R.string.queue_more_options_for_song, song.title), onMore)
            dragHandle?.invoke()
        }
    }
}

private val QueueNumber = 40.dp

/** Where autoplay's songs begin: its switch, then the styles there are to choose from, or a line on what it does. */
@Composable
internal fun BrutalQueueAutoplay(
    on: Boolean,
    onSwitch: () -> Unit,
    styles: List<BrutalChoice>,
    modifier: Modifier = Modifier,
) = Column(modifier.fillMaxWidth()) {
    val title = stringResource(R.string.queue_autoplay_title)
    BrutalGroupStrip(title) { BrutalSwitch(on, { onSwitch() }, Modifier.padding(end = 8.dp)) }
    if (styles.isNotEmpty()) BrutalStrip(styles, Modifier.ruleBelow())
    else Text(
        stringResource(R.string.queue_autoplay_description),
        Modifier.fillMaxWidth().background(Brutal.cell).ruleBelow().padding(horizontal = 14.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium, color = Brutal.second,
    )
}
