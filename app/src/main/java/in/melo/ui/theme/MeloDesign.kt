/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Which design language the app is drawn in.
 *
 * - [MELO]: melo's own look (the Melo Quick Theme): monochrome, glass, iOS-like type, the soft
 *   press wash and iOS timings, with the playing song's colours behind the pages and the player.
 * - [APPLE]: Melo's layouts, type, glass and song accent without its gradients (the Apple Quick
 *   Theme): plain pages, one muted shade of the cover behind the player and neutral player controls.
 * - [MATERIAL]: Material 3 / Material You (the Google Quick Theme): the wallpaper's colours,
 *   Material's type and shape scales, the ripple, Material Expressive motion and the real
 *   Material components in place of melo's own.
 * - [BRUTAL]: Neo-Brutalism (the Neo-Brutalism Quick Theme): layouts of its own, built from
 *   square ruled blocks in flat paper and loud colours, with thick ink lines, hard unblurred
 *   shadows and names set as wide as their line allows (see [BrutalTokens]).
 *
 * State and actions are never duplicated: a screen keeps one entry function whatever the design.
 * The shared components, the motion tokens and the layout shapes read the design and swap what
 * they draw, and a layout may have a Google version in `presentation/material` and a
 * Neo-Brutalism one in `presentation/brutal`, so changing the
 * design at runtime changes the whole app.
 */
enum class MeloDesign(val key: String) {
    MELO("melo"),
    APPLE("apple"),
    MATERIAL("material"),
    BRUTAL("brutal"),
    ;

    companion object {
        fun of(key: String?): MeloDesign = entries.firstOrNull { it.key == key } ?: MELO

        /**
         * The design in force, for code outside composition (the motion tokens and layout shapes,
         * which are plain values). It is snapshot state, so anything that read it while composing,
         * measuring or drawing updates when it changes. [MeloTheme] keeps it in step with the setting.
         */
        var active: MeloDesign by mutableStateOf(MELO)

        /** True while [active] is [MATERIAL]. */
        val material: Boolean get() = active == MATERIAL

        /** True while [active] is [BRUTAL]. */
        val brutal: Boolean get() = active == BRUTAL
    }
}

/** The design the content below is drawn in; see [MeloDesign]. */
val LocalMeloDesign = staticCompositionLocalOf { MeloDesign.MELO }

/** True when the content below is drawn in the Apple look. Everything it does not change is [MeloDesign.MELO]'s. */
@Composable
@ReadOnlyComposable
fun isAppleDesign(): Boolean = LocalMeloDesign.current == MeloDesign.APPLE

/** True when the content below is drawn in Material 3. */
@Composable
@ReadOnlyComposable
fun isMaterialDesign(): Boolean = LocalMeloDesign.current == MeloDesign.MATERIAL

/** True when the content below is drawn in Neo-Brutalism. */
@Composable
@ReadOnlyComposable
fun isBrutalDesign(): Boolean = LocalMeloDesign.current == MeloDesign.BRUTAL

/**
 * Material 3's shape scale, named once so the theme's [Shapes] and the layout's corner tokens
 * (see [MeloLayout]) draw from the same values. These are Material's corner tokens, including
 * the Expressive "increased" steps.
 */
object MaterialShapeScale {
    val None: Dp = 0.dp
    val ExtraSmall: Dp = 4.dp
    val Small: Dp = 8.dp
    val Medium: Dp = 12.dp
    val Large: Dp = 16.dp
    val LargeIncreased: Dp = 20.dp
    val ExtraLarge: Dp = 28.dp
    val ExtraLargeIncreased: Dp = 32.dp
    val ExtraExtraLarge: Dp = 48.dp

    /** The [Shapes] given to Material in the Material design. */
    val shapes: Shapes = Shapes(
        extraSmall = RoundedCornerShape(ExtraSmall),
        small = RoundedCornerShape(Small),
        medium = RoundedCornerShape(Medium),
        large = RoundedCornerShape(Large),
        extraLarge = RoundedCornerShape(ExtraLarge),
    )

    fun rounded(corner: Dp): CornerBasedShape = RoundedCornerShape(corner)

    private val steps = listOf(None, ExtraSmall, Small, Medium, Large, LargeIncreased, ExtraLarge, ExtraLargeIncreased, ExtraExtraLarge)

    /** The step of the scale nearest [corner]; a tie takes the smaller step. */
    fun snap(corner: Dp): Dp = steps.minBy { kotlin.math.abs(it.value - corner.value) }
}

/**
 * A corner Melo set by eye. Under Google it becomes the nearest step of Material's shape scale,
 * so one-off radii (14dp, 18dp, 22dp) line up with the rest of the app; Melo keeps [melo].
 */
fun meloCorner(melo: Dp): Dp = when {
    MeloDesign.material -> MaterialShapeScale.snap(melo)
    MeloDesign.brutal -> BrutalTokens.snap(melo)
    else -> melo
}

/** A plain rounded shape of [meloCorner]; under Neo-Brutalism every corner is square. */
fun meloRounded(melo: Dp): CornerBasedShape =
    if (MeloDesign.brutal) BrutalTokens.shape(melo) else RoundedCornerShape(meloCorner(melo))

