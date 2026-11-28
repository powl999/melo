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
    private const val RETRY_MS = 3_000L
    private const val RENEW_MS = 45 * 60_000L
    private const val NEXT_LIMIT = 80
    private const val PREV_LIMIT = 10
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().pingInterval(0, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private var connectionId: String? = null
    private var jobs = mutableListOf<Job>()
    private var holding = false
    /** True between start and stop: a dropped dealer socket is opened again while it holds. */
    @Volatile private var running = false
    /** The last command Melo answered, reported back with the next state so its sender sees it done. */
    @Volatile private var lastCommand: Pair<Long, String>? = null
    private var putCounter = 0L

    fun start(context: Context) {
        if (running) return
        running = true
        val app = context.applicationContext
        if (!holding) { SharedModel.acquire(this); holding = true }
        jobs += scope.launch { connect(app) }
        // The account's view of Melo follows its player for the whole Jam (song, queue, play/pause).
        followPlayer(app)
        jobs += scope.launch {
            while (isActive) { delay(PING_MS); socket?.send("""{"type":"ping"}""") }
        }
        // The dealer's access token lapses after about an hour: open the socket again before that.
        jobs += scope.launch {
            while (isActive) { delay(RENEW_MS); if (running) reconnect(app, "renew") }
        }
    }

    private suspend fun connect(context: Context) {
        runCatching { open(context) }.onFailure {
            Log.w(TAG, "connect failed: ${it.javaClass.simpleName}")
            scheduleReconnect(context)
        }
    }

    private fun reconnect(context: Context, why: String) {
        Log.i(TAG, "dealer reopen ($why)")
        val old = socket
        socket = null; connectionId = null
        old?.close(1000, null)
        scope.launch { connect(context) }
    }

    private fun scheduleReconnect(context: Context) {
        if (!running) return
        scope.launch { delay(RETRY_MS); if (running && socket == null) connect(context) }
    }

    fun stop() {
        running = false
        lastCommand = null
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
                    if (socket === webSocket) { socket = null; connectionId = null; scheduleReconnect(context) }
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    Log.i(TAG, "dealer closed $code")
                    if (socket === webSocket) { socket = null; connectionId = null; scheduleReconnect(context) }
                }
            })
    }

    private fun handle(context: Context, webSocket: WebSocket, text: String) {
        val message = runCatching { JSONObject(text) }.getOrNull() ?: return
        // The first message carries the connection id the device registration needs.
        val id = message.optJSONObject("headers")?.optString("Spotify-Connection-Id").orEmpty()
        if (id.isNotEmpty() && connectionId == null && socket === webSocket) {
            connectionId = id
            Log.i(TAG, "dealer connected")
            scope.launch { register(context, "NEW_DEVICE") }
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
        val sender = root.optString("sent_by_device_id")
        root.optLong("message_id", -1L).takeIf { it >= 0 }?.let { lastCommand = it to sender }
        scope.launch {
            runCatching { run(context, command) }.onFailure { Log.w(TAG, "command failed: ${it.javaClass.simpleName}") }
            // Answer with the state after the command, even when nothing changed, so the sender's app settles.
            register(context, "PLAYER_STATE_CHANGED")
        }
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
                val track = runCatching { model.resolveSpotifySharedLink("https://open.spotify.com/track/$id") }
                    .onFailure { Log.w(TAG, "add_to_queue: track lookup failed: ${it.javaClass.simpleName}") }.getOrNull()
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
            model.player.state.map { Triple(it.track?.id, it.playing, upcoming(it).map { entry -> entry.value.id }) }.distinctUntilChanged()
                .collect { register(context, "PLAYER_STATE_CHANGED") }
        }
    }

    /** Puts Melo's device and player state to Spotify, as the account's active device. */
    private suspend fun register(context: Context, reason: String) {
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
            .put("is_buffering", playback.buffering)
            .put("is_system_initiated", false)
            .put("position", "0")
            .put("options", JSONObject().put("shuffling_context", playback.shuffle)
                .put("repeating_context", playback.repeat == androidx.media3.common.Player.REPEAT_MODE_ALL)
                .put("repeating_track", playback.repeat == androidx.media3.common.Player.REPEAT_MODE_ONE))
        if (track != null && track.isSpotify()) player.put("track", provided(track, "context", playback.index))
        // What comes next, as the Jam's members see it: the songs queued (by anyone), then the playlist or album.
        val next = JSONArray()
        upcoming(playback).forEach { (index, music) ->
            next.put(provided(music, if (isQueued(playback, index)) "queue" else "context", index))
        }
        val prev = JSONArray()
        playback.queue.subList(0, playback.index.coerceIn(0, playback.queue.size)).takeLast(PREV_LIMIT)
            .forEachIndexed { offset, music -> if (music.isSpotify()) prev.put(provided(music, "context", offset)) }
        player.put("next_tracks", next).put("prev_tracks", prev)
            .put("queue_revision", next.toString().hashCode().toUInt().toString())
            .put("session_id", "melo-jam").put("playback_id", track?.id?.hashCode()?.toUInt()?.toString(16) ?: "")
            .put("play_origin", JSONObject().put("feature_identifier", "melo").put("device_identifier", device))
        val body = JSONObject()
            .put("member_type", "CONNECT_STATE")
            .put("is_active", true)
            .put("put_state_reason", reason)
            .put("message_id", ++putCounter)
            .put("client_side_timestamp", System.currentTimeMillis().toString())
        if (playback.playing) body.put("started_playing_at", System.currentTimeMillis().minus(playback.positionMs).toString())
        lastCommand?.let { (id, sender) ->
            body.put("last_command_message_id", id)
            if (sender.isNotEmpty()) body.put("last_command_sent_by_device_id", sender)
        }
        body.put("device", JSONObject()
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
        runCatching { client.newCall(request).execute().use { Log.i(TAG, "device state ($reason, ${next.length()} next) -> ${it.code}") } }
            .onFailure { Log.w(TAG, "device state failed: ${it.javaClass.simpleName}") }
    }

    private fun Music.isSpotify() = id.startsWith("spotify:track:")

    /** The songs after the current one that Spotify can show (its own tracks), queued ones first. */
    private fun upcoming(playback: `in`.melo.playback.Playback): List<IndexedValue<Music>> =
        playback.queue.withIndex().drop(playback.index + 1).take(NEXT_LIMIT).filter { it.value.isSpotify() }

    /** The songs right after the current one that someone queued (as the player keeps them, see SpotifyPlayer). */
    private fun isQueued(playback: `in`.melo.playback.Playback, index: Int): Boolean =
        index > playback.index && index <= playback.index + playback.queuedCount

    /** One track as Connect describes it; queued songs carry who added them, so every member's app shows it. */
    private fun provided(music: Music, provider: String, index: Int): JSONObject {
        val metadata = JSONObject()
        if (provider == "queue") {
            metadata.put("is_queued", "true")
            `in`.melo.data.JamController.addedBy.value[music.id]?.let { metadata.put("queued_by", it.username) }
        }
        return JSONObject().put("uri", music.id).put("uid", "${provider[0]}$index${music.id.takeLast(6)}")
            .put("provider", provider).put("metadata", metadata)
    }
}
