/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.utils

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/**
 * Asks the screen for the speed chosen in the settings, while [activity] is on screen. It is a
 * window's preferred refresh rate and nothing harder: the phone still has the last word, and
 * [ScrollRateMeter] finds out what it was.
 */
class ScreenRateController(private val activity: ComponentActivity) : DefaultLifecycleObserver {
    private val settings = SettingsStore.get(activity).settings
    private val device = DeviceState.get(activity)
    private val handler = Handler(Looper.getMainLooper())

    private val screen = MutableStateFlow(activity.screenAbility())
    private val visible = MutableStateFlow(false)
    private val inUse = MutableStateFlow(false)
    private val refused = MutableStateFlow(false)
    private val measured = MutableStateFlow<Float?>(null)
    private val refusal = RateRefusal()
    private val faster = MutableStateFlow(false)
    private val overrun = RateOverrun()
    private val meter = ScrollRateMeter()

    /** What this screen can do, for the setting's choices. */
    val ability: StateFlow<ScreenAbility> = screen

    private val speed = settings.map { it.screenSpeed }.distinctUntilChanged()
    private val limits = combine(
        device.batterySaver, device.thermalStatus.coolingDown(PowerManager.THERMAL_STATUS_MODERATE), refused,
        PerformanceMode.get(activity).now.map { PerformancePause.SCREEN in it }, faster, ::ScreenLimits,
    )
        .stateIn(activity.lifecycleScope, SharingStarted.Eagerly, ScreenLimits(device.batterySaver.value))

    /** The line under the setting. */
    val status: StateFlow<ScreenSpeedStatus> = combine(screen, speed, limits, measured) { screen, speed, limits, measured -> screenSpeedStatus(screen, speed, limits, measured) }
        .stateIn(
            activity.lifecycleScope, SharingStarted.Eagerly,
            screenSpeedStatus(screen.value, settings.value.screenSpeed, ScreenLimits(), null),
        )

    private val displays = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        // Also told of every change of rate, which is no change of the screen.
        override fun onDisplayChanged(displayId: Int) { screen.value = activity.screenAbility() }
    }

    init {
        activity.lifecycle.addObserver(this)
        activity.lifecycleScope.launch {
            // A phone that refused is asked again once something about the question has changed.
            combine(screen.map { it.modes to (it.current.width to it.current.height) }, speed, device.batterySaver) { s, v, b -> Triple(s, v, b) }
                .distinctUntilChanged()
                .collect {
                    refused.value = false
                    refusal.reset()
                    faster.value = false
                    overrun.reset()
                }
        }
        activity.lifecycleScope.launch {
            combine(screen, speed, limits, inUse, visible) { screen, speed, limits, inUse, visible ->
                val rate = if (visible) askedRate(screen, speed, limits, inUse) else NO_RATE
                rate to touchMaySpeedUp(screen, rate)
            }.distinctUntilChanged().collect { (rate, touchLift) -> ask(rate, touchLift) }
        }
    }

    private fun ask(rate: Float, touchLift: Boolean) {
        val window = activity.window ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            window.frameRateBoostOnTouchEnabled != touchLift) window.setFrameRateBoostOnTouchEnabled(touchLift)
        val attributes = window.attributes
        if (attributes.preferredRefreshRate == rate) return
        attributes.preferredRefreshRate = rate
        window.attributes = attributes
    }

    /** The app is being used: touched, scrolled, or moved to another page. */
    fun used() {
        lastUsed = android.os.SystemClock.uptimeMillis()
        if (inUse.value) return
        inUse.value = true
        handler.postDelayed(idleCheck, IDLE_MS)
    }

    private var lastUsed = 0L
    private val idleCheck = object : Runnable {
        override fun run() {
            val left = lastUsed + IDLE_MS - android.os.SystemClock.uptimeMillis()
            if (left > 0) handler.postDelayed(this, left) else inUse.value = false
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        activity.getSystemService<DisplayManager>()?.registerDisplayListener(displays, handler)
        screen.value = activity.screenAbility()
        visible.value = true
        used()
    }

    override fun onStop(owner: LifecycleOwner) {
        activity.getSystemService<DisplayManager>()?.unregisterDisplayListener(displays)
        visible.value = false
    }

    override fun onDestroy(owner: LifecycleOwner) = handler.removeCallbacks(idleCheck)

    /**
     * Times the frames of every scroll of the pages inside it, and lets each scroll pass. It looks
     * only while one runs, on frames the scroll draws anyway.
     */
    fun scrollWatch(scope: CoroutineScope) = object : NestedScrollConnection {
        private var movedAt = 0L
        private var watching = false

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed == Offset.Zero) return Offset.Zero
            movedAt = System.nanoTime()
            if (!watching) {
                watching = true
                scope.launch { try { watch() } finally { watching = false } }
            }
            return Offset.Zero
        }

        private suspend fun watch() {
            used()
            meter.begin()
            while (true) {
                val frame = withFrameNanos { it }
                if (frame - movedAt > SCROLL_OVER_NANOS) break
                meter.frame(frame)
            }
            used()
            scrolled(meter.rate() ?: return)
        }
    }

    private fun scrolled(rate: Float) {
        measured.value = rate
        val asked = activity.window.attributes.preferredRefreshRate
        faster.value = overrun.scrolled(asked, rate)
        if (refused.value) return
        val screenRate = ContextCompat.getDisplayOrDefault(activity).refreshRate
        if (refusal.scrolled(asked, rate, screenRate)) refused.value = true
    }

    private companion object {
        /** Automatic lets go of the screen after this long without a touch, a scroll or a new page. */
        const val IDLE_MS = 30_000L
        const val SCROLL_OVER_NANOS = 80_000_000L
    }
}

/** The activity's screen-speed controller, for the pages to report to; null outside it. */
val LocalScreenRate = staticCompositionLocalOf<ScreenRateController?> { null }

/** Whether the phone is as warm as [status], a PowerManager.THERMAL_STATUS_, and for a minute after it was. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Int>.coolingDown(status: Int): Flow<Boolean> {
    var was = false
    return map { it >= status }.distinctUntilChanged().transformLatest { warm ->
        if (!warm && was) delay(COOL_MS)
        was = warm
        emit(warm)
    }
}

private const val COOL_MS = 60_000L

private fun Activity.screenAbility(): ScreenAbility {
    val display = ContextCompat.getDisplayOrDefault(this)
    fun Display.Mode.plain() = ScreenMode(physicalWidth, physicalHeight, refreshRate)
    return ScreenAbility(
        modes = display.supportedModes.map { it.plain() },
        current = display.mode.plain(),
        adaptive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && display.hasArrSupport(),
        sdk = Build.VERSION.SDK_INT,
    )
}
