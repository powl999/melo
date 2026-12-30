/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.presentation.components.barInset
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import `in`.melo.data.YouTubeExploreState
import `in`.melo.data.isPodcastSearchContainer
import `in`.melo.presentation.brutal.Brutal
import `in`.melo.presentation.brutal.BrutalSkeleton
import `in`.melo.presentation.brutal.BrutalTextKey
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.MeloBarTitle
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.components.MeloIconButton
import `in`.melo.presentation.components.MeloMessageState
import `in`.melo.presentation.components.MeloPageScaffold
import `in`.melo.presentation.components.MeloRowIconButton
import `in`.melo.presentation.components.MeloSectionHeader
import `in`.melo.presentation.components.MeloTopBar
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.RowSlot
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SmartImageListTargetSize
import `in`.melo.presentation.components.SourceBadge
import `in`.melo.presentation.components.player.rememberMeshPalette
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.material.GoogleSkeleton
import `in`.melo.presentation.navigation.openMusic
import `in`.melo.ui.theme.LocalMeloDarkTheme
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.separator

/** How many old searches the Search page itself shows; the rest are a page away. */
internal const val RECENT_SEARCHES_SHOWN = 3

/** Moods the Melo and Apple looks show under the old searches. */
private const val MOOD_TILES = 8

/** With no old searches the moods have the page, so there are more of them. */
private const val MOOD_TILES_ALONE = 12

/** What goes at the end of the old searches' heading. */
internal enum class RecentsAction { SEE_ALL, CLEAR }

/** A page of its own for the rest when they don't all fit; otherwise the few there are can be cleared in place. */
internal fun recentsAction(count: Int): RecentsAction = if (count > RECENT_SEARCHES_SHOWN) RecentsAction.SEE_ALL else RecentsAction.CLEAR

/** Old searches put back after "Clear all", under anything opened since, in the order they had. */
internal fun restoredSearches(now: List<Music>, cleared: List<Music>, most: Int): List<Music> =
    (now + cleared.filter { old -> now.none { it.id == old.id } }).take(most)

/** What stands where the moods go. */
internal enum class MoodsState { READY, LOADING, UNAVAILABLE }

/** [asked] is false until the page has asked for the moods, so nothing is called missing before that. */
internal fun moodsState(explore: YouTubeExploreState, online: Boolean, asked: Boolean): MoodsState = when {
    explore.sections.any { it.categories.isNotEmpty() } -> MoodsState.READY
    explore.error != null || !online -> MoodsState.UNAVAILABLE
    explore.loading || !asked -> MoodsState.LOADING
    else -> MoodsState.UNAVAILABLE
}

/** The words with an arrow at the end of a heading, which open the whole of what the heading is over. */
@Composable
internal fun HeadingLink(text: String, onClick: () -> Unit) {
    if (isBrutalDesign()) {
        BrutalTextKey(text, onClick, color = Brutal.ink)
        return
    }
    val color = if (isMaterialDesign() || isAppleDesign()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.label
    if (isMaterialDesign()) TextButton(onClick) {
        Text(text, color = color)
        Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(20.dp), tint = color)
    } else Row(
        Modifier.clip(MeloLayout.PillShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = MeloLayout.ControlSize).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
        Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(12.dp), tint = color)
    }
}

/** The heading's end over the old searches: "See all", or "Clear all" when they are all in view. */
@Composable
internal fun RecentsHeadingEnd(count: Int, onSeeAll: () -> Unit, onClearAll: () -> Unit) = when (recentsAction(count)) {
    RecentsAction.SEE_ALL -> HeadingLink(stringResource(R.string.search_see_all), onSeeAll)
    RecentsAction.CLEAR -> ClearSearches(onClearAll)
}

