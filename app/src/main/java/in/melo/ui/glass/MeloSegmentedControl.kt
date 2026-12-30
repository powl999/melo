/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
/*
 * The selector for a handful of choices.
 *
 * Same thumb physics as the tab bar's pill.
 */
package `in`.melo.ui.glass

import `in`.melo.ui.theme.brutalSurface
import android.os.Build
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import `in`.melo.ui.glass.backdrop.Backdrop
import `in`.melo.ui.glass.backdrop.backdrops.LayerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import `in`.melo.ui.glass.backdrop.drawBackdrop
import `in`.melo.ui.glass.backdrop.effects.lens
import `in`.melo.ui.glass.backdrop.highlight.Highlight
import `in`.melo.ui.glass.backdrop.internal.ShapeProvider
import `in`.melo.ui.glass.backdrop.shadow.Shadow
import `in`.melo.ui.glass.backdrop.shadow.ShadowElement
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import `in`.melo.ui.theme.MeloLayout

/**
 * The app's selector for a handful of choices: the search sources, and the
 * settings with two to four states.
 *
 * It moves as the navigation bar's selection does, on the same physics
 * ([GlassPillMotion]). One thumb marks the choice. A tap sends it to the
 * option tapped: it lifts, travels on a spring, stretches as it sets off and
 * gathers itself as it brakes, and comes down where it lands. A finger can
 * also pick it up and drag it along the track; it settles on the option it
 * is let go over.
 *
 * In the Glass style the lifted thumb is a bead of clear glass: its milky
 * fill thins, it takes a rim and a shadow, and the labels under it are
 * magnified and bent ([SelectorLens]). The Frost and Solid styles bend
 * nothing, so the thumb carries the motion as it is. With Reduce animations
 * on (and so in Performance mode) the thumb is on the new option at once.
 *
 * The thumb is one shape that moves. Each option used to fade a thumb of its
 * own in and out, with a shadow under a see-through fill: mid-fade the
 * shadow showed through as a grey box around the label, and the press ripple
 * flashed over it.
 */
