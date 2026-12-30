/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset

/**
 * The Neo-Brutalism theme's palette: a warm off-white page, black ink, and loud flat colours that
 * each have one job. Yellow is what plays, or plays when pressed; every tab owns one of the others.
 * Every colour the theme draws comes from here, through [brutalColorScheme], so a screen asks
 * the colour scheme for a role and never names one of these itself.
 */
object BrutalPalette {
    val Ink = Color(0xFF1A1714)
    val Paper = Color(0xFFFFF8E7)
    val PaperRaised = Color(0xFFFFFFFF)
    val PaperSunk = Color(0xFFFFF0CC)
    val Yellow = Color(0xFFFFD84D)
    val Lime = Color(0xFFB8F23E)
    val Coral = Color(0xFFFF6B3D)
    val Sky = Color(0xFF7FB2FF)
    val Lilac = Color(0xFFC3A6FF)
    val Red = Color(0xFFD1213B)
    val SecondInk = Color(0xFF4A4438)

    // The dark variant: warm near-black paper and cream ink.
    val NightPaper = Color(0xFF16140F)
    val NightRaised = Color(0xFF24211A)
    val NightInk = Color(0xFFFFF3DA)
    val NightSunk = Color(0xFF2E2A20)
    val NightSecondInk = Color(0xFFCFC4A8)
    val NightShadow = Color(0xFF7A7058)
    val NightRed = Color(0xFFFF8A7A)
}

/**
 * The Neo-Brutalism theme's border, shadow, corner and press tokens. Borders are thick and
 * solid; shadows are offset blocks with no blur; corners are square; a press pushes a loose
 * block down into its own shadow.
 */
object BrutalTokens {
    /** The line round a block, and between the cells inside it. */
    val Border: Dp = 2.dp

    /** The line round the largest panels: a title band, the player's panels and covers. */
    val Heavy: Dp = 3.dp

    /** A divider inside a container drawn by a shared component. */
    val Rule: Dp = 2.dp

    /** Hard shadow offsets (right and down), from small controls to a page's main cover. */
    val ShadowSmall: Dp = 2.dp
    val Shadow: Dp = 4.dp
    val ShadowLarge: Dp = 6.dp

    /** The one corner of the theme. */
    val Corner: Dp = 0.dp

    /** How long a press takes to sink into the shadow and come back: quick and mechanical. */
    const val PressMillis = 70

    /** Every corner Melo set by eye becomes the theme's own. */
    @Suppress("UNUSED_PARAMETER")
    fun snap(corner: Dp): Dp = Corner

    /** The shape for a corner Melo asked for. Pictures of people ask for a circle by name and keep it. */
    @Suppress("UNUSED_PARAMETER")
    fun shape(corner: Dp): CornerBasedShape = RoundedCornerShape(Corner)

    /** Material's shape roles in this theme. */
    val shapes: Shapes = RoundedCornerShape(Corner).let { Shapes(it, it, it, it, it) }
}

/**
 * The Neo-Brutalism colour scheme. The ink (borders, shadows and text) is [ColorScheme.outline]
 * and [ColorScheme.onSurface]; [ColorScheme.primary] is the ink too, since a chosen control is a
 * solid ink block; [ColorScheme.primaryContainer] is yellow, for what plays. The tabs' own
 * colours are not roles: see [BrutalPalette].
 */
fun brutalColorScheme(dark: Boolean): ColorScheme = if (dark) BrutalDarkColorScheme else BrutalLightColorScheme

/**
 * The player page with no colour from the cover: yellow with ink by day, so the mini player opens
 * into the same yellow, and the dark page at night. The page is drawn from primaryContainer.
 */
fun brutalPlayerScheme(dark: Boolean): ColorScheme = brutalColorScheme(dark).let {
    val page = if (dark) it.background else BrutalPalette.Yellow
    it.copy(primaryContainer = page, onPrimaryContainer = it.onBackground, background = page)
}

