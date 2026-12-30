/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.theme.BrutalTokens
import kotlin.math.roundToInt

private val KeyIcon = 22.dp

/** One icon key, 48dp square. In [BrutalKeys] it is a cell of the joined row; [loose] it has a line and a shadow of its own. */
@Composable
fun BrutalKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    enabled: Boolean = true,
    chosen: Boolean? = null,
    description: String? = null,
    loose: Boolean = false,
    size: Dp = Brutal.Target,
    onLongClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    if (!loose) {
        BrutalCell(
            modifier.size(size), if (chosen == true) BrutalFill.CHOSEN else fill, onClick, onLongClick,
            enabled, chosen = chosen, description = description, interactionSource = interactionSource,
        ) { content() }
        return
    }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pair = fill.colors()
    Box(
        modifier
            .size(size)
            .looseBlock(pair.ground, source = source.takeIf { enabled })
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) { CompositionLocalProvider(LocalContentColor provides pair.content) { content() } }
}

/** [BrutalKey] with an icon of the look's own size. */
@Composable
fun BrutalIconKey(
    icon: ImageVector,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    enabled: Boolean = true,
    chosen: Boolean? = null,
    loose: Boolean = false,
    size: Dp = Brutal.Target,
) = BrutalKey(onClick, modifier, fill, enabled, chosen, description, loose, size = size) {
    Icon(icon, contentDescription = null, Modifier.size(KeyIcon))
}

/** Keys joined into one block. With no keys in it nothing is drawn. */
@Composable
fun BrutalKeys(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val ink = Brutal.ink
    val cell = Brutal.cell
    val joints = remember { Joints() }
    Row(
        modifier
            // Its own ground and lines, so something that is not a key still stands on a cell.
            .drawBehind {
                val line = BrutalTokens.Border.roundToPx().toFloat()
                if (size.width <= line * 4) return@drawBehind
                drawRect(ink)
                drawRect(cell, androidx.compose.ui.geometry.Offset(line, line), androidx.compose.ui.geometry.Size(size.width - line * 2, size.height - line * 2))
                joints.at.forEach { drawRect(ink, androidx.compose.ui.geometry.Offset(line + it, 0f), androidx.compose.ui.geometry.Size(line, size.height)) }
            }
            .padding(BrutalTokens.Border),
        horizontalArrangement = joints,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Sets keys a line's width apart and remembers where the lines between them go. */
private class Joints : Arrangement.Horizontal {
    var at by mutableStateOf(emptyList<Int>())
        private set

    override val spacing: Dp = BrutalTokens.Border

    override fun androidx.compose.ui.unit.Density.arrange(
        totalSize: Int, sizes: IntArray, layoutDirection: androidx.compose.ui.unit.LayoutDirection, outPositions: IntArray,
    ) {
        val line = spacing.roundToPx()
        val found = ArrayList<Int>()
        var x = 0
        sizes.forEachIndexed { index, width ->
            if (width > 0 && x > 0) { found += x; x += line }
            outPositions[index] = x
            x += width
        }
        if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) {
            sizes.forEachIndexed { index, width -> outPositions[index] = totalSize - outPositions[index] - width }
            found.indices.forEach { found[it] = totalSize - found[it] - line }
        }
        if (found != at) at = found
    }
}

/** One choice of a [BrutalStrip]. */
class BrutalChoice(
    val label: String,
    val chosen: Boolean,
    val icon: ImageVector? = null,
    /** Drawn after the label, such as the cross that clears a filter. */
    val trailing: ImageVector? = null,
    val fill: BrutalFill = BrutalFill.CELL,
    val enabled: Boolean = true,
    val role: Role = Role.Tab,
    val modifier: Modifier = Modifier,
    val onClick: () -> Unit,
)

/** A ruled row of choices that scrolls: moods, filters, styles. */
@Composable
fun BrutalStrip(
    choices: List<BrutalChoice>,
    modifier: Modifier = Modifier,
    height: Dp = Brutal.Target,
    end: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().height(height).background(Brutal.cell), verticalAlignment = Alignment.CenterVertically) {
        val chosenAt = choices.indexOfFirst { it.chosen }
        val inView = remember { BringIntoViewRequester() }
        // Follows a choice made elsewhere or half out of view; the first one stays where it opens.
        var lastChosen by remember { mutableIntStateOf(chosenAt) }
        LaunchedEffect(chosenAt) {
            if (chosenAt >= 0 && chosenAt != lastChosen) inView.bringIntoView()
            lastChosen = chosenAt
        }
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            choices.forEachIndexed { index, choice ->
                BrutalCell(
                    choice.modifier.then(if (index == chosenAt) Modifier.bringIntoViewRequester(inView) else Modifier).fillMaxHeight().ruleAfter(), if (choice.chosen) BrutalFill.CHOSEN else choice.fill,
                    choice.onClick, enabled = choice.enabled, role = choice.role, chosen = choice.chosen,
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        choice.icon?.let { Icon(it, contentDescription = null, Modifier.size(18.dp)) }
                        Text(choice.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        choice.trailing?.let { Icon(it, contentDescription = null, Modifier.size(18.dp)) }
                    }
                }
            }
        }
        end?.invoke(this)
    }
}