@Composable
fun MeloSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** An option that can't be picked right now: dimmed, and a drag let go over it springs back. */
    optionEnabled: (Int) -> Boolean = { true },
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleToggleGroup(options, selectedIndex, onSelect, modifier, enabled = enabled, optionEnabled = optionEnabled)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalSegments(options, selectedIndex, onSelect, modifier, enabled, optionEnabled)
        return
    }
    val currentOptionEnabled by rememberUpdatedState(optionEnabled)
    val haptics = LocalHapticFeedback.current
    val dark = controlsDark()
    val glassDensity = frostedDensity()
    val film = controlFilm(dark)
    // The lens is the Glass style's own, and its shader needs Android 13.
    // Neo-Brutalism has no glass, so no lens either: its thumb is a flat block that slides.
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val lens = !brutal && LocalMeloSurface.current.style == MeloSurfaceStyle.GLASS && isGlassSupported() &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val count = options.size
    // Nothing is marked when the choice is not one of the options.
    val shown = if (selectedIndex in 0 until count) selectedIndex else -1
    val currentShown by rememberUpdatedState(shown)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val scope = rememberCoroutineScope()
    val pill = remember { GlassPillMotion(scope, shown.coerceAtLeast(0)) }
    // Neo-Brutalism's thumb: a straight, quick slide with no lift, swell or bounce, following
    // the finger while it is held.
    val reduced = `in`.melo.presentation.utils.LocalReducedMotion.current
    val brutalSlide = remember { androidx.compose.animation.core.Animatable(shown.coerceAtLeast(0).toFloat()) }
    var brutalHeld by remember { mutableStateOf(false) }
    val thumbAt: () -> Float = {
        if (!brutal) pill.position else if (brutalHeld) pill.position else brutalSlide.value
    }
    // Let go: from where the finger left the thumb, a slide into [target]'s cell.
    val settleBrutal: (Int) -> Unit = { target ->
        scope.launch {
            brutalSlide.snapTo(pill.position)
            brutalHeld = false
            if (reduced) brutalSlide.snapTo(target.toFloat())
            else brutalSlide.animateTo(target.toFloat(), BrutalSlideSpec)
        }
    }

    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    var lastShown by remember { mutableIntStateOf(shown) }
    var lastTick by remember { mutableIntStateOf(shown) }
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val gapPx = with(density) { SEGMENT_GAP.toPx() }
    val padPx = with(density) { TRACK_PADDING.toPx() }
    val cellWidthPx = if (rowSize.width > 0 && count > 0) (rowSize.width - gapPx * (count - 1)) / count else 0f
    val stepPx = if (rowSize.width > 0 && count > 0) (rowSize.width + gapPx) / count else 0f
    pill.stepDp = stepPx / density.density

    // The thumb rests in its option's cell, and lifts to stand a little past
    // the track on every side.
    val rowHeightPx = rowSize.height.toFloat()
    val restSize = Size(cellWidthPx, rowHeightPx)
    val growPx = padPx * 2 + with(density) { THUMB_GROW.toPx() }
    val liftedSize = Size(cellWidthPx + growPx, rowHeightPx + growPx)
    // Where the thumb's centre is among the labels, for a position in option steps.
    val centerInRow: (Float) -> Offset = { position ->
        val x = position * stepPx + cellWidthPx / 2f
        Offset(if (isRtl) rowSize.width - x else x, rowHeightPx / 2f)
    }
    val showThumb = shown >= 0 && cellWidthPx > 0f
    val lensUp = lens && showThumb && !pill.isFlat

    LaunchedEffect(shown, brutal) {
        if (brutal && shown >= 0 && !brutalHeld) {
            if (lastShown < 0 || reduced) brutalSlide.snapTo(shown.toFloat())
            else launch { brutalSlide.animateTo(shown.toFloat(), BrutalSlideSpec) }
        }
        if (shown >= 0) {
            // From nothing marked there is no option to travel from.
            if (lastShown < 0) pill.snapTo(shown) else pill.animateTo(shown)
        }
        lastShown = shown
        lastTick = shown
    }
    // A different set of options has different places: no travel between them.
    LaunchedEffect(count) {
        if (shown >= 0) pill.snapTo(shown)
    }

    // How much of the white thumb is under option [index]: its label is dark
    // on the thumb and the theme's own colour off it. A lifted glass thumb is
    // clear, so the label under it keeps the theme's colour until it lands.
    val cover: (Int) -> Float = { index ->
        if (!showThumb) {
            0f
        } else {
            (1f - abs(thumbAt() - index)).coerceIn(0f, 1f) * (if (lens) 1f - pill.material else 1f)
        }
    }

    val labels = rememberLayerBackdrop()
    val cutout = remember { Path() }
    val thumbShadow = remember(lens) {
        ShadowElement(ShapeProvider { ThumbShape }) {
            // The lifted glass has a shadow of its own.
            val alpha = if (lens) 1f - pill.material else 1f
            if (alpha > 0f) THUMB_SHADOW.copy(alpha = alpha) else null
        }
    }
    // Neo-Brutalism: the thumb is the theme's yellow key outlined in ink, on a hard shadow, with
    // ink words on it. Always the yellow, not the page's container colour: a page tinted dark
    // (the lyrics in dark mode) made it a black block with black words.
    val brutalInk = MaterialTheme.colorScheme.outline
    val brutalTrack = MaterialTheme.colorScheme.surfaceContainerHighest
    val brutalThumb = `in`.melo.ui.theme.BrutalPalette.Yellow
    val labelStyle = MaterialTheme.typography.labelMedium
    val labelFit = segmentLabelFit(labelStyle.fontSize)
    val idleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val chosenColor = if (brutal) `in`.melo.ui.theme.BrutalPalette.Ink else Color.Black.copy(alpha = 0.87f)

    // Not clipped: the lifted thumb stands past the track's edges.
    Box(modifier.fillMaxWidth()) {
        // Frosted like the settings' switches: a see-through track with a
        // sheen and a light rim.
        Box(
            Modifier
                .matchParentSize()
                .then(
                    // Neo-Brutalism: a sunk paper track outlined in ink.
                    if (brutal) Modifier.brutalSurface(TrackShape, brutalTrack, brutalInk, shadow = 0.dp)
                    else Modifier.frostedGlassFill(frostedTrackTint(dark, glassDensity), TrackShape, film)
                ),
        )

        // The thumb: made like the switches' white thumb, under the labels.
        if (showThumb) {
            Box(
                Modifier
                    .matchParentSize()
                    .pillPlacement(
                        center = { centerInRow(thumbAt()) + Offset(padPx, padPx) },
                        size = { if (brutal) restSize else pill.liveSize(restSize, liftedSize) },
                    )
                    .then(
                        if (brutal) Modifier.brutalSurface(ThumbShape, brutalThumb, brutalInk, shadow = `in`.melo.ui.theme.BrutalTokens.ShadowSmall)
                        else thumbShadow,
                    )
                    .drawBehind {
                        if (brutal) return@drawBehind
                        val lifted = if (lens) pill.material else 0f
                        val rest = thumbAlpha(dark)
                        val radius = CornerRadius(THUMB_CORNER.toPx())
                        drawRoundRect(
                            color = film.thumb(rest + (liftedThumbAlpha(dark) - rest) * lifted),
                            cornerRadius = radius,
                        )
                        film.thumbSheen?.let { drawRoundRect(brush = it, cornerRadius = radius, alpha = 1f - 0.5f * lifted) }
                        val edge = EDGE.toPx()
                        drawRoundRect(
                            color = film.thumbRim,
                            topLeft = Offset(edge / 2f, edge / 2f),
                            size = Size(size.width - edge, size.height - edge),
                            cornerRadius = radius,
                            style = Stroke(edge),
                        )
                    },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Enough of a margin for the track to read as a track. At 2dp
                // the thumb sat all but flush against the track's own edge, so
                // the two rounded rectangles merged into one shape.
                .padding(TRACK_PADDING)
                .onSizeChanged { rowSize = it }
                .drawWithContent {
                    if (lensUp) {
                        // The lens draws the labels it is over, magnified. Here
                        // they are left out, or they would show twice.
                        val centre = centerInRow(pill.position)
                        val live = pill.liveSize(restSize, liftedSize)
                        cutout.reset()
                        cutout.addRoundRect(
                            RoundRect(
                                Rect(
                                    offset = Offset(centre.x - live.width / 2f, centre.y - live.height / 2f),
                                    size = live,
                                ),
                                CornerRadius(THUMB_CORNER.toPx()),
                            ),
                        )
                        clipPath(cutout, clipOp = ClipOp.Difference) { this@drawWithContent.drawContent() }
                    } else {
                        drawContent()
                    }
                }
                .then(if (lens) Modifier.layerBackdrop(labels) else Modifier)
                .pointerInput(count, stepPx, isRtl, enabled, shown >= 0) {
                    if (!enabled || currentShown < 0 || stepPx <= 0f) return@pointerInput

                    // In option order, whichever way the row runs.
                    val direction = if (isRtl) -1f else 1f
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDrag = 0f
                            if (brutal) {
                                pill.snapTo(brutalSlide.value.roundToInt())
                                brutalHeld = true
                            }
                            pill.startDrag()
                        },
                        onDragCancel = {
                            pill.release(currentShown.coerceAtLeast(0))
                            if (brutal) settleBrutal(currentShown.coerceAtLeast(0))
                        },
                        onDragEnd = {
                            val from = currentShown.coerceAtLeast(0)
                            val ratio = totalDrag / stepPx
                            val shift = when {
                                ratio > 0.35f -> maxOf(1, ratio.roundToInt())
                                ratio < -0.35f -> minOf(-1, ratio.roundToInt())
                                else -> 0
                            }
                            val next = (from + shift).coerceIn(0, count - 1).let { if (currentOptionEnabled(it)) it else from }
                            pill.release(next)
                            if (brutal) settleBrutal(next)
                            if (next != from) currentOnSelect(next)
                        },
                        onHorizontalDrag = { _, delta ->
                            val from = currentShown.coerceAtLeast(0)
                            totalDrag += delta * direction
                            // Past either end the thumb gives a little and no more.
                            val offset = when {
                                totalDrag > 0 && from == count - 1 -> totalDrag * 0.25f
                                totalDrag < 0 && from == 0 -> totalDrag * 0.25f
                                else -> totalDrag
                            }
                            pill.dragTo(from + offset / stepPx)

                            val over = (from + offset / stepPx).coerceIn(0f, (count - 1).toFloat()).roundToInt()
                            if (over != lastTick) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                lastTick = over
                            }
                        },
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(SEGMENT_GAP),
        ) {
            options.forEachIndexed { index, label ->
                val chosen = index == shown
                Box(
                    modifier = Modifier
                        .weight(1f)
                        // No ripple: the thumb's own travel answers the tap.
                        .selectable(
                            selected = chosen,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled && optionEnabled(index),
                            role = Role.Tab,
                        ) {
                            if (!chosen) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(index)
                            }
                        }
                        .padding(vertical = 9.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // The label twice, one colour over the other, so its change
                    // of colour under the thumb is a redraw and nothing more.
                    Text(
                        text = label,
                        style = labelStyle,
                        color = idleColor,
                        maxLines = 1,
                        autoSize = labelFit,
                        modifier = Modifier.graphicsLayer {
                            alpha = (1f - cover(index)) * (if (optionEnabled(index)) 1f else 0.38f)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                    )
                    Text(
                        text = label,
                        style = labelStyle,
                        // Dark on the white thumb, as the switch's thumb would carry it (ink on
                        // Neo-Brutalism's yellow).
                        color = chosenColor,
                        maxLines = 1,
                        autoSize = labelFit,
                        modifier = Modifier.graphicsLayer {
                            alpha = cover(index)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                    )
                }
            }
        }

        if (lensUp) {
            SelectorLens(
                motion = pill,
                labels = labels,
                modifier = Modifier
                    .matchParentSize()
                    .pillPlacement(
                        center = { centerInRow(thumbAt()) + Offset(padPx, padPx) },
                        size = { if (brutal) restSize else pill.liveSize(restSize, liftedSize) },
                    ),
            )
        }
    }
}

/**
 * The lifted thumb's glass, drawn over the labels: a lens that shows the
 * labels under it magnified and bent at its edge, inside a rim and over a
 * shadow. The rim and the shadow are the first things shed on landing and the
 * bend eases out behind them, so at the end it draws the labels as they are,
 * which is what the row under it draws when the lens is gone.
 */
@Composable
private fun SelectorLens(
    motion: GlassPillMotion,
    labels: LayerBackdrop,
    modifier: Modifier,
) {
    val backdrop = remember(labels, motion) {
        MagnifiedBackdrop(labels) { 1f + LENS_MAGNIFY * motion.material }
    }
    Box(
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { ThumbShape },
            effects = {
                lens(
                    refractionHeight = LENS_HEIGHT.toPx() * motion.glassPresence,
                    refractionAmount = LENS_AMOUNT.toPx() * motion.material,
                    chromaticAberration = true,
                )
            },
            highlight = {
                val alpha = motion.material * rimOf(motion.glassPresence)
                if (alpha > 0f) Highlight.Default.copy(alpha = alpha) else null
            },
            shadow = {
                val alpha = motion.material * rimOf(motion.glassPresence)
                if (alpha > 0f) LENS_SHADOW.copy(alpha = alpha) else null
            },
        ),
    )
}

