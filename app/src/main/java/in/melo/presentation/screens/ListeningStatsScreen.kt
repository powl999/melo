/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.presentation.components.barInset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import `in`.melo.R
import `in`.melo.data.stats.ActivityBucket
import `in`.melo.data.stats.Granularity
import `in`.melo.data.scrobbling.ScrobbleService
import `in`.melo.data.scrobbling.lastFm
import `in`.melo.data.stats.GenreBreakdown
import `in`.melo.data.stats.ListeningStats
import `in`.melo.data.stats.ListeningStatsStore
import `in`.melo.data.stats.genreBreakdown
import `in`.melo.data.stats.ListeningSummary
import `in`.melo.data.stats.RankedItem
import `in`.melo.data.stats.StatsRange
import `in`.melo.data.stats.bucketize
import `in`.melo.data.stats.summary
import `in`.melo.presentation.components.MeloCard
import `in`.melo.presentation.components.MeloChip
import `in`.melo.presentation.components.MeloIconButton
import `in`.melo.presentation.components.MeloPageScaffold
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.components.MeloTopBar
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.GoogleSansRounded
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.MeloTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private enum class RangeChoice { Last7, Last30, Last90, ThisYear, AllTime, Custom }

/** Where Melo's listening is looked at: totals, activity over time, artists, tracks, albums and habits. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListeningStatsScreen(model: `in`.melo.MeloModel, navController: NavHostController) {
    val context = LocalContext.current
    val store = remember { ListeningStats.store(context) }
    var choice by remember { mutableStateOf(RangeChoice.Last7) }
    var custom by remember { mutableStateOf<StatsRange.Custom?>(null) }
    var picking by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<ListeningSummary?>(null) }
    val range: StatsRange = when (choice) {
        RangeChoice.Last7 -> StatsRange.Last7
        RangeChoice.Last30 -> StatsRange.Last30
        RangeChoice.Last90 -> StatsRange.Last90
        RangeChoice.ThisYear -> StatsRange.ThisYear
        RangeChoice.AllTime -> StatsRange.AllTime
        RangeChoice.Custom -> custom ?: StatsRange.Last7
    }
    LaunchedEffect(range) {
        summary = withContext(Dispatchers.IO) { store.summary(range) }
    }
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val facts = remember { ListeningStats.artistFacts(context) }
    val lastFm = remember { ScrobbleService.LASTFM.lastFm() }
    var photos by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var tags by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    // Pictures of the top artists, looked up once and kept; the rows show the track cover until one is found.
    LaunchedEffect(summary) {
        val names = summary?.artists?.take(PHOTO_LOOKUPS)?.map { it.title }.orEmpty()
        photos = facts.photos(names)
        if (names.isNotEmpty() && facts.resolvePhotos(names)) photos = facts.photos(names)
    }
    // Genres only when asked for, and only with a Last.fm key to ask with.
    LaunchedEffect(summary, settings.statsGenres) {
        val names = summary?.artists?.take(GENRE_LOOKUPS)?.map { it.title }.orEmpty()
        if (!settings.statsGenres || lastFm == null || names.isEmpty()) { tags = emptyMap(); return@LaunchedEffect }
        tags = facts.genres(names)
        if (facts.resolveGenres(names, lastFm)) tags = facts.genres(names)
    }
    val genreUi = GenreUi(
        available = lastFm != null,
        enabled = settings.statsGenres,
        onToggle = { on -> model.ui.updateSettings { it.copy(statsGenres = on) } },
        breakdown = summary?.takeIf { settings.statsGenres && tags.isNotEmpty() }
            ?.let { genreBreakdown(it.artists.take(GENRE_LOOKUPS), tags, it.totalMs) },
    )

    MeloPageScaffold(
        topBar = {
            MeloTopBar(
                title = { `in`.melo.presentation.components.MeloBarTitle(stringResource(R.string.stats_title)) },
                navigationIcon = {
                    MeloIconButton(
                        icon = MeloIcons.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.barInset(start = MeloLayout.Space2),
                    )
                },
            )
        },
    ) { inner ->
        val shown = summary
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = MeloLayout.PageGutter, end = MeloLayout.PageGutter,
                top = inner.calculateTopPadding() + MeloLayout.Space1, bottom = 120.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
        ) {
            item {
                ChipRow {
                    listOf(
                        RangeChoice.Last7 to R.string.stats_range_7,
                        RangeChoice.Last30 to R.string.stats_range_30,
                        RangeChoice.Last90 to R.string.stats_range_90,
                        RangeChoice.ThisYear to R.string.stats_range_year,
                        RangeChoice.AllTime to R.string.stats_range_all,
                        RangeChoice.Custom to R.string.stats_range_custom,
                    ).forEach { (value, label) ->
                        MeloChip(
                            label = stringResource(label), selected = choice == value,
                            onClick = { if (value == RangeChoice.Custom) picking = true else choice = value },
                        )
                    }
                }
            }
            when {
                shown == null -> item { Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { MeloSpinner() } }
                else -> statsContent(shown, store, photos, genreUi)
            }
        }
    }

    if (picking) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                    onClick = {
                        val from = state.selectedStartDateMillis?.let(::utcDay)
                        val to = state.selectedEndDateMillis?.let(::utcDay)
                        if (from != null && to != null) { custom = StatsRange.Custom(from, to); choice = RangeChoice.Custom }
                        picking = false
                    },
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(android.R.string.cancel)) } },
        ) {
            DateRangePicker(state, modifier = Modifier.height(480.dp))
        }
    }
}

/** The date picker answers in milliseconds at UTC midnight. */
private fun utcDay(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

private const val PHOTO_LOOKUPS = 10
private const val GENRE_LOOKUPS = 15

private class GenreUi(val available: Boolean, val enabled: Boolean, val onToggle: (Boolean) -> Unit, val breakdown: GenreBreakdown?)

private fun androidx.compose.foundation.lazy.LazyListScope.statsContent(
    s: ListeningSummary, store: ListeningStatsStore, photos: Map<String, String>, genres: GenreUi,
) {
    item { DataNote(s) }
    if (s.isEmpty) return
    item { Overview(s) }
    item { ActivitySection(s, store) }
    item { RhythmSection(s) }
    if (s.artists.isNotEmpty()) item { RankingSection(R.string.stats_top_artists, s.artists, round = true, highlight = R.string.stats_most_played_artist, photos = photos) }
    if (genres.available) item { GenresSection(genres) }
    if (s.tracks.isNotEmpty()) item { RankingSection(R.string.stats_top_tracks, s.tracks, round = false, highlight = null, extra = s.mostReplayed) }
    if (s.albums.isNotEmpty()) item { RankingSection(R.string.stats_top_albums, s.albums, round = false, highlight = null) }
    item { HabitsSection(s) }
}

@Composable
private fun DataNote(s: ListeningSummary) {
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val since = s.dataSince
    val text = when {
        since == null -> stringResource(R.string.stats_empty)
        s.isEmpty -> stringResource(R.string.stats_empty_period)
        since.isAfter(s.from) -> stringResource(R.string.stats_since, since.format(formatter))
        else -> null
    }
    if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Chips that wrap onto a second line instead of scrolling, so none is cut off or has its outline clipped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
    ) { content() }
}

