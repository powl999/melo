/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import `in`.melo.ui.glass.meloLightGlass
import `in`.melo.ui.glass.LocalMeloAlertAction
import `in`.melo.ui.glass.MeloAlertAction
import `in`.melo.ui.theme.MeloTextSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import `in`.melo.ui.theme.pressedFill
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.brutalBox
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.controlFill

enum class MeloButtonSize { Large, Medium }
enum class MeloButtonStyle { Primary, Tonal, Outlined, Text }

@Composable
fun MeloButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    size: MeloButtonSize = MeloButtonSize.Large,
    style: MeloButtonStyle = MeloButtonStyle.Primary,
    containerColor: Color? = null,
    contentColor: Color? = null,
    /** A glyph after the label, such as a pull-down's chevron. */
    trailingIcon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val alertAction = LocalMeloAlertAction.current
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        MaterialButton(text, onClick, modifier, icon, leadingContent, enabled, size,
            if (alertAction != null) MeloButtonStyle.Text else style, containerColor, contentColor, trailingIcon)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        // Red is for what destroys something; every other colour is the look's own to give.
        val red = containerColor == scheme.error || containerColor == scheme.errorContainer || contentColor == scheme.error
        when {
            alertAction != null -> `in`.melo.presentation.brutal.BrutalAnswer(text, onClick, modifier, red, leadingContent ?: icon?.let { { Icon(it, contentDescription = null, Modifier.size(20.dp)) } }, enabled)
            style == MeloButtonStyle.Text -> `in`.melo.presentation.brutal.BrutalTextKey(text, onClick, modifier, if (red) scheme.error else LocalContentColor.current, enabled)
            else -> `in`.melo.presentation.brutal.BrutalButton(
                text, onClick, modifier,
                if (icon == `in`.melo.presentation.icons.MeloIcons.PlayArrow) `in`.melo.presentation.brutal.BrutalFill.PLAY else `in`.melo.presentation.brutal.BrutalFill.CELL,
                icon = icon, enabled = enabled, main = style == MeloButtonStyle.Primary, red = red, leading = leadingContent, trailing = trailingIcon,
            )
        }
        return
    }
    if (alertAction != null) {
        // In an alert's button row the button is the word alone; a destructive one keeps its red.
        val ink = when {
            containerColor == scheme.error || containerColor == scheme.errorContainer -> scheme.error
            containerColor != null -> containerColor
            style != MeloButtonStyle.Primary && contentColor != null -> contentColor
            else -> scheme.primary
        }
        MeloAlertWord(text, onClick, modifier, icon, leadingContent, enabled, alertAction, ink, interactionSource)
        return
    }
    val activeContainer = when (style) {
        MeloButtonStyle.Primary -> containerColor ?: scheme.primary
        // iOS's grey see-through fill, so a secondary button reads the same on a page, a sheet or glass.
        MeloButtonStyle.Tonal, MeloButtonStyle.Outlined -> containerColor ?: scheme.controlFill
        MeloButtonStyle.Text -> containerColor ?: Color.Transparent
    }
    val activeContent = when (style) {
        MeloButtonStyle.Primary -> contentColor ?: scheme.onPrimary
        MeloButtonStyle.Tonal -> contentColor ?: scheme.onSurface
        MeloButtonStyle.Outlined, MeloButtonStyle.Text -> contentColor ?: scheme.primary
    }
    val minHeight = when (size) {
        MeloButtonSize.Large -> MeloLayout.ButtonLarge
        MeloButtonSize.Medium -> MeloLayout.ButtonMedium
    }
    val pressModifier = modifier
        .heightIn(min = minHeight)
        .alpha(if (enabled) 1f else MeloAlpha.Disabled)
        .meloPress(interactionSource, enabled)
    val content: @Composable RowScope.() -> Unit = {
        if (leadingContent != null || icon != null) {
            if (leadingContent != null) {
                leadingContent()
            } else {
                icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(MeloLayout.IconMedium)) }
            }
            Spacer(Modifier.size(MeloLayout.Space2))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailingIcon?.let {
            Spacer(Modifier.size(MeloLayout.Space1))
            Icon(it, contentDescription = null, modifier = Modifier.size(MeloLayout.IconMedium))
        }
    }

    Row(
        modifier = pressModifier
            .then(
                if (activeContainer == scheme.controlFill) Modifier.meloLightGlass(MeloLayout.PillShape, carriesText = true)
                else Modifier.clip(MeloLayout.PillShape).background(activeContainer)
            )
            .then(if (style == MeloButtonStyle.Text) Modifier else Modifier.pressShadeFill(interactionSource))
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = MeloLayout.Space4),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides activeContent, content = { content() })
    }
}

@Composable
fun MeloIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Null for the page's glass, as iOS's round bar buttons; a colour for a filled button. */
    containerColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material: every round button on the page, in a header or over a cover, is the same
        // neutral container (surfaceContainerHigh); a colour given makes it a filled one.
        val content: @Composable () -> Unit = {
            Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(MeloLayout.IconDefault))
        }
        // In a page's own bar it is the bare glyph, as Material's top app bar has it.
        if (containerColor == null && `in`.melo.presentation.material.LocalInGoogleBar.current) {
            IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
            return
        }
        androidx.compose.material3.FilledIconButton(onClick = onClick, modifier = modifier, enabled = enabled,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = containerColor ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = contentColor,
            ),
            content = content)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        val fill = `in`.melo.presentation.brutal.brutalFillOf(containerColor)
        if (fill == null) `in`.melo.presentation.brutal.BareKey(icon, contentDescription, onClick, modifier, enabled)
        else `in`.melo.presentation.brutal.BrutalIconKey(icon, contentDescription, onClick, modifier, fill, enabled, loose = !`in`.melo.presentation.brutal.LocalInBrutalKeys.current)
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    androidx.compose.foundation.layout.Box(
        modifier = modifier.size(MeloLayout.ControlSize)
            .alpha(if (enabled) 1f else MeloAlpha.Disabled)
            .meloPress(interactionSource, enabled)
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
      CompositionLocalProvider(LocalContentColor provides contentColor) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.size(MeloLayout.ControlVisual)
                .then(if (containerColor == null) Modifier.meloPageGlass(MeloLayout.PillShape)
                else Modifier.clip(MeloLayout.PillShape).background(containerColor)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(MeloLayout.IconDefault),
            )
        }
      }
    }
}

