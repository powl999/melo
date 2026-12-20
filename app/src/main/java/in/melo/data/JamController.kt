package `in`.melo.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The Jam Melo started, shared by the phone and the car screens: started, kept up to date (who
 * joined) and ended from either.
 */
internal object JamController {
    sealed interface State {
        data object Off : State
        data object Starting : State
        data class Live(val session: SpotifyJam.Session) : State
        data class Failed(val message: String) : State
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutable = MutableStateFlow<State>(State.Off)
    val state = mutable.asStateFlow()
    private var watcher: Job? = null

    /** Who added each song to the queue during the Jam, by track id: the queue shows their picture. */
    private val mutableAddedBy = MutableStateFlow<Map<String, SpotifyJam.Member>>(emptyMap())
    val addedBy = mutableAddedBy.asStateFlow()

    /** A guest's song: [username] is what Spotify sends as queued_by. */
    fun noteAdded(trackId: String, username: String) {
        val member = (mutable.value as? State.Live)?.session?.members?.firstOrNull { it.username == username } ?: return
        mutableAddedBy.value = mutableAddedBy.value + (trackId to member)
    }

    /** A song added on Melo itself while a Jam runs: the account's own member. */
    fun noteOwnAdd(trackId: String) {
        val me = (mutable.value as? State.Live)?.session?.members?.firstOrNull { it.isCurrentUser } ?: return
        mutableAddedBy.value = mutableAddedBy.value + (trackId to me)
    }

    /**
     * Counts starts and ends. A start or a refresh still waiting on the network applies its answer
     * only while nothing happened since: an end during either would otherwise bring the Jam back.
     */
    private var generation = 0

    /** Sets [next] only while [expected] is still the current generation. */
    private fun publish(expected: Int, next: State): Boolean = synchronized(this) {
        if (generation != expected) return false
        mutable.value = next
        true
    }

    fun start(context: Context) {
        val mine = synchronized(this) {
            if (mutable.value is State.Live || mutable.value is State.Starting) return
            mutable.value = State.Starting
            ++generation
        }
        val jam = SpotifyJam(context.applicationContext)
        scope.launch {
            val next = try {
                // Melo becomes the account's active Connect device first: the Jam plays where its host plays.
                `in`.melo.auto.SpotifyConnect.acquire(context, CONNECT_HOLDER)
                `in`.melo.auto.SpotifyConnect.claim(context)
                delay(CONNECT_GRACE_MS)
                State.Live(jam.openOrCreate())
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                State.Failed(if (failure is SpotifyFailure && failure.status == 401) "Sign in to Spotify to start a Jam." else "The Jam could not start. Try again.")
            }
            if (!publish(mine, next)) {
                // Ended while it opened: end the one just opened too, and let the device go unless
                // a newer start (same holder name) already holds it again
                if (next is State.Live) runCatching { jam.end(next.session.id) }
                if (synchronized(this@JamController) { generation == mine + 1 }) `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
                return@launch
            }
            if (next is State.Live) watch(jam, mine) else `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
        }
    }

    /** Who is in: read again every few seconds while the Jam is live. */
    private fun watch(jam: SpotifyJam, mine: Int) {
        watcher?.cancel()
        watcher = scope.launch {
            while (isActive) {
                delay(REFRESH_MS)
                val live = mutable.value as? State.Live ?: break
                // current_or_new would open a new Jam if this one ended elsewhere: a different id means it ended.
                val now = runCatching { jam.read() }.getOrNull() ?: continue
                // (the read may have outlasted an end(): then its answer is stale)
                if (now.id == live.session.id) { if (!publish(mine, State.Live(now))) break; continue }
                if (!publish(mine, State.Off)) break
                android.util.Log.i(SpotifyJam.TAG, "Jam ended elsewhere")
                // Only a Jam of our own that the read itself opened; one the account joined is someone else's.
                if (now.isOwner) runCatching { jam.end(now.id) }
                `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
                mutableAddedBy.value = emptyMap()
                break
            }
        }
    }

    fun end(context: Context) {
        val live: State.Live?
        synchronized(this) {
            live = mutable.value as? State.Live
            generation++
            mutable.value = State.Off
        }
        watcher?.cancel()
        `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
        mutableAddedBy.value = emptyMap()
        if (live != null) scope.launch { runCatching { SpotifyJam(context.applicationContext).end(live.session.id) } }
    }

    private const val REFRESH_MS = 5_000L
    private const val CONNECT_HOLDER = "jam"
    /** Time for Melo's device registration before the Jam opens on it. */
    private const val CONNECT_GRACE_MS = 2_500L
}
