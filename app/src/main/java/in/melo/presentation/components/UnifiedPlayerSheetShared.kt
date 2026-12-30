/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package `in`.melo.presentation.components

import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.MeloLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.size.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import `in`.melo.ui.theme.artworkOutline
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.secondaryLabel
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.ui.theme.GoogleSansRounded

internal val LocalMaterialTheme = compositionLocalOf<ColorScheme> { error("No ColorScheme provided") }

val MiniPlayerHeight = 56.dp

/**
 * The mini player's corners: a rounded rectangle, the art's corner plus the row's vertical
 * padding so the two curves run parallel.
 */
val MiniPlayerCorner get() = if (`in`.melo.ui.theme.MeloDesign.material) `in`.melo.presentation.material.GoogleTokens.GroupCorner else if (`in`.melo.ui.theme.MeloDesign.brutal) 0.dp else 16.dp
const val ANIMATION_DURATION_MS = 255

/** Between the mini player and the tab bar under it; Neo-Brutalism joins the two. */
val MiniPlayerBottomSpacer get() = miniPlayerBottomSpacer()

internal fun miniPlayerBottomSpacer(brutal: Boolean = `in`.melo.ui.theme.MeloDesign.brutal): Dp = if (brutal) 0.dp else 8.dp

@Composable
fun getNavigationBarHeight(): Dp {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    return sanitizeNavigationBarBottomInset(insets.calculateBottomPadding())
}

@Composable
internal fun MiniPlayerContentInternal(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    isCastConnecting: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    canScroll: Boolean = true,
    coverMix: Boolean = false,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleMiniPlayer(
            song, isPlaying, isBuffering, isCastConnecting, onPlayPause, onPrevious, onNext, modifier, canScroll, coverMix,
        )
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalMiniPlayer(
            song, isPlaying, isBuffering, isCastConnecting, onPlayPause, onPrevious, onNext, modifier, canScroll, coverMix,
        )
        return
    }
    // The slim bar above the tabs: artwork, title over artist, then the transport as
    // plain glyphs on the neutral bar material (no tinted circles).
    val hapticFeedback = LocalHapticFeedback.current
    val rhythm = `in`.melo.presentation.utils.rememberHaptics()
    val controlsEnabled = !isCastConnecting
    val showBuffering = isBuffering
    val colors = MaterialTheme.colorScheme
    // Neo-Brutalism's bar is always the yellow, so its words and glyphs are always the ink,
    // in light and dark mode alike; the page's own ink (cream at night) would vanish on it.
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val ink = if (brutal) `in`.melo.ui.theme.BrutalPalette.Ink else colors.label
    val secondaryInk = if (brutal) BrutalMiniSecondaryInk else colors.secondaryLabel
    val barColor = miniPlayerColor()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MiniPlayerHeight)
            .padding(horizontal = MiniRowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiniPlayerCover(song, coverMix, isCastConnecting, ink)
        Spacer(modifier = Modifier.width(MiniArtGap))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            val titleStyle = MaterialTheme.typography.titleMedium.copy(color = ink)
            val artistStyle = MaterialTheme.typography.bodyMedium.copy(color = secondaryInk)

            AutoScrollingText(
                text = when {
                    isCastConnecting -> androidx.compose.ui.res.stringResource(`in`.melo.R.string.mini_player_connecting_device)
                    else -> song.title
                },
                style = titleStyle,
                gradientEdgeColor = barColor,
                canScroll = canScroll
            )
            AutoScrollingText(
                text = song.displayArtist,
                style = artistStyle,
                gradientEdgeColor = barColor,
                canScroll = canScroll
            )
        }

        MiniPlayerGlyph(
            enabled = controlsEnabled,
            onClick = {
                rhythm.play(`in`.melo.presentation.utils.Haptic.SkipPrevious)
                onPrevious()
            },
        ) {
            Icon(MeloIcons.SkipPrevious, stringResource(R.string.melo_previous), Modifier.size(MiniSkipIconSize), tint = ink)
        }
        Spacer(Modifier.width(MiniTransportGap))
        val material = `in`.melo.ui.theme.isMaterialDesign()
        // Material 3: play and pause sit in a tonal container, the one filled control on the bar.
        val playInk = if (material) colors.onPrimaryContainer else ink
        MiniPlayerGlyph(
            enabled = controlsEnabled,
            filled = material,
            onClick = {
                rhythm.play(if (isPlaying) `in`.melo.presentation.utils.Haptic.Pause else `in`.melo.presentation.utils.Haptic.Resume)
                onPlayPause()
            },
        ) {
            BufferingGlyph(
                buffering = showBuffering,
                color = ink,
                ringSize = MiniGlyphSlot - 4.dp,
                strokeWidth = 2.dp,
                bufferingDescription = stringResource(R.string.melo_preparing),
            ) {
                Icon(
                    imageVector = if (isPlaying) MeloIcons.Pause else MeloIcons.PlayArrow,
                    contentDescription = if (showBuffering) null else stringResource(if (isPlaying) R.string.melo_pause else R.string.common_play),
                    tint = ink,
                    modifier = Modifier.size(MiniPlayIconSize)
                )
            }
        }
        Spacer(Modifier.width(MiniTransportGap))
        MiniPlayerGlyph(enabled = controlsEnabled, onClick = { rhythm.play(`in`.melo.presentation.utils.Haptic.SkipNext); onNext() }) {
            Icon(MeloIcons.SkipNext, stringResource(R.string.melo_next), Modifier.size(MiniSkipIconSize), tint = ink)
        }
    }
}

