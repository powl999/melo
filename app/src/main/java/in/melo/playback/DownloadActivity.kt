/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.Music

/** Everything being downloaded, and every song that did not finish, as the Downloaded page sums it up. */
internal data class DownloadActivity(
    val running: List<Running> = emptyList(),
    val failed: List<FailedSong> = emptyList(),
    /** How far all of [running] is, counted by the song. */
    val percent: Int = 0,
    val remainingSeconds: Long? = null,
    /** Nothing moves until there is a connection. */
    val waiting: Boolean = false,
) {
    /** One request still going; [total] is 0 while its songs are being looked up. */
    data class Running(val item: Music, val completed: Int, val total: Int, val percent: Int)

    /** A song that did not finish, and the request it belongs to. */
    data class FailedSong(val track: Music, val of: Music)

    val isEmpty: Boolean get() = running.isEmpty() && failed.isEmpty()

    /** The requests to send again for every song that did not finish. */
    val toRetry: List<Music> get() = failed.map { it.of }.distinctBy { it.id }
}

/** How many songs of this request did not finish. */
internal fun CollectionProgress.failedCount(downloads: Map<String, DownloadedTrack>): Int =
    if (isComplete) 0 else collection.tracks.count { downloads[it.id]?.failed == true }

/** Whether songs of this request are still to come, those that failed aside. */
internal fun CollectionProgress.isRunning(downloads: Map<String, DownloadedTrack>): Boolean =
    !isComplete && completed + failedCount(downloads) < total

internal fun downloadActivity(
    collections: Collection<CollectionProgress>, downloads: Map<String, DownloadedTrack>, preparing: List<Music>,
): DownloadActivity {
    val going = collections.filter { it.isRunning(downloads) }
    val lookedUp = going.mapTo(HashSet()) { it.collection.item.id }
    // A song two requests share failed once.
    val failed = collections.filterNot { it.isComplete }.flatMap { request ->
        request.collection.tracks.filter { downloads[it.id]?.failed == true }.map { DownloadActivity.FailedSong(it, request.collection.item) }
    }.distinctBy { it.track.id }
    val songs = going.sumOf { it.total }
    return DownloadActivity(
        running = going.map { DownloadActivity.Running(it.collection.item, it.completed, it.total, it.percent) } +
            preparing.filterNot { it.id in lookedUp }.map { DownloadActivity.Running(it, 0, 0, 0) },
        failed = failed,
        percent = if (songs == 0) 0 else (going.sumOf { it.percent.toLong() * it.total } / songs).toInt(),
        remainingSeconds = going.takeIf { it.isNotEmpty() && it.all { request -> request.remainingSeconds != null } }?.sumOf { it.remainingSeconds ?: 0 },
        waiting = going.isNotEmpty() && going.all { it.paused },
    )
}

/** [records] without one song; a request left with none goes too. */
internal fun withoutTrack(records: Map<String, DownloadCollection>, trackId: String): Map<String, DownloadCollection> =
    records.mapValues { (_, request) -> if (request.tracks.none { it.id == trackId }) request else request.copy(tracks = request.tracks.filterNot { it.id == trackId }) }
        .filterValues { it.tracks.isNotEmpty() }
