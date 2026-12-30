package `in`.melo.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import `in`.melo.presentation.components.ambientBlobs
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

enum class TvDestination { Home, Explore, Library, Search, Settings }

/** A page pushed over a tab: an album, playlist or artist, or an Explore category. */
sealed interface TvRoute {
    data class Item(val music: Music) : TvRoute
    data class Category(val category: YouTubeExploreCategory) : TvRoute
}

/** What a screen does with a card: tracks play, everything else opens its page. */
class TvActions(
    val open: (TvRoute) -> Unit,
    val play: (Music) -> Unit,
    val openNowPlaying: () -> Unit,
)

@Composable
fun TvApp(model: MeloModel, keys: SharedFlow<Int>) {
    val discovery by model.discovery.collectAsState()
    val guest by model.guest.collectAsState()
    val account by model.account.collectAsState()
    // Signing in on a TV comes later: until then the TV app is a guest, with YouTube Music and Spotify's public catalogue.
    LaunchedEffect(discovery.spotifyEnabled, guest, account.restoring) {
        if (!discovery.spotifyEnabled && !guest && !account.restoring) model.continueWithoutAccount()
    }
    val playback by model.player.state.collectAsState()
    val track = playback.track
    var nowPlaying by remember { mutableStateOf(false) }
    // Melo's colour background, as on the phone: soft blobs in the playing song's colours, or in
    // the app icon's with nothing playing. The accent the TV wears follows them.
    val context = androidx.compose.ui.platform.LocalContext.current
    val art = remember(track?.imageUrl) { tvArtwork(track?.imageUrl, 300) }
    val songTint = `in`.melo.ui.theme.rememberNowPlayingTint(art, dark = true)
    val artColors = `in`.melo.presentation.components.player.rememberMeshPalette(art).colors
    val appIcon by remember(context) { `in`.melo.data.AppIcon.live(context) }.collectAsState()
    val primary = songTint ?: (appIcon ?: `in`.melo.data.AppIcon.Default).ambient
    val secondary = if (songTint != null && artColors.isNotEmpty()) artColors[0]
        else `in`.melo.presentation.components.ambientCompanion(primary)
    val blobs = `in`.melo.presentation.components.rememberAmbientBlobs(primary, secondary, animate = true, dark = true, settles = false, stir = null)
    val accent = `in`.melo.presentation.components.rememberAmbientAccent(primary, on = true, dark = true) ?: primary
    CompositionLocalProvider(LocalTvAccent provides accent) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvGlass.Canvas)
            .ambientBlobs(blobs),
    ) {
        TvMainShell(
            model = model,
            covered = nowPlaying && track != null,
            keys = keys,
            // A song just picked is still being resolved: Now Playing opens as soon as it is in the queue.
            onOpenNowPlaying = { nowPlaying = true },
        )
        AnimatedVisibility(visible = nowPlaying && track != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
            TvNowPlayingScreen(model = model, keys = keys, onClose = { nowPlaying = false })
        }
    }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TvMainShell(model: MeloModel, covered: Boolean, keys: SharedFlow<Int>, onOpenNowPlaying: () -> Unit) {
    val chrome = remember { TvChrome() }
    var focusBeforePlayer by remember { mutableStateOf<FocusRequester?>(null) }
    val openNowPlaying: () -> Unit = {
        focusBeforePlayer = chrome.lastFocused
        onOpenNowPlaying()
    }
    // The remote's Menu key brings up Now Playing from anywhere while a song is loaded.
    val currentCovered by rememberUpdatedState(covered)
    LaunchedEffect(keys) {
        keys.collect { code ->
            if (code == KeyEvent.KEYCODE_MENU && !currentCovered && model.player.state.value.track != null) openNowPlaying()
        }
    }
    val stateHolder = rememberSaveableStateHolder()
    var destination by remember { mutableStateOf(TvDestination.Home) }
    val detailStack = remember { mutableStateListOf<TvRoute>() }
    val tabFocus = remember { FocusRequester() }
    var barHasFocus by remember { mutableStateOf(false) }
    // The card each pushed page was opened from, so Back can hand focus back to it.
    val returnFocus = remember { mutableListOf<FocusRequester?>() }

    val select: (TvDestination) -> Unit = { next ->
        if (detailStack.isNotEmpty()) {
            detailStack.clear()
            returnFocus.clear()
        }
        if (next != destination) {
            chrome.contentScrolled = false
            destination = next
        }
    }
    val actions = remember(model) {
        TvActions(
            open = { route ->
                returnFocus.add(chrome.lastFocused)
                detailStack.add(route)
            },
            play = { item ->
                if (item.kind == MusicKind.Track) {
                    // The song already playing is not started over: picking it brings up Now Playing.
                    val current = model.player.state.value
                    if (current.track?.id != item.id) model.ui.playTrack(item)
                    else if (!current.playing) model.player.toggle()
                    openNowPlaying()
                } else {
                    returnFocus.add(chrome.lastFocused)
                    detailStack.add(TvRoute.Item(item))
                }
            },
            openNowPlaying = openNowPlaying,
        )
    }
    val activeDetail = detailStack.lastOrNull()
    val contentFocus = remember { FocusRequester() }
    val detailFocus = remember { FocusRequester() }
    var pendingReturn by remember { mutableStateOf<FocusRequester?>(null) }
    val popDetail: () -> Unit = {
        detailStack.removeAt(detailStack.lastIndex)
        pendingReturn = returnFocus.removeLastOrNull()
        chrome.epoch++
    }
    // Leaving the last pushed page: put focus back on the card that opened it.
    var hadDetail by remember { mutableStateOf(false) }
    LaunchedEffect(activeDetail == null) {
        if (activeDetail != null) {
            hadDetail = true
            barHasFocus = false
        } else if (hadDetail) {
            hadDetail = false
            delay(16)
            val back = pendingReturn
            pendingReturn = null
            if (back == null || !runCatching { back.requestFocus() }.getOrDefault(false)) {
                runCatching { contentFocus.requestFocus() }
            }
        }
    }

    // Back pops a pushed page; otherwise goes up to the tab bar; from there to Home; from Home, out of the app.
    BackHandler(enabled = !covered && (activeDetail != null || !barHasFocus || destination != TvDestination.Home)) {
        when {
            activeDetail != null -> popDetail()
            !barHasFocus -> {
                chrome.scrollToTopRequests++
                runCatching { tabFocus.requestFocus() }
            }
            else -> select(TvDestination.Home)
        }
    }

    // The window may not have focus yet on the first frames: keep asking until the bar takes it.
    LaunchedEffect(Unit) {
        repeat(20) {
            delay(100)
            if (barHasFocus || runCatching { tabFocus.requestFocus() }.getOrDefault(false) && barHasFocus) return@LaunchedEffect
        }
    }
    // The bar only sits over a page at its top: taking focus sends the page home.
    LaunchedEffect(barHasFocus) { if (barHasFocus) chrome.scrollToTopRequests++ }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
        } else if (wasCovered) {
            wasCovered = false
            delay(40)
            val back = focusBeforePlayer
            focusBeforePlayer = null
            if (back == null || !runCatching { back.requestFocus() }.getOrDefault(false)) {
                runCatching { tabFocus.requestFocus() }
            }
        }
    }

    val barVisible = !chrome.contentScrolled || barHasFocus
    val barProgress by animateFloatAsState(if (barVisible) 1f else 0f, tween(260), label = "barProgress")

    CompositionLocalProvider(LocalTvChrome provides chrome) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (covered) 0f else 1f }
                .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
                .focusGroup(),
        ) {
            // The tab's page stays composed under a pushed page, not drawn and fenced off from
            // focus, so Back lands on the card that pushed it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (activeDetail == null) 1f else 0f }
                    .focusProperties { onEnter = { if (detailStack.isNotEmpty()) cancelFocusChange() } }
                    .focusGroup(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(contentFocus)
                        .focusGroup(),
                ) {
                    stateHolder.SaveableStateProvider(destination.name) {
                        when (destination) {
                            TvDestination.Home -> TvHomeScreen(model, actions)
                            TvDestination.Explore -> TvExploreScreen(model, actions)
                            TvDestination.Library -> TvLibraryScreen(model, actions)
                            TvDestination.Search -> TvSearchScreen(model, actions)
                            TvDestination.Settings -> TvSettingsScreen(model)
                        }
                    }
                }
            }

            if (activeDetail != null) {
                androidx.compose.runtime.key(activeDetail) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(detailFocus)
                            .focusGroup(),
                    ) {
                        when (activeDetail) {
                            is TvRoute.Item -> TvDetailScreen(model, activeDetail.music, actions)
                            is TvRoute.Category -> TvCategoryScreen(model, activeDetail.category, actions)
                        }
                    }
                }
            }

            TvTopBar(
                model = model,
                destination = destination,
                tabFocus = tabFocus,
                contentFocus = if (activeDetail != null) detailFocus else contentFocus,
                onSelect = select,
                onOpenNowPlaying = openNowPlaying,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
                    .graphicsLayer {
                        alpha = barProgress
                        translationY = -(1f - barProgress) * 72.dp.toPx()
                    }
                    .onFocusChanged { barHasFocus = it.hasFocus },
            )
        }
    }
}