/**
 * The player page coloured from the song's cover, as Melo, Apple and Google colour theirs, and
 * kept to the phone's light or dark mode: the cover scheme's [ColorScheme.primaryContainer] is
 * taken as the page, then deepened in dark mode (or softened in light mode) until the mode's ink
 * stands out from it by [BrutalPagePlayerContrast]. So a white cover still gives a dark page at
 * night, and a black one a light page by day. Everything else (ink, borders, shadows and the
 * accent play button) is the mode's own Neo-Brutalism scheme, so the player matches the rest of
 * the app and its controls.
 */
fun brutalAlbumPlayerScheme(album: ColorScheme, dark: Boolean): ColorScheme {
    val base = brutalColorScheme(dark)
    val page = brutalReadablePage(album.primaryContainer, dark)
    val ink = brutalModeInk(dark)
    return base.copy(
        primaryContainer = page,
        onPrimaryContainer = ink,
        background = page,
        onBackground = ink,
    )
}

/** The ink drawn on the page in each mode: black by day, cream at night. */
fun brutalModeInk(dark: Boolean): Color = if (dark) BrutalPalette.NightInk else BrutalPalette.Ink

/** How far the ink must stand out from a cover-coloured player page: WCAG's enhanced level. */
const val BrutalPagePlayerContrast = 7f

/**
 * [page] moved towards black (in dark mode) or white (in light mode), in small steps, just far
 * enough that the mode's ink reaches [BrutalPagePlayerContrast]. A cover that is already deep
 * enough at night, or soft enough by day, keeps its colour exactly.
 */
fun brutalReadablePage(page: Color, dark: Boolean): Color {
    var shade = page.copy(alpha = 1f)
    val ink = brutalModeInk(dark)
    val towards = if (dark) Color.Black else Color.White
    var step = 0
    while (contrastRatio(ink, shade) < BrutalPagePlayerContrast && step < 40) {
        shade = androidx.compose.ui.graphics.lerp(shade, towards, 0.1f)
        step++
    }
    return shade
}

/** [ink] at 62% over [page], or as much more as it takes to stay readable as large text on a cover's colour. */
fun brutalQuietInk(page: Color, ink: Color): Color {
    var share = 0.62f
    while (share < 1f && contrastRatio(ink.copy(alpha = share).compositeOver(page), page) < BrutalQuietContrast) share += 0.04f
    return ink.copy(alpha = share.coerceAtMost(1f))
}

/** What a lyric that is not being sung keeps at least; large text needs 3. */
const val BrutalQuietContrast = 3.5f

/** The WCAG contrast ratio between two opaque colours, from 1 to 21. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** The mini player: a bright yellow bar with ink, in light and dark alike. */
fun brutalMiniPlayerScheme(): ColorScheme = BrutalLightColorScheme.copy(
    surface = BrutalPalette.Yellow,
    surfaceContainer = BrutalPalette.Yellow,
    onSurface = BrutalPalette.Ink,
    onSurfaceVariant = Color(0xFF4A3F1C),
    primaryContainer = BrutalPalette.Yellow,
    onPrimaryContainer = BrutalPalette.Ink,
)

