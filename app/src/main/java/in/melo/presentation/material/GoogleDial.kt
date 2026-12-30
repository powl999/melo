/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.size.Size
import `in`.melo.R
import `in`.melo.data.HomeRecommendationType
import `in`.melo.presentation.components.MeloSpinner
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.navigation.TileLaunch
import `in`.melo.presentation.screens.HomeReselect
import `in`.melo.presentation.screens.HomeSpeedDialEntry
import `in`.melo.sharedui.adaptive.currentWindowLayout
import `in`.melo.sharedui.components.longPressMenuClickable
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What a dial tile shows beside its cover, from Settings. */
class GoogleDialLook(val labels: Boolean, val pins: Boolean, val newTags: Boolean)

/**
 * The Google theme's Speed Dial. Each page leads with one large tile and two square ones and goes
 * on in compact tiles, so the next section shows under it; wide and short windows put the compact
 * tiles beside the large ones. What is on it and in which order is [googleDialSlots]'s to say.
 */
@Composable
internal fun GoogleSpeedDial(
    entries: List<HomeSpeedDialEntry>,
    pinnedIds: Set<String>,
    rows: Int,
    look: GoogleDialLook,
    lucky: Boolean,
    history: Boolean,
    loading: Boolean,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onPlay: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
    onLucky: () -> Job?,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageSize = googleDialPageSize(rows)
    val pages = remember(entries, pinnedIds, rows, lucky, history, loading) {
        val slots = if (loading) IntArray(pageSize) { it }
            else googleDialSlots(entries.size, lucky, history, rows) { entries[it].item.id in pinnedIds }
        slots.toList().chunked(pageSize).map(::googleDialPage)
    }
    if (pages.isEmpty()) return
    val pager = rememberPagerState { pages.size }
    // Home tapped again while on Home turns back to the first page.
    var resetsSeen by remember { mutableIntStateOf(HomeReselect.requests) }
    LaunchedEffect(HomeReselect.requests) {
        if (resetsSeen == HomeReselect.requests) return@LaunchedEffect
        resetsSeen = HomeReselect.requests
        pager.animateScrollToPage(0)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = GoogleTokens.Gap
        val shape = googleDialShape(maxWidth, currentWindowLayout.isShortAndWide)
        val edge = maxOf(GoogleTokens.Edge, (maxWidth - GoogleDialMaxWidth) / 2)
        val content = maxWidth - edge * 2
        // Room for a name on two lines, whatever the font size.
        val line = with(LocalDensity.current) { MaterialTheme.typography.titleSmall.lineHeight.toDp() }
        val pill = maxOf(GoogleTokens.PillHeight, line * 2 + 16.dp)
        val pillRows = googleDialPillRows(rows)
        val square = (content - gap * 2) / 3
        val wideHeight = maxOf(pill * pillRows + gap * (pillRows - 1), 184.dp)
        val leadHeight = if (shape == GoogleDialShape.WIDE) wideHeight else minOf(square * 2 + gap, GoogleDialHeroMaxHeight)
        fun heightOf(page: GoogleDialPage): Dp {
            if (shape == GoogleDialShape.WIDE) return wideHeight
            val lines = (page.compact.size + 1) / 2
            val lead = if (page.lead.isEmpty()) 0.dp else leadHeight
            return lead + pill * lines + gap * ((if (page.lead.isEmpty()) 0 else 1) + lines - 1).coerceAtLeast(0)
        }
        Column {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(pages.maxOf(::heightOf)),
                contentPadding = PaddingValues(horizontal = edge),
                pageSpacing = gap,
                verticalAlignment = Alignment.Top,
            ) { index ->
                val page = pages[index]
                val tile: @Composable (Int, Boolean, Modifier) -> Unit = { slot, hero, at ->
                    if (loading) GoogleSkeleton(at.fillMaxHeight(), if (hero) GoogleTokens.Large else GoogleTokens.Tile)
                    else entries.getOrNull(slot)?.let { entry ->
                        DialCover(entry, entry.item.id in pinnedIds, hero, look, at.fillMaxHeight(), onOpen, onPlay, onLongPress)
                    }
                }
                val lead: @Composable (Modifier, Dp) -> Unit = { at, heroWidth ->
                    Row(at, horizontalArrangement = Arrangement.spacedBy(gap)) {
                        // With fewer than three, the tiles there are fill the block.
                        tile(page.lead[0], true, if (page.lead.size == 1) Modifier.weight(1f) else Modifier.width(heroWidth))
                        if (page.lead.size > 1) Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            page.lead.drop(1).forEach { slot -> Box(Modifier.weight(1f)) { tile(slot, false, Modifier.fillMaxWidth()) } }
                        }
                    }
                }
                val compact: @Composable (Modifier, Dp) -> Unit = { at, height ->
                    Column(at, verticalArrangement = Arrangement.spacedBy(gap)) {
                        page.compact.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                pair.forEach { slot ->
                                    val at2 = Modifier.weight(1f).fillMaxHeight()
                                    when {
                                        loading -> GoogleSkeleton(at2)
                                        slot == GOOGLE_SLOT_LUCKY -> DiceTile(look.labels, onLucky, at2)
                                        slot == GOOGLE_SLOT_HISTORY -> HistoryTile(look.labels, onHistory, at2)
                                        else -> entries.getOrNull(slot)?.let { DialPill(it, it.item.id in pinnedIds, look, at2, onOpen, onLongPress) }
                                    }
                                }
                            }
                        }
                    }
                }
                if (shape == GoogleDialShape.WIDE) Row(Modifier.fillMaxWidth().height(wideHeight), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    if (page.lead.isNotEmpty()) lead(Modifier.width(minOf(wideHeight * 1.5f + gap / 2, content * 0.5f)).fillMaxHeight(), minOf(wideHeight, content * 0.32f))
                    if (page.compact.isNotEmpty()) compact(Modifier.weight(1f), (wideHeight - gap * (pillRows - 1)) / pillRows)
                } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (page.lead.isNotEmpty()) lead(Modifier.fillMaxWidth().height(leadHeight), square * 2 + gap)
                    if (page.compact.isNotEmpty()) compact(Modifier.fillMaxWidth(), pill)
                }
            }
            if (pages.size > 1) GooglePageDots(pager.currentPage, pages.size, Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
        }
    }
}

