package `in`.melo.sharedui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The left and right inset every page's content sits at — the artist page's
 * edge, which every other page now shares, so a track row, a card or a
 * heading starts at the same place whichever page it is on.
 */
val PAGE_GUTTER = 16.dp

/** Whether artwork that isn't square is cropped to fill its box (Settings › Layout › Crop thumbnails). */
val LocalCropThumbnails = staticCompositionLocalOf { true }

/**
 * How a thumbnail fills its box: cropped to fill it, or, with Crop thumbnails
 * off, fitted inside it the way it always was.
 */
@Composable
fun thumbnailContentScale(): ContentScale =
    if (LocalCropThumbnails.current) {
        ContentScale.Crop
    } else {
        ContentScale.Fit
    }

/**
 * The inset the floating chrome sits at: the mini player, the tab bar and the
 * top bar's controls. The same as [PAGE_GUTTER], so the bars' edges line up
 * with the content scrolling beneath them rather than sitting just outside it.
 */
val BAR_GUTTER = PAGE_GUTTER

/** Where a divider under a track row starts: clear of the 52dp of artwork. */
val ROW_DIVIDER_INSET = PAGE_GUTTER + 68.dp

/**
 * A numbered row's track-number column, the number centred in it: room for
 * three digits. It sits between two page gutters — the row's own on the left,
 * a matching gap before the title on the right — so the number has the same
 * space either side of it, counted from the screen edge.
 */
val TRACK_NUMBER_WIDTH = 24.dp

/** Where a divider under a numbered row starts: at its title, past the number. */
val NUMBERED_ROW_DIVIDER_INSET = PAGE_GUTTER + TRACK_NUMBER_WIDTH + PAGE_GUTTER

/**
 * How wide the floating bars at the foot of the page — the tab bar and the mini
 * player above it — are ever allowed to get.
 *
 * Both are fixed rows of controls with a fixed amount to say, not content that
 * benefits from room, and a phone is the width they were spaced for. Run right
 * across a tablet the four tabs end up a hand apart with their labels marooned
 * in the middle of nothing, and the mini player puts its artwork and its buttons
 * at opposite ends of the screen with a lake of frosted glass between. Past this
 * they stop growing and centre themselves over the page instead.
 *
 * Set clear of the widest phone (448dp less the two [PAGE_GUTTER]s is 428dp), so
 * on a phone it does nothing and the bars still line up with the page's content.
 */
val FLOATING_BAR_MAX_WIDTH = 440.dp

/**
 * A track's thumbnail box at [height]: square for a song, 16:9 at the same
 * height for a music video — its picture's own shape,
 * rather than a still cropped into a square.
 */
fun Modifier.trackArtSize(height: Dp, isVideo: Boolean): Modifier =
    if (isVideo) size(width = height * (16f / 9f), height = height) else size(height)

/**
 * Width of a card in the compact carousels — home shelves, library shelves and
 * the artist page's releases alike.
 *
 * Sized so a phone-width row shows two cards whole with the edge of a third
 * showing: enough to say the row scrolls without a card being half a card.
 */
val SHELF_CARD_WIDTH = 150.dp

/** Share of the row a lead-shelf card takes, so the next one peeks in past it. */
private const val HERO_CARD_FRACTION = 0.70f

/**
 * How wide a lead-shelf card is ever allowed to get.
 *
 * The fraction alone is a phone measurement wearing a percent sign: 70% of a
 * tablet is a card the better part of a foot across, and a hero card is a
 * caption over some artwork rather than a canvas — blown up that far it stops
 * being the top of a feed and becomes a poster with a shelf hiding under it.
 *
 * Set just clear of what the widest phone asks for (0.70 of 448dp is 314dp), so
 * every phone keeps the width the fraction gives it and only a screen wider than
 * any phone is held back to it.
 */
private val HERO_CARD_MAX_WIDTH = 320.dp

/** A lead-shelf card's proportions: a touch taller than it is wide. */
const val HERO_CARD_RATIO = 0.92f

/**
 * How wide a lead-shelf card should be in a row [available] wide — the shared
 * answer for the real shelf and for the skeleton that stands in for it, which
 * have to agree to the pixel or the feed jumps when the data lands.
 *
 * Given the row's own width rather than the window's, so it is still right in
 * the narrower column a tablet leaves once the player has taken its pane.
 * Height follows from [HERO_CARD_RATIO], so the card keeps its shape at any
 * width.
 */
fun heroCardWidth(available: Dp): Dp = minOf(available * HERO_CARD_FRACTION, HERO_CARD_MAX_WIDTH)

/** Share of the row a page of tracks takes, so the next page peeks in past it. */
private const val TRACK_COLUMN_FRACTION = 0.88f

/**
 * How wide a sideways-paging column of track rows is ever allowed to get.
 *
 * Same trap [HERO_CARD_MAX_WIDTH] answers, and worse for a list: a track row is
 * artwork, a title and a subtitle, none of which have any use for more room. At
 * 88% of a tablet the row's contents stay their own size and the space all lands
 * between the title and the overflow button, so four songs eat the width of the
 * screen and read as a page half-filled rather than a shelf.
 *
 * 400dp clears what the widest phone asks for (0.88 of 448dp is 394dp), so every
 * phone keeps the width the fraction gives it and only a tablet is held back —
 * to a column near a phone's own width, which is the size these rows were drawn
 * at, with the next page showing beside it.
 */
private val TRACK_COLUMN_MAX_WIDTH = 400.dp

/**
 * How wide a column of track rows should be in a row [available] wide — shared
 * by Home's Recents, an artist's Top songs, and the skeletons that stand in for
 * them, which have to agree to the pixel or the page jumps when the data lands.
 */
fun trackColumnWidth(available: Dp): Dp =
    minOf(available * TRACK_COLUMN_FRACTION, TRACK_COLUMN_MAX_WIDTH)

/**
 * The gap between two columns of track rows.
 *
 * It is the same as the gutter, so the page before ends at the screen edge.
 * With a smaller gap, the menu dots of the page before show at the left edge.
 */
val TRACK_COLUMN_GAP = PAGE_GUTTER

/**
 * The padding of a sideways row of track columns [available] wide.
 *
 * The end padding lets the last column snap to the [gutter] the same as each
 * other column. Without it the row stops when the last column touches the end,
 * and the menu dots of the column before it show at the left edge.
 */
fun trackColumnPadding(available: Dp, gutter: Dp): PaddingValues =
    PaddingValues(start = gutter, end = maxOf(gutter, available - gutter - trackColumnWidth(available)))
