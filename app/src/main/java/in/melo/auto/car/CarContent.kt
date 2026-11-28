package `in`.melo.auto.car

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.auto.SharedModel
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.AppSettings
import `in`.melo.presentation.components.LocalCompactLists
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.LocalTrackSwipe
import `in`.melo.presentation.components.TrackSwipeAction
import `in`.melo.presentation.components.TrackSwipeConfig
import `in`.melo.presentation.components.subcomps.LocalTrackQuality
import `in`.melo.ui.glass.LocalMeloSurface
import `in`.melo.ui.glass.MeloGlassTint
import `in`.melo.ui.glass.MeloSurfaceOptions
import `in`.melo.ui.glass.MeloSurfaceStyle
import `in`.melo.ui.theme.LocalShowScrollbar
import `in`.melo.ui.theme.MeloTheme

/**
 * Melo on the car screen: the car layout ([CarHome]) with the phone's theme and settings, on the
 * shared model.
 */
@Composable
internal fun CarContent(host: CarSurfaceHost, dpi: Int) {
    val context = LocalContext.current
    val model = remember { SharedModel.get(context) }
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val visible by host.visibleArea
    val dark = when (settings.themeMode) {
        AppSettings.THEME_LIGHT -> false
        AppSettings.THEME_DARK -> true
        else -> isSystemInDarkTheme()
    }
    // The car's own density: its pixels are larger than a phone's, so the interface keeps its size.
    val density = Density(dpi / 160f * CAR_SCALE, LocalDensity.current.fontScale)
    CompositionLocalProvider(
        LocalDensity provides density,
        LocalOnBackPressedDispatcherOwner provides host,
        LocalActivityResultRegistryOwner provides host,
    ) {
        MeloTheme(darkTheme = dark) {
            val qualityRevision by model.ui.qualityRevision.collectAsStateWithLifecycle()
            val quality = remember(settings.showQualityInLists, qualityRevision) {
                { song: Song -> if (settings.showQualityInLists) model.ui.qualityOf(song) else null }
            }
            val swipe = remember(settings.swipeRight, settings.swipeLeft) {
                TrackSwipeConfig(TrackSwipeAction.of(settings.swipeRight), TrackSwipeAction.of(settings.swipeLeft)) { action, song ->
                    when (action) {
                        TrackSwipeAction.ADD_TO_QUEUE -> model.ui.addSongToQueue(song)
                        TrackSwipeAction.PLAY_NEXT -> model.ui.addSongNextToQueue(song)
                        TrackSwipeAction.LIKE -> model.ui.toggleFavoriteSpecificSong(song)
                        else -> Unit
                    }
                }
            }
            CompositionLocalProvider(
                LocalShowScrollbar provides settings.showScrollbar, LocalTrackQuality provides quality,
                LocalCompactLists provides settings.compactLists,
                LocalSourceBadges provides settings.showSourceBadges,
                LocalTrackSwipe provides swipe,
                LocalMeloSurface provides MeloSurfaceOptions(
                    style = MeloSurfaceStyle.of(settings.surfaceStyle),
                    transparency = settings.glassTransparency,
                    blur = settings.glassBlur,
                    saturation = settings.glassSaturation,
                    tint = MeloGlassTint.of(settings.glassTint),
                    darkness = settings.glassTintDarkness,
                ),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    // Keeps clear of the car's own controls (the back button strip, the rail).
                    val full = with(density) { constraints.maxWidth.toFloat() to constraints.maxHeight.toFloat() }
                    val inset = visible?.let { area ->
                        with(density) {
                            listOf(area.left.toFloat(), area.top.toFloat(), full.first - area.right, full.second - area.bottom)
                                .map { it.coerceAtLeast(0f).toDp() }
                        }
                    }
                    // Android Auto's card sits in the top left corner; the visible area starts right of it.
                    // The column under the card is ours too: the menu goes there.
                    if (host.fullScreen) {
                        // No card: the whole surface is Melo's. Android Auto's one button (Home) sits in the top
                        // right corner, so only the page beside the player keeps clear of it.
                        // Android Auto may still put a media card at the side (another app playing): that side is kept clear.
                        Box(Modifier.fillMaxSize().let { if (inset == null) it else it.padding(start = inset[0], end = inset[2], bottom = inset[3]) }) {
                            CarHome(model, host, FULL_PLAYER_WIDTH, 0.dp, contentTop = FULL_SCREEN_BUTTON_CLEARANCE)
                        }
                    } else {
                        val cardWidth = inset?.get(0)?.takeIf { it > 0.dp } ?: FULL_PLAYER_WIDTH
                        // Android Auto draws the card in its own density pixels (the car's dpi / 160), whatever
                        // the screen's size: its height is that many of the car's pixels, turned into Melo's units.
                        val cardHeight = with(density) { (CARD_HEIGHT_CAR_DP * dpi / 160f).toDp() - (inset?.get(1) ?: 0.dp) }.coerceAtLeast(0.dp)
                        Box(Modifier.fillMaxSize().let { if (inset == null) it else it.padding(top = inset[1], end = inset[2], bottom = inset[3]) }) {
                            CarHome(model, host, cardWidth, cardHeight)
                        }
                    }
                }
            }
        }
    }
}

/** Android Auto's card (its title bar and one row) with its margin, in the car's own density units. */
private const val CARD_HEIGHT_CAR_DP = 166f

/** Room kept over the page for Android Auto's button in full screen. */
private val FULL_SCREEN_BUTTON_CLEARANCE = 64.dp

/** The player's column when there is no card (Melo full screen). */
private val FULL_PLAYER_WIDTH = 300.dp

/** A little larger than the car's own scale: targets easy to hit while driving. */
private const val CAR_SCALE = 1.1f
