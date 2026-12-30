/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.components.LocalRowPlace
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import `in`.melo.sharedui.components.SEGMENT_INNER_CORNER
import `in`.melo.sharedui.components.SEGMENT_ROW_GAP
import `in`.melo.sharedui.components.SegmentPlace
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.sharedui.components.segmentCorners
import `in`.melo.sharedui.components.segmentPlace
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.isMaterialDesign

/** The shape of a row at [place], opening up to the group's own corner all round as [round] goes to 1. */
private fun rowShape(place: SegmentPlace, round: Float): Shape {
    val (top, bottom) = segmentCorners(place, GoogleTokens.GroupCorner, SEGMENT_INNER_CORNER)
    val t = round.coerceIn(0f, 1f)
    val topCorner = lerp(top, GoogleTokens.GroupCorner, t)
    val bottomCorner = lerp(bottom, GoogleTokens.GroupCorner, t)
    return RoundedCornerShape(topCorner, topCorner, bottomCorner, bottomCorner)
}

/** The shape a row takes at rest or when it is [active]: playing, chosen, or held. */
@Composable
fun googleRowShape(place: SegmentPlace = LocalRowPlace.current, active: Boolean = false): Shape {
    val round by animateFloatAsState(if (active) 1f else 0f, googleSpatialSpec(), label = "googleRow")
    return remember(place, round) { rowShape(place, round) }
}

/**
 * The Google theme's list row: Material 3's segmented list item. It rests on the surface
 * container with small corners toward its neighbours, and rounds up when it is pressed, playing
 * or chosen. [active] also takes the secondary container's colours.
 *
 * It keeps melo's own hold gesture, which lifts the row into its menu, so it is built from the
 * component's shapes and colours rather than from the component.
 */
@Composable
fun GoogleRow(
    modifier: Modifier = Modifier,
    place: SegmentPlace = LocalRowPlace.current,
    active: Boolean = false,
    /** Given for a row that can be chosen, so screen readers say whether it is. */
    chosen: Boolean? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    minHeight: Dp = GoogleTokens.RowMinHeight,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    /** A row ending in an icon button needs less room there: the button brings its own. */
    endPadding: Dp = 4.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = googleRowShape(place, active || pressed)
    val container by animateColorAsState(if (active) colors.secondaryContainer else containerColor, googleEffectsSpec(), label = "googleRowFill")
    val content2 = if (active) colors.onSecondaryContainer else colors.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .then(if (chosen != null) Modifier.semantics { selected = chosen } else Modifier)
            .then(
                if (onClick != null) Modifier
                    .indication(source, ripple())
                    .longPressMenuClickable(onClick, onLongClick, enabled, role, source)
                else Modifier
            )
            .heightIn(min = minHeight)
            .alpha(if (enabled) 1f else MeloAlpha.Disabled)
            .padding(start = 12.dp, end = endPadding, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides content2) { content() }
    }
}

/** A row's two lines: its name, and what it is under it. */
@Composable
fun RowScope.GoogleRowText(
    title: String,
    supporting: String? = null,
    active: Boolean = false,
    titleLines: Int = 1,
    supportingLines: Int = 1,
) {
    Column(Modifier.weight(1f)) {
        Text(
            title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
            maxLines = titleLines, overflow = TextOverflow.Ellipsis,
        )
        if (!supporting.isNullOrBlank()) Text(
            supporting, style = MaterialTheme.typography.bodyMedium, color = googleSupportingColor(active),
            maxLines = supportingLines, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun googleSupportingColor(active: Boolean): Color =
    if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

/** Which container pair an icon's disc takes. One pair per group of rows, so a group reads as one. */
enum class GoogleTone { PRIMARY, SECONDARY, TERTIARY, NEUTRAL }

@Composable
fun GoogleTone.container(): Color = with(MaterialTheme.colorScheme) {
    when (this@container) {
        GoogleTone.PRIMARY -> primaryContainer
        GoogleTone.SECONDARY -> secondaryContainer
        GoogleTone.TERTIARY -> tertiaryContainer
        GoogleTone.NEUTRAL -> surfaceContainerHigh
    }
}

@Composable
fun GoogleTone.onContainer(): Color = with(MaterialTheme.colorScheme) {
    when (this@onContainer) {
        GoogleTone.PRIMARY -> onPrimaryContainer
        GoogleTone.SECONDARY -> onSecondaryContainer
        GoogleTone.TERTIARY -> onTertiaryContainer
        GoogleTone.NEUTRAL -> onSurface
    }
}

/** A row's icon on its tinted disc. */
@Composable
fun GoogleIconDisc(tone: GoogleTone, modifier: Modifier = Modifier, size: Dp = 40.dp, content: @Composable () -> Unit) {
    Box(modifier.size(size).clip(GoogleTokens.Round).background(tone.container()), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides tone.onContainer(), content = content)
    }
}

@Composable
fun GoogleIconDisc(icon: ImageVector, tone: GoogleTone, modifier: Modifier = Modifier) =
    GoogleIconDisc(tone, modifier) { Icon(icon, contentDescription = null, modifier = Modifier.size(GoogleTokens.IconSmall)) }

/** The quiet, coloured name over a group of rows in a sheet or in Settings. */
@Composable
fun GoogleGroupLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ProvideTextStyle(MaterialTheme.typography.titleSmall) {
            Text(text, Modifier.weight(1f).padding(vertical = 8.dp).then(headingModifier), color = MaterialTheme.colorScheme.primary)
        }
        trailing()
    }
}
