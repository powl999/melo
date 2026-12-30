/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.size.Size
import `in`.melo.R
import `in`.melo.ui.theme.MeloStatusBarStyle
import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.scoped.rememberBatchAnimatedColorScheme
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.GlassCircleButton
import `in`.melo.presentation.screens.PlayRowSearch
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.presentation.viewmodel.ColorSchemePair
import `in`.melo.sharedui.adaptive.currentWindowLayout
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.generateColorSchemeFromSeed
import `in`.melo.sharedui.adaptive.readableWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val coverSchemes = LruCache<Int, ColorSchemePair>(48)

/** The colours of a page opened from a cover: Material's own scheme for [seed], or the app's while there is none. */
@Composable
internal fun googleCoverScheme(seed: Color?, dark: Boolean): ColorScheme {
    val app = MaterialTheme.colorScheme
    val key = seed?.toArgb()
    var made by remember(key) { mutableStateOf(key?.let(coverSchemes::get)) }
    LaunchedEffect(key) {
        if (key == null || made != null) return@LaunchedEffect
        val pair = withContext(Dispatchers.Default) { generateColorSchemeFromSeed(Color(key)) }
        coverSchemes.put(key, pair)
        made = pair
    }
    val target = made?.let { if (dark) it.dark else it.light } ?: app
    return if (LocalReducedMotion.current) target else rememberBatchAnimatedColorScheme(target)
}

/**
 * A page about one thing: its picture and name, then its list. The bar stays put and takes the
 * name once the header has gone under it. With [photo] the header runs up under the bar, whose
 * buttons then sit on solid circles.
 */
@Composable
internal fun GoogleDetailPage(
    title: String,
    listState: LazyListState,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    photo: Boolean = false,
    /** How bright the picture's top is, for the clock over it; null until it has been read. */
    photoLuminance: Float? = null,
    actions: @Composable RowScope.() -> Unit = {},
    labels: `in`.melo.presentation.components.ScrollLabels? = null,
    perRow: Int = 1,
    header: @Composable () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + BarHeight
    val barPx = with(LocalDensity.current) { bar.toPx() }
    // The list counts from the bar's foot, or from the top of the screen where a photo is under the bar.
    val foldAt = if (photo) barPx else 0f
    val folded by remember(listState, foldAt) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.offset + it.size <= foldAt } == true
        }
    }
    Box(modifier.fillMaxSize().background(colors.surface)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = if (photo) 0.dp else bar,
                bottom = bottomPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            item(key = "detail_header", contentType = "detail_header") { header() }
            content()
        }
        ListScrollBar(listState, labels, bar, bottomPadding, perRow = perRow)
        val scrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
        val clear = photo && !folded
        val fill by animateColorAsState(
            when {
                clear -> colors.surfaceContainer.copy(alpha = 0f)
                scrolled -> colors.surfaceContainer
                else -> colors.surface
            },
            googleEffectsSpec(), label = "detailBar",
        )
        val named by animateFloatAsState(if (folded) 1f else 0f, googleEffectsSpec(), label = "detailName")
        val pageLight = colors.surface.luminance() > 0.5f
        MeloStatusBarStyle(color = colors.surface, useDarkIcons = if (clear && photoLuminance != null) photoLuminance > 0.4f else pageLight)
        CompositionLocalProvider(LocalInGoogleBar provides !clear, LocalContentColor provides colors.onSurface) {
            Row(
                Modifier.fillMaxWidth().background(fill).windowInsetsPadding(WindowInsets.statusBars).height(BarHeight).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(MeloIcons.ArrowBack, stringResource(R.string.common_back), onBack)
                Text(
                    title,
                    Modifier.weight(1f).padding(horizontal = 8.dp).graphicsLayer { alpha = named }
                        .then(if (folded) Modifier else Modifier.clearAndSetSemantics {}),
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                actions()
            }
        }
    }
}

