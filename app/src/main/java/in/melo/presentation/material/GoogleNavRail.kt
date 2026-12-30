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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import `in`.melo.BottomNavItem
import `in`.melo.presentation.components.tabGestures
import `in`.melo.presentation.components.openTab
import `in`.melo.presentation.icons.meloPainter

/** The tabs beside the pages of a wide window. It scrolls where the window is shorter than its tabs. */
@Composable
internal fun GoogleNavRail(
    navController: NavHostController,
    navItems: List<BottomNavItem>,
    currentRoute: String?,
    /** Icons alone, by the bar's own setting. */
    compact: Boolean,
    /** The rail, with what a cutout or the system bar takes at the window's start. */
    width: Dp,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier.width(width).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)),
    ) {
        Column(
            Modifier.width(GoogleRailWidth).verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(vertical = 4.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            navItems.forEach { item ->
                val selected = currentRoute != null && currentRoute == item.screen.route
                val label = stringResource(item.labelResId)
                val icon = item.selectedIconResId?.takeIf { selected && it != 0 } ?: item.iconResId
                NavigationRailItem(
                    selected = selected,
                    enabled = currentRoute != null,
                    onClick = { openTab(navController, item, selected) },
                    icon = { Icon(meloPainter(id = icon), contentDescription = if (compact) label else null) },
                    label = if (compact) null else ({ Text(label, maxLines = 1) }),
                    modifier = Modifier.tabGestures(navController, item, currentRoute),
                )
            }
        }
    }
}
