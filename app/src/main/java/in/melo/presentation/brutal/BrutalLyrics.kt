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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.presentation.components.player.MorphPart
import `in`.melo.presentation.components.player.lyricsMorphHeader
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.brutalQuietInk

/** The colours of a line of lyrics: the block it stands on, its words, and the words still to come. */
internal data class LyricPaint(val ground: Color, val words: Color, val waiting: Color)

/** The line being sung: black with its words turning yellow by day, yellow with its words turning black at night. */
@Composable
@ReadOnlyComposable
internal fun sungLinePaint(): LyricPaint = sungLinePaint(Brutal.night)

/** Every ink here is solid: letters that overlap, as Devanagari's do, would show their seams through a see-through one. */
internal fun sungLinePaint(night: Boolean): LyricPaint {
    val ground = if (night) BrutalPalette.Yellow else BrutalPalette.Ink
    val words = if (night) BrutalPalette.Ink else BrutalPalette.Yellow
    val waiting = if (night) BrutalPalette.Ink.copy(alpha = 0.6f) else BrutalPalette.Paper.copy(alpha = 0.67f)
    return LyricPaint(ground, words, waiting.compositeOver(ground))
}

/** Every other line: the page's ink, quieter, but never fainter than large text may be on a cover's colour. */
@Composable
internal fun quietLyricInk(): Color {
    val page = Brutal.page
    val ink = Brutal.ink
    return remember(page, ink) { brutalQuietInk(page, ink).compositeOver(page) }
}

/** The song over its lyrics, with sharing and the lyrics' options. */
@Composable
internal fun BrutalLyricsHeader(
    song: Song?,
    isPlaying: Boolean,
    onOpenPlayer: () -> Unit,
    onMore: () -> Unit,
    onShare: (() -> Unit)?,
    picking: Boolean,
    modifier: Modifier = Modifier,
) = BrutalSongHeader(
    onOpenPlayer,
    cover = { BrutalCover(song?.albumArtUriString, Modifier.lyricsMorphHeader(MorphPart.ART).fillMaxSize(), size = HeaderCover) },
    names = {
        StretchText(song?.title.orEmpty(), BrutalNames.Header, Modifier.lyricsMorphHeader(MorphPart.TITLE).fillMaxWidth(), Brutal.ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                song?.displayArtist.orEmpty(), Modifier.weight(1f, fill = false).lyricsMorphHeader(MorphPart.ARTIST),
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            BrutalBars(isPlaying, Modifier.size(14.dp, 12.dp))
        }
    },
    modifier = modifier,
) {
    if (onShare != null) BrutalIconKey(
        if (picking) MeloIcons.Close else MeloIcons.Share,
        stringResource(if (picking) R.string.common_cancel else R.string.lyrics_share_button), onShare,
        fill = if (picking) BrutalFill.CHOSEN else BrutalFill.CELL,
    )
    BrutalIconKey(MeloIcons.MoreVert, stringResource(R.string.lyrics_options), onMore)
}

