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
import `in`.melo.presentation.icons.MeloIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import `in`.melo.presentation.components.meloPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import `in`.melo.R
import `in`.melo.MeloModel
import `in`.melo.playback.CachedAudio
import `in`.melo.ui.theme.GoogleSansRounded
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.presentation.components.MeloProgressBar

private enum class CacheSort { RECENT, SIZE, TITLE }

/** What the size slider offers, from a few hours of listening to a very large collection. */
private val SIZE_STEPS_MB = listOf(512, 1024, 2048, 4096, 8192, 16384, 32768)
private const val MAX_PRELOADED_TRACKS = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioCacheScreen(model: MeloModel, navController: NavHostController) {
    val scope = rememberCoroutineScope()
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    var entries by remember { mutableStateOf<List<CachedAudio>>(emptyList()) }
    var used by remember { mutableLongStateOf(0L) }
    var free by remember { mutableLongStateOf(0L) }
    var revision by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf(CacheSort.RECENT) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(revision, settings.audioCacheLimitMb) {
        while (true) {
        withContext(Dispatchers.IO) {
            entries = model.ui.audioCacheEntries()
            used = model.ui.audioCacheBytes()
            free = model.ui.freeStorageBytes()
        }
        selected = selected.intersect(entries.map { it.track.id }.toSet())
        kotlinx.coroutines.delay(2_000)
        }
    }
    val sorted = remember(entries, sort) {
        when (sort) {
            CacheSort.RECENT -> entries.sortedByDescending(CachedAudio::lastPlayedMs)
            CacheSort.SIZE -> entries.sortedByDescending(CachedAudio::sizeBytes)
            CacheSort.TITLE -> entries.sortedBy { it.track.title.lowercase() }
        }
    }
    `in`.melo.presentation.components.MeloPageScaffold(
        topBar = {
            MeloTopBar(
                title = { `in`.melo.presentation.components.MeloBarTitle(stringResource(R.string.audio_cache_title)) },
                navigationIcon = {
                    `in`.melo.presentation.components.MeloIconButton(
                        icon = MeloIcons.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.barInset(start = MeloLayout.Space2),
                    )
                },
            )
        },
    ) { inner ->
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = inner.calculateTopPadding() + 8.dp, bottom = 48.dp + inner.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
            ) {
                item {
                    UsageCard(used, settings.audioCacheLimitMb * MB, free, entries)
                }
                item {
                    `in`.melo.presentation.components.MeloGroupedList {
                    var position by remember(settings.audioCacheLimitMb) {
                        mutableFloatStateOf(SIZE_STEPS_MB.indexOfFirst { it >= settings.audioCacheLimitMb }.coerceAtLeast(0).toFloat())
                    }
                    SliderSettingsItem(
                        label = stringResource(R.string.audio_cache_limit),
                        value = position,
                        valueRange = 0f..SIZE_STEPS_MB.lastIndex.toFloat(),
                        steps = SIZE_STEPS_MB.size - 2,
                        onValueChange = { position = it },
                        onValueChangeFinished = { model.ui.setAudioCacheLimit(SIZE_STEPS_MB[position.roundToInt()]) },
                        valueText = { formatSize(SIZE_STEPS_MB[it.roundToInt()] * MB) },
                    )
                    SwitchSettingItem(
                        stringResource(R.string.audio_cache_played_title),
                        stringResource(R.string.audio_cache_played_description),
                        settings.cachePlayedTracks,
                        { enabled -> model.ui.updateSettings { it.copy(cachePlayedTracks = enabled) } },
                        leadingIcon = null,
                    )
                    SwitchSettingItem(
                        stringResource(R.string.audio_cache_preload_enabled_title),
                        stringResource(R.string.audio_cache_preload_enabled_description),
                        settings.preloadUpcomingTracks,
                        { enabled -> model.ui.updateSettings { it.copy(preloadUpcomingTracks = enabled) } },
                        leadingIcon = null,
                    )
                    SwitchSettingItem(stringResource(R.string.audio_cache_mobile), stringResource(R.string.audio_cache_mobile_description), settings.preloadOnMobile,
                        { enabled -> model.ui.updateSettings { it.copy(preloadOnMobile = enabled) } }, leadingIcon = null,
                        enabled = settings.preloadUpcomingTracks)
                    var count by remember(settings.preloadTracks) { mutableFloatStateOf(settings.preloadTracks.toFloat()) }
                    SliderSettingsItem(
                        label = stringResource(R.string.audio_cache_preload),
                        value = count,
                        valueRange = 1f..MAX_PRELOADED_TRACKS.toFloat(),
                        steps = MAX_PRELOADED_TRACKS - 2,
                        onValueChange = { count = it },
                        onValueChangeFinished = { model.ui.updateSettings { s -> s.copy(preloadTracks = count.roundToInt()) } },
                        valueText = { it.roundToInt().toString() },
                        enabled = settings.preloadUpcomingTracks,
                    )
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        `in`.melo.presentation.components.MeloChip(stringResource(R.string.audio_cache_sort_recent), sort == CacheSort.RECENT, { sort = CacheSort.RECENT })
                        `in`.melo.presentation.components.MeloChip(stringResource(R.string.audio_cache_sort_size), sort == CacheSort.SIZE, { sort = CacheSort.SIZE })
                        `in`.melo.presentation.components.MeloChip(stringResource(R.string.audio_cache_sort_title), sort == CacheSort.TITLE, { sort = CacheSort.TITLE })
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        `in`.melo.presentation.components.MeloButton(
                            text = stringResource(R.string.audio_cache_remove_selected, selected.size),
                            modifier = Modifier.weight(1f),
                            size = `in`.melo.presentation.components.MeloButtonSize.Medium,
                            enabled = selected.isNotEmpty(),
                            onClick = {
                                val ids = selected
                                scope.launch {
                                    withContext(Dispatchers.IO) { model.ui.removeFromAudioCache(ids) }
                                    selected = emptySet()
                                    revision++
                                }
                            },
                        )
                        `in`.melo.presentation.components.MeloButton(
                            text = stringResource(R.string.audio_cache_select_all),
                            modifier = Modifier.weight(1f),
                            size = `in`.melo.presentation.components.MeloButtonSize.Medium,
                            style = `in`.melo.presentation.components.MeloButtonStyle.Tonal,
                            enabled = entries.isNotEmpty(),
                            onClick = {
                                selected = if (selected.size == entries.size) emptySet() else entries.map { it.track.id }.toSet()
                            },
                        )
                    }
                }
                items(sorted, key = { it.track.id }) { entry ->
                    CachedTrackRow(entry, entry.track.id in selected) {
                        selected = if (entry.track.id in selected) selected - entry.track.id else selected + entry.track.id
                    }
                }
            }
            ListScrollBar(listState, top = inner.calculateTopPadding(), bottom = inner.calculateBottomPadding())
        }
    }
}

