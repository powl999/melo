/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal


import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.brutalShadow

/** False inside a sheet, a dialog, a menu or another block, where a block has no shadow of its own. */
val LocalBrutalOnPage = staticCompositionLocalOf { true }

/** The scheme with ink and paper changed over, for what is held down. The tree under it stays the same. */
@Composable
fun BrutalInverted(held: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val paper = BrutalFill.CHOSEN.colors().content
    val shown = remember(scheme, held) {
        if (!held) scheme else {
            val ink = scheme.outline
            scheme.copy(
                primary = paper, onPrimary = ink, secondary = paper, onSecondary = ink, tertiary = paper,
                background = ink, onBackground = paper, surface = ink, onSurface = paper, surfaceContainer = ink,
                surfaceVariant = ink, onSurfaceVariant = paper.copy(alpha = 0.8f), outline = paper, error = paper,
            )
        }
    }
    MaterialTheme(colorScheme = shown) {
        CompositionLocalProvider(LocalContentColor provides shown.onSurface, content = content)
    }
}

/** A cell of a table that opens something: all of it inverts while it is held. */
@Composable
fun BrutalPressCell(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val ink = Brutal.ink
    Box(
        modifier.clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (held) Modifier.background(ink) else Modifier),
    ) { BrutalInverted(held, content) }
}

/**
 * A table: rows that need not know they are in one, under an optional strip with their name. Rows
 * a search has emptied take no line, and with no rows left there is no table.
 */
@Composable
fun BrutalTable(modifier: Modifier = Modifier, title: String? = null, content: @Composable () -> Unit) {
    val ink = Brutal.ink
    val shadow = if (LocalBrutalOnPage.current) BrutalTokens.Shadow else 0.dp
    val ground = Brutal.cell
    SubcomposeLayout(
        modifier.fillMaxWidth()
            .then(if (shadow > 0.dp) Modifier.brutalShadow(BrutalTokens.shape(0.dp), Brutal.shadow, shadow) else Modifier)
            .background(ink),
    ) { constraints ->
        val line = BrutalTokens.Border.roundToPx()
        val inner = (constraints.maxWidth - line * 2).coerceAtLeast(0)
        val loose = Constraints(minWidth = inner, maxWidth = inner)
        val rows = subcompose("rows") {
            CompositionLocalProvider(
                LocalBrutalOnPage provides false,
                `in`.melo.presentation.components.LocalMeloGrouped provides true,
                content = content,
            )
        }.map { it.measure(loose) }.filter { it.height > 0 }
        if (rows.isEmpty()) return@SubcomposeLayout layout(constraints.maxWidth, 0) {}
        val strip = if (title == null) emptyList() else subcompose("strip") { TableStrip(title) }.map { it.measure(loose) }
        val grounds = subcompose("grounds") { rows.forEach { _ -> Box(Modifier.background(ground)) } }
            .mapIndexed { index, it -> it.measure(Constraints.fixed(inner, rows[index].height)) }
        val height = strip.sumOf { it.height + line } + rows.sumOf { it.height + line } + line
        layout(constraints.maxWidth, height) {
            var y = line
            strip.forEach { it.placeRelative(line, y); y += it.height + line }
            rows.forEachIndexed { index, row ->
                grounds[index].placeRelative(line, y)
                row.placeRelativeWithLayer(line, y) { clip = true }
                y += row.height + line
            }
        }
    }
}

