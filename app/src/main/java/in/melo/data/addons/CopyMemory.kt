/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.addons

import java.util.concurrent.ConcurrentHashMap

/**
 * What earlier lookups learned, and for how long it stands: the row each track matched, the tracks
 * nobody held, and the rows and sources that are left alone for a while after they failed.
 */
internal class CopyMemory(private val now: () -> Long = System::currentTimeMillis) {
    class Match(val addonId: String, val row: AddonTrack, val until: Long)
    private class Rest(val trackKey: String, val until: Long)

    private val matched = ConcurrentHashMap<String, Match>()
    private val missed = ConcurrentHashMap<String, Long>()
    private val resting = ConcurrentHashMap<String, Rest>()
    private val quiet = ConcurrentHashMap<String, Long>()

    /** The row [key] matched, so playing it again costs one stream call and no search. */
    fun match(key: String): Match? = matched[key]?.let { match ->
        match.takeIf { now() < it.until }.also { if (it == null) matched.remove(key, match) }
    }

    /**
     * A lossless row is kept for good. A lossy one is second best, so it stands no longer than a miss
     * would, and only for a moment when a source that may hold the lossless one was not heard ([settled]).
     */
    fun remember(key: String, addonId: String, row: AddonTrack, lossy: Boolean, settled: Boolean) {
        val until = when {
            !lossy -> Long.MAX_VALUE
            settled -> now() + MISS_TTL_MS
            else -> now() + UNREACHED_TTL_MS
        }
        matched[key] = Match(addonId, row, until)
    }

    fun forgetMatch(key: String) { matched.remove(key) }

    /** Nobody held [key]. A source that was not heard said nothing about the track, so it is asked again soon. */
    fun miss(key: String, settled: Boolean) { missed[key] = now() + if (settled) MISS_TTL_MS else UNREACHED_TTL_MS }

    /** How much longer a miss of [key] stands; 0 when it may be looked for. */
    fun missLeftMs(key: String): Long {
        val left = (missed[key] ?: return 0) - now()
        if (left <= 0) missed.remove(key)
        return left.coerceAtLeast(0)
    }

    fun forgetMiss(key: String) { missed.remove(key) }

    /** Leaves one row alone for [forMs], after its file was refused while it was wanted for [trackKey]. */
    fun rest(trackKey: String, addonId: String, rowId: String, forMs: Long) {
        resting[rowKey(addonId, rowId)] = Rest(trackKey, now() + forMs)
        matched[trackKey]?.let { if (it.addonId == addonId && it.row.id == rowId) matched.remove(trackKey, it) }
    }

    fun isResting(addonId: String, rowId: String): Boolean {
        val key = rowKey(addonId, rowId)
        val rest = resting[key] ?: return false
        if (now() < rest.until) return true
        resting.remove(key, rest)
        return false
    }

    /** Lets every row refused for [trackKey] be tried again: the listener asked by hand. */
    fun wake(trackKey: String) { resting.values.removeAll { it.trackKey == trackKey } }

    /** The source asked for a break: nothing is asked of it until then. */
    fun quiet(addonId: String, forMs: Long) { quiet[addonId] = now() + forMs }

    fun isQuiet(addonId: String): Boolean = (quiet[addonId] ?: 0L) > now()

    private fun rowKey(addonId: String, rowId: String) = "$addonId|$rowId"

    companion object {
        /** How long "nobody has it" stands, so skipping back and forth does not search again. */
        const val MISS_TTL_MS = 10 * 60 * 1000L
        const val UNREACHED_TTL_MS = 20 * 1000L
        /** How long a row whose file was refused is passed over, and one whose trouble looked passing. */
        const val REFUSED_REST_MS = 10 * 60 * 1000L
        const val PASSING_REST_MS = 2 * 60 * 1000L
        const val QUIET_MS = 60 * 1000L
        const val MOST_QUIET_MS = 60 * 60 * 1000L
    }
}
