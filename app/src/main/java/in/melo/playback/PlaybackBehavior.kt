/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.Context
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.provider.Settings
import androidx.media3.common.Player
import `in`.melo.data.preferences.SettingsStore

/** The playback rules of the settings that depend on the audio output. */
internal class PlaybackBehavior(context: Context, private val player: Player) : AutoCloseable {
    private val settings = SettingsStore.get(context)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val resolver = context.contentResolver
    private var pausedByNoisyOutput = false
    private var pausedBySilence = false
    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            pausedByNoisyOutput = !playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
            // Any other pause or play is the listener's own, so turning the volume up leaves it alone.
            if (playWhenReady || reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) pausedBySilence = false
        }
    }
    // The player only reports device volume when it controls it, so the music stream is watched directly.
    private val volume = object : ContentObserver(Handler(player.applicationLooper)) {
        override fun onChange(selfChange: Boolean) {
            val silent = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 || audio.isStreamMute(AudioManager.STREAM_MUSIC)
            val rules = settings.settings.value
            if (silent && rules.pauseOnVolumeZero && player.isPlaying) {
                player.pause()
                pausedBySilence = true
            } else if (!silent && pausedBySilence) {
                // Only a pause the silence caused is undone when the volume comes back up.
                pausedBySilence = false
                if (rules.pauseOnVolumeZero && rules.resumeOnVolumeUp && !player.playWhenReady) player.play()
            }
        }
    }
    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            if (pausedByNoisyOutput && settings.settings.value.resumeOnHeadphones && addedDevices.any { it.isSink && it.type in HEADPHONES }) {
                pausedByNoisyOutput = false
                player.play()
            }
        }
    }
    fun start() {
        player.addListener(listener)
        audio.registerAudioDeviceCallback(devices, Handler(player.applicationLooper))
        resolver.registerContentObserver(Settings.System.CONTENT_URI, true, volume)
    }
    override fun close() {
        player.removeListener(listener)
        audio.unregisterAudioDeviceCallback(devices)
        resolver.unregisterContentObserver(volume)
    }
    private companion object {
        val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLE_HEADSET,
        )
    }
}
