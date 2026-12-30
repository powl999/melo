/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import `in`.melo.R
import `in`.melo.presentation.components.BufferingGlyph
import `in`.melo.presentation.components.QueueDeck
import `in`.melo.presentation.components.player.LocalHostHoldsControls
import `in`.melo.presentation.components.player.MorphPart
import `in`.melo.presentation.components.player.lyricsMorphPlayer
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens

/*
 * The full player as one column of blocks: the cover, the song's name, artist and keys, the line
 * being sung, the seek bar, then previous, play and next over shuffle, repeat and like.
 */

private val PlayKeys = 84.dp
private val PlayKeysShort = 64.dp
private val ToggleRow = 54.dp
private val CoverFloor = 200.dp

/** How much of the player a window has room for. */
internal data class PlayerFit(val transport: Dp = PlayKeys, val sungLine: Boolean = true, val twoLines: Boolean = true)

internal val LocalPlayerFit = compositionLocalOf { PlayerFit() }

/**
 * What an upright player [free] tall, less its bars, gives up once the cover is down to its
 * smallest: first the play keys' height, then the line being sung. [fontScale] is the text size.
 */
internal fun playerFit(free: Dp, fontScale: Float): PlayerFit {
    val names = 45.dp * fontScale + maxOf(54.dp, 28.dp * fontScale)
    val sung = maxOf(34.dp, 28.dp * fontScale)
    val rest = free - CoverFloor - names - 96.dp - ToggleRow
    return when {
        rest >= PlayKeys + sung -> PlayerFit()
        rest >= PlayKeysShort + sung -> PlayerFit(PlayKeysShort)
        else -> PlayerFit(PlayKeysShort, sungLine = false, twoLines = free > 460.dp)
    }
}

/** The upright player. The deck takes the height it needs and the cover the rest, up to a square. */
@Composable
internal fun BrutalPlayerColumn(
    bars: PaddingValues,
    /** The cover runs from edge to edge under the status bar; otherwise it is a framed print under the bar. */
    fullCover: Boolean,
    cover: @Composable (Modifier) -> Unit,
    names: @Composable () -> Unit,
    sungLine: @Composable () -> Unit,
    seek: @Composable () -> Unit,
    controls: @Composable () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val top = if (fullCover) status else bars.calculateTopPadding()
    val bottom = bars.calculateBottomPadding()
    val fit = playerFit(maxHeight - top - bottom, LocalDensity.current.fontScale)
    CompositionLocalProvider(LocalPlayerFit provides fit) {
        Layout(
            contents = listOf(
                { Box(propagateMinConstraints = true) { cover(Modifier) } },
                { Box { names() } },
                { Box { if (fit.sungLine) sungLine() } },
                { Box { seek() } },
                { Box { controls() } },
            ),
            modifier = Modifier.fillMaxSize(),
        ) { (coverPart, namePart, sungPart, seekPart, controlPart), constraints ->
            val width = constraints.maxWidth
            val row = Constraints(minWidth = width, maxWidth = width)
            val name = namePart.single().measure(row)
            val sung = sungPart.single().measure(row)
            val track = seekPart.single().measure(row)
            val keys = controlPart.single().measure(row)
            val deck = name.height + sung.height + track.height + keys.height
            val room = (constraints.maxHeight - top.roundToPx() - bottom.roundToPx() - deck).coerceAtLeast(0)
            val coverWidth = if (fullCover) width else minOf(width - Brutal.Edge.roundToPx() * 2, room).coerceAtLeast(0)
            val coverHeight = minOf(coverWidth, room)
            val art = coverPart.single().measure(Constraints.fixed(coverWidth, coverHeight))
            val spare = room - coverHeight
            // What a tall window has over is shared between the cover's foot and the seek bar.
            val above = if (fullCover) 0 else spare / 3
            val underCover = (spare - above) / 2
            layout(width, constraints.maxHeight) {
                var y = top.roundToPx() + above
                art.place((width - coverWidth) / 2, y)
                y += coverHeight + underCover
                name.place(0, y)
                y += name.height
                sung.place(0, y)
                y = constraints.maxHeight - bottom.roundToPx() - keys.height - track.height
                track.place(0, y)
                keys.place(0, y + track.height)
            }
        }
    }
}

