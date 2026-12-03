/*
 * Copyright (C) 2026 BitChord Project
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 */
package `in`.melo.data.settings

import `in`.melo.data.preferences.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Unprocessed output to a DAC.
 *
 * Bit-perfect output bypasses loudness normalization, crossfade, AutoMix, playback speed and
 * software volume: any of them would change the samples. Volume belongs to the DAC.
 *
 * See [`in`.melo.playback.audio.bitperfect.BitPerfectOutput].
 */
enum class BitPerfectMode {
    OFF,

    /** Melo's own USB Audio Class driver on libusb: any Android version, volume set on the DAC itself. Requires USB permission. */
    USB_DIRECT,

    /** An AAudio exclusive stream to a built-in DAC, for digital audio players. */
    DAP_EXCLUSIVE,

    /** Android 14's bit-perfect mixer for a USB DAC. */
    USB_ANDROID,
    ;

    /** Whether this Android version can use the mode at all. */
    val isSupported: Boolean
        get() = when (this) {
            OFF, USB_DIRECT -> true
            USB_ANDROID -> android.os.Build.VERSION.SDK_INT >= 34
            DAP_EXCLUSIVE -> android.os.Build.VERSION.SDK_INT >= 27
        }

    companion object {
        /** The mode a stored name names, or [OFF] for anything else. */
        fun of(name: String?): BitPerfectMode = entries.firstOrNull { it.name == name } ?: OFF
    }
}

/**
 * The bit-perfect settings as live values, read on the playback thread for every format. Kept in
 * step with [AppSettings] by the playback service through [apply].
 */
object BitPerfectSettings {
    val bitPerfectMode = MutableStateFlow(BitPerfectMode.OFF)

    /** Direct USB may open a DAC whose volume cannot be set from the phone: it then plays at full level. */
    val usbAllowFixedVolume = MutableStateFlow(false)

    /** A DAC that cannot take a track as it is gets the closest format it has, rather than normal output. */
    val convertForLimitedDac = MutableStateFlow(false)

    fun apply(settings: AppSettings) {
        bitPerfectMode.value = BitPerfectMode.of(settings.bitPerfectMode).takeIf { it.isSupported } ?: BitPerfectMode.OFF
        usbAllowFixedVolume.value = settings.usbAllowFixedVolume
        convertForLimitedDac.value = settings.convertForLimitedDac
    }
}
