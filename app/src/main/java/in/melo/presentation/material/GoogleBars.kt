/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize

/** The collapsing title of the page being drawn, or null where the bar stays small. */
@OptIn(ExperimentalMaterial3Api::class)
val LocalPageBar = compositionLocalOf<TopAppBarScrollBehavior?> { null }

/** True inside a Google top app bar, whose icon buttons have no container of their own. */
val LocalInGoogleBar = staticCompositionLocalOf { false }

/** Every pushed page of the Google theme: a solid page whose large title folds into the bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GooglePageScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    collapsing: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.fillMaxSize().then(if (collapsing) Modifier.nestedScroll(behavior.nestedScrollConnection) else Modifier),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { CompositionLocalProvider(LocalPageBar provides behavior.takeIf { collapsing }, content = topBar) },
        content = content,
    )
}

/** The bar of [GooglePageScaffold], or a small bar where there is nothing to fold it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GooglePageBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = Color.Unspecified,
    large: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val bar = TopAppBarDefaults.topAppBarColors(
        containerColor = if (containerColor == Color.Unspecified) colors.surface else containerColor,
        scrolledContainerColor = if (containerColor == Color.Unspecified) colors.surfaceContainer else containerColor,
        navigationIconContentColor = colors.onSurface, titleContentColor = colors.onSurface, actionIconContentColor = colors.onSurface,
    )
    val behavior = LocalPageBar.current
    CompositionLocalProvider(LocalInGoogleBar provides true) {
        if (behavior != null && large) LargeFlexibleTopAppBar(
            title = { Box(headingModifier) { title() } }, modifier = modifier, navigationIcon = navigationIcon, actions = actions,
            colors = bar, scrollBehavior = behavior,
        ) else TopAppBar(
            title = { Box(headingModifier) { title() } }, modifier = modifier, navigationIcon = navigationIcon, actions = actions, colors = bar,
        )
    }
}

/**
 * The bar over a tab: its name, melo's mark beside it while there is room, and the tab's buttons
 * on tonal discs. [center] takes what is left between them (Home's chips on a phone on its side).
 */
@Composable
internal fun GoogleTabBar(
    title: String,
    modifier: Modifier = Modifier,
    mark: (@Composable () -> Unit)? = null,
    center: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    Layout(
        contents = listOf(
            {
                Text(title, headingModifier, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            { mark?.invoke() },
            { center?.invoke() },
            { Row(verticalAlignment = Alignment.CenterVertically, content = actions) },
        ),
        modifier = modifier
            .fillMaxWidth()
            // Solid, so a list never shows through it.
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(if (center == null) 64.dp else 56.dp)
            // The discs are drawn 4dp inside their touch areas, so they end on the page's edge.
            .padding(start = 16.dp, end = 12.dp),
    ) { (titles, marks, centers, buttons), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val gap = 8.dp.roundToPx()
        val end = buttons.map { it.measure(loose) }
        val endWidth = end.sumOf { it.width }
        val room = (constraints.maxWidth - endWidth).coerceAtLeast(0)
        val name = titles.map { it.measure(loose.copy(maxWidth = room)) }
        val nameWidth = name.sumOf { it.width }
        val sign = marks.map { it.measure(loose) }
        val signWidth = sign.sumOf { it.width }
        val signFits = signWidth > 0 && nameWidth + gap + signWidth <= room
        val startWidth = nameWidth + if (signFits) gap + signWidth else 0
        val middle = centers.map { it.measure(loose.copy(maxWidth = (room - startWidth - gap * 2).coerceAtLeast(0))) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            fun middleOf(height: Int) = (constraints.maxHeight - height) / 2
            name.forEach { it.placeRelative(0, middleOf(it.height)) }
            if (signFits) sign.forEach { it.placeRelative(nameWidth + gap, middleOf(it.height)) }
            middle.forEach { it.placeRelative(startWidth + gap * 2, middleOf(it.height)) }
            end.forEach { it.placeRelative(constraints.maxWidth - endWidth, middleOf(it.height)) }
        }
    }
}
