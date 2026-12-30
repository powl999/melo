/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.data.TourTarget
import `in`.melo.presentation.components.onboarding.tourAnchor
import `in`.melo.presentation.components.LocalAmbientAccent
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.presentation.navigation.navigateToTopLevelSafely

import android.os.SystemClock
import `in`.melo.ui.glass.FlatSelectionPill
import `in`.melo.ui.glass.GlassPillMotion
import `in`.melo.ui.glass.GlassSelectionPill
import `in`.melo.ui.glass.LocalAppBackdrop
import `in`.melo.ui.glass.LocalMeloSurface
import `in`.melo.ui.glass.MeloSurfaceStyle
import `in`.melo.ui.glass.PILL_GROW_HEIGHT
import `in`.melo.ui.glass.fitInsideBar
import `in`.melo.ui.glass.glassIndicatorColor
import `in`.melo.ui.glass.meloGlass
import `in`.melo.ui.glass.pillPlacement
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import `in`.melo.ui.theme.MeloMotion
import `in`.melo.ui.theme.controlFill
import `in`.melo.ui.theme.label
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import `in`.melo.BottomNavItem
import `in`.melo.data.preferences.NavBarStyle
import `in`.melo.presentation.components.scoped.CustomNavigationBarItem
import `in`.melo.presentation.navigation.Screen
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val NavBarContentHeight = 80.dp // Altura del contenido de la barra de navegación
internal val NavBarCompactContentHeight = 64.dp
internal val NavBarContentHeightFullWidth = NavBarContentHeight // Altura del contenido de la barra de navegación en modo completo
internal val FloatingNavBarCornerRadius = 32.dp
private val MainScreenBottomGradientExtraHeight get() = MiniPlayerHeight + MiniPlayerBottomSpacer + 8.dp
// Some OEM freeform/floating-window modes can report a bottom inset close to the whole window height.
internal val MaxNavigationBarBottomInset = 96.dp

internal fun sanitizeNavigationBarBottomInset(systemNavBarInset: Dp): Dp {
    if (!systemNavBarInset.value.isFinite()) return 0.dp
    return systemNavBarInset.coerceIn(0.dp, MaxNavigationBarBottomInset)
}

internal fun calculatePlayerSheetCollapsedTargetY(
    containerHeightPx: Float,
    collapsedContentHeightPx: Float,
    bottomMarginPx: Float,
    bottomSpacerPx: Float
): Float {
    val safeContainerHeightPx = containerHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeCollapsedContentHeightPx = collapsedContentHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeBottomMarginPx = bottomMarginPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeBottomSpacerPx = bottomSpacerPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val maxTargetY = (safeContainerHeightPx - safeCollapsedContentHeightPx).coerceAtLeast(0f)

    return (safeContainerHeightPx - safeCollapsedContentHeightPx - safeBottomMarginPx - safeBottomSpacerPx)
        .coerceIn(0f, maxTargetY)
}

/** Neo-Brutalism's row of cells has one height, with or without the tabs' names. */
internal fun resolveNavBarContentHeight(compactMode: Boolean, brutal: Boolean = `in`.melo.ui.theme.MeloDesign.brutal): Dp =
    if (brutal) `in`.melo.presentation.brutal.BrutalTabRow else if (compactMode) NavBarCompactContentHeight else NavBarContentHeight

internal fun resolveMainScreenBottomGradientHeight(compactMode: Boolean): Dp =
    resolveNavBarContentHeight(compactMode) + MainScreenBottomGradientExtraHeight

internal fun resolveNavBarSurfaceHeight(
    navBarStyle: String,
    systemNavBarInset: Dp,
    compactMode: Boolean
): Dp {
    val contentHeight = resolveNavBarContentHeight(compactMode)
    return if (navBarStyle == NavBarStyle.FULL_WIDTH) {
        contentHeight + systemNavBarInset
    } else {
        contentHeight
    }
}

internal fun resolveNavBarOccupiedHeight(
    systemNavBarInset: Dp,
    compactMode: Boolean
): Dp = resolveNavBarContentHeight(compactMode) + systemNavBarInset

