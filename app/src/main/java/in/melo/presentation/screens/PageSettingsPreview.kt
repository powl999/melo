/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import `in`.melo.presentation.brutal.brutalMiniProgress
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.NavBarStyle
import `in`.melo.presentation.DynamicSmoothCornerShape
import `in`.melo.presentation.components.LocalAmbientBackground
import `in`.melo.presentation.components.LocalMaterialTheme
import `in`.melo.presentation.components.MeloPageScaffold
import `in`.melo.presentation.components.MeloTopBar
import `in`.melo.presentation.components.MiniPlayerBottomSpacer
import `in`.melo.presentation.components.MiniPlayerContentInternal
import `in`.melo.presentation.components.MiniPlayerCorner
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.PlayerInternalNavigationBar
import `in`.melo.presentation.components.ambientBlobs
import `in`.melo.presentation.components.listSpacing
import `in`.melo.presentation.components.miniPlayerColor
import `in`.melo.presentation.components.miniPlayerProgress
import `in`.melo.presentation.components.pageAccent
import `in`.melo.presentation.components.player.ScaledScreen
import `in`.melo.presentation.components.player.rememberPreviewSamples
import `in`.melo.presentation.components.progressTint
import `in`.melo.presentation.components.rememberAmbientBlobs
import `in`.melo.presentation.components.rememberAmbientColours
import `in`.melo.presentation.components.resolveNavBarContentHeight
import `in`.melo.presentation.components.resolveNavBarSurfaceHeight
import `in`.melo.presentation.components.sanitizeNavigationBarBottomInset
import `in`.melo.presentation.components.scoped.rememberSheetThemeState
import `in`.melo.presentation.components.subcomps.EnhancedSongListItem
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navBarItems
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.glass.LocalAppBackdrop
import `in`.melo.ui.glass.LocalMeloSurface
import `in`.melo.ui.glass.MeloSurfaceStyle
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import `in`.melo.ui.glass.isGlassSupported
import `in`.melo.ui.glass.meloGlass
import `in`.melo.ui.glass.surfaceEdgeColor
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.LocalMeloDarkTheme
import `in`.melo.ui.theme.LocalNowPlayingTint
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.brutalInk
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import kotlinx.collections.immutable.ImmutableList

/** What the page in a [PageSettingsPreview] shows above the mini player and the tab bar. */
internal enum class PagePreviewBody {
    /** A list of tracks, as the Library shows them: for the look of lists. */
    TRACKS,

    /** Home's Speed Dial: for where things sit. */
    HOME,
}

/**
 * A page of Melo as [settings] would draw it, for the Appearance and Layout settings pages: the
 * page's own colour background and glass, its tracks or Speed Dial, the mini player and the tab
 * bar, laid out at this phone's screen size and scaled down to [modifier]'s height.
 *
 * The rows, tiles, mini player and tab bar are the real ones. It shows the song that is loaded
 * and the queue around it, or samples when nothing is. It only reads: it takes no touches and
 * leaves shared state alone.
 */
