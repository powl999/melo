/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.foundation.shape.CircleShape
import `in`.melo.sharedui.components.longPressMenuClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.model.LibraryTabId
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.fadeUnderBar
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.secondaryLabel

private const val GridColumns = 3

/** A wide screen adds suggestions rather than blowing them up: cells stay about this small. */
private val GridMinCell = 104.dp
internal const val GridMaxColumns = 8
private const val GridRows = 2
private val GridSpacing = 12.dp
private val FeedCardWidth = 140.dp
private val MenuIconSize = 26.dp

/** What a menu row on the landing page does. */
private class MenuRow(val title: String, val icon: ImageVector, val onClick: () -> Unit)

/** The icon a library section's menu row carries. */
private fun LibraryTabId.menuIcon(): ImageVector = when (this) {
    LibraryTabId.PLAYLISTS -> MeloIcons.QueueMusic
    LibraryTabId.LIKED -> MeloIcons.FavoriteBorder
    LibraryTabId.ALBUMS -> MeloIcons.Album
    LibraryTabId.ARTISTS -> MeloIcons.Mic
    LibraryTabId.LOCAL -> MeloIcons.Folder
    LibraryTabId.DOWNLOADS -> MeloIcons.Downloaded
}

/**
 * The Library's first page: six suggestions in a grid, a menu of the library's sections with the
 * link import among them, and rows of what was played and added lately. A section opens as its
 * own page; this page is where it returns to.
 */
@Composable
internal fun LibraryLanding(
    ui: `in`.melo.presentation.viewmodel.PlayerViewModel,
    /** The page's title bar, which Neo-Brutalism scrolls with the page. */
    band: @Composable () -> Unit,
    state: androidx.compose.foundation.lazy.LazyListState,
    tabs: List<LibraryTabId>,
    suggestions: List<Music>,
    recentlyPlayed: List<Music>,
    recentlyAdded: List<Music>,
    bottom: Dp,
    top: Dp,
    onOpenSection: (LibraryTabId) -> Unit,
    onImport: () -> Unit,
    onOpen: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
    /** How much each section holds, which Google's tiles show. */
    counts: Map<LibraryTabId, Int> = emptyMap(),
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleLibraryLanding(
            tabs, LibraryTabId::menuIcon, counts, suggestions, recentlyPlayed, recentlyAdded,
            PaddingValues(top = top + 8.dp, bottom = bottom), onOpenSection, onImport, onOpen, onLongPress,
        )
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalLibraryLanding(
            band, state, tabs, counts, brutalCards(recentlyPlayed, ui, onOpen, onLongPress), brutalCards(recentlyAdded, ui, onOpen, onLongPress),
            brutalCards(suggestions, ui, onOpen, onLongPress), bottom, onOpenSection, onImport,
        )
        return
    }
    val rows = buildList {
        tabs.forEach { tab -> add(MenuRow(stringResource(tab.titleRes), tab.menuIcon()) { onOpenSection(tab) }) }
        // Pasting a YouTube, YouTube Music or Spotify link sits with the playlists it adds to.
        add(MenuRow(stringResource(R.string.playlist_import), MeloIcons.Link, onImport))
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().fadeUnderBar(top),
        contentPadding = PaddingValues(top = top + 4.dp, bottom = bottom),
    ) {
        if (suggestions.isNotEmpty()) item(key = "suggestions") {
            SuggestionGrid(suggestions, onOpen, onLongPress)
        }
        item(key = "menu") { MenuRows(rows) }
        feedRow(R.string.home_recent_feed_title, "played", recentlyPlayed, onOpen, onLongPress)
        feedRow(R.string.library_recently_added, "added", recentlyAdded, onOpen, onLongPress)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.feedRow(
    title: Int,
    key: String,
    items: List<Music>,
    onOpen: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "feed:$key") {
        Column(Modifier.padding(bottom = 22.dp)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = MeloLayout.PageGutter).padding(bottom = 10.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                horizontalArrangement = Arrangement.spacedBy(GridSpacing),
            ) {
                items(items, key = { "${it.id}:${it.kind}" }, contentType = { it.kind }) { item ->
                    LandingCard(item, FeedCardWidth, centered = false, onOpen, onLongPress)
                }
            }
        }
    }
}

@Composable
private fun SuggestionGrid(items: List<Music>, onOpen: (Music) -> Unit, onLongPress: (Music) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = MeloLayout.PageGutter).padding(top = 4.dp, bottom = 10.dp),
    ) {
        val columns = MeloLayout.columns(maxWidth, GridMinCell, GridSpacing, atLeast = GridColumns, atMost = GridMaxColumns)
        val cell = (maxWidth - GridSpacing * (columns - 1)) / columns
        val rows = minOf(GridRows, (items.size + columns - 1) / columns)
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            for (row in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(GridSpacing)) {
                    for (column in 0 until columns) {
                        val item = items.getOrNull(row * columns + column)
                        if (item != null) LandingCard(item, cell, centered = true, onOpen, onLongPress)
                        else Spacer(Modifier.width(cell))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LandingCard(
    item: Music,
    width: Dp,
    centered: Boolean,
    onOpen: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val shape = if (item.kind == MusicKind.Artist) CircleShape else `in`.melo.ui.theme.meloRounded(10.dp)
    Column(
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        modifier = Modifier
            .width(width)
            .clip(MeloLayout.CardShape)
            .longPressMenuClickable(
                onClick = { onOpen(item) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress(item)
                },
                role = null,
            ),
    ) {
        SmartImage(
            model = item.imageUrl ?: item.artwork.takeIf { it != 0 },
            contentDescription = null,
            shape = shape,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceVariant, shape),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.label,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!centered && item.subtitle.isNotBlank()) Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondaryLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Icon, name, chevron: the rows under the grid. */
@Composable
private fun MenuRows(rows: List<MenuRow>) {
    val haptics = LocalHapticFeedback.current
    Column(Modifier.padding(top = 4.dp, bottom = 18.dp)) {
        rows.forEach { row ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .combinedClickable(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        row.onClick()
                    })
                    .padding(horizontal = MeloLayout.PageGutter),
            ) {
                Icon(row.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(MenuIconSize))
                Spacer(Modifier.width(16.dp))
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    MeloIcons.KeyboardArrowRight, null,
                    tint = MaterialTheme.colorScheme.secondaryLabel.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
