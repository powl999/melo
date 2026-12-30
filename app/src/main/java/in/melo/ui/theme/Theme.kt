/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import `in`.melo.presentation.viewmodel.ColorSchemePair
import `in`.melo.sharedui.theme.DarkPalette
import `in`.melo.sharedui.theme.LightPalette
import androidx.core.graphics.ColorUtils

val LocalMeloDarkTheme = staticCompositionLocalOf { false }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
fun MeloStatusBarStyle(
    color: Color,
    useDarkIcons: Boolean = ColorUtils.calculateLuminance(color.toArgb()) > 0.55,
    navigationColor: Color? = null,
    useDarkNavigationIcons: Boolean = navigationColor
        ?.let { ColorUtils.calculateLuminance(it.toArgb()) > 0.55 }
        ?: useDarkIcons
) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val updateNavigationBar = navigationColor != null
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
        }

        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = useDarkIcons

            if (updateNavigationBar) {
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                isAppearanceLightNavigationBars = useDarkNavigationIcons
            }
        }
    }
}

// Every Material role is neutral, including fixed roles used by transport controls.
// Explicit roles prevent Material's default lavender palette leaking into sheets.
//
// The greys follow the iOS system ladder: a black page,
// then #1C1C1E, #2C2C2E and #3A3A3C for each step a surface rises off it, with
// #8E8E93 for second-line text and #38383A hairlines. Light mode mirrors it: a
// white page, #F2F2F7 grouped surfaces, #6E6E73 second-line text.
// The accent stays monochrome (Melo's own identity); it is the primary role, so
// changing it here changes it everywhere.
private val BaseDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFAFAFA), onPrimary = Color(0xFF111111),
    primaryContainer = Color(0xFF2C2C2E), onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFFD1D1D6), onSecondary = Color(0xFF111111),
    secondaryContainer = Color(0xFF2C2C2E), onSecondaryContainer = Color(0xFFFAFAFA),
    tertiary = Color(0xFFE5E5EA), onTertiary = Color(0xFF111111),
    tertiaryContainer = Color(0xFF2C2C2E), onTertiaryContainer = Color(0xFFFAFAFA),
    background = Color(0xFF000000), onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF0D0D0F), onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF1C1C1E), onSurfaceVariant = Color(0xFF8E8E93),
    surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1C1C1E), surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceContainerHighest = Color(0xFF3A3A3C), surfaceBright = Color(0xFF2C2C2E),
    surfaceDim = Color(0xFF0D0D0F), surfaceTint = Color.Transparent,
    outline = Color(0xFF636366), outlineVariant = Color(0xFF38383A),
    inverseSurface = Color(0xFFE5E5EA), inverseOnSurface = Color(0xFF1C1C1E),
    inversePrimary = Color(0xFF2C2C2E),
    error = Color(0xFFFAFAFA), onError = Color(0xFF111111),
    errorContainer = Color(0xFF3A3A3C), onErrorContainer = Color(0xFFFAFAFA),
    primaryFixed = Color(0xFFFAFAFA), primaryFixedDim = Color(0xFFD1D1D6),
    onPrimaryFixed = Color(0xFF111111), onPrimaryFixedVariant = Color(0xFF2C2C2E),
    secondaryFixed = Color(0xFFE5E5EA), secondaryFixedDim = Color(0xFFD1D1D6),
    onSecondaryFixed = Color(0xFF111111), onSecondaryFixedVariant = Color(0xFF2C2C2E),
    tertiaryFixed = Color(0xFFFAFAFA), tertiaryFixedDim = Color(0xFFFAFAFA),
    onTertiaryFixed = Color(0xFF111111), onTertiaryFixedVariant = Color(0xFF2C2C2E),
)

