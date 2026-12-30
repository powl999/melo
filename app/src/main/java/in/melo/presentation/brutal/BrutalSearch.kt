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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.RowSlot
import `in`.melo.presentation.components.SourceBadge
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.screens.HeadingLink
import `in`.melo.presentation.screens.LookSearchRow
import `in`.melo.presentation.screens.MoodsPlaceholder
import `in`.melo.presentation.screens.MoodsState
import `in`.melo.presentation.screens.RECENT_SEARCHES_SHOWN
import `in`.melo.presentation.screens.RecentsHeadingEnd
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens

/** Search's band: the field, with the key that switches the source at its end, then the strips of sources and filters. */
@Composable
internal fun BrutalSearchBand(
    query: String,
    onQuery: (String) -> Unit,
    focus: FocusRequester,
    onSubmit: () -> Unit,
    onSwitchSource: () -> Unit,
    sourceLogo: @Composable () -> Unit,
    /** Empty while there is nothing to choose between. */
    sources: List<BrutalChoice>,
    filters: List<BrutalChoice>,
) = BrutalBand(brutalBand(brutalTabColor(Screen.Search.route))) {
    BrutalField(
        query, onQuery, stringResource(R.string.search_placeholder), Modifier.padding(start = Brutal.Edge, end = Brutal.Edge, top = 6.dp, bottom = 13.dp), focus, onSubmit,
    ) { Box(Modifier.ruleBefore(Brutal.ink).padding(start = BrutalTokens.Border)) { BrutalKey(onSwitchSource) { sourceLogo() } } }
    if (sources.isNotEmpty()) BrutalStrip(sources, Modifier.ruleAbove().padding(top = BrutalTokens.Border))
    if (filters.isNotEmpty()) BrutalStrip(filters, Modifier.ruleAbove().padding(top = BrutalTokens.Border))
}

/** Search before anything is typed: what was opened lately, then the moods and genres to browse. */
@Composable
internal fun BrutalSearchIdle(
    history: List<Music>,
    browse: List<YouTubeExploreCategory>,
    moods: MoodsState,
    onOpen: (Music) -> Unit,
    onDelete: (Music) -> Unit,
    onSeeAll: () -> Unit,
    onClearAll: () -> Unit,
    onBrowse: (YouTubeExploreCategory) -> Unit,
    onBrowseAll: () -> Unit,
    /** Shown in the moods' place when they can't be read. */
    unavailable: @Composable () -> Unit,
    bottomPadding: Dp,
) {
    val shown = history.take(RECENT_SEARCHES_SHOWN)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = bottomPadding)) {
        if (history.isNotEmpty()) {
            item(key = "history_title") {
                BrutalHeading(stringResource(R.string.search_recent), contentPadding = PaddingValues(start = Brutal.Edge, end = 4.dp)) {
                    RecentsHeadingEnd(history.size, onSeeAll, onClearAll)
                }
            }
            itemsIndexed(shown, key = { _, item -> "history_${item.kind}_${item.id}" }, contentType = { _, _ -> "search_history" }) { index, item ->
                RowSlot(index, shown.size) { LookSearchRow(item, { onOpen(item) }) { onDelete(item) } }
            }
        }
        item(key = "browse_title") {
            BrutalHeading(
                stringResource(R.string.explore_title), Modifier.padding(top = if (shown.isEmpty()) 0.dp else BrutalSectionGap),
                contentPadding = PaddingValues(start = Brutal.Edge, end = 4.dp),
            ) { if (moods == MoodsState.READY) HeadingLink(stringResource(R.string.search_all_moods), onBrowseAll) }
        }
        item(key = "browse") {
            when (moods) {
                MoodsState.READY -> BrutalWords(browse, { it.title }, onBrowse, Modifier.padding(top = BrutalHeadingGap, bottom = BrutalTokens.Shadow), height = 66.dp)
                MoodsState.LOADING -> MoodsPlaceholder(66.dp)
                MoodsState.UNAVAILABLE -> unavailable()
            }
        }
    }
}

/** The closest match: the one loose block of the page. */
@Composable
internal fun BrutalTopResult(
    title: String, subtitle: String, image: Any?, round: Boolean, onOpen: () -> Unit, onPlay: () -> Unit, onMenu: () -> Unit,
) {
    RuledBlock(Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(top = 16.dp, bottom = 10.dp)) {
        Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            BrutalCell(Modifier.fillMaxSize().heightIn(min = 112.dp), onClick = onOpen, onLongClick = onMenu, alignment = Alignment.CenterStart) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(112.dp).fillMaxHeight().ruleAfter().padding(end = BrutalTokens.Border), contentAlignment = Alignment.Center) {
                        BrutalCover(
                            image, if (round) Modifier.size(88.dp).border(BrutalTokens.Border, Brutal.ink, CircleShape) else Modifier.fillMaxSize(),
                            if (round) MeloIcons.Person else MeloIcons.MusicNote, size = 112.dp, circle = round, iconSize = 34.dp,
                        )
                    }
                    // The keys stand over the corner, so the lines end above them.
                    Column(Modifier.weight(1f).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 52.dp)) {
                        StretchText(title, BrutalNames.Large, Modifier.fillMaxWidth())
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.align(Alignment.BottomEnd).background(Brutal.ink).padding(start = BrutalTokens.Border, top = BrutalTokens.Border)) {
                BrutalIconKey(MeloIcons.MoreVert, stringResource(R.string.common_more_options_for, title), onMenu)
                Box(Modifier.padding(start = BrutalTokens.Border)) {
                    BrutalCell(Modifier.size(64.dp, Brutal.Target), BrutalFill.PLAY, onPlay, description = stringResource(R.string.common_play)) {
                        Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}