/** One choice of a few, side by side in one block. */
@Composable
fun BrutalSegments(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    optionEnabled: (Int) -> Boolean = { true },
) {
    RuledBlock(modifier, shadow = 0.dp) {
        RuledRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val chosen = index == selectedIndex
                BrutalCell(
                    Modifier.weight(1f).height(Brutal.Target), if (chosen) BrutalFill.CHOSEN else BrutalFill.CELL,
                    { onSelect(index) }, enabled = enabled && optionEnabled(index), role = Role.RadioButton, chosen = chosen,
                ) {
                    Box(
                        Modifier.padding(horizontal = 6.dp).height(34.dp).chosenMark(chosen, LocalContentColor.current),
                        contentAlignment = Alignment.Center,
                    ) { NarrowingText(label, MaterialTheme.typography.titleSmall) }
                }
            }
        }
    }
}

/** The words of a button, with an icon before them. */
@Composable
fun BrutalButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    /** A tab's own colour, for the one main button of an empty page. */
    accent: androidx.compose.ui.graphics.Color? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    /** The main button of a page stands higher than the others. */
    main: Boolean = true,
    red: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: ImageVector? = null,
) = BrutalPlate(
    onClick, modifier, fill, enabled, main, accent, androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
) {
    CompositionLocalProvider(LocalContentColor provides if (red && enabled) Brutal.red else LocalContentColor.current) {
        if (leading != null) leading() else icon?.let { Icon(it, contentDescription = null, Modifier.size(20.dp)) }
        Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        trailing?.let { Icon(it, contentDescription = null, Modifier.size(20.dp)) }
    }
}

