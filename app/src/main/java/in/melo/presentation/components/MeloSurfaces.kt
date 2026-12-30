/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.compositeOver
import `in`.melo.presentation.screens.foldedBar
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.presentation.brutal.brutalSheet
import `in`.melo.ui.theme.brutalSurface
import `in`.melo.ui.theme.brutalSurfaceFlat
import `in`.melo.ui.glass.meloLightGlass
import `in`.melo.ui.glass.meloGlass
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.layout
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import `in`.melo.ui.theme.separator
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloLayout

val LocalSurfaceGradients = staticCompositionLocalOf { true }

/**
 * True for rows placed straight inside a [MeloGroupedList]: their cards and panels draw
 * flat so the group's one rounded surface and hairlines do the grouping. Anything nested
 * inside such a row's card is back to false and keeps its own surface.
 */
val LocalMeloGrouped = staticCompositionLocalOf { false }

/**
 * A segmented grouped list: each row on its own surface, round at the group's ends and
 * tight between rows, with a small gap between them.
 */
@Composable
fun MeloGroupedList(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalTable(modifier, content = content)
        return
    }
    val fill = pageCardColor(MaterialTheme.colorScheme.surfaceContainer)
    androidx.compose.ui.layout.SubcomposeLayout(modifier.fillMaxWidth()) { constraints ->
        val loose = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0,
            maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        // Rows a search has emptied measure to nothing and take no segment.
        val rows = subcompose("rows") {
            androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides true) { content() }
        }.map { it.measure(loose) }.filter { it.height > 0 }
        val gap = `in`.melo.sharedui.components.SEGMENT_ROW_GAP.roundToPx()
        // Each row on its own segment: round outside, tight between rows, a hair of gap apart.
        val segments = subcompose("segments") {
            rows.forEachIndexed { index, _ ->
                val segment = `in`.melo.sharedui.components.segmentShape(index, rows.size)
                Box(Modifier.fillMaxSize().background(fill, segment))
            }
        }.mapIndexed { index, it -> it.measure(androidx.compose.ui.unit.Constraints.fixed(constraints.maxWidth, rows[index].height)) }
        val height = rows.sumOf { it.height } + gap * (rows.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            rows.forEachIndexed { index, row ->
                segments[index].placeRelative(0, y)
                // Clipped to its segment, so a row's press fill takes the same shape.
                row.placeRelativeWithLayer(0, y) {
                    shape = `in`.melo.sharedui.components.segmentShape(index, rows.size)
                    clip = true
                }
                y += row.height + gap
            }
        }
    }
}

/** The same quiet surface, soft gradient and rim across settings, sheets and controls. */
fun Modifier.meloPanel(shape: Shape = MeloLayout.PanelShape, color: Color? = null): Modifier = composed {
    if (LocalMeloGrouped.current) return@composed Modifier
    val colors = MaterialTheme.colorScheme
    // Material: a flat filled card on the surface container, no rim or sheen.
    if (`in`.melo.ui.theme.isMaterialDesign()) return@composed clip(shape).background(color ?: colors.surfaceContainer)
    // Neo-Brutalism: solid paper, ink border, small hard shadow.
    if (`in`.melo.ui.theme.isBrutalDesign()) return@composed brutalSurface(shape, color ?: colors.surfaceContainer, `in`.melo.ui.theme.brutalInk(), shadow = `in`.melo.ui.theme.BrutalTokens.ShadowSmall)
    val ground = color ?: pageCardColor(colors.surface)
    clip(shape)
        .background(ground)
        .background(Brush.verticalGradient(listOf(
            colors.onSurface.copy(alpha = if (LocalSurfaceGradients.current) 0.025f else 0f), Color.Transparent,
        )))
        .border(0.75.dp, Brush.verticalGradient(listOf(
            colors.onSurface.copy(alpha = 0.16f), colors.onSurface.copy(alpha = 0.055f),
            colors.onSurface.copy(alpha = 0.09f),
        )), shape)
}

