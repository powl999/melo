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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation.NavHostController
import `in`.melo.BottomNavItem
import `in`.melo.presentation.components.openTab
import `in`.melo.presentation.components.tabGestures
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.roundToInt

/** The tab row's height above the system's own area, whatever is written in it. */
val BrutalTabRow: Dp = 56.dp

/** The current tab's cell while the console is folded, and every cell of a phone on its side. */
val BrutalFoldedTab: Dp = 64.dp

/** Tab names follow the phone's font size up to here; past it the row could not keep its height. */
private const val TabNameMaxScale = 1.3f

/** What the system or a cutout takes at the window's sides. The console's cells stay clear of it and its colours do not. */
@Composable
fun consoleSides(): PaddingValues {
    val taken = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()
    val direction = LocalLayoutDirection.current
    return PaddingValues(start = taken.calculateStartPadding(direction), end = taken.calculateEndPadding(direction))
}

/** Where a tab's cell stands, in px from the bar's start. */
internal data class TabCell(val x: Int, val width: Int)

/**
 * The tabs' cells while the console folds by [fold], from 0 to 1. Open, they share [width], the
 * outer two also covering what the system takes at the sides ([before], [after]). Folding, the
 * [current] one goes to the start, [folded] wide, and pushes the others off either end.
 */
internal fun tabCells(count: Int, current: Int, width: Int, folded: Int, fold: Float, before: Int = 0, after: Int = 0): List<TabCell> {
    if (count <= 0) return emptyList()
    val room = (width - before - after).coerceAtLeast(0)
    fun edge(i: Int) = when (i) { 0 -> 0; count -> width; else -> before + (room * i.toFloat() / count).roundToInt() }
    val open = List(count) { TabCell(edge(it), edge(it + 1) - edge(it)) }
    if (fold <= 0f) return open
    val now = open[current.coerceIn(0, count - 1)]
    val x = lerp(now.x, 0, fold)
    val end = x + lerp(now.width, folded, fold)
    return open.mapIndexed { i, cell ->
        when {
            i < current -> TabCell(cell.x - now.x + x, cell.width)
            i > current -> TabCell(cell.x - (now.x + now.width) + end, cell.width)
            else -> TabCell(x, end - x)
        }
    }
}

/** How wide the bar is while it folds by [fold]: down to one tab, or down to all of them, icons only, when [split]. */
internal fun consoleTabsWidth(full: Int, tabs: Int, cell: Int, fold: Float, split: Boolean, before: Int = 0): Int =
    lerp(full, (before + if (split) cell * tabs.coerceAtLeast(1) else cell).coerceAtMost(full), fold.coerceIn(0f, 1f))

/**
 * The tab row of the console: cells that share their lines, the current one filled with its tab's
 * colour. It folds to that cell alone, or on a phone on its side ([split]) to icon cells, and the
 * mini player takes the rest of the row. A finger along it carries the filled cell with it.
 */
