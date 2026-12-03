/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.diagnostics

/** Diagnostics hooks, disabled: Melo records no performance trace. */
object AdvancedPerformanceDiagnostics {
    const val isEnabled = false
    object EventTypes { const val AUDIO_EFFECT = "audio_effect"; const val UI = "ui" }
    suspend fun <T> traceSuspend(@Suppress("UNUSED_PARAMETER") name: String, block: suspend () -> T): T = block()
    fun recordEvent(type: String, name: String, details: Map<String, String> = emptyMap()) = Unit
    inline fun recordEventIfEnabled(type: String, name: String, elapsedRealtimeMs: Long = 0L, details: () -> Map<String, String> = { emptyMap() }) = Unit
}