/**
 * The ground of a small label or count that sits in a row or a header (a badge, a stat, a
 * band's value), the same in every screen: a faint wash of the ink under Melo and Apple,
 * Material's secondary container under Google, and a thin-ruled sticker under Neo-Brutalism.
 */
fun Modifier.meloTagSurface(shape: Shape = MeloLayout.PillShape): Modifier = composed {
    val colors = MaterialTheme.colorScheme
    when {
        `in`.melo.ui.theme.isMaterialDesign() -> clip(shape).background(colors.secondaryContainer, shape)
        `in`.melo.ui.theme.isBrutalDesign() -> brutalSurface(
            shape, colors.surfaceContainer, `in`.melo.ui.theme.brutalInk(),
            shadow = 0.dp, border = `in`.melo.ui.theme.BrutalTokens.Rule,
        )
        else -> clip(shape).background(colors.onSurface.copy(alpha = 0.07f), shape)
    }
}

/**
 * The material of everything that floats over the page (tab bar, mini player): a
 * see-through fill, a hairline round it and a soft shadow, so content scrolling under
 * it stays faintly visible, the way iOS's bar material reads.
 */
fun Modifier.meloBarMaterial(shape: Shape, elevation: Dp = BarShadow): Modifier = composed {
    val colors = MaterialTheme.colorScheme
    // Material: tonal elevation, the container role a step above the page, no hairline or shadow.
    if (`in`.melo.ui.theme.isMaterialDesign()) return@composed background(colors.surfaceContainerHigh, shape)
    // Neo-Brutalism: the bar is a solid block with the ink border, and a hard shadow when it floats.
    if (`in`.melo.ui.theme.isBrutalDesign()) return@composed brutalSurface(shape, barMaterialColor(), `in`.melo.ui.theme.brutalInk())
    // Over the recorded pages the bar is the app's material (Glass or Frost); elsewhere, and in
    // the Solid style, it keeps its own lifted fill.
    if (`in`.melo.ui.glass.LocalAppBackdrop.current != null) return@composed meloGlass(shape)
    shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
        .background(barMaterialColor(), shape)
        .border(MeloLayout.Hairline, colors.separator, shape)
}

/**
 * Glass for a control lying on a page rather than floating over the pages, such as the top
 * capsule and the Home chips. Over the recorded pages it is the app's glass, as the bars are.
 * Inside a page, which nothing there can sample, it is the lightweight glass: the glass's own
 * fill (with the user's tint), light and hairline, and the colour background showing through it.
 */
fun Modifier.meloPageGlass(shape: Shape): Modifier = composed {
    // Material: the one neutral container every round button and capsule wears.
    if (`in`.melo.ui.theme.isMaterialDesign()) return@composed background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
    if (`in`.melo.ui.theme.isBrutalDesign()) return@composed brutalSurface(shape, MaterialTheme.colorScheme.surfaceContainer, `in`.melo.ui.theme.brutalInk(), shadow = `in`.melo.ui.theme.BrutalTokens.ShadowSmall)
    if (`in`.melo.ui.glass.LocalAppBackdrop.current != null) meloGlass(shape)
    else with(Modifier) { meloLightGlass(shape) }
}

/**
 * Every pushed page's frame (Settings and its pages, History, the audio cache, a show):
 * [pageBackground] under it, so the colour background shows through as it does on the tabs,
 * and [topBar] staying where it is: clear at the top, with the page blurred behind it once the
 * page scrolls. Give the bar [meloPageBarColors].
 */
@Composable
fun MeloPageScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** False for a page with something held under its bar: nothing passes under it, and Google's title stays small. */
    scrollsUnderBar: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GooglePageScaffold(topBar, modifier, collapsing = scrollsUnderBar, content = content)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        // The band stays: the page passes under its line.
        Scaffold(modifier.fillMaxSize(), topBar = topBar, containerColor = MaterialTheme.colorScheme.background, content = content)
        return
    }
    val scrolled = rememberScrolledUnder()
    val page = rememberBarBackdrop()
    Scaffold(
        modifier = modifier.fillMaxSize().then(if (scrollsUnderBar) Modifier.nestedScroll(scrolled.connection) else Modifier),
        containerColor = pageBackground(),
        topBar = { StayingBar(scrolled, page, topBar) },
    ) { inner -> Box(Modifier.fillMaxSize().underBar(page)) { content(inner) } }
}