/** The rim and its shadow are gone by the time the landing is 55% through. */
private fun rimOf(presence: Float): Float = ((presence - 0.45f) / 0.55f).coerceIn(0f, 1f)

/** [content] drawn scaled up about the centre of what draws it, by [magnify]. */
private class MagnifiedBackdrop(
    private val content: Backdrop,
    private val magnify: () -> Float,
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val factor = magnify()
        if (factor != 1f && coordinates != null) {
            // The canvas origin here is the lens's own top left.
            val pivot = Offset(coordinates.size.width / 2f, coordinates.size.height / 2f)
            scale(factor, pivot) { with(content) { drawBackdrop(density, coordinates, layerBlock) } }
        } else {
            with(content) { drawBackdrop(density, coordinates, layerBlock) }
        }
    }
}

/** How milky the thumb's fill is while it is lifted glass: a trace, so the bead still reads as a thing. */
private fun liftedThumbAlpha(dark: Boolean): Float = if (dark) 0.12f else 0.35f

private val TRACK_PADDING = 4.dp
private val SEGMENT_GAP = 2.dp

/** How far past the track the lifted thumb stands, top and bottom together. */
private val THUMB_GROW = 6.dp

private val THUMB_CORNER = 8.dp
private val TrackShape get() = RoundedCornerShape(MeloLayout.CornerControl)
private val ThumbShape = RoundedCornerShape(THUMB_CORNER)

