/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import androidx.media3.common.C
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * One deck as the session sees it. Skips end a blend in progress first, any other change of
 * course drops the AutoMix visual, and during a loop mix the playhead is the mix's own.
 */
@UnstableApi
internal class MixSessionPlayer(
    player: Player,
    private val crossfade: CrossfadeController,
) : ForwardingPlayer(player) {
    private val listeners = java.util.concurrent.CopyOnWriteArraySet<Player.Listener>()
    private var lastMixPositionMs = C.TIME_UNSET

    override fun addListener(listener: Player.Listener) {
        listeners += listener
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners -= listener
        super.removeListener(listener)
    }

    override fun getCurrentPosition(): Long = crossfade.loopPositionMs() ?: super.getCurrentPosition()
    override fun getContentPosition(): Long = crossfade.loopPositionMs() ?: super.getContentPosition()

    /** Re-anchors every controller on the loop mix's playhead: a wrap is a jump back, a re-anchor moves forward. */
    fun announceMixPosition(wrapped: Boolean) {
        val now = currentPosition
        val before = if (wrapped && lastMixPositionMs != C.TIME_UNSET) lastMixPositionMs else (now - 1).coerceAtLeast(0L)
        lastMixPositionMs = now
        fun info(position: Long) = Player.PositionInfo(null, currentMediaItemIndex, currentMediaItem, null,
            currentPeriodIndex, position, position, C.INDEX_UNSET, C.INDEX_UNSET)
        val old = info(before)
        val new = info(now)
        listeners.forEach { it.onPositionDiscontinuity(old, new, Player.DISCONTINUITY_REASON_INTERNAL) }
        val events = Player.Events(FlagSet.Builder().add(Player.EVENT_POSITION_DISCONTINUITY).build())
        listeners.forEach { it.onEvents(this, events) }
    }

    private fun interrupt() = crossfade.cancelAutoMixVisual()

    override fun pause() { interrupt(); super.pause() }
    override fun stop() { interrupt(); super.stop() }
    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (!playWhenReady) interrupt()
        super.setPlayWhenReady(playWhenReady)
    }
    override fun seekTo(positionMs: Long) { interrupt(); super.seekTo(positionMs) }
    override fun seekBack() { interrupt(); super.seekBack() }
    override fun seekForward() { interrupt(); super.seekForward() }
    override fun seekToPrevious() { interrupt(); crossfade.onSkipRequested(); super.seekToPrevious() }
    override fun seekToDefaultPosition() { interrupt(); super.seekToDefaultPosition() }
    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        interrupt(); crossfade.onSkipRequested(); super.seekToDefaultPosition(mediaItemIndex)
    }
    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        interrupt(); crossfade.onSkipRequested(); super.seekTo(mediaItemIndex, positionMs)
    }
    override fun seekToNext() { interrupt(); crossfade.onSkipRequested(); super.seekToNext() }
    override fun seekToNextMediaItem() { interrupt(); crossfade.onSkipRequested(); super.seekToNextMediaItem() }
    override fun seekToPreviousMediaItem() { interrupt(); crossfade.onSkipRequested(); super.seekToPreviousMediaItem() }

    override fun setMediaItems(mediaItems: List<MediaItem>) { interrupt(); super.setMediaItems(mediaItems) }
    override fun setMediaItems(mediaItems: List<MediaItem>, resetPosition: Boolean) {
        interrupt(); super.setMediaItems(mediaItems, resetPosition)
    }
    override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) {
        interrupt(); super.setMediaItems(mediaItems, startIndex, startPositionMs)
    }
    override fun addMediaItems(index: Int, mediaItems: List<MediaItem>) { interrupt(); super.addMediaItems(index, mediaItems) }
    override fun addMediaItems(mediaItems: List<MediaItem>) { interrupt(); super.addMediaItems(mediaItems) }
    override fun removeMediaItems(fromIndex: Int, toIndex: Int) { interrupt(); super.removeMediaItems(fromIndex, toIndex) }
    override fun removeMediaItem(index: Int) { interrupt(); super.removeMediaItem(index) }
    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {
        interrupt(); super.moveMediaItems(fromIndex, toIndex, newIndex)
    }
    override fun moveMediaItem(currentIndex: Int, newIndex: Int) { interrupt(); super.moveMediaItem(currentIndex, newIndex) }
    override fun replaceMediaItems(fromIndex: Int, toIndex: Int, mediaItems: List<MediaItem>) {
        interrupt(); super.replaceMediaItems(fromIndex, toIndex, mediaItems)
    }
    override fun clearMediaItems() { interrupt(); super.clearMediaItems() }
}
