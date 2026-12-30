/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import `in`.melo.R
import `in`.melo.presentation.components.MaterialLoadingIndicator
import `in`.melo.presentation.components.QueueDeck
import `in`.melo.presentation.components.player.HOST_ONLY_ALPHA
import `in`.melo.presentation.components.player.LocalHostHoldsControls
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter

/** The widest the player's button rows grow: past this a phone's controls would drift apart. */
private val ControlsMaxWidth = 440.dp

/**
 * Previous, play and next as Material's button group: the pressed one widens and its neighbours
 * give way. Play is the page's one filled button, a soft block while it plays and a pill when paused.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoogleTransport(
    showPause: Boolean,
    buffering: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 80.dp,
) {
    val controls = googlePlayerControls()
    val quiet = IconButtonDefaults.filledIconButtonColors(containerColor = controls.container, contentColor = controls.content)
    val filled = IconButtonDefaults.filledIconButtonColors(containerColor = controls.activeContainer, contentColor = controls.activeContent)
    val skipAlpha = if (LocalHostHoldsControls.current) HOST_ONLY_ALPHA else 1f
    val pressed = GoogleTokens.Tile
    val sources = remember { List(3) { MutableInteractionSource() } }
    val preparing = stringResource(R.string.melo_preparing)
    val iconSize = if (height < 72.dp) 28.dp else 32.dp
    ButtonGroup(
        overflowIndicator = {},
        modifier = modifier.widthIn(max = ControlsMaxWidth).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        customItem(
            buttonGroupContent = {
                FilledIconButton(
                    onClick = onPrevious, interactionSource = sources[0], colors = quiet,
                    shapes = IconButtonShapes(GoogleTokens.Round, pressed),
                    modifier = Modifier.weight(1f).height(height).animateWidth(sources[0]).graphicsLayer { alpha = skipAlpha },
                ) { Icon(MeloIcons.SkipPrevious, stringResource(R.string.melo_previous), Modifier.size(iconSize)) }
            },
            menuContent = {},
        )
        customItem(
            buttonGroupContent = {
                FilledIconButton(
                    onClick = onPlayPause, interactionSource = sources[1], colors = filled,
                    shapes = IconButtonShapes(if (showPause) GoogleTokens.Large else RoundedCornerShape(height / 2), pressed),
                    modifier = Modifier.weight(1.7f).height(height).animateWidth(sources[1]),
                ) {
                    if (buffering) MaterialLoadingIndicator(Modifier.size(44.dp).semantics { contentDescription = preparing })
                    else Icon(
                        if (showPause) MeloIcons.Pause else MeloIcons.PlayArrow,
                        stringResource(if (showPause) R.string.melo_pause else R.string.common_play),
                        Modifier.size(iconSize + 4.dp),
                    )
                }
            },
            menuContent = {},
        )
        customItem(
            buttonGroupContent = {
                FilledIconButton(
                    onClick = onNext, interactionSource = sources[2], colors = quiet,
                    shapes = IconButtonShapes(GoogleTokens.Round, pressed),
                    modifier = Modifier.weight(1f).height(height).animateWidth(sources[2]).graphicsLayer { alpha = skipAlpha },
                ) { Icon(MeloIcons.SkipNext, stringResource(R.string.melo_next), Modifier.size(iconSize)) }
            },
            menuContent = {},
        )
    }
}

/**
 * Shuffle, repeat and like as connected toggles. While the queue is open they become what shapes
 * the queue: repeat, shuffle and autoplay.
 */
@Composable
internal fun GooglePlayerToggles(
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
    val queueOpen by remember { derivedStateOf { QueueDeck.shown >= 0.5f } }
    val hostOnly = if (LocalHostHoldsControls.current) Modifier.graphicsLayer { alpha = HOST_ONLY_ALPHA } else Modifier
    val shuffle = GoogleGroupItem(shuffleOn, !shuffleBusy, stringResource(R.string.queue_cd_toggle_shuffle_action), hostOnly, onShuffle) {
        Icon(meloPainter(R.drawable.rounded_shuffle_24), null)
    }
    val repeat = GoogleGroupItem(repeatMode != Player.REPEAT_MODE_OFF, true, stringResource(R.string.queue_cd_toggle_repeat_action), hostOnly, onRepeat) {
        Icon(meloPainter(if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.rounded_repeat_one_24 else R.drawable.rounded_repeat_24), null)
    }
    val like = GoogleGroupItem(liked, true, stringResource(if (liked) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites), onClick = onLike) {
        Icon(meloPainter(if (liked) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24), null)
    }
    val autoplay = GoogleGroupItem(autoplayOn, true, stringResource(R.string.queue_autoplay_title), hostOnly, onAutoplay) {
        Icon(MeloIcons.Infinity, null)
    }
    Crossfade(queueOpen, modifier.widthIn(max = ControlsMaxWidth).fillMaxWidth(), googleEffectsSpec(), label = "playerToggles") { forQueue ->
        GoogleButtonRow(
            items = if (forQueue) listOf(repeat, shuffle, autoplay) else listOf(shuffle, repeat, like),
            modifier = Modifier.fillMaxWidth(),
            colors = googlePlayerControls(),
            itemRole = Role.Checkbox,
        )
    }
}

/** The player's bar: fold it away, then the room, cast and queue, and the song's options. */
@Composable
internal fun GooglePlayerBar(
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
    Row(
        modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).height(64.dp).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GooglePlayerButton(collapseIcon, collapseDescription, onCollapse)
        Spacer(Modifier.weight(1f))
        if (inTogetherRoom) GoogleIconButton(onTogether, colors = googlePlayerControls(), active = true) {
            Icon(meloPainter(R.drawable.rounded_group_24), stringResource(R.string.together_title))
        }
        GoogleButtonRow(
            items = listOf(
                GoogleGroupItem(description = stringResource(R.string.player_cd_cast), onClick = onCast) { Icon(meloPainter(R.drawable.rounded_cast_24), null) },
                GoogleGroupItem(description = stringResource(R.string.player_cd_open_queue), onClick = onQueue) { Icon(meloPainter(R.drawable.rounded_queue_music_24), null) },
            ),
            colors = googlePlayerControls(),
            itemWeight = null,
            contentPadding = PaddingValues(horizontal = 14.dp),
        )
        if (onMenu != null) GoogleMenuButton(onMenu)
    }
}

/** The buttons over the cover when the phone is on its side and there is no bar. */
@Composable
internal fun GoogleCoverChrome(
    collapseIcon: Int,
    collapseDescription: Int,
    onCollapse: () -> Unit,
    onCast: () -> Unit,
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        GooglePlayerButton(collapseIcon, collapseDescription, onCollapse)
        Spacer(Modifier.weight(1f))
        GooglePlayerButton(R.drawable.rounded_cast_24, R.string.player_cd_cast, onCast)
        if (onMenu != null) GoogleMenuButton(onMenu)
    }
}

/** A round button straight on the player's page, or solid over its cover. */
@Composable
internal fun GooglePlayerButton(icon: Int, description: Int, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = GoogleTokens.BarButton) =
    GoogleIconButton(onClick, modifier, googlePlayerControls(), size = size) { Icon(meloPainter(icon), stringResource(description)) }

@Composable
private fun GoogleMenuButton(onClick: () -> Unit) =
    GoogleIconButton(onClick, colors = googlePlayerControls()) { Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options)) }
