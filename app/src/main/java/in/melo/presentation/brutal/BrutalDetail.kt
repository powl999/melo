/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.PlayRowSearch
import `in`.melo.sharedui.adaptive.currentWindowLayout
import `in`.melo.sharedui.adaptive.readableWidth
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.MeloStatusBarStyle

private val BarHeight = 56.dp

/**
 * A page about one thing: a band in its cover's colour with its picture and name, then its list.
 * The keys stay at the top, and take the name in beside them once it has scrolled away. With
 * [photo] the picture runs from edge to edge under the keys.
 */
@Composable
internal fun BrutalDetailPage(
    title: String,
    pair: BrutalPair,
    listState: LazyListState,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    photo: Boolean = false,
    actions: (@Composable RowScope.() -> Unit)? = null,
    labels: `in`.melo.presentation.components.ScrollLabels? = null,
    perRow: Int = 1,
    header: @Composable () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bar = status + BarHeight
    // The list counts from the bar's foot, or from the clock's where the photo is under the keys.
    val foldAt = with(LocalDensity.current) { if (photo) BarHeight.toPx() else 0f }
    val folded by remember(listState, foldAt) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.offset + it.size <= foldAt } == true
        }
    }
    val scrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    Box(modifier.fillMaxSize().background(Brutal.page)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = if (photo) status else bar,
                bottom = bottomPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            item(key = "detail_header", contentType = "detail_header") {
                Column(Modifier.fillMaxWidth().background(pair.ground).ruleBelow(BrutalTokens.Heavy).padding(bottom = BrutalTokens.Heavy)) {
                    CompositionLocalProvider(LocalContentColor provides pair.content) { header() }
                }
            }
            content()
        }
        ListScrollBar(listState, labels, bar, bottomPadding, perRow = perRow)
        MeloStatusBarStyle(color = pair.ground, useDarkIcons = pair.ground.luminance() > 0.4f)
        val clear = photo && !folded
        Column(Modifier.fillMaxWidth()) {
            // The clock always stands on the band's colour, never on the photo.
            Box(Modifier.fillMaxWidth().height(status).background(pair.ground))
            CompositionLocalProvider(LocalContentColor provides pair.content) {
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (clear) Modifier else Modifier.background(pair.ground).then(if (scrolled) Modifier.ruleBelow(BrutalTokens.Heavy) else Modifier))
                        .heightIn(min = BarHeight).padding(horizontal = Brutal.Edge),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    BandKeys { BrutalIconKey(MeloIcons.ArrowBack, stringResource(R.string.common_back), onBack) }
                    Box(Modifier.weight(1f)) { if (folded) StretchText(title, BrutalNames.Header, Modifier.fillMaxWidth(), pair.content, heading = true) }
                    if (actions != null) BandKeys(content = actions)
                }
            }
        }
    }
}

/** The head of an album, playlist, show or book: its cover as a framed print, what it is beside it, its name across the page. */
@Composable
internal fun BrutalCoverHeader(image: Any?, title: String, subtitle: String, meta: String, table: List<Pair<String, String>> = emptyList()) {
    val window = currentWindowLayout
    val beside = window.isShortAndWide || window.width >= 600.dp
    val print: @Composable (Dp) -> Unit = { size ->
        // The shadow is ink on every colour, so it is drawn under the frame by hand.
        Box(Modifier.size(size + BrutalTokens.ShadowLarge)) {
            Box(Modifier.align(Alignment.BottomEnd).size(size).background(Brutal.shadow))
            BrutalCover(image, Modifier.size(size).background(Brutal.cell).framed(BrutalTokens.Heavy).padding(BrutalTokens.Heavy), size = size, iconSize = 48.dp)
        }
    }
    val facts: @Composable () -> Unit = if (table.isNotEmpty()) ({ FactTable(subtitle, table) }) else ({
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    })
    if (beside) Row(
        Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom,
    ) {
        print(if (window.isShortAndWide) 128.dp else 200.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StretchText(title, BrutalNames.Collection, Modifier.fillMaxWidth(), LocalContentColor.current, twoLines = true, heading = true)
            facts()
        }
    } else Column(Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(top = 4.dp, bottom = 10.dp)) {
        StretchText(title, BrutalNames.Collection, Modifier.fillMaxWidth().padding(bottom = 8.dp), LocalContentColor.current, twoLines = true, heading = true)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = if (table.isEmpty()) Alignment.Bottom else Alignment.Top) {
            print(150.dp)
            Column(Modifier.weight(1f).padding(bottom = BrutalTokens.ShadowLarge), verticalArrangement = Arrangement.spacedBy(4.dp)) { facts() }
        }
    }
}

