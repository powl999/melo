/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.melo.ui.glass.MeloMenuPopover
import `in`.melo.ui.glass.meloMenuColors
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.MeloTextSize

/**
 * The pop-up menu behind every "more" button, drawn like an iOS menu: one rounded
 * panel frosted over the blurred app, grown out of its button, rows with the label
 * first and the icon at the end, and a thicker band between groups ([MeloMenuDivider]).
 *
 * Compose it inside the button's Box, as a DropdownMenu would be: it lines up
 * with that box.
 */
@Composable
fun MeloMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    MeloMenuPopover(expanded = expanded, onDismiss = onDismiss, content = content)
}

/** One row: the label, what it stands at now ([value]), then its icon at the far end. Pressing washes the row instead of a ripple. */
@Composable
fun MeloMenuItem(label: String, icon: @Composable () -> Unit, enabled: Boolean = true, destructive: Boolean = false, value: String? = null, onClick: () -> Unit) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material: a dropdown menu item, the icon leading as Material places it.
        val ink = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        androidx.compose.material3.DropdownMenuItem(
            text = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            onClick = onClick,
            enabled = enabled,
            leadingIcon = icon,
            trailingIcon = value?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
            colors = androidx.compose.material3.MenuDefaults.itemColors(
                textColor = ink,
                leadingIconColor = if (destructive) ink else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalMenuRow(label, icon, enabled, destructive, value, onClick)
        return
    }
    val colors = meloMenuColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val ink = (if (destructive) MaterialTheme.colorScheme.error else colors.label)
        .let { if (enabled) it else it.copy(alpha = 0.38f) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RowShape)
            .background(if (pressed) colors.pressed else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = MenuRowHeight)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MeloTextSize.Title, lineHeight = 21.sp, letterSpacing = (-0.3).sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (value != null) Text(value, Modifier.padding(start = MeloLayout.Space2), color = colors.secondaryLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        Spacer(Modifier.width(MeloLayout.Space3))
        CompositionLocalProvider(LocalContentColor provides ink) {
            Box(Modifier.size(MeloLayout.IconMedium), contentAlignment = Alignment.Center) { icon() }
        }
    }
}

/** The band between two groups of a [MeloMenu]. */
@Composable
fun MeloMenuDivider() {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = MeloLayout.Space2))
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        // Under the line the row above already has: a break twice as heavy again.
        Box(Modifier.fillMaxWidth().height(3.dp).background(`in`.melo.ui.theme.brutalInk()))
        return
    }
    Box(
        Modifier.fillMaxWidth().padding(vertical = MeloLayout.Space1).height(MeloLayout.Space2)
            .background(meloMenuColors().separator),
    )
}

private val RowShape get() = RoundedCornerShape(MeloLayout.CornerRow)
private val MenuRowHeight = 44.dp