/**
 * A translucent capsule centred at the top with the tabs and, at its end, Search and Settings.
 * Home, Explore and Library switch as focus lands on them; the rest act on select.
 */
@Composable
private fun TvTopBar(
    model: MeloModel,
    destination: TvDestination,
    tabFocus: FocusRequester,
    contentFocus: FocusRequester,
    onSelect: (TvDestination) -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playback by model.player.state.collectAsState()
    // Pages fill the screen from its top edge so they can scroll under this bar; Down goes into them.
    val downToContent = Modifier.focusProperties { down = contentFocus }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp, start = TvDimensions.SafeMarginHorizontal, end = TvDimensions.SafeMarginHorizontal),
    ) {
        // Melo's M and wordmark, as on the phone's Home.
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            `in`.melo.presentation.components.MeloMark(
                refreshing = false, pullFraction = { 0f }, animate = true, height = 26.dp,
            )
            `in`.melo.presentation.components.MeloWordmark()
        }
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(TvGlass.Bar)
                .padding(4.dp)
                .focusRestorer(tabFocus)
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                TvDestination.Home to R.string.tv_home,
                TvDestination.Explore to R.string.tv_explore,
                TvDestination.Library to R.string.tv_library,
            ).forEach { (tab, label) ->
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                LaunchedEffect(focused) {
                    if (focused && destination != tab) {
                        delay(140)
                        onSelect(tab)
                    }
                }
                TvTabPill(
                    label = stringResource(label),
                    selected = destination == tab,
                    interactionSource = interaction,
                    onClick = { onSelect(tab) },
                    modifier = downToContent.then(if (destination == tab) Modifier.focusRequester(tabFocus) else Modifier),
                )
            }
            if (playback.track != null) {
                TvTabPill(
                    label = stringResource(R.string.tv_now_playing),
                    selected = false,
                    modifier = downToContent,
                    onClick = onOpenNowPlaying,
                    leading = { TvMiniEqualizer(isPlaying = playback.playing, barColor = TvGlass.Accent, modifier = Modifier.size(12.dp)) },
                )
            }
            TvTabIcon(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.tv_search),
                selected = destination == TvDestination.Search,
                onClick = { onSelect(TvDestination.Search) },
                modifier = downToContent.then(if (destination == TvDestination.Search) Modifier.focusRequester(tabFocus) else Modifier),
            )
            TvTabIcon(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.tv_settings),
                selected = destination == TvDestination.Settings,
                onClick = { onSelect(TvDestination.Settings) },
                modifier = downToContent.then(if (destination == TvDestination.Settings) Modifier.focusRequester(tabFocus) else Modifier),
            )
        }
    }
}
