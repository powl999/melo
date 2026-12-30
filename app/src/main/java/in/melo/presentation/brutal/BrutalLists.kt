/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.ui.draw.alpha
import `in`.melo.presentation.components.LocalRowLines
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.ui.theme.BrutalHeadingFlexNarrow
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.MeloAlpha
import kotlinx.coroutines.delay

/** The height of a row, the line under it included, and of one in a compact list. */
val BrutalRowHeight = 60.dp
val BrutalRowCompactHeight = 50.dp

/**
 * A list row that runs to the edges it is given, with a line under it. [lead] stands flush at the
 * start, a line after it. A row that is [active] is playing: it is yellow.
 */
@Composable
fun BrutalRow(
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    active: Boolean = false,
    /** Given for a row that can be chosen, so screen readers say whether it is. */
    chosen: Boolean? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    minHeight: Dp = BrutalRowHeight,
    /** The first row of a list with nothing drawn above it carries the line over it too. */
    ruleOver: Boolean = LocalRowLines.current.over,
    /** The last row inside a block that draws its own line leaves its line out. */
    ruleUnder: Boolean = true,
    startPadding: Dp = 12.dp,
    endPadding: Dp = 4.dp,
    /** How wide [lead] is; it takes the row's height. */
    leadWidth: Dp = BrutalRowHeight - BrutalTokens.Border,
    lead: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val shown = if (active) BrutalFill.PLAY else fill
    val pair = if (held && enabled && onClick != null) shown.pressed() else shown.colors()
    val ink = if (enabled) pair.content else pair.content.copy(alpha = MeloAlpha.Disabled)
    val lines = LocalRowLines.current
    LeadLayout(
        leadWidth, minHeight,
        modifier
            .fillMaxWidth()
            .background(pair.ground)
            .then(if (ruleOver) Modifier.ruleAbove() else Modifier)
            .then(if (ruleUnder) Modifier.ruleBelow() else Modifier)
            .then(if (chosen != null) Modifier.semantics { selected = chosen } else Modifier)
            .then(if (onClick != null) Modifier.longPressMenuClickable(onClick, onLongClick, enabled, role, source) else Modifier)
            .then(if (lines.sides) Modifier.ruleSides() else Modifier),
        // A number at the start reads on the row's own colour, as its words do.
        lead = lead?.let { { CompositionLocalProvider(LocalContentColor provides ink, content = it) } },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides ink,
            LocalBrutalFill provides if (held && enabled && onClick != null) BrutalFill.CHOSEN else shown,
        ) {
            Row(
                Modifier.padding(start = startPadding, end = endPadding).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * [lead] at the start, [leadWidth] wide and as tall as [content] beside it. It measures the
 * content first, so neither side has to know its height in advance.
 */
@Composable
internal fun LeadLayout(
    leadWidth: Dp,
    minHeight: Dp,
    modifier: Modifier = Modifier,
    lead: (@Composable () -> Unit)?,
    content: @Composable () -> Unit,
) {
    Layout(contents = listOf({ if (lead != null) lead() }, content), modifier = modifier) { (leads, bodies), constraints ->
        val side = if (leads.isEmpty()) 0 else leadWidth.roundToPx().coerceAtMost(constraints.maxWidth)
        val room = roomBeside(side, constraints)
        val body = bodies.map { it.measure(room) }
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth
        else maxOf(side + (body.maxOfOrNull { it.width } ?: 0), constraints.minWidth)
        val height = maxOf(body.maxOfOrNull { it.height } ?: 0, minHeight.roundToPx(), constraints.minHeight)
            .coerceAtMost(constraints.maxHeight)
        val start = leads.map { it.measure(Constraints(maxWidth = side, minHeight = height, maxHeight = height)) }
        layout(width, height) {
            var x = 0
            start.forEach { it.placeRelative(x, 0); x += it.width }
            body.forEach { it.placeRelative(side, (height - it.height) / 2) }
        }
    }
}

/**
 * What is left for the content beside a lead [side] wide: all of the line. With no width set, as when
 * a menu asks its rows how wide they would like to be, the content takes what it needs.
 */
internal fun roomBeside(side: Int, constraints: Constraints): Constraints {
    if (!constraints.hasBoundedWidth) return Constraints(maxHeight = constraints.maxHeight)
    val width = constraints.maxWidth - side
    return Constraints(minWidth = width, maxWidth = width, maxHeight = constraints.maxHeight)
}

/** What stands flush at a row's start: a cover or a number, with a line after it. */
@Composable
fun RowLead(size: Dp = BrutalRowHeight - BrutalTokens.Border, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.width(size).fillMaxHeight().ruleAfter().padding(bottom = BrutalTokens.Border), contentAlignment = Alignment.Center) { content() }
}

/** A row's two lines: its name, and what it is under it. */
@Composable
fun RowScope.BrutalRowText(
    title: String,
    supporting: String? = null,
    titleLines: Int = 1,
    supportingLines: Int = 1,
    color: Color = LocalContentColor.current,
) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = color, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
        if (!supporting.isNullOrBlank()) Text(
            supporting, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(),
            maxLines = supportingLines, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The heading over a section, 24dp, a little wide. One that does not fit its line narrows once,
 * then takes a second line; it never shrinks. A section that opens a page of its own ends in an
 * arrow, and the whole heading opens it.
 */
@Composable
fun BrutalHeading(
    title: String,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    subtitle: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = Brutal.Edge),
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (onOpen != null) Modifier.clickable(source, indication = null, role = Role.Button, onClickLabel = title, onClick = onOpen)
                else Modifier
            )
            .heightIn(min = Brutal.Target)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val wide = MaterialTheme.typography.headlineSmall
            var step by remember(title) { mutableIntStateOf(0) }
            Text(
                title, Modifier.semantics { heading() },
                style = if (step == 1) wide.copy(fontFamily = BrutalHeadingFlexNarrow) else wide,
                color = Brutal.ink, maxLines = if (step < 2) 1 else 2, overflow = TextOverflow.Ellipsis,
                onTextLayout = { result: TextLayoutResult -> if (step < 2 && result.hasVisualOverflow) step++ },
            )
            if (subtitle != null) Text(
                subtitle, style = MaterialTheme.typography.bodySmall, color = Brutal.second, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
        if (onOpen != null) Box(Modifier.size(32.dp, 28.dp).background(Brutal.cell).framed(), contentAlignment = Alignment.Center) {
            Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, Modifier.size(20.dp), Brutal.ink)
        }
    }
}

