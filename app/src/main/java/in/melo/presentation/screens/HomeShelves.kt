/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.runtime.getValue
import `in`.melo.sharedui.components.longPressMenuClickable
import `in`.melo.presentation.icons.MeloIcons
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import `in`.melo.ui.theme.GoogleSansRounded
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.preferences.ShelfStyle
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SmartImageListTargetSize
import `in`.melo.presentation.viewmodel.PlayerViewModel
import coil.size.Size

/** Decode size for 152dp carousel covers (~xxhdpi). */
private val ShelfCarouselArtSize = Size(320, 320)
/** Decode size for 212dp large covers. */
private val ShelfLargeArtSize = Size(448, 448)

@Composable
private fun Cover(
    item: Music,
    ui: PlayerViewModel,
    placeholder: Color,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier,
    targetSize: Size = ShelfCarouselArtSize,
) {
    Box(modifier.clip(shape).background(placeholder), contentAlignment = Alignment.Center) {
        if (item.id == ui.likedSongs.id) Icon(MeloIcons.Favorite, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        else if (item.imageUrl == null) Icon(MeloIcons.MusicNote, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        else SmartImage(
            model = item.imageUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            shape = shape,
            targetSize = targetSize,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CardTexts(item: Music, centered: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(
            item.title, Modifier.fillMaxWidth(),
            fontFamily = GoogleSansRounded, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
        Text(
            item.subtitle.ifBlank { item.kind.label }, Modifier.fillMaxWidth().padding(top = MeloLayout.Space1),
            fontFamily = GoogleSansRounded, fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
    }
}

/** Artwork and metadata sit directly on the page, with no tinted card background. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ShelfCoverCard(
    item: Music,
    ui: PlayerViewModel,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    artSize: Size = ShelfCarouselArtSize,
) {
    val round = item.kind == MusicKind.Artist
    val shape = if (round) MeloLayout.ArtistShape else MeloLayout.ArtworkShape
    `in`.melo.presentation.components.MeloShelfCard(
        title = item.title,
        subtitle = item.subtitle.ifBlank { item.kind.label },
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = shape,
        centered = round,
    ) {
        Cover(item, ui, MaterialTheme.colorScheme.surfaceContainerHighest, shape, Modifier.fillMaxSize(), artSize)
    }
}

/** A quiet row with a small cover, title, and supporting metadata. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ShelfListRow(item: Music, ui: PlayerViewModel, onClick: () -> Unit, onLongClick: () -> Unit) {
    val shape = MeloLayout.ArtworkShape
    Box(Modifier.fillMaxWidth().padding(horizontal = MeloLayout.PageGutter).clip(shape).longPressMenuClickable(onClick = onClick, onLongClick = onLongClick)) {
        Row(Modifier.padding(MeloLayout.Space2), verticalAlignment = Alignment.CenterVertically) {
            Cover(
                item, ui, MaterialTheme.colorScheme.surfaceContainerHighest,
                if (item.kind == MusicKind.Artist) CircleShape else MeloLayout.ArtworkShape,
                Modifier.size(58.dp),
                SmartImageListTargetSize,
            )
            CardTexts(item, false, Modifier.weight(1f).padding(horizontal = MeloLayout.Space4))
        }
    }
}

/** [items] as the cards of a Neo-Brutalism shelf. Liked songs have a heart where others have a cover. */
@Composable
internal fun brutalCards(
    items: List<Music>, ui: PlayerViewModel, onClick: (Music) -> Unit, onLongClick: (Music) -> Unit,
): List<`in`.melo.presentation.brutal.BrutalCard> {
    val liked = ui.likedSongs.id
    val click by androidx.compose.runtime.rememberUpdatedState(onClick)
    val hold by androidx.compose.runtime.rememberUpdatedState(onLongClick)
    return androidx.compose.runtime.remember(items, liked) {
        items.map { item ->
            val round = item.kind == MusicKind.Artist
            `in`.melo.presentation.brutal.BrutalCard(
                item.id, item.title, item.subtitle.ifBlank { item.kind.label }, if (item.id == liked) null else item.imageUrl ?: item.artwork.takeIf { it != 0 }, round,
                icon = if (item.id == liked) MeloIcons.Favorite else if (round) MeloIcons.Person else MeloIcons.MusicNote,
                onClick = { click(item) }, onLongClick = { hold(item) },
            )
        }
    }
}

/** The narrowest a pill or grid card gets before a wide screen fits another to the row. */
internal val PillMinWidth = 170.dp

/** Lays out a shelf's items in the chosen [style]. Pills are drawn by the caller. */
@Composable
internal fun ShelfItems(
    items: List<Music>,
    style: ShelfStyle,
    ui: PlayerViewModel,
    onClick: (Music) -> Unit,
    onLongClick: (Music) -> Unit,
    pill: @Composable (Music, Modifier) -> Unit,
) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        when (style) {
            ShelfStyle.CAROUSEL, ShelfStyle.LARGE -> `in`.melo.presentation.brutal.BrutalShelf(
                brutalCards(items, ui, onClick, onLongClick), width = if (style == ShelfStyle.LARGE) 196.dp else `in`.melo.presentation.brutal.BrutalCardWidth,
            )
            ShelfStyle.GRID -> `in`.melo.presentation.brutal.BrutalCardGrid(brutalCards(items, ui, onClick, onLongClick))
            ShelfStyle.LIST -> CompactTrackShelf(items, onClick, onLongClick)
            else -> `in`.melo.presentation.brutal.BrutalPairs(brutalCards(items, ui, onClick, onLongClick))
        }
        return
    }
    when (style) {
        ShelfStyle.CAROUSEL, ShelfStyle.LARGE -> {
            val large = style == ShelfStyle.LARGE
            val width: Dp = if (large) 212.dp else 152.dp
            val artSize = if (large) ShelfLargeArtSize else ShelfCarouselArtSize
            LazyRow(contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(items, key = Music::id, contentType = { it.kind }) { item ->
                    ShelfCoverCard(item, ui, Modifier.width(width), { onClick(item) }, { onLongClick(item) }, artSize)
                }
            }
        }
        // Two across on a phone; a wide screen fits more rather than blowing the covers up.
        ShelfStyle.GRID -> `in`.melo.sharedui.adaptive.AdaptiveGrid(
            items, minCell = PillMinWidth, gap = 16.dp, rowGap = 16.dp, atLeast = 2,
            modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
        ) { item, cellModifier ->
            ShelfCoverCard(item, ui, cellModifier, { onClick(item) }, { onLongClick(item) }, ShelfCarouselArtSize)
        }
        ShelfStyle.LIST -> CompactTrackShelf(items, onClick, onLongClick)
        else -> `in`.melo.sharedui.adaptive.AdaptiveGrid(
            items, minCell = PillMinWidth, gap = 8.dp, rowGap = 8.dp, atLeast = 2,
            modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
        ) { item, cellModifier -> pill(item, cellModifier) }
    }
}
