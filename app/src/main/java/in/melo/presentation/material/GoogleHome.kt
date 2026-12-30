/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.size.Size
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.HomeSpeedDialEntry
import `in`.melo.sharedui.components.longPressMenuClickable

/** The mixes, in Material's carousel: the covers at its ends narrow as they leave. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoogleMixes(
    entries: List<HomeSpeedDialEntry>,
    labels: Boolean,
    loading: Boolean,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        GoogleSectionHeader(stringResource(R.string.home_dial_mixes_title))
        when {
            loading -> Row(Modifier.padding(horizontal = GoogleTokens.Edge).height(MixHeight), horizontalArrangement = Arrangement.spacedBy(GoogleTokens.Gap)) {
                GoogleSkeleton(Modifier.weight(2f).fillMaxSize(), GoogleTokens.Large)
                GoogleSkeleton(Modifier.weight(1f).fillMaxSize(), GoogleTokens.Large)
            }
            entries.isEmpty() -> Text(
                stringResource(R.string.home_dial_mixes_empty), Modifier.padding(horizontal = GoogleTokens.Edge, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
            // A new deal starts from its first mix, and the carousel never holds a place past its end.
            else -> key(entries.size) {
                HorizontalMultiBrowseCarousel(
                    state = rememberCarouselState { entries.size },
                    preferredItemWidth = MixWidth,
                    modifier = Modifier.fillMaxWidth().height(MixHeight),
                    itemSpacing = GoogleTokens.Gap,
                    contentPadding = PaddingValues(horizontal = GoogleTokens.Edge),
                ) { index ->
                    val entry = entries.getOrNull(index) ?: return@HorizontalMultiBrowseCarousel
                    val info = carouselItemDrawInfo
                    Box(
                        Modifier.fillMaxSize().maskClip(GoogleTokens.Large).background(scheme.surfaceContainerHigh)
                            .longPressMenuClickable(onClick = { onOpen(entry) }, onLongClick = { onLongPress(entry) })
                            .semantics { contentDescription = listOf(entry.title, entry.item.subtitle).filter(String::isNotBlank).joinToString(", ") },
                    ) {
                        SmartImage(entry.artworkUrl, contentDescription = null, targetSize = MixArt, modifier = Modifier.fillMaxSize())
                        // The name follows the visible edge and goes as the cover narrows.
                        if (labels) Text(
                            entry.title,
                            Modifier.align(Alignment.BottomStart)
                                .graphicsLayer {
                                    val room = info.maxSize - info.minSize
                                    val open = if (room > 0f) (info.size - info.minSize) / room else 1f
                                    alpha = ((open - 0.6f) / 0.4f).coerceIn(0f, 1f)
                                    translationX = info.maskRect.left
                                }
                                .padding(12.dp).clip(GoogleTokens.Round).background(scheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The artists as one row, the first in an Expressive shape. */
