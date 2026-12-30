/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Every measurement a screen needs, named once.
 *
 * A screen should not write its own `dp`: when a row, a card or a heading takes its
 * sizes from here, it lines up with every other one in the app, and a change made
 * here moves all of them together.
 */
object MeloLayout {
    // A 4dp ladder. Gaps are always one of these.
    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space5 = 20.dp
    val Space6 = 24.dp
    val Space8 = 32.dp
    val Space12 = 48.dp

    /** The left and right inset of every page's content. */
    val PageGutter = Space4

    /**
     * The inset of the floating bars (mini player, tab bar, top bar controls). Equal to
     * [PageGutter] so the bars' edges line up with the content scrolling under them.
     */
    val BarGutter = PageGutter

    /** Gap between items in a shelf or grid. */
    val ItemGap = Space2

    // Adaptive sizes live in sharedUi (`in.melo.sharedui.adaptive`); these name them here too.

    /** The narrowest a page of a sideways track shelf gets before a wide window shows one more. */
    val ShelfPageMinWidth = `in`.melo.sharedui.adaptive.ShelfPageMinWidth

    /** The widest a run of reading text gets, such as lyrics. */
    val ReadingMaxWidth = `in`.melo.sharedui.adaptive.ReadingMaxWidth

    /** The widest a settings page's rows get. */
    val SettingsPageMaxWidth = `in`.melo.sharedui.adaptive.SettingsPageMaxWidth

    /** The widest a detail page's play row gets, gutters included. */
    val PlayRowMaxWidth = `in`.melo.sharedui.adaptive.PlayRowMaxWidth

    /** The most of the window's height a detail page's header picture or cover takes. */
    const val ArtMaxScreenShare = `in`.melo.sharedui.adaptive.ArtMaxScreenShare

    /** See `in.melo.sharedui.adaptive.columns`. */
    fun columns(available: Dp, minCell: Dp, gap: Dp, atLeast: Int = 1, atMost: Int = Int.MAX_VALUE): Int =
        `in`.melo.sharedui.adaptive.columns(available, minCell, gap, atLeast, atMost)

    /** See `in.melo.sharedui.adaptive.shelfPageWidth`. */
    fun shelfPageWidth(available: Dp, gap: Dp, peek: Dp): Dp =
        `in`.melo.sharedui.adaptive.shelfPageWidth(available, gap, peek)

    /** Gap above a section header, between one shelf and the next. */
    val SectionGap = Space8

    /** Between a Neo-Brutalism heading and what stands under it: the heading's own height holds most of the gap. */
    val BrutalHeadingGap = 2.dp

    /** Between a shelf's heading and its items. */
    val ShelfHeadingGap: Dp get() = if (MeloDesign.brutal) BrutalHeadingGap else 12.dp

    /** Gap between a section header and its content. */
    val HeaderGap = Space2

    /** Space between the status bar and a page's large title. */
    val LargeTitleTop = Space2

    // Corners. Artwork stays sharp-ish; the larger the surface, the rounder it gets.
    // In the Material design each corner is the nearest step of Material's shape scale
    // (see [MaterialShapeScale]), so every surface takes the theme's shapes.
    val CornerTiny: Dp get() = pick(4.dp, MaterialShapeScale.ExtraSmall)
    val CornerSmall: Dp get() = pick(6.dp, MaterialShapeScale.Medium)
    val CornerArtwork: Dp get() = pick(8.dp, MaterialShapeScale.Medium)
    val CornerControl: Dp get() = pick(10.dp, MaterialShapeScale.Medium)
    val CornerCard: Dp get() = pick(12.dp, MaterialShapeScale.LargeIncreased)
    val CornerRow: Dp get() = pick(14.dp, MaterialShapeScale.Large)
    val CornerTile: Dp get() = pick(16.dp, MaterialShapeScale.Large)
    val CornerGroup: Dp get() = pick(18.dp, MaterialShapeScale.Large)
    val CornerPanel: Dp get() = pick(20.dp, MaterialShapeScale.LargeIncreased)
    val CornerDock: Dp get() = pick(22.dp, MaterialShapeScale.ExtraLarge)
    val CornerPopup: Dp get() = pick(24.dp, MaterialShapeScale.ExtraLarge)
    val CornerMenu: Dp get() = pick(26.dp, MaterialShapeScale.Large)
    val CornerSheet: Dp get() = pick(28.dp, MaterialShapeScale.ExtraLarge)

    private fun pick(melo: Dp, material: Dp): Dp = when {
        MeloDesign.material -> material
        MeloDesign.brutal -> BrutalTokens.snap(melo)
        else -> melo
    }

