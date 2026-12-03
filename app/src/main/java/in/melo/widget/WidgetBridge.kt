/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import `in`.melo.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow

/** What the app lends the widgets while it runs: Like and Shuffle act on its player and library. */
object WidgetBridge {
    @Volatile var toggleLike: (() -> Unit)? = null
    @Volatile var toggleShuffle: (() -> Unit)? = null

    /** The app's part of the snapshot: whether the track is liked, can be, and shuffle. */
    fun publishApp(context: Context, mediaId: String?, liked: Boolean, canLike: Boolean, shuffle: Boolean) {
        val current = MediaWidgetSnapshot.load(context)
        if (current.mediaId != mediaId) return
        val next = current.copy(isLiked = liked, canLike = canLike, shuffleEnabled = shuffle)
        if (next == current) return
        MediaWidgetSnapshot.save(context, next)
        MediaWidget.refresh(context)
    }

    /** The service's part: the track, play or pause, and where it sits in the queue. */
    fun publishPlayer(context: Context, player: Player) {
        val item = player.currentMediaItem
        val current = MediaWidgetSnapshot.load(context)
        val next = if (item == null) MediaWidgetSnapshot.EMPTY.copy(
            // A queue that was cleared keeps the last track on screen, paused, rather than nothing.
            mediaId = current.mediaId, title = current.title, artist = current.artist, artworkUrl = current.artworkUrl,
        ) else {
            val sameTrack = current.mediaId == item.mediaId
            MediaWidgetSnapshot(
                mediaId = item.mediaId,
                title = item.mediaMetadata.title?.toString().orEmpty(),
                artist = item.mediaMetadata.artist?.toString().orEmpty(),
                artworkUrl = `in`.melo.playback.CarArtworkProvider.sourceOf(item.mediaMetadata.artworkUri),
                isPlaying = player.playWhenReady,
                hasPrevious = true,
                hasNext = player.hasNextMediaItem(),
                isLiked = sameTrack && current.isLiked,
                canLike = sameTrack && current.canLike,
                shuffleEnabled = current.shuffleEnabled,
            )
        }
        if (next == current) return
        MediaWidgetSnapshot.save(context, next)
        MediaWidget.refresh(context)
    }
}

/** Opens Melo on the full player, from a widget or the Quick Settings tile. */
object PlayerDeepLink {
    const val EXTRA_OPEN_PLAYER = "in.melo.extra.OPEN_PLAYER"

    /** Set when the app is asked to show the player; the player sheet clears it once shown. */
    val requested = MutableStateFlow(false)

    fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_PLAYER, false) == true) {
            intent.removeExtra(EXTRA_OPEN_PLAYER)
            requested.value = true
        }
    }

    /**
     * No action and no launcher category: an explicit component with no action always reaches
     * onNewIntent, while a launcher-shaped intent can just bring the task forward.
     */
    fun openPlayer(context: Context): PendingIntent = PendingIntent.getActivity(
        context, REQUEST_OPEN_PLAYER,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_PLAYER, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private const val REQUEST_OPEN_PLAYER = 4_000
}