@Composable
internal fun GoogleArtists(
    entries: List<HomeSpeedDialEntry>,
    pinnedIds: Set<String>,
    look: GoogleDialLook,
    onOpen: (HomeSpeedDialEntry) -> Unit,
    onLongPress: (HomeSpeedDialEntry) -> Unit,
    onMissingArtwork: (Music) -> Unit,
    onReorder: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        GoogleSectionHeader(stringResource(R.string.home_dial_artists_title), contentPadding = PaddingValues(start = GoogleTokens.Edge, end = 4.dp)) {
            if (onReorder != null) IconButton(onReorder) { Icon(MeloIcons.Sort, stringResource(R.string.reorder), tint = scheme.onSurfaceVariant) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = GoogleTokens.Edge), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(entries, key = { _, entry -> entry.item.id }) { index, entry ->
                LaunchedEffect(entry.item.id, entry.artworkUrl) { if (entry.artworkUrl.isNullOrBlank()) onMissingArtwork(entry.item) }
                val source = remember { MutableInteractionSource() }
                val shape = if (index == 0) googleCookieShape() else GoogleTokens.Round
                Column(
                    Modifier.width(88.dp)
                        .longPressMenuClickable(onClick = { onOpen(entry) }, onLongClick = { onLongPress(entry) }, interactionSource = source)
                        .semantics(mergeDescendants = true) { contentDescription = entry.title },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(88.dp)) {
                        SmartImage(entry.artworkUrl, contentDescription = null, shape = shape, targetSize = ArtistArt,
                            modifier = Modifier.fillMaxSize().clip(shape).background(scheme.surfaceContainerHigh).indication(source, ripple()))
                        if (look.pins && entry.item.id in pinnedIds) Box(
                            Modifier.align(Alignment.TopEnd).size(24.dp).clip(GoogleTokens.Round).background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) { Icon(MeloIcons.PushPin, contentDescription = null, Modifier.size(14.dp), scheme.onSurface) }
                    }
                    if (look.labels) Text(entry.title, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A pick made for the listener: its picture inside a tonal card, then what it is and its name. */
@Composable
internal fun GooglePickCard(
    image: Any?,
    eyebrow: String,
    title: String,
    subtitle: String,
    tone: GoogleTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val ink = tone.onContainer()
    Column(
        modifier
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress, interactionSource = source)
            .clip(GoogleTokens.Large).background(tone.container()).indication(source, ripple()).padding(12.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(GoogleTokens.Tile).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            if (image != null) SmartImage(image, contentDescription = null, targetSize = PickArt, modifier = Modifier.fillMaxSize())
            else Icon(MeloIcons.Palette, contentDescription = null, Modifier.size(40.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Two lines kept for the name, so the cards of a row are one height.
            Text(title, style = MaterialTheme.typography.titleMedium, color = ink, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Names on solid colour, two across on a phone: moods on Home, genres on Search. */
@Composable
internal fun <T> GoogleColourTiles(items: List<T>, name: @Composable (T) -> String, onClick: (T) -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 56.dp) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge)) {
        val columns = ((maxWidth + GoogleTokens.Gap) / (152.dp + GoogleTokens.Gap)).toInt().coerceIn(2, 6)
        Column(verticalArrangement = Arrangement.spacedBy(GoogleTokens.Gap)) {
            items.chunked(columns).forEachIndexed { row, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(GoogleTokens.Gap)) {
                    line.forEachIndexed { column, item ->
                        val tone = TileTones[(row * columns + column) % TileTones.size]
                        Box(
                            Modifier.weight(1f).heightIn(min = minHeight).clip(GoogleTokens.Tile).background(tone.container())
                                .clickable(role = Role.Button) { onClick(item) }.padding(16.dp),
                            contentAlignment = if (minHeight > 64.dp) Alignment.TopStart else Alignment.CenterStart,
                        ) { Text(name(item), style = MaterialTheme.typography.titleMedium, color = tone.onContainer(), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Liked songs as one card, with its own play button. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoogleLikedCard(count: String, onOpen: () -> Unit, onLongPress: () -> Unit, onPlay: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge).clip(GoogleTokens.Large).background(scheme.tertiaryContainer)
            .longPressMenuClickable(onClick = onOpen, onLongClick = onLongPress).padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MeloIcons.Favorite, contentDescription = null, tint = scheme.onTertiaryContainer)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.liked_title), style = MaterialTheme.typography.titleLarge, color = scheme.onTertiaryContainer)
            Text(count, style = MaterialTheme.typography.bodyMedium, color = scheme.onTertiaryContainer)
        }
        FilledIconButton(onPlay, modifier = Modifier.size(56.dp), shapes = IconButtonShapes(GoogleTokens.Tile, GoogleTokens.Cover)) {
            Icon(MeloIcons.PlayArrow, stringResource(R.string.liked_play))
        }
    }
}

/** A library item as a compact tile: its cover, its name and what it is. */
@Composable
internal fun GoogleCompactCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    cover: @Composable (Modifier) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongClick, interactionSource = source)
            .clip(GoogleTokens.Tile).background(scheme.surfaceContainerHigh).indication(source, ripple()).heightIn(min = GoogleTokens.RowMinHeight),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover(Modifier.size(GoogleTokens.RowMinHeight))
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The way to the For You sections' order, at the end of the feed. */
@Composable
internal fun GoogleCustomiseButton(label: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        FilledTonalButton(onClick, Modifier.heightIn(min = GoogleTokens.Target).semantics { contentDescription = description }) {
            Icon(MeloIcons.Tune, contentDescription = null, Modifier.padding(end = 8.dp).size(GoogleTokens.IconSmall))
            Text(label)
        }
    }
}

/** A row of cards on its way. */
@Composable
internal fun GoogleShelfSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = GoogleTokens.Edge), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GoogleSkeleton(Modifier.width(160.dp).height(24.dp), GoogleTokens.Round)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(3) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoogleSkeleton(Modifier.fillMaxWidth().aspectRatio(1f))
                    GoogleSkeleton(Modifier.fillMaxWidth(0.8f).height(12.dp), GoogleTokens.Round)
                }
            }
        }
    }
}

private val TileTones = listOf(GoogleTone.TERTIARY, GoogleTone.PRIMARY, GoogleTone.SECONDARY, GoogleTone.NEUTRAL)
private val MixHeight = 190.dp
private val MixWidth = 196.dp
private val MixArt = Size(600, 600)
private val ArtistArt = Size(280, 280)
private val PickArt = Size(640, 400)