/**
 * The Material stand-in for one of Melo's squircles of [radius]: Material has no smoothed
 * corners, so it is a plain rounded corner of the nearest scale step, or a full pill where Melo
 * asks for a corner as large as its 48dp-and-up "make it round" radii.
 */
fun materialCornerShape(radius: Dp): CornerBasedShape =
    if (radius >= MaterialShapeScale.ExtraExtraLarge) RoundedCornerShape(percent = 50)
    else RoundedCornerShape(MaterialShapeScale.snap(radius))

/** Melo's squircle (a smoothed corner); under Google, [materialCornerShape]. */
fun meloSmoothShape(radius: Dp, smoothnessPercent: Int = 60): androidx.compose.ui.graphics.Shape =
    if (MeloDesign.material) materialCornerShape(radius)
    else if (MeloDesign.brutal) BrutalTokens.shape(radius)
    else racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape(radius, smoothnessPercent)

/**
 * Melo's squircle with a radius of its own at each corner, taking the same arguments as the
 * library's AbsoluteSmoothCornerShape so it drops in where one was. Under Neo-Brutalism it is a
 * plain rectangle ([BrutalTokens.snap]); otherwise it is the squircle itself, unchanged. (Callers keep
 * their own Google branch: Google's stand-ins differ from place to place.)
 */
fun meloSquircle(
    cornerRadiusTL: Dp = 0.dp,
    smoothnessAsPercentTL: Int = 60,
    cornerRadiusTR: Dp = 0.dp,
    smoothnessAsPercentTR: Int = 60,
    cornerRadiusBR: Dp = 0.dp,
    smoothnessAsPercentBR: Int = 60,
    cornerRadiusBL: Dp = 0.dp,
    smoothnessAsPercentBL: Int = 60,
): androidx.compose.ui.graphics.Shape =
    if (MeloDesign.brutal) {
        androidx.compose.foundation.shape.AbsoluteRoundedCornerShape(
            topLeft = brutalCornerSize(cornerRadiusTL),
            topRight = brutalCornerSize(cornerRadiusTR),
            bottomRight = brutalCornerSize(cornerRadiusBR),
            bottomLeft = brutalCornerSize(cornerRadiusBL),
        )
    } else {
        racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape(
            cornerRadiusTL = cornerRadiusTL,
            smoothnessAsPercentTL = smoothnessAsPercentTL,
            cornerRadiusTR = cornerRadiusTR,
            smoothnessAsPercentTR = smoothnessAsPercentTR,
            cornerRadiusBR = cornerRadiusBR,
            smoothnessAsPercentBR = smoothnessAsPercentBR,
            cornerRadiusBL = cornerRadiusBL,
            smoothnessAsPercentBL = smoothnessAsPercentBL,
        )
    }

/** [meloSquircle] with one radius at every corner. */
fun meloSquircle(cornerRadius: Dp, smoothnessAsPercent: Int = 60): androidx.compose.ui.graphics.Shape =
    meloSquircle(cornerRadius, smoothnessAsPercent, cornerRadius, smoothnessAsPercent,
        cornerRadius, smoothnessAsPercent, cornerRadius, smoothnessAsPercent)

/** One corner of a Neo-Brutalism shape. */
internal fun brutalCornerSize(melo: Dp): androidx.compose.foundation.shape.CornerSize =
    androidx.compose.foundation.shape.CornerSize(BrutalTokens.snap(melo))

/** A text size Melo set by eye; under Google, the size of [role] in Material's type scale. */
@Composable
@ReadOnlyComposable
fun meloTextSize(melo: androidx.compose.ui.unit.TextUnit, role: androidx.compose.ui.text.TextStyle): androidx.compose.ui.unit.TextUnit =
    if (isMaterialDesign()) role.fontSize else melo

/** A line height Melo set by eye; under Google, the line height of [role]. */
@Composable
@ReadOnlyComposable
fun meloLineHeight(melo: androidx.compose.ui.unit.TextUnit, role: androidx.compose.ui.text.TextStyle): androidx.compose.ui.unit.TextUnit =
    if (isMaterialDesign()) role.lineHeight else melo

/** Where the Material design's colours come from on this phone. */
enum class MaterialColorSource {
    /** Android 12 and later: the colours Android draws from the wallpaper. */
    WALLPAPER,

    /** Older Android: Material's own baseline colours. */
    BASELINE,
    ;

    companion object {
        fun forSdk(sdk: Int): MaterialColorSource =
            if (sdk >= Build.VERSION_CODES.S) WALLPAPER else BASELINE
    }
}

/** The Material design's colours: the wallpaper's where Android offers them, Material's baseline otherwise. */
@android.annotation.SuppressLint("NewApi") // the wallpaper branch is reached only when forSdk(sdk) says Android 12 or later
fun materialColorScheme(context: Context, dark: Boolean, sdk: Int = Build.VERSION.SDK_INT): ColorScheme =
    when (MaterialColorSource.forSdk(sdk)) {
        MaterialColorSource.WALLPAPER ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        MaterialColorSource.BASELINE -> baselineColorScheme(dark)
    }

/** Material 3's baseline scheme (the one in the Material guidelines), light or dark. */
fun baselineColorScheme(dark: Boolean): ColorScheme = if (dark) darkColorScheme() else lightColorScheme()
