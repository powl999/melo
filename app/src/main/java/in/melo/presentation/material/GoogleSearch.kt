/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.components.RowSlot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SmartImageListTargetSize
import `in`.melo.presentation.components.SourceBadge
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.HeadingLink
import `in`.melo.presentation.screens.LookSearchRow
import `in`.melo.presentation.screens.MoodsPlaceholder
import `in`.melo.presentation.screens.MoodsState
import `in`.melo.presentation.screens.RECENT_SEARCHES_SHOWN
import `in`.melo.presentation.screens.RecentsHeadingEnd
import `in`.melo.sharedui.components.longPressMenuClickable

/** Search before anything is typed: what was opened lately, then the moods and genres to browse. */
@Composable
internal fun GoogleSearchIdle(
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding)) {
        if (history.isNotEmpty()) {
            item(key = "history_title") {
                GoogleSectionHeader(stringResource(R.string.search_recent), contentPadding = PaddingValues(start = GoogleTokens.Edge, end = 4.dp)) {
                    RecentsHeadingEnd(history.size, onSeeAll, onClearAll)
                }
            }
            itemsIndexed(shown, key = { _, item -> "history_${item.kind}_${item.id}" }, contentType = { _, _ -> "search_history" }) { index, item ->
                RowSlot(index, shown.size, Modifier.animateItem()) { LookSearchRow(item, { onOpen(item) }) { onDelete(item) } }
            }
        }
        item(key = "browse_title") {
            GoogleSectionHeader(
                stringResource(R.string.explore_title), Modifier.padding(top = if (shown.isEmpty()) 0.dp else GoogleTokens.Edge),
                contentPadding = PaddingValues(start = GoogleTokens.Edge, end = 4.dp),
            ) { if (moods == MoodsState.READY) HeadingLink(stringResource(R.string.search_all_moods), onBrowseAll) }
        }
        item(key = "browse") {
            when (moods) {
                MoodsState.READY -> GoogleColourTiles(browse, { it.title }, onBrowse, Modifier.padding(top = 4.dp), minHeight = 72.dp)
                MoodsState.LOADING -> MoodsPlaceholder(72.dp)
                MoodsState.UNAVAILABLE -> unavailable()
            }
        }
    }
}

/** The closest match, on the page's one coloured card. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoogleTopResult(
    title: String,
    subtitle: String,
    image: Any?,
    round: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge).clip(GoogleTokens.Large).background(scheme.primaryContainer)
            .longPressMenuClickable(onClick = onOpen, onLongClick = onMenu)
            .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmartImage(image, contentDescription = null, targetSize = SmartImageListTargetSize,
            shape = if (round) GoogleTokens.Round else GoogleTokens.Tile, modifier = Modifier.size(80.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.search_top_result), style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
            Text(title, style = MaterialTheme.typography.titleLarge, color = scheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onPlay, modifier = Modifier.size(56.dp), shapes = IconButtonShapes(GoogleTokens.Tile, GoogleTokens.Cover)) {
                Icon(MeloIcons.PlayArrow, stringResource(R.string.common_play))
            }
            IconButton(onMenu) { Icon(MeloIcons.MoreVert, stringResource(R.string.common_more_options_for, title), tint = scheme.onPrimaryContainer) }
        }
    }
}
