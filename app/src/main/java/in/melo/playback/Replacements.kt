/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

/**
 * Downloads being made again from another copy. The new file is fetched beside the old one under an id
 * of its own, and takes the old one's place only once it is whole.
 */
internal object Replacements {
    private const val STAGED = "#replacing"

    fun stagedId(trackId: String): String = trackId + STAGED
    fun isStaged(requestId: String): Boolean = requestId.endsWith(STAGED)
    /** The song a request belongs to, staged or not. */
    fun songOf(requestId: String): String = requestId.removeSuffix(STAGED)

    enum class Step { SWAP, WAIT, DROP }

    /**
     * What becomes of a staged file: it takes over when whole, is dropped when it failed, when its song's
     * download was removed or when nobody waits for it any more, and is left to finish otherwise.
     */
    fun next(complete: Boolean, failed: Boolean, waitedFor: Boolean, songKept: Boolean): Step = when {
        !songKept || !waitedFor || failed -> Step.DROP
        complete -> Step.SWAP
        else -> Step.WAIT
    }

    fun encode(waiting: Set<String>): String = waiting.joinToString("\n")
    fun decode(text: String): Set<String> = text.lineSequence().map(String::trim).filter(String::isNotEmpty).toCollection(linkedSetOf())
}
