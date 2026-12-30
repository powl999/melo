/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.app.Activity
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** The Bluetooth outputs a phone in a car without Android Auto plays through, known by their names. */
internal object CarBluetooth {
    /** The names of the Bluetooth outputs connected now, as they come and go. */
    fun connected(context: Context): Flow<Set<String>> = callbackFlow {
        val audio = context.applicationContext.getSystemService(AudioManager::class.java)
        fun send() { trySend(names(audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS))) }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = send()
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = send()
        }
        audio.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        send()
        awaitClose { audio.unregisterAudioDeviceCallback(callback) }
    }.conflate().distinctUntilChanged()

    private fun names(devices: Array<AudioDeviceInfo>): Set<String> = devices
        .filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || (Build.VERSION.SDK_INT >= 31 && it.type in LE_AUDIO) }
        // A device that gives no name is reported under the phone's own.
        .mapNotNullTo(LinkedHashSet()) { it.productName?.toString()?.trim()?.takeIf { name -> name.isNotEmpty() && name != Build.MODEL } }

    /**
     * Keeps [activity]'s screen on while [playing] music goes to one of the [marked] cars. Runs until
     * it is cancelled, and leaves the screen to the phone's own timeout from then on.
     */
    suspend fun keepScreenOn(activity: Activity, marked: Flow<List<String>>, playing: Flow<Boolean>) {
        combine(connected(activity), marked, playing) { names, cars, plays -> plays && cars.any { it in names } }
            .distinctUntilChanged()
            .collectLatest { on ->
                if (!on) return@collectLatest
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                try { awaitCancellation() } finally { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
    }

    private val LE_AUDIO = setOf(AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER)
}
