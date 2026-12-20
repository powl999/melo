package `in`.melo.auto

import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.util.Base64
import android.util.Log
import `in`.melo.MeloModel
import `in`.melo.data.JamController
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.SpotifyAccount
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.playback.Playback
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
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Melo as a Spotify Connect device of the signed-in account, while Melo runs.
 *
 * Melo opens Spotify's dealer socket and registers itself (connect-state, JSON): the account's
 * other apps (desktop, web, another phone) list "Melo" among their devices, see what it plays and
 * its queue, and control it. Their commands reach Melo over the dealer socket; Melo's own player
 * does them (every Spotify track plays, as always in Melo, through its YouTube Music match).
 *
 * Active device: Melo claims it when it starts playing, when another app sends it a command, or
 * when a Jam starts on it (a Jam plays where its host plays). When Spotify later names another
 * device as active (someone pressed play there), Melo pauses, as Spotify's own players do.
 *
 * Checked against a real account: the registration is accepted (Melo becomes the active device),
 * and a song added to a Jam reaches Melo as a player command with endpoint `add_to_queue`.
 */
internal object SpotifyConnect {
    private const val TAG = "MeloConnect"
    private const val PING_MS = 30_000L
    private const val RENEW_MS = 45 * 60_000L
    private const val RETRY_MIN_MS = 3_000L
    private const val RETRY_MAX_MS = 120_000L
    /** After Melo claims the active device, cluster updates sent before the claim may still arrive. */
    private const val CLAIM_GRACE_MS = 6_000L
    private const val NEXT_LIMIT = 80
    private const val PREV_LIMIT = 10
    private const val HOLDER_APP = "app"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().pingInterval(0, TimeUnit.SECONDS).build()
    private val holders = HashSet<String>()
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var lastNetwork: Network? = null
    @Volatile private var connecting = false
    @Volatile private var firstNetwork = true
    private var appContext: Context? = null
    private var socket: WebSocket? = null
    private var connectionId: String? = null
    private val jobs = mutableListOf<Job>()
    @Volatile private var running = false
    private var holdingModel = false
    private var initialized = false
    private var retryMs = RETRY_MIN_MS

    /** Melo is the account's active device (as far as Melo knows). */
    @Volatile private var active = false
    /** Spotify itself named Melo as active since the last claim: only then does losing it pause Melo. */
    @Volatile private var confirmed = false
    @Volatile private var claimedAt = 0L
    /** The last command Melo answered, reported back with the next state so its sender sees it done. */
    @Volatile private var lastCommand: Pair<Long, String>? = null
    @Volatile private var currentContext: String? = null
    private var putCounter = 0L

    /** Called as Melo starts (app and playback service): follows the setting, on by default. */
    fun init(context: Context) {
        val app = context.applicationContext
        synchronized(this) { if (initialized) return; initialized = true }
        scope.launch {
            SettingsStore.get(app).settings.map { it.spotifyConnectDevice }.distinctUntilChanged().collect { on ->
                withContext(Dispatchers.Main) { if (on) acquire(app, HOLDER_APP) else release(HOLDER_APP) }
            }
        }
    }

    /** Keeps the Connect device up while [holder] needs it (the app setting, a Jam). */
    @Synchronized fun acquire(context: Context, holder: String) {
        holders.add(holder)
        if (!running) start(context.applicationContext)
    }

    @Synchronized fun release(holder: String) {
        holders.remove(holder)
        if (holders.isEmpty() && running) stop()
    }

    /** Makes Melo the account's active device now (a Jam starting on it, a command it received). */
    fun claim(context: Context) {
        val wasActive = active
        active = true
        if (!wasActive) { confirmed = false; claimedAt = System.currentTimeMillis() }
        scope.launch { register(context.applicationContext, "PLAYER_STATE_CHANGED") }
    }

    private fun start(context: Context) {
        running = true
        retryMs = RETRY_MIN_MS
        if (!holdingModel) { SharedModel.acquire(this); holdingModel = true }
        jobs += scope.launch { connect(context) }
        jobs += scope.launch { followPlayer(context) }
        watchNetwork(context)
        jobs += scope.launch {
            while (isActive) { delay(PING_MS); socket?.send("""{"type":"ping"}""") }
        }
        // The dealer's access token lapses after about an hour: open the socket again before that.
        jobs += scope.launch {
            while (isActive) { delay(RENEW_MS); if (running) reconnect(context, "renew") }
        }
    }

