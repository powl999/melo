/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.layout.widthIn
import `in`.melo.presentation.components.LocalRowPlace
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.sharedui.components.SEGMENT_INNER_CORNER
import `in`.melo.sharedui.components.SEGMENT_ROW_GAP
import `in`.melo.sharedui.components.SegmentPlace
import `in`.melo.ui.theme.MeloAlpha

/**
 * A group of rows that does not know how many it holds, for a sheet whose rows come and go: the
 * group rounds its own ends and every row in it is a middle one.
 */
@Composable
fun GoogleRowCluster(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRowPlace provides SegmentPlace.MIDDLE) {
        Column(
            modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge).clip(GoogleTokens.Group),
            verticalArrangement = Arrangement.spacedBy(SEGMENT_ROW_GAP),
        ) { content() }
    }
}

/** What a sheet is about, with its like button when it can be liked. */
@Composable
internal fun GoogleSheetHeader(
    artwork: String?,
    title: String,
    subtitle: String,
    liked: Boolean,
    onLike: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = GoogleTokens.Tile,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge).padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmartImage(artwork, contentDescription = null, shape = shape, modifier = Modifier.size(56.dp))
        GooglePlainText(title, subtitle, Modifier.weight(1f))
        if (onLike != null) GoogleIconButton(onLike, active = liked) {
            Icon(
                if (liked) MeloIcons.Favorite else MeloIcons.FavoriteBorder,
                stringResource(if (liked) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites),
            )
        }
    }
}

/** One of [GoogleQuickActions]. */
class GoogleQuickAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** The actions a sheet is mostly opened for, side by side as one connected group. */
@Composable
internal fun GoogleQuickActions(actions: List<GoogleQuickAction>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge).height(IntrinsicSize.Min).clip(GoogleTokens.Large),
        horizontalArrangement = Arrangement.spacedBy(SEGMENT_ROW_GAP),
    ) {
        actions.forEach { action ->
            Column(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 64.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(SEGMENT_INNER_CORNER))
                    .background(scheme.surfaceContainerHighest)
                    .clickable(role = Role.Button, onClick = action.onClick)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Icon(action.icon, null, Modifier.size(GoogleTokens.Icon), tint = scheme.onSurface)
                val style = MaterialTheme.typography.labelMedium
                Text(
                    action.label, style = style, color = scheme.onSurface, textAlign = TextAlign.Center, maxLines = 2,
                    autoSize = TextAutoSize.StepBased(style.fontSize * 0.8f, style.fontSize, style.fontSize * 0.1f),
                )
            }
        }
    }
}

/** An action of a sheet: a second line under its name, and at the end what it is set to, an arrow or its switch. */
@Composable
internal fun GoogleActionRow(
    icon: ImageVector,
    label: String,
    value: String?,
    tone: GoogleTone,
    enabled: Boolean,
    reason: String? = null,
    leads: Boolean = false,
    checked: Boolean? = null,
    red: Boolean = false,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Only the name is dimmed: the reason under it is what there is to read.
    val dim = if (enabled) Modifier else Modifier.alpha(MeloAlpha.Disabled)
    GoogleRow(
        if (enabled) modifier else modifier.semantics(mergeDescendants = true) { disabled() },
        onClick = onClick.takeIf { enabled }, role = role, endPadding = 16.dp,
    ) {
        GoogleIconDisc(tone, dim) { Icon(icon, contentDescription = null, Modifier.size(GoogleTokens.IconSmall), tint = if (red) scheme.error else androidx.compose.material3.LocalContentColor.current) }
        Column(Modifier.weight(1f)) {
            Text(label, dim, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = if (red) scheme.error else scheme.onSurface)
            if (reason != null) Text(reason, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        if (value != null) Text(
            value, Modifier.widthIn(max = 150.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        if (checked != null) `in`.melo.ui.glass.MeloSwitch(checked, null, enabled = enabled)
        if (leads) Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(GoogleTokens.IconSmall), tint = scheme.onSurfaceVariant)
    }
}