    private class ShapeSet(
        val smallArtwork: RoundedCornerShape, val artwork: RoundedCornerShape, val card: RoundedCornerShape,
        val panel: RoundedCornerShape, val sheet: RoundedCornerShape,
    )

    private val meloShapes = ShapeSet(
        smallArtwork = RoundedCornerShape(6.dp), artwork = RoundedCornerShape(8.dp),
        card = RoundedCornerShape(12.dp), panel = RoundedCornerShape(20.dp),
        sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    )

    private val materialShapes = ShapeSet(
        smallArtwork = RoundedCornerShape(MaterialShapeScale.Medium),
        artwork = RoundedCornerShape(MaterialShapeScale.Large),
        card = RoundedCornerShape(MaterialShapeScale.LargeIncreased),
        panel = RoundedCornerShape(MaterialShapeScale.LargeIncreased),
        sheet = RoundedCornerShape(topStart = MaterialShapeScale.ExtraLarge, topEnd = MaterialShapeScale.ExtraLarge),
    )

    private val brutalShapes = ShapeSet(
        smallArtwork = RoundedCornerShape(BrutalTokens.Corner),
        artwork = RoundedCornerShape(BrutalTokens.Corner),
        card = RoundedCornerShape(BrutalTokens.Corner),
        panel = RoundedCornerShape(BrutalTokens.Corner),
        sheet = RoundedCornerShape(topStart = BrutalTokens.Corner, topEnd = BrutalTokens.Corner),
    )

    private val shapes: ShapeSet get() = when {
        MeloDesign.material -> materialShapes
        MeloDesign.brutal -> brutalShapes
        else -> meloShapes
    }

    val SmallArtworkShape: RoundedCornerShape get() = shapes.smallArtwork
    val ArtworkShape: RoundedCornerShape get() = shapes.artwork
    val CardShape: RoundedCornerShape get() = shapes.card
    val PanelShape: RoundedCornerShape get() = shapes.panel
    val SheetShape: RoundedCornerShape get() = shapes.sheet
    /** Fully round ends, or the square block Neo-Brutalism draws in their place. */
    val PillShape: RoundedCornerShape get() = if (MeloDesign.brutal) BrutalBlock else Pill
    private val Pill = RoundedCornerShape(percent = 50)
    private val BrutalBlock = RoundedCornerShape(0.dp)
    val ArtistShape = CircleShape

    /** Touch targets. Never smaller than [ControlSize], whatever the glyph inside. */
    val ButtonLarge = 56.dp
    val ButtonMedium = 48.dp
    val ControlSize = 48.dp
    val ControlVisual = 40.dp

    // Artwork sizes.
    val ArtTiny = 40.dp
    val ArtCompact = 48.dp
    val ArtList = 56.dp
    val ArtHero = 64.dp

    /** A song row's height: [ArtList] plus [Space2] above and below. */
    val RowMinHeight = 72.dp

    /** Gap between a row's artwork and its text. */
    val RowArtGap = Space3

    /** Where a divider under an artwork row starts: at the row's text, clear of the artwork. */
    val RowDividerInset = PageGutter + ArtList + RowArtGap

    /**
     * A card's width in a sideways shelf: a phone shows two whole cards and the edge of
     * a third, which is how a row says it scrolls without showing half a card.
     */
    val ShelfCardWidth = 150.dp

    /** Smallest card in a library grid; the grid fits as many as this allows. */
    val GridCardMinWidth = 140.dp

    /**
     * How wide the floating bars ever get. Clear of the widest phone, so on a phone it
     * does nothing; on a tablet the bars stop growing and centre instead of stretching.
     */
    val FloatingBarMaxWidth = `in`.melo.sharedui.components.FLOATING_BAR_MAX_WIDTH

    /** Thickness of hairlines: dividers and the artwork outline. */
    val Hairline = 0.5.dp

    val IconSmall = 16.dp
    val IconMedium = 20.dp
    val IconDefault = 24.dp
    val IconLarge = 32.dp
}

/**
 * The hairline round a piece of artwork (see [artworkOutline]), so a cover the same
 * colour as the page still reads as a square. Use with the artwork's own [shape].
 */
@Composable
fun Modifier.artworkOutline(shape: Shape = MeloLayout.ArtworkShape, width: Dp = 1.dp): Modifier =
    // Neo-Brutalism frames every cover in the ink border.
    if (isBrutalDesign()) border(BrutalTokens.Border, brutalInk(), shape)
    // Google draws covers without a frame.
    else if (isMaterialDesign()) this
    else border(width, MaterialTheme.colorScheme.artworkOutline, shape)
