/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import coil.size.Size
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.navigation.NavHostController
import `in`.melo.utils.formatSongCount
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.model.toAlbum
import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.ui.theme.LocalMeloDarkTheme
import `in`.melo.presentation.viewmodel.PlayerViewModel


import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CollectionDetailLayout(
    item: Music, count: Int, ui: PlayerViewModel, navController: NavHostController,
    lazyListState: LazyListState,
    /** Buttons at the bar's right end, over the picture. */
    trailing: @Composable () -> Unit = {},
    /** Given for a list with no picture of its own, whose page then keeps the theme's background. */
    plain: PlainHead? = null,
    /** What the scroll bar says while the songs are dragged past. */
    labels: `in`.melo.presentation.components.ScrollLabels? = null,
    /** How many things one row of the list holds. */
    perRow: Int = 1,
    /** The line under the name, where it is not how many tracks there are. */
    meta: String? = null,
    /** How long everything here plays, in milliseconds; 0 when not known. */
    runtime: Long = 0,
    content: LazyListScope.() -> Unit,
) {
    val isDarkTheme = LocalMeloDarkTheme.current
    val year = item.toAlbum().year.takeIf { it > 0 }?.toString()
    val length = if (runtime > 0) runtimeText(runtime) else null
    val line = meta ?: listOfNotNull(year, formatSongCount(count), length).joinToString(" · ")
    val settings by ui.settings.collectAsStateWithLifecycle()
    val palette = rememberPagePalette(item.imageUrl.takeIf { settings.detailPageTint && plain == null }, isDarkTheme)
    val base = pageScheme(palette, settings.detailPageTint, isDarkTheme)
    if (`in`.melo.ui.theme.isMaterialDesign() || `in`.melo.ui.theme.isBrutalDesign()) ProvidePageChrome(palette, settings.detailPageTint)
    val density = LocalDensity.current
    val hasSong by ui.derivedHasSong.collectAsStateWithLifecycle()
    val fabBottomPadding by animateDpAsState(if (hasSong) MiniPlayerHeight + 16.dp else 16.dp, label = "detailBottom")
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        val album = item.toAlbum()
        MaterialTheme(colorScheme = base) {
            `in`.melo.presentation.material.GoogleDetailPage(
                title = album.title,
                listState = lazyListState,
                onBack = { navController.popBackStack() },
                bottomPadding = fabBottomPadding + 16.dp,
                actions = { trailing() },
                labels = labels, perRow = perRow,
                header = {
                    if (plain != null) `in`.melo.presentation.material.GooglePlainHeader(plain.icon, album.title, album.artist, line)
                    else `in`.melo.presentation.material.GoogleCoverHeader(item.imageUrl, album.title, album.artist, line)
                },
                content = content,
            )
        }
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        val album = item.toAlbum()
        `in`.melo.presentation.brutal.BrutalDetailPage(
            title = album.title,
            pair = if (plain?.banded == true) `in`.melo.presentation.brutal.CoralBand else `in`.melo.presentation.brutal.brutalCoverBand(palette.seed.takeIf { settings.detailPageTint }),
            listState = lazyListState,
            onBack = { navController.popBackStack() },
            bottomPadding = if (hasSong) MiniPlayerHeight + 32.dp else 32.dp,
            actions = { trailing() },
            labels = labels, perRow = perRow,
            header = {
                if (plain != null) `in`.melo.presentation.brutal.BrutalPlainHeader(plain.icon, album.title, album.artist, line)
                else `in`.melo.presentation.brutal.BrutalCoverHeader(item.imageUrl, album.title, album.artist, line, if (meta != null) emptyList() else listOfNotNull(
                    year?.let { stringResource(R.string.collection_year) to it },
                    stringResource(R.string.collection_tracks) to count.toString(),
                    length?.let { stringResource(R.string.collection_length) to it },
                ))
            },
            content = content,
        )
        return
    }
    // The page keeps the theme's background and buttons; the cover stands on it and, in the Melo look, glows behind the name.
    run {
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val minTopBarHeight = 64.dp + statusBarHeight
        val coverSize = collectionCoverSize()
        val stopPx = with(density) { (if (plain != null) PlainHeadFold else coverSize + 8.dp).toPx() }
        val scrolledPx by remember(stopPx) {
            derivedStateOf {
                if (lazyListState.firstVisibleItemIndex == 0) lazyListState.firstVisibleItemScrollOffset.toFloat() else stopPx
            }
        }
        val collapseFraction by remember(stopPx) { derivedStateOf { (scrolledPx / stopPx).coerceIn(0f, 1f) } }
        val album = item.toAlbum()

        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val listBackdrop = rememberPageBackdrop(blurAllowed = !settings.disableBlur && `in`.melo.presentation.utils.PerformancePause.BLUR !in `in`.melo.presentation.utils.LocalPerformancePauses.current)
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier),
            ) {
                if (settings.detailPageTint) PlainHeadGlow(
                    plain?.covers ?: listOfNotNull(item.imageUrl?.takeIf(String::isNotBlank)), !settings.disableBlur, { scrolledPx }, stopPx,
                    strong = plain == null, seed = palette.seed,
                )
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 0.dp,
                        // Song rows carry their own 16dp inset, so their artwork lines up with the
                        // title and back button; header items add the same gutter themselves.
                        start = 0.dp,
                        end = 0.dp,
                        bottom = fabBottomPadding + 80.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(`in`.melo.presentation.components.listSpacing()),
                ) {
                    item(key = "collection_header") {
                        if (plain != null) PlainCollectionHead(plain, album.title, album.artist, line, minTopBarHeight)
                        else CoverCollectionHead(item.imageUrl, album.title, album.artist, line, minTopBarHeight, coverSize)
                    }
                    content()
                }
            }
            ListScrollBar(lazyListState, labels, minTopBarHeight, fabBottomPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), perRow = perRow)
            CustomCollapsingTopBar(
                title = album.title,
                collapseFraction = collapseFraction,
                height = minTopBarHeight,
                artTopLuminance = null,
                listBackdrop = listBackdrop,
                onBackPressed = { navController.popBackStack() },
                trailing = trailing,
                cover = item.imageUrl.takeIf { plain == null },
            )
        }
    }
}
