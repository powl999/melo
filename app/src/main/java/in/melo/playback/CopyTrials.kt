/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.addons.ResolvedStream

/** Why a copy was refused. [passing] is trouble that says little against the file, such as a lost connection. */
internal data class CopyRefusal(val why: String, val status: Int? = null, val retryAfterMs: Long? = null, val passing: Boolean = false)

/** What came of trying one copy. */
internal sealed interface CopyTrial<out P> {
    data class Proved<P>(val proof: P) : CopyTrial<P>
    data class Refused(val refusal: CopyRefusal) : CopyTrial<Nothing>
    /** Nothing against the copy, but no other is wanted either. */
    data object Enough : CopyTrial<Nothing>
}

/**
 * Tries one copy after another until one proves itself. A refused one is opened once more when its
 * link looks expired and a new one can be had; then it is rejected, so [find] answers with the next
 * best: another row, another add-on, or the lossy fallback.
 */
internal object CopyTrials {
    /** Files opened for one play of a track, fresh links included. */
    const val MOST = 4

    /** Whether [status] is one a signed link that ran out, or a server with a passing fault, answers with. */
    fun mayHaveExpired(status: Int?): Boolean = status in EXPIRED || (status != null && status >= 500)

    suspend fun <P> run(
        first: ResolvedStream?,
        find: suspend () -> ResolvedStream?,
        prove: suspend (ResolvedStream) -> CopyTrial<P>,
        renew: suspend (ResolvedStream) -> ResolvedStream?,
        reject: (ResolvedStream, CopyRefusal) -> Unit,
        /** False once the track is no longer playing or the phone is offline: that is not held against the copy. */
        stillWanted: () -> Boolean,
    ): Pair<ResolvedStream, P>? {
        val renewed = HashSet<String>()
        var copy = first ?: find()
        var tried = 0
        while (copy != null) {
            val refusal = when (val trial = prove(copy)) {
                is CopyTrial.Proved -> return copy to trial.proof
                CopyTrial.Enough -> return null
                is CopyTrial.Refused -> trial.refusal
            }
            if (!stillWanted()) return null
            tried++
            // The same address again would only be refused again.
            val fresh = if (tried < MOST && mayHaveExpired(refusal.status) && renewed.add("${copy.addonId}|${copy.trackId}"))
                renew(copy)?.takeIf { it.stream.url != copy?.stream?.url } else null
            if (fresh == null) reject(copy, refusal)
            if (tried >= MOST) return null
            copy = fresh ?: find()
        }
        return null
    }

    private val EXPIRED = setOf(401, 403, 404, 408, 410, 425)
}