@Composable
private fun ClearSearches(onClearAll: () -> Unit) {
    val label = stringResource(R.string.search_action_clear_all)
    when {
        isBrutalDesign() -> BrutalTextKey(label, onClearAll, color = Brutal.ink)
        isMaterialDesign() -> TextButton(onClearAll) { Text(label) }
        else -> MeloButton(label, onClearAll, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
    }
}

/** Search before anything is typed, in the Melo and Apple looks: the last old searches, then moods and genres. */
@Composable
internal fun SearchIdle(
    history: List<Music>,
    explore: YouTubeExploreState,
    online: Boolean,
    state: MoodsState,
    onOpen: (Music) -> Unit,
    onDelete: (Music) -> Unit,
    onSeeAll: () -> Unit,
    onClearAll: () -> Unit,
    onMood: (YouTubeExploreCategory) -> Unit,
    onMoodVisible: (YouTubeExploreCategory) -> Unit,
    onAllMoods: () -> Unit,
    onRetry: () -> Unit,
    bottomPadding: Dp,
) {
    val shown = history.take(RECENT_SEARCHES_SHOWN)
    val moods = remember(explore.sections, shown.isEmpty()) {
        explore.sections.flatMap { it.categories }.distinctBy { it.key }.take(if (shown.isEmpty()) MOOD_TILES_ALONE else MOOD_TILES)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)) {
        if (shown.isNotEmpty()) {
            item(key = "history_title") {
                MeloSectionHeader(stringResource(R.string.search_recent), contentPadding = PaddingValues(start = 16.dp, end = 8.dp)) {
                    RecentsHeadingEnd(history.size, onSeeAll, onClearAll)
                }
            }
            itemsIndexed(shown, key = { _, item -> "history_${item.kind}_${item.id}" }, contentType = { _, _ -> "search_history" }) { index, item ->
                OldSearchRow(item, index < shown.lastIndex, { onOpen(item) }, { onDelete(item) }, Modifier.animateItem())
            }
        }
        item(key = "moods_title") {
            MeloSectionHeader(
                stringResource(R.string.explore_title), Modifier.padding(top = if (shown.isEmpty()) 0.dp else 14.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
            ) { if (state == MoodsState.READY) HeadingLink(stringResource(R.string.search_all_moods), onAllMoods) }
        }
        item(key = "moods") {
            if (state == MoodsState.UNAVAILABLE) MoodsUnavailable(online, explore.error, onRetry)
            else MoodTiles(if (state == MoodsState.READY) moods else null, onMood, onMoodVisible, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
    }
}

/** Explore could not be read: why, and another try. The old searches above it keep working. */
@Composable
internal fun MoodsUnavailable(online: Boolean, error: String?, onRetry: () -> Unit) = MeloMessageState(
    title = stringResource(R.string.explore_unavailable),
    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    message = if (online) error ?: stringResource(R.string.explore_empty_body) else stringResource(R.string.search_explore_offline),
    icon = MeloIcons.CloudOff,
    action = stringResource(R.string.melo_retry),
    onAction = onRetry,
)

/** Google's and Neo-Brutalism's blocks while the moods are being read. */
@Composable
internal fun MoodsPlaceholder(height: Dp) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    repeat(3) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) {
                if (isBrutalDesign()) BrutalSkeleton(Modifier.weight(1f).height(height)) else GoogleSkeleton(Modifier.weight(1f).height(height))
            }
        }
    }
}

