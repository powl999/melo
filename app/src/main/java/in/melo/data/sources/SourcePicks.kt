/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.sources

import android.content.Context
import android.util.AtomicFile
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.isLocalTrack
import `in`.melo.data.addons.AddonUris
import `in`.melo.data.librivox.LibriVox
import `in`.melo.together.Together
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The copy the listener chose for a song: which source has it and which row there. The title, artist
 * and length are the row's own, for showing it later. Its address is never kept, as addresses run out.
 */
data class SourcePick(
    val sourceId: String,
    /** A YouTube video id, or the row's id at an add-on. */
    val rowId: String,
    val title: String,
    val artist: String,
    val durationSec: Int?,
    /** What the source was called, for when it is not there any more. */
    val sourceName: String = "",
) {
    val isYouTube: Boolean get() = sourceId == YOUTUBE

    /** The YouTube Music track this pick plays, or null for an add-on's row. */
    val videoTrackId: String? get() = if (isYouTube) "ytm:track:$rowId" else null

    /** The picked video as a track of its own, or null for an add-on's row. */
    fun asVideo(): Music? = videoTrackId?.let { Music(it, title, artist, MusicKind.Track, durationMs = (durationSec ?: 0) * 1000) }

    fun isSameCopy(other: SourcePick?): Boolean = other != null && sourceId == other.sourceId && rowId == other.rowId

    companion object {
        const val YOUTUBE = "youtube"
    }
}

/** Every pick there is, by the song's id in Melo, in a file of its own. */
internal class SourcePickStore(private val read: () -> String?, private val write: (String) -> Unit) {
    private val mutable = MutableStateFlow(read()?.let(::decode).orEmpty())
    val picks: StateFlow<Map<String, SourcePick>> = mutable.asStateFlow()

    /** Chooses [pick] for [songId], or gives the choice back to Melo when null. */
    fun set(songId: String, pick: SourcePick?) = change { if (pick == null) it - songId else it + (songId to pick) }

    fun replaceAll(picks: Map<String, SourcePick>) = change { picks }

    fun export(): String = encode(mutable.value)

    @Synchronized private fun change(next: (Map<String, SourcePick>) -> Map<String, SourcePick>) {
        val before = mutable.value
        mutable.update(next)
        if (mutable.value != before) write(encode(mutable.value))
    }

    companion object {
        fun encode(picks: Map<String, SourcePick>): String = JSONObject().apply {
            picks.forEach { (song, pick) ->
                put(song, JSONObject().put("source", pick.sourceId).put("row", pick.rowId).put("title", pick.title)
                    .put("artist", pick.artist).put("name", pick.sourceName).apply { pick.durationSec?.let { put("seconds", it) } })
            }
        }.toString()

        /** A pick that cannot be read is left out; a file that cannot be is no picks at all. */
        fun decode(text: String): Map<String, SourcePick> = runCatching {
            val json = JSONObject(text)
            json.keys().asSequence().mapNotNull { song ->
                val saved = json.optJSONObject(song) ?: return@mapNotNull null
                val source = saved.optString("source").ifEmpty { return@mapNotNull null }
                val row = saved.optString("row").ifEmpty { return@mapNotNull null }
                song to SourcePick(source, row, saved.optString("title"), saved.optString("artist"),
                    saved.optInt("seconds").takeIf { it > 0 }, saved.optString("name"))
            }.toMap()
        }.getOrDefault(emptyMap())
    }
}

/** The picks, for the whole app. */
object SourcePicks {
    const val FILE = "source-picks.json"

    @Volatile private var store: SourcePickStore? = null
    private val none = MutableStateFlow<Map<String, SourcePick>>(emptyMap())
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val mutableChanges = MutableSharedFlow<String>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** The id of each song whose pick was changed by the listener. */
    val changes = mutableChanges.asSharedFlow()

    val picks: StateFlow<Map<String, SourcePick>> get() = store?.picks ?: none

    fun init(context: Context) {
        if (store != null) return
        val file = AtomicFile(File(context.filesDir, FILE))
        store = SourcePickStore(
            read = { runCatching { file.openRead().bufferedReader().use { it.readText() } }.getOrNull() },
            write = { text -> writer.launch {
                runCatching {
                    val out = file.startWrite()
                    try { out.write(text.toByteArray()); file.finishWrite(out) } catch (failed: Exception) { file.failWrite(out); throw failed }
                }
            } },
        )
    }

    /** What the listener chose for [songId], or null while Melo chooses. */
    fun of(songId: String): SourcePick? = picks.value[songId]

    /** The pick [songId] plays from now. In a shared room every phone plays the same file, so none counts there. */
    fun inEffect(songId: String): SourcePick? = of(songId)?.takeUnless { Together.state.value.inRoom }

    fun choose(songId: String, pick: SourcePick?) {
        if (of(songId) == pick) return
        store?.set(songId, pick)
        mutableChanges.tryEmit(songId)
    }

    internal fun exportJson(): String = store?.export() ?: "{}"

    internal fun restore(picks: Map<String, SourcePick>) {
        val changed = (this.picks.value.keys + picks.keys).filter { of(it) != picks[it] }
        store?.replaceAll(picks)
        changed.take(MOST_ANNOUNCED).forEach(mutableChanges::tryEmit)
    }

    /** Whether another copy of [track] can be chosen: not for the phone's own files, podcasts or audiobooks. */
    fun canChange(track: Music): Boolean = !track.isLocalTrack && track.showId == null && canChange(track.id)

    internal fun canChange(songId: String): Boolean = songId.startsWith("ytm:track:") || songId.startsWith("spotify:track:") ||
        AddonUris.split(songId)?.let { (source, _) -> source != LibriVox.ID } == true

    private const val MOST_ANNOUNCED = 16
}
