/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.addons

import kotlinx.serialization.SerializationException
import java.io.InterruptedIOException

/** What one source did during one lookup, so the log can tell a track it lacks from an answer that never came. */
internal class AddonLook(val name: String) {
    private var searches = 0
    private var rows = 0
    private var titled = 0
    private var fitting = 0
    private var resting = 0
    private val unopened = mutableListOf<String>()

    /** Why the source was not heard, when it was not. Its silence is then no answer about the track. */
    @Volatile var failure: String? = null
        private set

    /** Whether its answer is the last word for now: it was heard, and held back no row refused a while ago. */
    @get:Synchronized val settled: Boolean get() = failure == null && resting == 0

    @Synchronized fun searched(found: Int, sameTitle: Int, sameLength: Int, leftAlone: Int) {
        searches++
        rows += found; titled += sameTitle; fitting += sameLength; resting += leftAlone
    }

    @Synchronized fun notOpened(why: String) { unopened += why }

    fun failed(why: String) { failure = why }

    @get:Synchronized val summary: String get() = failure?.let { "not heard ($it)" } ?: when {
        unopened.isNotEmpty() -> "matched, but would not open (${unopened.distinct().joinToString()})"
        fitting > 0 -> "matched, but nothing usable came of it"
        titled > 0 -> "$titled row(s) of the title and artist, all of another length"
        resting > 0 -> "only $resting row(s) refused a while ago"
        rows > 0 -> "no match among $rows row(s) from $searches search(es)"
        else -> "nothing found in $searches search(es)"
    }
}

private val HTTP_STATUS = Regex("""HTTP \d{3}""")

/** What went wrong, for the log: a status or a kind of failure, never an address, which can hold a key. */
internal fun reasonOf(failure: Throwable): String = when (failure) {
    is AddonNotFound -> "HTTP 404"
    is AddonUnavailable, is AddonException -> failure.message.orEmpty()
    is InterruptedIOException -> "timed out"
    is SerializationException -> "unreadable answer"
    else -> failure.message?.let(HTTP_STATUS::find)?.value ?: failure.javaClass.simpleName
}
