/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import `in`.melo.R
import `in`.melo.data.HomeRecommendationType
import `in`.melo.presentation.components.DIAL_SLOT_BLANK
import `in`.melo.presentation.components.DIAL_SLOT_HISTORY
import `in`.melo.presentation.components.DIAL_SLOT_LUCKY
import `in`.melo.presentation.components.dialSlots
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.navigation.TileLaunch
import `in`.melo.presentation.screens.HomeReselect
import `in`.melo.presentation.screens.HomeSpeedDialEntry
import `in`.melo.sharedui.adaptive.currentWindowLayout
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What a dial cell shows beside its cover, from Settings. */
class BrutalDialLook(val labels: Boolean, val pins: Boolean, val newTags: Boolean)

/** From this font size the dial is two across, so names keep room for whole words. */
private const val LargeFont = 1.3f

/** From this width of the pages the lead stands beside the cells instead of over them. */
private val WideLane = 720.dp
private val DialMaxWidth = 840.dp

/** Rows of cells under the lead for the "rows" setting, which counts the lead's row too. */
fun brutalDialCellRows(rows: Int): Int = (rows - 1).coerceIn(2, 3)

/** Cells side by side. */
fun brutalDialColumns(fontScale: Float): Int = if (fontScale >= LargeFont) 2 else 3

/** Places on a page: the lead and its cells. Ten with four rows, seven with three. */
fun brutalDialPageSize(rows: Int, columns: Int): Int = 1 + brutalDialCellRows(rows) * columns

/**
 * What is in each place of the dial. There are as many pages as it takes to hold what the other
 * looks show in three pages of three across, and nothing is left off to end on a full page.
 */
fun brutalDialSlots(
    count: Int, lucky: Boolean, history: Boolean, rows: Int, columns: Int, isPinned: (Int) -> Boolean = { false },
): IntArray {
    val page = brutalDialPageSize(rows, columns)
    val actions = (if (lucky) 1 else 0) + (if (history) 1 else 0)
    val pages = (rows * 9 + page - 1) / page
    val slots = dialSlots(count, lucky, history, page, most = pages * page - actions, trim = false, isPinned)
    // A last page with nothing but History on it takes the entry before it along for company.
    if (slots.size > page && slots.count { it != DIAL_SLOT_BLANK } % page == 1 && slots.drop(slots.size - page).none { it >= 0 }) {
        val last = slots.indexOfLast { it >= 0 }
        if (last >= 0) {
            slots[slots.size - page] = slots[last]
            slots[last] = DIAL_SLOT_BLANK
        }
    }
    return slots
}

/** A page of the dial: its [lead], if it has one, and the rows of cells under it. A row of one is drawn as a second lead. */
class BrutalDialPage(val lead: Int?, val rows: List<List<Int>>)

/** Splits a page's [slots] so that no place is left empty: what remains in the last row shares its width. */
fun brutalDialPage(slots: List<Int>, columns: Int): BrutalDialPage {
    val filled = slots.filter { it != DIAL_SLOT_BLANK }
    val lead = filled.firstOrNull()?.takeIf { it >= 0 }
    return BrutalDialPage(lead, (if (lead != null) filled.drop(1) else filled).chunked(columns))
}

/** How high a cell's cover is in a cell [width] wide: near square on a phone, never a thin strip on a wide window. */
internal fun dialCoverHeight(width: Dp): Dp = (width * 0.82f).coerceIn(74.dp, 104.dp)

/** The heights of a dial at the font size in force. */
private class DialSizes(val lead: Dp, val row: Dp, val oneLine: Dp, val twoLines: Dp)

/**
 * Neo-Brutalism's Speed Dial: one ruled sheet a page, with a lead tile across its top and cells
 * under it. On a short or a very wide window the lead stands at the start, the cells beside it.
 */
