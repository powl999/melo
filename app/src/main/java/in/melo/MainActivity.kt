/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import `in`.melo.ui.keepStatusBarSpace
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import `in`.melo.presentation.MeloMain
import `in`.melo.presentation.utils.resting
import `in`.melo.data.model.Song
import `in`.melo.data.LocalLibrary
import `in`.melo.data.preferences.AppSettings
import `in`.melo.presentation.components.subcomps.LocalTrackQuality
import `in`.melo.ui.theme.MeloTheme
import `in`.melo.utils.AppLocales

class MainActivity : ComponentActivity() {
    private val pendingSharedLink = MutableStateFlow<String?>(null)

    private var screenRate: `in`.melo.presentation.utils.ScreenRateController? = null

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        screenRate?.used()
        return super.dispatchTouchEvent(event)
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLocales.wrap(newBase))

    override fun onStart() {
        super.onStart()
        `in`.melo.update.AppUpdater.get(this).check()
    }

    /**
     * Android 12 and up: the system splash opens into the app with [MeloLaunchIris] as soon
     * as the first frame is ready, wherever the rising M (drawable/splash_logo) has got to.
     * With animations off it fades, at once.
     */
    private fun openSplashIntoApp() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // Android 8 to 11: the starting window was the M on black (drawable/
            // launch_background). Plain black again once the app draws, so it never shows through.
            window.decorView.post {
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF0B0B0B.toInt()))
            }
            return
        }
        val animate = android.animation.ValueAnimator.areAnimatorsEnabled()
        splashScreen.setOnExitAnimationListener { view ->
            val decor = window.decorView as? android.view.ViewGroup
            if (decor == null || !animate) {
                view.animate()
                    .alpha(0f)
                    .setDuration(`in`.melo.ui.launch.LaunchSplash.EXIT_FADE_MS)
                    .withEndAction { view.remove() }
                    .start()
            } else {
                `in`.melo.ui.launch.MeloLaunchIris(this).runOver(decor, view.iconView) { view.remove() }
            }
        }
    }

    // Lays out as if a foldable were half open, for testing the tabletop player on a device
    // without a hinge: adb shell am start -n in.melo/.MainActivity --ez in.melo.debug.FAKE_FOLD true
    private val fakeFold = MutableStateFlow(false)

    private fun readFakeFold(intent: Intent?) {
        if (intent?.hasExtra(EXTRA_FAKE_FOLD) == true) fakeFold.value = intent.getBooleanExtra(EXTRA_FAKE_FOLD, false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        `in`.melo.auto.SpotifyConnect.init(this)
        `in`.melo.auto.GlassDrive.watch(this) // Fork: Melo on GlassDrive's car screen
        readFakeFold(intent)
        // The launch link is handled once. A rotation, a dark-mode or language switch, or reopening from
        // Recents brings the same intent back, and must not open the old link again.
        if (`in`.melo.LaunchIntents.isFresh(savedInstanceState == null, intent?.flags ?: 0)) {
            // A room invite (a link, or a tap on a phone sharing its room) is Together's, not a Spotify link.
            if (!`in`.melo.together.TogetherInvite.consume(intent)) pendingSharedLink.value = sharedSpotifyLink(intent)
            `in`.melo.widget.PlayerDeepLink.handle(intent)
        }
        enableEdgeToEdge()
        screenRate = `in`.melo.presentation.utils.ScreenRateController(this)
        findViewById<android.view.View>(android.R.id.content).keepStatusBarSpace()
        openSplashIntoApp()
        setContent {
            val model: MeloModel = viewModel(remember { `in`.melo.auto.SharedModel.owner(this@MainActivity) })
            val sharedLink by pendingSharedLink.collectAsStateWithLifecycle()
            val settings by model.ui.settings.collectAsStateWithLifecycle()
            val performance = androidx.compose.runtime.remember { `in`.melo.presentation.utils.PerformanceMode.get(this) }
            val pauses by performance.drawn.collectAsStateWithLifecycle()
            // Saved choices with what Performance mode rests left out, for drawing only.
            val drawnSettings = settings.resting(pauses)
            val downloads by model.ui.downloadCollections.collectAsStateWithLifecycle()
            val fakeTabletop by fakeFold.collectAsStateWithLifecycle()
            val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            // Asked once, at first launch, so local files are in the library right away.
            val media = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) model.refreshLocalTracks()
            }
            LaunchedEffect(Unit) {
                val preferences = getSharedPreferences("first_launch", MODE_PRIVATE)
                if (!preferences.getBoolean("media_requested", false)) {
                    preferences.edit().putBoolean("media_requested", true).apply()
                    if (ContextCompat.checkSelfPermission(this@MainActivity, LocalLibrary.PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                        media.launch(LocalLibrary.PERMISSION)
                    }
                }
            }
            // Only while Melo is on screen: the window's flag holds nothing awake behind another app.
            LaunchedEffect(model) {
                `in`.melo.playback.CarBluetooth.keepScreenOn(this@MainActivity, model.ui.settings.map { it.screenOnCars }, model.player.state.map { it.playing })
            }
            val downloading = downloads.values.any { it.isActive }
            LaunchedEffect(downloading) {
                if (downloading && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    val preferences = getSharedPreferences("download_notifications", MODE_PRIVATE)
                    if (!preferences.getBoolean("requested", false)) {
                        preferences.edit().putBoolean("requested", true).apply()
                        notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            val dark = when (settings.themeMode) {
                AppSettings.THEME_LIGHT -> false
                AppSettings.THEME_DARK, AppSettings.THEME_VIBRANT -> true
                else -> isSystemInDarkTheme()
            }
            // The Vibrant theme's page comes from the playing song's colour. Read only while the
            // theme is on, so with it off a song change does not recompose the whole app.
            val design = `in`.melo.ui.theme.MeloDesign.of(settings.designSystem)
            val material = design == `in`.melo.ui.theme.MeloDesign.MATERIAL
            var songScheme: `in`.melo.presentation.viewmodel.ColorSchemePair? = null
            val vibrantAccent = if (settings.themeMode == AppSettings.THEME_VIBRANT) {
                val scheme by model.ui.activePlayerColorSchemePair.collectAsStateWithLifecycle()
                songScheme = scheme
                scheme?.dark?.primary ?: `in`.melo.ui.theme.DarkColorScheme.surfaceContainerHighest
            } else null
            // In the Material design, Vibrant follows the phone's light or dark with the song's Material scheme.
            val themeDark = if (material && settings.themeMode == AppSettings.THEME_VIBRANT) isSystemInDarkTheme() else dark
            val brutal = design == `in`.melo.ui.theme.MeloDesign.BRUTAL
            MeloTheme(darkTheme = themeDark, vibrantAccent = vibrantAccent, design = design, songScheme = songScheme) {
                val qualityRevision by model.ui.qualityRevision.collectAsStateWithLifecycle()
                val quality = remember(settings.showQualityInLists, qualityRevision) {
                    { song: Song -> if (settings.showQualityInLists) model.ui.qualityOf(song) else null }
                }
                val swipe = remember(settings.swipeRight, settings.swipeLeft) {
                    `in`.melo.presentation.components.TrackSwipeConfig(
                        `in`.melo.presentation.components.TrackSwipeAction.of(settings.swipeRight),
                        `in`.melo.presentation.components.TrackSwipeAction.of(settings.swipeLeft),
                    ) { action, song ->
                        when (action) {
                            `in`.melo.presentation.components.TrackSwipeAction.ADD_TO_QUEUE -> model.ui.addSongToQueue(song)
                            `in`.melo.presentation.components.TrackSwipeAction.PLAY_NEXT -> model.ui.addSongNextToQueue(song)
                            `in`.melo.presentation.components.TrackSwipeAction.LIKE -> model.ui.toggleFavoriteSpecificSong(song)
                            else -> Unit
                        }
                    }
                }
                CompositionLocalProvider(
                    // Material surfaces are solid: no glass or frost in the Material design.
                    // Neo-Brutalism is solid paper too: no glass, frost or blur.
                    `in`.melo.sharedui.theme.LocalSurfaceStyle provides if (material || brutal) `in`.melo.sharedui.theme.SurfaceStyle.Solid
                    else when (`in`.melo.ui.glass.MeloSurfaceStyle.of(drawnSettings.surfaceStyle)) {
                        `in`.melo.ui.glass.MeloSurfaceStyle.GLASS -> `in`.melo.sharedui.theme.SurfaceStyle.LiquidGlass
                        `in`.melo.ui.glass.MeloSurfaceStyle.FROST -> `in`.melo.sharedui.theme.SurfaceStyle.Frost
                        `in`.melo.ui.glass.MeloSurfaceStyle.SOLID -> `in`.melo.sharedui.theme.SurfaceStyle.Solid
                    },
                    LocalTrackQuality provides quality,
                    `in`.melo.presentation.utils.LocalPerformancePauses provides pauses,
                    `in`.melo.presentation.utils.LocalScreenRate provides screenRate,
                    `in`.melo.presentation.components.LocalCompactLists provides settings.compactLists,
                    `in`.melo.presentation.components.LocalSourceBadges provides settings.showSourceBadges,
                    `in`.melo.presentation.components.LocalTrackSwipe provides swipe,
                    `in`.melo.ui.glass.LocalMeloSurface provides `in`.melo.ui.glass.MeloSurfaceOptions(
                        style = if (material || brutal) `in`.melo.ui.glass.MeloSurfaceStyle.SOLID
                        else `in`.melo.ui.glass.MeloSurfaceStyle.of(drawnSettings.surfaceStyle),
                        transparency = settings.glassTransparency,
                        blur = settings.glassBlur,
                        saturation = settings.glassSaturation,
                        tint = `in`.melo.ui.glass.MeloGlassTint.of(settings.glassTint),
                        darkness = settings.glassTintDarkness,
                        blurOff = drawnSettings.disableBlur,
                    ),
                ) {
                    `in`.melo.sharedui.adaptive.ProvideWindowLayout(fakeTabletop) {
                        MeloMain(model, sharedLink) { pendingSharedLink.value = null }
                        val onCar by `in`.melo.auto.GlassDrive.onCar.collectAsStateWithLifecycle()
                        if (!onCar) `in`.melo.update.UpdatePrompt() // Fork: no update dialog on the car screen
                    }
                }
            }
        }
    }

    // Hardware keyboard shortcuts (see playbackShortcut). Compose takes every key it is handed,
    // even ones it does nothing with, so they are caught before the screen sees them: but only
    // while no text field is taking typing, so Space still types in search.
    // RestrictedApi is a false positive: Activity.dispatchKeyEvent is the public framework hook;
    // lint flags it because androidx.core's intermediate override carries a library-group @RestrictTo.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val shortcut = `in`.melo.presentation.utils.playbackShortcut(
            event.keyCode, event.isCtrlPressed, event.isAltPressed, event.isShiftPressed, event.isMetaPressed,
        ) ?: return super.dispatchKeyEvent(event)
        val typing = getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.isAcceptingText == true
        val player = androidx.lifecycle.ViewModelProvider(this)[MeloModel::class.java].ui
        if (typing || player.stablePlayerState.value.currentSong == null) return super.dispatchKeyEvent(event)
        // Held arrows keep seeking; a held Space toggles once. The key's release is swallowed too.
        val acts = event.action == android.view.KeyEvent.ACTION_DOWN &&
            (event.repeatCount == 0 || shortcut != `in`.melo.presentation.utils.PlaybackShortcut.PlayPause)
        if (acts) {
            val position = player.currentPlaybackPosition.value
            when (shortcut) {
                `in`.melo.presentation.utils.PlaybackShortcut.PlayPause -> player.playPause()
                `in`.melo.presentation.utils.PlaybackShortcut.SeekBack ->
                    player.seekTo((position - `in`.melo.presentation.utils.SHORTCUT_SEEK_MS).coerceAtLeast(0))
                `in`.melo.presentation.utils.PlaybackShortcut.SeekForward ->
                    player.seekTo(position + `in`.melo.presentation.utils.SHORTCUT_SEEK_MS)
                `in`.melo.presentation.utils.PlaybackShortcut.Previous -> player.previousSong()
                `in`.melo.presentation.utils.PlaybackShortcut.Next -> player.nextSong()
            }
        }
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readFakeFold(intent)
        if (!`in`.melo.together.TogetherInvite.consume(intent)) pendingSharedLink.value = sharedSpotifyLink(intent)
        `in`.melo.widget.PlayerDeepLink.handle(intent)
    }

    private fun sharedSpotifyLink(intent: Intent?): String? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.dataString
        Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: intent.dataString
        else -> null
    }

    private companion object {
        const val EXTRA_FAKE_FOLD = "in.melo.debug.FAKE_FOLD"
    }
}
