/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight as MenuFontWeight
import androidx.compose.ui.unit.sp
import `in`.melo.ui.glass.meloMenuColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloTextSize

/** True while the rows are drawn in a popover menu rather than on a sheet. */
internal val LocalMenuRows = staticCompositionLocalOf { false }

/**
 * One line of a menu: the glyph, the label and its second line, and at the end what it is set to,
 * an arrow where it [leads] to a page, or its switch. Rows sit in groups kept apart by
 * [ActionGroupSeparator]. Apple's rows end with their glyph instead of leading with it.
 */
@Composable
internal fun ActionRow(
    icon: ImageVector,
    label: String,
    value: String? = null,
    tint: Color? = null,
    enabled: Boolean = true,
    /** A second line: what the row does, or why one that is not [enabled] can't be used. */
    reason: String? = null,
    leads: Boolean = false,
    /** Given for a row that is a switch. */
    checked: Boolean? = null,
    /** For what takes something away. */
    red: Boolean = false,
    onClick: () -> Unit,
) {
    val press = if (checked != null) Modifier.semantics { toggleableState = androidx.compose.ui.state.ToggleableState(checked) } else Modifier
    val role = if (checked != null) Role.Switch else Role.Button
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalActionRow(
            icon, label, value, red = red, enabled = enabled, reason = reason, leads = leads, checked = checked, modifier = press, role = role,
            minHeight = if (LocalMenuRows.current) 48.dp else 52.dp, onClick = onClick,
        )
        return
    }
    val inMenu = LocalMenuRows.current
    if (`in`.melo.ui.theme.isMaterialDesign() && !inMenu) {
        val tone = if (tint != null) `in`.melo.presentation.material.GoogleTone.PRIMARY else `in`.melo.presentation.material.GoogleTone.NEUTRAL
        `in`.melo.presentation.material.GoogleActionRow(icon, label, value, tone, enabled, reason, leads, checked, red, press, role, onClick)
        return
    }
    val menu = meloMenuColors()
    val scheme = MaterialTheme.colorScheme
    val apple = `in`.melo.ui.theme.isAppleDesign()
    val alpha = if (enabled) 1f else 0.4f
    val name = (if (red) `in`.melo.ui.theme.meloDestructiveColor else if (inMenu) menu.label else scheme.onSurface).copy(alpha = alpha)
    val quiet = if (inMenu) menu.secondaryLabel else scheme.onSurfaceVariant
    val sign = (if (red) `in`.melo.ui.theme.meloDestructiveColor else tint ?: if (apple) scheme.primary else name).copy(alpha = alpha)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (inMenu && !apple) Modifier.padding(horizontal = 8.dp).clip(`in`.melo.ui.theme.meloRounded(14.dp)) else Modifier)
            .background(if (!pressed) Color.Transparent else if (inMenu) menu.pressed else scheme.onSurface.copy(alpha = 0.08f))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = role, onClick = onClick)
            .then(press)
            .heightIn(min = if (inMenu) 44.dp else 50.dp)
            .padding(horizontal = if (inMenu && !apple) 12.dp else if (apple) 16.dp else 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!apple) {
            Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = sign, modifier = Modifier.size(21.dp)) }
            Spacer(Modifier.width(if (inMenu) 12.dp else 16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = label, color = name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = if (`in`.melo.ui.theme.isMaterialDesign()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyLarge.copy(fontSize = MeloTextSize.Title, lineHeight = 21.sp, letterSpacing = (-0.3).sp),
            )
            if (reason != null) Text(reason, style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        if (value != null) Text(value, Modifier.widthIn(max = 130.dp).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium, color = quiet.copy(alpha = quiet.alpha * alpha), maxLines = 1, overflow = TextOverflow.Ellipsis)
        when {
            checked != null -> `in`.melo.ui.glass.MeloSwitch(checked, null, Modifier.padding(start = 12.dp), enabled = enabled)
            leads -> Icon(`in`.melo.presentation.icons.MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.padding(start = 6.dp).size(16.dp), tint = quiet)
            apple -> Icon(icon, contentDescription = null, Modifier.padding(start = 12.dp).size(20.dp), tint = sign)
        }
    }
}

/** A run of rows between two breaks: one segmented group on Google's sheets, an inset card with lines between the rows on Apple's. */
@Composable
internal fun ActionGroup(content: @Composable () -> Unit) {
    val inMenu = LocalMenuRows.current
    if (`in`.melo.ui.theme.isMaterialDesign() && !inMenu) `in`.melo.presentation.material.GoogleRowCluster(content = content)
    else if (`in`.melo.ui.theme.isAppleDesign()) {
        val scheme = MaterialTheme.colorScheme
        LinedRows(
            if (inMenu) Modifier else Modifier.padding(horizontal = 16.dp).clip(`in`.melo.ui.theme.meloRounded(12.dp)).background(scheme.onSurface.copy(alpha = 0.06f)),
            if (inMenu) meloMenuColors().separator else scheme.onSurface.copy(alpha = 0.12f), content,
        )
    }
    else content()
}

/** Rows with a thin line between each two; a row that takes no room takes no line. */
@Composable
private fun LinedRows(modifier: Modifier, line: Color, content: @Composable () -> Unit) {
    var tops by remember { mutableStateOf(emptyList<Int>()) }
    Layout(
        content,
        modifier.fillMaxWidth().drawWithContent {
            drawContent()
            val inset = 16.dp.toPx()
            tops.forEach { drawRect(line, Offset(inset, it.toFloat()), Size(size.width - inset, 1f)) }
        },
    ) { measurables, constraints ->
        val rows = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val at = rows.runningFold(0) { y, row -> y + row.height }
        tops = rows.indices.filter { rows[it].height > 0 && at[it] > 0 }.map { at[it] }
        layout(rows.maxOfOrNull { it.width } ?: 0, at.last()) { rows.forEachIndexed { i, row -> row.placeRelative(0, at[i]) } }
    }
}

/** The break between groups of rows. */
@Composable
internal fun ActionGroupSeparator() {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        MeloMenuDivider()
        return
    }
    if ((`in`.melo.ui.theme.isMaterialDesign() || `in`.melo.ui.theme.isAppleDesign()) && !LocalMenuRows.current) {
        Spacer(Modifier.height(12.dp))
        return
    }
    if (LocalMenuRows.current) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(17.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(meloMenuColors().separator))
        }
        return
    }
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 6.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    )
}
