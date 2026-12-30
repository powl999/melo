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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import `in`.melo.R

/*
 * The Google theme's type: Google Sans Flex, one variable font. Running text is set plain;
 * headings turn its roundness axis all the way up. Letters it has no glyph for (Devanagari,
 * Cyrillic, Japanese and others) come from the phone's own fonts.
 */

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, round: Boolean) = Font(
    R.font.gflex_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("ROND", if (round) 100f else 0f),
    ),
)

/** Google Sans Flex for running text, rows, buttons and labels. */
val GoogleFlex = FontFamily(listOf(400, 500, 600, 700).map { flex(it, round = false) })

/** The same font fully rounded, for page titles, section headers and lyrics. */
val GoogleFlexRound = FontFamily(listOf(400, 500, 600, 650, 700, 800).map { flex(it, round = true) })

/** The weight of every Google heading. */
val GoogleHeadingWeight = FontWeight(650)

private fun TextStyle.heading() = copy(fontFamily = GoogleFlexRound, fontWeight = GoogleHeadingWeight)
private fun TextStyle.text(weight: FontWeight? = null) = copy(fontFamily = GoogleFlex, fontWeight = weight ?: fontWeight)

/** Material 3's sizes and line heights in Google Sans Flex. */
internal fun googleTypography(base: Typography = Typography()): Typography = base.copy(
    displayLarge = base.displayLarge.heading(),
    displayMedium = base.displayMedium.heading(),
    displaySmall = base.displaySmall.heading(),
    headlineLarge = base.headlineLarge.heading(),
    headlineMedium = base.headlineMedium.heading(),
    headlineSmall = base.headlineSmall.heading(),
    titleLarge = base.titleLarge.heading(),
    titleMedium = base.titleMedium.text(FontWeight.SemiBold),
    titleSmall = base.titleSmall.text(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.text(),
    bodyMedium = base.bodyMedium.text(),
    bodySmall = base.bodySmall.text(),
    labelLarge = base.labelLarge.text(FontWeight.Medium),
    labelMedium = base.labelMedium.text(FontWeight.Medium),
    labelSmall = base.labelSmall.text(FontWeight.Medium),
)
