/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import `in`.melo.data.Music
import `in`.melo.data.addedAtOf
import `in`.melo.data.model.SortOption
import `in`.melo.data.releaseYearOf
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/** Which part of a list of [total] items is on screen, in items: [first] and [last] take in parts of an item. */
internal class ScrollView(val total: Int, val first: Float, val last: Float, val itemSize: Int, val across: Int = 1, private val perRow: Int = 1) {
    private val shown = (last - first).coerceAtLeast(0f)
    private val hidden = (total - shown).coerceAtLeast(0f)

    /** Long enough that a scroll bar saves time. */
    val isLong: Boolean get() = total * perRow >= LONG_LIST && total > shown * LONG_SCREENS

    /** How far the list is scrolled, from 0 at its top to 1 at its end. */
    val fraction: Float get() = if (hidden <= 0f) 0f else (first / hidden).coerceIn(0f, 1f)

    /** Where the list stands once it is scrolled to [fraction]. */
    fun at(fraction: Float): ScrollTarget {
        if (fraction >= 1f) return ScrollTarget((total - 1).coerceAtLeast(0), 0f)
        val place = (fraction.coerceAtLeast(0f) * hidden) / across
        val line = floor(place)
        return ScrollTarget((line * across).toInt().coerceIn(0, (total - 1).coerceAtLeast(0)), place - line)
    }
}

/** An item, and how much of it has gone past the top. */
internal data class ScrollTarget(val index: Int, val within: Float)

/** Builds the view from what a lazy list or grid ([across] items to a line) knows of its first and last items. */
internal fun scrollView(
    total: Int, firstIndex: Int, firstOffset: Int, firstSize: Int, lastIndex: Int, lastShown: Int, lastSize: Int, across: Int = 1, perRow: Int = 1,
): ScrollView {
    fun part(amount: Int, size: Int) = if (size <= 0) 0f else (amount.toFloat() / size).coerceIn(0f, 1f)
    val first = firstIndex + part(firstOffset, firstSize) * across
    val last = lastIndex + 1 - (1f - part(lastShown, lastSize)) * across
    return ScrollView(total, first, last, lastSize, across, perRow)
}

/** The row of [count] the bar stands at. */
internal fun rowAt(fraction: Float, count: Int): Int = (fraction * (count - 1)).roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))

private val Marks = Regex("\\p{Mn}+")

/** The letter a name is filed under: its first letter without its accent, or # for a number or a sign. */
fun indexLetter(name: String): String {
    val first = name.firstOrNull(Char::isLetterOrDigit) ?: return "#"
    if (first.isDigit()) return "#"
    val plain = if (first.code < 0x250) Normalizer.normalize(first.toString(), Normalizer.Form.NFD).replace(Marks, "") else first.toString()
    return plain.uppercase(Locale.ROOT).take(1)
}

/** Writes the month a moment falls in, short: "Mar 2026". */
fun monthLabels(locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()): (Long) -> String {
    val format = DateTimeFormatter.ofPattern("LLL yyyy", locale)
    return { Instant.ofEpochMilli(it).atZone(zone).format(format).replaceFirstChar { first -> first.titlecase(locale) } }
}

/** What a library row sorted by [sort] is filed under: a letter, a month or a year; null where only its number says anything. */
internal fun sortLabel(item: Music, sort: SortOption, firstSeen: Map<String, Long>, month: (Long) -> String): String? = when (sort) {
    SortOption.PlaylistNameAZ, SortOption.PlaylistNameZA, SortOption.AlbumTitleAZ, SortOption.AlbumTitleZA,
    SortOption.ArtistNameAZ, SortOption.ArtistNameZA, SortOption.SongTitleAZ, SortOption.SongTitleZA -> indexLetter(item.title)
    SortOption.AlbumArtist, SortOption.AlbumArtistDesc, SortOption.SongArtist, SortOption.SongArtistDesc -> indexLetter(item.subtitle)
    SortOption.SongAlbum, SortOption.SongAlbumDesc -> indexLetter(item.album)
    SortOption.AlbumReleaseYear, SortOption.AlbumReleaseYearAsc -> releaseYearOf(item)?.toString()
    SortOption.SongDateAdded, SortOption.SongDateAddedAsc -> addedAtOf(item, firstSeen).takeIf { it > 0 }?.let(month)
    else -> null
}

/** The scroll bar's words for [items] sorted by [sort]; [count] is the whole list's length where more is still to be read. */
@Composable
internal fun rememberSortLabels(items: List<Music>, sort: SortOption, firstSeen: Map<String, Long> = emptyMap(), count: Int = 0): ScrollLabels =
    remember(items, sort, firstSeen, count) {
        val month = monthLabels()
        ScrollLabels(items.size, maxOf(count, items.size)) { row -> items.getOrNull(row)?.let { sortLabel(it, sort, firstSeen, month) } }
    }

private const val LONG_LIST = 30
private const val LONG_SCREENS = 3
