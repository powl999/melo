/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import `in`.melo.data.youtube.MatchQuery
import `in`.melo.data.youtube.TrackMatcher

/**
 * A liked song should also end up in the Spotify collection (Paul 30.12.). A like without a Spotify
 * id is matched against Spotify search results with the scoring that finds the YouTube Music
 * recording of a Spotify track, run the other way round.
 */
object LikedSync {
    /** The search result that is the liked track, or null when nothing is confident enough to save. */
    fun hitFor(like: Music, hits: List<Music>): Music? =
        TrackMatcher.bestMatch(
            MatchQuery("", like.title, like.subtitle, like.durationMs, like.album),
            hits.filter { it.kind == MusicKind.Track },
            emptyList(),
        )?.takeIf { it.second >= TrackMatcher.CONFIDENT }?.first
}