/** The head of an album, playlist, show or book: its cover and its name together on one card. */
@Composable
internal fun GoogleCoverHeader(image: Any?, title: String, subtitle: String, meta: String) {
    val window = currentWindowLayout
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)
            .clip(GoogleTokens.Large).background(colors.surfaceContainer).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val size = minOf(window.width * 0.36f, window.height * 0.4f, 200.dp).coerceAtLeast(112.dp)
        SmartImage(image, contentDescription = null, shape = GoogleTokens.Group, targetSize = CoverArt, modifier = Modifier.size(size))
        Column(Modifier.weight(1f)) {
            Text(
                title, headingModifier, style = if (title.length > 26) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                color = colors.onSurface, maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) Text(subtitle, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, color = colors.primary,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) Text(meta, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The head of a list with no picture: its mark on a soft shape, and its name beside it. */
@Composable
internal fun GooglePlainHeader(icon: androidx.compose.ui.graphics.vector.ImageVector?, title: String, subtitle: String, meta: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Box(Modifier.size(88.dp).clip(googleCookieShape()).background(colors.primary), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, Modifier.size(36.dp), colors.onPrimary)
        }
        Column(Modifier.weight(1f)) {
            Text(title, headingModifier, style = if (icon == null) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium, color = colors.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.titleMedium, color = colors.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(meta, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The head of an artist's page: the photo to the edges, without a fade, and the name under it. */
@Composable
internal fun GooglePhotoHeader(image: Any?, name: String, height: Dp, below: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Column {
        Box(
            Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(bottomStart = GoogleTokens.LargeCorner, bottomEnd = GoogleTokens.LargeCorner))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) SmartImage(image, contentDescription = null, targetSize = PhotoArt, modifier = Modifier.fillMaxSize())
            else Icon(MeloIcons.Person, contentDescription = null, Modifier.size(96.dp), colors.onPrimaryContainer)
        }
        Text(name, headingModifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), style = MaterialTheme.typography.displaySmall, color = colors.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        below()
    }
}

/** Shuffle, Play and, where the page has one, its search, which opens across the row. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GooglePlayRow(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    enabled: Boolean,
    search: PlayRowSearch?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(search?.query?.isNotEmpty() == true) }
    if (search == null && open) open = false
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    fun close() {
        focusManager.clearFocus()
        search?.onQueryChange?.invoke("")
        open = false
    }
    BackHandler(open) { close() }
    val fade = googleEffectsSpec<Float>()
    AnimatedContent(
        open,
        modifier.readableWidth(MeloLayout.PlayRowMaxWidth).padding(horizontal = GoogleTokens.Edge, vertical = 8.dp),
        transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
        label = "playRow",
    ) { searching ->
        if (searching && search != null) {
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            GoogleSearchField(search.query, search.onQueryChange, stringResource(R.string.playlist_filter_hint), focusRequester = focus,
                onSubmit = { focusManager.clearFocus() },
                // The field clears itself; empty, the same place closes it.
                trailing = if (search.query.isEmpty()) ({
                    IconButton(::close) { Icon(MeloIcons.Close, stringResource(R.string.common_close), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }) else null)
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val side = IconButtonShapes(GoogleTokens.Tile, GoogleTokens.Cover)
            FilledTonalIconButton(onShuffle, modifier = Modifier.size(GoogleTokens.PillHeight), enabled = enabled, shapes = side) {
                Icon(MeloIcons.Shuffle, stringResource(R.string.common_shuffle))
            }
            Button(onPlay, modifier = Modifier.weight(1f).heightIn(min = GoogleTokens.PillHeight), enabled = enabled,
                shapes = ButtonShapes(GoogleTokens.Large, GoogleTokens.Tile), contentPadding = ButtonDefaults.ContentPadding) {
                Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.common_play), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            if (search != null) FilledTonalIconButton({ open = true }, modifier = Modifier.size(GoogleTokens.PillHeight), shapes = side) {
                Icon(MeloIcons.Search, stringResource(R.string.playlist_filter_hint))
            }
            trailing?.invoke()
        }
    }
}

private val BarHeight = 64.dp
private val CoverArt = Size(900, 900)
private val PhotoArt = Size(1080, 1080)
