/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

enum class CollagePattern(
    val storageKey: String,
    val label: String
) {
    COSMIC_SWIRL("cosmic_swirl", "Cosmic Swirl"),
    HONEYCOMB_GROOVE("honeycomb_groove", "Honeycomb Groove"),
    VINYL_STACK("vinyl_stack", "Vinyl Stack"),
    PIXEL_MOSAIC("pixel_mosaic", "Pixel Mosaic"),
    STARDUST_SCATTER("stardust_scatter", "Stardust Scatter");

    companion object {
        val default: CollagePattern = COSMIC_SWIRL

        fun fromStorageKey(value: String?): CollagePattern {
            return entries.firstOrNull { it.storageKey == value } ?: default
        }
    }
}
