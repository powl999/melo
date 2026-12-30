/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.sharedui.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** How much width the window has: a phone; a narrow tablet or half a screen; a wide tablet or desktop window. */
enum class WidthClass {
    Compact, Medium, Expanded;

    companion object {
        fun of(width: Dp): WidthClass = when {
            width < MediumMinWidth -> Compact
            width < ExpandedMinWidth -> Medium
            else -> Expanded
        }
    }
}

/** How much height the window has: a phone on its side; most windows; a tall tablet. */
enum class HeightClass {
    Compact, Medium, Expanded;

    companion object {
        fun of(height: Dp): HeightClass = when {
            height < MediumMinHeight -> Compact
            height < ExpandedMinHeight -> Medium
            else -> Expanded
        }
    }
}

val MediumMinWidth = 600.dp
val ExpandedMinWidth = 840.dp
val MediumMinHeight = 480.dp
val ExpandedMinHeight = 900.dp

/**
 * A fold across the window, from [start] to [end] measured from the window's left edge when
 * [vertical] (left and right sides) or from its top edge when not (top and bottom halves).
 */
@Immutable
data class HingeSpan(val start: Dp, val end: Dp, val vertical: Boolean = true)

/** How a foldable is held: open flat, half open like a laptop, or half open like a book. */
enum class Posture { Flat, Tabletop, Book }

/**
 * The space Melo is drawn in: the window, not the screen. In split screen or a desktop
 * window the two differ, and a resize changes the window before the screen's configuration
 * catches up, so layout decisions read this instead of `Configuration`.
 */
@Immutable
data class WindowLayout(
    val width: Dp,
    val height: Dp,
    val widthClass: WidthClass,
    val heightClass: HeightClass,
    val hinge: HingeSpan? = null,
    val posture: Posture = Posture.Flat,
) {
    /** Little height to work with: a phone on its side. */
    val isShortAndWide: Boolean get() = heightClass == HeightClass.Compact

    /** The window is wider than it is tall: what the screen's orientation used to answer. */
    val isWide: Boolean get() = width > height

    /** A foldable half open like a laptop, its fold across the window: top half and bottom half. */
    val isTabletop: Boolean get() = posture == Posture.Tabletop && hinge?.vertical == false
}

/** The [WindowLayout] for a window [width] by [height]. */
fun windowLayoutOf(width: Dp, height: Dp, hinge: HingeSpan? = null, posture: Posture = Posture.Flat): WindowLayout =
    WindowLayout(width, height, WidthClass.of(width), HeightClass.of(height), hinge, posture)

private val LocalWindowLayout = staticCompositionLocalOf<WindowLayout?> { null }

/**
 * The window Melo is drawn in, as measured by [ProvideWindowLayout]. Outside one it falls
 * back to the screen's configuration, so a screen shown without the provider still lays out.
 */
val currentWindowLayout: WindowLayout
    @Composable
    @ReadOnlyComposable
    get() = LocalWindowLayout.current ?: LocalConfiguration.current.let {
        windowLayoutOf(it.screenWidthDp.dp, it.screenHeightDp.dp)
    }

/**
 * Measures the window [content] fills, reads any fold across it, and provides both as
 * [currentWindowLayout]. [content] should fill the whole window, edge to edge, so the fold's
 * position (given in window coordinates) lines up with it.
 *
 * [fakeTabletop] is for testing on a device without a hinge: it lays out as if a foldable were
 * half open with its fold across the middle of the window. A real fold, when there is one, wins.
 */
@Composable
fun ProvideWindowLayout(fakeTabletop: Boolean = false, content: @Composable () -> Unit) {
    val fold by rememberFold()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Worked out from the current density: a new display size with the window the same number
        // of pixels leaves this box's own maxWidth as it was.
        val maxWidth = with(density) { constraints.maxWidth.toDp() }
        val maxHeight = with(density) { constraints.maxHeight.toDp() }
        val layout = remember(maxWidth, maxHeight, fold, density, fakeTabletop) {
            val (hinge, posture) = fold?.let { foldGeometry(it, density) }
                ?: if (fakeTabletop) HingeSpan(maxHeight / 2, maxHeight / 2, vertical = false) to Posture.Tabletop
                else null to Posture.Flat
            windowLayoutOf(maxWidth, maxHeight, hinge, posture)
        }
        CompositionLocalProvider(LocalWindowLayout provides layout, content = content)
    }
}

/**
 * Measures one part of the window, such as the pages beside the side player, and provides it
 * as [currentWindowLayout] to [content], so what's inside lays out for the room it really has.
 * The fold and posture carry over from the window; the fold stays in window coordinates.
 */
@Composable
fun ProvidePaneLayout(content: @Composable () -> Unit) {
    val window = LocalWindowLayout.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxWidth = with(density) { constraints.maxWidth.toDp() }
        val maxHeight = with(density) { constraints.maxHeight.toDp() }
        val layout = remember(maxWidth, maxHeight, window) {
            windowLayoutOf(maxWidth, maxHeight, window?.hinge, window?.posture ?: Posture.Flat)
        }
        CompositionLocalProvider(LocalWindowLayout provides layout, content = content)
    }
}

/** The fold across this activity's window, if the device has one, kept up to date as it moves. */
@Composable
private fun rememberFold(): State<FoldingFeature?> {
    val activity = LocalContext.current.findActivity()
    return produceState<FoldingFeature?>(null, activity) {
        if (activity == null) return@produceState
        // A device without folds reports none; the tracker handles a missing window extension.
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            value = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
        }
    }
}

/** The fold as a [HingeSpan] and a [Posture]. A flat fold that doesn't split the window has no span. */
private fun foldGeometry(fold: FoldingFeature, density: Density): Pair<HingeSpan?, Posture> {
    val vertical = fold.orientation == FoldingFeature.Orientation.VERTICAL
    val posture = foldPosture(
        halfOpen = fold.state == FoldingFeature.State.HALF_OPENED,
        vertical = vertical,
    )
    val splits = fold.isSeparating || posture != Posture.Flat
    val hinge = if (!splits) null else with(density) {
        val b = fold.bounds
        if (vertical) HingeSpan(b.left.toDp(), b.right.toDp(), vertical = true)
        else HingeSpan(b.top.toDp(), b.bottom.toDp(), vertical = false)
    }
    return hinge to posture
}

/** Half open with the fold across (a laptop's hinge) is tabletop; half open with it upright is book. */
internal fun foldPosture(halfOpen: Boolean, vertical: Boolean): Posture = when {
    !halfOpen -> Posture.Flat
    vertical -> Posture.Book
    else -> Posture.Tabletop
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