@Composable
internal fun BrutalSpeedDial(
    entries: List<HomeSpeedDialEntry>,
    pinnedIds: Set<String>,
    rows: Int,
    look: BrutalDialLook,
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
    val density = LocalDensity.current
    val columns = brutalDialColumns(density.fontScale)
    val pageSize = brutalDialPageSize(rows, columns)
    val pages = remember(entries, pinnedIds, rows, columns, lucky, history, loading) {
        val slots = if (loading) IntArray(pageSize) { it }
            else brutalDialSlots(entries.size, lucky, history, rows, columns) { entries[it].item.id in pinnedIds }
        slots.toList().chunked(pageSize).map { brutalDialPage(it, columns) }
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
    val parts = DialParts(entries, pinnedIds, look, loading, onOpen, onPlay, onLongPress, onLucky, onHistory)
    val label = MaterialTheme.typography.labelMedium.lineHeight
    val small = MaterialTheme.typography.bodySmall.lineHeight
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val line = BrutalTokens.Border
        val short = currentWindowLayout.isShortAndWide
        val wide = short || maxWidth >= WideLane
        val edge = maxOf(Brutal.Edge, (maxWidth - DialMaxWidth) / 2)
        val inside = maxWidth - edge * 2 - line * 2
        val cell = (inside - line * (columns - 1)) / columns
        val sizes = with(density) {
            val oneLine = if (look.labels) maxOf(label.toDp() + 6.dp, 24.dp) else 0.dp
            DialSizes(
                lead = maxOf(BrutalNames.Large.lineHeight.toDp() + maxOf(small.toDp(), 44.dp) + 12.dp, 96.dp),
                row = dialCoverHeight(cell) + line + maxOf(oneLine, 24.dp),
                oneLine = oneLine, twoLines = if (look.labels) label.toDp() * 2 + 6.dp else 0.dp,
            )
        }
        val sideRow = with(density) { maxOf((if (short) 168.dp else 240.dp) / brutalDialCellRows(rows), label.toDp() * 2 + 8.dp) }
        val sideHeight = sideRow * brutalDialCellRows(rows)
        fun heightOf(page: BrutalDialPage): Dp {
            if (wide) return sideHeight + line * 2
            val tall = page.rows.fold(if (page.lead != null) sizes.lead + line else 0.dp) { sum, row ->
                sum + (if (row.size == 1) sizes.lead else sizes.row) + line
            }
            return tall + line
        }
        Column {
            HorizontalPager(
                state = pager,
                // The room under a page is its shadow's.
                modifier = Modifier.fillMaxWidth().height(pages.maxOf(::heightOf) + BrutalTokens.Shadow),
                contentPadding = PaddingValues(horizontal = edge),
                pageSpacing = edge,
                verticalAlignment = Alignment.Top,
            ) { index ->
                val page = pages[index]
                if (wide) RuledBlock(Modifier.fillMaxWidth()) { SidePage(page, parts, sideHeight, sideRow) }
                else RuledBlock(Modifier.fillMaxWidth()) {
                    page.lead?.let { LeadRow(it, parts, sizes.lead) }
                    page.rows.forEach { row ->
                        if (row.size == 1) LeadRow(row[0], parts, sizes.lead)
                        else CellRow(row, parts, sizes, (inside - line * (row.size - 1)) / row.size)
                    }
                }
            }
            if (pages.size > 1) BrutalPageMarks(pager.currentPage, pages.size, Modifier.align(Alignment.CenterHorizontally).padding(top = 9.dp))
        }
    }
}

/** What every cell of a dial needs. */
private class DialParts(
    val entries: List<HomeSpeedDialEntry>,
    val pinnedIds: Set<String>,
    val look: BrutalDialLook,
    val loading: Boolean,
    val onOpen: (HomeSpeedDialEntry) -> Unit,
    val onPlay: (HomeSpeedDialEntry) -> Unit,
    val onLongPress: (HomeSpeedDialEntry) -> Unit,
    val onLucky: () -> Job?,
    val onHistory: () -> Unit,
) {
    fun entry(slot: Int): HomeSpeedDialEntry? = if (loading) null else entries.getOrNull(slot)
}

/** What a place in the dial shows and does: an entry, the dice or History. */
private class DialPlace(
    val name: String,
    val under: String,
    val description: String,
    val state: String? = null,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    val onPlay: (() -> Unit)? = null,
    val picture: @Composable BoxScope.() -> Unit,
)

@Composable
private fun dialPlace(slot: Int, parts: DialParts): DialPlace? = when (slot) {
    DIAL_SLOT_LUCKY -> dicePlace(parts.onLucky)
    DIAL_SLOT_HISTORY -> {
        val description = stringResource(R.string.home_speed_dial_history_description)
        val name = stringResource(R.string.history_title)
        DialPlace(name, description, "$name. $description", onClick = parts.onHistory) { DialIcon(MeloIcons.History) }
    }
    else -> parts.entry(slot)?.let { entry ->
        val newTag = stringResource(R.string.home_new_music_tag)
        val isNew = parts.look.newTags && (entry.isNewRelease || entry.recommendation?.type == HomeRecommendationType.LATEST_RELEASE)
        val pinned = parts.look.pins && entry.item.id in parts.pinnedIds
        DialPlace(
            entry.title, entry.item.subtitle,
            listOfNotNull(entry.title, entry.item.subtitle, if (isNew) newTag else null).filter(String::isNotBlank).joinToString(", "),
            onClick = { parts.onOpen(entry) }, onLongClick = { parts.onLongPress(entry) }, onPlay = { parts.onPlay(entry) },
        ) {
            // Cropped from the bottom: faces and titles are near the top of a cover.
            BrutalCover(entry.artworkUrl, Modifier.fillMaxSize(), size = 180.dp, iconSize = 26.dp, alignment = Alignment.TopCenter)
            if (isNew) BrutalSticker(newTag, Modifier.align(Alignment.TopStart).padding(5.dp))
            if (pinned) PinMark(Modifier.align(Alignment.TopEnd))
        }
    }
}

