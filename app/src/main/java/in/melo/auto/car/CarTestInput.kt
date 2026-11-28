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
 */
class CarTestInput : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Protocol checks of the Jam against the real service, logged under MeloJam.
        if (intent.getStringExtra("do") == "connect") {
            val pending = goAsync()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                try { `in`.melo.data.SpotifyConnectProbe.run(context.applicationContext, intent.getStringExtra("json")) }
                catch (failure: Exception) { android.util.Log.w("MeloConnect", "failed: $failure") }
                finally { pending.finish() }
            }
            return
        }
        if (intent.getStringExtra("do") == "jam") {
            val pending = goAsync()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                try {
                    val jam = `in`.melo.data.SpotifyJam(context.applicationContext)
                    jam.request(intent.getStringExtra("method") ?: "GET", intent.getStringExtra("path").orEmpty(),
                        intent.getStringExtra("json"), expected = (400..499).toSet())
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