@Composable
fun BrutalTabBar(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    iconsOnly: Boolean,
    modifier: Modifier = Modifier,
    foldProgress: () -> Float = { 0f },
    folded: Boolean = false,
    onUnfold: () -> Unit = {},
    split: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sides = consoleSides()
    val before = with(density) { sides.calculateStartPadding(LocalLayoutDirection.current).roundToPx() }
    val after = with(density) { sides.calculateEndPadding(LocalLayoutDirection.current).roundToPx() }
    val selected = navItems.indexOfFirst { currentRoute != null && it.screen.route == currentRoute }
    // A page of no tab folds to the tab it was opened from.
    var last by remember { mutableIntStateOf(0) }
    if (selected >= 0) last = selected
    val home = last.coerceIn(0, (navItems.size - 1).coerceAtLeast(0))
    var under by remember { mutableIntStateOf(-1) }
    val latest by rememberUpdatedState(selected)
    val enabled by rememberUpdatedState(currentRoute != null && !folded)
    // Folded, the one cell left has no room for its name.
    val small by remember(split, foldProgress) { derivedStateOf { !split && foldProgress() > 0.5f } }
    val full = remember { FullWidth() }

    Layout(
        content = {
            navItems.forEachIndexed { index, item ->
                val current = index == (if (under >= 0) under else selected)
                val label = stringResource(item.labelResId)
                TabCellBox(
                    item, label, current, iconsOnly || (small && index == home),
                    enabled = currentRoute != null,
                    lineAfter = index < navItems.lastIndex || split || folded,
                    padding = PaddingValues(
                        start = with(density) { if (index == 0) before.toDp() else 0.dp },
                        end = with(density) { if (index == navItems.lastIndex && !(split && folded)) after.toDp() else 0.dp },
                    ),
                    onClick = {
                        if (folded && !split) {
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onUnfold()
                        } else openTab(navController, item, index == selected)
                    },
                    modifier = if (folded && !split) Modifier else Modifier.tabGestures(navController, item, currentRoute),
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                full.px = constraints.maxWidth
                val width = consoleTabsWidth(full.px, navItems.size, BrutalFoldedTab.roundToPx(), foldProgress(), split, before)
                val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.placeRelative(0, 0) }
            }
            .clipToBounds()
            .background(Brutal.cell)
            .ruleAbove(BrutalTokens.Heavy)
            .pointerInput(navItems.size, rtl, split && folded, before, after) {
                detectHorizontalDragGestures(
                    onDragStart = { under = if (enabled) latest else -1 },
                    onDragCancel = { under = -1 },
                    onDragEnd = {
                        val to = under
                        under = -1
                        if (enabled && to >= 0 && to != latest) openTab(navController, navItems[to], false)
                    },
                ) { change, _ ->
                    if (!enabled || latest < 0) return@detectHorizontalDragGestures
                    val x = if (rtl) size.width - change.position.x else change.position.x
                    val at = tabCells(navItems.size, latest, size.width, 0, 0f, before, if (split && folded) 0 else after)
                        .indexOfLast { x >= it.x }.coerceAtLeast(0)
                    if (at != under) {
                        under = at
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    }
                }
            }
            .selectableGroup(),
    ) { cells, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val p = foldProgress().coerceIn(0f, 1f)
        // Laid out for the open bar's width while it folds, so the cells slide away rather than squeeze.
        val places = if (split) tabCells(cells.size, home, width, 0, 0f, before, (after * (1f - p)).roundToInt())
            else tabCells(cells.size, home, full.px, BrutalFoldedTab.roundToPx() + before, p, before, after)
        val placed = cells.mapIndexed { i, cell -> cell.measure(Constraints.fixed(places[i].width.coerceAtLeast(0), height)) }
        layout(width, height) { placed.forEachIndexed { i, cell -> cell.placeRelative(places[i].x, 0) } }
    }
}

@Composable
private fun TabCellBox(
    item: BottomNavItem,
    label: String,
    current: Boolean,
    iconOnly: Boolean,
    enabled: Boolean,
    lineAfter: Boolean,
    padding: PaddingValues,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val accent = brutalTabColor(item.screen.route)
    val pair = when {
        held && enabled -> BrutalFill.CHOSEN.colors()
        current -> BrutalPair(accent ?: Brutal.ink, if (accent != null) BrutalPalette.Ink else BrutalFill.CHOSEN.colors().content)
        else -> BrutalFill.CELL.colors()
    }
    val icon = item.selectedIconResId?.takeIf { current && it != 0 } ?: item.iconResId
    Box(
        modifier
            .background(pair.ground)
            .then(if (lineAfter) Modifier.ruleAfter() else Modifier)
            .selectable(current, source, indication = null, enabled = enabled, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(padding)
            .padding(top = BrutalTokens.Heavy),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.height(BrutalTabRow - BrutalTokens.Heavy),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        ) {
            Icon(meloPainter(icon), contentDescription = null, Modifier.size(24.dp), pair.content)
            if (!iconOnly) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(TabNameMaxScale))) {
                    NarrowingText(label, MaterialTheme.typography.labelSmall, Modifier.padding(horizontal = 4.dp), pair.content, twoLines = false)
                }
            }
        }
    }
}

/** The bar's width before any fold, written by the outer layout for the inner one. */
private class FullWidth { var px = 0 }
