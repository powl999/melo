package `in`.melo.auto

import `in`.melo.auto.QueueSync.Op
import `in`.melo.auto.QueueSync.Wanted
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueSyncTest {
    /** Applies [ops] to a queue of names, as the player would. */
    private fun apply(queue: List<String>, ops: List<Op>): List<String> {
        val q = queue.toMutableList()
        for (op in ops) when (op) {
            is Op.Remove -> q.removeAt(op.index)
            is Op.Move -> q.add(op.to, q.removeAt(op.from))
            is Op.Insert -> q.add(op.at, op.wanted.uri)
        }
        return q
    }

    private val queue = listOf("a", "b", "c", "d", "e", "f")
    private fun w(i: Int) = Wanted(queue[i], i, queued = false)

    @Test
    fun removesWhatIsNoLongerWanted() {
        // playing b; Spotify was shown c d e f and drops d
        val ops = QueueSync.plan(queue.size, 1, listOf(2, 3, 4, 5), listOf(w(2), w(4), w(5)))
        assertEquals(listOf("a", "b", "c", "e", "f"), apply(queue, ops))
    }

    @Test
    fun takesTheWantedOrder() {
        val ops = QueueSync.plan(queue.size, 1, listOf(2, 3, 4, 5), listOf(w(5), w(2), w(4), w(3)))
        assertEquals(listOf("a", "b", "f", "c", "e", "d"), apply(queue, ops))
    }

    @Test
    fun removeMoveAndAddTogether() {
        val ops = QueueSync.plan(queue.size, 1, listOf(2, 3, 4, 5),
            listOf(w(4), Wanted("x", null, queued = true), w(2)))
        assertEquals(listOf("a", "b", "e", "x", "c"), apply(queue, ops))
    }

    @Test
    fun songsSpotifyWasNotShownStayBehind() {
        // e is not a Spotify track (not shown): it stays, after the wanted ones
        val ops = QueueSync.plan(queue.size, 1, listOf(2, 3, 5), listOf(w(3), w(2), w(5)))
        assertEquals(listOf("a", "b", "d", "c", "f", "e"), apply(queue, ops))
    }

    @Test
    fun anUnchangedListChangesNothing() {
        assertEquals(emptyList<Op>(), QueueSync.plan(queue.size, 1, listOf(2, 3, 4, 5), listOf(w(2), w(3), w(4), w(5))))
    }

    @Test
    fun theCurrentSongAndDuplicatesAreIgnored() {
        val ops = QueueSync.plan(queue.size, 1, listOf(2, 3), listOf(w(1), w(3), w(3), w(2)))
        assertEquals(listOf("a", "b", "d", "c", "e", "f"), apply(queue, ops))
    }

    @Test
    fun uidsCarryTheIndex() {
        assertEquals(12, QueueSync.indexOfUid("q12abc123"))
        assertEquals(3, QueueSync.indexOfUid("c3xyzxyz"))
        assertEquals(null, QueueSync.indexOfUid("8f2a91c0d3e4"))
    }
}