/** The page recorded for a [StayingBar] to blur, or null where nothing is blurred. */
@Composable
internal fun rememberBarBackdrop(): `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop? =
    `in`.melo.presentation.screens.rememberPageBackdrop(blurAllowed = !`in`.melo.ui.glass.LocalMeloSurface.current.blurOff)

/** Marks the page that passes under a [StayingBar]. */
internal fun Modifier.underBar(page: `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop?): Modifier =
    if (page == null) this else layerBackdrop(page)

/**
 * A page's bar that stays while the page scrolls under it: nothing behind it at the top, then the
 * page blurred up to the clock. Melo's is washed in the colour background's light; Apple's is plain,
 * over a thin line.
 */
@Composable
internal fun StayingBar(
    scrolled: ScrolledUnder,
    page: `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop?,
    bar: @Composable () -> Unit,
) {
    Box {
        BarGlass(scrolled, page, Modifier.matchParentSize())
        bar()
    }
}

@Composable
private fun BarGlass(scrolled: ScrolledUnder, page: `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop?, modifier: Modifier) {
    val shown = scrolled.fraction
    if (shown <= 0f) return
    val colors = MaterialTheme.colorScheme
    val apple = `in`.melo.ui.theme.isAppleDesign()
    val light = LocalAmbientAccent.current.takeUnless { apple }
    val fill = light?.copy(alpha = BarLight)?.compositeOver(colors.background) ?: colors.background
    Box(modifier) {
        Box(Modifier.fillMaxSize().foldedBar(page, fill, shown))
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(MeloLayout.Hairline)
                .background(colors.separator.copy(alpha = colors.separator.alpha * shown * if (apple) 1f else 0.5f)),
        )
    }
}

/** How much of the colour background's light the bar takes on. */
private const val BarLight = 0.12f

/** A see-through top bar for [MeloPageScaffold], also once content has scrolled under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun meloPageBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)

/**
 * The fill behind [meloBarMaterial]: lifted grey in dark, white in light. See-through in Glass and
 * Frost, where the pages are not recorded to blur; Solid, and a device without the glass, is opaque.
 */
@Composable
fun barMaterialColor(): Color {
    val colors = MaterialTheme.colorScheme
    if (`in`.melo.ui.theme.isMaterialDesign()) return colors.surfaceContainer
    if (`in`.melo.ui.theme.isBrutalDesign()) return `in`.melo.sharedui.theme.pageChromeFill() ?: colors.surfaceContainer
    val alpha = if (`in`.melo.ui.glass.controlSurfaceStyle() == `in`.melo.ui.glass.MeloSurfaceStyle.SOLID) 1f else BarAlpha
    `in`.melo.sharedui.theme.pageChromeFill()?.let { return it.copy(alpha = alpha) }
    return if (`in`.melo.ui.theme.LocalMeloDarkTheme.current) colors.surfaceContainerHigh.copy(alpha = alpha)
    else colors.surface.copy(alpha = alpha)
}

private const val BarAlpha = 0.88f
private val BarShadow = 3.dp

/**
 * Keeps what fills a sheet from reaching under the status bar: the most height it may take is the
 * sheet's, less the bar. Goes before the scroll, so what does not fit scrolls.
 */
@Composable
fun Modifier.belowStatusBar(): Modifier {
    val bar = WindowInsets.statusBars
    return layout { measurable, constraints ->
        val most = if (constraints.hasBoundedHeight) (constraints.maxHeight - bar.getTop(this)).coerceAtLeast(constraints.minHeight) else constraints.maxHeight
        val placed = measurable.measure(constraints.copy(maxHeight = most))
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }
}

