package `in`.melo.auto

import android.app.Activity
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import `in`.melo.MeloModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fork: Melo on GlassDrive's car screen. GlassDrive (app.glassdrive) runs the real phone app on
 * its own virtual display, named "GlassDrive <package>". There Melo keeps its own design and only
 * behaves like a car app: a song started by a tap opens the full player (Paul 18.12.), and the
 * update prompt waits for the phone.
 */
object GlassDrive {
    private const val DISPLAY_PREFIX = "GlassDrive"
    /**
     * Test without a car: lays out as if on GlassDrive's display, e.g. on a simulated second display:
     * adb shell am start --display <id> -n in.melo/.MainActivity --ez in.melo.debug.FAKE_GLASSDRIVE true
     */
    private const val EXTRA_FAKE = "in.melo.debug.FAKE_GLASSDRIVE"
    @Volatile private var fake = false

    private val mutableOnCar = MutableStateFlow(false)
    /** The Melo screen is on GlassDrive's car display right now. */
    val onCar: StateFlow<Boolean> = mutableOnCar.asStateFlow()

    private val started = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** GlassDrive needs API 31+ (its minSdk), so below 30 there can be no car display: false.
     * The guard is a statement, not a lambda: lint does not follow an SDK check through runCatching. */
    fun isCarDisplay(activity: Activity): Boolean {
        if (fake) return true
        if (Build.VERSION.SDK_INT < 30) return false
        return try {
            activity.display?.name?.startsWith(DISPLAY_PREFIX) == true
        } catch (failure: Throwable) {
            false
        }
    }

    /** Called by [MeloModel.play]: a new queue was started (a tap, never the next song of a queue). */
    fun playbackStarted() { started.tryEmit(Unit) }

    /**
     * Follows the activity between the phone and the car: GlassDrive moves the same task between
     * displays, which is a configuration change here (MainActivity handles it), not a new activity.
     */
    fun watch(activity: ComponentActivity) {
        fun update() { mutableOnCar.value = isCarDisplay(activity) }
        activity.intent?.takeIf { it.hasExtra(EXTRA_FAKE) }?.let { fake = it.getBooleanExtra(EXTRA_FAKE, false) }
        update()
        activity.addOnConfigurationChangedListener { update() }
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = update()
            override fun onDestroy(owner: LifecycleOwner) { if (!activity.isChangingConfigurations) mutableOnCar.value = false }
        })
        activity.lifecycleScope.launch {
            started.collectLatest {
                if (!mutableOnCar.value) return@collectLatest
                val model = SharedModel.get(activity)
                // The sheet only exists once there is a song: wait for the player to have it.
                withTimeoutOrNull(5_000) { model.player.state.first { it.track != null } } ?: return@collectLatest
                // Wide (the side player beside the pages): its own full screen. Narrow: the sheet.
                if (!model.ui.settings.value.sidePlayerFullScreen) model.ui.updateSettings { it.copy(sidePlayerFullScreen = true) }
                model.ui.expandPlayerSheet()
            }
        }
    }
}
