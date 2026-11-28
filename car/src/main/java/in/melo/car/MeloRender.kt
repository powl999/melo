package `in`.melo.car

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Rect
import android.os.Bundle
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer

/**
 * Hands one car screen to Melo: the surface Android Auto gives this app, its visible area and the
 * car's taps, drags and flings, sent to Melo's CarRenderService, which draws Melo's interface on
 * the surface. Messages wait until Melo is bound; the latest surface is sent again on reconnection.
 */
class MeloRender(private val context: Context, private val fullScreen: Boolean) : SurfaceCallback {
    private val id = nextId++
    private var melo: Messenger? = null
    private val pending = ArrayList<Message>()
    private var lastSurface: Bundle? = null
    private var lastArea: Bundle? = null
    var available = true
        private set

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            melo = Messenger(binder)
            send(OPEN, Bundle().apply { putBoolean("full", fullScreen) })
            lastSurface?.let { send(SURFACE, it) }
            lastArea?.let { send(VISIBLE, it) }
            pending.forEach { runCatching { melo?.send(it) } }
            pending.clear()
        }
        override fun onServiceDisconnected(name: ComponentName) { melo = null }
    }

    fun start() {
        val intent = Intent().setComponent(ComponentName(MELO, "$MELO.auto.car.CarRenderService"))
        available = runCatching { context.bindService(intent, connection, Context.BIND_AUTO_CREATE) }.getOrDefault(false)
    }

    fun stop() {
        send(CLOSE, Bundle())
        runCatching { context.unbindService(connection) }
        melo = null
    }

    fun action(name: String) = send(ACTION, Bundle().apply { putString("action", name) })

    private fun send(what: Int, data: Bundle) {
        val message = Message.obtain(null, what, id, 0).apply { this.data = data }
        val target = melo
        if (target == null) { if (what != OPEN) pending += message; return }
        runCatching { target.send(message) }
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface ?: return
        val data = Bundle().apply {
            putParcelable("surface", surface)
            putInt("width", container.width); putInt("height", container.height); putInt("dpi", container.dpi)
        }
        lastSurface = data
        send(SURFACE, data)
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        val data = Bundle().apply {
            putInt("l", visibleArea.left); putInt("t", visibleArea.top); putInt("r", visibleArea.right); putInt("b", visibleArea.bottom)
        }
        lastArea = data
        send(VISIBLE, data)
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        lastSurface = null
        send(SURFACE_GONE, Bundle())
    }

    override fun onClick(x: Float, y: Float) = send(CLICK, point(x, y))
    override fun onScroll(distanceX: Float, distanceY: Float) = send(SCROLL, point(distanceX, distanceY))
    override fun onFling(velocityX: Float, velocityY: Float) = send(FLING, point(velocityX, velocityY))

    private fun point(x: Float, y: Float) = Bundle().apply { putFloat("x", x); putFloat("y", y) }

    /** Melo's message numbers (in.melo.auto.car.CarRenderService). */
    private companion object {
        const val MELO = "in.melo"
        const val OPEN = 1
        const val SURFACE = 2
        const val VISIBLE = 3
        const val SURFACE_GONE = 4
        const val CLICK = 5
        const val SCROLL = 6
        const val FLING = 7
        const val ACTION = 8
        const val CLOSE = 9
        var nextId = 1
    }
}