@Composable
private fun PlayerInternalNavigationItemsRow(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    modifier: Modifier = Modifier,
    navBarStyle: String,
    compactMode: Boolean,
    bottomBarPadding: Dp,
    onSearchIconDoubleTap: () -> Unit,
    foldProgress: () -> Float,
    folded: Boolean,
    onUnfold: () -> Unit,
    split: Boolean,
) {
    // Split, the fold narrows the bar to its tabs at the start instead of to the current tab's circle.
    val circleProgress: () -> Float = if (split) ({ 0f }) else foldProgress
    val navBarInsetPadding = sanitizeNavigationBarBottomInset(
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    )
    // Maintain invariant: bottomBarPadding + innerRowPadding = the sanitized system nav bar inset.
    // This prevents nav items from appearing behind the gesture bar during style transitions,
    // e.g. FULL_WIDTH→DEFAULT where bottomBarPadding starts at 0 and animates to systemNavBarInset.
    val innerRowPadding = (navBarInsetPadding - bottomBarPadding).coerceAtLeast(0.dp)
    val latestCurrentRoute by rememberUpdatedState(currentRoute)
    val latestOnSearchIconDoubleTap by rememberUpdatedState(onSearchIconDoubleTap)
    val latestNavigationEnabled by rememberUpdatedState(currentRoute != null)

    val rowModifier = if (navBarStyle == NavBarStyle.FULL_WIDTH) {
        modifier
            .fillMaxWidth()
            .padding(top = 0.dp, bottom = innerRowPadding, start = 12.dp, end = 12.dp)
    } else {
        modifier
            .padding(start = MeloLayout.Space3, end = MeloLayout.Space3, bottom = innerRowPadding)
            .fillMaxWidth()
    }
    // One shared pill sits behind the tabs and travels from the old tab to the new one. In the
    // Glass style it lifts off the bar as a lens while it moves (see GlassSelectionPill) and
    // lands flat; Frost and Solid carry the same motion with a flat pill.
    val selectedIndex = navItems.indexOfFirst { currentRoute != null && it.screen.route == currentRoute }
    val pillScope = rememberCoroutineScope()
    val pill = remember { GlassPillMotion(pillScope, selectedIndex.coerceAtLeast(0)) }
    val page = LocalAppBackdrop.current
    val glassPill = page != null && LocalMeloSurface.current.style == MeloSurfaceStyle.GLASS
    val barGlass = rememberLayerBackdrop()
    val tabRow = rememberLayerBackdrop()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    // Neo-Brutalism marks the tab with an outlined sticker in the accent (see FlatSelectionPill).
    val pillColor = when {
        brutal -> `in`.melo.ui.glass.brutalSelectedFill()
        page != null -> glassIndicatorColor()
        else -> MaterialTheme.colorScheme.controlFill
    }
    val itemCount = navItems.size.coerceAtLeast(1)
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    val tabStepPx = if (rowSize.width > 0) rowSize.width.toFloat() / itemCount else 0f
    pill.stepDp = tabStepPx / density.density
    val insetPx = with(density) { TabPillInset.toPx() }
    val rowHeightPx = rowSize.height.toFloat()
    val restSize = Size(tabStepPx, rowHeightPx)
    val barHeightPx = rowHeightPx + insetPx * 2
    val liftedSize = when {
        rowHeightPx <= 0f -> restSize
        glassPill -> {
            val lifted = barHeightPx + with(density) { PILL_GROW_HEIGHT.toPx() }
            Size(lifted * tabStepPx / rowHeightPx, lifted)
        }
        else -> Size(tabStepPx + insetPx * 2, barHeightPx)
    }
    val pillCenter: (Float) -> Offset = { position ->
        val x = position * tabStepPx + tabStepPx / 2f
        Offset(if (isRtl) rowSize.width - x else x, rowHeightPx / 2f)
    }
    val flatPillSize: () -> Size = {
        val live = pill.liveSize(restSize, liftedSize)
        if (glassPill) live
        else fitInsideBar(live, pillCenter(pill.position).x, -insetPx, rowSize.width + insetPx, barHeightPx)
    }
    val showPill = selectedIndex >= 0 && tabStepPx > 0f
    var lastSelectedIndex by remember { mutableIntStateOf(selectedIndex) }
    var lastTickTab by remember { mutableIntStateOf(selectedIndex) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            if (lastSelectedIndex < 0) pill.snapTo(selectedIndex) else pill.animateTo(selectedIndex)
        }
        lastSelectedIndex = selectedIndex
        lastTickTab = selectedIndex
    }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    // The bar's own size before any fold, for the tab row to keep its layout while the bar narrows.
    val unfolded = remember { UnfoldedBarSize() }
    val insetRoundedPx = with(density) { TabPillInset.roundToPx() }
    Box(rowModifier, contentAlignment = Alignment.Center) {
    // Unclipped: the lifted lens stands past the bar's edges, so it is drawn over the bar.
    Box(
        Modifier
            .then(
                if (navBarStyle == NavBarStyle.FULL_WIDTH || split) Modifier
                else Modifier.widthIn(max = MeloLayout.FloatingBarMaxWidth)
            )
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .then(if (split) Modifier.narrowToStart(foldProgress, splitNavBarWidth(itemCount)) else Modifier)
            .foldToCircle(circleProgress, FoldedTabDiameter, unfolded)
            .then(
                if (page != null) Modifier.meloGlass(CircleShape, exportedBackdrop = if (glassPill) barGlass else null)
                else Modifier.meloBarMaterial(CircleShape)
            )
            .clip(CircleShape)
            .padding(TabPillInset)
    ) {
    if (showPill && (!glassPill || pill.isFlat)) {
        FlatSelectionPill(
            color = pillColor,
            modifier = Modifier.matchParentSize()
                .graphicsLayer { alpha = 1f - circleProgress().coerceIn(0f, 1f) }
                .pillPlacement(center = { pillCenter(pill.position) }, size = flatPillSize),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            // Laid out at the bar's unfolded size while it folds, so the tabs don't crowd together:
            // the circle shows one corner of the row as it fades.
            .layout { measurable, constraints ->
                val width = (unfolded.width - insetRoundedPx * 2).coerceAtLeast(constraints.maxWidth)
                val height = (unfolded.height - insetRoundedPx * 2).coerceAtLeast(constraints.maxHeight)
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.placeRelative(0, (constraints.maxHeight - height) / 2)
                }
            }
            .graphicsLayer { alpha = (1f - circleProgress() * 2f).coerceIn(0f, 1f) }
            .onSizeChanged { rowSize = it }
            .then(if (glassPill) Modifier.layerBackdrop(tabRow) else Modifier)
            // Drag along the bar to carry the pill across tabs, ticking at each one.
            .pointerInput(itemCount, tabStepPx, isRtl) {
                if (tabStepPx <= 0f) return@pointerInput
                val direction = if (isRtl) -1f else 1f
                var totalDrag = 0f
                var from = 0
                detectHorizontalDragGestures(
                    onDragStart = {
                        from = currentSelectedIndex
                        totalDrag = 0f
                        if (from >= 0) pill.startDrag()
                    },
                    onDragCancel = { if (from >= 0) pill.release(from) },
                    onDragEnd = {
                        if (from >= 0) {
                            val ratio = totalDrag / tabStepPx
                            val shift = when {
                                ratio > 0.35f -> maxOf(1, ratio.roundToInt())
                                ratio < -0.35f -> minOf(-1, ratio.roundToInt())
                                else -> 0
                            }
                            val next = (from + shift).coerceIn(0, navItems.lastIndex)
                            pill.release(next)
                            if (next != from && latestNavigationEnabled) {
                                navController.navigateToTopLevelSafely(navItems[next].screen.route)
                            }
                        }
                    },
                    onHorizontalDrag = { _, delta ->
                        if (from >= 0) {
                            totalDrag += delta * direction
                            val offset = when {
                                totalDrag > 0 && from == navItems.lastIndex -> totalDrag * 0.25f
                                totalDrag < 0 && from == 0 -> totalDrag * 0.25f
                                else -> totalDrag
                            }
                            pill.dragTo(from + offset / tabStepPx)
                            val near = (from + offset / tabStepPx).coerceIn(0f, navItems.lastIndex.toFloat()).roundToInt()
                            if (near != lastTickTab) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                lastTickTab = near
                            }
                        }
                    },
                )
            }
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val scope = rememberCoroutineScope()
        var lastSearchTapTimestamp by remember { mutableStateOf(0L) }
        navItems.forEach { item ->
            val isSelected = currentRoute != null && currentRoute == item.screen.route
            val selectedColor = if (brutal) `in`.melo.ui.theme.brutalContentOn(pillColor) else pageAccent()
            val unselectedColor = MaterialTheme.colorScheme.label

            val iconPainterResId = if (isSelected && item.selectedIconResId != null && item.selectedIconResId != 0) {
                item.selectedIconResId
            } else {
                item.iconResId
            }
            val localizedLabel = stringResource(id = item.labelResId)
            val iconLambda: @Composable () -> Unit = remember(iconPainterResId, localizedLabel) {
                {
                    Icon(
                        painter = meloPainter(id = iconPainterResId),
                        contentDescription = localizedLabel
                    )
                }
            }
            val selectedIconLambda: @Composable () -> Unit = remember(iconPainterResId, localizedLabel) {
                {
                    Icon(
                        painter = meloPainter(id = iconPainterResId),
                        contentDescription = localizedLabel
                    )
                }
            }
            val labelLambda: (@Composable () -> Unit)? = if (compactMode) {
                null
            } else {
                remember(localizedLabel) {
                    { Text(localizedLabel) }
                }
            }
            val onClickLambda: () -> Unit = remember(item.screen.route, navController, scope) {
                click@{
                    if (!latestNavigationEnabled) {
                        lastSearchTapTimestamp = 0L
                        return@click
                    }

                    val itemRoute = item.screen.route
                    val isSearchTab = itemRoute == Screen.Search.route
                    val isAlreadySelected = latestCurrentRoute == itemRoute

                    if (isSearchTab) {
                        lastSearchTapTimestamp = 0L
                        // A tap on Search while it is open puts the cursor in the field, keyboard up.
                        if (isAlreadySelected) `in`.melo.presentation.screens.SearchFocus.request()
                        else navController.navigateToTopLevelSafely(itemRoute)
                    } else if (!isAlreadySelected) {
                        lastSearchTapTimestamp = 0L
                        if (itemRoute == Screen.Home.route) `in`.melo.presentation.screens.HomeReselect.entered()
                        navController.navigateToTopLevelSafely(itemRoute)
                    } else {
                        lastSearchTapTimestamp = 0L
                        if (itemRoute == Screen.Home.route) `in`.melo.presentation.screens.HomeReselect.request()
                    }
                }
            }
            CustomNavigationBarItem(
                modifier = Modifier.weight(1f).then(
                    if (item.screen == Screen.Library) Modifier.tourAnchor(TourTarget.LIBRARY_TAB) else Modifier
                ),
                selected = isSelected,
                onClick = onClickLambda,
                // Holding Search opens it with the keyboard up, from any tab.
                onLongClick = if (item.screen == Screen.Search) ({
                    if (latestNavigationEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        `in`.melo.presentation.screens.SearchFocus.request()
                        if (latestCurrentRoute != Screen.Search.route) navController.navigateToTopLevelSafely(Screen.Search.route)
                    }
                }) else null,
                enabled = currentRoute != null,
                compactMode = compactMode,
                icon = iconLambda,
                selectedIcon = selectedIconLambda,
                label = labelLambda,
                contentDescription = localizedLabel,
                alwaysShowLabel = true,
                selectedIconColor = selectedColor,
                unselectedIconColor = unselectedColor,
                selectedTextColor = selectedColor,
                unselectedTextColor = unselectedColor,
            )
        }
    }
    // Folded, the bar is the current tab alone; a tap opens it back out.
    val foldedItem = navItems.getOrNull(selectedIndex).takeIf { !split }
    if (foldedItem != null) {
        val label = stringResource(foldedItem.labelResId)
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = ((foldProgress() - 0.4f) / 0.6f).coerceIn(0f, 1f) }
                .then(
                    if (folded) Modifier.clickable(onClickLabel = label) {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onUnfold()
                    } else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = meloPainter(id = foldedItem.selectedIconResId?.takeIf { it != 0 } ?: foldedItem.iconResId),
                contentDescription = if (folded) label else null,
                tint = pageAccent(),
            )
        }
    }
    }
    if (glassPill && showPill && !pill.isFlat && (!folded || split)) {
        GlassSelectionPill(
            motion = pill,
            fillColor = pillColor,
            barGlass = barGlass,
            tabRow = tabRow,
            modifier = Modifier.matchParentSize().pillPlacement(
                center = { pillCenter(pill.position) + Offset(insetPx, insetPx) },
                size = { pill.liveSize(restSize, liftedSize) },
            ),
        )
    }
    }
    }
}

