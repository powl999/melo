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
