/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.HomeSpeedDialEntry
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.brutalShadow

/** Between a heading and what stands under it: the heading's own height already holds most of the gap. */
val BrutalHeadingGap: Dp = `in`.melo.ui.theme.MeloLayout.BrutalHeadingGap

/** Between one section of a page and the next, whose heading brings more. */
val BrutalSectionGap: Dp = 14.dp

private val PosterWidth = 236.dp
private val PosterCover = 150.dp
private val PosterFoot = 44.dp

/** The mixes as posters: the cover above, its name as wide as the poster under it. */
@Composable
internal fun BrutalMixes(
    entries: List<HomeSpeedDialEntry>,
    labels: Boolean,
    loading: Boolean,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(BrutalHeadingGap)) {
        BrutalHeading(stringResource(R.string.home_dial_mixes_title))
        if (!loading && entries.isEmpty()) {
            Text(
                stringResource(R.string.home_dial_mixes_empty), Modifier.padding(horizontal = Brutal.Edge, vertical = 8.dp),
                style = MaterialTheme.typography.bodyLarge, color = Brutal.second,
            )
            return@Column
        }
        LazyRow(
            contentPadding = PaddingValues(start = Brutal.Edge, end = Brutal.Edge + BrutalTokens.Shadow, bottom = BrutalTokens.Shadow),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (loading) items(2) {
                RuledBlock(Modifier.width(PosterWidth)) {
                    BrutalSkeleton(Modifier.fillMaxWidth().height(PosterCover))
                    Box(Modifier.fillMaxWidth().height(PosterFoot).background(Brutal.cell))
                }
            } else itemsIndexed(entries, key = { _, entry -> entry.item.id }) { _, entry ->
                Pressed(
                    { onOpen(entry) }, { onLongPress(entry) },
                    listOf(entry.title, entry.item.subtitle).filter(String::isNotBlank).joinToString(", "),
                    Modifier.width(PosterWidth).brutalShadow(BrutalTokens.shape(0.dp), Brutal.shadow, BrutalTokens.Shadow).framed(),
                ) {
                    Column(Modifier.padding(BrutalTokens.Border)) {
                        BrutalCover(entry.artworkUrl, Modifier.fillMaxWidth().height(if (labels) PosterCover else PosterCover + PosterFoot), size = PosterWidth)
                        if (labels) Row(
                            Modifier.fillMaxWidth().heightIn(min = PosterFoot).height(IntrinsicSize.Min).ruleAbove().padding(top = BrutalTokens.Border),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f).padding(horizontal = 10.dp)) { StretchText(entry.title, BrutalNames.Large, Modifier.fillMaxWidth()) }
                            // The poster plays its mix; the yellow says so.
                            if (entry.recommendation != null) Box(
                                Modifier.width(44.dp).fillMaxHeight().ruleBefore(Brutal.ink).padding(start = BrutalTokens.Border).background(BrutalPalette.Yellow),
                                contentAlignment = Alignment.Center,
                            ) { Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(24.dp), BrutalPalette.Ink) }
                        }
                    }
                }
            }
        }
    }
}

/** Something pressed or held as a whole, inverting while it is, read out as [description]. */
@Composable
private fun Pressed(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    description: String,
    modifier: Modifier = Modifier,
    fill: BrutalFill = BrutalFill.CELL,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val pair = if (held) fill.pressed() else fill.colors()
    Box(
        Modifier.longPressMenuClickable(onClick, onLongClick, interactionSource = source).then(modifier).background(pair.ground)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides pair.content,
            LocalBrutalFill provides if (held) BrutalFill.CHOSEN else fill,
        ) { content() }
    }
}

private val ArtistSize = 86.dp

/** The artists: the only round pictures there are. */
@Composable
internal fun BrutalArtists(
    entries: List<HomeSpeedDialEntry>,
    pinnedIds: Set<String>,
    look: BrutalDialLook,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
    onMissingArtwork: (Music) -> Unit,
    onReorder: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(BrutalHeadingGap)) {
        BrutalHeading(stringResource(R.string.home_dial_artists_title)) {
            if (onReorder != null) BrutalKeys { BrutalIconKey(MeloIcons.Sort, stringResource(R.string.reorder), onReorder, size = 44.dp) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = Brutal.Edge), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(entries, key = { _, entry -> entry.item.id }) { _, entry ->
                LaunchedEffect(entry.item.id, entry.artworkUrl) { if (entry.artworkUrl.isNullOrBlank()) onMissingArtwork(entry.item) }
                BrutalArtistCell(
                    entry.title, entry.artworkUrl, ArtistSize, look.labels, { onOpen(entry) }, { onLongPress(entry) },
                    pinned = look.pins && entry.item.id in pinnedIds,
                )
            }
        }
    }
}