/** How far the selection pill sits in from the bar's own edge. */
private val TabPillInset = 4.dp

/** The folded bar: a circle the mini player's height, at the bar's start edge. */
internal val FoldedTabDiameter = MiniPlayerHeight

/** Between the folded bar and the mini player docked beside it. */
internal val FoldedTabGap get() = foldedTabGap()

/** Neo-Brutalism's folded tab is a cell of the row, so nothing stands between it and the mini player. */
internal fun foldedTabGap(brutal: Boolean = `in`.melo.ui.theme.MeloDesign.brutal): Dp = if (brutal) 0.dp else 8.dp

/** How far the folded bar's circle and the gap after it push the mini player in from the bar's start. */
internal val FoldedTabFootprint get() = foldedTabFootprint()

internal fun foldedTabFootprint(brutal: Boolean = `in`.melo.ui.theme.MeloDesign.brutal): Dp =
    if (brutal) `in`.melo.presentation.brutal.BrutalFoldedTab else FoldedTabDiameter + foldedTabGap(false)

/** One tab's width in the landscape bar, which shows icons only. */
private val SplitTabWidth = 64.dp

/** The landscape bar's width with [tabs] tabs, the mini player docked beside it. */
internal fun splitNavBarWidth(tabs: Int, brutal: Boolean = `in`.melo.ui.theme.MeloDesign.brutal): Dp =
    SplitTabWidth * tabs.coerceAtLeast(1) + if (brutal) 0.dp else TabPillInset * 2

