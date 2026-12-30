/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import `in`.melo.sharedui.theme.sharedTypography
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import `in`.melo.R

// Bundled fonts: no network request or Google Play Services needed for typography.
// Bundled SF Pro Display weights, used consistently across Melo.
internal val SfProDisplay = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.Normal),
    Font(R.font.sf_pro_display_medium, FontWeight.Medium),
    Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_display_bold, FontWeight.Bold),
    Font(R.font.sf_pro_display_heavy, FontWeight.ExtraBold),
)

@OptIn(ExperimentalTextApi::class)
val DotMatrixFamily = FontFamily(Font(
    R.font.doto_variable, weight = FontWeight.Bold,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(700), FontVariation.Setting("ROND", 100f)
    )
))

/**
 * The app's sans: SF Pro in melo's design, Google Sans Flex in the Material and Neo-Brutalism designs, so text
 * that names the family itself still follows the theme.
 */
val MeloSans: FontFamily get() = when {
    MeloDesign.material -> GoogleFlex
    MeloDesign.brutal -> BrutalFlex
    else -> SfProDisplay
}

// Compatibility aliases keep existing screens on the same type system.
val GoogleSansRounded: FontFamily get() = MeloSans
val MontserratFamily: FontFamily get() = MeloSans

private fun sans(size: Int, height: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) = TextStyle(
    fontFamily = SfProDisplay, fontSize = size.sp, lineHeight = height.sp,
    fontWeight = weight, letterSpacing = spacing.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

/**
 * Melo's type scale, after the iOS text styles.
 *
 * Big text is bold and drawn slightly tight; small text is drawn at neutral
 * spacing so it stays readable. Each role has one job, so a page title, a
 * section header or a row title is the same size on every screen:
 *
 * - headlineLarge: the large page title (Home, Library, Search).
 * - headlineMedium: a page or sheet title once it is not the large one.
 * - headlineSmall: a section header ("Recently played").
 * - titleLarge: a smaller heading inside a section or card.
 * - titleMedium: a row's or card's title.
 * - titleSmall / labelLarge: emphasised small text and button labels.
 * - bodyLarge / bodyMedium: running text and a row's second line.
 * - bodySmall / labelMedium / labelSmall: captions, metadata and badges.
 */
val Typography = sharedTypography(SfProDisplay)

/** The Neo-Brutalism type scale (see [brutalTypography]). */
val BrutalTypography = brutalTypography(Typography)

/**
 * Material 3's type scale, used in the Material design: the baseline sizes in Google Sans
 * Flex, its headings heavier and rounded (see [googleTypography]).
 */
val MaterialTypography = googleTypography()

/**
 * Font sizes for text that sets its size apart from a [Typography] role, such as a style
 * copied with a new size or text drawn into a share card. Each matches a role's size
 * where one exists.
 */
object MeloTextSize {
    val Badge = 11.sp
    val BadgeLarge = 11.5.sp
    val Caption = 12.sp
    val CaptionLarge = 12.5.sp
    val Label = 13.sp
    val Body = 14.sp
    val Emphasis = 15.sp
    val BodyLarge = 16.sp
    val Title = 17.sp
    val Heading = 20.sp
    /** Monospace room / invite codes (Together). */
    val Code = 26.sp
    val LyricLine = 30.sp
    val Display = 34.sp
}

val ExpTitleTypography = Typography.copy(
    displayLarge = Typography.displayLarge,
    displayMedium = Typography.displayMedium,
    titleMedium = Typography.headlineLarge,
)