/** The surprise pick. While it is being found the die gives way to the wait. */
@Composable
private fun dicePlace(onRoll: () -> Job?): DialPlace {
    val name = stringResource(R.string.home_speed_dial_lucky)
    val description = stringResource(R.string.home_speed_dial_lucky_description)
    val finding = stringResource(R.string.home_speed_dial_lucky_finding)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var rolling by remember { mutableStateOf(false) }
    return DialPlace(name, description, "$name. $description", if (rolling) finding else null, onClick = {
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
    }) { if (rolling) BrutalSpinner(Modifier.align(Alignment.Center).size(28.dp)) else DialIcon(Icons.Rounded.Casino) }
}

@Composable
private fun BoxScope.DialIcon(icon: ImageVector) =
    Icon(icon, contentDescription = null, Modifier.align(Alignment.Center).size(30.dp))

/** A pinned cover's mark: a small cell in its corner. */
@Composable
internal fun PinMark(modifier: Modifier = Modifier) = Box(
    modifier.size(24.dp).background(Brutal.ink).padding(start = BrutalTokens.Border, bottom = BrutalTokens.Border).background(Brutal.cell),
    contentAlignment = Alignment.Center,
) { Icon(MeloIcons.PushPin, contentDescription = null, Modifier.size(14.dp), Brutal.ink) }

/**
 * One place, pressed or held as a whole, inverting while it is. Where it sits in the window is
 * kept, so the page it opens can grow out of it.
 */
@Composable
private fun DialCell(place: DialPlace, modifier: Modifier, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val pair = if (held) BrutalFill.CELL.pressed() else BrutalFill.CELL.colors()
    val origin = remember { arrayOf(TransformOrigin.Center) }
    Box(
        modifier
            .onGloballyPositioned { at ->
                val window = at.findRootCoordinates().size
                if (window.width > 0 && window.height > 0) {
                    val centre = at.boundsInRoot().center
                    origin[0] = TransformOrigin(centre.x / window.width, centre.y / window.height)
                }
            }
            .longPressMenuClickable({ TileLaunch.arm(origin[0]); place.onClick() }, place.onLongClick, interactionSource = source)
            .background(pair.ground)
            .semantics(mergeDescendants = true) {
                contentDescription = place.description
                place.state?.let { stateDescription = it }
            },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides pair.content,
            LocalBrutalFill provides if (held) BrutalFill.CHOSEN else BrutalFill.CELL, content = content,
        )
    }
}

/** A tile across the page: a square cover, the name as wide as it goes, what it is, and a play key. */
@Composable
private fun LeadRow(slot: Int, parts: DialParts, height: Dp) {
    val place = dialPlace(slot, parts)
    if (place == null) {
        RuledRow(Modifier.fillMaxWidth().height(height)) {
            BrutalSkeleton(Modifier.fillMaxHeight().aspectRatio(1f))
            Box(Modifier.weight(1f).fillMaxHeight().background(Brutal.cell))
        }
        return
    }
    val labels = parts.look.labels || slot < 0
    Box(Modifier.fillMaxWidth().height(height)) {
        DialCell(place, Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize()) {
                Box(
                    (if (labels) Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true) else Modifier.weight(1f).fillMaxHeight())
                        .ruleAfter().padding(end = BrutalTokens.Border),
                ) { place.picture(this) }
                if (labels) Column(Modifier.weight(1f).padding(start = 10.dp, end = 10.dp, top = 6.dp)) {
                    StretchText(place.name, BrutalNames.Large, Modifier.fillMaxWidth())
                    if (place.under.isNotBlank()) Text(
                        place.under, Modifier.padding(top = 2.dp, end = if (place.onPlay != null) PlayKeyWidth else 0.dp),
                        style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(),
                        maxLines = if (place.onPlay == null) 2 else 1, overflow = TextOverflow.Ellipsis,
                    )
                } else if (place.onPlay != null) Box(Modifier.width(PlayKeyWidth))
            }
        }
        if (place.onPlay != null) DialPlayKey(
            place.name, place.onPlay,
            Modifier.align(Alignment.BottomEnd).size(PlayKeyWidth, if (labels) Brutal.Target else height), topLine = labels,
        )
    }
}

/** The yellow key in a tile's corner, with a line where it meets the tile. */
@Composable
private fun DialPlayKey(name: String, onPlay: () -> Unit, modifier: Modifier, topLine: Boolean = true) = Box(
    modifier.background(Brutal.ink).padding(start = BrutalTokens.Border, top = if (topLine) BrutalTokens.Border else 0.dp),
) {
    BrutalCell(Modifier.fillMaxSize(), BrutalFill.PLAY, onPlay, description = stringResource(R.string.common_play) + ", " + name) {
        Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(26.dp))
    }
}

