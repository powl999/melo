/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import androidx.media3.common.MediaItem

/*
 * What a transition needs to know about a queue row. Melo's queue has no separate entry ids,
 * so two rows match when their item and their "added to queue" mark match.
 */

/** A row's identity beyond its media id; Melo keeps none, so rows are told apart by position. */
val MediaItem.queueEntryId: String?
    get() = null

/** Whether the row was added with "Add to queue" rather than coming from what was played. */
val MediaItem.queueTier: Boolean
    get() = mediaMetadata.extras?.getBoolean("queued") == true

/** Melo plays audio rows only, so no row comes from a music video. */
val MediaItem.isVideoOrigin: Boolean
    get() = false
