/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.ReleaseSection
import `in`.melo.data.ReleaseSort
import `in`.melo.data.releaseSections
import `in`.melo.data.releaseYear
import `in`.melo.data.sortedReleases
import `in`.melo.data.withAllReleases
import `in`.melo.presentation.brutal.BrutalCard
import `in`.melo.presentation.brutal.BrutalCoverLine
import `in`.melo.presentation.brutal.BrutalRowSkeleton
import `in`.melo.presentation.components.MeloChip
import `in`.melo.presentation.components.MeloIconButton
import `in`.melo.presentation.components.MeloMenu
import `in`.melo.presentation.components.MeloMenuItem
import `in`.melo.presentation.components.MeloMessageState
import `in`.melo.presentation.components.MeloRowIconButton
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.components.MusicArtworkRow
import `in`.melo.presentation.components.MusicOptionsHost
import `in`.melo.presentation.components.RowSlot
import `in`.melo.presentation.components.ScrollLabels
import `in`.melo.presentation.components.indexLetter
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.material.GoogleRowSkeleton
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.sharedui.adaptive.currentWindowLayout
import `in`.melo.ui.glass.MeloSegmentedControl
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign

/** Everything behind one "Show all" of an artist's page, as covers or as a list, with the artist's other records a tap away. */
@Composable
fun ArtistReleasesScreen(model: MeloModel, navController: NavHostController, artistId: Long, opened: ReleaseSection) {
    val ui = model.ui
    val item = remember(artistId) { ui.entity(artistId) }
    if (item == null) {
        LaunchedEffect(Unit) { navController.popBackStack() }
        return
    }
    val details by model.details.collectAsStateWithLifecycle()
    LaunchedEffect(item.id) { model.loadDetail(item) }
    val detail = details[item.id]
    val content = detail?.content
    val artist = content?.item ?: item
    val artists = opened == ReleaseSection.SIMILAR
    val sections = remember(content, artists) {
        val related = content?.related.orEmpty().filter { it.id != artist.id }
        if (artists) listOf(ReleaseSection.SIMILAR to related.filter { it.kind == MusicKind.Artist }.distinctBy(Music::id))
        else withAllReleases(releaseSections(content?.artist, related))
    }
    var chosen by rememberSaveable { mutableStateOf(opened) }
    val section = sections.firstOrNull { it.first == chosen }?.first ?: sections.firstOrNull()?.first ?: opened
    var wanted by rememberSaveable { mutableStateOf<ReleaseSort?>(null) }
    // The popular records come in an order of their own, which only they have.
    val sorts = if (section == ReleaseSection.POPULAR) ReleaseSort.entries else ReleaseSort.entries - ReleaseSort.POPULAR
    val sort = wanted?.takeIf { it in sorts } ?: sorts.first()
    val shown = remember(sections, section, sort, artists) {
        sections.firstOrNull { it.first == section }?.second.orEmpty().let { if (artists) it else it.sortedReleases(sort) }
    }

    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE) }
    var asList by remember { mutableStateOf(preferences.getBoolean(KEY_AS_LIST, false)) }
    var options by remember { mutableStateOf<Music?>(null) }
    var sorting by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val google = isMaterialDesign()
    val brutal = isBrutalDesign()
    val room = currentWindowLayout.width - 32.dp
    val columns = (room / if (brutal) 150.dp else 170.dp).toInt().coerceIn(2, 8)
    val lines = remember(shown, columns) { shown.chunked(columns) }
    val open: (Music) -> Unit = { navController.openMusic(ui, it) }
    val click by rememberUpdatedState(open)
    val cards = remember(lines, artists) {
        lines.map { line ->
            line.map { release ->
                BrutalCard(
                    release.id, release.title, if (artists) "" else release.subtitle, release.imageUrl, artists,
                    onClick = { click(release) }, onLongClick = { options = release },
                )
            }
        }
    }

    CollectionDetailLayout(
        item = Music("releases:${item.id}", stringResource(section.title), "", MusicKind.Playlist),
        count = shown.size, ui = ui, navController = navController, lazyListState = listState,
        trailing = {
            if (!artists && shown.size > 1) Box {
                GlassCircleButton(MeloIcons.Sort, stringResource(R.string.library_cd_sort_options), { sorting = true })
                MeloMenu(expanded = sorting, onDismiss = { sorting = false }) {
                    sorts.forEach { choice ->
                        MeloMenuItem(stringResource(choice.title), icon = { if (choice == sort) Icon(MeloIcons.Check, contentDescription = null) }) {
                            sorting = false
                            wanted = choice
                            listState.requestScrollToItem(0)
                        }
                    }
                }
            }
        },
        plain = PlainHead(icon = null, banded = true),
        meta = listOfNotNull(artist.title, shown.size.takeIf { it > 0 }?.toString()).joinToString(" · "),
        labels = remember(shown, sort) {
            ScrollLabels(shown.size) { at ->
                shown.getOrNull(at)?.let {
                    when {
                        artists -> null
                        sort == ReleaseSort.TITLE -> indexLetter(it.title)
                        sort == ReleaseSort.POPULAR -> null
                        else -> releaseYear(it)?.toString()
                    }
                }
            }
        },
        perRow = if (asList) 1 else columns,
    ) {
        if (sections.size > 1) item(key = "releases_sections") {
            SectionChoices(sections.map { it.first }, section) { chosen = it }
        }
        if (shown.isNotEmpty()) item(key = "releases_view") {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (artists) "" else stringResource(sort.title), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
                MeloIconButton(
                    icon = if (asList) MeloIcons.ViewQuilt else MeloIcons.Rows,
                    contentDescription = stringResource(if (asList) R.string.view_as_covers else R.string.view_as_list),
                    onClick = {
                        asList = !asList
                        preferences.edit { putBoolean(KEY_AS_LIST, asList) }
                    },
                )
            }
        }
        if (shown.isEmpty()) item(key = "releases_state") {
            when {
                detail?.loading == false && detail.error != null -> MeloMessageState(
                    detail.error, icon = MeloIcons.Album, action = stringResource(R.string.melo_retry), onAction = { model.loadDetail(item, refresh = true) },
                )
                detail?.loading == false -> MeloMessageState(stringResource(R.string.search_nothing_found), icon = MeloIcons.Album)
                google -> GoogleRowSkeleton(6)
                brutal -> BrutalRowSkeleton(6)
                else -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { MeloSpinner() }
            }
        } else if (asList) itemsIndexed(shown, key = { _, release -> release.id }, contentType = { _, _ -> "release" }) { index, release ->
            RowSlot(index, shown.size) {
                MusicArtworkRow(release, artists, onClick = { open(release) }, onLongPress = { options = release }) {
                    MeloRowIconButton(onClick = { options = release }) { Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options)) }
                }
            }
        } else if (brutal) itemsIndexed(cards, key = { _, line -> "line:${line.first().key}" }, contentType = { _, _ -> "covers" }) { index, line ->
            BrutalCoverLine(line, columns, room / columns, first = index == 0, Modifier.padding(horizontal = 16.dp))
        } else itemsIndexed(lines, key = { _, line -> "line:${line.first().id}" }, contentType = { _, _ -> "covers" }) { _, line ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { release -> ShelfCard(release, artists, Modifier.weight(1f), { open(release) }, { options = release }) }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    MusicOptionsHost(ui, navController, options) { options = null }
}

/** The artist's other sections: chips, or the Apple look's segments. */
@Composable
private fun SectionChoices(sections: List<ReleaseSection>, chosen: ReleaseSection, onChoose: (ReleaseSection) -> Unit) {
    if (isAppleDesign()) {
        val fits = currentWindowLayout.width - 32.dp >= SegmentWidth * sections.size
        Box((if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState())).padding(horizontal = 16.dp, vertical = 4.dp)) {
            MeloSegmentedControl(
                sections.map { stringResource(it.chip) }, sections.indexOf(chosen), { onChoose(sections[it]) },
                if (fits) Modifier.fillMaxWidth() else Modifier.width(SegmentWidth * sections.size),
            )
        }
    } else LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = if (isBrutalDesign()) 12.dp else 0.dp),
    ) {
        items(sections, key = { it.name }) { MeloChip(stringResource(it.chip), it == chosen, { onChoose(it) }) }
    }
}

private val SegmentWidth = 116.dp
private const val PREFERENCES = "artist_releases"
private const val KEY_AS_LIST = "as_list"
