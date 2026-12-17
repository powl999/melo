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

    fun start(context: Context) {
        if (mutable.value is State.Live || mutable.value is State.Starting) return
        mutable.value = State.Starting
        val jam = SpotifyJam(context.applicationContext)
        // Melo becomes the account's active Connect device first: the Jam plays where its host plays.
        `in`.melo.auto.SpotifyConnect.acquire(context, CONNECT_HOLDER)
        `in`.melo.auto.SpotifyConnect.claim(context)
        scope.launch {
            delay(CONNECT_GRACE_MS)
            mutable.value = try {
                State.Live(jam.openOrCreate())
            } catch (failure: Exception) {
                `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
                State.Failed(if (failure is SpotifyFailure && failure.status == 401) "Sign in to Spotify to start a Jam." else "The Jam could not start. Try again.")
            }
            watch(jam)
        }
    }

    /** Who is in: read again every few seconds while the Jam is live. */
    private fun watch(jam: SpotifyJam) {
        watcher?.cancel()
        watcher = scope.launch {
            while (isActive) {
                delay(REFRESH_MS)
                val live = mutable.value as? State.Live ?: break
                // current_or_new would open a new Jam if this one ended elsewhere: a different id means it ended.
                val now = runCatching { jam.read() }.getOrNull() ?: continue
                if (now.id == live.session.id) { mutable.value = State.Live(now); continue }
                android.util.Log.i(SpotifyJam.TAG, "Jam ended elsewhere")
                runCatching { jam.end(now.id) }
                `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
                mutableAddedBy.value = emptyMap()
                mutable.value = State.Off
            }
        }
    }

    fun end(context: Context) {
        val live = mutable.value as? State.Live
        watcher?.cancel()
        mutable.value = State.Off
        `in`.melo.auto.SpotifyConnect.release(CONNECT_HOLDER)
        mutableAddedBy.value = emptyMap()
        if (live != null) scope.launch { runCatching { SpotifyJam(context.applicationContext).end(live.session.id) } }
    }

    private const val REFRESH_MS = 5_000L
    private const val CONNECT_HOLDER = "jam"
    /** Time for Melo's device registration before the Jam opens on it. */
    private const val CONNECT_GRACE_MS = 2_500L
}
