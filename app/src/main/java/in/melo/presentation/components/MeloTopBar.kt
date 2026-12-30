/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.separator

/**
 * A page's top bar the way iOS draws it: a large bold title sitting on the page, which
 * shrinks into a small title on a see-through bar (with a hairline under it) once the
 * page scrolls. Pair it with [TopAppBarDefaults.exitUntilCollapsedScrollBehavior] and
 * hang that behaviour's nestedScrollConnection on the page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeloLargeTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = Color.Transparent,
    scrolledContainerColor: Color = barMaterialColor(),
    showHairline: Boolean = true,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material 3's large top app bar, collapsing to the small bar on the scrolled container.
        LargeTopAppBar(
            title = { Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (containerColor == Color.Transparent) MaterialTheme.colorScheme.surface else containerColor,
            ),
            scrollBehavior = scrollBehavior,
        )
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        // The band stays where it is, so scrolling must not wait for a bar to fold.
        androidx.compose.runtime.SideEffect { scrollBehavior.state.heightOffsetLimit = 0f }
        `in`.melo.presentation.brutal.BrutalPageBand(title, modifier, navigation = { navigationIcon() }, actions = actions)
        return
    }
    val colors = MaterialTheme.colorScheme
    // Neo-Brutalism rules the collapsed bar off with a full ink line instead of a hairline.
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val hairline = if (brutal) colors.outline else colors.separator
    val rule = if (brutal) `in`.melo.ui.theme.BrutalTokens.Border else MeloLayout.Hairline
    LargeTopAppBar(
        title = {
            Text(
                title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold,
            )
        },
        modifier = modifier.drawWithContent {
            drawContent()
            val shown = scrollBehavior.state.collapsedFraction
            if (showHairline && shown > 0f) {
                val y = size.height - rule.toPx() / 2f
                drawLine(hairline, Offset(0f, y), Offset(size.width, y), rule.toPx(), alpha = shown)
            }
        },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = scrolledContainerColor,
            titleContentColor = colors.label,
            navigationIconContentColor = colors.label,
            actionIconContentColor = colors.label,
        ),
        scrollBehavior = scrollBehavior,
        expandedHeight = 112.dp,
    )
}