@Composable
private fun SectionTitle(res: Int) = if (`in`.melo.ui.theme.isBrutalDesign()) `in`.melo.presentation.brutal.BrutalHeading(
    stringResource(res), Modifier.padding(top = MeloLayout.Space2), contentPadding = PaddingValues(0.dp),
) else Text(
    stringResource(res), style = MaterialTheme.typography.titleMedium, fontFamily = GoogleSansRounded,
    modifier = Modifier.padding(top = MeloLayout.Space2),
)

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier, note: String? = null) {
    MeloCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(MeloLayout.Space3), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1)) {
            Text(label, fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, fontSize = MeloTextSize.Heading, fontFamily = GoogleSansRounded, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TileRow(vararg tiles: @Composable (Modifier) -> Unit) {
    // Both tiles take the height of the taller one, so a tile with a note line does not make its row ragged.
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        tiles.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun Overview(s: ListeningSummary) {
    val previous = s.previousMs
    val change = if (previous != null && previous > 0) ((s.totalMs - previous) * 100.0 / previous).roundToInt() else null
    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        TileRow(
            { Tile(stringResource(R.string.stats_total_time), duration(s.totalMs), it, change?.let { c -> stringResource(R.string.stats_vs_previous, c) }) },
            { Tile(stringResource(R.string.stats_tracks_played), "${s.plays}", it, stringResource(R.string.stats_unique, s.uniqueTracks)) },
        )
        TileRow(
            { Tile(stringResource(R.string.stats_avg_daily), duration(s.averageDailyMs), it) },
            { Tile(stringResource(R.string.stats_sessions), "${s.sessions}", it, stringResource(R.string.stats_active_days, s.activeDays)) },
        )
    }
}

@Composable
private fun ActivitySection(s: ListeningSummary, store: ListeningStatsStore) {
    var granularity by remember(s.from, s.to) { mutableStateOf(if (s.days.size > 92) Granularity.Month else Granularity.Day) }
    var byPlays by remember { mutableStateOf(false) }
    var selected by remember(s.from, s.to, granularity) { mutableStateOf<Int?>(null) }
    val buckets = remember(s, granularity) { bucketize(s.days, granularity) }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        SectionTitle(R.string.stats_activity)
        val options = buildList {
            if (s.days.size <= 92) add(Granularity.Day to R.string.stats_by_day)
            if (s.days.size > 7) add(Granularity.Week to R.string.stats_by_week)
            if (s.days.size > 31) add(Granularity.Month to R.string.stats_by_month)
        }
        // A single choice is no choice: the row only shows when there is more than one way to group.
        if (options.size > 1) ChipRow {
            options.forEach { (value, label) -> MeloChip(stringResource(label), granularity == value, { granularity = value }) }
        }
        ChipRow {
            MeloChip(stringResource(R.string.stats_metric_time), !byPlays, { byPlays = false })
            MeloChip(stringResource(R.string.stats_metric_plays), byPlays, { byPlays = true })
        }
        MeloCard {
            Column(Modifier.fillMaxWidth().padding(MeloLayout.Space3), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                val values = buckets.map { if (byPlays) it.plays.toLong() else it.ms }
                BarChart(values, selected, { selected = if (selected == it) null else it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val first = buckets.firstOrNull()
                    val last = buckets.lastOrNull()
                    Text(first?.from?.format(dateFormat).orEmpty(), fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(last?.to?.format(dateFormat).orEmpty(), fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val picked = selected?.let(buckets::getOrNull)
                var detail by remember { mutableStateOf<ListeningSummary?>(null) }
                LaunchedEffect(picked) {
                    detail = null
                    if (picked != null) detail = withContext(Dispatchers.IO) { store.summary(StatsRange.Custom(picked.from, picked.to)) }
                }
                Text(
                    if (picked == null) stringResource(R.string.stats_tap_hint) else bucketText(picked, dateFormat),
                    fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                detail?.takeIf { picked != null && it.tracks.isNotEmpty() }?.let { d ->
                    Text(stringResource(R.string.stats_bucket_top), fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    d.tracks.take(3).forEach { t ->
                        Text(
                            listOfNotNull(t.title, t.subtitle).joinToString(" – ") + " · " + duration(t.ms),
                            fontSize = MeloTextSize.Label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun bucketText(bucket: ActivityBucket, format: DateTimeFormatter): String {
    val range = if (bucket.from == bucket.to) bucket.from.format(format) else "${bucket.from.format(format)} – ${bucket.to.format(format)}"
    return "$range · ${duration(bucket.ms)} · ${stringResource(R.string.stats_plays_count, bucket.plays)}"
}

@Composable
private fun RhythmSection(s: ListeningSummary) {
    var hour by remember(s.from, s.to) { mutableStateOf<Int?>(null) }
    var weekday by remember(s.from, s.to) { mutableStateOf<Int?>(null) }
    val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        SectionTitle(R.string.stats_by_hour)
        MeloCard {
            Column(Modifier.fillMaxWidth().padding(MeloLayout.Space3), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                BarChart(s.hourMs, hour, { hour = if (hour == it) null else it })
                Row(Modifier.fillMaxWidth()) {
                    listOf(0, 6, 12, 18).forEach { h ->
                        Text(
                            LocalTime.of(h, 0).format(timeFormat), Modifier.weight(1f),
                            fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
                Text(
                    hour?.let { "${LocalTime.of(it, 0).format(timeFormat)} · ${duration(s.hourMs[it])}" } ?: stringResource(R.string.stats_tap_hint),
                    fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SectionTitle(R.string.stats_by_weekday)
        MeloCard {
            Column(Modifier.fillMaxWidth().padding(MeloLayout.Space3), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                BarChart(s.weekdayMs, weekday, { weekday = if (weekday == it) null else it })
                Row(Modifier.fillMaxWidth()) {
                    DayOfWeek.entries.forEach { day ->
                        Text(
                            day.getDisplayName(TextStyle.SHORT, currentLocale()), Modifier.weight(1f),
                            fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Text(
                    weekday?.let { "${DayOfWeek.of(it + 1).getDisplayName(TextStyle.FULL, currentLocale())} · ${duration(s.weekdayMs[it])}" }
                        ?: stringResource(R.string.stats_tap_hint),
                    fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RankingSection(
    title: Int, items: List<RankedItem>, round: Boolean, highlight: Int?, extra: RankedItem? = null, photos: Map<String, String> = emptyMap(),
) {
    var byPlays by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    val sorted = remember(items, byPlays) { if (byPlays) items.sortedWith(compareByDescending<RankedItem> { it.plays }.thenByDescending { it.ms }) else items }
    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        SectionTitle(title)
        ChipRow {
            MeloChip(stringResource(R.string.stats_rank_by_time), !byPlays, { byPlays = false })
            MeloChip(stringResource(R.string.stats_rank_by_plays), byPlays, { byPlays = true })
        }
        if (highlight != null) sorted.firstOrNull()?.let { top ->
            Text(stringResource(highlight, top.title), fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (extra != null) Text(
            stringResource(R.string.stats_most_replayed, extra.title, extra.plays),
            fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MeloCard {
            Column(Modifier.fillMaxWidth().padding(vertical = MeloLayout.Space1)) {
                sorted.take(if (all) 50 else 5).forEachIndexed { index, item -> RankRow(index + 1, item, round, photos[item.title.trim().lowercase()]) }
                if (sorted.size > 5) Text(
                    stringResource(if (all) R.string.stats_show_less else R.string.stats_show_more),
                    fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().clickable { all = !all }.padding(MeloLayout.Space3),
                )
            }
        }
    }
}

@Composable
private fun RankRow(rank: Int, item: RankedItem, round: Boolean, photo: String? = null) {
    Row(
        // One row height for artists, tracks and albums, whatever lines each has.
        Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
    ) {
        Text("$rank", fontSize = MeloTextSize.Body, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        val shape = if (round) CircleShape else RoundedCornerShape(MeloLayout.CornerSmall)
        Box(Modifier.size(48.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            (photo ?: item.artwork)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, fontSize = MeloTextSize.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.subtitle?.let { Text(it, fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Text(
                stringResource(R.string.stats_row_detail, item.plays, duration(item.ms), (item.share * 100).roundToInt()),
                fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
        }
    }
}

@Composable
private fun HabitsSection(s: ListeningSummary) {
    val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val locale = currentLocale()
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val none = "–"
    val nightShare = if (s.totalMs > 0) (s.nightMs * 100.0 / s.totalMs).roundToInt() else 0
    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        SectionTitle(R.string.stats_habits)
        TileRow(
            { Tile(stringResource(R.string.stats_peak_hour), s.peakHour?.let { LocalTime.of(it, 0).format(timeFormat) } ?: none, it) },
            { Tile(stringResource(R.string.stats_busiest_weekday), s.busiestWeekday?.getDisplayName(TextStyle.FULL, currentLocale()) ?: none, it) },
        )
        TileRow(
            { Tile(stringResource(R.string.stats_longest_streak), "${s.longestStreak}", it) },
            { Tile(stringResource(R.string.stats_avg_session), duration(s.averageSessionMs), it) },
        )
        TileRow(
            { Tile(stringResource(R.string.stats_busiest_month), s.busiestMonth?.atDay(1)?.format(monthFormat) ?: none, it) },
            { Tile(stringResource(R.string.stats_night_day), stringResource(R.string.stats_night_day_value, nightShare, 100 - nightShare), it, stringResource(R.string.stats_night_day_note)) },
        )
    }
}

@Composable
private fun GenresSection(ui: GenreUi) {
    Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        SectionTitle(R.string.stats_genres)
        MeloCard {
            Column(Modifier.fillMaxWidth().padding(MeloLayout.Space3), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                if (!ui.available) {
                    Text(stringResource(R.string.stats_genres_unavailable), fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    return@Column
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.stats_genres_optin), fontSize = MeloTextSize.Body)
                        Text(stringResource(R.string.stats_genres_optin_body), fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (`in`.melo.ui.theme.isBrutalDesign()) `in`.melo.ui.glass.MeloSwitch(checked = ui.enabled, onCheckedChange = ui.onToggle)
                    else androidx.compose.material3.Switch(checked = ui.enabled, onCheckedChange = ui.onToggle)
                }
                if (ui.enabled) {
                    val breakdown = ui.breakdown
                    if (breakdown == null || breakdown.genres.isEmpty()) {
                        Text(stringResource(R.string.stats_genres_loading), fontSize = MeloTextSize.Label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        breakdown.genres.forEach { g ->
                            Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(g.name, fontSize = MeloTextSize.Body)
                                    Text("${(g.share * 100).roundToInt()}% · ${duration(g.ms)}", fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Box(Modifier.fillMaxWidth().height(6.dp).clip(MeloLayout.PillShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                    Box(Modifier.fillMaxWidth(g.share.coerceIn(0.02f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                                }
                            }
                        }
                        Text(stringResource(R.string.stats_genres_coverage, (breakdown.coverage * 100).roundToInt()), fontSize = MeloTextSize.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Bars scaled to the largest value; tapping one selects it. Empty periods draw a flat baseline. */
@Composable
private fun BarChart(values: List<Long>, selected: Int?, onSelect: (Int) -> Unit) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val color = MaterialTheme.colorScheme.primary
    val gap = if (values.size > 40) 1.dp else 3.dp
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { index, value ->
            Box(Modifier.weight(1f).fillMaxHeight().clickable { onSelect(index) }, contentAlignment = Alignment.BottomCenter) {
                val fraction = (value.toFloat() / max).coerceIn(0f, 1f).coerceAtLeast(0.02f)
                Spacer(
                    Modifier.fillMaxWidth().fillMaxHeight(fraction)
                        .then(if (`in`.melo.ui.theme.isBrutalDesign()) Modifier else Modifier.clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                        .background(if (selected == null || selected == index) color else color.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

@Composable
private fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes >= 60 -> stringResource(R.string.stats_duration_hm, (minutes / 60).toInt(), (minutes % 60).toInt())
        minutes >= 1 -> stringResource(R.string.stats_duration_m, minutes.toInt())
        ms > 0 -> stringResource(R.string.stats_duration_under_minute)
        else -> stringResource(R.string.stats_duration_m, 0)
    }
}

/** The app's locale, read so that a language change redraws the names of days and months. */
@Composable
private fun currentLocale(): Locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
