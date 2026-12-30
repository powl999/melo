/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.sources.SourceAnswer
import `in`.melo.data.sources.SourceRow
import `in`.melo.playback.SourcePreview
import `in`.melo.presentation.components.sources.SourcePage
import `in`.melo.presentation.components.sources.pickLine
import `in`.melo.presentation.components.sources.previewLabel
import `in`.melo.presentation.components.sources.sourceDetails
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.BrutalTokens

/** Where a song plays from: ruled rows edge to edge, a strip for each source, the choice solid. */
@Composable
internal fun BrutalSources(page: SourcePage, modifier: Modifier) {
    Column(modifier) {
        BrutalSheetTitle(stringResource(R.string.source_change), note = page.song.title)
        BrutalField(page.query, page.onQuery, stringResource(R.string.source_search_hint), Modifier.padding(horizontal = Brutal.Edge).padding(bottom = 14.dp), onSubmit = page.onSearch)
        LazyColumn(Modifier.weight(1f).ruleAbove(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item(key = "automatic") {
                Box(Modifier.padding(top = BrutalTokens.Border).ruleBelow().padding(bottom = BrutalTokens.Border)) {
                    BrutalChoiceRow(stringResource(R.string.source_automatic), page.pick == null, page.onAutomatic, stringResource(R.string.source_automatic_detail),
                        icon = { Icon(MeloIcons.Automatic, null, Modifier.size(22.dp)) })
                }
            }
            page.pick?.let { pick ->
                item(key = "pick") {
                    BrutalRow(fill = BrutalFill.CHOSEN, chosen = true, startPadding = Brutal.Edge, endPadding = Brutal.Edge, ruleOver = false) {
                        Icon(MeloIcons.PushPinFill, null, Modifier.padding(end = 12.dp).size(22.dp))
                        BrutalRowText(stringResource(R.string.source_your_pick, pick.sourceName.ifBlank { pick.sourceId }), pickLine(pick), supportingLines = 2)
                        Icon(MeloIcons.Check, null, Modifier.size(22.dp))
                    }
                }
            }
            if (page.inRoom) item(key = "room") { Said(stringResource(R.string.source_room_note)) }
            if (page.isReplacing) item(key = "replacing") { Said(stringResource(R.string.source_replacing)) }
            if (page.canReplace) item(key = "replace") {
                Column(Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge, vertical = 12.dp)) {
                    Text(stringResource(R.string.source_other_download), Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, color = Brutal.second)
                    BrutalButton(stringResource(R.string.source_replace), page.onReplace, icon = MeloIcons.Download, main = false)
                }
            }
            page.groups.forEach { group ->
                item(key = "head:${group.id}") {
                    BrutalGroupStrip(group.name, trailing = if (group.answer == SourceAnswer.Failed) ({ BrutalTextKey(stringResource(R.string.melo_retry), { page.onRetry(group) }) }) else null)
                }
                when (val answer = group.answer) {
                    is SourceAnswer.Rows -> items(answer.rows, key = { "${group.id}:${it.pick.rowId}" }) { row -> SourceLine(page, row) }
                    SourceAnswer.Looking -> item(key = "looking:${group.id}") { BrutalRowSkeleton(2) }
                    SourceAnswer.Nothing -> item(key = "none:${group.id}") { Said(stringResource(R.string.source_nothing)) }
                    SourceAnswer.Failed -> item(key = "failed:${group.id}") { Said(stringResource(R.string.source_failed)) }
                }
            }
        }
    }
}

@Composable
private fun Said(text: String) =
    Text(text, Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge, vertical = 14.dp), style = MaterialTheme.typography.bodyMedium, color = Brutal.second)

@Composable
private fun SourceLine(page: SourcePage, row: SourceRow) {
    val phase = page.phaseOf(row)
    val chosen = page.isChosen(row)
    Column(Modifier.fillMaxWidth()) {
        BrutalRow(
            fill = if (chosen) BrutalFill.CHOSEN else BrutalFill.CELL, active = phase == SourcePreview.Phase.PLAYING, chosen = chosen,
            onClick = { page.onPreview(row) }, endPadding = 12.dp, ruleOver = false,
            lead = {
                RowLead {
                    BrutalCover(row.artwork, Modifier.fillMaxSize(), size = BrutalRowHeight)
                    when {
                        phase == SourcePreview.Phase.PLAYING -> PlayingOverCover(true)
                        page.isPlaying(row) -> PlayingOverCover(page.musicPlays)
                    }
                }
            },
        ) {
            BrutalRowText(row.pick.title, previewLabel(phase) ?: sourceDetails(row), supportingLines = 2)
            if (chosen) Icon(MeloIcons.Check, stringResource(R.string.source_chosen), Modifier.size(22.dp))
        }
        if (phase != null) Box(Modifier.fillMaxWidth().ruleBelow().padding(horizontal = Brutal.Edge, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
            BrutalButton(stringResource(R.string.source_use), { page.onUse(row) }, Modifier.fillMaxWidth(), BrutalFill.CHOSEN, icon = MeloIcons.Check, main = false)
        }
    }
}
