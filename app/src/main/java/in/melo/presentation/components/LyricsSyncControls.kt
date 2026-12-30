/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import `in`.melo.R
import `in`.melo.ui.theme.MeloLayout

/** Moves the lyrics against the song in steps, or by ear with [tap]. */
@Composable
internal fun LyricsSyncControls(
    modifier: Modifier = Modifier,
    offsetMillis: Int,
    onOffsetChange: (Int) -> Unit,
    backgroundColor: Color,
    accentColor: Color,
    onAccentColor: Color,
    onBackgroundColor: Color,
    tap: LyricTapTiming? = null,
) {
    val tapPress = rememberTapPress()
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalSyncRow(
            offset = if (offsetMillis == 0) stringResource(R.string.lyrics_offset_zero)
            else stringResource(R.string.lyrics_offset_seconds_fmt, offsetMillis / 1000f),
            moved = offsetMillis != 0,
            onMove = { onOffsetChange(offsetMillis + it) },
            onReset = { onOffsetChange(0) },
            modifier = modifier,
            tap = tap,
            tapPress = tapPress,
        )
        return
    }
    Column(modifier, Arrangement.spacedBy(MeloLayout.Space2)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MeloLayout.ButtonLarge)
                .background(
                    color = backgroundColor,
                    shape = CircleShape
                )
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)
        ) {
            // -0.5s
            SyncButton(
                text = stringResource(R.string.lyrics_offset_minus_half),
                onClick = { onOffsetChange(offsetMillis - 500) },
                weight = 1f,
                containerColor = accentColor,
                contentColor = onAccentColor
            )
            // -0.1s
            SyncButton(
                text = stringResource(R.string.lyrics_offset_minus_point_one),
                onClick = { onOffsetChange(offsetMillis - 100) },
                weight = 1f,
                containerColor = accentColor,
                contentColor = onAccentColor
            )
            // Center Display / Reset
            SyncButton(
                text = if (offsetMillis == 0) {
                    stringResource(R.string.lyrics_offset_zero)
                } else {
                    stringResource(R.string.lyrics_offset_seconds_fmt, offsetMillis / 1000f)
                },
                onClick = { onOffsetChange(0) },
                weight = 1.3f, // Slightly wider
                containerColor = if (offsetMillis != 0) accentColor else backgroundColor,
                contentColor = if (offsetMillis != 0) onAccentColor else onBackgroundColor,
                enabled = offsetMillis != 0,
            )
            // +0.1s
            SyncButton(
                text = stringResource(R.string.lyrics_offset_plus_point_one),
                onClick = { onOffsetChange(offsetMillis + 100) },
                weight = 1f,
                containerColor = accentColor,
                contentColor = onAccentColor
            )
            // +0.5s
            SyncButton(
                text = stringResource(R.string.lyrics_offset_plus_half),
                onClick = { onOffsetChange(offsetMillis + 500) },
                weight = 1f,
                containerColor = accentColor,
                contentColor = onAccentColor
            )
        }
        if (tap != null) TapInTime(tap, tapPress, backgroundColor, onBackgroundColor, accentColor, onAccentColor)
    }
}

/** What there is to say about timing by ear now, or null while there is nothing. */
@Composable
internal fun tapTimingNote(tap: LyricTapTiming): String? = when {
    !tap.hasTiming -> stringResource(R.string.lyrics_tap_no_timing)
    tap.done != null -> stringResource(R.string.lyrics_tap_done, stringResource(R.string.lyrics_offset_seconds_fmt, tap.done!!.after / 1000f))
    tap.paused -> stringResource(R.string.lyrics_tap_paused)
    !tap.running -> null
    tap.target < 0 -> stringResource(R.string.lyrics_tap_no_lines)
    else -> stringResource(R.string.lyrics_tap_wait, tap.targetText)
}

@Composable
internal fun tapsLeft(tap: LyricTapTiming): String = pluralStringResource(R.plurals.lyrics_tap_left, tap.left, tap.left)

/** When the finger came down on the key, since a click is only known once it lifts. */
internal class TapPress(val source: MutableInteractionSource) {
    private var atNanos = 0L

    fun down() { atNanos = System.nanoTime() }

    /** How long ago that was; 0 for a click no finger made, as from a screen reader, and for a long hold. */
    fun agoMs(): Long {
        val ago = if (atNanos == 0L) 0L else (System.nanoTime() - atNanos) / 1_000_000L
        atNanos = 0L
        return if (ago in 0L..1_000L) ago else 0L
    }
}

@Composable
private fun rememberTapPress(): TapPress {
    val press = remember { TapPress(MutableInteractionSource()) }
    LaunchedEffect(press) {
        press.source.interactions.collect { if (it is PressInteraction.Press) press.down() }
    }
    return press
}

/** One wide key: it starts the timing, and is then tapped as each line named on it starts. */
@Composable
private fun TapInTime(tap: LyricTapTiming, press: TapPress, ground: Color, ink: Color, accent: Color, onAccent: Color) {
    val note = tapTimingNote(tap)
    val done = tap.done != null
    if (tap.running || done) Row(
        Modifier.fillMaxWidth().background(ground, MeloLayout.PanelShape).padding(start = MeloLayout.Space4, end = MeloLayout.Space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            note.orEmpty(), Modifier.weight(1f).padding(vertical = MeloLayout.Space3).semantics { liveRegion = LiveRegionMode.Polite },
            color = ink, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        MeloButton(
            text = stringResource(if (done) R.string.common_undo else R.string.common_cancel),
            onClick = { if (done) tap.undo() else tap.stop() },
            size = MeloButtonSize.Medium, style = MeloButtonStyle.Text, contentColor = ink,
        )
    }
    val ready = tap.hasTiming && !tap.paused && (!tap.running || tap.target >= 0)
    MeloFilledButton(
        onClick = { press.agoMs().let { ago -> if (tap.running) tap.tap(ago) else tap.start() } },
        modifier = Modifier.fillMaxWidth().heightIn(min = if (tap.running) 72.dp else 48.dp),
        enabled = ready,
        shape = MeloLayout.PanelShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (tap.running) accent else ground, contentColor = if (tap.running) onAccent else ink,
            disabledContainerColor = ground, disabledContentColor = ink.copy(alpha = `in`.melo.ui.theme.MeloAlpha.Secondary),
        ),
        interactionSource = press.source,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(if (tap.running) R.string.lyrics_tap_now else R.string.lyrics_tap_in_time),
                style = if (tap.running) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            val under = when {
                tap.running -> tapsLeft(tap)
                !tap.hasTiming -> stringResource(R.string.lyrics_tap_no_timing)
                tap.paused -> stringResource(R.string.lyrics_tap_paused)
                else -> null
            }
            if (under != null) Text(under, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SyncButton(
    text: String,
    onClick: () -> Unit,
    weight: Float,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean = true,
) {
    MeloFilledButton(
        onClick = onClick,
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight(),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor,
            disabledContentColor = contentColor
        ),
        contentPadding = PaddingValues(0.dp) // Tight padding
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
