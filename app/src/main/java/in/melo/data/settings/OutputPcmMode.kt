/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.settings

/**
 * The PCM format Melo asks Android to open its AudioTrack in.
 *
 * Float is what carries a hi-res sample to the hardware intact: with it off, Media3 reduces every
 * linear-PCM input to 16-bit, since float and 16-bit are the only two tracks its sink opens. It is
 * only used where the route can take it (see [`in`.melo.playback.AudioOutputPolicy]); the phone
 * speaker always stays at 16-bit.
 */
enum class OutputPcmMode(val label: String) {
    PCM_16("16-bit PCM"),
    FLOAT_32("32-bit float"),
    ;

    companion object {
        /** The mode a stored name names, or 16-bit for anything else. */
        fun of(name: String?): OutputPcmMode = entries.firstOrNull { it.name == name } ?: PCM_16
    }
}