/** Cells side by side: a cover, its name on a strip under it. The strips of a row are one height. */
@Composable
private fun CellRow(slots: List<Int>, parts: DialParts, sizes: DialSizes, width: Dp) {
    val places = slots.map { dialPlace(it, parts) }
    val style = MaterialTheme.typography.labelMedium
    val two = parts.look.labels && needsTwoLines(places.mapNotNull { it?.name }, style, width - NameInset * 2)
    val strip = if (two) sizes.twoLines else sizes.oneLine
    RuledRow(Modifier.fillMaxWidth().height(sizes.row)) {
        places.forEach { place ->
            if (place == null) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(BrutalTokens.Border)) {
                    BrutalSkeleton(Modifier.weight(1f).fillMaxWidth())
                    if (strip > 0.dp) Box(Modifier.fillMaxWidth().height(strip).background(Brutal.cell))
                }
                return@forEach
            }
            DialCell(place, Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { place.picture(this) }
                    if (strip > 0.dp) Box(
                        Modifier.fillMaxWidth().height(strip + BrutalTokens.Border).ruleAbove().padding(top = BrutalTokens.Border),
                        contentAlignment = Alignment.CenterStart,
                    ) { NarrowingText(place.name, style, Modifier.padding(horizontal = NameInset)) }
                }
            }
        }
    }
}

/** A page on a short or a very wide window: the lead at the start, cells of cover and name beside it. */
@Composable
private fun SidePage(page: BrutalDialPage, parts: DialParts, height: Dp, row: Dp) {
    val lines = brutalDialCellLines(page, height, row)
    RuledRow(Modifier.fillMaxWidth().height(height)) {
        page.lead?.let { slot ->
            val at = if (page.rows.isEmpty()) Modifier.weight(1f) else Modifier.width(minOf(height, 240.dp))
            val place = dialPlace(slot, parts)
            if (place == null) BrutalSkeleton(at.fillMaxHeight())
            else Box(at.fillMaxHeight()) {
                val foot = if (parts.look.labels) Brutal.Target else 0.dp
                DialCell(place, Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { place.picture(this) }
                        if (foot > 0.dp) Box(
                            Modifier.fillMaxWidth().height(foot).ruleAbove().padding(start = 8.dp, end = PlayKeyWidth + 6.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { StretchText(place.name, BrutalNames.Header, Modifier.fillMaxWidth()) }
                    }
                }
                place.onPlay?.let { DialPlayKey(place.name, it, Modifier.align(Alignment.BottomEnd).size(PlayKeyWidth, Brutal.Target)) }
            }
        }
        if (page.rows.isNotEmpty()) Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(BrutalTokens.Border)) {
            page.rows.forEach { slots ->
                RuledRow(Modifier.fillMaxWidth().height(lines)) { slots.forEach { SideCell(dialPlace(it, parts), parts.look.labels || it < 0) } }
            }
            // A page with fewer rows ends in one empty cell rather than in a block of ink.
            if ((lines + BrutalTokens.Border) * page.rows.size < height) Box(Modifier.fillMaxWidth().weight(1f).background(Brutal.cell))
        }
    }
}

/** How high each line of cells is so that the lines between them fit in [height] as well. */
private fun brutalDialCellLines(page: BrutalDialPage, height: Dp, row: Dp): Dp {
    val count = (height / row).toInt().coerceAtLeast(page.rows.size).coerceAtLeast(1)
    return (height - BrutalTokens.Border * (count - 1)) / count
}

@Composable
private fun RowScope.SideCell(place: DialPlace?, label: Boolean) {
    if (place == null) {
        BrutalSkeleton(Modifier.weight(1f).fillMaxHeight())
        return
    }
    DialCell(place, Modifier.weight(1f).fillMaxHeight()) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                if (label) Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).ruleAfter().padding(end = BrutalTokens.Border)
                else Modifier.weight(1f).fillMaxHeight(),
            ) { place.picture(this) }
            if (label) NarrowingText(place.name, MaterialTheme.typography.titleSmall, Modifier.weight(1f).padding(horizontal = 9.dp))
        }
    }
}

/** Which page is in view: a long solid block among small open ones. */
@Composable
internal fun BrutalPageMarks(current: Int, count: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.home_speed_dial_page, current + 1, count)
    Row(modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { index ->
            Box(
                Modifier.size(if (index == current) 26.dp else 10.dp, 6.dp)
                    .background(if (index == current) Brutal.ink else Brutal.cell).framed(),
            )
        }
    }
}

private val PlayKeyWidth = 52.dp
private val NameInset = 7.dp