@Composable
private fun TableStrip(title: String) {
    val pair = BrutalFill.SUNK.colors()
    Text(
        title,
        Modifier.fillMaxWidth().background(pair.ground).heightIn(min = 30.dp).padding(horizontal = 14.dp, vertical = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall, color = pair.content,
    )
}

/** The panel of a menu or a dialog: a loose block over everything, its line drawn over what is in it. */
@Composable
fun Modifier.brutalPanel(fill: Color = Brutal.cell, shadow: Dp = BrutalTokens.Shadow): Modifier =
    brutalShadow(BrutalTokens.shape(0.dp), Brutal.shadow, shadow).background(fill).framed()

/** A sheet's ground, with the line along its top and, where it does not reach the sides, along them too. */
@Composable
fun Modifier.brutalSheet(fill: Color = Brutal.cell): Modifier {
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp <= 640
    return background(fill).then(if (narrow) Modifier.ruleAbove(BrutalTokens.Heavy) else Modifier.framed(BrutalTokens.Heavy))
}

/** The block at the top of a sheet that says it can be dragged. */
@Composable
fun BrutalGrabber(color: Color = Brutal.ink) {
    Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(56.dp, 6.dp).background(color))
    }
}

/** The name of a sheet, across its line. */
@Composable
fun BrutalSheetTitle(text: String, modifier: Modifier = Modifier, note: String? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = Brutal.Edge).padding(bottom = 12.dp)) {
        StretchText(text, BrutalNames.Large, Modifier.fillMaxWidth(), Brutal.ink, twoLines = true, heading = true)
        if (!note.isNullOrBlank()) Text(note, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = Brutal.second)
    }
}

/** What a sheet is about, with its like button when it can be liked. */
@Composable
internal fun BrutalSheetHeader(
    artwork: String?,
    title: String,
    subtitle: String,
    liked: Boolean,
    onLike: (() -> Unit)?,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
) {
    LeadLayout(60.dp, 62.dp, modifier.fillMaxWidth().ruleAbove().ruleBelow(), lead = {
        RowLead(60.dp) {
            BrutalCover(
                artwork, if (circle) Modifier.size(46.dp).border(BrutalTokens.Border, Brutal.ink, CircleShape) else Modifier.fillMaxSize(),
                if (circle) MeloIcons.Person else MeloIcons.MusicNote, size = 60.dp, circle = circle,
            )
        }
    }) { Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 6.dp)) {
            StretchText(title, BrutalNames.Header, Modifier.fillMaxWidth(), Brutal.ink)
            if (subtitle.isNotBlank()) Text(
                subtitle, style = MaterialTheme.typography.titleSmall, color = Brutal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (onLike != null) BrutalKeys(Modifier.padding(end = 12.dp)) {
            BrutalIconKey(
                if (liked) MeloIcons.Favorite else MeloIcons.FavoriteBorder,
                stringResource(if (liked) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites),
                onLike,
            )
        }
    } }
}

/** One of [BrutalQuickActions]. */
class BrutalQuickAction(val icon: ImageVector, val label: String, val fill: BrutalFill = BrutalFill.CELL, val red: Boolean = false, val onClick: () -> Unit)

/** The actions a sheet is mostly opened for, side by side in one ruled row. */
@Composable
internal fun BrutalQuickActions(actions: List<BrutalQuickAction>, modifier: Modifier = Modifier) = BrutalTiles(modifier) {
    actions.forEach { BrutalTile(it.icon, it.label, it.fill, it.red, onClick = it.onClick) }
}

/** A ruled row of [BrutalTile]s, the line under it included. */
@Composable
internal fun BrutalTiles(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val ink = Brutal.ink
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).background(ink).padding(bottom = BrutalTokens.Border),
        horizontalArrangement = Arrangement.spacedBy(BrutalTokens.Border), content = content,
    )
}

