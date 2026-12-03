/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.Context
import `in`.melo.R
import `in`.melo.data.youtube.YouTubeFailure
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Tracks the player moved past because they cannot be played, each with the reason the listener is told. */
internal object PlaybackSkips {
    enum class Reason { COPYRIGHT, REGION, AGE, PRIVATE, PREMIUM, PAID, REMOVED, NOT_FOUND, UNAVAILABLE }

    class Skip(val title: String, val reason: Reason, val claimant: String? = null)

    private val mutableSkips = MutableSharedFlow<Skip>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val skips = mutableSkips.asSharedFlow()

    fun announce(skip: Skip) { mutableSkips.tryEmit(skip) }

    /** Why [failure] stops the track, read from its status and the reason Melo wrote for it. */
    fun reasonOf(failure: YouTubeFailure): Pair<Reason, String?> {
        if (failure.status == "NO_MATCH") return Reason.NOT_FOUND to null
        val message = failure.message.orEmpty()
        CLAIMANT.find(message)?.let { return Reason.COPYRIGHT to it.groupValues[1].trim().trimEnd('.') }
        return when {
            COPYRIGHT.containsMatchIn(message) -> Reason.COPYRIGHT
            REGION.containsMatchIn(message) -> Reason.REGION
            AGE.containsMatchIn(message) -> Reason.AGE
            PRIVATE.containsMatchIn(message) -> Reason.PRIVATE
            PREMIUM.containsMatchIn(message) -> Reason.PREMIUM
            PAID.containsMatchIn(message) -> Reason.PAID
            REMOVED.containsMatchIn(message) -> Reason.REMOVED
            else -> Reason.UNAVAILABLE
        } to null
    }

    fun message(context: Context, skip: Skip): String {
        val title = skip.title.ifBlank { context.getString(R.string.playback_skipped_untitled) }
        return when (skip.reason) {
            Reason.COPYRIGHT -> skip.claimant?.let { context.getString(R.string.playback_skipped_copyright_by, title, it) }
                ?: context.getString(R.string.playback_skipped_copyright, title)
            Reason.REGION -> context.getString(R.string.playback_skipped_region, title)
            Reason.AGE -> context.getString(R.string.playback_skipped_age, title)
            Reason.PRIVATE -> context.getString(R.string.playback_skipped_private, title)
            Reason.PREMIUM -> context.getString(R.string.playback_skipped_premium, title)
            Reason.PAID -> context.getString(R.string.playback_skipped_paid, title)
            Reason.REMOVED -> context.getString(R.string.playback_skipped_removed, title)
            Reason.NOT_FOUND -> context.getString(R.string.playback_skipped_not_found, title)
            Reason.UNAVAILABLE -> context.getString(R.string.playback_skipped_unavailable, title)
        }
    }

    private val CLAIMANT = Regex("""copyright claim from (.+)$""", RegexOption.IGNORE_CASE)
    private val COPYRIGHT = Regex("""copyright|claimed content""", RegexOption.IGNORE_CASE)
    private val REGION = Regex("""country|region""", RegexOption.IGNORE_CASE)
    private val AGE = Regex("""age-restricted|age restricted""", RegexOption.IGNORE_CASE)
    private val PRIVATE = Regex("""\bprivate\b""", RegexOption.IGNORE_CASE)
    private val PREMIUM = Regex("""premium""", RegexOption.IGNORE_CASE)
    private val PAID = Regex("""paid content""", RegexOption.IGNORE_CASE)
    private val REMOVED = Regex("""terminated|removed""", RegexOption.IGNORE_CASE)
}