/** One old search: its picture, what it is and whose, and a button that forgets it. */
@Composable
private fun OldSearchRow(item: Music, ruled: Boolean, onOpen: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val rule = MaterialTheme.colorScheme.separator
    Box(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(start = 16.dp, end = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            SmartImage(
                model = item.imageUrl, contentDescription = null, targetSize = SmartImageListTargetSize,
                shape = if (item.kind == MusicKind.Artist) MeloLayout.ArtistShape else MeloLayout.ArtworkShape,
                modifier = Modifier.size(MeloLayout.ArtList),
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    searchHistorySource(item)?.takeIf { LocalSourceBadges.current }?.let {
                        SourceBadge(it, Modifier.padding(end = MeloLayout.Space2), MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(searchHistoryLine(item), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MeloRowIconButton(onClick = onDelete) {
                Icon(MeloIcons.Close, stringResource(R.string.search_cd_delete_search_history_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MeloAlpha.Secondary))
            }
        }
        if (ruled && isAppleDesign()) Box(
            Modifier.align(Alignment.BottomEnd).fillMaxWidth().padding(start = MeloLayout.ArtList + 12.dp, end = 12.dp)
                .height(MeloLayout.Hairline).background(rule),
        )
    }
}

/** The moods, two across on a phone; [moods] is null while they are being read. */
@Composable
private fun MoodTiles(
    moods: List<YouTubeExploreCategory>?, onMood: (YouTubeExploreCategory) -> Unit, onVisible: (YouTubeExploreCategory) -> Unit, modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val gap = 10.dp
    val columns = ((maxWidth + gap) / (170.dp + gap)).toInt().coerceIn(2, 6)
    val height = if (isAppleDesign()) 98.dp else 74.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        if (moods == null) repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(columns) {
                    Box(Modifier.weight(1f).height(height).clip(if (isAppleDesign()) MeloLayout.CardShape else MeloLayout.PanelShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                }
            }
        } else moods.chunked(columns).forEach { line ->
            // Tiles side by side are as tall as the one whose name needs the most room.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                line.forEach { mood ->
                    LaunchedEffect(mood.key, mood.imageUrl) { if (mood.imageUrl == null) onVisible(mood) }
                    val tile = Modifier.weight(1f).fillMaxHeight().heightIn(min = height)
                    if (isAppleDesign()) PictureMood(mood, tile) { onMood(mood) } else TintedMood(mood, tile) { onMood(mood) }
                }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun moodColor(mood: YouTubeExploreCategory): Color = mood.stripeColor?.let { Color(it) } ?: exploreFallbackColor(mood.title)

/** The picture edge to edge, its name at the foot over a shade that keeps it readable on any picture. */
@Composable
private fun PictureMood(mood: YouTubeExploreCategory, modifier: Modifier, onClick: () -> Unit) {
    val base = remember(mood.key, mood.stripeColor) { moodColor(mood) }
    Box(modifier.clip(MeloLayout.CardShape).background(base).clickable(role = Role.Button, onClick = onClick)) {
        mood.imageUrl?.let { SmartImage(it, contentDescription = null, modifier = Modifier.matchParentSize(), placeHolderBackgroundColor = base) }
        Box(Modifier.matchParentSize().background(MoodShade))
        Text(
            mood.title, Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, top = 40.dp, bottom = 10.dp),
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

private val MoodShade = Brush.verticalGradient(0.15f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))

/** Glass washed in the picture's colours, with the picture small and round at its end. Large text has the room to itself. */
@Composable
private fun TintedMood(mood: YouTubeExploreCategory, modifier: Modifier, onClick: () -> Unit) {
    val dark = LocalMeloDarkTheme.current
    val base = remember(mood.key, mood.stripeColor) { moodColor(mood) }
    val art = if (mood.imageUrl != null) rememberMeshPalette(mood.imageUrl).art else emptyList()
    val wash = remember(base, art, dark) {
        val tones = art.ifEmpty { listOf(base) }.map { moodTone(it, dark) }
        Brush.linearGradient(if (tones.size > 1) tones else listOf(tones[0], lerp(tones[0], if (dark) Color.Black else Color.White, 0.35f)))
    }
    val pictured = mood.imageUrl != null && LocalDensity.current.fontScale < 1.3f
    Row(
        modifier.clip(MeloLayout.PanelShape).background(wash)
            .border(MeloLayout.Hairline, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), MeloLayout.PanelShape)
            .clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            mood.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            color = if (dark) Color.White else Color.Black, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (pictured) SmartImage(mood.imageUrl, contentDescription = null, targetSize = SmartImageListTargetSize, shape = MeloLayout.ArtistShape, modifier = Modifier.size(42.dp))
    }
}

/** A picture's colour as a ground for text: deep enough for white in dark, pale enough for black in light. */
internal fun moodTone(color: Color, dark: Boolean): Color {
    var tone = color.copy(alpha = 1f)
    repeat(12) {
        if (if (dark) tone.luminance() <= 0.12f else tone.luminance() >= 0.5f) return tone
        tone = lerp(tone, if (dark) Color.Black else Color.White, 0.18f)
    }
    return tone
}

/** Every old search, with "Clear all" and its Undo. */
@Composable
fun RecentSearchesScreen(model: MeloModel, navController: NavHostController) {
    val ui = model.ui
    val all by ui.searchHistory.collectAsStateWithLifecycle()
    val history = remember(all) { all.filterNot { it.isPodcastSearchContainer() } }
    val open: (Music) -> Unit = { item ->
        ui.rememberSearchResult(item)
        if (item.kind == MusicKind.Track) ui.playTrack(item) else navController.openMusic(ui, item)
    }
    val google = isMaterialDesign()
    val brutal = isBrutalDesign()
    MeloPageScaffold(
        topBar = {
            MeloTopBar(
                title = { MeloBarTitle(stringResource(R.string.search_recent_searches)) },
                navigationIcon = {
                    MeloIconButton(MeloIcons.ArrowBack, stringResource(R.string.common_back), onClick = { navController.popBackStack() },
                        modifier = Modifier.barInset(start = MeloLayout.Space2))
                },
                actions = { if (history.isNotEmpty()) ClearSearches(ui::clearSearchHistory) },
            )
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = inner.calculateTopPadding() + 4.dp, bottom = inner.calculateBottomPadding() + MiniPlayerHeight + 40.dp),
        ) {
            if (history.isEmpty()) item(key = "empty") {
                MeloMessageState(
                    stringResource(R.string.search_recent_empty_title), Modifier.fillMaxWidth().padding(top = 72.dp),
                    message = stringResource(R.string.search_recent_empty_body), icon = MeloIcons.History,
                )
            }
            itemsIndexed(history, key = { _, item -> "history_${item.kind}_${item.id}" }, contentType = { _, _ -> "search_history" }) { index, item ->
                if (google || brutal) RowSlot(index, history.size, Modifier.animateItem()) { LookSearchRow(item, { open(item) }) { ui.forgetSearch(item) } }
                else OldSearchRow(item, index < history.lastIndex, { open(item) }, { ui.forgetSearch(item) }, Modifier.animateItem())
            }
        }
    }
}

/** An old search as Google's and Neo-Brutalism's lists have it. */
@Composable
internal fun LookSearchRow(item: Music, onOpen: () -> Unit, onDelete: () -> Unit) {
    val badge: (@Composable () -> Unit)? = searchHistorySource(item)?.takeIf { LocalSourceBadges.current }?.let { { SourceBadge(it) } }
    val forget = stringResource(R.string.search_cd_delete_search_history_item)
    if (isBrutalDesign()) `in`.melo.presentation.brutal.BrutalArtworkRow(
        title = item.title, subtitle = searchHistoryLine(item), image = item.imageUrl, onClick = onOpen, round = item.kind == MusicKind.Artist, badge = badge,
    ) { `in`.melo.presentation.brutal.BareKey(MeloIcons.Close, forget, onDelete) }
    else `in`.melo.presentation.material.GoogleArtworkRow(
        title = item.title, subtitle = searchHistoryLine(item), image = item.imageUrl, onClick = onOpen, round = item.kind == MusicKind.Artist, badge = badge,
    ) { IconButton(onDelete) { Icon(MeloIcons.Close, forget, tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
}