/** An artist in a row of them: a ringed picture and a name. The ring thickens while it is held. */
@Composable
internal fun BrutalArtistCell(
    name: String, image: Any?, size: Dp, label: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier, pinned: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    Column(
        modifier.width(size).longPressMenuClickable(onClick, onLongClick, interactionSource = source)
            .semantics(mergeDescendants = true) { contentDescription = name },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(size)) {
            BrutalCover(
                image, Modifier.fillMaxSize().border(if (held) BrutalTokens.Heavy * 2 else BrutalTokens.Border, Brutal.ink, CircleShape),
                MeloIcons.Person, size = size, circle = true, iconSize = 30.dp,
            )
            if (pinned) PinMark(Modifier.align(Alignment.TopEnd).framed())
        }
        if (label) Text(
            name, style = MaterialTheme.typography.titleSmall, color = Brutal.ink, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One pick made for the listener, as wide as the page less a glimpse of the next. */
class BrutalPick(
    val key: Any, val image: Any?, val eyebrow: String, val title: String, val subtitle: String,
    val icon: ImageVector = MeloIcons.MusicNote,
    /** A mood has no picture: its own colour stands there. */
    val colour: Color? = null,
    val onClick: () -> Unit, val onLongClick: (() -> Unit)? = null,
)

@Composable
internal fun BrutalPicks(picks: List<BrutalPick>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val glimpse = if (picks.size > 1) 26.dp else 0.dp
        val width = minOf(maxWidth - Brutal.Edge * 2 - glimpse, 420.dp)
        val state = rememberLazyListState()
        LazyRow(
            state = state, flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(start = Brutal.Edge, end = Brutal.Edge, bottom = BrutalTokens.Shadow),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(picks, key = { _, pick -> pick.key }) { _, pick ->
                Pressed(
                    pick.onClick, pick.onLongClick, listOf(pick.eyebrow, pick.title, pick.subtitle).filter(String::isNotBlank).joinToString(", "),
                    Modifier.width(width).brutalShadow(BrutalTokens.shape(0.dp), Brutal.shadow, BrutalTokens.Shadow).framed(),
                ) {
                    Row(Modifier.padding(BrutalTokens.Border).heightIn(min = 116.dp).height(IntrinsicSize.Min)) {
                        val picture = Modifier.width(116.dp).fillMaxHeight().ruleAfter().padding(end = BrutalTokens.Border)
                        if (pick.colour != null) Box(picture.background(pick.colour), contentAlignment = Alignment.Center) {
                            Icon(pick.icon, contentDescription = null, Modifier.size(40.dp), BrutalPalette.Ink)
                        } else Box(picture) { BrutalCover(pick.image, Modifier.fillMaxSize(), pick.icon, size = 116.dp) }
                        Column(Modifier.weight(1f).padding(10.dp)) {
                            BrutalSticker(pick.eyebrow, Modifier.padding(vertical = 2.dp))
                            StretchText(pick.title, BrutalNames.Small, Modifier.fillMaxWidth().padding(top = 6.dp), twoLines = true)
                            if (pick.subtitle.isNotBlank()) Text(
                                pick.subtitle, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The colours words stand on, in the order that keeps neighbours apart. */
internal val BrutalWordColours = listOf(BrutalPalette.Coral, BrutalPalette.Sky, BrutalPalette.Lime, BrutalPalette.Lilac)

/** The colour of the word at [row], [column], so that no two that touch are the same. */
internal fun wordColour(row: Int, column: Int): Color = BrutalWordColours[(row * 2 + column + row / 2) % BrutalWordColours.size]

/** Words on solid colour in one ruled block: moods on Home, genres on Search. What is left over in the last row shares it. */
@Composable
internal fun <T> BrutalWords(items: List<T>, name: @Composable (T) -> String, onClick: (T) -> Unit, modifier: Modifier = Modifier, height: Dp = 62.dp) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = Brutal.Edge)) {
        val columns = (maxWidth / 150.dp).toInt().coerceIn(2, 5)
        RuledBlock(Modifier.fillMaxWidth()) {
            items.chunked(columns).forEachIndexed { row, line ->
                RuledRow(Modifier.fillMaxWidth().heightIn(min = height).height(IntrinsicSize.Min)) {
                    line.forEachIndexed { column, item ->
                        val source = remember { MutableInteractionSource() }
                        val held by source.collectIsPressedAsState()
                        val colour = wordColour(row, column)
                        Box(
                            Modifier.weight(1f).fillMaxHeight().background(if (held) BrutalPalette.Ink else colour)
                                .longPressMenuClickable({ onClick(item) }, null, interactionSource = source).padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { StretchText(name(item), BrutalNames.Small, Modifier.fillMaxWidth(), if (held) colour else BrutalPalette.Ink) }
                    }
                }
            }
        }
    }
}

/** Liked songs as one line: open it, or play it from its end. */
@Composable
internal fun BrutalLikedLine(count: String, onOpen: () -> Unit, onLongPress: () -> Unit, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    RuledBlock(modifier.fillMaxWidth().padding(horizontal = Brutal.Edge)) {
        RuledRow(Modifier.fillMaxWidth().heightIn(min = 60.dp).height(IntrinsicSize.Min)) {
            BrutalCell(Modifier.weight(1f).fillMaxHeight(), onClick = onOpen, onLongClick = onLongPress, alignment = Alignment.CenterStart) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) { Icon(MeloIcons.Favorite, contentDescription = null, Modifier.size(26.dp)) }
                    Column(Modifier.weight(1f).padding(end = 10.dp, top = 6.dp, bottom = 6.dp)) {
                        StretchText(stringResource(R.string.liked_title), BrutalNames.Header, Modifier.fillMaxWidth())
                        Text(count, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1)
                    }
                }
            }
            BrutalCell(Modifier.width(60.dp).fillMaxHeight(), BrutalFill.PLAY, onPlay, description = stringResource(R.string.liked_play)) {
                Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(28.dp))
            }
        }
    }
}

/** One card of a [BrutalShelf] or a [BrutalCardGrid]. */
class BrutalCard(
    val key: Any, val title: String, val subtitle: String, val image: Any?,
    /** An artist's picture. */
    val round: Boolean = false,
    val icon: ImageVector = if (round) MeloIcons.Person else MeloIcons.MusicNote,
    /** Stands over the picture: a download mark, or where it comes from. */
    val overlay: (@Composable BoxScope.() -> Unit)? = null,
    val onClick: () -> Unit, val onLongClick: (() -> Unit)? = null,
)

val BrutalCardWidth: Dp = 128.dp

/** A joined shelf: covers side by side with a line between them, running off the page. */
@Composable
internal fun BrutalShelf(cards: List<BrutalCard>, modifier: Modifier = Modifier, width: Dp = BrutalCardWidth) {
    // Artists by themselves need no cells: their pictures are round.
    if (cards.all { it.round }) {
        LazyRow(modifier, contentPadding = PaddingValues(horizontal = Brutal.Edge), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(cards, key = { _, card -> card.key }) { _, card ->
                BrutalArtistCell(card.title, card.image, ArtistSize + 10.dp, true, card.onClick, card.onLongClick)
            }
        }
        return
    }
    LazyRow(modifier, contentPadding = PaddingValues(horizontal = Brutal.Edge)) {
        itemsIndexed(cards, key = { _, card -> card.key }) { index, card ->
            val line = BrutalTokens.Border
            Box(
                Modifier.width(width + line + if (index == 0) line else 0.dp).background(Brutal.ink)
                    .padding(start = if (index == 0) line else 0.dp, top = line, end = line, bottom = line),
            ) { BrutalCardCell(card, Modifier.fillMaxWidth(), width) }
        }
    }
}

/** Cards in a ruled grid, as many across as fit, each at least [minWidth] wide. */
@Composable
internal fun BrutalCardGrid(cards: List<BrutalCard>, modifier: Modifier = Modifier, minWidth: Dp = 150.dp) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = Brutal.Edge)) {
        val columns = (maxWidth / minWidth).toInt().coerceIn(2, 8)
        val width = maxWidth / columns
        RuledBlock(Modifier.fillMaxWidth()) {
            cards.chunked(columns).forEach { line ->
                RuledRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    line.forEach { BrutalCardCell(it, Modifier.weight(1f).fillMaxHeight(), width) }
                    // The place left over is hatched: there is nothing there to press.
                    if (line.size < columns) Box(Modifier.weight((columns - line.size).toFloat()).fillMaxHeight().hatched())
                }
            }
        }
    }
}

