/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.settings

import android.content.Context
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Live state for crossfade and AutoMix, read by the playback engine and the player screen.
 * The three choices the user makes are mirrored from [SettingsStore], which keeps them saved;
 * everything else describes the transition playing now.
 */
object MixSettings {
    /** Seconds of plain crossfade, 0 for none. */
    val crossfadeSeconds = MutableStateFlow(0)

    /** AutoMix on: transitions are planned from each track's analysis. */
    val smartFadeEnabled = MutableStateFlow(false)

    val automixPerformanceMode = MutableStateFlow(AutomixPerformanceMode.BALANCED)

    /** The speed the playing track was set to, without what AutoMix adds through a blend; the lyrics run on it. */
    val playbackSpeed = MutableStateFlow(1.0f)

    val smartMixInProgress = MutableStateFlow(false)
    val smartMixBlend = MutableStateFlow<MixBlend?>(null)
    val smartMixView = MutableStateFlow<MixTransitionView?>(null)
    val smartMixProgress = MutableStateFlow(0f)
    val smartMixPreview = MutableStateFlow<MixTransitionView?>(null)
    val mixViewOpen = MutableStateFlow(false)
    val smartAnalysis = MutableStateFlow(SmartAnalysis())
    val automixDetail = MutableStateFlow<String?>(null)
    val smartTransitionWindow = MutableStateFlow<TransitionWindow?>(null)

    @Volatile private var bound = false

    /** Follows the saved settings from now on. Safe to call from every entry point. */
    fun bind(context: Context) {
        if (bound) return
        synchronized(this) {
            if (bound) return
            bound = true
        }
        val store = SettingsStore.get(context.applicationContext)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        fun apply(s: `in`.melo.data.preferences.AppSettings) {
            crossfadeSeconds.value = s.crossfadeSeconds.coerceIn(0, MAX_CROSSFADE_SECONDS)
            smartFadeEnabled.value = s.automixEnabled
            automixPerformanceMode.value = AutomixPerformanceMode.entries.firstOrNull { it.name == s.automixPerformance }
                ?: AutomixPerformanceMode.BALANCED
        }
        apply(store.settings.value)
        scope.launch { store.settings.drop(1).collect { apply(it) } }
    }

    const val MAX_CROSSFADE_SECONDS = 12
}