@Composable
private fun UsageCard(used: Long, limit: Long, free: Long, entries: List<CachedAudio>) {
    `in`.melo.presentation.components.MeloCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MeloLayout.PanelShape,
        color = `in`.melo.presentation.components.pageCardColor(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.audio_cache_usage, formatSize(used), formatSize(limit)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            MeloProgressBar(
                progress = { (used.toFloat() / limit.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.audio_cache_summary, entries.count { it.isComplete }, entries.count { !it.isComplete }, formatSize(free)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CachedTrackRow(entry: CachedAudio, selected: Boolean, onToggle: () -> Unit) {
    // The theme's card, as the usage card above it.
    Surface(
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.fillMaxWidth()
            .meloPanel(MeloLayout.CardShape, if (selected) MaterialTheme.colorScheme.secondaryContainer else `in`.melo.presentation.components.pageCardColor(MaterialTheme.colorScheme.surfaceContainer))
            .clip(MeloLayout.CardShape).clickable(onClick = onToggle),
    ) {
        Row(Modifier.padding(MeloLayout.Space3), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(MeloLayout.ArtworkShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    selected -> Icon(MeloIcons.Check, stringResource(R.string.audio_cache_selected), tint = MaterialTheme.colorScheme.primary)
                    entry.track.imageUrl != null -> AsyncImage(entry.track.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else -> Icon(MeloIcons.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    entry.track.title.ifEmpty { stringResource(R.string.audio_cache_unknown_track) },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.track.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(entryDetail(entry), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun entryDetail(entry: CachedAudio): String {
    val size = formatSize(entry.sizeBytes)
    val state = if (entry.isComplete) stringResource(R.string.audio_cache_complete)
    else stringResource(R.string.audio_cache_partial, (entry.sizeBytes * 100 / entry.expectedBytes.coerceAtLeast(1)).toInt())
    val heard = if (entry.lastPlayedMs > 0) {
        android.text.format.DateUtils.getRelativeTimeSpanString(
            entry.lastPlayedMs, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    } else stringResource(R.string.audio_cache_preloaded)
    return "$size · $state · $heard"
}

private const val MB = 1024L * 1024