    private fun stop() {
        running = false
        active = false
        confirmed = false
        lastCommand = null
        jobs.forEach { it.cancel() }
        jobs.clear()
        unwatchNetwork()
        socket?.close(1000, null)
        socket = null
        connectionId = null
        if (holdingModel) { SharedModel.release(this); holdingModel = false }
    }

    private suspend fun connect(context: Context) {
        if (connecting || socket != null) return
        connecting = true
        try {
            runCatching { open(context) }.onFailure {
                Log.w(TAG, "connect failed: ${it.javaClass.simpleName}")
                scheduleReconnect(context)
            }
        } finally { connecting = false }
    }

    /** Back online, or on a different network: the old socket is gone or dead, so open one now instead of waiting out the backoff. */
    private fun watchNetwork(context: Context) {
        appContext = context
        firstNetwork = true
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val previous = lastNetwork
                lastNetwork = network
                if (!running || previous == network) return
                Log.i(TAG, "network available")
                retryMs = RETRY_MIN_MS
                // The first call just reports the network Melo started on.
                if (socket == null) scope.launch { connect(context) } else if (!firstNetwork) reconnect(context, "network changed")
                firstNetwork = false
            }
            override fun onLost(network: Network) { if (lastNetwork == network) lastNetwork = null }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback); networkCallback = callback }
            .onFailure { Log.w(TAG, "network watch failed: ${it.javaClass.simpleName}") }
    }

    private fun unwatchNetwork() {
        val callback = networkCallback ?: return
        networkCallback = null
        lastNetwork = null
        runCatching { appContext?.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback) }
    }

    private fun reconnect(context: Context, why: String) {
        Log.i(TAG, "dealer reopen ($why)")
        val old = socket
        socket = null; connectionId = null
        old?.close(1000, null)
        scope.launch { connect(context) }
    }

    /** Signed out or offline: tries again, less often each time. */
    private fun scheduleReconnect(context: Context) {
        if (!running) return
        val wait = retryMs
        retryMs = (retryMs * 2).coerceAtMost(RETRY_MAX_MS)
        scope.launch { delay(wait); if (running && socket == null) connect(context) }
    }

    private suspend fun open(context: Context) {
        val session = SpotifyAccount.require(context)
        val headers = session.headers("spclient.wg.spotify.com")
        socket = client.newWebSocket(Request.Builder().url("wss://dealer.spotify.com/?access_token=${headers.user}").build(),
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching { handle(context, webSocket, text) }.onFailure { Log.w(TAG, "message failed: ${it.javaClass.simpleName}") }
                }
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

    /** Melo's Connect device id, known once it registered. */
    @Volatile private var myDevice: String? = null

    private fun handle(context: Context, webSocket: WebSocket, text: String) {
        val message = runCatching { JSONObject(text) }.getOrNull() ?: return
        val headers = message.optJSONObject("headers")
        // The first message carries the connection id the device registration needs.
        val id = headers?.optString("Spotify-Connection-Id").orEmpty()
        if (id.isNotEmpty() && connectionId == null && socket === webSocket) {
            connectionId = id
            retryMs = RETRY_MIN_MS
            Log.i(TAG, "dealer connected")
            scope.launch {
                // Already playing when the device comes up: Melo is where the music is.
                val playing = withContext(Dispatchers.Main) { SharedModel.get(context).player.state.value.playing }
                if (playing && !active) { active = true; confirmed = false; claimedAt = System.currentTimeMillis() }
                register(context, "NEW_DEVICE")
            }
            return
        }
        val uri = message.optString("uri")
        when (message.optString("type")) {
            "message" -> {
                val bytes = payloadBytes(message, headers) ?: return
                when {
                    uri.startsWith("hm://connect-state/v1/cluster") -> activeDeviceOfUpdate(bytes)?.let { onActiveDevice(context, it) }
                    uri.contains("connect-state/v1/connect/volume") -> setVolume(context, volumeOf(bytes))
                }
            }
            "request" -> {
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
                    // A command for Melo: the sender chose Melo to play.
                    claim(context)
                    runCatching { run(context, command) }.onFailure { Log.w(TAG, "command failed: ${it.javaClass.simpleName}") }
                    // Answer with the state after the command, even when nothing changed, so the sender's app settles.
                    register(context, "PLAYER_STATE_CHANGED")
                }
            }
        }
    }

    /** A dealer message's first payload, base64 and maybe gzip. */
    private fun payloadBytes(message: JSONObject, headers: JSONObject?): ByteArray? {
        val first = message.optJSONArray("payloads")?.opt(0) ?: return null
        if (first is JSONObject) return first.toString().toByteArray()
        val raw = runCatching { Base64.decode(first.toString(), Base64.DEFAULT) }.getOrNull() ?: return null
        val gzip = headers?.optString("Transfer-Encoding") == "gzip" ||
            (raw.size > 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte())
        return if (gzip) runCatching { GZIPInputStream(raw.inputStream()).readBytes() }.getOrNull() else raw
    }

    /** Spotify says which device is active: another one means someone pressed play there. */
    private fun onActiveDevice(context: Context, activeId: String) {
        if (activeId.isEmpty() || !running) return
        val me = myDevice ?: return
        if (activeId == me) { if (active) confirmed = true; return }
        if (!active || !confirmed || System.currentTimeMillis() - claimedAt < CLAIM_GRACE_MS) return
        Log.i(TAG, "another device is active now: Melo pauses")
        active = false
        confirmed = false
        scope.launch {
            withContext(Dispatchers.Main) { SharedModel.get(context).player.pause() }
            register(context, "PLAYER_STATE_CHANGED")
        }
    }

    /** Checks only (CarTestInput "connectcmd"): a player command as if it came over the dealer socket. */
    internal fun testCommand(context: Context, command: JSONObject) { scope.launch { run(context.applicationContext, command) } }

    /** What another Spotify app asks of Melo's player. */
    private suspend fun run(context: Context, command: JSONObject) {
        val model = withContext(Dispatchers.Main) { SharedModel.get(context) }
        val endpoint = command.optString("endpoint")
        Log.i(TAG, "command $endpoint")
        when (endpoint) {
            "add_to_queue" -> {
                val uri = command.optJSONObject("track")?.optString("uri").orEmpty()
                if (!uri.startsWith("spotify:track:")) return
                command.optJSONObject("track")?.optJSONObject("metadata")?.optString("queued_by")
                    ?.takeIf { it.isNotEmpty() }?.let { JamController.noteAdded(uri, it) }
                val track = resolveTrack(model, uri) ?: return
                withContext(Dispatchers.Main) {
                    // Nothing playing yet: the first song added starts the music.
                    if (model.player.state.value.queue.isEmpty()) model.play(listOf(track), 0)
                    else model.player.addToQueue(listOf(track))
                }
            }
            "play" -> {
                val ctx = command.optJSONObject("context")
                val options = command.optJSONObject("options")
                val skipTo = options?.optJSONObject("skip_to")
                val pageTracks = ctx?.optJSONArray("pages")?.let { pages ->
                    (0 until pages.length()).flatMap { p ->
                        val tracks = pages.optJSONObject(p)?.optJSONArray("tracks") ?: JSONArray()
                        (0 until tracks.length()).mapNotNull { tracks.optJSONObject(it)?.optString("uri")?.takeIf(String::isNotEmpty) }
                    }
                }.orEmpty()
                val contextUri = ctx?.optString("uri").orEmpty()
                // Spotify desktop names the clicked song only by its uid within the context.
                val trackUri = skipTo?.optString("track_uri")?.takeIf(String::isNotEmpty)
                    ?: skipTo?.optString("track_uid")?.takeIf(String::isNotEmpty)?.let { uid ->
                        trackOfUid(context, contextUri, uid).also { Log.i(TAG, "uid resolved: ${it != null}") }
                    }
                playContext(model,
                    contextUri = contextUri,
                    trackUri = trackUri,
                    trackIndex = skipTo?.optInt("track_index", -1)?.takeIf { it >= 0 },
                    positionMs = options?.optLong("seek_to", 0L) ?: 0L,
                    paused = options?.optBoolean("initially_paused", false) ?: false,
                    pageTracks = pageTracks)
            }
            "transfer" -> transfer(model, command.optString("data"))
            // A song tapped in the queue (Spotify app, Jam guest) comes as skip_next naming it.
            "skip_next" -> {
                val wanted = command.optJSONObject("track")
                val index = wanted?.let { indexOfProvided(withContext(Dispatchers.Main) { model.player.state.value }, it) }
                withContext(Dispatchers.Main) {
                    if (index == null) { model.ui.nextSong(); return@withContext }
                    val wasPlaying = model.player.state.value.playing
                    model.player.moveTo(index)
                    if (wasPlaying) model.ui.playPause()
                }
            }
            // Songs removed from or moved in the queue elsewhere: the whole upcoming list as it should be.
            "set_queue" -> setQueue(model, command)
            "skip_prev" -> withContext(Dispatchers.Main) { model.ui.previousSong() }
            "pause" -> withContext(Dispatchers.Main) { model.player.pause() }
            "resume" -> withContext(Dispatchers.Main) { if (!model.player.state.value.playing) model.ui.playPause() }
            "seek_to" -> withContext(Dispatchers.Main) {
                val value = command.optLong("value", command.optLong("position", 0L))
                val target = if (command.optString("relative") == "current") model.player.state.value.positionMs + value else value
                model.player.seek(target.coerceAtLeast(0L).toInt())
            }
            "set_shuffling_context" -> setOptions(model, shuffle = command.optBoolean("value"))
            "set_repeating_context" -> setOptions(model, repeatContext = command.optBoolean("value"))
            "set_repeating_track" -> setOptions(model, repeatTrack = command.optBoolean("value"))
            "set_options" -> setOptions(model,
                shuffle = command.takeIf { it.has("shuffling_context") }?.optBoolean("shuffling_context"),
                repeatContext = command.takeIf { it.has("repeating_context") }?.optBoolean("repeating_context"),
                repeatTrack = command.takeIf { it.has("repeating_track") }?.optBoolean("repeating_track"))
            else -> Log.i(TAG, "command $endpoint not handled")
        }
    }

    private suspend fun setOptions(model: MeloModel, shuffle: Boolean? = null, repeatContext: Boolean? = null, repeatTrack: Boolean? = null) =
        withContext(Dispatchers.Main) {
            val state = model.player.state.value
            if (shuffle != null && shuffle != state.shuffle) model.player.shuffle()
            // Melo's repeat modes go round OFF -> ONE -> ALL (Media3's numbers 0, 1, 2).
            val now = state.repeat
            val target = when {
                repeatTrack == true -> REPEAT_ONE
                repeatTrack == false && now == REPEAT_ONE -> if (repeatContext == true) REPEAT_ALL else REPEAT_OFF
                repeatContext == true -> if (now == REPEAT_ONE) REPEAT_ONE else REPEAT_ALL
                repeatContext == false -> if (now == REPEAT_ONE) REPEAT_ONE else REPEAT_OFF
                else -> now
            }
            repeat((target - now + 3) % 3) { model.player.repeat() }
        }

    private suspend fun resolveTrack(model: MeloModel, uri: String): Music? {
        val id = uri.removePrefix("spotify:track:")
        return withContext(Dispatchers.Main) {
            runCatching { model.resolveSpotifySharedLink("https://open.spotify.com/track/$id") }
                .onFailure { Log.w(TAG, "track lookup failed: ${it.javaClass.simpleName}") }.getOrNull()
        }?.takeIf { it.kind == MusicKind.Track }
    }

    /** A playlist, album, artist or Liked Songs from another app, started on Melo at that song. */
    private suspend fun playContext(
        model: MeloModel, contextUri: String, trackUri: String?, trackIndex: Int?, positionMs: Long, paused: Boolean,
        pageTracks: List<String> = emptyList(),
    ) {
        Log.i(TAG, "play ${contextUri.substringBeforeLast(':')} track=${trackUri != null} index=$trackIndex at=$positionMs")
        var tracks: List<Music> = withContext(Dispatchers.Main) {
            val item: Music? = when {
                contextUri.isEmpty() || contextUri.startsWith("spotify:track:") -> null
                contextUri.endsWith(":collection") || contextUri.contains(":collection:") ->
                    Music(id = MeloModel.LIKED_SONGS, title = "", subtitle = "", kind = MusicKind.Playlist)
                else -> runCatching { model.resolveSpotifySharedLink(contextUri) }.getOrNull()
            }
            if (item == null || item.kind == MusicKind.Track) emptyList()
            else runCatching { model.tracksOf(item) }.onFailure { Log.w(TAG, "context failed: ${it.javaClass.simpleName}") }.getOrDefault(emptyList())
        }
        val wanted = trackUri ?: trackIndex?.let { pageTracks.getOrNull(it) }
        var index = wanted?.let { uri -> tracks.indexOfFirst { it.id == uri } }?.takeIf { it >= 0 }
            ?: trackIndex?.takeIf { it in tracks.indices } ?: 0
        if (tracks.isEmpty() || (wanted != null && tracks.getOrNull(index)?.id != wanted)) {
            val one = (wanted ?: pageTracks.firstOrNull() ?: contextUri.takeIf { it.startsWith("spotify:track:") })
                ?.let { resolveTrack(model, it) } ?: return
            tracks = listOf(one); index = 0
        }
        currentContext = contextUri.takeIf { it.isNotEmpty() }
        val target = tracks[index].id
        withContext(Dispatchers.Main) { model.play(tracks, index) }
        if (positionMs > 1_000L || paused) {
            // The player takes a moment to load the song: seek and pause once it is the current one.
            withTimeoutOrNull(8_000L) {
                while (model.player.state.value.track?.id != target || model.player.state.value.durationMs <= 0) delay(150)
            }
            withContext(Dispatchers.Main) {
                if (positionMs > 1_000L) model.player.seek(positionMs.toInt())
                if (paused) model.player.pause()
            }
        }
    }

    /** "Play on Melo" from another app: Spotify hands over what it played (TransferState, protobuf). */
    private suspend fun transfer(model: MeloModel, data: String) {
        val bytes = runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrNull()
        val state = bytes?.let { runCatching { Proto.read(it) }.getOrNull() }
        val playback = state?.message(2)
        val track = playback?.message(5)
        val trackUri = track?.let(::trackUriOf)
        if (state == null || trackUri == null) {
            // Nothing to take over: Melo plays its own queue on.
            Log.i(TAG, "transfer without a track")
            withContext(Dispatchers.Main) { if (!model.player.state.value.playing && model.player.state.value.queue.isNotEmpty()) model.ui.playPause() }
            return
        }
        val paused = playback.varint(4) == 1L
        val timestamp = playback.varint(1) ?: 0L
        val position = (playback.varint(2) ?: 0L) + if (!paused && timestamp > 0) (System.currentTimeMillis() - timestamp).coerceIn(0L, 10_000L) else 0L
        val session = state.message(3)
        val contextUri = session?.message(2)?.string(1).orEmpty()
        val queue = state.message(4)?.messages(1).orEmpty().mapNotNull(::trackUriOf).filter { it != trackUri }
        playContext(model, contextUri, trackUri, null, position, paused)
        state.message(1)?.let { options -> setOptions(model, shuffle = options.varint(1) == 1L, repeatContext = options.varint(2) == 1L, repeatTrack = options.varint(3) == 1L) }
        if (queue.isNotEmpty()) {
            val tracks = queue.take(NEXT_LIMIT).mapNotNull { resolveTrack(model, it) }
            if (tracks.isNotEmpty()) withContext(Dispatchers.Main) { model.player.addToQueue(tracks) }
        }
    }

    /** A ContextTrack's uri, or its 16-byte gid turned into one. */
    private fun trackUriOf(track: Proto): String? {
        track.string(1)?.takeIf { it.startsWith("spotify:track:") }?.let { return it }
        val gid = track.bytes(3)?.takeIf { it.size == 16 } ?: return null
        var n = BigInteger(1, gid)
        val out = StringBuilder()
        val base = BigInteger.valueOf(62)
        repeat(22) { val (q, r) = n.divideAndRemainder(base); out.append(BASE62[r.toInt()]); n = q }
        return "spotify:track:" + out.reverse()
    }

    private fun activeDeviceOfUpdate(bytes: ByteArray): String? {
        if (bytes.firstOrNull() == '{'.code.toByte()) {
            val json = runCatching { JSONObject(String(bytes)) }.getOrNull() ?: return null
            return (json.optJSONObject("cluster") ?: json).optString("active_device_id")
        }
        // ClusterUpdate: cluster = 1; Cluster: active_device_id = 2.
        return runCatching { Proto.read(bytes).message(1)?.string(2) }.getOrNull()
    }

    private fun activeDeviceOfCluster(bytes: ByteArray): String? {
        if (bytes.firstOrNull() == '{'.code.toByte()) return runCatching { JSONObject(String(bytes)).optString("active_device_id") }.getOrNull()
        return runCatching { Proto.read(bytes).string(2) }.getOrNull()
    }

    /** SetVolumeCommand: volume = 1, out of 65535. */
    private fun volumeOf(bytes: ByteArray): Int? {
        if (bytes.firstOrNull() == '{'.code.toByte()) return runCatching { JSONObject(String(bytes)).optInt("volume", -1).takeIf { it >= 0 } }.getOrNull()
        return runCatching { Proto.read(bytes).varint(1)?.toInt() }.getOrNull()
    }

    private fun setVolume(context: Context, volume: Int?) {
        volume ?: return
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val level = Math.round(volume.coerceIn(0, 65535) * max / 65535f)
        Log.i(TAG, "volume $level/$max")
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0) }
        scope.launch { register(context, "VOLUME_CHANGED") }
    }

    private fun volume(context: Context): Int {
        val audio = context.getSystemService(AudioManager::class.java) ?: return 65535
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 65535 / max
    }

    /** Keeps the account's view of Melo current: song, play/pause, queue and jumps in the song. */
    private suspend fun followPlayer(context: Context) {
        val model = withContext(Dispatchers.Main) { SharedModel.get(context) }
        var wasPlaying = model.player.state.value.playing
        var lastPosition = 0L to 0L // position, at
        var lastKey: Any? = null
        model.player.state.collect { state ->
            val now = System.currentTimeMillis()
            val expected = lastPosition.first + if (wasPlaying) now - lastPosition.second else 0L
            val jumped = kotlin.math.abs(state.positionMs - expected) > 2_500L
            lastPosition = state.positionMs.toLong() to now
            // Pressing play in Melo makes Melo the account's player again.
            if (state.playing && !wasPlaying && !active) claim(context)
            wasPlaying = state.playing
            val key = listOf(state.track?.id, state.playing, state.shuffle, state.repeat, upcoming(state).map { it.value.id to isQueued(state, it.index) })
            if (key != lastKey || jumped) {
                lastKey = key
                if (connectionId != null) scope.launch { register(context, "PLAYER_STATE_CHANGED") }
            }
        }
    }

    /** The track [uid] stands for in [contextUri], looked up through Spotify's context resolver. */
    private suspend fun trackOfUid(context: Context, contextUri: String, uid: String): String? {
        if (contextUri.isEmpty()) return null
        val session = runCatching { SpotifyAccount.require(context) }.getOrNull() ?: return null
        val headers = runCatching { session.headers("spclient.wg.spotify.com") }.getOrNull() ?: return null
        fun fetch(url: String): JSONObject? = runCatching {
            client.newCall(Request.Builder().url(url)
                .header("Authorization", "Bearer ${headers.user}").header("client-token", headers.client)
                .header("Accept", "application/json").build()).execute().use { r ->
                if (!r.isSuccessful) { Log.w(TAG, "context resolve -> ${r.code}"); null } else r.body?.string()?.let(::JSONObject)
            }
        }.onFailure { Log.w(TAG, "context resolve failed: ${it.javaClass.simpleName}") }.getOrNull()
        val pages = ArrayDeque<JSONObject>()
        fun addPages(json: JSONObject?) {
            val p = json?.optJSONArray("pages") ?: return
            (0 until p.length()).mapNotNull(p::optJSONObject).forEach(pages::addLast)
        }
        addPages(fetch("https://spclient.wg.spotify.com/context-resolve/v1/$contextUri"))
        var fetched = 0
        while (pages.isNotEmpty()) {
            val page = pages.removeFirst()
            val tracks = page.optJSONArray("tracks")
            if (tracks != null) for (i in 0 until tracks.length()) {
                val t = tracks.optJSONObject(i) ?: continue
                if (t.optString("uid") == uid) return t.optString("uri").takeIf(String::isNotEmpty)
            }
            // Long lists come in pages that are only linked: follow a limited number of them.
            val link = page.optString("next_page_url").ifEmpty { page.optString("page_url") }
            if (!link.startsWith("hm://") || ++fetched > 20) continue
            val next = fetch("https://spclient.wg.spotify.com/" + link.removePrefix("hm://")) ?: continue
            if (next.has("pages")) addPages(next) else pages.addLast(next)
        }
        return null
    }

    /** Puts Melo's device (and, while active, its player) to Spotify. */
    private suspend fun register(context: Context, reason: String) {
        val connection = connectionId ?: return
        val session = runCatching { SpotifyAccount.require(context) }.getOrNull() ?: return
        val headers = runCatching { session.headers("spclient.wg.spotify.com") }.getOrNull() ?: return
        val device = session.deviceIdentifier.replace("-", "").take(40)
        myDevice = device
        val playback = withContext(Dispatchers.Main) { SharedModel.get(context).player.state.value }
        val body = JSONObject()
            .put("member_type", "CONNECT_STATE")
            .put("is_active", active)
            .put("put_state_reason", reason)
            .put("message_id", ++putCounter)
            .put("client_side_timestamp", System.currentTimeMillis().toString())
        if (active && playback.playing) body.put("started_playing_at", (System.currentTimeMillis() - playback.positionMs).toString())
        lastCommand?.let { (id, sender) ->
            body.put("last_command_message_id", id)
            if (sender.isNotEmpty()) body.put("last_command_sent_by_device_id", sender)
        }
        val deviceJson = JSONObject().put("device_info", JSONObject()
            .put("can_play", true).put("volume", volume(context)).put("name", "Melo").put("device_id", device)
            .put("device_type", "SMARTPHONE").put("device_software_version", "Melo").put("spirc_version", "3.2.6")
            .put("brand", android.os.Build.MANUFACTURER).put("model", android.os.Build.MODEL)
            .put("capabilities", JSONObject()
                .put("can_be_player", true).put("is_controllable", true).put("is_observable", true)
                .put("supports_transfer_command", true).put("supports_command_request", true).put("command_acks", true)
                .put("supports_set_options_command", true)
                .put("supports_playlist_v2", true).put("supported_types", JSONArray().put("audio/track")).put("volume_steps", 64)))
        var next = 0
        if (active) {
            val state = playerState(playback, device)
            next = state.optJSONArray("next_tracks")?.length() ?: 0
            deviceJson.put("player_state", state)
        }
        body.put("device", deviceJson)
        val request = Request.Builder().url("https://spclient.wg.spotify.com/connect-state/v1/devices/$device")
            .header("Authorization", "Bearer ${headers.user}").header("client-token", headers.client)
            .header("X-Spotify-Connection-Id", connection)
            .put(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                Log.i(TAG, "device state ($reason, active=$active, $next next) -> ${response.code}")
                val answer = response.body?.bytes()
                if (response.isSuccessful && answer != null && answer.isNotEmpty()) activeDeviceOfCluster(answer)?.let { onActiveDevice(context, it) }
            }
        }.onFailure { Log.w(TAG, "device state failed: ${it.javaClass.simpleName}") }
    }

    private fun playerState(playback: Playback, device: String): JSONObject {
        val track: Music? = playback.track
        val player = JSONObject()
            .put("is_playing", playback.track != null).put("is_paused", !playback.playing)
            .put("is_buffering", playback.buffering)
            .put("is_system_initiated", false)
            .put("position_as_of_timestamp", playback.positionMs.toString())
            .put("timestamp", System.currentTimeMillis().toString())
            .put("duration", (track?.durationMs ?: 0).toString())
            .put("playback_speed", 1.0)
            .put("position", "0")
            .put("options", JSONObject().put("shuffling_context", playback.shuffle)
                .put("repeating_context", playback.repeat == REPEAT_ALL)
                .put("repeating_track", playback.repeat == REPEAT_ONE))
        currentContext?.let { player.put("context_uri", it) }
        if (track != null && track.isSpotify()) player.put("track", provided(track, "context", playback.index))
        // What comes next, as the account's apps (and a Jam's members) see it: queued songs, then the context.
        val next = JSONArray()
        upcoming(playback).forEach { (index, music) ->
            next.put(provided(music, if (isQueued(playback, index)) "queue" else "context", index))
        }
        val prev = JSONArray()
        playback.queue.subList(0, playback.index.coerceIn(0, playback.queue.size)).withIndex().toList().takeLast(PREV_LIMIT)
            .forEach { (index, music) -> if (music.isSpotify()) prev.put(provided(music, "context", index)) }
        return player.put("next_tracks", next).put("prev_tracks", prev)
            .put("queue_revision", next.toString().hashCode().toUInt().toString())
            .put("session_id", "melo").put("playback_id", track?.id?.hashCode()?.toUInt()?.toString(16) ?: "")
            .put("play_origin", JSONObject().put("feature_identifier", "melo").put("device_identifier", device))
    }

    private fun Music.isSpotify() = id.startsWith("spotify:track:")

    /**
     * The queue index a track of ours stands for: [provided] wrote its index into the uid. Null when
     * the uid is not ours or the song at that index is another one by now.
     */
    internal fun indexOfProvided(playback: Playback, track: JSONObject): Int? {
        val uri = track.optString("uri")
        val index = QueueSync.indexOfUid(track.optString("uid"))
            // without a uid of ours: the first upcoming song with that uri
            ?: playback.queue.withIndex().drop(playback.index + 1).firstOrNull { it.value.id == uri }?.index ?: return null
        return index.takeIf { playback.queue.getOrNull(it)?.id == uri }
    }

    /**
     * Applies the upcoming list a Spotify app sent (set_queue): songs missing from it are removed,
     * the rest take its order, songs we did not offer are added at their place.
     */
    private suspend fun setQueue(model: MeloModel, command: JSONObject) {
        val next = command.optJSONArray("next_tracks") ?: return
        val entries = (0 until next.length()).mapNotNull { next.optJSONObject(it) }
            .filter { it.optString("uri").startsWith("spotify:track:") }
        val playback = withContext(Dispatchers.Main) { model.player.state.value }
        val wanted = entries.map { e -> QueueSync.Wanted(e.optString("uri"), indexOfProvided(playback, e), e.optString("provider") == "queue") }
        // songs new to us are looked up before the queue is touched
        val fresh = wanted.filter { it.index == null }.mapNotNull { w -> resolveTrack(model, w.uri)?.let { w.uri to it } }.toMap()
        withContext(Dispatchers.Main) {
            val now = model.player.state.value
            if (now.index != playback.index || now.queue.map { it.id } != playback.queue.map { it.id }) {
                Log.i(TAG, "set_queue on a queue that changed meanwhile: ignored"); return@withContext
            }
            // a new song that could not be looked up is left out, so the places after it stay right
            val ops = QueueSync.plan(now.queue.size, now.index, upcoming(now).map { it.index },
                wanted.filter { it.index != null || it.uri in fresh })
            for (op in ops) when (op) {
                is QueueSync.Op.Remove -> model.player.removeAt(op.index)
                is QueueSync.Op.Move -> model.player.move(op.from, op.to)
                is QueueSync.Op.Insert -> model.player.insert(op.at, listOf(fresh.getValue(op.wanted.uri)), queued = op.wanted.queued)
            }
            Log.i(TAG, "set_queue: ${ops.count { it is QueueSync.Op.Remove }} removed, ${ops.count { it is QueueSync.Op.Move }} moved, ${ops.count { it is QueueSync.Op.Insert }} added")
        }
    }

    /** The songs after the current one that Spotify can show (its own tracks), with their place in the queue. */
    private fun upcoming(playback: Playback): List<IndexedValue<Music>> =
        playback.queue.withIndex().drop(playback.index + 1).take(NEXT_LIMIT).filter { it.value.isSpotify() }

    /** The songs right after the current one that someone queued (as the player keeps them, see SpotifyPlayer). */
    private fun isQueued(playback: Playback, index: Int): Boolean =
        index > playback.index && index <= playback.index + playback.queuedCount

    /** One track as Connect describes it; queued songs carry who added them in a Jam. */
    private fun provided(music: Music, provider: String, index: Int): JSONObject {
        val metadata = JSONObject()
        if (provider == "queue") {
            metadata.put("is_queued", "true")
            JamController.addedBy.value[music.id]?.let { metadata.put("queued_by", it.username) }
        }
        return JSONObject().put("uri", music.id).put("uid", "${provider[0]}$index${music.id.takeLast(6)}")
            .put("provider", provider).put("metadata", metadata)
    }

    private const val REPEAT_OFF = 0
    private const val REPEAT_ONE = 1
    private const val REPEAT_ALL = 2
    private const val BASE62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
}