private val BaseLightColorScheme = lightColorScheme(
    primary = Color(0xFF111111), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E5EA), onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF3A3A3C), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5E5EA), onSecondaryContainer = Color(0xFF111111),
    tertiary = Color(0xFF2C2C2E), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE5E5EA), onTertiaryContainer = Color(0xFF111111),
    background = Color(0xFFFFFFFF), onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF2F2F7), onSurfaceVariant = Color(0xFF6E6E73),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7F7FA),
    surfaceContainer = Color(0xFFF2F2F7), surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceContainerHighest = Color(0xFFD1D1D6), surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE5E5EA), surfaceTint = Color.Transparent,
    outline = Color(0xFF8E8E93), outlineVariant = Color(0xFFD1D1D6),
    inverseSurface = Color(0xFF1C1C1E), inverseOnSurface = Color(0xFFF2F2F7),
    inversePrimary = Color(0xFFF2F2F7),
    error = Color(0xFF2C2C2E), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFE5E5EA), onErrorContainer = Color(0xFF111111),
    primaryFixed = Color(0xFF111111), primaryFixedDim = Color(0xFF2C2C2E),
    onPrimaryFixed = Color(0xFFFFFFFF), onPrimaryFixedVariant = Color(0xFFE5E5EA),
    secondaryFixed = Color(0xFF2C2C2E), secondaryFixedDim = Color(0xFF3A3A3C),
    onSecondaryFixed = Color(0xFFFFFFFF), onSecondaryFixedVariant = Color(0xFFE5E5EA),
    tertiaryFixed = Color(0xFF111111), tertiaryFixedDim = Color(0xFF111111),
    onTertiaryFixed = Color(0xFFFFFFFF), onTertiaryFixedVariant = Color(0xFFE5E5EA),
)

// The page, surface and line colours come from the shared palette, so every screen draws from one set.
val DarkColorScheme = BaseDarkColorScheme.copy(
    background = DarkPalette.background, surface = DarkPalette.surface,
    surfaceVariant = DarkPalette.surfaceVariant, onSurfaceVariant = DarkPalette.onSurfaceVariant,
    outline = DarkPalette.outline,
)

val LightColorScheme = BaseLightColorScheme.copy(
    background = LightPalette.background, surface = LightPalette.surface,
    surfaceVariant = LightPalette.surfaceVariant, onSurfaceVariant = LightPalette.onSurfaceVariant,
    outline = LightPalette.outline,
)

/**
 * The Vibrant theme's page for an [accent]: the accent's own hue, much darker, so the page is
 * plainly that colour and white text still reads on it. A grey accent gives a dark grey.
 */
fun vibrantBackground(accent: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    hsv[1] = if (hsv[1] < 0.08f) hsv[1] else hsv[1].coerceIn(0.45f, 0.88f)
    hsv[2] = (hsv[2] * VIBRANT_DARKEN).coerceIn(VIBRANT_MIN_VALUE, VIBRANT_MAX_VALUE)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private const val VIBRANT_DARKEN = 0.22134f
private const val VIBRANT_MIN_VALUE = 0.08568f
private const val VIBRANT_MAX_VALUE = 0.16422f

/** The Vibrant theme: Dark's light text, on [background] in place of black, the surfaces lifted off it by Dark's steps. */
fun vibrantColorScheme(background: Color): ColorScheme = DarkColorScheme.copy(
    background = background,
    surface = lerp(background, Color.White, 0.05f),
    surfaceDim = lerp(background, Color.White, 0.03f),
    surfaceVariant = lerp(background, Color.White, 0.12f),
    surfaceContainerLowest = background,
    surfaceContainerLow = lerp(background, Color.White, 0.06f),
    surfaceContainer = lerp(background, Color.White, 0.10f),
    surfaceContainerHigh = lerp(background, Color.White, 0.16f),
    surfaceContainerHighest = lerp(background, Color.White, 0.22f),
    surfaceBright = lerp(background, Color.White, 0.16f),
    primaryContainer = lerp(background, Color.White, 0.16f),
    secondaryContainer = lerp(background, Color.White, 0.16f),
    tertiaryContainer = lerp(background, Color.White, 0.16f),
    onSurfaceVariant = lerp(background, Color.White, 0.70f),
    outline = lerp(background, Color.White, 0.36f),
    outlineVariant = lerp(background, Color.White, 0.18f),
)

/** True while the app wears the Vibrant theme: pages that draw their own black can take the theme's page instead. */
val LocalMeloVibrant = staticCompositionLocalOf { false }

/** Every role of [from] moved [t] of the way to [to]. */
private fun lerpScheme(from: ColorScheme, to: ColorScheme, t: Float): ColorScheme = when {
    t <= 0f -> from
    t >= 1f -> to
    else -> from.copy(
        primary = lerp(from.primary, to.primary, t), onPrimary = lerp(from.onPrimary, to.onPrimary, t),
        primaryContainer = lerp(from.primaryContainer, to.primaryContainer, t),
        onPrimaryContainer = lerp(from.onPrimaryContainer, to.onPrimaryContainer, t),
        inversePrimary = lerp(from.inversePrimary, to.inversePrimary, t),
        secondary = lerp(from.secondary, to.secondary, t), onSecondary = lerp(from.onSecondary, to.onSecondary, t),
        secondaryContainer = lerp(from.secondaryContainer, to.secondaryContainer, t),
        onSecondaryContainer = lerp(from.onSecondaryContainer, to.onSecondaryContainer, t),
        tertiary = lerp(from.tertiary, to.tertiary, t), onTertiary = lerp(from.onTertiary, to.onTertiary, t),
        tertiaryContainer = lerp(from.tertiaryContainer, to.tertiaryContainer, t),
        onTertiaryContainer = lerp(from.onTertiaryContainer, to.onTertiaryContainer, t),
        background = lerp(from.background, to.background, t), onBackground = lerp(from.onBackground, to.onBackground, t),
        surface = lerp(from.surface, to.surface, t), onSurface = lerp(from.onSurface, to.onSurface, t),
        surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, t),
        onSurfaceVariant = lerp(from.onSurfaceVariant, to.onSurfaceVariant, t),
        inverseSurface = lerp(from.inverseSurface, to.inverseSurface, t),
        inverseOnSurface = lerp(from.inverseOnSurface, to.inverseOnSurface, t),
        error = lerp(from.error, to.error, t), onError = lerp(from.onError, to.onError, t),
        errorContainer = lerp(from.errorContainer, to.errorContainer, t),
        onErrorContainer = lerp(from.onErrorContainer, to.onErrorContainer, t),
        outline = lerp(from.outline, to.outline, t), outlineVariant = lerp(from.outlineVariant, to.outlineVariant, t),
        scrim = lerp(from.scrim, to.scrim, t),
        surfaceBright = lerp(from.surfaceBright, to.surfaceBright, t),
        surfaceDim = lerp(from.surfaceDim, to.surfaceDim, t),
        surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, t),
        surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, t),
        surfaceContainerHighest = lerp(from.surfaceContainerHighest, to.surfaceContainerHighest, t),
        surfaceContainerLow = lerp(from.surfaceContainerLow, to.surfaceContainerLow, t),
        surfaceContainerLowest = lerp(from.surfaceContainerLowest, to.surfaceContainerLowest, t),
    )
}

