package `in`.melo.auto

import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/**
 * Songs the user (or a Jam's guest) queued leave the queue once played, as in Spotify: when the
 * player moves on from a queued song, that song is taken out. Songs of the playlist or album stay,
 * so "previous" still goes back through them.
 */
object QueuedCleanup {
    fun attach(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) return
                val previous = player.currentMediaItemIndex - 1
                if (previous < 0) return
                // Only the song just left: moving forward by one, from a song marked as queued.
                if (player.getMediaItemAt(previous).mediaMetadata.extras?.getBoolean(QUEUED) == true) player.removeMediaItem(previous)
            }
        })
    }

    /** The mark SpotifyPlayer puts on queued songs (its private QUEUED). */
    private const val QUEUED = "queued"
}
