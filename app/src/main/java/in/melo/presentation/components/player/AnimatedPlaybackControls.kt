/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import `in`.melo.ui.glass.pressShade
import `in`.melo.ui.glass.pressSink
import `in`.melo.ui.glass.rememberPressDent
import `in`.melo.presentation.icons.MeloIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import `in`.melo.R
import `in`.melo.presentation.components.LocalMaterialTheme
import `in`.melo.presentation.components.MeloFilledIconButton
import `in`.melo.presentation.components.BufferingGlyph
import `in`.melo.ui.theme.brutalBox
import androidx.compose.foundation.clickable

/** Fixed controls preserve touch targets during rapid skips and respect reduced motion. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
/**
 * True while this phone listens in someone else's Melo Together room: skipping, seeking, shuffle and
 * repeat are the host's, so they are drawn faded.
 */
val LocalHostHoldsControls = androidx.compose.runtime.compositionLocalOf { false }

/** How faded a control only the host can use is drawn. */
internal const val HOST_ONLY_ALPHA = 0.38f

@Composable
fun AnimatedPlaybackControls(
    isPlayingProvider: () -> Boolean,
    isBufferingProvider: () -> Boolean = { false },
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 90.dp,
    colorPlayPause: Color = LocalMaterialTheme.current.primary,
    tintPlayPauseIcon: Color = LocalMaterialTheme.current.onPrimary,
    playPauseIconSize: Dp = 36.dp,
    iconSize: Dp = 32.dp,
) {
    val buffering = isBufferingProvider()
    val playing = isPlayingProvider() && !buffering
    val bufferingDescription = stringResource(R.string.melo_preparing)
    val haptics = `in`.melo.presentation.utils.rememberHaptics()
    fun feedback(haptic: `in`.melo.presentation.utils.Haptic, action: () -> Unit) {
        haptics.play(haptic)
        action()
    }
    val skipAlpha = if (LocalHostHoldsControls.current) HOST_ONLY_ALPHA else 1f
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleTransport(
            showPause = if (buffering) isPlayingProvider() else playing,
            buffering = buffering,
            onPrevious = { feedback(`in`.melo.presentation.utils.Haptic.SkipPrevious, onPrevious) },
            onPlayPause = { feedback(if (playing) `in`.melo.presentation.utils.Haptic.Pause else `in`.melo.presentation.utils.Haptic.Resume, onPlayPause) },
            onNext = { feedback(`in`.melo.presentation.utils.Haptic.SkipNext, onNext) },
            modifier = modifier,
            height = height.coerceIn(56.dp, 80.dp),
        )
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalTransport(
            showPause = if (buffering) isPlayingProvider() else playing,
            buffering = buffering,
            onPrevious = { feedback(`in`.melo.presentation.utils.Haptic.SkipPrevious, onPrevious) },
            onPlayPause = { feedback(if (playing) `in`.melo.presentation.utils.Haptic.Pause else `in`.melo.presentation.utils.Haptic.Resume, onPlayPause) },
            onNext = { feedback(`in`.melo.presentation.utils.Haptic.SkipNext, onNext) },
            modifier = modifier,
            height = height,
        )
        return
    }
    Row(modifier.fillMaxWidth().heightIn(min = height),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically) {
        val previousDent = rememberPressDent()
        `in`.melo.presentation.components.MeloRowIconButton(onClick = { feedback(`in`.melo.presentation.utils.Haptic.SkipPrevious, onPrevious) }, modifier = Modifier.size(64.dp).pressSink(previousDent).graphicsLayer { alpha = skipAlpha },
            interactionSource = previousDent.interactions) {
            Icon(MeloIcons.Rewind, stringResource(R.string.melo_previous),
                Modifier.size(iconSize), tint = LocalMaterialTheme.current.onSurface)
        }
        // Sinks under the finger and its light turns over, like a pushed-in dish.
        val playDent = rememberPressDent()
        MeloFilledIconButton(onClick = { feedback(if (playing) `in`.melo.presentation.utils.Haptic.Pause else `in`.melo.presentation.utils.Haptic.Resume, onPlayPause) },
            modifier = Modifier.size(height.coerceIn(64.dp, 80.dp)).pressSink(playDent),
            interactionSource = playDent.interactions, pressMotion = false,
            shape = CircleShape, colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colorPlayPause, contentColor = tintPlayPauseIcon)) {
          Box(Modifier.fillMaxSize().pressShade(playDent), contentAlignment = Alignment.Center) {
            // While waiting, the glyph shows what is about to happen: the song is on its way.
            val showPause = if (buffering) isPlayingProvider() else playing
            BufferingGlyph(
                buffering = buffering,
                color = tintPlayPauseIcon,
                ringSize = height.coerceIn(64.dp, 80.dp) - 14.dp,
                bufferingDescription = bufferingDescription,
            ) {
                Icon(if (showPause) MeloIcons.Pause else MeloIcons.PlayArrow,
                    if (buffering) null else stringResource(if (showPause) R.string.melo_pause else R.string.common_play),
                    Modifier.size(playPauseIconSize))
            }
          }
        }
        val nextDent = rememberPressDent()
        `in`.melo.presentation.components.MeloRowIconButton(onClick = { feedback(`in`.melo.presentation.utils.Haptic.SkipNext, onNext) }, modifier = Modifier.size(64.dp).pressSink(nextDent).graphicsLayer { alpha = skipAlpha },
            interactionSource = nextDent.interactions) {
            Icon(MeloIcons.FastForward, stringResource(R.string.melo_next),
                Modifier.size(iconSize), tint = LocalMaterialTheme.current.onSurface)
        }
    }
}