/** The player on a phone on its side: the cover from edge to edge at the start, everything else beside it. */
@Composable
internal fun BrutalPlayerSideways(
    cover: @Composable (Modifier) -> Unit,
    keys: @Composable () -> Unit,
    names: @Composable () -> Unit,
    sungLine: @Composable () -> Unit,
    seek: @Composable () -> Unit,
    controls: @Composable () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val coverWidth = minOf(maxHeight, maxWidth / 2)
    val free = maxHeight - safe.calculateTopPadding() - safe.calculateBottomPadding()
    val fit = PlayerFit(transport = if (free < 330.dp) PlayKeysShort else 72.dp, sungLine = maxHeight >= 390.dp, twoLines = maxHeight >= 440.dp)
    CompositionLocalProvider(LocalPlayerFit provides fit) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(coverWidth).fillMaxHeight()) {
                cover(Modifier.fillMaxSize())
                keys()
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(
                    top = safe.calculateTopPadding(), bottom = safe.calculateBottomPadding(),
                    end = safe.calculateEndPadding(LocalLayoutDirection.current),
                ),
                verticalArrangement = Arrangement.Center,
            ) {
                names()
                if (fit.sungLine) sungLine()
                seek()
                controls()
            }
        }
    }
}

/** The song's name across the whole width, then its artist with the song's keys beside. Both names open their pages. */
@Composable
internal fun BrutalPlayerNames(
    title: String,
    artist: String,
    onTitle: () -> Unit,
    onArtist: () -> Unit,
    onArtistHeld: () -> Unit,
    modifier: Modifier = Modifier,
    keys: @Composable RowScope.() -> Unit,
) = Column(modifier.fillMaxWidth().padding(start = Brutal.Edge, end = Brutal.Edge, top = 7.dp)) {
    StretchText(
        title, BrutalNames.Song,
        Modifier.lyricsMorphPlayer(MorphPart.TITLE).fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTitle),
        color = Brutal.ink, twoLines = LocalPlayerFit.current.twoLines,
    )
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            artist,
            Modifier.weight(1f).lyricsMorphPlayer(MorphPart.ARTIST)
                .combinedClickable(remember { MutableInteractionSource() }, indication = null, onLongClick = onArtistHeld, onClick = onArtist),
            color = Brutal.ink, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        BrutalKeys(content = keys)
    }
}

private class PlayerKey(val description: Int, val onClick: () -> Unit, val icon: @Composable () -> Unit)

@Composable
private fun playerKeys(
    inTogetherRoom: Boolean, onTogether: () -> Unit, onCast: () -> Unit, onQueue: (() -> Unit)?, onMenu: (() -> Unit)?,
): List<PlayerKey> = buildList {
    if (inTogetherRoom) add(PlayerKey(R.string.together_title, onTogether) { Icon(meloPainter(R.drawable.rounded_group_24), null) })
    add(PlayerKey(R.string.player_cd_cast, onCast) { Icon(meloPainter(R.drawable.rounded_cast_24), null) })
    if (onQueue != null) add(PlayerKey(R.string.player_cd_open_queue, onQueue) { Icon(meloPainter(R.drawable.rounded_queue_music_24), null) })
    if (onMenu != null) add(PlayerKey(R.string.player_cd_more_options, onMenu) { Icon(MeloIcons.MoreVert, null) })
}

@Composable
private fun collapseKey(icon: Int, description: Int, onCollapse: () -> Unit) =
    listOf(PlayerKey(description, onCollapse) { Icon(meloPainter(icon), null) })

/** The player's keys: in the corners of a cover that fills the width, or as two loose blocks over a framed one. */
@Composable
internal fun BrutalPlayerBar(
    overCover: Boolean,
    collapseIcon: Int,
    collapseDescription: Int,
    inTogetherRoom: Boolean,
    onCollapse: () -> Unit,
    onTogether: () -> Unit,
    onCast: () -> Unit,
    onQueue: () -> Unit,
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val first = collapseKey(collapseIcon, collapseDescription, onCollapse)
    val rest = playerKeys(inTogetherRoom, onTogether, onCast, onQueue, onMenu)
    Row(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).then(if (overCover) Modifier else Modifier.height(64.dp).padding(horizontal = Brutal.Edge)), verticalAlignment = Alignment.CenterVertically) {
        if (overCover) CornerKeys(first, atEnd = false, topLine = true) else BrutalKeys { first.forEach { PlayerIconKey(it) } }
        Spacer(Modifier.weight(1f))
        if (overCover) CornerKeys(rest, atEnd = true, topLine = true) else BrutalKeys { rest.forEach { PlayerIconKey(it) } }
    }
}

