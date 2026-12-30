/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.utils

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.compositionLocalOf
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.ui.glass.MeloSurfaceStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What Performance mode can rest. [key] is how [AppSettings.performanceKeeps] names it. */
enum class PerformancePause(val key: String) {
    GLASS("glass"), BLUR("blur"), BACKGROUND("background"), COVERS("covers"), BARS("bars"), SCREEN("screen")
}

/** Why Performance mode is on. */
enum class PerformanceReason { CHOSEN, BATTERY_SAVER, HEAT }

/** Whether Performance mode set to [mode] is on right now, and why; null while it is not. */
fun performanceReason(mode: String, batterySaver: Boolean, hot: Boolean): PerformanceReason? = when {
    mode == AppSettings.PERFORMANCE_ON -> PerformanceReason.CHOSEN
    mode == AppSettings.PERFORMANCE_OFF -> null
    batterySaver -> PerformanceReason.BATTERY_SAVER
    hot -> PerformanceReason.HEAT
    else -> null
}

/** What rests for [reason], but for what the listener [keeps] going. */
fun performancePauses(reason: PerformanceReason?, keeps: Set<String>): Set<PerformancePause> =
    if (reason == null) emptySet() else PerformancePause.entries.filterNotTo(LinkedHashSet()) { it.key in keeps }

/**
 * These settings as they are drawn while [pauses] rest. Only for drawing: what is saved is never
 * replaced by it, so everything is back as it was once Performance mode ends.
 */
fun AppSettings.resting(pauses: Set<PerformancePause>): AppSettings = if (pauses.isEmpty()) this else copy(
    surfaceStyle = if (PerformancePause.GLASS in pauses) MeloSurfaceStyle.SOLID.key else surfaceStyle,
    disableBlur = disableBlur || PerformancePause.BLUR in pauses,
    animatedCanvas = animatedCanvas && PerformancePause.COVERS !in pauses,
    lockScreenAnimated = lockScreenAnimated && PerformancePause.COVERS !in pauses,
)

/** Follows the setting, the battery saver and the phone's heat, once for the whole app. */
class PerformanceMode private constructor(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings = SettingsStore.get(context).settings
    private val device = DeviceState.get(context)

    val reason: StateFlow<PerformanceReason?> = combine(
        settings.map { it.performanceMode }.distinctUntilChanged(), device.batterySaver,
        device.thermalStatus.coolingDown(PowerManager.THERMAL_STATUS_SEVERE), ::performanceReason,
    ).stateIn(scope, SharingStarted.Eagerly, performanceReason(settings.value.performanceMode, device.batterySaver.value, false))

    /** What should rest. */
    val now: StateFlow<Set<PerformancePause>> = combine(
        reason, settings.map { it.performanceKeeps }.distinctUntilChanged(), ::performancePauses,
    ).stateIn(scope, SharingStarted.Eagerly, performancePauses(reason.value, settings.value.performanceKeeps))

    private val mutableDrawn = MutableStateFlow(now.value)
    /** What rests on screen. It follows [now] at the next [turn], so nothing changes under a finger. */
    val drawn: StateFlow<Set<PerformancePause>> = mutableDrawn.asStateFlow()

    /** A new page or song, or Melo left the screen: the moment to change over. */
    fun turn() { mutableDrawn.value = now.value }

    companion object {
        @Volatile private var instance: PerformanceMode? = null
        fun get(context: Context): PerformanceMode = instance ?: synchronized(this) {
            instance ?: PerformanceMode(context.applicationContext).also { instance = it }
        }
    }
}

/** What rests in the pages below; see [PerformanceMode.drawn]. */
val LocalPerformancePauses = compositionLocalOf<Set<PerformancePause>> { emptySet() }