/** Just enough protobuf reading for the few Connect messages Melo needs (no schema, by field number). */
internal class Proto private constructor(private val fields: Map<Int, List<Any>>) {
    fun varint(field: Int): Long? = fields[field]?.firstOrNull() as? Long
    fun bytes(field: Int): ByteArray? = fields[field]?.firstOrNull() as? ByteArray
    fun string(field: Int): String? = bytes(field)?.toString(Charsets.UTF_8)
    fun message(field: Int): Proto? = bytes(field)?.let { runCatching { read(it) }.getOrNull() }
    fun messages(field: Int): List<Proto> = fields[field].orEmpty().mapNotNull { (it as? ByteArray)?.let { b -> runCatching { read(b) }.getOrNull() } }

    companion object {
        fun read(bytes: ByteArray): Proto {
            val out = HashMap<Int, MutableList<Any>>()
            var p = 0
            fun varint(): Long {
                var result = 0L; var shift = 0
                while (true) {
                    val b = bytes[p++].toInt() and 0xff
                    result = result or ((b and 0x7f).toLong() shl shift)
                    if (b and 0x80 == 0) return result
                    shift += 7
                    require(shift < 64)
                }
            }
            while (p < bytes.size) {
                val key = varint()
                val field = (key ushr 3).toInt()
                val value: Any = when ((key and 7).toInt()) {
                    0 -> varint()
                    1 -> { p += 8; require(p <= bytes.size); continue }
                    2 -> { val len = varint().toInt(); require(len >= 0 && p + len <= bytes.size); bytes.copyOfRange(p, p + len).also { p += len } }
                    5 -> { p += 4; require(p <= bytes.size); continue }
                    else -> throw IllegalArgumentException("wire type")
                }
                out.getOrPut(field) { mutableListOf() }.add(value)
            }
            return Proto(out)
        }
    }
}