/**
 * Keeps Material's dismissal, focus, insets and drag behavior with Melo's shared surface.
 *
 * With no [containerColor] the sheet wears the app's material:
 * in Glass and Frost it is the screen under it seen through the glass, over the menus' own
 * scrim, so the Language and Theme pickers and every other sheet read as the menus do. Solid,
 * or a device without the glass, keeps the opaque [sheetColor]. A [containerColor] given
 * (a sheet themed by the playing song) keeps that fill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeloBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    // Short sheets get no half-way stop, and a sheet still aimed at one crashes on open.
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = MeloLayout.SheetShape,
    containerColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    dragHandle: @Composable (() -> Unit)? = { MeloSheetGrabber() },
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
    content: @Composable ColumnScope.() -> Unit,
) {
    val screen = `in`.melo.ui.glass.LocalPopupBackdrop.current
    val glass = containerColor == null && screen != null &&
        `in`.melo.ui.glass.LocalMeloSurface.current.style != `in`.melo.ui.glass.MeloSurfaceStyle.SOLID &&
        `in`.melo.ui.glass.isGlassSupported()
    val scrim = `in`.melo.ui.glass.menuScrimColor()
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        // Neo-Brutalism: a solid sheet under one heavy line, right to the screen's edges.
        val insets = contentWindowInsets()
        val fill = containerColor ?: sheetColor()
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            shape = shape,
            containerColor = Color.Transparent,
            contentColor = contentColor,
            scrimColor = scrim,
            tonalElevation = 0.dp,
            dragHandle = null,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .brutalSheet(fill)
                    .windowInsetsPadding(insets),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            ) {
                dragHandle?.invoke()
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalMeloGrouped provides false, LocalAmbientBackground provides false,
                    `in`.melo.presentation.brutal.LocalBrutalOnPage provides false,
                ) {
                    Column(Modifier.fillMaxWidth(), content = content)
                }
            }
        }
        return
    }
    if (glass) {
        // Material lays out and drags the sheet; the glass, the grabber and the insets are drawn
        // inside it, so the glass moves with the sheet and reaches down behind the gesture bar.
        val insets = contentWindowInsets()
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            shape = shape,
            containerColor = Color.Transparent,
            contentColor = contentColor,
            scrimColor = scrim,
            tonalElevation = 0.dp,
            dragHandle = null,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            Column(
                Modifier.fillMaxWidth().clip(shape)
                    .meloGlass(shape, carriesText = true, backdrop = screen, underlay = scrim)
                    .windowInsetsPadding(insets),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            ) {
                dragHandle?.invoke()
                // Over glass, grouped rows take the page's translucent veil rather than solid cards.
                androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides false, LocalAmbientBackground provides true) {
                    Column(Modifier.fillMaxWidth(), content = content)
                }
            }
        }
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor ?: sheetColor(),
        contentColor = contentColor,
        scrimColor = if (`in`.melo.ui.theme.isMaterialDesign()) BottomSheetDefaults.ScrimColor else Color.Black.copy(alpha = 0.4f),
        tonalElevation = 0.dp,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
    ) {
        // A sheet is solid, so what lies on it takes the solid fills, not the page's veil.
        androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides false, LocalAmbientBackground provides false) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

/**
 * Every sheet's fill, like an iOS sheet: the raised grey in dark (so it stands off the
 * black page behind), plain white in light.
 */
@Composable
fun sheetColor(): Color =
    // Material: the sheet's own container role.
    if (`in`.melo.ui.theme.isMaterialDesign()) MaterialTheme.colorScheme.surfaceContainerLow
    // Neo-Brutalism: the cells its rows are made of.
    else if (`in`.melo.ui.theme.isBrutalDesign()) MaterialTheme.colorScheme.surfaceContainer
    else if (`in`.melo.ui.theme.LocalMeloDarkTheme.current) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface

/** The small grey bar at the top of a sheet that says it can be dragged down. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MeloSheetGrabber(color: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material's own drag handle, which also carries the sheet's accessibility actions.
        BottomSheetDefaults.DragHandle()
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalGrabber()
        return
    }
    Box(
        Modifier.padding(top = MeloLayout.Space2, bottom = MeloLayout.Space3)
            .size(width = 36.dp, height = 5.dp)
            .clip(MeloLayout.PillShape)
            .background(color),
    )
}
