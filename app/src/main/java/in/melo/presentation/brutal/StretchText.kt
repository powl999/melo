/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.sp
import `in`.melo.ui.theme.BrutalLabelWidths
import `in`.melo.ui.theme.BrutalNameWeight
import `in`.melo.ui.theme.BrutalWidths
import `in`.melo.ui.theme.brutalLabelFamily
import `in`.melo.ui.theme.brutalNameFamily

/** How a name is set: which of the widths, on how many lines, and at what part of its size. */
data class StretchFit(val width: Int, val lines: Int, val scale: Float)

/** The narrowest a name goes before it takes a second line, where it may have one. */
private const val WRAP_BELOW = 70

private val SCALES = listOf(1f, 0.9f, 0.8f, 0.7f)

/** The first entry that [fits], for a list whose entries fit from some point on; null if none does. */
internal fun <T> firstThatFits(options: List<T>, fits: (T) -> Boolean): T? {
    var low = 0
    var high = options.size
    while (low < high) {
        val middle = (low + high) / 2
        if (fits(options[middle])) high = middle else low = middle + 1
    }
    return options.getOrNull(low)
}

/**
 * The widest setting at which a name [fits]: one line, narrowing; then two lines where
 * [twoLines] allows, wide again; then smaller. The last resort is the narrowest and smallest,
 * which ends in an ellipsis.
 */
fun stretchFit(
    twoLines: Boolean,
    widths: List<Int> = BrutalWidths,
    fits: (StretchFit) -> Boolean,
): StretchFit {
    val lines = if (twoLines) 2 else 1
    val single = if (twoLines) widths.filter { it >= WRAP_BELOW } else widths
    firstThatFits(single) { fits(StretchFit(it, 1, 1f)) }?.let { return StretchFit(it, 1, 1f) }
    if (twoLines) firstThatFits(widths) { fits(StretchFit(it, 2, 1f)) }?.let { return StretchFit(it, 2, 1f) }
    val scale = firstThatFits(SCALES.drop(1)) { fits(StretchFit(widths.last(), lines, it)) } ?: SCALES.last()
    return StretchFit(widths.last(), lines, scale)
}

/** Whether the look's font can draw every letter of [text], so that its width can be changed. */
fun canStretch(text: String): Boolean {
    var at = 0
    while (at < text.length) {
        val point = text.codePointAt(at)
        if (Character.isLetter(point) && Character.UnicodeScript.of(point) != Character.UnicodeScript.LATIN) return false
        at += Character.charCount(point)
    }
    return true
}

/** True where a line of [text] ending at [end] stops between words, not inside one. */
internal fun endsBetweenWords(text: String, end: Int): Boolean =
    end >= text.length || end <= 0 || text[end - 1].isWhitespace() || text[end].isWhitespace() || text[end - 1] in "-–—/"

private fun TextUnit.times(part: Float): TextUnit = if (part == 1f) this else (value * part).sp

/** Lays out [text] in its best setting for [maxWidth] pixels. */
private fun layOut(
    measurer: TextMeasurer, text: String, style: TextStyle, maxWidth: Int, twoLines: Boolean,
    widths: List<Int>, family: (Int) -> FontFamily, plain: FontWeight,
): TextLayoutResult {
    val latin = canStretch(text)
    val room = Constraints(maxWidth = maxWidth.coerceAtLeast(0))
    fun set(fit: StretchFit) = measurer.measure(
        text = text,
        style = style.copy(
            fontFamily = if (latin) family(fit.width) else FontFamily.SansSerif,
            fontWeight = if (latin) style.fontWeight else plain,
            fontSize = style.fontSize.times(fit.scale), lineHeight = style.lineHeight.times(fit.scale),
            hyphens = Hyphens.Auto,
        ),
        overflow = TextOverflow.Ellipsis, maxLines = fit.lines, softWrap = fit.lines > 1, constraints = room,
    )
    val fit = stretchFit(twoLines, if (latin) widths else widths.take(1)) { option ->
        val result = set(option)
        !result.hasVisualOverflow && !result.isLineEllipsized(result.lineCount - 1) &&
            result.multiParagraph.maxIntrinsicWidth.let { option.lines > 1 || it <= maxWidth } &&
            (option.lines == 1 || !latin || result.lineCount == 1 || endsBetweenWords(text, result.getLineEnd(0)))
    }
    return set(fit)
}

@Composable
private fun FittedText(
    text: String, style: TextStyle, modifier: Modifier, color: Color, twoLines: Boolean, heading: Boolean,
    widths: List<Int>, family: (Int) -> FontFamily, plain: FontWeight,
) {
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val ink = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    // The last layout, so drawing does not measure again.
    val held = remember(text, style, twoLines, measurer) { arrayOfNulls<Any>(2) }
    Spacer(
        modifier
            .semantics {
                this.text = AnnotatedString(text)
                if (heading) heading()
            }
            .drawBehind { (held[1] as? TextLayoutResult)?.let { drawText(
                it, color = ink,
                topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - it.size.width else 0f, 0f),
            ) } }
            .layout { measurable, constraints ->
                val width = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity
                val result = (held[1] as? TextLayoutResult)?.takeIf { held[0] == width }
                    ?: layOut(measurer, text, style, width, twoLines, widths, family, plain).also { held[0] = width; held[1] = it }
                val size = constraints.constrain(androidx.compose.ui.unit.IntSize(result.size.width, result.size.height))
                val placeable = measurable.measure(Constraints.fixed(size.width, size.height))
                layout(size.width, size.height) { placeable.place(0, 0) }
            },
    )
}

/**
 * A name that stands alone, set as wide as its line allows. [style] gives its size and line
 * height. A name in another script keeps the phone's own font and gets a second line, or a
 * smaller size, instead.
 */
@Composable
fun StretchText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    twoLines: Boolean = false,
    heading: Boolean = false,
) = FittedText(
    text, style.copy(fontWeight = BrutalNameWeight), modifier, color, twoLines, heading,
    BrutalWidths, ::brutalNameFamily, FontWeight.Black,
)

/** Whether any of [names], set as a [NarrowingText], needs its second line in [width]. */
@Composable
internal fun needsTwoLines(names: List<String>, style: TextStyle, width: Dp): Boolean {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val room = with(LocalDensity.current) { width.roundToPx() }
    return remember(names, style, room, measurer) {
        val narrow = BrutalLabelWidths.last { it >= WRAP_BELOW }
        names.any { name ->
            val family = if (canStretch(name)) brutalLabelFamily(narrow) else FontFamily.SansSerif
            measurer.measure(name, style.copy(fontFamily = family, fontWeight = FontWeight.Bold), softWrap = false, maxLines = 1).size.width > room
        }
    }
}

/** A Speed Dial name: one size, on up to two lines, getting narrower only when it has to. */
@Composable
fun NarrowingText(
    text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, twoLines: Boolean = true,
) = FittedText(
    text, style.copy(fontWeight = FontWeight.Bold), modifier, color, twoLines, false,
    BrutalLabelWidths, ::brutalLabelFamily, FontWeight.Bold,
)
