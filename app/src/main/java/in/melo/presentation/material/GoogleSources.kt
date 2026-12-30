/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.sources.SourceAnswer
import `in`.melo.data.sources.SourceRow
import `in`.melo.playback.SourcePreview
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.sources.SourcePage
import `in`.melo.presentation.components.sources.pickLine
import `in`.melo.presentation.components.sources.previewLabel
import `in`.melo.presentation.components.sources.sourceDetails
import `in`.melo.presentation.components.subcomps.PlayingEqIcon
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.sharedui.components.SEGMENT_ROW_GAP
import `in`.melo.sharedui.components.SegmentPlace
import `in`.melo.sharedui.components.segmentPlace

/** Where a song plays from, in the Google theme: segmented groups, the choice in the active colours. */
@Composable
internal fun GoogleSources(page: SourcePage, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = GoogleTokens.Edge)) {
        Text(stringResource(R.string.source_change), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
        Text(page.song.title, Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        GoogleSearchField(page.query, page.onQuery, stringResource(R.string.source_search_hint), onSubmit = page.onSearch)
        LazyColumn(
            Modifier.weight(1f).padding(top = 16.dp), contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(SEGMENT_ROW_GAP),
        ) {
            item(key = "automatic") {
                GoogleRow(place = segmentPlace(0, if (page.pick == null) 1 else 2), active = page.pick == null, chosen = page.pick == null,
                    onClick = page.onAutomatic, role = Role.RadioButton, containerColor = scheme.surfaceContainerHighest, endPadding = 16.dp) {
                    GoogleIconDisc(MeloIcons.Automatic, GoogleTone.PRIMARY)
                    GoogleRowText(stringResource(R.string.source_automatic), stringResource(R.string.source_automatic_detail), page.pick == null, supportingLines = 2)
                    if (page.pick == null) Icon(MeloIcons.Check, null)
                }
            }
            page.pick?.let { pick ->
                item(key = "pick") {
                    GoogleRow(place = segmentPlace(1, 2), active = true, chosen = true, endPadding = 16.dp) {
                        GoogleIconDisc(MeloIcons.PushPinFill, GoogleTone.NEUTRAL)
                        GoogleRowText(stringResource(R.string.source_your_pick, pick.sourceName.ifBlank { pick.sourceId }), pickLine(pick), true, supportingLines = 2)
                        Icon(MeloIcons.Check, null)
                    }
                }
            }
            if (page.inRoom) item(key = "room") { Supporting(stringResource(R.string.source_room_note)) }
            if (page.isReplacing) item(key = "replacing") { Supporting(stringResource(R.string.source_replacing)) }
            if (page.canReplace) item(key = "replace") {
                Box(Modifier.padding(top = 8.dp)) {
                    GoogleRow(place = SegmentPlace.ONLY, onClick = page.onReplace, containerColor = scheme.surfaceContainerHighest, endPadding = 16.dp) {
                        GoogleIconDisc(MeloIcons.Download, GoogleTone.NEUTRAL)
                        GoogleRowText(stringResource(R.string.source_replace), stringResource(R.string.source_other_download), supportingLines = 2)
                    }
                }
            }
            page.groups.forEach { group ->
                item(key = "head:${group.id}") {
                    GoogleGroupLabel(group.name, Modifier.padding(top = 12.dp)) {
                        if (group.answer == SourceAnswer.Failed) MeloButton(
                            stringResource(R.string.melo_retry), { page.onRetry(group) }, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                        )
                    }
                }
                when (val answer = group.answer) {
                    is SourceAnswer.Rows -> itemsIndexed(answer.rows, key = { _, row -> "${group.id}:${row.pick.rowId}" }) { index, row ->
                        SourceItem(page, row, segmentPlace(index, answer.rows.size))
                    }
                    SourceAnswer.Looking -> item(key = "looking:${group.id}") {
                        Box(Modifier.fillMaxWidth().clip(GoogleTokens.Group).background(scheme.surfaceContainerHighest).padding(12.dp), contentAlignment = Alignment.Center) {
                            MeloSpinner(Modifier.size(40.dp))
                        }
                    }
                    SourceAnswer.Nothing -> item(key = "none:${group.id}") { Supporting(stringResource(R.string.source_nothing)) }
                    SourceAnswer.Failed -> item(key = "failed:${group.id}") { Supporting(stringResource(R.string.source_failed)) }
                }
            }
        }
    }
}

@Composable
private fun Supporting(text: String) =
    Text(text, Modifier.padding(horizontal = 8.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SourceItem(page: SourcePage, row: SourceRow, place: SegmentPlace) {
    val phase = page.phaseOf(row)
    val active = page.isChosen(row) || phase != null
    Column(Modifier.animateContentSize(googleSpatialSpec())) {
        GoogleRow(place = place, active = active, chosen = page.isChosen(row), onClick = { page.onPreview(row) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, endPadding = 12.dp) {
            Box(Modifier.size(GoogleTokens.RowCover), contentAlignment = Alignment.Center) {
                SmartImage(row.artwork, contentDescription = null, shape = GoogleTokens.Cover, modifier = Modifier.size(GoogleTokens.RowCover))
                if (phase == SourcePreview.Phase.LOADING || phase == SourcePreview.Phase.PLAYING || page.isPlaying(row)) {
                    Box(Modifier.size(GoogleTokens.RowCover).clip(GoogleTokens.Cover).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                        when (phase) {
                            SourcePreview.Phase.LOADING -> MeloSpinner(Modifier.size(28.dp))
                            SourcePreview.Phase.PLAYING -> Icon(MeloIcons.Pause, stringResource(R.string.source_stop_listening), tint = Color.White)
                            else -> PlayingEqIcon(Modifier.size(GoogleTokens.IconSmall), Color.White, page.musicPlays)
                        }
                    }
                }
            }
            GoogleRowText(row.pick.title, previewLabel(phase) ?: sourceDetails(row), active, supportingLines = 2)
            if (phase != null) MeloButton(stringResource(R.string.source_use), { page.onUse(row) }, size = MeloButtonSize.Medium)
            else if (page.isChosen(row)) Icon(MeloIcons.Check, stringResource(R.string.source_chosen))
        }
    }
}
