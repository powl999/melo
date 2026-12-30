/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.AutoScrollingText
import `in`.melo.presentation.components.BufferingGlyph
import `in`.melo.presentation.components.MiniPlayerCover
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.Haptic
import `in`.melo.presentation.utils.rememberHaptics
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens

/** The mini player's cover: all of the bar under the line along its top. */
val BrutalMiniCover: Dp = 53.dp

/** Narrower than this the mini player leaves out Previous, which a swipe still does: the folded row of a phone under 400dp. */
private val MiniKeepsPrevious = 336.dp

private val MiniProgress = 6.dp

/**
 * The mini player, one yellow row of cells straight on top of the tab bar: cover, name over
 * artist, then the keys. It is yellow by day and by night, so its ink never changes either.
 */
@Composable
internal fun BrutalMiniPlayer(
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
    val rhythm = rememberHaptics()
    val enabled = !isCastConnecting
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val sides = consoleSides()
    val window = LocalWindowInfo.current.containerSize.width
    var width by remember { mutableIntStateOf(window) }
    val previousShown = with(density) { width.toDp() } >= MiniKeepsPrevious
    val previous = { rhythm.play(Haptic.SkipPrevious); onPrevious() }
    val previousLabel = stringResource(R.string.melo_previous)
    val type = MaterialTheme.typography
    val ink = BrutalPalette.Ink
    val title = if (isCastConnecting) stringResource(R.string.mini_player_connecting_device) else song.title
    val twoLines = with(density) { type.titleMedium.lineHeight.toDp() + type.bodySmall.lineHeight.toDp() } <= BrutalMiniCover

    Row(
        modifier.fillMaxWidth().height(MiniPlayerHeight).onSizeChanged { width = it.width }.padding(top = BrutalTokens.Heavy)
            // Beside the tabs its start is clear of the window's edge already.
            .padding(start = if (width >= window) sides.calculateStartPadding(direction) else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(BrutalMiniCover).ruleAfter(color = ink)) { MiniPlayerCover(song, coverMix, isCastConnecting, ink) }
        Column(
            Modifier.weight(1f).fillMaxHeight().padding(horizontal = 10.dp).clearAndSetSemantics {
                contentDescription = "$title, ${song.displayArtist}"
                if (!previousShown && enabled) customActions = listOf(CustomAccessibilityAction(previousLabel) { previous(); true })
            },
            verticalArrangement = Arrangement.Center,
        ) {
            AutoScrollingText(title, style = type.titleMedium.copy(color = ink), gradientEdgeColor = BrutalPalette.Yellow, canScroll = canScroll)
            if (twoLines) AutoScrollingText(
                song.displayArtist, style = type.bodySmall.copy(color = ink.copy(alpha = 0.8f)),
                gradientEdgeColor = BrutalPalette.Yellow, canScroll = canScroll,
            )
        }
        if (previousShown) MiniKey(previous, enabled, previousLabel) { Icon(MeloIcons.SkipPrevious, null, Modifier.size(26.dp)) }
        MiniKey(
            { rhythm.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() }, enabled,
            stringResource(if (isBuffering) R.string.melo_preparing else if (isPlaying) R.string.melo_pause else R.string.common_play),
        ) {
            BufferingGlyph(isBuffering, LocalContentColor.current, ringSize = 36.dp, strokeWidth = 3.dp) {
                Icon(if (isPlaying) MeloIcons.Pause else MeloIcons.PlayArrow, null, Modifier.size(30.dp))
            }
        }
        MiniKey({ rhythm.play(Haptic.SkipNext); onNext() }, enabled, stringResource(R.string.melo_next), sides.calculateEndPadding(direction)) {
            Icon(MeloIcons.SkipNext, null, Modifier.size(26.dp))
        }
    }
}

@Composable
private fun MiniKey(onClick: () -> Unit, enabled: Boolean, description: String, beyond: Dp = 0.dp, icon: @Composable () -> Unit) {
    val ink = BrutalPalette.Ink
    BrutalCell(
        Modifier.width(Brutal.Target + BrutalTokens.Border + beyond).fillMaxHeight().ruleBefore(ink),
        if (enabled) BrutalFill.PLAY else BrutalFill.CELL, onClick, enabled = enabled, description = description,
    ) { Box(Modifier.padding(start = BrutalTokens.Border, end = beyond), contentAlignment = Alignment.Center) { icon() } }
}

@Composable
internal fun Modifier.ruleBefore(color: androidx.compose.ui.graphics.Color, width: Dp = BrutalTokens.Border): Modifier = drawWithContent {
    drawContent()
    val line = width.roundToPx().toFloat()
    drawRect(color, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - line else 0f, 0f), Size(line, size.height))
}

/** How far through the song is: a thick bar on the mini player's top line. Read while drawing, so playing recomposes nothing. */
fun Modifier.brutalMiniProgress(positionMs: () -> Long, durationMs: () -> Long): Modifier = drawWithContent {
    drawContent()
    val duration = durationMs()
    if (duration <= 0L) return@drawWithContent
    val end = size.width * (positionMs().toFloat() / duration).coerceIn(0f, 1f)
    drawRect(
        BrutalPalette.Ink, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - end else 0f, 0f), Size(end, MiniProgress.toPx()),
    )
}

/**
 * What stands in the mini player's place after it is swiped away: the way back, for as long as its bar lasts.
 * With [wraps] it grows with its message instead of keeping the mini player's height.
 */
@Composable
fun BrutalUndoBar(
    message: String, onUndo: () -> Unit, onClose: () -> Unit, durationMillis: Long, modifier: Modifier = Modifier, wraps: Boolean = false,
    /** What its key does instead of taking something back. */
    action: String? = null,
) {
    val left = remember { Animatable(1f) }
    LaunchedEffect(onUndo) {
        left.snapTo(1f)
        left.animateTo(0f, tween(durationMillis.toInt(), easing = LinearEasing))
    }
    val ink = Brutal.ink
    Row(
        modifier.fillMaxWidth()
            .then(if (wraps) Modifier.heightIn(min = MiniPlayerHeight).height(IntrinsicSize.Min) else Modifier.height(MiniPlayerHeight))
            .background(Brutal.cell)
            .drawWithContent {
                drawContent()
                drawRect(ink, Offset.Zero, Size(size.width, BrutalTokens.Heavy.toPx()))
                val end = size.width * left.value
                drawRect(ink, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - end else 0f, 0f), Size(end, MiniProgress.toPx()))
            }
            .padding(top = BrutalTokens.Heavy),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message, Modifier.weight(1f).padding(horizontal = Brutal.Edge, vertical = if (wraps) 8.dp else 0.dp), color = ink,
            style = MaterialTheme.typography.titleMedium, maxLines = if (wraps) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
        )
        BrutalCell(Modifier.fillMaxHeight().ruleBefore(ink), onClick = onUndo) {
            Text(action ?: stringResource(R.string.common_undo), Modifier.padding(horizontal = 18.dp), style = MaterialTheme.typography.labelLarge)
        }
        BrutalCell(Modifier.width(52.dp).fillMaxHeight().ruleBefore(ink), onClick = onClose, description = stringResource(R.string.common_close)) {
            Icon(MeloIcons.Close, null, Modifier.size(22.dp))
        }
    }
}
