/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.lazy.itemsIndexed
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.model.LibraryTabId
import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.BulkAction
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens
import java.text.NumberFormat

/** The Library's first page: its band, its sections as a contents page, then what to go back to. */
@Composable
internal fun BrutalLibraryLanding(
    band: @Composable () -> Unit,
    state: LazyListState,
    tabs: List<LibraryTabId>,
    /** How much each section holds, where that is known already. */
    counts: Map<LibraryTabId, Int>,
    recentlyPlayed: List<BrutalCard>,
    recentlyAdded: List<BrutalCard>,
    suggestions: List<BrutalCard>,
    bottom: Dp,
    onOpenSection: (LibraryTabId) -> Unit,
    onImport: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), state, PaddingValues(bottom = bottom)) {
        item(key = "band") { band() }
        items(tabs.size, key = { tabs[it].storageKey }, contentType = { "section" }) { index ->
            ContentsLine(stringResource(tabs[index].titleRes), counts[tabs[index]] ?: 0) { onOpenSection(tabs[index]) }
        }
        item(key = "import") { BrutalPageLine(MeloIcons.Link, stringResource(R.string.playlist_import), onImport) }
        shelf("feed:played", R.string.home_recent_feed_title, recentlyPlayed)
        shelf("feed:added", R.string.library_recently_added, recentlyAdded)
        shelf("suggestions", R.string.library_suggested, suggestions)
    }
}

private fun LazyListScope.shelf(key: String, title: Int, cards: List<BrutalCard>) {
    if (cards.isEmpty()) return
    item(key = key, contentType = "shelf") {
        Column(Modifier.padding(top = BrutalSectionGap), verticalArrangement = Arrangement.spacedBy(BrutalHeadingGap)) {
            BrutalHeading(stringResource(title))
            BrutalShelf(cards)
        }
    }
}

/** A line of a contents page: a section's name as wide as it goes, and how much it holds. */
@Composable
private fun ContentsLine(name: String, count: Int, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val pair = if (held) BrutalFill.PAGE.pressed() else BrutalFill.PAGE.colors()
    BoxWithConstraints(
        Modifier.fillMaxWidth().longPressMenuClickable(onClick, null, interactionSource = source).background(pair.ground).ruleBelow(),
    ) {
        val widest = (maxWidth - Brutal.Edge * 2) * 0.85f
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = Brutal.Edge, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { StretchText(name, BrutalNames.Large, Modifier.widthIn(max = widest), pair.content) }
            if (count > 0) Text(
                NumberFormat.getIntegerInstance().format(count), style = MaterialTheme.typography.titleMedium, color = pair.content, maxLines = 1,
            )
        }
    }
}

