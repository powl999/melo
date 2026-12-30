/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.brutalBox
import `in`.melo.ui.theme.brutalShadow

/*
 * What the Neo-Brutalism layouts are built from: flat cells with lines between them, in blocks
 * with a line round them. A block is filled with the line's colour and its cells stand a line's
 * width apart, so lines never double and always meet.
 */

/** The theme's colours by what they are for, read from the scheme in force, so the player's own scheme works too. */
object Brutal {
    val ink: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline
    val page: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
    val cell: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainer
    val sunk: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
    val second: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val red: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error

    /** True in the dark variant: cream ink on dark cells. */
    val night: Boolean @Composable @ReadOnlyComposable get() = ink.luminance() > 0.5f

    /** The block behind a loose object: ink by day, a dim one at night, where a cream block would be louder than the object. */
    val shadow: Color @Composable @ReadOnlyComposable get() = if (night) BrutalPalette.NightShadow else ink

    /** The gap to the page's edge, and above a section. */
    val Edge = 16.dp
    val SectionTop = 24.dp
    val Target = 48.dp
}

/** What a cell is filled with, by meaning. */
enum class BrutalFill {
    /** At rest. */
    CELL,

    /** Plays, or is playing. */
    PLAY,

    /** Chosen. */
    CHOSEN,

    /** A heading or a quiet strip. */
    SUNK,

    /** On the page itself, such as a row that leads somewhere else. */
    PAGE,
}

/** A cell's ground and what is drawn on it. */
data class BrutalPair(val ground: Color, val content: Color)

@Composable
@ReadOnlyComposable
fun BrutalFill.colors(): BrutalPair = when (this) {
    BrutalFill.CELL -> BrutalPair(Brutal.cell, Brutal.ink)
    BrutalFill.PLAY -> BrutalPair(BrutalPalette.Yellow, BrutalPalette.Ink)
    BrutalFill.CHOSEN -> BrutalPair(Brutal.ink, if (Brutal.night) BrutalPalette.NightPaper else BrutalPalette.Paper)
    BrutalFill.SUNK -> BrutalPair(Brutal.sunk, Brutal.ink)
    BrutalFill.PAGE -> BrutalPair(Brutal.page, Brutal.ink)
}

/** The same cell while it is held down: it inverts. */
@Composable
@ReadOnlyComposable
fun BrutalFill.pressed(): BrutalPair = when (this) {
    BrutalFill.CHOSEN -> BrutalFill.CELL.colors()
    BrutalFill.PLAY -> BrutalPair(BrutalPalette.Ink, BrutalPalette.Yellow)
    else -> BrutalFill.CHOSEN.colors()
}

/** Second lines: the scheme's own on paper, softened ink on yellow and on a chosen cell. */
@Composable
@ReadOnlyComposable
fun BrutalFill.second(): Color = when (this) {
    BrutalFill.PLAY, BrutalFill.CHOSEN -> colors().content.copy(alpha = 0.8f)
    else -> Brutal.second
}

/** The fill of the cell being drawn, so its text can pick the right second colour. */
val LocalBrutalFill = androidx.compose.runtime.compositionLocalOf { BrutalFill.CELL }

private val HatchStep = 8.dp
private val HatchLine = 2.dp

/** Diagonal lines: nothing here yet, nothing here, or not to be used now. */
fun Modifier.hatch(ground: Color, line: Color): Modifier = clipToBounds().background(ground).drawWithCache {
    val step = HatchStep.toPx() * 1.414f
    val width = HatchLine.toPx()
    onDrawBehind {
        var x = -size.height
        while (x < size.width) {
            drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), width)
            x += step
        }
    }
}

/** [hatch] in the theme's own colours. */
@Composable
fun Modifier.hatched(): Modifier = hatch(Brutal.cell, Brutal.ink.copy(alpha = 0.22f))

/** Draws a line of [width] along the bottom of this, over its content: rows of a list that runs from edge to edge. */
@Composable
fun Modifier.ruleBelow(width: Dp = BrutalTokens.Border, color: Color = Brutal.ink): Modifier = drawWithCache {
    val px = width.roundToPx().toFloat()
    onDrawWithContent {
        drawContent()
        drawRect(color, Offset(0f, size.height - px), size.copy(height = px))
    }
}