private val BrutalLightColorScheme = lightColorScheme(
    primary = BrutalPalette.Ink, onPrimary = BrutalPalette.Paper,
    primaryContainer = BrutalPalette.Yellow, onPrimaryContainer = BrutalPalette.Ink,
    inversePrimary = BrutalPalette.Yellow,
    secondary = BrutalPalette.Ink, onSecondary = BrutalPalette.Paper,
    secondaryContainer = BrutalPalette.PaperSunk, onSecondaryContainer = BrutalPalette.Ink,
    tertiary = BrutalPalette.Ink, onTertiary = BrutalPalette.Paper,
    tertiaryContainer = BrutalPalette.PaperSunk, onTertiaryContainer = BrutalPalette.Ink,
    background = BrutalPalette.Paper, onBackground = BrutalPalette.Ink,
    surface = BrutalPalette.Paper, onSurface = BrutalPalette.Ink,
    surfaceVariant = BrutalPalette.PaperSunk, onSurfaceVariant = BrutalPalette.SecondInk,
    surfaceTint = Color.Transparent,
    inverseSurface = BrutalPalette.Ink, inverseOnSurface = BrutalPalette.Paper,
    error = BrutalPalette.Red, onError = Color.White,
    errorContainer = BrutalPalette.PaperRaised, onErrorContainer = BrutalPalette.Red,
    outline = BrutalPalette.Ink, outlineVariant = Color(0xFFD8CCAE),
    scrim = BrutalPalette.Ink,
    surfaceBright = BrutalPalette.PaperRaised, surfaceDim = BrutalPalette.PaperSunk,
    surfaceContainerLowest = BrutalPalette.PaperRaised, surfaceContainerLow = BrutalPalette.PaperRaised,
    surfaceContainer = BrutalPalette.PaperRaised, surfaceContainerHigh = Color(0xFFFFF4D9),
    surfaceContainerHighest = BrutalPalette.PaperSunk,
    primaryFixed = BrutalPalette.Yellow, primaryFixedDim = BrutalPalette.Yellow,
    onPrimaryFixed = BrutalPalette.Ink, onPrimaryFixedVariant = BrutalPalette.Ink,
    secondaryFixed = BrutalPalette.Lime, secondaryFixedDim = BrutalPalette.Lime,
    onSecondaryFixed = BrutalPalette.Ink, onSecondaryFixedVariant = BrutalPalette.Ink,
    tertiaryFixed = BrutalPalette.Coral, tertiaryFixedDim = BrutalPalette.Coral,
    onTertiaryFixed = BrutalPalette.Ink, onTertiaryFixedVariant = BrutalPalette.Ink,
)

private val BrutalDarkColorScheme = darkColorScheme(
    primary = BrutalPalette.NightInk, onPrimary = BrutalPalette.NightPaper,
    primaryContainer = BrutalPalette.Yellow, onPrimaryContainer = BrutalPalette.Ink,
    inversePrimary = BrutalPalette.Yellow,
    secondary = BrutalPalette.NightInk, onSecondary = BrutalPalette.NightPaper,
    secondaryContainer = BrutalPalette.NightSunk, onSecondaryContainer = BrutalPalette.NightInk,
    tertiary = BrutalPalette.NightInk, onTertiary = BrutalPalette.NightPaper,
    tertiaryContainer = BrutalPalette.NightSunk, onTertiaryContainer = BrutalPalette.NightInk,
    background = BrutalPalette.NightPaper, onBackground = BrutalPalette.NightInk,
    surface = BrutalPalette.NightPaper, onSurface = BrutalPalette.NightInk,
    surfaceVariant = BrutalPalette.NightSunk, onSurfaceVariant = BrutalPalette.NightSecondInk,
    surfaceTint = Color.Transparent,
    inverseSurface = BrutalPalette.NightInk, inverseOnSurface = BrutalPalette.NightPaper,
    error = BrutalPalette.NightRed, onError = BrutalPalette.Ink,
    errorContainer = BrutalPalette.NightRaised, onErrorContainer = BrutalPalette.NightRed,
    outline = BrutalPalette.NightInk, outlineVariant = Color(0xFF4A4436),
    scrim = Color.Black,
    surfaceBright = Color(0xFF302C22), surfaceDim = BrutalPalette.NightPaper,
    surfaceContainerLowest = BrutalPalette.NightPaper, surfaceContainerLow = BrutalPalette.NightRaised,
    surfaceContainer = BrutalPalette.NightRaised, surfaceContainerHigh = Color(0xFF2E2A20),
    surfaceContainerHighest = Color(0xFF393428),
    primaryFixed = BrutalPalette.Yellow, primaryFixedDim = BrutalPalette.Yellow,
    onPrimaryFixed = BrutalPalette.Ink, onPrimaryFixedVariant = BrutalPalette.Ink,
    secondaryFixed = BrutalPalette.Lime, secondaryFixedDim = BrutalPalette.Lime,
    onSecondaryFixed = BrutalPalette.Ink, onSecondaryFixedVariant = BrutalPalette.Ink,
    tertiaryFixed = BrutalPalette.Coral, tertiaryFixedDim = BrutalPalette.Coral,
    onTertiaryFixed = BrutalPalette.Ink, onTertiaryFixedVariant = BrutalPalette.Ink,
)

