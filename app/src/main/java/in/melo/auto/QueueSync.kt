package `in`.melo.auto

/**
 * Turns the upcoming list a Spotify app sends (Connect's set_queue: a song removed or moved in its
 * queue view, by the account or a Jam guest) into edits of Melo's own queue. Pure, for tests.
 */
internal object QueueSync {
    /** One entry of the wanted list: [index] is the Melo queue index it stands for, null for a song new to Melo. */
    data class Wanted(val uri: String, val index: Int?, val queued: Boolean)

    sealed interface Op {
        data class Remove(val index: Int) : Op
        data class Move(val from: Int, val to: Int) : Op
        data class Insert(val at: Int, val wanted: Wanted) : Op
    }

    /** The queue index written into a uid by SpotifyConnect.provided: provider letter, index, last six of the id. */
    fun indexOfUid(uid: String): Int? =
        if (uid.length > 7 && uid[0] in "qc") uid.substring(1, uid.length - 6).toIntOrNull() else null

    /**
     * The edits, to be applied in order: [shown] are the queue indices Spotify was shown after
     * [current] (its own tracks only), [wanted] the list it wants there now. Songs shown but no longer
     * wanted are removed; the wanted ones then stand right after the current song in the wanted order.
     */
    fun plan(queueSize: Int, current: Int, shown: List<Int>, wanted: List<Wanted>): List<Op> {
        val ops = ArrayList<Op>()
        val keep = wanted.mapNotNull { it.index }.toSet()
        // positions as tokens (the original index; new songs get negative ones), edited like the queue
        val tokens = (0 until queueSize).toMutableList()
        shown.filter { it > current && it !in keep }.sortedDescending().forEach {
            ops += Op.Remove(it); tokens.removeAt(it)
        }
        val seen = HashSet<Int>()
        var target = current + 1
        for ((k, w) in wanted.withIndex()) {
            if (w.index != null) {
                // a song can only be at one place; an index twice or the current song itself is skipped
                if (w.index <= current || !seen.add(w.index)) continue
                val at = tokens.indexOf(w.index).takeIf { it >= 0 } ?: continue
                if (at != target) { ops += Op.Move(at, target); tokens.add(target, tokens.removeAt(at)) }
            } else {
                ops += Op.Insert(target, w); tokens.add(target, -1 - k)
            }
            target++
        }
        return ops
    }
}
