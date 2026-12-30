/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.components.barInset
import `in`.melo.presentation.components.MeloTopBar
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.presentation.components.MeloPullToRefreshBox
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.R
import `in`.melo.MeloModel
import `in`.melo.data.HistoryEntry
import `in`.melo.data.model.Song
import `in`.melo.data.model.toSong
import `in`.melo.presentation.components.SongOptionsHost
import `in`.melo.presentation.components.subcomps.EnhancedSongListItem
import `in`.melo.ui.theme.GoogleSansRounded
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import `in`.melo.presentation.components.MeloSpinner

/** Every track played, in Melo from any source and on the Spotify account elsewhere, grouped by day. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HistoryScreen(model: MeloModel, navController: NavHostController) {
    val ui = model.ui
    val local by model.listeningHistory.entries.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    var entries by remember { mutableStateOf<List<HistoryEntry>?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Song?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(local, revision) {
        refreshing = entries != null
        try { entries = model.fullListeningHistory() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { entries = local }
        finally { refreshing = false }
    }
    val list = entries.orEmpty()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val songs = remember(list, saved) { list.map { it.track.toSong(it.track.id in saved) } }
    val title = stringResource(R.string.history_title)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val labels = remember(list) {
        val month = `in`.melo.presentation.components.monthLabels()
        `in`.melo.presentation.components.ScrollLabels(list.size) { row -> list.getOrNull(row)?.let { month(it.playedAt) } }
    }
    val today = stringResource(R.string.history_today)
    val yesterday = stringResource(R.string.history_yesterday)
    val zone = ZoneId.systemDefault()
    val dayFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL) }
    val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    fun dayOf(entry: HistoryEntry) = Instant.ofEpochMilli(entry.playedAt).atZone(zone).toLocalDate()
    /** Where each play falls in its day, and how many that day had: the day is one group of rows under Google. */
    val days = remember(list, zone) {
        val byDay = list.map(::dayOf)
        val places = IntArray(list.size)
        byDay.forEachIndexed { i, day -> places[i] = if (i > 0 && byDay[i - 1] == day) places[i - 1] + 1 else 0 }
        val sizes = IntArray(list.size)
        for (i in list.indices.reversed()) sizes[i] = if (i < list.lastIndex && byDay[i + 1] == byDay[i]) sizes[i + 1] else places[i] + 1
        places.zip(sizes)
    }
    fun dayLabel(day: LocalDate) = when (day) {
        LocalDate.now(zone) -> today
        LocalDate.now(zone).minusDays(1) -> yesterday
        else -> day.format(dayFormat).replaceFirstChar { it.titlecase() }
    }

    `in`.melo.presentation.components.MeloPageScaffold(
        topBar = {
            MeloTopBar(
                title = { `in`.melo.presentation.components.MeloBarTitle(title) },
                navigationIcon = {
                    `in`.melo.presentation.components.MeloIconButton(
                        icon = MeloIcons.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.barInset(start = MeloLayout.Space2),
                    )
                },
                actions = {
                    `in`.melo.presentation.components.MeloIconButton(
                        MeloIcons.ShowChart, stringResource(R.string.stats_title),
                        onClick = { navController.navigateSafely(`in`.melo.presentation.navigation.Screen.ListeningStats.route) },
                    )
                    if (local.isNotEmpty()) `in`.melo.presentation.components.MeloIconButton(
                        MeloIcons.DeleteSweep, stringResource(R.string.history_clear), onClick = { clearing = true },
                        modifier = if (`in`.melo.ui.theme.isMaterialDesign() || brutal) Modifier else Modifier.padding(end = 8.dp),
                    )
                },
            )
        },
    ) { inner ->
        MeloPullToRefreshBox(isRefreshing = refreshing, onRefresh = { revision++ }, modifier = Modifier.fillMaxSize(), indicatorTop = inner.calculateTopPadding()) {
            when {
                entries == null && `in`.melo.ui.theme.isMaterialDesign() -> `in`.melo.presentation.material.GoogleRowSkeleton(8, Modifier.padding(inner))
                entries == null && brutal -> `in`.melo.presentation.brutal.BrutalRowSkeleton(8, Modifier.padding(inner))
                entries == null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { MeloSpinner() }
                list.isEmpty() && `in`.melo.ui.theme.isMaterialDesign() -> LazyColumn(Modifier.fillMaxSize(), contentPadding = inner) {
                    item { `in`.melo.presentation.material.GoogleStateView(MeloIcons.History, stringResource(R.string.history_empty), Modifier.padding(top = 48.dp)) }
                }
                list.isEmpty() && brutal -> LazyColumn(Modifier.fillMaxSize(), contentPadding = inner) {
                    item { `in`.melo.presentation.brutal.BrutalStateView(MeloIcons.History, stringResource(R.string.history_empty)) }
                }
                list.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner).padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge)
                }
                else -> Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = if (brutal) PaddingValues(top = inner.calculateTopPadding(), bottom = 120.dp)
                            else PaddingValues(start = 12.dp, end = 12.dp, top = inner.calculateTopPadding() + 4.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(if (brutal) 0.dp else `in`.melo.presentation.components.listSpacing()),
                    ) {
                        itemsIndexed(list, key = { index, entry -> "$index:${entry.playedAt}:${entry.track.id}" }, contentType = { _, _ -> "played" }) { index, entry ->
                            val day = dayOf(entry)
                            val first = index == 0 || dayOf(list[index - 1]) != day
                            if (first && brutal) `in`.melo.presentation.brutal.BrutalGroupStrip(dayLabel(day))
                            else if (first) Text(
                                dayLabel(day), style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = if (index == 0) 4.dp else 16.dp, bottom = 4.dp),
                            )
                            val song = songs[index]
                            val current = stable.currentSong?.id == song.id
                            // Google and Neo-Brutalism list each day as its own group, with the time in the row's second line.
                            if (`in`.melo.ui.theme.isMaterialDesign() || brutal) {
                                val (place, size) = days[index]
                                // The day's strip already rules its first row off.
                                `in`.melo.presentation.components.RowSlot(if (brutal) place + 1 else place, size, gutter = if (brutal) 16.dp else 4.dp) {
                                    EnhancedSongListItem(
                                        song = song,
                                        isPlaying = current && stable.isPlaying,
                                        isCurrentSong = current,
                                        showSourceBadge = true,
                                        supportingText = Instant.ofEpochMilli(entry.playedAt).atZone(zone).format(timeFormat) + " · " + song.displayArtist,
                                        onMoreOptionsClick = { selected = it },
                                        onLongPress = { selected = song },
                                        onClick = { ui.playSongs(songs, song, title) },
                                    )
                                }
                            } else Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    Instant.ofEpochMilli(entry.playedAt).atZone(zone).format(timeFormat),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, softWrap = false,
                                    modifier = Modifier.width(64.dp),
                                )
                                EnhancedSongListItem(
                                    modifier = Modifier.weight(1f),
                                    song = song,
                                    isPlaying = current && stable.isPlaying,
                                    isCurrentSong = current,
                                    showSourceBadge = true,
                                    onMoreOptionsClick = { selected = it },
                                    onLongPress = { selected = song },
                                    onClick = { ui.playSongs(songs, song, title) },
                                )
                            }
                        }
                    }
                    ListScrollBar(listState, labels, inner.calculateTopPadding(), `in`.melo.presentation.components.MiniPlayerHeight + inner.calculateBottomPadding())
                }
            }
        }
    }
    SongOptionsHost(ui, navController, selected, songs, title) { selected = null }
    if (clearing) MeloAlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text(stringResource(R.string.history_clear)) },
        text = { Text(stringResource(R.string.history_clear_message)) },
        confirmButton = { `in`.melo.presentation.components.MeloButton(text = stringResource(R.string.history_clear_confirm), onClick = { clearing = false; scope.launch(kotlinx.coroutines.Dispatchers.IO) { model.listeningHistory.clear() } }, size = `in`.melo.presentation.components.MeloButtonSize.Medium, style = `in`.melo.presentation.components.MeloButtonStyle.Tonal, contentColor = MaterialTheme.colorScheme.error) },
        dismissButton = { `in`.melo.presentation.components.MeloButton(text = stringResource(android.R.string.cancel), onClick = { clearing = false }, size = `in`.melo.presentation.components.MeloButtonSize.Medium, style = `in`.melo.presentation.components.MeloButtonStyle.Text) },
    )
}