/** A cover over its name and one line about it. */
@Composable
internal fun BrutalCardCell(card: BrutalCard, modifier: Modifier, width: Dp) {
    Pressed(card.onClick, card.onLongClick, listOf(card.title, card.subtitle).filter(String::isNotBlank).joinToString(", "), modifier) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                BrutalCover(
                    card.image, if (card.round) Modifier.fillMaxSize().padding(8.dp).border(BrutalTokens.Border, Brutal.ink, CircleShape) else Modifier.fillMaxSize(),
                    card.icon, size = width, circle = card.round, iconSize = 36.dp,
                )
                card.overlay?.invoke(this)
            }
            Column(Modifier.fillMaxWidth().ruleAbove().padding(start = 8.dp, end = 8.dp, top = 6.dp + BrutalTokens.Border, bottom = 6.dp)) {
                Text(card.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Kept when it is empty, so the cards of a shelf are one height.
                Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A card by itself: a framed cover over its name. [picture] draws the cover and whatever stands on it. */
@Composable
internal fun BrutalLooseCard(
    title: String, subtitle: String?, round: Boolean, titleLines: Int, onClick: () -> Unit, onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier, picture: @Composable BoxScope.() -> Unit,
) {
    Pressed(onClick, onLongClick, listOf(title, subtitle.orEmpty()).filter(String::isNotBlank).joinToString(", "), modifier.framed()) {
        Column(Modifier.padding(BrutalTokens.Border)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f)
                    .then(if (round) Modifier.padding(8.dp).border(BrutalTokens.Border, Brutal.ink, CircleShape).clip(CircleShape) else Modifier.clipToBounds()),
                contentAlignment = Alignment.Center, content = picture,
            )
            Column(Modifier.fillMaxWidth().ruleAbove().padding(start = 8.dp, end = 8.dp, top = 6.dp + BrutalTokens.Border, bottom = 6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, minLines = titleLines, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
                Text(subtitle.orEmpty(), style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A cover and a name in a low cell, two or more across: pins, and a shelf set to small tiles. */
@Composable
internal fun BrutalPairs(cards: List<BrutalCard>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = Brutal.Edge)) {
        val columns = (maxWidth / 156.dp).toInt().coerceIn(2, 5)
        RuledBlock(Modifier.fillMaxWidth()) {
            cards.chunked(columns).forEach { line ->
                RuledRow(Modifier.fillMaxWidth().heightIn(min = 56.dp).height(IntrinsicSize.Min)) {
                    line.forEach { card ->
                        Pressed(
                            card.onClick, card.onLongClick, listOf(card.title, card.subtitle).filter(String::isNotBlank).joinToString(", "),
                            Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(56.dp).fillMaxHeight().ruleAfter().padding(end = BrutalTokens.Border), contentAlignment = Alignment.Center) {
                                    BrutalCover(
                                        card.image, if (card.round) Modifier.size(46.dp).border(BrutalTokens.Border, Brutal.ink, CircleShape) else Modifier.fillMaxSize(),
                                        card.icon, size = 56.dp, circle = card.round,
                                    )
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 9.dp, vertical = 6.dp)) {
                                    Text(card.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (card.subtitle.isNotBlank()) Text(
                                        card.subtitle, style = MaterialTheme.typography.bodySmall, color = LocalBrutalFill.current.second(),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A shelf on its way, in the shape of the one it will be. */
@Composable
internal fun BrutalShelfSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = Brutal.Edge), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BrutalSkeleton(Modifier.size(170.dp, 24.dp))
        RuledRow(Modifier.fillMaxWidth().background(Brutal.ink).padding(BrutalTokens.Border)) {
            repeat(3) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BrutalTokens.Border)) {
                    BrutalSkeleton(Modifier.fillMaxWidth().aspectRatio(1f))
                    Box(Modifier.fillMaxWidth().height(46.dp).background(Brutal.cell))
                }
            }
        }
    }
}

/** What stays of a tab's band once its page has scrolled: the colour behind the clock, and the line under it. */
@Composable
internal fun BrutalStatusStrip(accent: Color?, scrolled: () -> Boolean, modifier: Modifier = Modifier) {
    val pair = brutalBand(accent)
    Box(
        modifier.fillMaxWidth().background(pair.ground)
            .then(if (scrolled()) Modifier.ruleBelow(BrutalTokens.Heavy).padding(bottom = BrutalTokens.Heavy) else Modifier).bandInsets(),
    )
}
