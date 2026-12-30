/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.sources

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.sources.SourceAnswer
import `in`.melo.data.sources.SourceRow
import `in`.melo.playback.SourcePreview
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.components.MeloGroupedList
import `in`.melo.presentation.components.MeloSearchField
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.meloPanel
import `in`.melo.presentation.components.subcomps.PlayingEqIcon
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.artworkOutline
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.secondaryLabel

private val Bottom = PaddingValues(bottom = 32.dp)

/** Melo: covers on the sheet itself, the chosen copy lifted onto a tinted panel with its button in it. */
@Composable
internal fun MeloSources(page: SourcePage, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = 20.dp)) {
        Text(stringResource(R.string.source_change), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Text(page.song.title, Modifier.padding(top = 2.dp, bottom = 14.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        SourceField(page)
        LazyColumn(Modifier.weight(1f).padding(top = 14.dp), contentPadding = Bottom, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item(key = "automatic") {
                Row(
                    Modifier.fillMaxWidth().meloPanel(color = if (page.pick == null) scheme.primary.copy(alpha = 0.14f) else null)
                        .clickable(role = Role.RadioButton, onClick = page.onAutomatic).semantics { selected = page.pick == null }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(MeloIcons.Automatic, null, Modifier.size(24.dp), tint = scheme.primary)
                    TwoLines(stringResource(R.string.source_automatic), stringResource(R.string.source_automatic_detail), Modifier.weight(1f), lines = 2)
                    if (page.pick == null) Icon(MeloIcons.Check, null, Modifier.size(20.dp), tint = scheme.primary)
                }
            }
            page.pick?.let { pick ->
                item(key = "pick") {
                    Row(
                        Modifier.fillMaxWidth().meloPanel(color = scheme.primary.copy(alpha = 0.14f)).semantics { selected = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(MeloIcons.PushPinFill, null, Modifier.size(24.dp), tint = scheme.primary)
                        TwoLines(stringResource(R.string.source_your_pick, pick.sourceName.ifBlank { pick.sourceId }), pickLine(pick), Modifier.weight(1f), lines = 2)
                        Icon(MeloIcons.Check, null, Modifier.size(20.dp), tint = scheme.primary)
                    }
                }
            }
            item(key = "notes") { Notes(page) }
            page.groups.forEach { group ->
                item(key = "head:${group.id}") {
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(group.name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                        if (group.answer == SourceAnswer.Looking) MeloSpinner(Modifier.size(18.dp))
                    }
                }
                when (val answer = group.answer) {
                    is SourceAnswer.Rows -> items(answer.rows, key = { "${group.id}:${it.pick.rowId}" }) { row -> MeloSourceRow(page, row) }
                    SourceAnswer.Looking -> Unit
                    SourceAnswer.Nothing -> item(key = "none:${group.id}") { Quiet(stringResource(R.string.source_nothing)) }
                    SourceAnswer.Failed -> item(key = "failed:${group.id}") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Quiet(stringResource(R.string.source_failed), Modifier.weight(1f))
                            MeloButton(stringResource(R.string.melo_retry), { page.onRetry(group) }, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeloSourceRow(page: SourcePage, row: SourceRow) {
    val scheme = MaterialTheme.colorScheme
    val phase = page.phaseOf(row)
    val open = phase != null
    Column(
        Modifier.fillMaxWidth().then(if (open) Modifier.meloPanel(color = scheme.onSurface.copy(alpha = 0.07f)) else Modifier.clip(MeloLayout.PanelShape))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.source_listen)) { page.onPreview(row) }
            .animateContentSize().padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SourceCover(page, row, 52)
            TwoLines(row.pick.title, previewLabel(phase) ?: sourceDetails(row), Modifier.weight(1f))
            Marks(page, row)
        }
        if (open) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MeloButton(stringResource(R.string.source_use), { page.onUse(row) }, Modifier.weight(1f), size = MeloButtonSize.Medium)
        }
    }
}

/** Apple: one inset list per source under a small grey heading, a tick for the choice, plain tinted words for buttons. */
@Composable
internal fun AppleSources(page: SourcePage, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.source_change), Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.label, textAlign = TextAlign.Center)
        Text(page.song.title, Modifier.fillMaxWidth().padding(bottom = 12.dp), style = MaterialTheme.typography.bodySmall, color = scheme.secondaryLabel, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        SourceField(page)
        LazyColumn(Modifier.weight(1f).padding(top = 16.dp), contentPadding = Bottom) {
            item(key = "choice") {
                MeloGroupedList {
                    AppleRow(null, stringResource(R.string.source_automatic), stringResource(R.string.source_automatic_detail), chosen = page.pick == null, onClick = page.onAutomatic)
                    page.pick?.let { AppleRow(null, stringResource(R.string.source_your_pick, it.sourceName.ifBlank { it.sourceId }), pickLine(it), chosen = true, onClick = null) }
                }
                Notes(page)
            }
            items(page.groups, key = { it.id }) { group ->
                Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
                    Text(group.name, Modifier.padding(start = 16.dp, bottom = 7.dp).semantics { heading() }, style = MaterialTheme.typography.bodySmall, color = scheme.secondaryLabel)
                    MeloGroupedList {
                        when (val answer = group.answer) {
                            is SourceAnswer.Rows -> answer.rows.forEach { row -> AppleSourceRow(page, row) }
                            SourceAnswer.Looking -> Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) { MeloSpinner(Modifier.size(20.dp)) }
                            SourceAnswer.Nothing -> AppleRow(null, stringResource(R.string.source_nothing), null, quiet = true, onClick = null)
                            SourceAnswer.Failed -> Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.source_failed), Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.secondaryLabel)
                                TintedWord(stringResource(R.string.melo_retry)) { page.onRetry(group) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleSourceRow(page: SourcePage, row: SourceRow) {
    val phase = page.phaseOf(row)
    Column(Modifier.fillMaxWidth()) {
        AppleRow(
            cover = { SourceCover(page, row, 44) }, title = row.pick.title, detail = previewLabel(phase) ?: sourceDetails(row), chosen = page.isChosen(row),
            trailing = if (phase == null) null else ({ TintedWord(stringResource(R.string.source_use)) { page.onUse(row) } }),
        ) { page.onPreview(row) }
    }
}

@Composable
private fun AppleRow(
    cover: (@Composable () -> Unit)?,
    title: String,
    detail: String?,
    chosen: Boolean = false,
    quiet: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { selected = chosen }.heightIn(min = 52.dp).padding(start = 16.dp, end = if (trailing != null) 0.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        cover?.invoke()
        Column(Modifier.weight(1f).padding(vertical = 9.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (quiet) scheme.secondaryLabel else scheme.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!detail.isNullOrBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.secondaryLabel, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
        if (chosen && trailing == null) Icon(MeloIcons.Check, stringResource(R.string.source_chosen), Modifier.size(20.dp), tint = scheme.primary)
    }
}

@Composable
private fun TintedWord(text: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}

// Parts Melo and Apple share ---------------------------------------------------------------------

@Composable
private fun SourceField(page: SourcePage) = Row(verticalAlignment = Alignment.CenterVertically) {
    MeloSearchField(page.query, page.onQuery, page.onSearch, stringResource(R.string.source_search_hint), Modifier.weight(1f))
}

/** What the song's download and a shared room mean for the choice, when they do. */
@Composable
private fun Notes(page: SourcePage) {
    if (page.inRoom) Quiet(stringResource(R.string.source_room_note))
    if (page.isReplacing) Quiet(stringResource(R.string.source_replacing))
    if (page.canReplace) Row(verticalAlignment = Alignment.CenterVertically) {
        Quiet(stringResource(R.string.source_other_download), Modifier.weight(1f))
        MeloButton(stringResource(R.string.source_replace), page.onReplace, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
    }
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(horizontal = 8.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondaryLabel)

@Composable
private fun TwoLines(title: String, detail: String, modifier: Modifier, lines: Int = 1) = Column(modifier) {
    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Marks(page: SourcePage, row: SourceRow) {
    if (page.isChosen(row)) Icon(MeloIcons.Check, stringResource(R.string.source_chosen), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
}

/** A row's cover: bars over the copy that plays, a stop sign over the one being tried. */
@Composable
private fun SourceCover(page: SourcePage, row: SourceRow, size: Int) {
    val phase = page.phaseOf(row)
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        SmartImage(row.artwork, contentDescription = null, shape = MeloLayout.ArtworkShape, modifier = Modifier.size(size.dp).artworkOutline(MeloLayout.ArtworkShape))
        val sign: ImageVector? = if (phase == SourcePreview.Phase.PLAYING) MeloIcons.Pause else null
        if (phase == SourcePreview.Phase.LOADING || sign != null || page.isPlaying(row)) {
            Box(Modifier.size(size.dp).clip(MeloLayout.ArtworkShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                when {
                    phase == SourcePreview.Phase.LOADING -> MeloSpinner(Modifier.size(20.dp), Color.White)
                    sign != null -> Icon(sign, stringResource(R.string.source_stop_listening), Modifier.size(22.dp), tint = Color.White)
                    else -> PlayingEqIcon(Modifier.size(20.dp).semantics { }, Color.White, page.musicPlays)
                }
            }
        }
    }
}