/** The keys in the corners of the cover on a phone on its side. Their ground runs on under the status bar and the cutout. */
@Composable
internal fun BrutalCoverKeys(
    collapseIcon: Int,
    collapseDescription: Int,
    onCollapse: () -> Unit,
    onCast: () -> Unit,
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val top = safe.calculateTopPadding()
    Row(modifier.fillMaxWidth()) {
        CornerKeys(
            collapseKey(collapseIcon, collapseDescription, onCollapse), atEnd = false, topLine = false,
            top = top, side = safe.calculateStartPadding(LocalLayoutDirection.current),
        )
        Spacer(Modifier.weight(1f))
        CornerKeys(playerKeys(false, {}, onCast, null, onMenu), atEnd = true, topLine = false, top = top)
    }
}

@Composable
private fun PlayerIconKey(key: PlayerKey, modifier: Modifier = Modifier) =
    BrutalKey(key.onClick, modifier, description = stringResource(key.description)) { Box(Modifier.size(22.dp), propagateMinConstraints = true) { key.icon() } }

@Composable
private fun CornerKeys(keys: List<PlayerKey>, atEnd: Boolean, topLine: Boolean, top: Dp = 0.dp, side: Dp = 0.dp) {
    val line = BrutalTokens.Border
    RuledRow(
        Modifier.background(Brutal.ink).padding(
            top = if (topLine) BrutalTokens.Heavy else 0.dp, bottom = line,
            start = if (atEnd) line else 0.dp, end = if (!atEnd) line else if (topLine) 0.dp else BrutalTokens.Heavy,
        ),
    ) {
        keys.forEach { key ->
            BrutalCell(
                Modifier.size(Brutal.Target + side, Brutal.Target + top), onClick = key.onClick, description = stringResource(key.description),
            ) { Box(Modifier.padding(start = side, top = top).size(22.dp), propagateMinConstraints = true) { key.icon() } }
        }
    }
}

/**
 * Previous, play and next as one block from edge to edge. Play stands in it as a loose yellow
 * key; in someone else's room the keys that are the host's are hatched, and still answer a tap.
 */
@Composable
internal fun BrutalTransport(
    showPause: Boolean,
    buffering: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = LocalPlayerFit.current.transport,
) {
    val hostOnly = LocalHostHoldsControls.current
    val iconSize = if (height < 72.dp) 28.dp else 34.dp
    RuledRow(modifier.fillMaxWidth().height(height).background(Brutal.ink).padding(top = BrutalTokens.Heavy, bottom = BrutalTokens.Border)) {
        SkipKey(MeloIcons.SkipPrevious, R.string.melo_previous, onPrevious, hostOnly, iconSize)
        Box(Modifier.weight(1.7f).fillMaxHeight().background(Brutal.cell).absolutePadding(left = 7.dp, top = 7.dp, right = 11.dp, bottom = 11.dp)) {
            val source = remember { MutableInteractionSource() }
            val label = stringResource(if (buffering) R.string.melo_preparing else if (showPause) R.string.melo_pause else R.string.common_play)
            Box(
                Modifier.fillMaxSize().looseBlock(BrutalPalette.Yellow, source = source)
                    .clickable(source, indication = null, role = Role.Button, onClick = onPlayPause)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides BrutalPalette.Ink) {
                    BufferingGlyph(buffering, BrutalPalette.Ink, ringSize = iconSize + 14.dp, strokeWidth = 4.dp) {
                        Icon(if (showPause) MeloIcons.Pause else MeloIcons.PlayArrow, null, Modifier.size(iconSize + 10.dp))
                    }
                }
            }
        }
        SkipKey(MeloIcons.SkipNext, R.string.melo_next, onNext, hostOnly, iconSize)
    }
}

@Composable
private fun RowScope.SkipKey(icon: ImageVector, description: Int, onClick: () -> Unit, hostOnly: Boolean, size: Dp) = BrutalCell(
    Modifier.weight(1f).fillMaxHeight(), onClick = onClick, description = stringResource(description), hatched = hostOnly,
) { Icon(icon, null, Modifier.size(size)) }