/** An action as a line of the page: "Import a link", "Download all". */
@Composable
internal fun BrutalPageLine(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    BrutalRow(modifier, BrutalFill.PAGE, onClick = onClick, minHeight = 50.dp, startPadding = Brutal.Edge, endPadding = Brutal.Edge, ruleOver = false) {
        Icon(icon, contentDescription = null, Modifier.size(22.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }

@OptIn(ExperimentalMaterial3Api::class)
/** The band of a Library section: its keys, its name or the field that searches it, then what can be done with all of it. */
@Composable
internal fun BrutalSectionBand(
    title: String,
    accent: androidx.compose.ui.graphics.Color?,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSort: (() -> Unit)?,
    onMore: () -> Unit,
    moreMenu: @Composable () -> Unit,
    /** Given while the section is being searched. */
    search: BrutalSectionSearch?,
    onShuffle: (() -> Unit)?,
    filter: String?,
    onFilter: () -> Unit,
    onClearFilter: () -> Unit,
    onNew: (() -> Unit)?,
    onImport: () -> Unit,
    /** How far the list has pushed the name away. */
    scroll: TopAppBarScrollBehavior,
) = BrutalBand(brutalBand(accent)) {
    val folded by remember(scroll) { derivedStateOf { scroll.state.collapsedFraction > 0.6f } }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Brutal.Edge),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        BandKeys { BrutalIconKey(MeloIcons.ArrowBack, stringResource(R.string.common_back), onBack) }
        Box(Modifier.weight(1f)) { if (folded && search == null) StretchText(title, BrutalNames.Header, Modifier.fillMaxWidth(), heading = true) }
        BandKeys {
            BrutalIconKey(MeloIcons.Search, stringResource(R.string.library_search_hint, title), onSearch, chosen = search != null)
            if (onSort != null) BrutalIconKey(MeloIcons.Sort, stringResource(if (filter != null) R.string.library_cd_filter_on else R.string.library_cd_sort_options), onSort)
            Box {
                BrutalIconKey(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options), onMore)
                moreMenu()
            }
        }
    }
    // The field says which section it searches, so it can stand where the name was.
    if (search != null) BrutalField(
        search.query, search.onQuery, stringResource(R.string.library_search_hint, title),
        Modifier.padding(start = Brutal.Edge, end = Brutal.Edge, top = 4.dp, bottom = 12.dp), search.focus, search.onSubmit,
    ) else Box(Modifier.foldsWith(scroll)) {
        // With the name gone nothing is left to push away, so the list scrolls at once.
        DisposableEffect(scroll) { onDispose { scroll.state.heightOffset = 0f; scroll.state.heightOffsetLimit = 0f } }
        StretchText(title, BrutalNames.Collection, Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(top = 2.dp, bottom = 8.dp), heading = !folded)
    }
    if (onShuffle != null || filter != null || onNew != null) RuledRow(Modifier.fillMaxWidth().ruleAbove().padding(top = BrutalTokens.Border).height(Brutal.Target)) {
        if (onShuffle != null) BrutalCell(Modifier.weight(1f).fillMaxHeight(), BrutalFill.PLAY, onShuffle) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(MeloIcons.Shuffle, contentDescription = null, Modifier.size(20.dp))
                Text(stringResource(R.string.common_shuffle), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
        if (onNew != null) {
            BrutalCell(Modifier.weight(1f).fillMaxHeight(), onClick = onNew) { StripWord(MeloIcons.Add, stringResource(R.string.spotify_playlist_new)) }
            // With a filter on there is room for one; the other is under More as well.
            if (filter == null) BrutalCell(Modifier.weight(1f).fillMaxHeight(), onClick = onImport) { StripWord(MeloIcons.Link, stringResource(R.string.playlist_import)) }
        }
        if (filter != null) {
            BrutalCell(Modifier.widthIn(max = 150.dp).fillMaxHeight(), BrutalFill.CHOSEN, onFilter) {
                Text(filter, Modifier.padding(start = 14.dp, end = 6.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BrutalIconKey(MeloIcons.Close, stringResource(R.string.library_filter_clear), onClearFilter, fill = BrutalFill.CHOSEN)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
/** The part of a band that a scrolling list pushes away. */
internal fun Modifier.foldsWith(scroll: TopAppBarScrollBehavior): Modifier = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val limit = -placeable.height.toFloat()
    if (scroll.state.heightOffsetLimit != limit) scroll.state.heightOffsetLimit = limit
    val shift = scroll.state.heightOffset.roundToInt()
    layout(placeable.width, (placeable.height + shift).coerceAtLeast(0)) { placeable.place(0, shift) }
}

@Composable
private fun StripWord(icon: ImageVector, label: String) = Row(
    Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, contentDescription = null, Modifier.size(20.dp))
    NarrowingText(label, MaterialTheme.typography.titleSmall, Modifier.weight(1f, fill = false))
}

internal class BrutalSectionSearch(val query: String, val onQuery: (String) -> Unit, val focus: FocusRequester, val onSubmit: () -> Unit)

/** While songs are being picked: a black band that counts them. */
@Composable
internal fun BrutalPickingBand(count: Int, allPicked: Boolean, onPickAll: () -> Unit, onPickNone: () -> Unit, onDone: () -> Unit) =
    BrutalBand(BrutalFill.CHOSEN.colors()) {
        val pair = BrutalFill.CHOSEN.colors()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            BareKey(MeloIcons.Close, stringResource(R.string.library_select_done), onDone)
            Box(Modifier.weight(1f)) {
                StretchText(pluralStringResource(R.plurals.library_selected_count, count, count), BrutalNames.Small, Modifier.fillMaxWidth(), pair.content, heading = true)
            }
            BrutalTextKey(stringResource(if (allPicked) R.string.library_select_none else R.string.library_select_all), if (allPicked) onPickNone else onPickAll, color = pair.content)
        }
    }

/** Whether the tools for picked songs stand where the mini player does. It steps aside while they do. */
internal object BrutalPicking {
    var active by mutableStateOf(false)
        private set
    private var holders = 0

    fun hold() { holders++; active = true }

    fun release() { holders = (holders - 1).coerceAtLeast(0); active = holders > 0 }
}

/** What can be done with the picked songs, each with its word, on top of the tab bar. */
@Composable
internal fun BrutalPickingTools(visible: Boolean, enabled: Boolean, actions: List<BulkAction>, modifier: Modifier = Modifier) {
    if (!visible) return
    DisposableEffect(Unit) {
        BrutalPicking.hold()
        onDispose { BrutalPicking.release() }
    }
    Box(modifier.fillMaxWidth().background(Brutal.ink).padding(top = BrutalTokens.Heavy)) {
        BrutalTiles { actions.forEach { BrutalTile(it.icon, it.label, red = it.destructive, enabled = enabled, minHeight = 60.dp, onClick = it.onClick) } }
    }
}

/** What the library is busy with, or what it has just found, under a section's band. */
@Composable
internal fun BrutalStatusRow(busy: Boolean, text: String) = Row(
    Modifier.fillMaxWidth().background(BrutalFill.SUNK.colors().ground).ruleBelow().heightIn(min = 40.dp).padding(horizontal = Brutal.Edge, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (busy) BrutalSpinner(Modifier.size(18.dp), Brutal.ink) else Icon(MeloIcons.Check, contentDescription = null, Modifier.size(18.dp), Brutal.ink)
    Text(text, style = MaterialTheme.typography.bodySmall, color = Brutal.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** One line of a ruled grid of covers; the [first] draws the line over it, and a place left over is hatched. */
@Composable
internal fun BrutalCoverLine(cards: List<BrutalCard>, columns: Int, width: Dp, first: Boolean, modifier: Modifier = Modifier) {
    val rule = BrutalTokens.Border
    RuledRow(
        modifier.fillMaxWidth().background(Brutal.ink)
            .padding(start = rule, end = rule, top = if (first) rule else 0.dp, bottom = rule).height(IntrinsicSize.Min),
    ) {
        cards.forEach { BrutalCardCell(it, Modifier.weight(1f).fillMaxHeight(), width) }
        if (cards.size < columns) Box(Modifier.weight((columns - cards.size).toFloat()).fillMaxHeight().hatched())
    }
}

/** Covers in a ruled grid that can be any length: only the lines on screen are drawn. */
@Composable
internal fun BrutalLazyGrid(cards: List<BrutalCard>, bottom: Dp, modifier: Modifier = Modifier, minWidth: Dp = 150.dp, labels: `in`.melo.presentation.components.ScrollLabels? = null) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val room = maxWidth - Brutal.Edge * 2
        val columns = (room / minWidth).toInt().coerceIn(2, 8)
        val lines = remember(cards, columns) { cards.chunked(columns) }
        val state = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(start = Brutal.Edge, end = Brutal.Edge, top = 14.dp, bottom = bottom)) {
            itemsIndexed(lines, key = { _, line -> line.first().key }) { index, line ->
                BrutalCoverLine(line, columns, room / columns, first = index == 0)
            }
        }
        ListScrollBar(state, labels, bottom = bottom, perRow = columns)
    }
}