/** An icon over a short label. */
@Composable
internal fun RowScope.BrutalTile(
    icon: ImageVector,
    label: String,
    fill: BrutalFill = BrutalFill.CELL,
    red: Boolean = false,
    enabled: Boolean = true,
    chosen: Boolean? = null,
    minHeight: Dp = 66.dp,
    onClick: () -> Unit,
) {
    BrutalCell(Modifier.weight(1f).fillMaxHeight().heightIn(min = minHeight), fill, onClick, enabled = enabled, chosen = chosen) {
        val ink = if (red) Brutal.red else LocalContentColor.current
        Column(
            Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, Modifier.size(22.dp), ink)
            Text(
                label, style = MaterialTheme.typography.labelMedium, color = ink,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A row of a menu: its icon, then its name. What destroys something is red. */
@Composable
internal fun BrutalMenuRow(label: String, icon: @Composable () -> Unit, enabled: Boolean, red: Boolean, value: String?, onClick: () -> Unit) {
    BrutalRow(onClick = onClick, enabled = enabled, minHeight = 50.dp, startPadding = 0.dp, endPadding = 14.dp, ruleOver = false) {
        val held = LocalBrutalFill.current == BrutalFill.CHOSEN
        CompositionLocalProvider(LocalContentColor provides if (red && !held && enabled) Brutal.red else LocalContentColor.current) {
            Box(Modifier.padding(start = 12.dp).size(28.dp), contentAlignment = Alignment.Center) { icon() }
            Text(label, Modifier.weight(1f).padding(vertical = 4.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (value != null) Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

/** An action of a sheet; what it is set to, or leads to, at its end. */
@Composable
internal fun BrutalActionRow(
    icon: ImageVector,
    label: String,
    value: String? = null,
    red: Boolean = false,
    enabled: Boolean = true,
    minHeight: Dp = 52.dp,
    /** Why the row can't be used, under its name. */
    reason: String? = null,
    leads: Boolean = false,
    /** Given for a row that is a switch. */
    checked: Boolean? = null,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
    onClick: () -> Unit,
) {
    BrutalRow(modifier, onClick = onClick, enabled = enabled, role = role, minHeight = minHeight, startPadding = 0.dp, endPadding = 16.dp, ruleOver = false) {
        val held = LocalBrutalFill.current == BrutalFill.CHOSEN
        val ink = if (red && !held) Brutal.red else LocalContentColor.current
        Box(Modifier.padding(start = 12.dp).width(28.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, Modifier.size(22.dp), ink) }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (reason != null) Text(reason, style = MaterialTheme.typography.bodySmall, color = Brutal.second)
        }
        if (value != null) Text(
            value, Modifier.widthIn(max = 150.dp), style = MaterialTheme.typography.titleSmall, color = LocalBrutalFill.current.second(),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (checked != null) BrutalSwitch(checked, null, enabled = enabled)
        if (leads) Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(18.dp))
    }
}

/** One of several answers: the chosen one is a solid row with a tick. */
@Composable
fun BrutalChoiceRow(
    label: String,
    chosen: Boolean,
    onClick: () -> Unit,
    detail: String? = null,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    BrutalRow(
        fill = if (chosen) BrutalFill.CHOSEN else BrutalFill.CELL, chosen = chosen, onClick = onClick, enabled = enabled,
        role = Role.RadioButton, minHeight = 54.dp, startPadding = Brutal.Edge, endPadding = Brutal.Edge, ruleOver = false,
    ) {
        icon?.invoke()
        BrutalRowText(label, detail, titleLines = 3, supportingLines = 4)
        if (chosen) Icon(MeloIcons.Check, contentDescription = null, Modifier.size(22.dp))
    }
}

/** The two answers of a dialog, joined under it. */
@Composable
fun BrutalAnswers(dismiss: (@Composable () -> Unit)?, confirm: @Composable () -> Unit) {
    val ink = Brutal.ink
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).ruleAbove().background(ink).padding(top = BrutalTokens.Border),
        horizontalArrangement = Arrangement.spacedBy(BrutalTokens.Border),
    ) {
        val cell = Brutal.cell
        listOfNotNull(dismiss, confirm).forEach { answer ->
            Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 54.dp).background(cell), contentAlignment = Alignment.Center, propagateMinConstraints = true) { answer() }
        }
    }
}

/** An answer of [BrutalAnswers]. */
@Composable
fun BrutalAnswer(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    red: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    BrutalCell(modifier.fillMaxSize(), onClick = onClick, enabled = enabled, interactionSource = source) {
        val ink = if (red && !held && enabled) Brutal.red else LocalContentColor.current
        CompositionLocalProvider(LocalContentColor provides ink) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) icon() else if (red) Icon(MeloIcons.Delete, contentDescription = null, Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