@Composable
fun Modifier.ruleAbove(width: Dp = BrutalTokens.Border, color: Color = Brutal.ink): Modifier = drawWithCache {
    val px = width.roundToPx().toFloat()
    onDrawWithContent {
        drawContent()
        drawRect(color, Offset.Zero, size.copy(height = px))
    }
}

/** A line along the end edge, in either reading direction. */
@Composable
fun Modifier.ruleAfter(width: Dp = BrutalTokens.Border, color: Color = Brutal.ink): Modifier = drawWithCache {
    val px = width.roundToPx().toFloat()
    onDrawWithContent {
        drawContent()
        endLine(color, px)
    }
}

/** Lines down both sides, for rows set in from the page's edges. */
@Composable
fun Modifier.ruleSides(width: Dp = BrutalTokens.Border, color: Color = Brutal.ink): Modifier = drawWithCache {
    val px = width.roundToPx().toFloat()
    onDrawWithContent {
        drawContent()
        drawRect(color, Offset.Zero, size.copy(width = px))
        drawRect(color, Offset(size.width - px, 0f), size.copy(width = px))
    }
}

private fun ContentDrawScope.endLine(color: Color, px: Float) {
    val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - px
    drawRect(color, Offset(x, 0f), size.copy(width = px))
}

/**
 * A block of cells: a line round it, a line between [content]'s rows, and the hard shadow of a
 * loose object where [shadow] is not zero. Every child fills its own ground.
 */
@Composable
fun RuledBlock(
    modifier: Modifier = Modifier,
    shadow: Dp = BrutalTokens.Shadow,
    line: Dp = BrutalTokens.Border,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .then(if (shadow > 0.dp) Modifier.brutalShadow(BrutalTokens.shape(0.dp), Brutal.shadow, shadow) else Modifier)
            .background(Brutal.ink)
            .padding(line),
        verticalArrangement = Arrangement.spacedBy(line),
        content = content,
    )
}

/** Cells side by side with a line between them, for a row of a [RuledBlock] or a strip of its own. */
@Composable
fun RuledRow(modifier: Modifier = Modifier, line: Dp = BrutalTokens.Border, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.background(Brutal.ink),
        horizontalArrangement = Arrangement.spacedBy(line),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * One cell. A cell that can be pressed inverts at once, without fading, for as long as it is
 * held; one that is not [enabled] is hatched.
 */
@Composable
fun BrutalCell(
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    /** Given for a cell that can be chosen, so screen readers say whether it is. */
    chosen: Boolean? = null,
    description: String? = null,
    /** Drawn as not to be used, though it still answers a tap: what only the host of a room may do. */
    hatched: Boolean = false,
    alignment: Alignment = Alignment.Center,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val quiet = !enabled || hatched
    val pair = if (quiet) BrutalFill.CELL.colors() else if (held && onClick != null) fill.pressed() else fill.colors()
    Box(
        modifier
            .then(if (quiet) Modifier.hatched() else Modifier.background(pair.ground))
            .then(
                if (chosen != null || description != null || !enabled) Modifier.semantics {
                    if (chosen != null) selected = chosen
                    if (description != null) contentDescription = description
                    if (!enabled) disabled()
                } else Modifier
            )
            .then(if (onClick != null) Modifier.longPressMenuClickable(onClick, onLongClick, enabled, role, source) else Modifier),
        contentAlignment = alignment,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (quiet) pair.content.copy(alpha = 0.62f) else pair.content,
            LocalBrutalFill provides fill,
        ) { content() }
    }
}

/** A loose block that drops into its own shadow while [source] is held. */
@Composable
fun Modifier.looseBlock(
    fill: Color = Brutal.cell,
    shadow: Dp = BrutalTokens.Shadow,
    source: InteractionSource? = null,
): Modifier = brutalBox(BrutalTokens.shape(0.dp), fill, shadow, source, Brutal.shadow)

/** A line of [width] all round, inside this element's bounds. */
@Composable
fun Modifier.framed(width: Dp = BrutalTokens.Border, color: Color = Brutal.ink): Modifier =
    border(width, color, BrutalTokens.shape(0.dp))

/** The mark under the icon of a chosen toggle, so the choice does not rest on colour alone. */
fun Modifier.chosenMark(shown: Boolean, color: Color): Modifier = if (!shown) this else drawBehind {
    val width = 22.dp.toPx()
    val height = 4.dp.toPx()
    drawRect(color, Offset((size.width - width) / 2, size.height - height), androidx.compose.ui.geometry.Size(width, height))
}