/** The bar's padding inside its slot, either side: the mini player lines up with these edges while folded. */
internal val NavBarSideInset = MeloLayout.Space3 + 8.dp

private class UnfoldedBarSize {
    var width = 0
    var height = 0
}

/**
 * Narrows the bar from its full width down to a circle of [diameter] at its start edge, centred
 * on its height, as [progress] goes from 0 to 1. Measured every frame of the fold, and only then.
 */
private fun Modifier.foldToCircle(progress: () -> Float, diameter: Dp, unfolded: UnfoldedBarSize) =
    layout { measurable, constraints ->
        val fullWidth = constraints.maxWidth
        val fullHeight = constraints.maxHeight
        unfolded.width = fullWidth
        unfolded.height = fullHeight
        val p = progress().coerceIn(0f, 1f)
        val side = diameter.roundToPx().coerceAtMost(minOf(fullWidth, fullHeight))
        val width = (fullWidth + (side - fullWidth) * p).roundToInt()
        val height = (fullHeight + (side - fullHeight) * p).roundToInt()
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(fullWidth, fullHeight) {
            placeable.placeRelative(0, (fullHeight - height) / 2)
        }
    }

/**
 * Narrows the bar from its full width to [width] at its start edge, at its full height, as
 * [progress] goes from 0 to 1, so the tabs lay out again in what is left.
 */