/**
 * Melo's theme. The interface stays monochrome, except in the Vibrant theme, where
 * [vibrantAccent] (the playing song's colour) is darkened into the page behind everything.
 *
 * A change between light and dark, or into and out of Vibrant, crossfades every colour over
 * [MeloMotion.ChromeToneMillis] instead of cutting, and a
 * press anywhere shows [MeloPressHighlight] in place of Android's ripple.
 *
 * In the Material [design] (the Google Quick Theme) the app is Material 3 / Material You instead:
 * the wallpaper's colours on Android 12 and later (Material's baseline before that), or, with
 * Vibrant on, a scheme drawn from the playing song's artwork ([songScheme]); Material's type and
 * shape scales; Material Expressive motion; and the standard ripple. Switching design crossfades
 * the colours the same way, and everything that reads [LocalMeloDesign] or [MeloDesign.active]
 * swaps with it, with no restart.
 *
 * In the Neo-Brutalism [design] the app has layouts of its own, drawn in [brutalColorScheme]
 * (off-white paper or warm black, with ink and yellow), [BrutalTypography] and square corners. Light and dark follow the theme
 * setting; Vibrant gives the dark variant, since the theme's colours are its own.
 */
@Composable
fun MeloTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    vibrantAccent: Color? = null,
    @Suppress("UNUSED_PARAMETER") colorSchemePairOverride: ColorSchemePair? = null,
    design: MeloDesign = MeloDesign.MELO,
    songScheme: ColorSchemePair? = null,
    content: @Composable () -> Unit
) {
    // Plain values (motion tokens, layout corners) follow the design through this state.
    if (MeloDesign.active != design) MeloDesign.active = design
    // The home screen widgets follow the design too; they redraw when it changes.
    val widgetContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.LaunchedEffect(design) {
        `in`.melo.widget.WidgetDesign.onDesignChanged(widgetContext, design.key)
    }
    val material = design == MeloDesign.MATERIAL
    val brutal = design == MeloDesign.BRUTAL
    val reducedMotion = `in`.melo.presentation.utils.observeReducedMotion()
    // In the Material design Vibrant does not repaint the page: the song's own Material scheme does.
    // Neo-Brutalism keeps its own paper and accents, so Vibrant only makes it dark.
    val vibrant = vibrantAccent != null && !material && !brutal
    val dark = darkTheme || vibrant || (brutal && vibrantAccent != null)
    val tone by animateFloatAsState(
        targetValue = if (dark) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(MeloMotion.ChromeToneMillis, easing = MeloMotion.Easing),
        label = "meloThemeTone",
    )
    // The Vibrant page eases from one song's colour to the next rather than cutting.
    val vibrantPage by animateColorAsState(
        targetValue = vibrantAccent?.let(::vibrantBackground) ?: DarkColorScheme.background,
        animationSpec = if (reducedMotion) snap() else tween(MeloMotion.Slow, easing = MeloMotion.Easing),
        label = "meloVibrantPage",
    )
    val vibrantShown by animateFloatAsState(
        targetValue = if (vibrant) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(MeloMotion.ChromeToneMillis, easing = MeloMotion.Easing),
        label = "meloVibrantShown",
    )
    val materialShown by animateFloatAsState(
        targetValue = if (material) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(MeloMotion.ChromeToneMillis, easing = MeloMotion.Easing),
        label = "meloMaterialShown",
    )
    val brutalShown by animateFloatAsState(
        targetValue = if (brutal) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(MeloMotion.ChromeToneMillis, easing = MeloMotion.Easing),
        label = "meloBrutalShown",
    )
    val context = LocalContext.current
    val materialLight = remember(context, songScheme, vibrantAccent != null) {
        (if (vibrantAccent != null) songScheme?.light else null) ?: materialColorScheme(context, dark = false)
    }
    val materialDark = remember(context, songScheme, vibrantAccent != null) {
        (if (vibrantAccent != null) songScheme?.dark else null) ?: materialColorScheme(context, dark = true)
    }
    val darkScheme = if (vibrantShown <= 0f) DarkColorScheme
    else lerpScheme(DarkColorScheme, vibrantColorScheme(vibrantPage), vibrantShown)
    val meloScheme = lerpScheme(LightColorScheme, darkScheme, tone)
    val designScheme = if (materialShown <= 0f) meloScheme
    else lerpScheme(meloScheme, lerpScheme(materialLight, materialDark, tone), materialShown)
    val finalColorScheme = if (brutalShown <= 0f) designScheme
    else lerpScheme(designScheme, lerpScheme(brutalColorScheme(dark = false), brutalColorScheme(dark = true), tone), brutalShown)

    val page = if (material) (if (dark) materialDark else materialLight).background
    else if (brutal) brutalColorScheme(dark).background
    else if (dark) darkScheme.background else LightColorScheme.background
    MeloStatusBarStyle(color = page, navigationColor = page)

    CompositionLocalProvider(
        LocalMeloDarkTheme provides dark,
        LocalMeloVibrant provides vibrant,
        LocalMeloDesign provides design,
        `in`.melo.sharedui.components.LocalRipplePress provides (design == MeloDesign.MATERIAL),
        `in`.melo.presentation.utils.LocalReducedMotion provides reducedMotion
    ) {
        // One MaterialTheme for both designs, so switching keeps every screen's state.
        MaterialTheme(
            colorScheme = finalColorScheme,
            motionScheme = if (material) MotionScheme.expressive() else MotionScheme.standard(),
            typography = if (material) MaterialTypography else if (brutal) BrutalTypography else Typography,
            shapes = if (material) MaterialShapeScale.shapes else if (brutal) BrutalTokens.shapes else Shapes,
        ) {
            CompositionLocalProvider(
                LocalIndication provides if (material) {
                    // Material's standard ripple.
                    androidx.compose.material3.ripple()
                } else {
                    MeloPressHighlight(
                        // Neo-Brutalism presses in its own ink, so the wash is warm, not grey.
                        color = if (brutal) brutalColorScheme(dark).outline else if (dark) Color.White else Color.Black,
                        reducedMotion = reducedMotion,
                    )
                },
                // Google's and Neo-Brutalism's placeholders are still, solid blocks.
                `in`.melo.sharedui.components.LocalSkeletonTones provides if (material) {
                    finalColorScheme.surfaceContainerHigh to finalColorScheme.surfaceContainerHigh
                } else if (brutal) {
                    finalColorScheme.surfaceVariant to finalColorScheme.surfaceVariant
                } else null,
                content = content,
            )
        }
    }
}