/** What a page holds, as a small ruled table: who it is by, then a line for each fact. */
@Composable
private fun FactTable(by: String, facts: List<Pair<String, String>>) {
    val ink = `in`.melo.ui.theme.BrutalPalette.Ink
    val lines = facts.size + if (by.isBlank()) 0 else 1
    val height = if (lines >= 4) 37.dp else 44.dp
    Column(Modifier.fillMaxWidth().background(`in`.melo.ui.theme.BrutalPalette.Paper).framed(color = ink)) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            val line: @Composable (Boolean, @Composable RowScope.() -> Unit) -> Unit = { last, words ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = words,
                )
                if (!last) Box(Modifier.fillMaxWidth().height(BrutalTokens.Border).background(ink))
            }
            if (by.isNotBlank()) line(facts.isEmpty()) { Text(by, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            facts.forEachIndexed { index, (name, value) ->
                line(index == facts.lastIndex) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                }
            }
        }
    }
}

/** The band of Liked songs and of an artist's records, the same by day and at night. */
internal val CoralBand = BrutalPair(`in`.melo.ui.theme.BrutalPalette.Coral, `in`.melo.ui.theme.BrutalPalette.Ink)

/** The head of a list with no picture: its name across the page, then its mark and what it holds. */
@Composable
internal fun BrutalPlainHeader(icon: androidx.compose.ui.graphics.vector.ImageVector?, title: String, subtitle: String, meta: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(top = 6.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StretchText(title, BrutalNames.Collection, Modifier.fillMaxWidth(), LocalContentColor.current, twoLines = true, heading = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, contentDescription = null, Modifier.size(20.dp))
            Text(
                listOf(subtitle, meta).filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The head of an artist's page: the photo to the edges, a hard line, then the name. */
@Composable
internal fun BrutalPhotoHeader(image: Any?, name: String, height: Dp, below: @Composable () -> Unit = {}) {
    BrutalCover(
        image, Modifier.fillMaxWidth().height(height).ruleBelow(BrutalTokens.Heavy).padding(bottom = BrutalTokens.Heavy),
        MeloIcons.Person, size = maxOf(currentWindowLayout.width, height), iconSize = 96.dp,
    )
    StretchText(
        name, BrutalNames.Artist, Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(top = 6.dp),
        LocalContentColor.current, twoLines = true, heading = true,
    )
    below()
}

/** Play, Shuffle and, where the page has one, its search, joined; the search opens across the block. */
@Composable
internal fun BrutalPlayRow(
    onPlay: () -> Unit, onShuffle: () -> Unit, enabled: Boolean, search: PlayRowSearch?, modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(search?.query?.isNotEmpty() == true) }
    if (search == null && open) open = false
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    fun close() {
        focusManager.clearFocus()
        search?.onQueryChange?.invoke("")
        open = false
    }
    BackHandler(open) { close() }
    val place = modifier.readableWidth(MeloLayout.PlayRowMaxWidth).padding(start = Brutal.Edge, end = Brutal.Edge, top = 14.dp, bottom = 14.dp)
    if (open && search != null) {
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        BrutalField(
            search.query, search.onQueryChange, stringResource(R.string.playlist_filter_hint), place, focus, { focusManager.clearFocus() },
            // The field clears itself; empty, the same place closes it.
            trailing = if (search.query.isEmpty()) ({ BrutalIconKey(MeloIcons.Close, stringResource(R.string.common_close), ::close) }) else null,
        )
        return
    }
    RuledBlock(place.fillMaxWidth()) {
        RuledRow(Modifier.fillMaxWidth().height(54.dp)) {
            BrutalCell(Modifier.weight(1f).fillMaxHeight(), BrutalFill.PLAY, onPlay, enabled = enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(26.dp))
                    Text(stringResource(R.string.common_play), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
            BrutalCell(Modifier.width(60.dp).fillMaxHeight(), onClick = onShuffle, enabled = enabled, description = stringResource(R.string.common_shuffle)) {
                Icon(MeloIcons.Shuffle, contentDescription = null, Modifier.size(24.dp))
            }
            if (search != null) BrutalCell(Modifier.width(60.dp).fillMaxHeight(), onClick = { open = true }, description = stringResource(R.string.playlist_filter_hint)) {
                Icon(MeloIcons.Search, contentDescription = null, Modifier.size(24.dp))
            }
            trailing?.invoke()
        }
    }
}

/** An artist's newest release: its cover, what it is and its name in one block. */
@Composable
internal fun BrutalReleaseCard(image: Any?, title: String, kind: String, line: String, onClick: () -> Unit) {
    RuledBlock(Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(bottom = 10.dp)) {
        BrutalCell(Modifier.fillMaxWidth(), onClick = onClick, alignment = Alignment.CenterStart) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(100.dp).ruleAfter().padding(end = BrutalTokens.Border)) { BrutalCover(image, Modifier.fillMaxSize(), size = 100.dp) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BrutalSticker(kind, Modifier.padding(vertical = 2.dp))
                    StretchText(title, BrutalNames.Small, Modifier.fillMaxWidth(), twoLines = true)
                    if (line.isNotBlank()) Text(
                        line, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A chapter: its number, its name and how long it takes. */
@Composable
internal fun BrutalChapterRow(number: Int, title: String, duration: String, current: Boolean, onClick: () -> Unit) = BrutalRow(
    active = current, onClick = onClick, minHeight = 54.dp, endPadding = 14.dp, leadWidth = 46.dp, lead = { RowNumber(number.toString()) },
) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (duration.isNotEmpty()) Text(duration, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1)
}

/** An episode in a shelf: a wide picture with its play key, then two lines of name. */
@Composable
internal fun BrutalEpisodeCard(title: String, line: String, image: Any?, onPlay: () -> Unit, onLongPress: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.width(208.dp).framed()) {
        BrutalCell(Modifier.fillMaxWidth().padding(BrutalTokens.Border), onClick = onPlay, onLongClick = onLongPress, alignment = Alignment.TopStart) {
            Column {
                Box(Modifier.fillMaxWidth().height(116.dp)) {
                    BrutalCover(image, Modifier.fillMaxSize(), MeloIcons.Mic, size = 208.dp, iconSize = 40.dp)
                    // The whole card plays; the key shows it.
                    val play = BrutalFill.PLAY.colors()
                    Box(Modifier.align(Alignment.BottomEnd).size(46.dp).background(play.ground).ruleAbove().ruleBefore(Brutal.ink), contentAlignment = Alignment.Center) {
                        Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(26.dp), play.content)
                    }
                }
                Column(Modifier.fillMaxWidth().ruleAbove().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(line, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A row on its own that opens another page. */
@Composable
internal fun BrutalEntryRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) =
    BrutalRow(onClick = onClick, minHeight = 60.dp, startPadding = Brutal.Edge, endPadding = Brutal.Edge, ruleOver = false) {
        Icon(icon, contentDescription = null, Modifier.size(26.dp))
        BrutalRowText(title, subtitle)
    }

class BrutalGenre(val key: Any, val title: String, val image: Any?, val onClick: () -> Unit, val onVisible: () -> Unit)

/** A line of a table of genres; [first] draws the table's upper edge. */
@Composable
internal fun BrutalGenreLine(genres: List<BrutalGenre>, columns: Int, first: Boolean) {
    val line = BrutalTokens.Border
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).background(Brutal.ink)
            .padding(start = line, end = line, top = if (first) line else 0.dp, bottom = line).height(76.dp),
        horizontalArrangement = Arrangement.spacedBy(line),
    ) {
        genres.forEach { genre ->
            LaunchedEffect(genre.key, genre.image) { if (genre.image == null) genre.onVisible() }
            BrutalCell(Modifier.weight(1f).fillMaxHeight(), onClick = genre.onClick, alignment = Alignment.CenterStart) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        genre.title, Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    if (genre.image != null) BrutalCover(genre.image, Modifier.size(76.dp).ruleBefore(Brutal.ink).padding(start = line), size = 76.dp)
                }
            }
        }
        if (genres.size < columns) Box(Modifier.weight((columns - genres.size).toFloat()).fillMaxHeight().hatched())
    }
}