/** The ink borders and shadows are drawn in: black on the light paper, cream on the dark. */
@Composable
@ReadOnlyComposable
fun brutalInk(): Color = MaterialTheme.colorScheme.outline

/**
 * The colour drawn on [fill]: ink on the light accents and paper, cream on dark fills. Used where
 * a control picks its own fill, so its label and icon always read.
 */
fun brutalContentOn(fill: Color): Color =
    if (fill.alpha < 0.5f || fill.luminance() > 0.36f) BrutalPalette.Ink else BrutalPalette.NightInk

/**
 * The Neo-Brutalism surface on [shape]: a hard, unblurred [shadow] of [shadowColor] offset right
 * and down, a solid [fill], and a [border] of [borderColor] round it. A rectangle laid edge to edge
 * (a full-width bar) takes [RectangleShape] and gets its border without a shadow.
 */
fun Modifier.brutalSurface(
    shape: Shape,
    fill: Color,
    borderColor: Color,
    shadowColor: Color = borderColor,
    shadow: Dp = BrutalTokens.Shadow,
    border: Dp = BrutalTokens.Border,
): Modifier = this
    .then(if (shadow > 0.dp && shape != RectangleShape) Modifier.brutalShadow(shape, shadowColor, shadow) else Modifier)
    .clip(shape)
    .background(fill, shape)
    .then(if (border > 0.dp) Modifier.border(border, borderColor, shape) else Modifier)

/** The bordered fill with no shadow: rows in a list, stacked so they read as separate cards. */
fun Modifier.brutalSurfaceFlat(shape: Shape, fill: Color, ink: Color): Modifier =
    brutalSurface(shape, fill, ink, shadow = 0.dp, border = BrutalTokens.Rule)

/** Just the hard shadow: [shape] filled with [color], drawn [offset] right and down behind the content. */
fun Modifier.brutalShadow(shape: Shape, color: Color, offset: Dp = BrutalTokens.Shadow): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val px = offset.toPx()
    translate(px, px) { drawOutline(outline, color) }
}

/**
 * The Neo-Brutalism surface in the theme's own colours: [fill] (the raised paper by default),
 * ink border and ink shadow. While [interactionSource] is pressed the surface sinks into its shadow,
 * as a physical key does; reduced motion makes the move a cut.
 */
fun Modifier.brutalBox(
    shape: Shape,
    fill: Color? = null,
    shadow: Dp = BrutalTokens.Shadow,
    interactionSource: InteractionSource? = null,
    shadowColor: Color? = null,
): Modifier = composed {
    val ink = brutalInk()
    val behind = shadowColor ?: if (ink.luminance() > 0.5f) BrutalPalette.NightShadow else ink
    val ground = fill ?: MaterialTheme.colorScheme.surfaceContainer
    if (interactionSource == null) return@composed brutalSurface(shape, ground, ink, behind, shadow)
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = `in`.melo.presentation.utils.LocalReducedMotion.current
    val sink by animateDpAsState(
        targetValue = if (pressed) shadow else 0.dp,
        animationSpec = if (reduced) snap() else tween(BrutalTokens.PressMillis),
        label = "brutalPress",
    )
    offset { IntOffset(sink.roundToPx(), sink.roundToPx()) }
        .brutalSurface(shape, ground, ink, behind, shadow - sink)
}

/**
 * A small rectangular sticker of [fill], bordered in ink: the theme's badges, chips and the
 * selected state of a pill. No shadow, so a row of them stays calm.
 */
fun Modifier.brutalSticker(shape: Shape, fill: Color): Modifier = composed {
    brutalSurface(shape, fill, brutalInk(), shadow = 0.dp)
}
