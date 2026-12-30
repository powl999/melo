/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.model.LibraryTabId
import `in`.melo.presentation.components.MeloShelfCard
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.BulkAction
import java.text.NumberFormat

/** The Library's first page: a tile for each section, then what to go back to. */
@Composable
internal fun GoogleLibraryLanding(
    tabs: List<LibraryTabId>,
    icon: (LibraryTabId) -> ImageVector,
    /** How much each section holds, where that is known already. */
    counts: Map<LibraryTabId, Int>,
    suggestions: List<Music>,
    recentlyPlayed: List<Music>,
    recentlyAdded: List<Music>,
    contentPadding: PaddingValues,
    onOpenSection: (LibraryTabId) -> Unit,
    onImport: () -> Unit,
    onOpen: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "menu") {
            Column(Modifier.padding(horizontal = GoogleTokens.Edge), verticalArrangement = Arrangement.spacedBy(GoogleTokens.Gap)) {
                // An odd last section takes the whole row.
                tabs.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GoogleTokens.Gap)) {
                        pair.forEach { tab -> SectionTile(stringResource(tab.titleRes), icon(tab), counts[tab], tab.tone(), Modifier.weight(1f)) { onOpenSection(tab) } }
                    }
                }
                FilledTonalButton(onImport, Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = GoogleTokens.Target)) {
                    Icon(MeloIcons.Link, contentDescription = null, Modifier.padding(end = 8.dp).size(GoogleTokens.IconSmall))
                    Text(stringResource(R.string.playlist_import))
                }
            }
        }
        coverRow("suggestions", R.string.library_suggested, suggestions, onOpen, onLongPress)
        coverRow("feed:played", R.string.home_recent_feed_title, recentlyPlayed, onOpen, onLongPress)
        coverRow("feed:added", R.string.library_recently_added, recentlyAdded, onOpen, onLongPress)
    }
}

private fun LibraryTabId.tone(): GoogleTone = when (this) {
    LibraryTabId.PLAYLISTS -> GoogleTone.PRIMARY
    LibraryTabId.LIKED -> GoogleTone.TERTIARY
    else -> GoogleTone.NEUTRAL
}