/** The mini player's cover: with cover mix the last one stays under it while it dissolves in. */
@Composable
internal fun MiniPlayerCover(song: Song, coverMix: Boolean, isCastConnecting: Boolean, ink: Color) {
    val albumArtModel = song.albumArtUriString?.takeIf { it.isNotBlank() }
    // The cover on screen before this track: with cover mix it stays under the new one
    // while that dissolves in. Read and replaced while composing, so no frame lacks it.
    val lastCover = remember { arrayOfNulls<String>(1).also { it[0] = albumArtModel } }
    val outgoing = remember(song.id) {
        lastCover[0].takeIf { coverMix && it != albumArtModel }.also { lastCover[0] = albumArtModel }
    }
    val mix = remember(song.id) { Animatable(if (outgoing != null) 0f else 1f) }
    LaunchedEffect(mix) { mix.animateTo(1f, tween(CoverMixTiming.DURATION_MS, easing = LinearEasing)) }
    val mixing by remember(mix) { derivedStateOf { mix.value < 1f } }
    val mixPattern = remember(song.id) { song.id.hashCode().toLong() }
    val reducedMotion = `in`.melo.presentation.utils.LocalReducedMotion.current
    Box(contentAlignment = Alignment.Center) {
        if (mixing && outgoing != null) {
            SmartImage(
                model = outgoing,
                contentDescription = null,
                shape = MiniArtShape,
                targetSize = Size(150, 150),
                modifier = Modifier.size(MiniArtSize).artworkOutline(MiniArtShape),
            )
        }
        key(song.id) {
            SmartImage(
                model = albumArtModel,
                contentDescription = androidx.compose.ui.res.stringResource(`in`.melo.R.string.mini_player_cd_cover, song.title),
                shape = MiniArtShape,
                targetSize = Size(150, 150),
                modifier = Modifier
                    .size(MiniArtSize)
                    .then(
                        if (outgoing == null) Modifier
                        else Modifier.coverMixReveal({ CoverMixTiming.reveal(mix.value) }, mixPattern, reducedMotion)
                    )
                    .artworkOutline(MiniArtShape),
                placeholderModel = if (albumArtModel?.startsWith("telegram_art") == true) {
                    "$albumArtModel?quality=thumb"
                } else null
            )
        }
        if (isCastConnecting) {
            MeloSpinner(modifier = Modifier.size(24.dp), color = ink)
        }
    }
}

/** A bare transport glyph with a full touch target and a soft round press highlight. */
@Composable
private fun MiniPlayerGlyph(enabled: Boolean, onClick: () -> Unit, filled: Boolean = false, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = if (filled) androidx.compose.foundation.shape.RoundedCornerShape(`in`.melo.ui.theme.MaterialShapeScale.Large) else CircleShape
    Box(
        modifier = Modifier
            .size(MiniGlyphSlot)
            .clip(shape)
            .then(if (filled) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .meloPress(interaction, enabled),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The artist line on Neo-Brutalism's yellow bar: a dark olive that keeps 7:1 on the yellow. */
internal val BrutalMiniSecondaryInk = Color(0xFF4A3F1C)

/**
 * The mini player's fill: the bar material, but solid, because the card throws a shadow
 * and a see-through fill would show that shadow through itself.
 */
@Composable
fun miniPlayerColor(): Color =
    if (`in`.melo.ui.theme.isBrutalDesign()) `in`.melo.ui.theme.BrutalPalette.Yellow
    else barMaterialColor().copy(alpha = 1f)

// Mini player metrics: 40dp art with 8dp corners, 12dp row padding, 40dp glyph
// slots 8dp apart, a 32dp play glyph and 25dp skips.
internal val MiniArtSize get() = if (`in`.melo.ui.theme.MeloDesign.brutal) `in`.melo.presentation.brutal.BrutalMiniCover else 40.dp
private val MiniArtShape get() = if (`in`.melo.ui.theme.MeloDesign.material) `in`.melo.presentation.material.GoogleTokens.Cover else if (`in`.melo.ui.theme.MeloDesign.brutal) androidx.compose.ui.graphics.RectangleShape else androidx.compose.foundation.shape.RoundedCornerShape(MeloLayout.CornerArtwork)
private val MiniArtGap = 10.dp
internal val MiniRowPadding get() = if (`in`.melo.ui.theme.MeloDesign.material) 8.dp else if (`in`.melo.ui.theme.MeloDesign.brutal) 0.dp else 12.dp
// Material 3 keeps each glyph a full 48dp target.
private val MiniGlyphSlot get() = if (`in`.melo.ui.theme.MeloDesign.material) 48.dp else 40.dp
private val MiniTransportGap = 8.dp
private val MiniPlayIconSize = 32.dp
private val MiniSkipIconSize = 25.dp