/** One key of a row of toggles: turned over, with a mark under its icon, while it is on. */
@Composable
internal fun RowScope.BrutalToggle(
    on: Boolean,
    description: String,
    onClick: () -> Unit,
    hostOnly: Boolean = false,
    weight: Float = 1f,
    role: Role = Role.Checkbox,
    content: @Composable () -> Unit,
) = BrutalCell(
    Modifier.weight(weight).fillMaxHeight(), if (on) BrutalFill.CHOSEN else BrutalFill.CELL, onClick,
    role = role, chosen = on, description = description, hatched = hostOnly,
) {
    Box(Modifier.fillMaxSize().padding(bottom = 5.dp).chosenMark(on && !hostOnly, LocalContentColor.current), contentAlignment = Alignment.Center) { content() }
}

/** The ground of a row of toggles under the play keys: a thick line closes the block. */
@Composable
internal fun BrutalToggleRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    RuledRow(modifier.fillMaxWidth().height(ToggleRow).background(Brutal.ink).padding(bottom = BrutalTokens.Heavy), content = content)

/** Shuffle, repeat and like; while the queue is open, what shapes the queue: repeat, shuffle and autoplay. */
@Composable
internal fun BrutalPlayerToggles(
    shuffleOn: Boolean,
    shuffleBusy: Boolean,
    repeatMode: Int,
    liked: Boolean,
    autoplayOn: Boolean,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onLike: () -> Unit,
    onAutoplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val forQueue by remember { derivedStateOf { QueueDeck.shown >= 0.5f } }
    val hostOnly = LocalHostHoldsControls.current
    val icon = Modifier.size(24.dp)
    val shuffle: @Composable RowScope.() -> Unit = {
        BrutalToggle(shuffleOn, stringResource(R.string.queue_cd_toggle_shuffle_action), { if (!shuffleBusy) onShuffle() }, hostOnly) {
            Icon(meloPainter(R.drawable.rounded_shuffle_24), null, icon)
        }
    }
    val repeat: @Composable RowScope.() -> Unit = {
        BrutalToggle(repeatMode != Player.REPEAT_MODE_OFF, stringResource(R.string.queue_cd_toggle_repeat_action), onRepeat, hostOnly) {
            Icon(meloPainter(if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.rounded_repeat_one_24 else R.drawable.rounded_repeat_24), null, icon)
        }
    }
    BrutalToggleRow(modifier) {
        if (forQueue) {
            repeat()
            shuffle()
            BrutalToggle(autoplayOn, stringResource(R.string.queue_autoplay_title), onAutoplay, hostOnly) { Icon(MeloIcons.Infinity, null, icon) }
        } else {
            shuffle()
            repeat()
            BrutalToggle(liked, stringResource(if (liked) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites), onLike) {
                Icon(meloPainter(if (liked) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24), null, icon)
            }
        }
    }
}

/** A small framed label that can be tapped, such as the stream's quality between the times. */
@Composable
internal fun BrutalLabel(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, leading: (@Composable () -> Unit)? = null) = Row(
    modifier
        .then(if (onClick == null) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick))
        .background(Brutal.cell).framed().padding(horizontal = 7.dp, vertical = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    CompositionLocalProvider(LocalContentColor provides Brutal.ink) {
        leading?.invoke()
        Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Under the seek bar: the times at its ends, and between them [label] with the stream's details under it. */
@Composable
internal fun BrutalTimes(position: String, duration: String, modifier: Modifier = Modifier, label: @Composable () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = Brutal.Target).padding(top = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    val style = MaterialTheme.typography.labelMedium
    Text(position, Modifier.padding(top = 2.dp), color = Brutal.ink, style = style)
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { label() }
    Text(duration, Modifier.padding(top = 2.dp), color = Brutal.ink, style = style)
}

/** The strip the line being sung stands in, over the seek bar. */
@Composable
internal fun BrutalSungStrip(shown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) = Box(
    modifier.fillMaxWidth().heightIn(min = 34.dp)
        .then(if (shown) Modifier.background(Brutal.cell).ruleAbove().ruleBelow() else Modifier)
        .padding(horizontal = Brutal.Edge, vertical = BrutalTokens.Border),
    contentAlignment = Alignment.CenterStart,
) { CompositionLocalProvider(LocalContentColor provides Brutal.ink) { content() } }