/** Which page is in view: a longer mark among dots. */
@Composable
internal fun GooglePageDots(current: Int, count: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.home_speed_dial_page, current + 1, count)
    Row(modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { index ->
            val width by animateDpAsState(if (index == current) 24.dp else 8.dp, googleSpatialSpec(), label = "dialDot")
            Box(
                Modifier.size(width.coerceAtLeast(0.dp), 8.dp).clip(GoogleTokens.Round)
                    .background(if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

/** A tile's press, hold and shape. The hold lifts the tile into its menu, so it is recorded before the clip. */
@Composable
private fun Modifier.dialTile(description: String, corner: Dp, container: Color, onClick: () -> Unit, onLongPress: (() -> Unit)?): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shown by animateDpAsState(if (pressed) corner / 2 else corner, googleSpatialSpec(), label = "dialCorner")
    // Where the tile sits in the window, so the page it opens can grow out of it.
    val origin = remember { arrayOf(TransformOrigin.Center) }
    val shape = RoundedCornerShape(shown.coerceAtLeast(0.dp))
    return this
        .onGloballyPositioned { at ->
            val window = at.findRootCoordinates().size
            if (window.width > 0 && window.height > 0) {
                val centre = at.boundsInRoot().center
                origin[0] = TransformOrigin(centre.x / window.width, centre.y / window.height)
            }
        }
        .longPressMenuClickable(onClick = { TileLaunch.arm(origin[0]); onClick() }, onLongClick = onLongPress, interactionSource = source)
        .clip(shape)
        .background(container)
        .indication(source, ripple())
        .semantics { contentDescription = description }
}

@Composable
private fun HomeSpeedDialEntry.isNew(): Boolean = isNewRelease || recommendation?.type == HomeRecommendationType.LATEST_RELEASE

@Composable
private fun describe(entry: HomeSpeedDialEntry, newTag: Boolean): String =
    listOfNotNull(entry.title, entry.item.subtitle, if (newTag) stringResource(R.string.home_new_music_tag) else null)
        .filter(String::isNotBlank).joinToString(", ")

/** The large tile ([hero]) and the square ones: the cover, with its name on a solid chip. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DialCover(
    entry: HomeSpeedDialEntry,
    pinned: Boolean,
    hero: Boolean,
    look: GoogleDialLook,
    modifier: Modifier,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onPlay: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isNew = look.newTags && entry.isNew()
    val inset = if (hero) 10.dp else 6.dp
    Box(modifier.dialTile(describe(entry, isNew), if (hero) GoogleTokens.LargeCorner else GoogleTokens.TileCorner, scheme.surfaceContainerHigh,
        { onOpen(entry) }, { onLongPress(entry) })) {
        SmartImage(entry.artworkUrl, contentDescription = null, targetSize = if (hero) HeroArt else SquareArt, modifier = Modifier.fillMaxSize())
        if (isNew) Text(
            stringResource(R.string.home_new_music_tag),
            Modifier.align(Alignment.TopStart).padding(inset).clip(GoogleTokens.Round).background(scheme.tertiaryContainer).padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, color = scheme.onTertiaryContainer, maxLines = 1,
        )
        if (pinned && look.pins) DialBadge(MeloIcons.PushPin, if (hero) 32.dp else 24.dp, Modifier.align(Alignment.TopEnd).padding(if (hero) 8.dp else 6.dp))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(if (hero) PaddingValues(start = 10.dp, end = 8.dp, bottom = 8.dp) else PaddingValues(6.dp)),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (look.labels) Box(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    Modifier.clip(GoogleTokens.Round).background(scheme.surfaceContainerHigh)
                        .padding(horizontal = if (hero) 14.dp else 10.dp, vertical = if (hero) 7.dp else 4.dp),
                    style = if (hero) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                    color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (hero) FilledIconButton(
                onClick = { onPlay(entry) },
                modifier = Modifier.size(GoogleTokens.Target),
                shapes = IconButtonShapes(GoogleTokens.Tile, GoogleTokens.Cover),
            ) { Icon(MeloIcons.PlayArrow, stringResource(R.string.common_play) + ", " + entry.title) }
        }
    }
}

/** A compact tile: the cover, then the name on up to two lines; only the cover with names turned off. */
@Composable
private fun DialPill(
    entry: HomeSpeedDialEntry,
    pinned: Boolean,
    look: GoogleDialLook,
    modifier: Modifier,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
) {
    val isNew = look.newTags && entry.isNew()
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.dialTile(describe(entry, isNew), GoogleTokens.TileCorner, scheme.surfaceContainerHigh, { onOpen(entry) }, { onLongPress(entry) }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(if (look.labels) Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true) else Modifier.fillMaxSize()) {
            SmartImage(entry.artworkUrl, contentDescription = null, shape = GoogleTokens.Tile, targetSize = SquareArt, modifier = Modifier.fillMaxSize())
            if (isNew) DialBadge(Icons.Rounded.NewReleases, 20.dp, Modifier.align(Alignment.TopStart).padding(3.dp), scheme.tertiaryContainer, scheme.onTertiaryContainer)
            if (pinned && look.pins) DialBadge(MeloIcons.PushPin, 20.dp, Modifier.align(Alignment.TopEnd).padding(3.dp))
        }
        if (look.labels) DialPillName(entry.title, scheme.onSurface)
    }
}

@Composable
private fun DialPillName(name: String, color: Color) = Text(
    name, Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.titleSmall, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis,
)

@Composable
private fun DialBadge(
    icon: ImageVector,
    size: Dp,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurface,
) = Box(modifier.size(size).clip(GoogleTokens.Round).background(container), contentAlignment = Alignment.Center) {
    Icon(icon, contentDescription = null, Modifier.size(size * 0.6f), content)
}

/** The surprise pick. While it is being found the die gives way to the wait. */
@Composable
private fun DiceTile(label: Boolean, onRoll: () -> Job?, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(R.string.home_speed_dial_lucky)
    val finding = stringResource(R.string.home_speed_dial_lucky_finding)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var rolling by remember { mutableStateOf(false) }
    ActionTile(name, stringResource(R.string.home_speed_dial_lucky_description), label, scheme.tertiaryContainer, scheme.onTertiaryContainer, {
        if (!rolling) {
            rolling = true
            val found = onRoll()
            scope.launch {
                try {
                    // Never left turning, should the pick not come.
                    withTimeoutOrNull(12_000) { found?.join() }
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                } finally {
                    rolling = false
                }
            }
        }
    }, modifier.semantics { if (rolling) stateDescription = finding }) {
        if (rolling) MeloSpinner(Modifier.size(GoogleTokens.Icon)) else Icon(Icons.Rounded.Casino, contentDescription = null, tint = scheme.onTertiaryContainer)
    }
}

@Composable
private fun HistoryTile(label: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    ActionTile(stringResource(R.string.history_title), stringResource(R.string.home_speed_dial_history_description), label,
        scheme.secondaryContainer, scheme.onSecondaryContainer, onClick, modifier) {
        Icon(MeloIcons.History, contentDescription = null, tint = scheme.onSecondaryContainer)
    }
}

@Composable
private fun ActionTile(
    name: String,
    description: String,
    label: Boolean,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: @Composable BoxScope.() -> Unit,
) = Row(
    modifier.dialTile("$name. $description", GoogleTokens.TileCorner, container, onClick, null),
    horizontalArrangement = if (label) Arrangement.Start else Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.padding(start = if (label) 14.dp else 0.dp), content = icon)
    if (label) DialPillName(name, content)
}

private val HeroArt = Size(720, 720)
private val SquareArt = Size(360, 360)
