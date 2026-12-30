/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.sources.SourcePick

/** The names a picked copy's download is kept under, and what they say about it. */
internal object PickFiles {
    private const val VIDEO = "pick:"
    private const val ROW = "~pick~"

    /**
     * The name of [trackId]'s download made from the picked video [videoId]. It holds both, so it never
     * mixes with the song's usual file, nor with a download of the video as a song of its own.
     */
    fun videoKey(trackId: String, videoId: String, ceiling: Long?): String =
        AudioCache.key("$VIDEO$videoId:$trackId" + ceiling?.let { "-${it / 1000}k" }.orEmpty())

    /** The name of [trackId]'s download made from the picked row [rowId] of [addonId]. */
    fun rowKey(addonId: String, rowId: String, trackId: String): String = addonFileKey("$addonId$ROW$rowId", trackId)

    /** The add-on in what [addonOf] reads from a key, with a picked row left out. */
    fun withoutRow(source: String): String = source.substringBefore(ROW)

    /** Whether [key] names a file the listener chose, rather than one Melo matched. */
    fun isPicked(key: String?): Boolean = key != null &&
        (key.startsWith(AudioCache.key(VIDEO)) || (isAddonFileKey(key) && ROW in key))

    /**
     * Whether the download of [trackId] kept under [key] and read from [address] is the copy [pick] asks
     * for. A usual download of the very video that was picked counts too.
     */
    fun holds(key: String?, address: String?, trackId: String, pick: SourcePick): Boolean = when {
        key == null -> false
        pick.isYouTube -> !isAddonFileKey(key) && address?.substringBefore('?') == "${YouTubeUris.SCHEME}://track/${pick.rowId}"
        else -> key == rowKey(pick.sourceId, pick.rowId, trackId)
    }

    /**
     * Whether a finished download may play for a song: the one that holds its pick, or without a pick
     * the usual one. Offline any copy is better than silence.
     */
    fun mayPlay(key: String?, address: String?, trackId: String, pick: SourcePick?, online: Boolean): Boolean = when {
        !online -> true
        pick != null -> holds(key, address, trackId, pick)
        else -> !isPicked(key)
    }
}
