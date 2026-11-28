package `in`.melo.auto.car

import android.app.Service
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.view.Surface
import `in`.melo.data.JamController

/**
 * Melo's side of the car screens. The "Melo Car" app gets each screen's surface and the car's
 * taps from Android Auto and sends them here; Melo draws its interface on the surface
 * ([CarSurfaceHost]), with the same model as the phone. Every change to the car screens thus ships
 * with Melo; Melo Car only passes things along.
 *
 * Bound only by apps signed with Melo's key (the service's signature permission).
 */
class CarRenderService : Service() {
    private val hosts = HashMap<Int, CarSurfaceHost>()

    private val handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(message: Message) {
            val data = message.data
            val id = message.arg1
            when (message.what) {
                OPEN -> if (id !in hosts) hosts[id] = CarSurfaceHost(this@CarRenderService, data.getBoolean(KEY_FULL)).also { it.attach() }
                SURFACE -> {
                    val surface = if (android.os.Build.VERSION.SDK_INT >= 33) data.getParcelable(KEY_SURFACE, Surface::class.java)
                        else @Suppress("DEPRECATION") data.getParcelable(KEY_SURFACE)
                    if (surface != null) hosts[id]?.onSurfaceAvailable(surface, data.getInt(KEY_WIDTH), data.getInt(KEY_HEIGHT), data.getInt(KEY_DPI))
                }
                VISIBLE -> hosts[id]?.onVisibleAreaChanged(Rect(data.getInt("l"), data.getInt("t"), data.getInt("r"), data.getInt("b")))
                SURFACE_GONE -> hosts[id]?.onSurfaceDestroyed()
                CLICK -> hosts[id]?.onClick(data.getFloat("x"), data.getFloat("y"))
                SCROLL -> hosts[id]?.onScroll(data.getFloat("x"), data.getFloat("y"))
                FLING -> hosts[id]?.onFling(data.getFloat("x"), data.getFloat("y"))
                ACTION -> hosts[id]?.let { host ->
                    when (data.getString(KEY_ACTION)) {
                        "home" -> host.show(CarTab.Home)
                        "jam" -> {
                            if (JamController.state.value !is JamController.State.Live) JamController.start(this@CarRenderService)
                            host.nowPlaying.value = true
                        }
                    }
                }
                CLOSE -> hosts.remove(id)?.close()
            }
        }
    }
    private val messenger = Messenger(handler)

    override fun onBind(intent: Intent): IBinder = messenger.binder

    override fun onUnbind(intent: Intent): Boolean {
        // Melo Car went away (the car disconnected): its screens with it.
        hosts.values.forEach { it.close() }
        hosts.clear()
        return false
    }

    /** The messages Melo Car sends: the same numbers on both sides (melo-car's MeloRender). */
    companion object {
        const val OPEN = 1
        const val SURFACE = 2
        const val VISIBLE = 3
        const val SURFACE_GONE = 4
        const val CLICK = 5
        const val SCROLL = 6
        const val FLING = 7
        const val ACTION = 8
        const val CLOSE = 9
        const val KEY_FULL = "full"
        const val KEY_SURFACE = "surface"
        const val KEY_WIDTH = "width"
        const val KEY_HEIGHT = "height"
        const val KEY_DPI = "dpi"
        const val KEY_ACTION = "action"
    }
}
