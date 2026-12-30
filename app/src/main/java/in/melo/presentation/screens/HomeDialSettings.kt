/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.presentation.components.MenuBreak
import `in`.melo.presentation.components.MenuLine
import `in`.melo.presentation.components.MenuPageTitle
import androidx.compose.runtime.saveable.rememberSaveable
import `in`.melo.presentation.icons.MeloIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import `in`.melo.presentation.components.MeloBottomSheet as ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.preferences.AppSettings
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SmartImageCompactListTargetSize
import `in`.melo.ui.theme.MeloLayout
import org.json.JSONArray
import sh.calvin.reorderable.ReorderableColumn

internal fun decodeDialOrder(encoded: String): List<String> = runCatching {
    val values = JSONArray(encoded)
    (0 until values.length()).mapNotNull { values.optString(it).takeIf(String::isNotBlank) }
}.getOrDefault(emptyList())

internal fun encodeDialOrder(ids: List<String>): String = JSONArray(ids.distinct()).toString()

internal fun orderDialItems(items: List<Music>, encoded: String): List<Music> {
    val index = decodeDialOrder(encoded).withIndex().associate { it.value to it.index }
    return items.withIndex().sortedWith(
        compareBy<IndexedValue<Music>> { index[it.value.id] ?: Int.MAX_VALUE }.thenBy { it.index },
    ).map(IndexedValue<Music>::value)
}

internal fun orderDialEntries(entries: List<HomeSpeedDialEntry>, encoded: String): List<HomeSpeedDialEntry> {
    val index = decodeDialOrder(encoded).withIndex().associate { it.value to it.index }
    return entries.withIndex().sortedWith(
        compareBy<IndexedValue<HomeSpeedDialEntry>> { index[it.value.item.id] ?: Int.MAX_VALUE }.thenBy { it.index },
    ).map(IndexedValue<HomeSpeedDialEntry>::value)
}

/**
 * Home's menu: Speed Dial on or off and where its tiles come from, the pins' order, then the pages
 * that hold everything else. The tile source is a page of its own that Back leaves.
 */
@Composable
internal fun HomeMenuContent(
    settings: AppSettings,
    spotifyConnected: Boolean,
    onSettingsChange: ((AppSettings.() -> AppSettings) -> Unit),
    /** Null with fewer than two pins, which have no order. */
    onReorderPins: (() -> Unit)?,
    /** For the looks whose menu offers it. */
    onRefresh: (() -> Unit)?,
    onCustomizeForYou: () -> Unit,
    onAllSettings: () -> Unit,
) {
    var choosingSource by rememberSaveable { mutableStateOf(false) }
    val sources = listOf(
        Triple(AppSettings.DIAL_SOURCE_HISTORY, R.string.home_dial_source_history, MeloIcons.History),
        Triple(AppSettings.DIAL_SOURCE_YOUTUBE, R.string.home_dial_source_youtube, MeloIcons.PlayArrow),
        Triple(AppSettings.DIAL_SOURCE_SPOTIFY, R.string.home_dial_source_spotify, MeloIcons.MusicNote),
    )
    Column(Modifier.fillMaxWidth()) {
        if (choosingSource) {
            androidx.activity.compose.BackHandler { choosingSource = false }
            MenuPageTitle(stringResource(R.string.home_dial_source)) { choosingSource = false }
            sources.forEach { (key, name, icon) ->
                val chosen = settings.homeDialSource == key
                val usable = key != AppSettings.DIAL_SOURCE_SPOTIFY || spotifyConnected
                MenuLine(
                    stringResource(name), if (chosen) MeloIcons.Check else icon, chosen = chosen, enabled = usable,
                    value = if (chosen) stringResource(R.string.home_menu_in_use) else null,
                    reason = if (usable) null else stringResource(R.string.home_menu_connect_spotify),
                    leads = false,
                ) { onSettingsChange { copy(homeDialSource = key) } }
            }
            return@Column
        }
        MenuLine(stringResource(R.string.home_dial_speed_dial), MeloIcons.Rows, checked = settings.homeSpeedDialEnabled, leads = false, first = true) {
            onSettingsChange { copy(homeSpeedDialEnabled = !homeSpeedDialEnabled) }
        }
        if (settings.homeSpeedDialEnabled) MenuLine(
            stringResource(R.string.home_dial_source), MeloIcons.Album,
            value = sources.firstOrNull { it.first == settings.homeDialSource }?.let { stringResource(it.second) },
        ) { choosingSource = true }
        if (onReorderPins != null) MenuLine(stringResource(R.string.home_menu_reorder_pins), MeloIcons.PushPin, onClick = onReorderPins)
        MenuBreak()
        if (onRefresh != null) MenuLine(stringResource(R.string.spotify_playlist_refresh), MeloIcons.Refresh, leads = false, first = true, onClick = onRefresh)
        MenuLine(stringResource(R.string.for_you_customize), MeloIcons.Tune, first = onRefresh == null, onClick = onCustomizeForYou)
        MenuLine(stringResource(R.string.home_menu_all_settings), MeloIcons.Settings, onClick = onAllSettings)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeDialSettingsSheet(
    title: String,
    items: List<Music>,
    order: String,
    onOrderChange: (String) -> Unit,
    onDismiss: () -> Unit,
    pinnedIds: Set<String> = emptySet(),
    onTogglePin: ((Music) -> Unit)? = null,
) {
    var ordered by remember(items, order) { mutableStateOf(orderDialItems(items, order)) }
    LaunchedEffect(items, order) { ordered = orderDialItems(items, order) }
    `in`.melo.presentation.components.MeloBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MeloLayout.PageGutter)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.home_dial_reorder), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.home_dial_reorder_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (ordered.isEmpty()) {
                Text(stringResource(R.string.home_dial_no_items), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                ReorderableColumn(
                    list = ordered,
                    onSettle = { from, to ->
                        ordered = ordered.toMutableList().apply { add(to, removeAt(from)) }
                        onOrderChange(encodeDialOrder(ordered.map(Music::id)))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
                ) { _, item, _ ->
                    key(item.id) {
                        ReorderableItem {
                            `in`.melo.presentation.components.MeloCard(
                                color = `in`.melo.presentation.components.pageCardColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = MeloLayout.PanelShape,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                                ) {
                                    SmartImage(
                                        model = item.imageUrl,
                                        contentDescription = null,
                                        shape = MeloLayout.CardShape,
                                        contentScale = ContentScale.Crop,
                                        targetSize = SmartImageCompactListTargetSize,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            item.subtitle.ifBlank { item.kind.label },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (onTogglePin != null) {
                                        `in`.melo.presentation.components.MeloRowIconButton(onClick = { onTogglePin(item) }) {
                                            Icon(
                                                MeloIcons.PushPin,
                                                contentDescription = stringResource(
                                                    if (item.id in pinnedIds) R.string.pin_remove else R.string.pin_add,
                                                ),
                                                tint = if (item.id in pinnedIds) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    `in`.melo.presentation.components.MeloRowIconButton(onClick = {}, modifier = Modifier.draggableHandle()) {
                                        Icon(MeloIcons.DragHandle, stringResource(R.string.reorder))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
