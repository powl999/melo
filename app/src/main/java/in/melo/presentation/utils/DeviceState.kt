/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The phone's battery saver and heat, listened to once for the whole app. */
class DeviceState private constructor(context: Context) {
    private val power: PowerManager? = context.getSystemService(PowerManager::class.java)
    private val saver = MutableStateFlow(power?.isPowerSaveMode == true)
    private val heat = MutableStateFlow(0)

    val batterySaver: StateFlow<Boolean> = saver.asStateFlow()

    /** The last PowerManager.THERMAL_STATUS_ value the phone gave; 0, none, before Android 10. */
    val thermalStatus: StateFlow<Int> = heat.asStateFlow()

    init {
        ContextCompat.registerReceiver(
            context,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    saver.value = power?.isPowerSaveMode == true
                }
            },
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && power != null) {
            heat.value = power.currentThermalStatus
            power.addThermalStatusListener(Runnable::run) { heat.value = it }
        }
    }

    companion object {
        @Volatile private var instance: DeviceState? = null
        fun get(context: Context): DeviceState = instance ?: synchronized(this) {
            instance ?: DeviceState(context.applicationContext).also { instance = it }
        }
    }
}