/**
 * A bare glyph at the end of a row or in a list's tools: more (⋮), remove, pin, drag, move. It
 * has no container in any theme, as a row's own buttons don't; under the finger it takes the
 * theme's press: Material's ripple, a round shade elsewhere. One look for every row button,
 * in place of raw [IconButton]s with Material's ripple in the other themes.
 */
@Composable
fun MeloRowIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, interactionSource = interactionSource, content = content)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        if (`in`.melo.presentation.brutal.LocalInBrutalKeys.current) `in`.melo.presentation.brutal.BrutalKey(onClick, modifier, enabled = enabled, interactionSource = interactionSource, content = content)
        else `in`.melo.presentation.brutal.BareKey(onClick, modifier, enabled, interactionSource, content)
        return
    }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shade = MaterialTheme.colorScheme.pressedFill
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(MeloLayout.ControlSize)
            .clip(CircleShape)
            .then(if (pressed && enabled) Modifier.background(shade) else Modifier)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else MeloAlpha.Disabled),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** An alert's action as iOS draws it: the word across its half, shaded only while pressed. */
@Composable
private fun MeloAlertWord(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: ImageVector?,
    leadingContent: (@Composable () -> Unit)?,
    enabled: Boolean,
    action: MeloAlertAction,
    ink: Color,
    interactionSource: MutableInteractionSource,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else MeloAlpha.Disabled)
            .clip(MeloLayout.CardShape)
            .pressShadeFill(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = MeloLayout.Space2),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(Modifier.size(MeloLayout.Space2))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(MeloLayout.IconMedium))
                Spacer(Modifier.size(MeloLayout.Space2))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = MeloTextSize.BodyLarge,
                    fontWeight = if (action == MeloAlertAction.Confirm) FontWeight.SemiBold else FontWeight.Normal,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** iOS's pressed dim: a light veil over a filled button while the finger is down. */
@Composable
private fun Modifier.pressShadeFill(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    return if (pressed) background(MaterialTheme.colorScheme.pressedFill) else this
}

/** A round or rounded icon button's secondary look: [controlFill] under the page's ink, as iOS's grey buttons. */
@Composable
fun meloTonalIconColors(): androidx.compose.material3.IconButtonColors =
    if (`in`.melo.ui.theme.isMaterialDesign()) IconButtonDefaults.filledTonalIconButtonColors()
    else IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.controlFill,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

/** The same for a text button. */
@Composable
fun meloTonalButtonColors(): androidx.compose.material3.ButtonColors =
    if (`in`.melo.ui.theme.isMaterialDesign()) ButtonDefaults.filledTonalButtonColors()
    else ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.controlFill,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

/**
 * [MeloButton] in the Material design: Material 3's filled, tonal, outlined and text buttons,
 * at least [MeloLayout.ButtonMedium] tall, with an icon before the label where one is given.
 */
@Composable
private fun MaterialButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: ImageVector?,
    leadingContent: (@Composable () -> Unit)?,
    enabled: Boolean,
    size: MeloButtonSize,
    style: MeloButtonStyle,
    containerColor: Color?,
    contentColor: Color?,
    trailingIcon: ImageVector? = null,
) {
    val minHeight = if (size == MeloButtonSize.Large) MeloLayout.ButtonLarge else MeloLayout.ButtonMedium
    val sized = modifier.heightIn(min = minHeight)
    val padding = if (leadingContent != null || icon != null) ButtonDefaults.ButtonWithIconContentPadding
        else ButtonDefaults.ContentPadding
    val content: @Composable RowScope.() -> Unit = {
        if (leadingContent != null) {
            leadingContent()
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailingIcon?.let {
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Icon(it, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        }
    }
    val scheme = MaterialTheme.colorScheme
    when (style) {
        MeloButtonStyle.Primary -> androidx.compose.material3.Button(
            onClick, sized, enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor ?: scheme.primary,
                contentColor = contentColor ?: if (containerColor == null) scheme.onPrimary else scheme.contentColorFor(containerColor),
            ),
            contentPadding = padding, content = content,
        )
        MeloButtonStyle.Tonal -> androidx.compose.material3.FilledTonalButton(
            onClick, sized, enabled,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = containerColor ?: scheme.secondaryContainer,
                contentColor = contentColor ?: scheme.onSecondaryContainer,
            ),
            contentPadding = padding, content = content,
        )
        MeloButtonStyle.Outlined -> OutlinedButton(
            onClick, sized, enabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor ?: scheme.primary),
            contentPadding = padding, content = content,
        )
        MeloButtonStyle.Text -> TextButton(
            onClick, sized, enabled,
            colors = ButtonDefaults.textButtonColors(
                contentColor = when {
                    containerColor == scheme.error || containerColor == scheme.errorContainer -> scheme.error
                    else -> contentColor ?: scheme.primary
                },
            ),
            contentPadding = ButtonDefaults.TextButtonContentPadding, content = content,
        )
    }
}