@Composable
private fun SectionTile(name: String, icon: ImageVector, count: Int?, tone: GoogleTone, modifier: Modifier, onClick: () -> Unit) {
    val container = if (tone == GoogleTone.NEUTRAL) MaterialTheme.colorScheme.surfaceContainer else tone.container()
    Column(
        modifier.heightIn(min = 80.dp).clip(GoogleTokens.Group).background(container).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tone.onContainer())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = tone.onContainer(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (count != null && count > 0) Text(NumberFormat.getIntegerInstance().format(count), style = MaterialTheme.typography.labelLarge, color = tone.onContainer())
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.coverRow(
    key: String, title: Int, items: List<Music>, onOpen: (Music) -> Unit, onLongPress: (Music) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = key) {
        Column {
            GoogleSectionHeader(stringResource(title))
            LazyRow(contentPadding = PaddingValues(horizontal = GoogleTokens.Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items, key = { "${it.id}:${it.kind}" }, contentType = { it.kind }) { item ->
                    val round = item.kind == MusicKind.Artist
                    val shape = if (round) GoogleTokens.Round else GoogleTokens.Group
                    MeloShelfCard(item.title, item.subtitle, { onOpen(item) }, Modifier.width(132.dp), { onLongPress(item) }, shape, centered = round) {
                        SmartImage(item.imageUrl ?: item.artwork.takeIf { it != 0 }, contentDescription = null, shape = shape, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

/** The bar of a Library section, and while songs are being picked the bar that counts them. */
@Composable
internal fun GoogleSectionBar(
    title: String,
    /** How many songs are picked, or null while not picking. */
    picked: Int?,
    allPicked: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSort: (() -> Unit)?,
    sorted: Boolean,
    onMore: () -> Unit,
    moreMenu: @Composable () -> Unit,
    onPickAll: () -> Unit,
    onPickNone: () -> Unit,
    onDonePicking: () -> Unit,
) {
    if (picked != null) GooglePageBar(
        title = { Text(pluralStringResource(R.plurals.library_selected_count, picked, picked), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onDonePicking) { Icon(MeloIcons.Close, stringResource(R.string.library_select_done)) } },
        actions = {
            TextButton(if (allPicked) onPickNone else onPickAll) {
                Text(stringResource(if (allPicked) R.string.library_select_none else R.string.library_select_all), color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        },
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        large = false,
    ) else GooglePageBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onBack) { Icon(MeloIcons.ArrowBack, stringResource(R.string.common_back)) } },
        actions = {
            IconButton(onSearch) { Icon(MeloIcons.Search, stringResource(R.string.library_search_hint, title)) }
            if (onSort != null) IconButton(onSort) {
                Icon(MeloIcons.Sort, stringResource(if (sorted) R.string.library_cd_filter_on else R.string.library_cd_sort_options), tint = if (sorted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
            Box {
                IconButton(onMore) { Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options)) }
                moreMenu()
            }
        },
    )
}

/** Shuffle, and the source filter in force with its way out. */
@Composable
internal fun GoogleSectionActions(onShuffle: (() -> Unit)?, filter: String?, onFilter: () -> Unit, onClearFilter: () -> Unit) {
    if (onShuffle == null && filter == null) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onShuffle != null) Button(onShuffle, Modifier.weight(1f).heightIn(min = GoogleTokens.Target)) {
            Icon(MeloIcons.Shuffle, contentDescription = null, Modifier.padding(end = 8.dp).size(GoogleTokens.IconSmall))
            Text(stringResource(R.string.common_shuffle), maxLines = 1)
        }
        if (filter != null) Row(
            Modifier.clip(GoogleTokens.Round).background(MaterialTheme.colorScheme.secondaryContainer).clickable(role = Role.Button, onClick = onFilter).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(filter, Modifier.widthIn(max = 140.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClearFilter) {
                Icon(MeloIcons.Close, stringResource(R.string.library_filter_clear), Modifier.size(18.dp), MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

/** The floating button that opens into the ways to make something new. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoogleFabMenu(description: String, actions: List<GoogleQuickAction>, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    BackHandler(open) { open = false }
    FloatingActionButtonMenu(
        expanded = open,
        // The menu brings the page's margin itself, and so does the slot it sits in.
        modifier = modifier.offset(16.dp, 16.dp),
        button = {
            ToggleFloatingActionButton(open, { open = it }, Modifier.semantics { contentDescription = description }) {
                val turned = checkedProgress
                with(ToggleFloatingActionButtonDefaults) {
                    Icon(if (turned > 0.5f) MeloIcons.Close else MeloIcons.Add, contentDescription = null, Modifier.animateIcon({ turned }))
                }
            }
        },
    ) {
        actions.forEach { action ->
            FloatingActionButtonMenuItem(
                onClick = { open = false; action.onClick() },
                text = { Text(action.label) },
                icon = { Icon(action.icon, contentDescription = null) },
            )
        }
    }
}

/** What can be done with the picked songs, on Material's floating toolbar. A long press names a button. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun GoogleSelectionToolbar(visible: Boolean, enabled: Boolean, actions: List<BulkAction>, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible, modifier,
        enter = slideInVertically(googleSpatialSpec()) { it } + fadeIn(googleEffectsSpec()),
        exit = slideOutVertically(googleSpatialSpec()) { it } + fadeOut(googleEffectsSpec()),
    ) {
        HorizontalFloatingToolbar(expanded = true, colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()) {
            actions.forEach { action ->
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(action.label) } },
                    state = rememberTooltipState(),
                ) { IconButton(action.onClick, enabled = enabled) { Icon(action.icon, action.label) } }
            }
        }
    }
}
