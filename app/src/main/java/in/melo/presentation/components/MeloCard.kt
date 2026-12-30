/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.brutalBox

/** A quiet, rimmed content surface with no tonal or shadow elevation. */
@Composable
fun MeloCard(
    modifier: Modifier = Modifier,
    shape: Shape = MeloLayout.CardShape,
    color: Color = pageCardColor(MaterialTheme.colorScheme.surface),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (`in`.melo.ui.theme.isMaterialDesign() && !LocalMeloGrouped.current) {
        // Material 3's filled card; a colour given by the caller still wins.
        val colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (color == MaterialTheme.colorScheme.surface) MaterialTheme.colorScheme.surfaceContainer else color,
        )
        val inner: @Composable () -> Unit = {
            androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides false) { content() }
        }
        if (onClick == null) androidx.compose.material3.Card(modifier, shape, colors) { inner() }
        else androidx.compose.material3.Card(onClick, modifier, shape = shape, colors = colors) { inner() }
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    if (`in`.melo.ui.theme.isBrutalDesign() && !LocalMeloGrouped.current) {
        // Neo-Brutalism: an outlined paper card with a hard shadow; a tappable one sinks into it.
        val brutalModifier = modifier.brutalBox(
            shape,
            fill = if (color == MaterialTheme.colorScheme.surface) MaterialTheme.colorScheme.surfaceContainer else color,
            shadow = if (`in`.melo.presentation.brutal.LocalBrutalOnPage.current) `in`.melo.ui.theme.BrutalTokens.Shadow else 0.dp,
            interactionSource = if (onClick != null) interactionSource else null,
        )
        val inner: @Composable () -> Unit = {
            androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides false) { content() }
        }
        if (onClick == null) Surface(modifier = brutalModifier, shape = shape, color = Color.Transparent) { inner() }
        else Surface(
            onClick = onClick, modifier = brutalModifier, shape = shape, color = Color.Transparent,
            interactionSource = interactionSource,
        ) { inner() }
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        // A cell of a table: all of it inverts under the finger.
        val inner: @Composable () -> Unit = {
            androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides false) { content() }
        }
        if (onClick == null) androidx.compose.foundation.layout.Box(modifier) { inner() }
        else `in`.melo.presentation.brutal.BrutalPressCell(onClick, modifier, content = inner)
        return
    }
    // Inside a grouped list the card is just a row: no rim, no scale, a highlight on press.
    val grouped = LocalMeloGrouped.current
    val shape = if (grouped) androidx.compose.ui.graphics.RectangleShape else shape
    val panelModifier = modifier
        .meloPanel(shape, color)
    val inner: @Composable () -> Unit = {
        androidx.compose.runtime.CompositionLocalProvider(LocalMeloGrouped provides false) { content() }
    }
    if (onClick == null) {
        Surface(
            modifier = panelModifier,
            shape = shape,
            color = Color.Transparent,
        ) { inner() }
    } else {
        Surface(
            onClick = onClick,
            modifier = panelModifier,
            enabled = true,
            shape = shape,
            color = Color.Transparent,
            interactionSource = interactionSource,
        ) { inner() }
    }
}
