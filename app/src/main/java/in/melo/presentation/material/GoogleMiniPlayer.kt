/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.presentation.components.BufferingGlyph
import `in`.melo.presentation.components.LocalMaterialTheme
import `in`.melo.presentation.components.MiniPlayerCover
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.Haptic
import `in`.melo.presentation.utils.rememberHaptics

/**
 * The bar above the tabs in the song's own container colour, which the player opens out of:
 * the cover, the song, and previous, play and next, with play the one filled button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoogleMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isCastConnecting: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    canScroll: Boolean = true,
    coverMix: Boolean = false,
) {
    val scheme = LocalMaterialTheme.current
    val rhythm = rememberHaptics()
    val enabled = !isCastConnecting
    MaterialTheme(colorScheme = scheme) {
        val ink = scheme.onPrimaryContainer
        val plain = IconButtonDefaults.iconButtonColors(contentColor = ink)
        Row(
            modifier.fillMaxWidth().height(MiniPlayerHeight).padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniPlayerCover(song, coverMix, isCastConnecting, ink)
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                AutoScrollingText(
                    text = if (isCastConnecting) stringResource(R.string.mini_player_connecting_device) else song.title,
                    style = MaterialTheme.typography.titleSmall.copy(color = ink),
                    gradientEdgeColor = scheme.primaryContainer,
                    canScroll = canScroll,
                )
                AutoScrollingText(
                    text = song.displayArtist,
                    style = MaterialTheme.typography.bodySmall.copy(color = ink),
                    gradientEdgeColor = scheme.primaryContainer,
                    canScroll = canScroll,
                )
            }
            IconButton(onClick = { rhythm.play(Haptic.SkipPrevious); onPrevious() }, enabled = enabled, colors = plain) {
                Icon(MeloIcons.SkipPrevious, stringResource(R.string.melo_previous))
            }
            FilledIconButton(
                onClick = { rhythm.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() },
                enabled = enabled,
                modifier = Modifier.size(48.dp),
                // A soft square while it plays, a circle when it waits.
                shapes = IconButtonShapes(RoundedCornerShape(if (isPlaying) 16.dp else 24.dp), GoogleTokens.Cover),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
            ) {
                BufferingGlyph(
                    buffering = isBuffering,
                    color = scheme.onPrimary,
                    ringSize = 36.dp,
                    strokeWidth = 2.dp,
                    bufferingDescription = stringResource(R.string.melo_preparing),
                ) {
                    Icon(
                        if (isPlaying) MeloIcons.Pause else MeloIcons.PlayArrow,
                        if (isBuffering) null else stringResource(if (isPlaying) R.string.melo_pause else R.string.common_play),
                        Modifier.size(28.dp),
                    )
                }
            }
            IconButton(onClick = { rhythm.play(Haptic.SkipNext); onNext() }, enabled = enabled, colors = plain) {
                Icon(MeloIcons.SkipNext, stringResource(R.string.melo_next))
            }
        }
    }
}
