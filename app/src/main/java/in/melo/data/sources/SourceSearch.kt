/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.sources

import `in`.melo.data.Music
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.addons.AddonConfig
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.addons.AddonTrack
import `in`.melo.data.youtube.YouTubeMusic
import `in`.melo.data.youtube.mergeVideoUploads
import `in`.melo.data.youtube.youTubeVideoId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One copy a source offers for a song. */
data class SourceRow(
    val pick: SourcePick,
    val artwork: String? = null,
    val quality: Quality? = null,
    /** The bitrate the source states, when it states nothing better. */
    val kbps: Int? = null,
    val isVideo: Boolean = false,
) {
    enum class Quality { HI_RES, LOSSLESS }
}

/** What one source has said so far. */
sealed interface SourceAnswer {
    data object Looking : SourceAnswer
    data class Rows(val rows: List<SourceRow>) : SourceAnswer
    /** It was heard, and has nothing under these words. */
    data object Nothing : SourceAnswer
    data object Failed : SourceAnswer
}

data class SourceGroup(val id: String, val name: String, val answer: SourceAnswer)

/**
 * Asks every source that is switched on for the same words, each on its own, so a slow or broken one
 * holds back none of the others. Asked once per set of words: some sources allow only so many a day.
 */
internal class SourceSearch(private val scope: CoroutineScope, private val sources: () -> List<Source> = ::switchedOn) {
    class Source(val id: String, val name: String, val find: suspend (String) -> List<SourceRow>?)

    private val mutable = MutableStateFlow<List<SourceGroup>>(emptyList())
    val groups: StateFlow<List<SourceGroup>> = mutable.asStateFlow()
    private val jobs = HashMap<String, Job>()
    private var asked = emptyList<Source>()
    private var words = ""

    fun search(query: String) {
        val clean = query.trim()
        if (clean.isEmpty() || (clean == words && mutable.value.none { it.answer == SourceAnswer.Failed })) return
        words = clean
        jobs.values.forEach(Job::cancel)
        jobs.clear()
        asked = sources()
        mutable.value = asked.map { SourceGroup(it.id, it.name, SourceAnswer.Looking) }
        asked.forEach(::ask)
    }

    /** Asks one source again, after it failed. */
    fun retry(id: String) { asked.firstOrNull { it.id == id }?.let(::ask) }

    private fun ask(source: Source) {
        jobs.remove(source.id)?.cancel()
        answer(source.id, SourceAnswer.Looking)
        val query = words
        jobs[source.id] = scope.launch {
            val rows = try { source.find(query) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
            answer(source.id, answerOf(rows))
        }
    }

    private fun answer(id: String, answer: SourceAnswer) = mutable.update { all -> all.map { if (it.id == id) it.copy(answer = answer) else it } }

    companion object {
        private const val MOST_ROWS = 12

        fun answerOf(rows: List<SourceRow>?): SourceAnswer = when {
            rows == null -> SourceAnswer.Failed
            rows.isEmpty() -> SourceAnswer.Nothing
            else -> SourceAnswer.Rows(rows.distinctBy { it.pick.rowId }.take(MOST_ROWS))
        }

        fun rowOf(sourceId: String, sourceName: String, track: AddonTrack) = SourceRow(
            SourcePick(sourceId, track.id, track.title, track.artist, track.durationSec, sourceName),
            artwork = track.artwork,
            quality = when { track.isHiRes -> SourceRow.Quality.HI_RES; track.isLossless -> SourceRow.Quality.LOSSLESS; else -> null },
            kbps = KBPS.find("${track.audioQuality} ${track.format}")?.groupValues?.get(1)?.toIntOrNull(),
        )

        fun rowOf(track: Music): SourceRow? = track.youTubeVideoId?.let { video ->
            SourceRow(SourcePick(SourcePick.YOUTUBE, video, track.title, track.subtitle, (track.durationMs / 1000).takeIf { it > 0 }, YOUTUBE_NAME),
                artwork = track.imageUrl, isVideo = track.isVideo)
        }

        private fun switchedOn(): List<Source> =
            listOf(Source(SourcePick.YOUTUBE, YOUTUBE_NAME, ::youTube)) + AddonResolver.sourcesToSearch().map(::addon)

        private fun addon(config: AddonConfig): Source {
            // Some add-ons put account details after their name; the name is enough here.
            val name = config.name.substringBefore(" · ").trim().ifEmpty { config.name }
            return Source(config.id, name) { query ->
                if (!NetworkMonitor.online.value) null
                else withContext(Dispatchers.IO) { AddonResolver.searchSource(config, query) }?.map { rowOf(config.id, name, it) }
            }
        }

        private suspend fun youTube(query: String): List<SourceRow>? = coroutineScope {
            if (!NetworkMonitor.online.value) return@coroutineScope null
            val songs = async(Dispatchers.IO) { runCatching { YouTubeMusic.searchSongs(query) }.getOrNull() }
            val videos = async(Dispatchers.IO) { runCatching { YouTubeMusic.searchVideos(query) }.getOrNull() }
            val found = songs.await()
            val uploads = videos.await()
            if (found == null && uploads == null) null else mergeVideoUploads(found.orEmpty(), uploads.orEmpty()).mapNotNull(::rowOf)
        }

        private const val YOUTUBE_NAME = "YouTube Music"
        private val KBPS = Regex("""(\d{2,4})\s*kbps""", RegexOption.IGNORE_CASE)
    }
}
