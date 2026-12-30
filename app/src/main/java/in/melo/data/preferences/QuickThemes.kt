/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

/**
 * One-tap looks: each sets the handful of appearance settings that together make a style,
 * and Settings shows which one the settings are in now (or none, once one of them other than
 * the Theme is changed).
 *
 * - Melo: the app as it ships. Dark, liquid glass, the glowing progress bar.
 * - Apple: follows the phone's light or dark, glass, a plain progress line, a floating tab bar,
 *   and a design of its own that keeps Melo's layouts without its gradients: plain pages and one
 *   muted shade of the cover behind the player.
 * - Google: Material 3 / Material You. The whole app switches to Material's design (see
 *   [`in`.melo.ui.theme.MeloDesign]): the wallpaper's colours, light or dark with the phone,
 *   solid Material surfaces, the wavy progress bar and Material's full-width navigation bar.
 * - Neo-Brutalism: the whole app switches to the Neo-Brutalism design (thick ink borders, hard
 *   shadows, bright accents on warm paper), light, solid surfaces, the flat progress bar drawn as a
 *   chunky outlined track, and the floating tab bar.
 */
enum class QuickTheme(val key: String) {
    MELO("melo"),
    APPLE("apple"),
    GOOGLE("google"),
    NEO_BRUTALISM("brutalism"),
    ;

    companion object {
        fun of(key: String?): QuickTheme? = entries.firstOrNull { it.key == key }
    }
}

/** Every setting a Quick Theme writes. */
data class QuickThemeValues(
    val designSystem: String,
    val themeMode: String,
    val surfaceStyle: String,
    val ambientBackground: Boolean,
    val playerProgressStyle: String,
    val homeDialTileStyle: String,
    val navBarStyle: String,
    val playerBackdropStyle: String,
)

object QuickThemes {
    fun values(theme: QuickTheme): QuickThemeValues = when (theme) {
        QuickTheme.MELO -> QuickThemeValues(
            designSystem = AppSettings.DESIGN_MELO,
            themeMode = AppSettings.THEME_DARK,
            surfaceStyle = "glass",
            ambientBackground = true,
            playerProgressStyle = AppSettings.PROGRESS_GLOW,
            homeDialTileStyle = AppSettings.DIAL_TILE_STYLE_GLASS,
            navBarStyle = NavBarStyle.FULL_WIDTH,
            playerBackdropStyle = AppSettings.BACKDROP_BLEND,
        )
        QuickTheme.APPLE -> QuickThemeValues(
            designSystem = AppSettings.DESIGN_APPLE,
            themeMode = AppSettings.THEME_SYSTEM,
            surfaceStyle = "glass",
            ambientBackground = false,
            playerProgressStyle = AppSettings.PROGRESS_PLAIN,
            homeDialTileStyle = AppSettings.DIAL_TILE_STYLE_EDGE,
            navBarStyle = NavBarStyle.DEFAULT,
            playerBackdropStyle = AppSettings.BACKDROP_BLEND,
        )
        QuickTheme.GOOGLE -> QuickThemeValues(
            designSystem = AppSettings.DESIGN_MATERIAL,
            themeMode = AppSettings.THEME_SYSTEM,
            surfaceStyle = "solid",
            ambientBackground = false,
            playerProgressStyle = AppSettings.PROGRESS_WAVE,
            homeDialTileStyle = AppSettings.DIAL_TILE_STYLE_PLAIN,
            navBarStyle = NavBarStyle.FULL_WIDTH,
            playerBackdropStyle = AppSettings.BACKDROP_BLEND,
        )
        QuickTheme.NEO_BRUTALISM -> QuickThemeValues(
            designSystem = AppSettings.DESIGN_BRUTAL,
            themeMode = AppSettings.THEME_LIGHT,
            surfaceStyle = "solid",
            ambientBackground = false,
            playerProgressStyle = AppSettings.PROGRESS_PLAIN,
            homeDialTileStyle = AppSettings.DIAL_TILE_STYLE_PLAIN,
            navBarStyle = NavBarStyle.DEFAULT,
            playerBackdropStyle = AppSettings.BACKDROP_BLEND,
        )
    }

    /** [settings] in a Quick Theme's terms. */
    fun current(settings: AppSettings): QuickThemeValues = QuickThemeValues(
        designSystem = settings.designSystem,
        themeMode = settings.themeMode,
        surfaceStyle = settings.surfaceStyle,
        ambientBackground = settings.ambientBackground,
        playerProgressStyle = settings.playerProgressStyle,
        homeDialTileStyle = settings.homeDialTileStyle,
        navBarStyle = settings.navBarStyle,
        playerBackdropStyle = settings.playerBackdropStyle,
    )

    /**
     * The Quick Theme [settings] are in, or null once any of its settings has been changed. The
     * Theme (system, light, dark, vibrant) is left out: it is picked on top of a style, and Quick
     * Theme is the only place that names the design, so turning Google or Neo-Brutalism dark keeps
     * saying which one is on rather than Custom.
     */
    fun matching(settings: AppSettings): QuickTheme? {
        val now = current(settings).copy(themeMode = "")
        return QuickTheme.entries.firstOrNull { values(it).copy(themeMode = "") == now }
    }

    /**
     * Settings saved while the Apple theme was still Melo's design with some switches changed: whoever
     * was on it moves to the Apple design. Anything else, a customised Apple included, stays as it was.
     */
    fun withAppleDesign(settings: AppSettings): AppSettings {
        if (settings.designSystem != AppSettings.DESIGN_MELO) return settings
        val moved = settings.copy(designSystem = AppSettings.DESIGN_APPLE)
        return if (matching(moved) == QuickTheme.APPLE) moved else settings
    }

    /** [settings] with [theme] applied; everything a Quick Theme does not hold is left as it was. */
    fun apply(settings: AppSettings, theme: QuickTheme): AppSettings {
        val v = values(theme)
        return settings.copy(
            designSystem = v.designSystem,
            themeMode = v.themeMode,
            surfaceStyle = v.surfaceStyle,
            ambientBackground = v.ambientBackground,
            playerProgressStyle = v.playerProgressStyle,
            // Picking a progress bar counts as the person's own choice from here on.
            progressStyleChosen = true,
            homeDialTileStyle = v.homeDialTileStyle,
            navBarStyle = v.navBarStyle,
            playerBackdropStyle = v.playerBackdropStyle,
        )
    }
}
