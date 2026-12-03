/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import `in`.melo.presentation.components.meloPress
import `in`.melo.ui.glass.meloLightGlass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloLayout

/** Shared category control: a quiet outline and a clear filled selection. */
@Composable
fun TabAnimation(
    modifier: Modifier = Modifier,
    index: Int,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    onSelectedColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    onUnselectedColor: Color = MaterialTheme.colorScheme.onSurface,
    /** Outline an unselected tab; off where the tabs already sit inside a shared track. */
    unselectedBorder: Boolean = true,
    shape: Shape = MeloLayout.CardShape,
    title: String,
    selectedIndex: Int,
    onClick: () -> Unit,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    content: @Composable () -> Unit,
) {
    val selected = index == selectedIndex
    val haptics = LocalHapticFeedback.current
    val background by animateColorAsState(if (selected) selectedColor else unselectedColor, tween(200), label = "tabFill")
    val ink by animateColorAsState(if (selected) onSelectedColor else onUnselectedColor, tween(200), label = "tabInk")

    val press = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp).heightIn(min = 40.dp)
            .meloPress(press)
            .then(
                if (!selected && unselectedBorder) Modifier.meloLightGlass(shape, carriesText = true)
                else Modifier.clip(shape).background(background)
            )
            .selectable(
                selected = selected,
                interactionSource = press,
                indication = null,
                role = Role.Tab,
                onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge, content)
        }
    }
}
