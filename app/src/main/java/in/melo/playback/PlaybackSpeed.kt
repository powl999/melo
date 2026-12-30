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
import android.media.AudioFormat
import androidx.media3.common.MediaItem
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.preferences.SpeedHold
import `in`.melo.data.preferences.holdOf
import `in`.melo.data.preferences.showIdOf
import `in`.melo.data.preferences.speedFor
import `in`.melo.playback.audio.bitperfect.BitPerfectOutput
import `in`.melo.together.Together
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The show an item belongs to, carried in its extras; see [showIdOf]. */
internal const val SHOW_ID = "showId"

val MediaItem.show: String? get() = showIdOf(mediaId, mediaMetadata.extras?.getString(SHOW_ID))

/** The speed and the silences as playback has them now, for the players and for the pages that set them. */
object PlaybackSpeed {
    /** A receiver is playing; it has no speed. */
    val casting = MutableStateFlow(false)

    val hold: Flow<SpeedHold?> = combine(
        casting, Together.state.map { it.inRoom }.distinctUntilChanged(),
        BitPerfectOutput.status.map { it.active }.distinctUntilChanged(), ::holdOf,
    ).distinctUntilChanged()

    fun holdNow(): SpeedHold? = holdOf(casting.value, Together.state.value.inRoom, BitPerfectOutput.status.value.active)

    /**
     * Whether the sound goes out as 32-bit float, where Media3 passes it on untouched and leaves
     * nothing out. Read off the track that is open, as that is what decides it.
     */
    val floatOutput: Flow<Boolean> = AudioOutputStatus.current.map {
        // What was open last stays on record; the phone's own speaker never takes float.
        it.actualEncoding == AudioFormat.ENCODING_PCM_FLOAT && it.routeKind != AudioRouting.Kind.PHONE
    }.distinctUntilChanged()

    fun of(context: Context, item: MediaItem?): Float =
        speedFor(item?.show, SettingsStore.get(context).settings.value, holdNow())

    fun skipsSilence(context: Context): Boolean = holdNow() == null && SettingsStore.get(context).settings.value.skipSilence
}
