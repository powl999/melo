/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The colours a control wears: a plain page's, or the player's, which stands on the song's container. */
data class GoogleControlColors(
    val container: Color,
    val content: Color,
    val activeContainer: Color,
    val activeContent: Color,
)

@Composable
fun googlePageControls(): GoogleControlColors = with(MaterialTheme.colorScheme) {
    GoogleControlColors(surfaceContainerHigh, onSurface, secondaryContainer, onSecondaryContainer)
}

@Composable
fun googlePlayerControls(): GoogleControlColors = with(MaterialTheme.colorScheme) {
    GoogleControlColors(surface, onSurface, primary, onPrimary)
}

/** A round tonal icon button: 40dp drawn, 48dp to the finger, squaring off while it is pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GoogleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: GoogleControlColors = googlePageControls(),
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = GoogleTokens.BarButton,
    content: @Composable () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().size(size),
        enabled = enabled,
        shapes = IconButtonShapes(GoogleTokens.Round, RoundedCornerShape(size / 4)),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (active) colors.activeContainer else colors.container,
            contentColor = if (active) colors.activeContent else colors.content,
        ),
        content = content,
    )
}

/** One button of a [GoogleButtonRow]. */
class GoogleGroupItem(
    val active: Boolean = false,
    val enabled: Boolean = true,
    /** Read out for a button drawn with an icon alone. */
    val description: String? = null,
    val modifier: Modifier = Modifier,
    val onClick: () -> Unit,
    val content: @Composable () -> Unit,
)

/**
 * Material Expressive's connected button group: buttons a hair apart, the group's ends round,
 * and a chosen one turning into a full pill in the active colour.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GoogleButtonRow(
    items: List<GoogleGroupItem>,
    modifier: Modifier = Modifier,
    colors: GoogleControlColors = googlePageControls(),
    height: Dp = GoogleTokens.Target,
    /** What the buttons are to a screen reader: one choice of several, switches, or plain buttons. */
    itemRole: Role = Role.Button,
    /** Null lets every button take the room its content needs. */
    itemWeight: Float? = 1f,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp),
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            ToggleButton(
                checked = item.active,
                onCheckedChange = { item.onClick() },
                enabled = item.enabled,
                shapes = when {
                    items.size == 1 -> ToggleButtonShapes(GoogleTokens.Round, RoundedCornerShape(height / 4), GoogleTokens.Round)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = colors.container, contentColor = colors.content,
                    checkedContainerColor = colors.activeContainer, checkedContentColor = colors.activeContent,
                ),
                contentPadding = contentPadding,
                modifier = Modifier
                    .then(if (itemWeight != null) Modifier.weight(itemWeight) else Modifier)
                    .height(height)
                    .then(item.modifier)
                    .semantics {
                        role = itemRole
                        item.description?.let { contentDescription = it }
                    },
            ) { item.content() }
        }
    }
}

/** One choice of a few, by name. Long names shrink to fit rather than being cut. */
@Composable
fun GoogleToggleGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    colors: GoogleControlColors = with(MaterialTheme.colorScheme) {
        GoogleControlColors(surfaceContainerHighest, onSurface, primary, onPrimary)
    },
    enabled: Boolean = true,
    optionEnabled: (Int) -> Boolean = { true },
) {
    GoogleButtonRow(
        items = options.mapIndexed { index, label ->
            GoogleGroupItem(active = index == selectedIndex, enabled = enabled && optionEnabled(index), onClick = { onSelect(index) }) {
                val style = MaterialTheme.typography.labelLarge
                Text(
                    label, maxLines = 1, style = style,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = style.fontSize * 0.7f, maxFontSize = style.fontSize, stepSize = style.fontSize * 0.05f,
                    ),
                )
            }
        },
        modifier = modifier,
        colors = colors,
        itemRole = Role.RadioButton,
    )
}
