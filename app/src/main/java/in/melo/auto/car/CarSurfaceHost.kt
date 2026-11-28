package `in`.melo.auto.car

import android.app.Activity
import android.app.Presentation
import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import `in`.melo.auto.SharedModel

/**
 * Draws Melo's interface on the surface Android Auto hands a navigation app.
 *
 * The surface becomes a private virtual display; a [Presentation] on it holds a [ComposeView]
 * with the same interface as the phone, on the same shared model. The car reports taps, drags and
 * flings without the raw touch stream: they are turned back into touch events for the interface.
 */
internal class CarSurfaceHost(private val carContext: CarContext, val fullScreen: Boolean) :
    SurfaceCallback, LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner,
    OnBackPressedDispatcherOwner, ActivityResultRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    private val main = Handler(Looper.getMainLooper())
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()
    override val onBackPressedDispatcher = OnBackPressedDispatcher()
    override val activityResultRegistry = object : ActivityResultRegistry() {
        // Nothing can be asked on the car screen: permission and picker requests end as declined.
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            main.post { dispatchResult(requestCode, Activity.RESULT_CANCELED, null) }
        }
    }

    /** The page shown, picked from the menu in Android Auto's card. */
    val tab = mutableStateOf(CarTab.Home)
    /** A playlist, album or artist opened over the page, if any. */
    val opened = mutableStateOf<`in`.melo.data.Music?>(null)
    /** The player over the whole screen. */
    val nowPlaying = mutableStateOf(false)
    /** The last playlist, album or artist opened: the queue offers the way back to it. */
    val lastOpened = mutableStateOf<`in`.melo.data.Music?>(null)
    fun show(page: CarTab) { tab.value = page; opened.value = null; nowPlaying.value = false }
    fun reopen(item: `in`.melo.data.Music) { tab.value = CarTab.Home; opened.value = item; nowPlaying.value = false }

    /** The part of the surface the car does not cover with its own controls, in pixels. */
    val visibleArea = mutableStateOf<Rect?>(null)
    private var display: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var attached = false

    init {
        savedState.performAttach()
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun attach() {
        if (attached) return
        attached = true
        active = this
        SharedModel.acquire(this)
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
    }

    fun startCarApp(intent: android.content.Intent) = runCatching { carContext.startCarApp(intent) }

    fun back() { if (onBackPressedDispatcher.hasEnabledCallbacks()) onBackPressedDispatcher.onBackPressed() }

    fun close() {
        if (active === this) active = null
        release()
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
        if (attached) SharedModel.release(this)
        attached = false
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        active = this
        val surface = container.surface ?: return
        release()
        val manager = carContext.getSystemService(DisplayManager::class.java)
        val virtual = manager.createVirtualDisplay("Melo car", container.width, container.height, container.dpi, surface, 0)
        display = virtual
        presentation = CarPresentation(carContext, virtual.display, container.dpi).also { it.show() }
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) { this.visibleArea.value = Rect(visibleArea) }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        release()
    }

    private fun release() {
        endDrag()
        if (registry.currentState.isAtLeast(Lifecycle.State.STARTED)) registry.currentState = Lifecycle.State.CREATED
        presentation?.dismiss(); presentation = null
        display?.release(); display = null
    }

    // Touch -------------------------------------------------------------------------------------

    private var downTime = 0L
    private var dragX = 0f
    private var dragY = 0f
    private var dragging = false
    private val endDragLater = Runnable { endDrag() }

    private fun send(action: Int, x: Float, y: Float, time: Long = SystemClock.uptimeMillis()) {
        val root = presentation?.window?.decorView ?: return
        val event = MotionEvent.obtain(downTime, time, action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        root.dispatchTouchEvent(event)
        event.recycle()
    }

    override fun onClick(x: Float, y: Float) {
        endDrag()
        downTime = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, x, y, downTime)
        main.postDelayed({ send(MotionEvent.ACTION_UP, x, y) }, TAP_MS)
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        if (!dragging) {
            val area = visibleArea.value
            dragX = area?.exactCenterX() ?: ((display?.display?.mode?.physicalWidth ?: 0) / 2f)
            dragY = area?.exactCenterY() ?: ((display?.display?.mode?.physicalHeight ?: 0) / 2f)
            downTime = SystemClock.uptimeMillis()
            dragging = true
            send(MotionEvent.ACTION_DOWN, dragX, dragY, downTime)
        }
        dragX -= distanceX
        dragY -= distanceY
        send(MotionEvent.ACTION_MOVE, dragX, dragY)
        main.removeCallbacks(endDragLater)
        main.postDelayed(endDragLater, DRAG_END_MS)
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        if (!dragging) return
        main.removeCallbacks(endDragLater)
        // A few steps at the car's velocity, so the list's own fling picks it up.
        var time = SystemClock.uptimeMillis()
        repeat(FLING_STEPS) {
            time += FRAME_MS
            dragX += velocityX * FRAME_MS / 1000f
            dragY += velocityY * FRAME_MS / 1000f
            send(MotionEvent.ACTION_MOVE, dragX, dragY, time)
        }
        send(MotionEvent.ACTION_UP, dragX, dragY, time + 1)
        dragging = false
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = Unit

    private fun endDrag() {
        main.removeCallbacks(endDragLater)
        if (!dragging) return
        dragging = false
        send(MotionEvent.ACTION_UP, dragX, dragY)
    }

    private inner class CarPresentation(context: Context, display: Display, private val dpi: Int) :
        Presentation(context, display, `in`.melo.R.style.Theme_Melo) {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val view = ComposeView(getContext()).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent { CarContent(this@CarSurfaceHost, dpi) }
            }
            setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            window?.decorView?.let { decor ->
                decor.setViewTreeLifecycleOwner(this@CarSurfaceHost)
                decor.setViewTreeSavedStateRegistryOwner(this@CarSurfaceHost)
                decor.setViewTreeViewModelStoreOwner(SharedModel)
                decor.setViewTreeOnBackPressedDispatcherOwner(this@CarSurfaceHost)
            }
        }
    }

    companion object {
        /** The car screen open now, for [CarTestInput]. */
        @Volatile var active: CarSurfaceHost? = null

        const val TAP_MS = 60L
        const val DRAG_END_MS = 120L
        const val FRAME_MS = 8L
        const val FLING_STEPS = 4
    }
}