/** The resting thumb's shadow: drawn around it only, never under its see-through fill. */
private val THUMB_SHADOW = Shadow(
    radius = 2.dp,
    offset = DpOffset(0.dp, 1.dp),
    color = Color.Black.copy(alpha = 0.22f),
)

/** How much bigger the labels look through the lifted lens than beside it. */
private const val LENS_MAGNIFY = 0.14f

private val LENS_HEIGHT = 8.dp
private val LENS_AMOUNT = 10.dp

private val LENS_SHADOW = Shadow(
    radius = 10.dp,
    offset = DpOffset(0.dp, 2.dp),
    color = Color.Black.copy(alpha = 0.28f),
)


/**
 * A label shrinks to fit its segment rather than being cut off (a longer translation, or a
 * large font setting); one that fits keeps its size.
 */
private fun segmentLabelFit(full: androidx.compose.ui.unit.TextUnit): TextAutoSize =
    TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = if (full != androidx.compose.ui.unit.TextUnit.Unspecified) full else 14.sp, stepSize = 0.5.sp)

/** Neo-Brutalism's thumb slide: quick and straight, eased in and out, with no overshoot. */
private val BrutalSlideSpec = androidx.compose.animation.core.tween<Float>(
    durationMillis = 180,
    easing = androidx.compose.animation.core.FastOutSlowInEasing,
)
