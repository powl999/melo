/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import java.util.Locale

/** A song's length as a list shows it: "3:42", or "1:02:07" for a long one. Empty when not known. */
fun trackLength(milliseconds: Long): String {
    if (milliseconds < 1000L) return ""
    val seconds = milliseconds / 1000
    val hours = seconds / 3600
    return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, seconds % 3600 / 60, seconds % 60)
    else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

/** How long a whole list plays, or 0 while some of its [total] tracks or a length is missing. */
fun listLength(lengths: List<Int>, total: Int): Long =
    if (lengths.isEmpty() || lengths.size < total || lengths.any { it <= 0 }) 0L else lengths.sumOf(Int::toLong)

/** [milliseconds] as hours and whole minutes, never less than one minute. */
fun hoursAndMinutes(milliseconds: Long): Pair<Int, Int> {
    val minutes = ((milliseconds + 30_000) / 60_000).coerceAtLeast(1).toInt()
    return minutes / 60 to minutes % 60
}
