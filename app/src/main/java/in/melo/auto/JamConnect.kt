package `in`.melo.auto

import android.content.Context
import android.util.Base64
import android.util.Log
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.SpotifyAccount
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Melo as the Spotify Connect device a Jam plays on, while a Jam runs.
 *
 * A Jam's guests add songs to the host's active device: Spotify sends each one to that device as a
 * player command over its dealer socket. So for the Jam, Melo opens the dealer socket, registers
 * itself on the account (connect-state, JSON) as the active device, and answers the commands that
 * reach it: added songs go into Melo's own queue (played, like every Spotify track in Melo,
 * through their YouTube Music match), skips and pauses drive Melo's player.
 *
 * Checked against a real account: the registration is accepted (Melo becomes the active device),
 * and a song added to the Jam reaches Melo as `hm://connect-state/v1/player/command` with
 * endpoint `add_to_queue`; once answered, the guest's request reports SUCCESS.
 */
internal object JamConnect {
    private const val TAG = "MeloJam"
    private const val PING_MS = 30_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().pingInterval(0, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private var connectionId: String? = null
    private var jobs = mutableListOf<Job>()
    private var holding = false

    fun start(context: Context) {
        if (socket != null) return
        val app = context.applicationContext
        if (!holding) { SharedModel.acquire(this); holding = true }
        scope.launch {
            runCatching { open(app) }.onFailure { Log.w(TAG, "connect failed: ${it.javaClass.simpleName}") }
        }
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs.clear()
        socket?.close(1000, null)
        socket = null
        connectionId = null
        if (holding) { SharedModel.release(this); holding = false }
    }

    private suspend fun open(context: Context) {
        val session = SpotifyAccount.require(context)
        val headers = session.headers("spclient.wg.spotify.com")
        socket = client.newWebSocket(Request.Builder().url("wss://dealer.spotify.com/?access_token=${headers.user}").build(),
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) = handle(context, webSocket, text)
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.w(TAG, "dealer failed: ${t.javaClass.simpleName}")
                    if (socket === webSocket) { socket = null; connectionId = null }
                }
            })
        jobs += scope.launch {
            while (isActive) { delay(PING_MS); socket?.send("""{"type":"ping"}""") }
        }
    }

    private fun handle(context: Context, webSocket: WebSocket, text: String) {
        val message = runCatching { JSONObject(text) }.getOrNull() ?: return
        // The first message carries the connection id the device registration needs.
        val id = message.optJSONObject("headers")?.optString("Spotify-Connection-Id").orEmpty()
        if (id.isNotEmpty() && connectionId == null) {
            connectionId = id
            scope.launch { register(context); followPlayer(context) }
            return
        }
        if (message.optString("type") != "request") return
        webSocket.send(JSONObject().put("type", "reply").put("key", message.optString("key"))
            .put("payload", JSONObject().put("success", true)).toString())
        val payload = message.optJSONObject("payload") ?: return
        val compressed = payload.optString("compressed")
        val body = if (compressed.isNotEmpty()) runCatching {
            GZIPInputStream(Base64.decode(compressed, Base64.DEFAULT).inputStream()).readBytes().toString(Charsets.UTF_8)
        }.getOrNull() else payload.toString()
        val root = body?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return
        val command = root.optJSONObject("command") ?: return
        scope.launch { run(context, command) }
    }

    /** What the Jam asks of its player, done by Melo's. */
    private suspend fun run(context: Context, command: JSONObject) {
        val model = SharedModel.get(context)
        val endpoint = command.optString("endpoint")
        Log.i(TAG, "command $endpoint")
        when (endpoint) {
            "add_to_queue" -> {
                val uri = command.optJSONObject("track")?.optString("uri").orEmpty()
                val id = uri.removePrefix("spotify:track:").takeIf { uri.startsWith("spotify:track:") } ?: return
                command.optJSONObject("track")?.optJSONObject("metadata")?.optString("queued_by")
                    ?.takeIf { it.isNotEmpty() }?.let { `in`.melo.data.JamController.noteAdded(uri, it) }
                val track = runCatching { model.resolveSpotifySharedLink("https://open.spotify.com/track/$id") }.getOrNull()
                    ?.takeIf { it.kind == MusicKind.Track } ?: return
                withContext(Dispatchers.Main) {
                    // Nothing playing yet: the first song a guest adds starts the Jam's music.
                    if (model.player.state.value.queue.isEmpty()) model.play(listOf(track), 0)
                    else model.player.addToQueue(listOf(track))
                }
            }
            "skip_next" -> withContext(Dispatchers.Main) { model.ui.nextSong() }
            "skip_prev" -> withContext(Dispatchers.Main) { model.ui.previousSong() }
            "pause" -> withContext(Dispatchers.Main) { model.player.pause() }
            "resume" -> withContext(Dispatchers.Main) { if (!model.player.state.value.playing) model.ui.playPause() }
        }
    }

    /** Keeps the account's view of Melo current: the song playing, so guests see it. */
    private fun followPlayer(context: Context) {
        val model = SharedModel.get(context)
        jobs += scope.launch {
            model.player.state.map { it.track?.id to it.playing }.distinctUntilChanged().collect { register(context) }
        }
    }

    /** Puts Melo's device and player state to Spotify, as the account's active device. */
    private suspend fun register(context: Context) {
        val connection = connectionId ?: return
        val session = SpotifyAccount.require(context)
        val headers = session.headers("spclient.wg.spotify.com")
        val device = session.deviceIdentifier.replace("-", "").take(40)
        val playback = SharedModel.get(context).player.state.value
        val track: Music? = playback.track
        val player = JSONObject()
            .put("is_playing", playback.playing).put("is_paused", !playback.playing)
            .put("position_as_of_timestamp", playback.positionMs.toString())
            .put("timestamp", System.currentTimeMillis().toString())
            .put("duration", (track?.durationMs ?: 0).toString())
            .put("playback_speed", 1.0)
        if (track != null && track.id.startsWith("spotify:track:")) player.put("track", JSONObject().put("uri", track.id))
        val body = JSONObject()
            .put("member_type", "CONNECT_STATE")
            .put("is_active", true)
            .put("put_state_reason", "PLAYER_STATE_CHANGED")
            .put("device", JSONObject()
                .put("device_info", JSONObject()
                    .put("can_play", true).put("volume", 65535).put("name", "Melo")
                    .put("device_type", "SMARTPHONE").put("device_software_version", "Melo").put("spirc_version", "3.2.6")
                    .put("capabilities", JSONObject()
                        .put("can_be_player", true).put("is_controllable", true).put("is_observable", true)
                        .put("supports_transfer_command", true).put("supports_command_request", true).put("command_acks", true)
                        .put("supports_playlist_v2", true).put("supported_types", JSONArray().put("audio/track")).put("volume_steps", 64)))
                .put("player_state", player))
        val request = Request.Builder().url("https://spclient.wg.spotify.com/connect-state/v1/devices/$device")
            .header("Authorization", "Bearer ${headers.user}").header("client-token", headers.client)
            .header("X-Spotify-Connection-Id", connection)
            .put(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        runCatching { client.newCall(request).execute().use { Log.i(TAG, "device state -> ${it.code}") } }
    }
}
