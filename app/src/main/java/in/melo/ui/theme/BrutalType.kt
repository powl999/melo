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
import androidx.compose.ui.unit.sp
import `in`.melo.R

/*
 * The Neo-Brutalism theme's type: Google Sans Flex with its width axis in use. Names that stand
 * alone are set as wide as their line allows (see StretchText); rows and running text keep one
 * width. Letters the font has no glyph for come from the phone's own fonts.
 */

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, drawn: Int = weight, width: Float = 100f, optical: Float = 16f) = Font(
    R.font.gflex_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(drawn),
        FontVariation.width(width),
        FontVariation.Setting("opsz", optical),
        FontVariation.Setting("ROND", 0f),
    ),
)

/** Running text, rows, buttons and labels. Running text is drawn a touch heavier than regular, to stand beside thick lines. */
val BrutalFlex = FontFamily(
    flex(400, drawn = 450), flex(500, drawn = 550), flex(600, drawn = 650), flex(700), flex(800), flex(900),
)

/** Section headings: heavy and a little wide. */
val BrutalHeadingFlex = FontFamily(flex(900, width = 118f, optical = 24f))

/** A section heading that does not fit its line. */
val BrutalHeadingFlexNarrow = FontFamily(flex(900, width = 100f, optical = 24f))

/** The widths a name can be set in, widest first. */
val BrutalWidths: List<Int> = listOf(151, 142, 133, 124, 115, 106, 97, 88, 79, 70, 60, 50)

/** The weight of every stretched name. */
val BrutalNameWeight = FontWeight(950)

private val nameFamilies = BrutalWidths.associateWith { FontFamily(flex(950, width = it.toFloat(), optical = 48f)) }

/** The family a stretched name is drawn in at [width], one of [BrutalWidths]. */
fun brutalNameFamily(width: Int): FontFamily = nameFamilies.getValue(width)

/** The widths a Speed Dial name can take: it only ever gets narrower. */
val BrutalLabelWidths: List<Int> = listOf(100, 85, 70)

private val labelFamilies = BrutalLabelWidths.associateWith { FontFamily(flex(700, width = it.toFloat())) }

fun brutalLabelFamily(width: Int): FontFamily = labelFamilies.getValue(width)

private fun TextStyle.set(family: FontFamily, weight: Int, size: Int, line: Int) =
    copy(fontFamily = family, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp)

/** The type scale. Figures in labels are all one width, so times and counts do not shift. */
fun brutalTypography(base: Typography): Typography = base.copy(
    displayLarge = base.displayLarge.set(BrutalHeadingFlex, 900, 52, 58),
    displayMedium = base.displayMedium.set(BrutalHeadingFlex, 900, 46, 52),
    displaySmall = base.displaySmall.set(BrutalHeadingFlex, 900, 34, 38),
    headlineLarge = base.headlineLarge.set(BrutalHeadingFlex, 900, 34, 38),
    headlineMedium = base.headlineMedium.set(BrutalHeadingFlex, 900, 28, 32),
    headlineSmall = base.headlineSmall.set(BrutalHeadingFlex, 900, 24, 28),
    titleLarge = base.titleLarge.set(BrutalHeadingFlex, 900, 20, 24),
    titleMedium = base.titleMedium.set(BrutalFlex, 800, 16, 20),
    titleSmall = base.titleSmall.set(BrutalFlex, 800, 14, 18),
    bodyLarge = base.bodyLarge.set(BrutalFlex, 400, 16, 22),
    bodyMedium = base.bodyMedium.set(BrutalFlex, 400, 14, 19),
    bodySmall = base.bodySmall.set(BrutalFlex, 400, 13, 17),
    labelLarge = base.labelLarge.set(BrutalFlex, 800, 15, 20),
    labelMedium = base.labelMedium.set(BrutalFlex, 700, 13, 16).copy(fontFeatureSettings = "tnum"),
    labelSmall = base.labelSmall.set(BrutalFlex, 700, 12, 16).copy(fontFeatureSettings = "tnum"),
)

/** The sizes of names that stand alone. StretchText sets their width. */
object BrutalNames {
    private fun name(size: Int, line: Int) = TextStyle(
        fontWeight = BrutalNameWeight, fontSize = size.sp, lineHeight = line.sp,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    )

    /** A tab's name. */
    val Page = name(52, 58)
    val Artist = name(56, 62)

    /** An album, playlist, show or section of the library. */
    val Collection = name(46, 52)

    /** The playing song. */
    val Song = name(34, 38)
    val Large = name(30, 36)
    val Small = name(26, 32)

    /** A song's name in a sheet's or the queue's header. */
    val Header = name(20, 24)
}
