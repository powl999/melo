package `in`.melo.auto.car

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.auto.SharedModel
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.AppSettings
import `in`.melo.presentation.MeloMain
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
 * The phone's interface on the car screen: the same [MeloMain], theme and settings as
 * MainActivity, on the shared model. Kept in step with MainActivity's content by hand.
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
                    val area = Modifier.fillMaxSize().let { if (inset == null) it else it.padding(inset[0], inset[1], inset[2], inset[3]) }
                    // A wide car screen: the now-playing panel on the driver's side, Melo beside it.
                    if (maxWidth > maxHeight * 1.6f) {
                        Row(area) {
                            CarNowPlaying(model, Modifier.weight(0.38f))
                            Box(Modifier.weight(0.62f).fillMaxHeight()) { MeloMain(model, null) { } }
                        }
                    } else {
                        Box(area) { MeloMain(model, null) { } }
                    }
                }
            }
        }
    }
}

/** A little larger than the car's own scale: targets easy to hit while driving. */
private const val CAR_SCALE = 1.1f