/** A loose block to press, whatever it carries. It drops into its shadow; without one it inverts. */
@Composable
fun BrutalPlate(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    enabled: Boolean = true,
    main: Boolean = false,
    accent: androidx.compose.ui.graphics.Color? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pair = fill.colors()
    Row(
        modifier
            .defaultMinSize(Brutal.Target, Brutal.Target)
            .then(
                if (enabled) Modifier.looseBlock(accent ?: pair.ground, if (main) BrutalTokens.Shadow else BrutalTokens.ShadowSmall, source)
                else Modifier.hatched().framed(),
            )
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = when { !enabled -> Brutal.ink; accent != null -> `in`.melo.ui.theme.BrutalPalette.Ink; else -> pair.content }
        CompositionLocalProvider(LocalContentColor provides ink) {
            androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** What a colour meant for another look stands for here: yellow plays, ink is chosen, the rest is a plain cell. Null is no ground at all. */
@Composable
fun brutalFillOf(color: androidx.compose.ui.graphics.Color?): BrutalFill? {
    val scheme = MaterialTheme.colorScheme
    return when {
        color == null -> BrutalFill.CELL
        color.alpha == 0f -> null
        color == scheme.primaryContainer -> BrutalFill.PLAY
        color == scheme.primary -> BrutalFill.CHOSEN
        else -> BrutalFill.CELL
    }
}

private val SwitchWidth = 54.dp
private val SwitchHeight = 30.dp

/** A block that sits at one end of its slot or the other; the slot fills when it is on. */
@Composable
fun BrutalSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val at by animateFloatAsState(
        if (checked) 1f else 0f, if (LocalReducedMotion.current) snap() else tween(90), label = "brutalSwitch",
    )
    val ink = Brutal.ink
    val chosen = BrutalFill.CHOSEN.colors().content
    Box(
        modifier
            .then(
                if (onCheckedChange != null) Modifier.toggleable(
                    checked, remember { MutableInteractionSource() }, indication = null, enabled, Role.Switch, onCheckedChange,
                ) else Modifier
            )
            .heightIn(min = if (onCheckedChange != null) Brutal.Target else SwitchHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(SwitchWidth, SwitchHeight)
                .then(if (enabled) Modifier.background(if (checked) ink else Brutal.cell) else Modifier.hatched())
                .framed(),
        ) {
            val knob = SwitchHeight - 8.dp
            Box(
                Modifier.padding(4.dp)
                    .offset { IntOffset(((SwitchWidth - 8.dp - knob).toPx() * at).roundToInt(), 0) }
                    .size(knob)
                    .background(if (checked) chosen else Brutal.cell)
                    .framed(color = if (checked) chosen else ink),
            )
        }
    }
}

/** A box to tick. It is drawn 26dp square; the row or cell round it takes the touch. */
@Composable
fun BrutalCheck(checked: Boolean, modifier: Modifier = Modifier, number: Int? = null, enabled: Boolean = true) {
    val pair = (if (checked) BrutalFill.CHOSEN else BrutalFill.CELL).colors()
    Box(
        modifier.size(26.dp).background(pair.ground).framed().then(if (enabled) Modifier else Modifier.semantics { disabled() }),
        contentAlignment = Alignment.Center,
    ) {
        if (checked && number != null) Text(number.toString(), style = MaterialTheme.typography.labelMedium, color = pair.content, maxLines = 1)
        else if (checked) Icon(MeloIcons.Check, contentDescription = null, Modifier.size(18.dp), pair.content)
    }
}

/** The one search field: a square block, a magnifier first, a clear key once there is something to clear. */
@Composable
fun BrutalField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSubmit: () -> Unit = {},
    trailing: (@Composable () -> Unit)? = null,
) {
    val ink = Brutal.ink
    val focus = focusRequester ?: remember { FocusRequester() }
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .background(Brutal.cell)
            .framed(BrutalTokens.Heavy)
            // The whole block takes the tap, not just the line of text in it.
            .clickable(source, indication = null) { runCatching { focus.requestFocus() } }
            .padding(start = 16.dp, end = BrutalTokens.Heavy),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MeloIcons.Search, contentDescription = null, Modifier.size(22.dp), ink)
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).padding(start = 14.dp).focusRequester(focus),
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = ink),
            cursorBrush = SolidColor(ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(
                        placeholder, style = MaterialTheme.typography.bodyLarge, color = Brutal.second,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    field()
                }
            },
        )
        if (query.isNotEmpty()) BrutalIconKey(MeloIcons.Close, stringResource(R.string.playlist_filter_clear), { onQueryChange("") })
        trailing?.invoke()
    }
}

/** A small tilted label stuck over a cover: "New", or a mix. The only tilted thing in the theme. */
@Composable
fun BrutalSticker(text: String, modifier: Modifier = Modifier) {
    val pair = BrutalFill.CELL.colors()
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = pair.content, maxLines = 1,
        modifier = modifier.rotate(-3f).background(pair.ground).framed().padding(PaddingValues(horizontal = 7.dp, vertical = 3.dp)),
    )
}

/** One choice standing by itself: framed, solid when it is chosen. */
@Composable
fun BrutalChip(
    label: String,
    chosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    BrutalCell(
        modifier.height(Brutal.Target).framed(), if (chosen) BrutalFill.CHOSEN else BrutalFill.CELL, onClick,
        enabled = enabled, role = Role.Tab, chosen = chosen,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

/** A toggle standing by itself: a framed cell, solid while it is on. */
@Composable
internal fun BrutalToggle(on: Boolean, onClick: () -> Unit, description: String, modifier: Modifier, enabled: Boolean, icon: @Composable () -> Unit) =
    BrutalCell(
        modifier.framed().padding(BrutalTokens.Border), if (on) BrutalFill.CHOSEN else BrutalFill.CELL, onClick, enabled = enabled,
        role = Role.Switch, chosen = on, description = description,
    ) { icon() }