private fun Modifier.narrowToStart(progress: () -> Float, width: Dp) =
    layout { measurable, constraints ->
        val fullWidth = constraints.maxWidth
        val p = progress().coerceIn(0f, 1f)
        val target = width.roundToPx().coerceAtMost(fullWidth)
        val w = (fullWidth + (target - fullWidth) * p).roundToInt()
        val placeable = measurable.measure(Constraints.fixed(w, constraints.maxHeight))
        layout(fullWidth, constraints.maxHeight) { placeable.placeRelative(0, 0) }
    }

@Composable
fun PlayerInternalNavigationBar(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    modifier: Modifier = Modifier,
    navBarStyle: String,
    compactMode: Boolean,
    bottomBarPadding: Dp = 0.dp,
    onSearchIconDoubleTap: () -> Unit = {},
    /** 0 open, 1 folded down to the current tab; read as it changes. */
    foldProgress: () -> Float = { 0f },
    folded: Boolean = false,
    onUnfold: () -> Unit = {},
    /** Landscape: folding narrows the bar to its tabs at the start, the mini player beside it. */
    split: Boolean = false,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        MaterialNavigationBar(navController, navItems, currentRoute, compactMode, modifier)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalTabBar(
            navController, navItems, currentRoute, iconsOnly = compactMode, modifier, foldProgress, folded, onUnfold, split,
        )
        return
    }
    PlayerInternalNavigationItemsRow(
        navController = navController,
        navItems = navItems,
        currentRoute = currentRoute,
        navBarStyle = navBarStyle,
        compactMode = compactMode,
        bottomBarPadding = bottomBarPadding,
        onSearchIconDoubleTap = onSearchIconDoubleTap,
        foldProgress = foldProgress,
        folded = folded,
        onUnfold = onUnfold,
        split = split,
        modifier = modifier
    )
}


