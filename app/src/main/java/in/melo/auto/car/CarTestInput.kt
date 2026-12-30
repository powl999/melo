package `in`.melo.auto.car

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch

/**
 * Drives Melo's car screen from a computer for testing, the way the car would: taps, drags and
 * pages. Declared with the DUMP permission, which only the system and adb's shell hold, so no
 * app on the phone can send it.
 *
 *   adb shell am broadcast -a in.melo.auto.TEST -p in.melo --es do tap --ef x 600 --ef y 300
 *   … --es do scroll --ef dy 400        (positive: the content moves up, as a finger dragged up)
 *   … --es do tab --es tab Library
 *   … --es do open --es app full        (or screen): switches between Melo's two car screens
 */
class CarTestInput : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Protocol checks of the Jam against the real service, logged under MeloJam.
        when (intent.getStringExtra("do")) {
            "jamstart" -> { `in`.melo.data.JamController.start(context); return }
            "jamend" -> { `in`.melo.data.JamController.end(context); return }
            // Ends the live Jam on the server only, as another device would: Melo must notice by itself.
            "jamkill" -> {
                val live = `in`.melo.data.JamController.state.value as? `in`.melo.data.JamController.State.Live ?: return
                kotlinx.coroutines.MainScope().launch(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { `in`.melo.data.SpotifyJam(context.applicationContext).end(live.session.id) }
                        .onFailure { android.util.Log.w("MeloJam", "jamkill: $it") }
                }
                return
            }
            // A Connect player command as JSON (set_queue, skip_next ...), as another Spotify app sends it
            "connectcmd" -> {
                intent.getStringExtra("json")?.let { `in`.melo.auto.SpotifyConnect.testCommand(context, org.json.JSONObject(it)) }
                return
            }
            // The queue as Spotify sees it: index, uid and id of the songs after the current one
            "queueinfo" -> {
                val p = `in`.melo.auto.SharedModel.get(context).player.state.value
                android.util.Log.i("MeloJam", "index=${p.index} queued=${p.queuedCount} next=" + p.queue.withIndex().drop(p.index + 1).take(6).joinToString { "${it.index}:${it.value.id.takeLast(8)}" })
                return
            }
            // The own-add path the car uses: the 5th queue song again, credited to the account
            "jamownadd" -> {
                val model = `in`.melo.auto.SharedModel.get(context)
                model.player.state.value.queue.getOrNull(5)?.let {
                    model.player.addToQueue(listOf(it.copy()))
                    `in`.melo.data.JamController.noteOwnAdd(it.id)
                    android.util.Log.i("MeloJam", "ownadd ${it.id} addedBy=${`in`.melo.data.JamController.addedBy.value[it.id]?.isCurrentUser}")
                }
                return
            }
            // Queue checks with the player paused: add the first played song again, then move on.
            "queueadd" -> {
                val model = `in`.melo.auto.SharedModel.get(context)
                model.player.pause()
                model.player.state.value.queue.getOrNull(5)?.let {
                    android.util.Log.i("MeloJam", "queueadd ${it.id}")
                    model.player.addToQueue(listOf(it.copy()))
                }
                return
            }
            // Playback checks of single songs (Paul 20.12.: some load forever): search, play the first hit
            "playsearch" -> {
                val model = `in`.melo.auto.SharedModel.get(context)
                val q = intent.getStringExtra("q").orEmpty()
                val src = intent.getStringExtra("src") ?: `in`.melo.MeloModel.TRACKS_SPOTIFY
                kotlinx.coroutines.MainScope().launch {
                    val hits = runCatching { model.searchTracks(q, src) }.getOrElse { android.util.Log.w("MeloTest", "search failed: $it"); emptyList() }
                    android.util.Log.i("MeloTest", "search '$q' ($src): ${hits.take(3).joinToString { "${it.id} ${it.title} / ${it.subtitle}" }}")
                    hits.firstOrNull()?.let { model.play(listOf(it), 0) }
                }
                return
            }
            // Liked songs against the Spotify collection (Paul 30.12.): list what is missing, or save it.
            "likesdiff", "likessync" -> {
                val apply = intent.getStringExtra("do") == "likessync"
                val model = `in`.melo.auto.SharedModel.get(context)
                kotlinx.coroutines.MainScope().launch(kotlinx.coroutines.Dispatchers.IO) {
                    model.awaitSpotifyReady()
                    runCatching { model.syncAllLikedToSpotify(apply) }
                        .onSuccess { lines -> lines.forEach { android.util.Log.i("MeloSync", it) } }
                        .onFailure { android.util.Log.w("MeloSync", "failed: $it") }
                }
                return
            }
            // The ongoing sync the way a tap would: like the first hit; the Spotify write follows.
            "liketest" -> {
                val model = `in`.melo.auto.SharedModel.get(context)
                val q = intent.getStringExtra("q").orEmpty()
                kotlinx.coroutines.MainScope().launch {
                    val hits = runCatching { model.searchTracks(q, `in`.melo.MeloModel.TRACKS_YOUTUBE) }
                        .getOrElse { android.util.Log.w("MeloTest", "liketest search failed: $it"); emptyList() }
                    val track = hits.firstOrNull()
                        ?: run { android.util.Log.i("MeloTest", "liketest: no hit for '$q'"); return@launch }
                    android.util.Log.i("MeloTest", "liketest ${track.id} '${track.title}' likedBefore=${model.deviceLikesForBackup.first.any { it.id == track.id }}")
                    model.toggleFavorite(track)
                }
                return
            }
            // The mirror direction (Paul 30.12., Nachtrag): unlike a device like by title; the
            // Spotify removal follows. Logs the collection state before and after (server-truth
            // via a library refresh), so the removal is verifiable from logcat alone.
            "unliketest" -> {
                val model = `in`.melo.auto.SharedModel.get(context)
                val q = intent.getStringExtra("q").orEmpty()
                kotlinx.coroutines.MainScope().launch(kotlinx.coroutines.Dispatchers.IO) {
                    android.util.Log.i("MeloSync", "unliketest start q='$q' re=${intent.hasExtra("re")}")
                    model.awaitSpotifyReady()
                    val like = model.deviceLikesForBackup.first
                        .firstOrNull { "${it.title} ${it.subtitle}".contains(q, ignoreCase = true) }
                        ?: run { android.util.Log.i("MeloSync", "unliketest: no device like matching '$q'"); return@launch }
                    // A dead connection must not take the whole app down (the first device run did).
                    val uri = runCatching { model.spotifyUriFor(like) }.getOrNull()
                        ?: run { android.util.Log.w("MeloSync", "unliketest: no Spotify match (or failed search) for '$q'"); return@launch }
                    android.util.Log.i("MeloSync", "unliketest ${like.title} / ${like.subtitle} uri=$uri savedBefore=${uri != null && uri in model.favorites.value}")
                    model.toggleFavorite(like) // the real path: device unlike + async removal sync
                    // Give the async sync its search + write, then read the server truth back.
                    kotlinx.coroutines.delay(8_000)
                    model.refreshSpotifyLibrary()
                    kotlinx.coroutines.withTimeoutOrNull(20_000) {
                        while (model.library.value.loading || model.library.value.content == null) kotlinx.coroutines.delay(250)
                    }
                    val stillSaved = uri != null && model.library.value.content?.savedTrackUris?.contains(uri) == true
                    android.util.Log.i("MeloSync", "unliketest result: ${like.title} savedAfter=$stillSaved (want false)")
                    if (intent.hasExtra("re")) {
                        // Restore for the device test: re-like the same entry; the like sync puts it back.
                        model.toggleFavorite(like)
                        kotlinx.coroutines.delay(8_000)
                        model.refreshSpotifyLibrary()
                        kotlinx.coroutines.withTimeoutOrNull(20_000) {
                            while (model.library.value.loading || model.library.value.content == null) kotlinx.coroutines.delay(250)
                        }
                        val backSaved = uri != null && model.library.value.content?.savedTrackUris?.contains(uri) == true
                        android.util.Log.i("MeloSync", "unliketest restore: ${like.title} savedAfter=$backSaved (want true)")
                    }
                }
                return
            }
            // Why a Spotify track has no YouTube match: every candidate with its score, nothing stored
            "matchdebug" -> {
                val model = `in`.melo.auto.SharedModel.get(context)
                val q = intent.getStringExtra("q").orEmpty()
                kotlin.concurrent.thread {
                    val track = kotlinx.coroutines.runBlocking { runCatching { model.searchTracks(q, `in`.melo.MeloModel.TRACKS_SPOTIFY) }.getOrDefault(emptyList()) }.firstOrNull()
                        ?: run { android.util.Log.i("MeloTest", "no spotify hit"); return@thread }
                    val query = `in`.melo.data.ConversionMatching.query(track)
                    android.util.Log.i("MeloTest", "query '${query.title}' / '${query.artists}' ${query.durationMs} ms album '${query.album}' known=${`in`.melo.data.youtube.TrackMatcher.known(query.key)}")
                    val texts = listOf(query.title, "${query.title} ${query.artists}")
                    for (t in texts) for ((kind, list) in listOf(
                        "song" to runCatching { `in`.melo.data.youtube.YouTubeMusic.searchSongs(t) }.getOrElse { android.util.Log.w("MeloTest", "songs failed $it"); emptyList() },
                        "video" to runCatching { `in`.melo.data.youtube.YouTubeMusic.searchVideos(t) }.getOrElse { android.util.Log.w("MeloTest", "videos failed $it"); emptyList() })) {
                        list.take(6).forEach { android.util.Log.i("MeloTest", "[$t] $kind %.2f '${it.title}' / '${it.subtitle}' ${it.durationMs} '${it.album}'".format(`in`.melo.data.youtube.TrackMatcher.score(query, it))) }
                    }
                    android.util.Log.i("MeloTest", "resolve -> ${runCatching { `in`.melo.data.youtube.TrackMatcher.resolve(query) }}")
                }
                return
            }
            // Where playback waits (a release build has no debugger): the stacks of the busy threads
            // What the audio cache holds for the playing track: key, expected length, spans
            "cacheinfo" -> {
                val c = `in`.melo.playback.AudioCache.cache(context)
                val id = `in`.melo.auto.SharedModel.get(context).player.state.value.let { it.queue.getOrNull(it.index)?.id }
                c.keys.filter { `in`.melo.playback.AudioCache.isAudioKey(it) }.forEach { k ->
                    val spans = c.getCachedSpans(k)
                    val len = androidx.media3.datasource.cache.ContentMetadata.getContentLength(c.getContentMetadata(k))
                    val mine = id != null && k.contains(`in`.melo.playback.YouTubeUris.fileHex(id))
                    if (mine || intent.getBooleanExtra("all", false)) android.util.Log.i("MeloTest", "${if (mine) "*" else " "} $k len=$len spans=" + spans.joinToString { "${it.position}+${it.length} [" + (it.file?.let { f -> java.io.FileInputStream(f).use { i -> val b = ByteArray(24); val n = i.read(b); b.take(maxOf(n, 0)).joinToString("") { x -> "%02x".format(x) } } } ?: "-") + "]" })
                }
                if (intent.getBooleanExtra("dump", false) && id != null) {
                    val k = `in`.melo.playback.AudioCache.key(`in`.melo.playback.YouTubeUris.fileHex(id))
                    java.io.File(context.getExternalFilesDir(null), "cache-dump.bin").outputStream().use { out ->
                        c.getCachedSpans(k).sortedBy { it.position }.forEach { sp -> sp.file?.inputStream()?.use { it.copyTo(out) } }
                    }
                }
                if (intent.getBooleanExtra("drop", false) && id != null) `in`.melo.playback.AudioCache.remove(context, listOf(id))
                android.util.Log.i("MeloTest", "current=$id")
                return
            }
            "deadnode" -> { `in`.melo.playback.CdnFallback.testHost = intent.getStringExtra("host"); return }
            "threads" -> {
                Thread.getAllStackTraces().forEach { (t, st) ->
                    val melo = st.any { it.className.startsWith("in.melo") || it.className.contains("media3") } || t.name.contains("ExoPlayer") || t.name.contains("Playback")
                    if (melo && st.isNotEmpty()) android.util.Log.i("MeloTest", "${t.name} ${t.state}: " + st.take(14).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" })
                }
                return
            }
            "playpause" -> { `in`.melo.auto.SharedModel.get(context).ui.playPause(); return }
            "next" -> { `in`.melo.auto.SharedModel.get(context).player.next(); return }
            "jamstate" -> {
                val state = `in`.melo.data.JamController.state.value
                val queue = `in`.melo.auto.SharedModel.get(context).player.state.value.queue
                android.util.Log.i("MeloJam", "state=${state.javaClass.simpleName} queue=${queue.size} last=${queue.lastOrNull()?.id}")
                val playback = `in`.melo.auto.SharedModel.get(context).player.state.value
                android.util.Log.i("MeloJam", "index=${playback.index} queued=${playback.queuedCount} playing=${playback.playing}")
                intent.getStringExtra("uri")?.let { uri ->
                    val found = queue.indexOfFirst { it.id == uri }
                    android.util.Log.i("MeloJam", "queued $uri at=$found of ${queue.size} title=${queue.getOrNull(found)?.title?.isNotBlank()} current=${`in`.melo.auto.SharedModel.get(context).player.state.value.index}")
                }
                (state as? `in`.melo.data.JamController.State.Live)?.let { android.util.Log.i("MeloJam", "session_id=${it.session.id}") }
                return
            }
        }
        if (intent.getStringExtra("do") == "jam") {
            val pending = goAsync()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                try {
                    val jam = `in`.melo.data.SpotifyJam(context.applicationContext)
                    val text = jam.request(intent.getStringExtra("method") ?: "GET", intent.getStringExtra("path").orEmpty(),
                        intent.getStringExtra("json"), expected = (400..499).toSet())
                    runCatching { org.json.JSONObject(text) }.getOrNull()?.let { answer ->
                        android.util.Log.i(`in`.melo.data.SpotifyJam.TAG, "session_id=${answer.optString("session_id")} status=${answer.optString("status")} error=${answer.optString("error_type")}")
                    }
                    android.util.Log.i(`in`.melo.data.SpotifyJam.TAG, "tracks in answer: ${Regex("spotify:track:[A-Za-z0-9]{22}").findAll(text).map { it.value }.distinct().count()} keys=${runCatching { org.json.JSONObject(text).keys().asSequence().toList() }.getOrNull()}")
                } catch (failure: Exception) {
                    android.util.Log.w(`in`.melo.data.SpotifyJam.TAG, "failed: $failure")
                } finally { pending.finish() }
            }
            return
        }
        val host = CarSurfaceHost.active ?: return
        when (intent.getStringExtra("do")) {
            "tap" -> host.onClick(intent.getFloatExtra("x", 0f), intent.getFloatExtra("y", 0f))
            "scroll" -> host.onScroll(intent.getFloatExtra("dx", 0f), intent.getFloatExtra("dy", 0f))
            "player" -> host.nowPlaying.value = intent.getBooleanExtra("open", true)
            "tab" -> runCatching { CarTab.valueOf(intent.getStringExtra("tab").orEmpty()) }.getOrNull()?.let(host::show)
        }
    }
}
