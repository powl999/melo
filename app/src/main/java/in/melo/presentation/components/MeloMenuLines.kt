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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.presentation.brutal.Brutal
import `in`.melo.presentation.brutal.BrutalIconKey
import `in`.melo.presentation.brutal.BrutalRow
import `in`.melo.presentation.brutal.BrutalSwitch
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.glass.MeloSwitch
import `in`.melo.ui.glass.meloMenuColors
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign

/**
 * A row of a menu that has pages: a name, what it is set to, and an arrow where it [leads] on.
 * Given [checked] it is a switch, given [chosen] one of several answers. Apple's rows carry no
 * symbol and stand on thin lines; the others lead with one.
 */
@Composable
internal fun MenuLine(
    label: String,
    icon: ImageVector,
    value: String? = null,
    /** Why the row can't be used, under its name. */
    reason: String? = null,
    enabled: Boolean = true,
    leads: Boolean = true,
    checked: Boolean? = null,
    chosen: Boolean? = null,
    /** The first row of its group, with no line over it. */
    first: Boolean = false,
    onClick: () -> Unit,
) {
    val words: @Composable (Modifier) -> Unit = { at ->
        Column(at) {
            Text(label, style = if (isBrutalDesign()) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (reason != null) Text(reason, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (isBrutalDesign()) {
        BrutalRow(
            modifier = if (checked != null) Modifier.semantics { toggleableState = ToggleableState(checked) } else Modifier,
            onClick = onClick, enabled = enabled, chosen = chosen, role = if (checked != null) Role.Switch else if (chosen != null) Role.RadioButton else Role.Button,
            minHeight = 50.dp, startPadding = 0.dp, endPadding = 14.dp, ruleOver = false,
        ) {
            Box(Modifier.padding(start = 12.dp).size(28.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, Modifier.size(20.dp)) }
            words(Modifier.weight(1f).padding(vertical = 4.dp))
            if (value != null) Text(value, Modifier.widthIn(max = 120.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (checked != null) BrutalSwitch(checked, null)
            if (leads) Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(18.dp))
        }
        return
    }
    val material = isMaterialDesign()
    val quiet = if (material) MaterialTheme.colorScheme.onSurfaceVariant else meloMenuColors().secondaryLabel
    val press = when {
        checked != null -> Modifier.toggleable(checked, enabled, Role.Switch) { onClick() }
        chosen != null -> Modifier.selectable(chosen, enabled, Role.RadioButton, onClick = onClick)
        else -> Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Column {
        if (isAppleDesign() && !first) Box(Modifier.fillMaxWidth().height(MeloLayout.Hairline).background(quiet.copy(alpha = 0.25f)))
        Row(
            Modifier.fillMaxWidth().then(press).heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 4.dp).alpha(if (enabled) 1f else 0.45f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isAppleDesign()) Icon(icon, contentDescription = null, Modifier.padding(end = 14.dp).size(20.dp), tint = if (material) quiet else LocalContentColor.current)
            words(Modifier.weight(1f))
            if (value != null) Text(value, Modifier.widthIn(max = 120.dp).padding(start = MeloLayout.Space2), color = quiet, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (checked != null) MeloSwitch(checked, null, Modifier.padding(start = MeloLayout.Space2))
            if (leads) Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.padding(start = MeloLayout.Space1).size(16.dp), tint = quiet)
        }
    }
}

/** Between two groups of [MenuLine]s: a line in Melo's look, a band in Apple's and Neo-Brutalism's; Google's run on. */
@Composable
internal fun MenuBreak() {
    if (isMaterialDesign()) return
    if (isBrutalDesign() || isAppleDesign()) {
        MeloMenuDivider()
        return
    }
    HorizontalDivider(Modifier.padding(horizontal = MeloLayout.Space4, vertical = MeloLayout.Space1), color = meloMenuColors().separator)
}

/** The top of a page inside a menu: back to the menu, and the page's name. */
@Composable
internal fun MenuPageTitle(title: String, onBack: () -> Unit) {
    val back = stringResource(R.string.common_back)
    if (isBrutalDesign()) {
        Row(Modifier.fillMaxWidth().background(Brutal.cell).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            BrutalIconKey(MeloIcons.ArrowBack, back, onBack)
            Text(title, Modifier.weight(1f).padding(start = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Brutal.ink))
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = MeloLayout.Space2), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clickable(onClickLabel = back, role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(MeloIcons.ArrowBack, contentDescription = back, Modifier.size(20.dp)) }
        Text(title, Modifier.weight(1f).padding(horizontal = MeloLayout.Space1).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}