/** The strip that names a group of rows, joined to the rows under it. */
@Composable
fun BrutalGroupStrip(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val pair = BrutalFill.SUNK.colors()
    Row(
        modifier.fillMaxWidth().background(pair.ground).ruleBelow()
            .heightIn(min = if (trailing == null) 32.dp else Brutal.Target).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProvideTextStyle(MaterialTheme.typography.titleSmall) {
            CompositionLocalProvider(LocalContentColor provides pair.content) {
                Text(text, Modifier.weight(1f).padding(vertical = 6.dp).semantics { heading() })
                trailing?.invoke(this)
            }
        }
    }
}

/** A quiet word at the end of a strip that does something: "Clear", "Retry". Underlined, so it reads as a button. */
@Composable
fun BrutalTextKey(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalContentColor.current, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.heightIn(min = Brutal.Target).clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else MeloAlpha.Disabled)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, Modifier.ruleBelow(color = color).padding(bottom = 3.dp),
            style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1,
        )
    }
}

/**
 * The bars over what is playing. They step between heights four times a second rather than
 * sliding, and stand still while paused, hidden, or with animations turned off.
 */
@Composable
fun BrutalBars(playing: Boolean, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    var at by remember { mutableIntStateOf(0) }
    val still = !playing || LocalReducedMotion.current
    LaunchedEffect(still) {
        while (!still) { delay(250); at = (at + 1) % BarSteps.size }
    }
    Box(modifier.size(20.dp, 18.dp).drawBehind {
        val width = size.width / 4f
        val heights = BarSteps[at]
        for (bar in 0 until 3) {
            val height = size.height * heights[bar]
            drawRect(color, Offset(bar * width * 1.5f, size.height - height), Size(width, height))
        }
    })
}

private val BarSteps = listOf(
    floatArrayOf(0.45f, 1f, 0.7f), floatArrayOf(0.7f, 0.45f, 1f), floatArrayOf(1f, 0.7f, 0.25f),
    floatArrayOf(0.25f, 1f, 0.45f), floatArrayOf(0.7f, 0.25f, 0.7f), floatArrayOf(1f, 0.7f, 1f),
)

/** An empty page, or one that failed: a hatched block, what is missing in plain words, and one button. */
@Composable
fun BrutalStateView(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    action: String? = null,
    actionIcon: ImageVector? = null,
    /** The tab's colour, for the button. */
    accent: Color? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Brutal.Edge, vertical = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RuledBlock(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(148.dp).hatched(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(64.dp).background(Brutal.cell).framed(), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, Modifier.size(32.dp), Brutal.ink)
                }
            }
        }
        StretchText(title, BrutalNames.Large, Modifier.fillMaxWidth().padding(top = 8.dp), Brutal.ink, twoLines = true, heading = true)
        if (message != null) Text(message, style = MaterialTheme.typography.bodyLarge, color = Brutal.second)
        if (action != null) BrutalButton(
            action, onAction, Modifier.padding(top = 4.dp), accent = accent, icon = actionIcon,
        )
    }
}

/** A cell standing in for something still loading, in its real size. It does not move. */
@Composable
fun BrutalSkeleton(modifier: Modifier = Modifier) {
    Box(modifier.hatched())
}

/** Rows still loading, in the shape of the list they will be. */
@Composable
fun BrutalRowSkeleton(count: Int, modifier: Modifier = Modifier, height: Dp = BrutalRowHeight) {
    Column(modifier) {
        repeat(count) { index ->
            Row(
                Modifier.fillMaxWidth().height(height).background(Brutal.cell)
                    .then(if (index == 0) Modifier.ruleAbove() else Modifier).ruleBelow(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(height - BrutalTokens.Border).fillMaxSize().ruleAfter().hatched())
                Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(140.dp, 14.dp).hatched())
                    Box(Modifier.size(90.dp, 10.dp).hatched())
                }
            }
        }
    }
}
