/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.components.RowSlot
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.icons.MeloIcons
import kotlinx.coroutines.delay

internal val headingModifier: Modifier = Modifier.semantics { heading() }

/**
 * The header over a section. Where the section opens a page of its own the header ends in a
 * tonal arrow and the whole of it opens the page.
 */
@Composable
fun GoogleSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    subtitle: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = GoogleTokens.Edge),
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = title, onClick = onOpen) else Modifier)
            .heightIn(min = GoogleTokens.Target)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, headingModifier, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
        if (onOpen != null) Box(
            Modifier.size(32.dp).clip(GoogleTokens.Round).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(GoogleTokens.IconSmall), MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Material Expressive's cookie, for the lead artist and for empty pages. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun googleCookieShape(): Shape = MaterialShapes.Cookie12Sided.toShape()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun googleCloverShape(): Shape = MaterialShapes.Clover4Leaf.toShape()

/** An empty page, a search with nothing in it, or a failure: what happened, and one way on. */
@Composable
fun GoogleStateView(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    action: String? = null,
    actionIcon: ImageVector? = null,
    isError: Boolean = false,
    onAction: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.padding(bottom = 8.dp).size(112.dp).clip(googleCookieShape())
                .background(if (isError) colors.errorContainer else colors.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, Modifier.size(32.dp), if (isError) colors.onErrorContainer else colors.onSecondaryContainer)
        }
        Text(title, headingModifier, style = MaterialTheme.typography.titleLarge, color = colors.onSurface, textAlign = TextAlign.Center)
        if (message != null) Text(message, Modifier.widthIn(max = 360.dp), style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) Button(onAction, Modifier.padding(top = 8.dp).heightIn(min = GoogleTokens.Target)) {
            if (actionIcon != null) Icon(actionIcon, contentDescription = null, Modifier.padding(end = 8.dp).size(GoogleTokens.IconSmall))
            Text(action)
        }
    }
}

/** One line across the top of a page that still works: offline, or a refresh that failed. */
@Composable
fun GoogleBanner(icon: ImageVector, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(GoogleTokens.Group).background(colors.surfaceContainerHigh)
            .heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant)
        Text(text, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        if (action != null) TextButton(onAction, Modifier.heightIn(min = GoogleTokens.Target)) { Text(action) }
    }
}

/** A wait of unknown length: nothing for the first moment, so a quick answer does not flash it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GoogleLoading(modifier: Modifier = Modifier, delayMillis: Long = 200) {
    var shown by remember { mutableStateOf(delayMillis == 0L) }
    LaunchedEffect(Unit) { delay(delayMillis); shown = true }
    Box(modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
        if (shown) ContainedLoadingIndicator()
    }
}

/** A block standing in for something still loading, in its real size and [shape]. It does not move. */
@Composable
fun GoogleSkeleton(modifier: Modifier = Modifier, shape: Shape = GoogleTokens.Tile) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
}

/** Rows still loading, in the shape of the group they will be. */
@Composable
fun GoogleRowSkeleton(count: Int, modifier: Modifier = Modifier, height: Dp = GoogleTokens.RowMinHeight) {
    Column(modifier) {
        repeat(count) { index ->
            RowSlot(index, count) { GoogleSkeleton(Modifier.fillMaxWidth().heightIn(min = height), googleRowShape()) }
        }
    }
}
