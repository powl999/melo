/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import android.content.Context
import android.content.res.Resources
import android.os.Build
import `in`.melo.R
import `in`.melo.data.preferences.SettingsStore
import java.util.Locale

/** The app's resources in the language picked in Melo, for text built outside a screen. */
object Formats {
    @Volatile private var app: Context? = null
    @Volatile private var picked: Pair<String, Resources>? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    internal fun resources(): Resources? {
        val context = app ?: return null
        // From Android 13 the system applies the picked language to the whole app.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context.resources
        val language = SettingsStore.get(context).settings.value.language
        picked?.takeIf { it.first == language }?.let { return it.second }
        return AppLocales.wrap(context).resources.also { picked = language to it }
    }

    internal fun locale(): Locale = resources()?.configuration?.locales?.get(0) ?: Locale.getDefault()
}

fun formatDuration(milliseconds: Long): String {
    if (milliseconds <= 0L) return "00:00"

    val totalSeconds = milliseconds / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

fun formatSongCount(count: Int): String =
    Formats.resources()?.getQuantityString(R.plurals.track_count, count, count)
        ?: if (count == 1) "1 track" else "$count tracks"

fun formatRadioTitle(name: String): String =
    Formats.resources()?.getString(R.string.radio_title, name) ?: "$name Radio"

/** A size in the units of the app's language, such as 512 KB, 48 MB, 1.2 GB or 1,2 Go. */
fun formatByteSize(bytes: Long): String {
    val res = Formats.resources()
    val locale = Formats.locale()
    fun unit(id: Int, english: String) = res?.getString(id) ?: english
    return when {
        bytes >= 1L shl 30 -> String.format(locale, "%.1f %s", bytes / (1L shl 30).toDouble(), unit(R.string.unit_gb, "GB"))
        bytes >= 1L shl 20 -> String.format(locale, "%.0f %s", bytes / (1L shl 20).toDouble(), unit(R.string.unit_mb, "MB"))
        else -> "${bytes / 1024} ${unit(R.string.unit_kb, "KB")}"
    }
}

// The track-count words of every language Melo ships, since counts are stored as display text.
private val storedTrackCount = Regex(
    """^(\d+) (tracks?|titres?|Titel|canci(?:ón|ones)|bran[oi]|faixas?)$""",
    RegexOption.IGNORE_CASE,
)

/** Parses a track count stored as the localized display subtitle. */
fun parseSongCount(subtitle: String): Int? =
    storedTrackCount.matchEntire(subtitle.trim())?.groupValues?.get(1)?.toIntOrNull()

/** Track counts are stored as display text; show them in the current language. */
fun localizeTrackCount(subtitle: String): String =
    parseSongCount(subtitle)?.let(::formatSongCount) ?: subtitle