/** Back to the player, and between the lyrics that follow the song and the ones that stand still. */
@Composable
internal fun BrutalLyricsKeys(onBack: () -> Unit, synced: Boolean?, hasSynced: Boolean, onChoose: (synced: Boolean) -> Unit, modifier: Modifier = Modifier) = BrutalToggleRow(modifier) {
    BrutalCell(Modifier.weight(0.6f).fillMaxHeight(), onClick = onBack, description = stringResource(R.string.common_back)) {
        Icon(MeloIcons.ArrowBack, null, Modifier.size(24.dp))
    }
    if (synced == null) return@BrutalToggleRow
    listOf(true to R.string.lyrics_mode_synced, false to R.string.lyrics_mode_static).forEach { (mode, name) ->
        BrutalCell(
            Modifier.weight(1f).fillMaxHeight(), if (synced == mode) BrutalFill.CHOSEN else BrutalFill.CELL, { onChoose(mode) },
            enabled = !mode || hasSynced, role = Role.RadioButton, chosen = synced == mode,
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = 6.dp).padding(bottom = 5.dp).chosenMark(synced == mode, androidx.compose.material3.LocalContentColor.current), contentAlignment = Alignment.Center) {
                NarrowingText(stringResource(name), MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Moves the lyrics against the song by half or a tenth of a second; the middle shows how far, and puts them back. */
@Composable
internal fun BrutalSyncRow(
    offset: String, moved: Boolean, onMove: (Int) -> Unit, onReset: () -> Unit, modifier: Modifier = Modifier,
    /** Timing by ear: a cell of its own in the row, and what it is waiting for over it. */
    tap: `in`.melo.presentation.components.LyricTapTiming? = null,
    tapPress: `in`.melo.presentation.components.TapPress? = null,
) = androidx.compose.foundation.layout.Column(modifier.fillMaxWidth()) {
    val note = tap?.let { `in`.melo.presentation.components.tapTimingNote(it) }
    if (tap != null && note != null) BrutalTapNote(tap, note)
    RuledRow(
        Modifier.fillMaxWidth().height(Brutal.Target + BrutalTokens.Border).background(Brutal.ink).padding(bottom = BrutalTokens.Border),
    ) {
        val key: @Composable (Int, Int) -> Unit = { label, by ->
            BrutalCell(Modifier.weight(1f).fillMaxHeight(), onClick = { onMove(by) }) { Text(stringResource(label), style = MaterialTheme.typography.titleSmall, maxLines = 1) }
        }
        key(R.string.lyrics_offset_minus_half, -500)
        key(R.string.lyrics_offset_minus_point_one, -100)
        BrutalCell(Modifier.weight(1.3f).fillMaxHeight(), if (moved) BrutalFill.CHOSEN else BrutalFill.SUNK, onReset, enabled = moved) {
            Text(offset, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
        key(R.string.lyrics_offset_plus_point_one, 100)
        key(R.string.lyrics_offset_plus_half, 500)
        if (tap != null) {
            val ready = tap.hasTiming && !tap.paused && (!tap.running || tap.target >= 0)
            val name = stringResource(if (tap.running) R.string.lyrics_tap_now else R.string.lyrics_tap_in_time)
            BrutalCell(
                Modifier.weight(1.5f).fillMaxHeight(), if (tap.running) BrutalFill.CHOSEN else BrutalFill.CELL,
                { (tapPress?.agoMs() ?: 0L).let { ago -> if (tap.running) tap.tap(ago) else tap.start() } },
                enabled = ready, interactionSource = tapPress?.source,
                description = if (tap.running) name + ". " + `in`.melo.presentation.components.tapsLeft(tap) else name,
            ) {
                NarrowingText(stringResource(R.string.lyrics_tap_key), MaterialTheme.typography.titleSmall, Modifier.padding(horizontal = 4.dp), twoLines = false)
            }
        }
    }
}

/** The line to tap on, or what the taps came to, with the way out beside it. */
@Composable
private fun BrutalTapNote(tap: `in`.melo.presentation.components.LyricTapTiming, note: String) = Row(
    Modifier.fillMaxWidth().background(Brutal.cell).ruleBelow().padding(start = 16.dp, bottom = BrutalTokens.Border),
    verticalAlignment = Alignment.CenterVertically,
) {
    androidx.compose.foundation.layout.Column(
        Modifier.weight(1f).padding(vertical = 10.dp).semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
    ) {
        Text(note, style = MaterialTheme.typography.titleSmall, color = Brutal.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (tap.running && !tap.paused && tap.target >= 0) Text(`in`.melo.presentation.components.tapsLeft(tap), style = MaterialTheme.typography.bodySmall, color = Brutal.ink)
    }
    val done = tap.done != null
    if (tap.running || done) BrutalTextKey(
        stringResource(if (done) R.string.common_undo else R.string.common_cancel), { if (done) tap.undo() else tap.stop() }, color = Brutal.ink,
    )
}