@Composable
internal fun PageSettingsPreview(
    model: MeloModel,
    settings: AppSettings,
    navController: NavHostController,
    body: PagePreviewBody,
    modifier: Modifier = Modifier,
) {
    val ui = model.ui
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val queue by ui.queueFlow.collectAsStateWithLifecycle()
    val samples = rememberPreviewSamples()
    val loaded = stable.currentSong
    val song = loaded ?: samples?.firstOrNull()
    val songs: List<Song> = if (loaded != null && queue.isNotEmpty()) queue.aroundIndex(stable.currentMediaItemIndex, TRACK_ROWS)
        else samples.orEmpty()
    val description = stringResource(
        if (body == PagePreviewBody.HOME) R.string.settings_preview_home_description else R.string.settings_preview_page_description,
    )
    ScaledScreen(modifier.clearAndSetSemantics { contentDescription = description }) {
        val surfaceStyle = LocalMeloSurface.current.style
        val recordGlass = surfaceStyle != MeloSurfaceStyle.SOLID && isGlassSupported()
        val windowBackground = MaterialTheme.colorScheme.background
        val pageGlass = rememberLayerBackdrop(onDraw = { drawRect(windowBackground); drawContent() })
        // The colour background, in the playing song's colours or the app icon's, as behind every page.
        val ambientOn = LocalAmbientBackground.current
        val dark = LocalMeloDarkTheme.current
        val playingArt = loaded?.albumArtUriString
        val songTint = LocalNowPlayingTint.current.takeIf { ambientOn && playingArt != null }
        val (primary, secondary) = rememberAmbientColours(songTint, playingArt)
        val blobs = if (ambientOn) rememberAmbientBlobs(primary, secondary, animate = !LocalReducedMotion.current, dark = dark,
            settles = settings.ambientMotion != AppSettings.AMBIENT_MOVING, stir = playingArt) else null
        val route = if (body == PagePreviewBody.HOME) Screen.Home.route else Screen.Library.route
        val items = remember(settings.navTabOrder, settings.hiddenNavTabs, settings.podcastsEnabled, settings.audiobooksEnabled) {
            navBarItems(settings)
        }
        Box(Modifier.fillMaxSize().background(windowBackground)) {
            Box(Modifier.fillMaxSize().then(if (recordGlass) Modifier.layerBackdrop(pageGlass) else Modifier)) {
                Box(Modifier.fillMaxSize().ambientBlobs(blobs))
                // Nothing inside the recorded page samples it, as in the app.
                CompositionLocalProvider(LocalAppBackdrop provides null) {
                    PreviewPage(model, settings, body, songs, loaded, stable.isPlaying, samples)
                }
            }
            CompositionLocalProvider(LocalAppBackdrop provides if (recordGlass) pageGlass else null) {
                if (song != null) PreviewMiniPlayer(model, settings, song, loaded != null, Modifier.align(Alignment.BottomCenter))
                PreviewTabBar(settings, navController, items, route, songShowing = song != null, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun PreviewPage(
    model: MeloModel,
    settings: AppSettings,
    body: PagePreviewBody,
    songs: List<Song>,
    loaded: Song?,
    isPlaying: Boolean,
    samples: ImmutableList<Song>?,
) {
    val title = stringResource(if (body == PagePreviewBody.HOME) R.string.nav_bar_home else R.string.nav_bar_library)
    MeloPageScaffold(
        scrollsUnderBar = false,
        topBar = {
            MeloTopBar(title = { Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = MeloLayout.Space2)) })
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(top = inner.calculateTopPadding())) {
            if (body == PagePreviewBody.HOME && settings.homeSpeedDialEnabled) {
                PreviewSpeedDial(model, settings, samples)
            } else {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = MeloLayout.Space3, vertical = MeloLayout.Space1),
                    verticalArrangement = Arrangement.spacedBy(listSpacing()),
                ) {
                    songs.forEachIndexed { index, song ->
                        val current = loaded?.id == song.id
                        `in`.melo.presentation.components.RowSlot(index, songs.size, gutter = 4.dp) { EnhancedSongListItem(
                            song = song,
                            isPlaying = current && isPlaying,
                            isCurrentSong = current,
                            showSourceBadge = true,
                            swipeEnabled = false,
                            onMoreOptionsClick = {},
                            onClick = {},
                        ) }
                    }
                }
            }
        }
    }
}

/** Home's Speed Dial with the tiles the last launch dealt and the pins, or samples before there are any. */
@Composable
private fun PreviewSpeedDial(model: MeloModel, settings: AppSettings, samples: ImmutableList<Song>?) {
    val pins by model.pins.collectAsStateWithLifecycle()
    val saved = remember(model) { model.savedDial(SAVED_SPEED_DIAL)?.second.orEmpty() }
    val entries = remember(pins, saved, samples, settings.homeArtistDialEnabled) {
        val dialPins = if (settings.homeArtistDialEnabled) pins.filterNot { it.kind == MusicKind.Artist } else pins
        val dealt = (dialPins + saved).distinctBy(Music::id)
        val tiles = dealt.ifEmpty {
            samples.orEmpty().map { Music(it.id, it.title, it.displayArtist, MusicKind.Track, imageUrl = it.albumArtUriString) }
        }
        tiles.take(SPEED_DIAL_SIZE).map { HomeSpeedDialEntry(it) }
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        val look = `in`.melo.presentation.brutal.BrutalDialLook(settings.homeDialLabels, settings.homeDialPinIcon, settings.homeDialNewReleaseTags)
        `in`.melo.presentation.brutal.BrutalSpeedDial(
            entries, pins.mapTo(HashSet(), Music::id), settings.homeDialRows, look,
            lucky = settings.homeLuckyTileEnabled, history = true, loading = false,
            onOpen = {}, onPlay = {}, onLongPress = {}, onLucky = { null }, onHistory = {},
        )
        return
    }
    HomeSpeedDial(
        entries = entries,
        pinnedIds = pins.mapTo(HashSet(), Music::id),
        categoryChips = emptyList(),
        selectedCategory = null,
        onCategoryClick = {},
        onItemClick = {},
        onItemLongPress = {},
        hasLuckyTile = settings.homeLuckyTileEnabled,
        onLuckyClick = { null },
        onHistoryClick = {},
        onReorderPins = null,
        maxPages = 1,
        rows = settings.homeDialRows,
        showLabels = settings.homeDialLabels,
        showPinIcon = settings.homeDialPinIcon,
        tileStyle = `in`.melo.data.preferences.DesignSettings.drawnDialTileStyle(settings.homeDialTileStyle, settings.designSystem),
        showNewReleaseTags = settings.homeDialNewReleaseTags,
        entrance = false,
    )
}

/**
 * The mini player at rest above the tab bar: the same card (glass, solid or Neo-Brutalism's
 * yellow with its ink edge and offset shadow), progress line and contents as the player sheet's.
 */
@Composable
private fun PreviewMiniPlayer(model: MeloModel, settings: AppSettings, song: Song, real: Boolean, modifier: Modifier) {
    val ui = model.ui
    val art = song.albumArtUriString
    val schemeFlow = remember(art) { art?.takeIf(String::isNotBlank)?.let(ui::getAlbumColorSchemeFlow) }
    val schemePair = schemeFlow?.collectAsStateWithLifecycle()?.value
    val theme = rememberSheetThemeState(
        activePlayerSchemePair = schemePair,
        isDarkTheme = LocalMeloDarkTheme.current,
        songColours = `in`.melo.data.preferences.PlayerLook.of(settings).songColours,
        currentSong = song,
        themedAlbumArtUri = art.takeIf { schemePair != null },
        systemColorScheme = MaterialTheme.colorScheme,
    )
    val scheme = theme.miniPlayerScheme ?: return
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val material = isMaterialDesign()
    val brutal = isBrutalDesign()
    val style = if (material || brutal) NavBarStyle.FULL_WIDTH else settings.navBarStyle
    val inset = navigationInset()
    val side = if (material) 8.dp else if (brutal) 0.dp else if (style == NavBarStyle.FULL_WIDTH) 20.dp else floatingBarSidePadding(inset)
    val bottom = resolveNavBarContentHeight(settings.navBarCompact) + inset + MiniPlayerBottomSpacer
    val shape = remember(brutal) { DynamicSmoothCornerShape(!brutal, MiniPlayerCorner, MiniPlayerCorner) }
    val cardColor = if (material) scheme.primaryContainer else miniPlayerColor()
    val glass = LocalAppBackdrop.current != null
    val hairline = if (glass) surfaceEdgeColor(cardColor.luminance() < 0.5f) else MaterialTheme.colorScheme.outlineVariant
    val brutalLine = brutalInk()
    val position: () -> Long = if (real) ({ ui.currentPlaybackPosition.value }) else ({ SAMPLE_POSITION_MS })
    val duration: () -> Long = if (real) ({ stable.totalDuration.takeIf { it > 0 } ?: song.duration }) else ({ song.duration })
    CompositionLocalProvider(LocalMaterialTheme provides scheme) {
        val progressColor = if (material) scheme.primary else progressTint(pageAccent())
        Box(
            modifier
                .padding(start = side, end = side, bottom = bottom)
                .fillMaxWidth()
                .height(MiniPlayerHeight)
                .shadow(if (brutal || material) 0.dp else 3.dp, shape, clip = false)
                .then(if (glass) Modifier.meloGlass(shape) else Modifier)
                .drawBehind {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    if (!glass) drawOutline(outline, cardColor)
                    if (brutal) drawRect(brutalLine, size = size.copy(height = BrutalTokens.Heavy.toPx()))
                    else if (!material) drawOutline(outline, hairline, style = Stroke(MeloLayout.Hairline.toPx()))
                }
                .clip(shape)
                .then(
                    if (brutal) Modifier.brutalMiniProgress(position, duration)
                    else Modifier.miniPlayerProgress(positionMs = position, durationMs = duration, color = progressColor, glow = false, flat = material)
                ),
        ) {
            `in`.melo.sharedui.theme.PageChromeTheme {
                MiniPlayerContentInternal(
                    song = song,
                    coverMix = settings.albumCoverMix,
                    isPlaying = if (real) stable.isPlaying else true,
                    isBuffering = false,
                    isCastConnecting = false,
                    onPlayPause = {},
                    onPrevious = {},
                    onNext = {},
                    canScroll = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** The tab bar at rest: the real bar in the same container, shape, height and margins as on the pages. */
@Composable
private fun PreviewTabBar(
    settings: AppSettings,
    navController: NavHostController,
    items: ImmutableList<`in`.melo.BottomNavItem>,
    route: String,
    songShowing: Boolean,
    modifier: Modifier,
) {
    val material = isMaterialDesign()
    val brutal = isBrutalDesign()
    val style = if (material || brutal) NavBarStyle.FULL_WIDTH else settings.navBarStyle
    val inset = navigationInset()
    val side = if (style == NavBarStyle.DEFAULT) floatingBarSidePadding(inset) else 0.dp
    val bottomPadding = if (style == NavBarStyle.FULL_WIDTH) 0.dp else inset
    val top = when {
        material || brutal -> 0.dp
        style == NavBarStyle.DEFAULT && songShowing -> 10.dp
        else -> `in`.melo.presentation.components.FloatingNavBarCornerRadius
    }
    val bottom = if (style == NavBarStyle.FULL_WIDTH) 0.dp else `in`.melo.presentation.components.FloatingNavBarCornerRadius
    val shape = remember(top, bottom, brutal) { DynamicSmoothCornerShape(!brutal, top, bottom) }
    Box(
        modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
            .height(resolveNavBarSurfaceHeight(style, inset, settings.navBarCompact))
            .padding(horizontal = side)
            .clip(shape),
        propagateMinConstraints = true,
    ) {
        `in`.melo.sharedui.theme.PageChromeTheme {
            PlayerInternalNavigationBar(
                navController = navController,
                navItems = items,
                currentRoute = route,
                navBarStyle = style,
                compactMode = settings.navBarCompact,
                bottomBarPadding = bottomPadding,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun navigationInset(): Dp = sanitizeNavigationBarBottomInset(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())

/** The floating tab bar's side margin, and the mini player's above it. */
private fun floatingBarSidePadding(inset: Dp): Dp = if (inset > 30.dp) 16.dp else inset

/** Up to [count] songs from this list starting at [index], taking from before it near the end. */
private fun List<Song>.aroundIndex(index: Int, count: Int): List<Song> {
    if (size <= count) return this
    val start = index.coerceIn(0, size - count)
    return subList(start, start + count)
}

private const val TRACK_ROWS = 8
private const val SAMPLE_POSITION_MS = 81_000L