/**
 * The tab bar in the Material design: Material 3's own [androidx.compose.material3.NavigationBar],
 * full width on the surface container, with the pill indicator behind the selected tab's icon
 * and the labels below. Tabs act as in melo's bar: a tap on the open Search tab puts the cursor in
 * the field, a tap on the open Home tab scrolls it back to the top.
 */
@Composable
private fun MaterialNavigationBar(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    compactMode: Boolean,
    modifier: Modifier,
) {
    val navigationEnabled = currentRoute != null
    androidx.compose.material3.NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = WindowInsets.navigationBars,
    ) {
        navItems.forEach { item ->
            val selected = currentRoute != null && currentRoute == item.screen.route
            val label = stringResource(item.labelResId)
            val icon = if (selected && item.selectedIconResId != null && item.selectedIconResId != 0) {
                item.selectedIconResId
            } else item.iconResId
            NavigationBarItem(
                selected = selected,
                enabled = navigationEnabled,
                onClick = { openTab(navController, item, selected) },
                // The label names the tab; without one (the compact bar) the icon does.
                icon = { Icon(painter = meloPainter(id = icon), contentDescription = if (compactMode) label else null) },
                label = if (compactMode) null else ({ Text(label, maxLines = 1) }),
                alwaysShowLabel = true,
                modifier = Modifier.tabGestures(navController, item, currentRoute),
            )
        }
    }
}

/** What a tap on a tab does in the looks that draw the bar their own way. */
internal fun openTab(navController: NavHostController, item: BottomNavItem, selected: Boolean) {
    val route = item.screen.route
    when {
        route == Screen.Search.route ->
            if (selected) `in`.melo.presentation.screens.SearchFocus.request()
            else navController.navigateToTopLevelSafely(route)
        !selected -> {
            if (route == Screen.Home.route) `in`.melo.presentation.screens.HomeReselect.entered()
            navController.navigateToTopLevelSafely(route)
        }
        route == Screen.Home.route -> `in`.melo.presentation.screens.HomeReselect.request()
    }
}

/** The rest of such a tab: holding Search opens it with the keyboard up, and the tour points at Library. */
@Composable
internal fun Modifier.tabGestures(navController: NavHostController, item: BottomNavItem, currentRoute: String?): Modifier {
    val haptics = LocalHapticFeedback.current
    val latestRoute by rememberUpdatedState(currentRoute)
    val holdSearch: () -> Unit = remember(navController, haptics) {
        {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            `in`.melo.presentation.screens.SearchFocus.request()
            if (latestRoute != Screen.Search.route) navController.navigateToTopLevelSafely(Screen.Search.route)
        }
    }
    return when {
        item.screen == Screen.Library -> tourAnchor(TourTarget.LIBRARY_TAB)
        item.screen == Screen.Search && currentRoute != null -> onHold(holdSearch)
        else -> this
    }
}

/**
 * A hold on a Material tab, which [NavigationBarItem] has no slot for. It watches the gesture
 * before the tab does, and once the hold fires it takes the rest of the touch so lifting the
 * finger is not also read as a tap. Screen readers get the same action as a long-click.
 */
private fun Modifier.onHold(onHold: () -> Unit): Modifier = this
    .pointerInput(onHold) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                false
            } ?: true
            if (held) {
                onHold()
                do {
                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
    .semantics { onLongClick { onHold(); true } }
