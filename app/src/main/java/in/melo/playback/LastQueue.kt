/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.Context
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import org.json.JSONArray
import org.json.JSONObject

/**
 * The queue and position Melo was left at, so the next launch can pick up the same track at the
 * same second. The queue is written only when it or the current track changes; the position goes
 * to a small file of its own every few seconds, so the frequent write never copies the queue.
 * All writes happen on a background thread of their own.
 */
internal object LastQueue {
    private const val QUEUE_FILE = "last_queue"
    private const val PROGRESS_FILE = "last_queue_progress"
    private const val SHUFFLE_FILE = "last_queue_shuffle"
    /** The longest list order kept for turning shuffle off after a restart. */
    private const val MAX_SHUFFLE_ORDER = 5_000
    /** Played tracks kept behind the current one, so Previous still works after a restart. */
    internal const val KEEP_BEHIND = 100
    /** Tracks kept ahead: enough for a long playlist to carry on after a restart. */
    internal const val KEEP_AHEAD = 1_000

    /**
     * One saved track; [queued] marks the ones the user added with Add to queue or Play next, and
     * [radio] the ones autoplay added, so the autoplay heading and refresh come back after a restart.
     */
    data class Entry(val track: Music, val queued: Boolean, val radio: Boolean = false)

    /** [radio]: the queue plays on into autoplay songs (or is a radio station). */
    data class Snapshot(val entries: List<Entry>, val index: Int, val positionMs: Long, val radio: Boolean = false)

    /** The part of a queue of [size] tracks kept when [current] plays, as a range of indices. */
    internal fun keptRange(size: Int, current: Int): IntRange =
        (current - KEEP_BEHIND).coerceAtLeast(0) until (current + KEEP_AHEAD + 1).coerceAtMost(size)

    fun saveQueue(context: Context, entries: List<Entry>, current: Int, radio: Boolean = false) {
        if (current !in entries.indices) return
        val app = context.applicationContext
        write { writeQueue(app, entries, current, radio) }
    }

    private fun writeQueue(context: Context, entries: List<Entry>, current: Int, radio: Boolean) {
        val kept = keptRange(entries.size, current)
        val from = kept.first
        val json = JSONArray()
        entries.subList(kept.first, kept.last + 1).forEach { json.put(it.toJson()) }
        // commit() on the writer thread: written straight away, without holding up the main thread.
        context.getSharedPreferences(QUEUE_FILE, Context.MODE_PRIVATE).edit()
            .putString("tracks", json.toString())
            .putInt("index", current - from)
            .putString("current", entries[current].track.id)
            .putBoolean("radio", radio)
            .commit()
    }

    fun saveProgress(context: Context, trackId: String, positionMs: Long) {
        val app = context.applicationContext
        write {
            app.getSharedPreferences(PROGRESS_FILE, Context.MODE_PRIVATE).edit()
                .putString("track", trackId)
                .putLong("position", positionMs.coerceAtLeast(0))
                .commit()
        }
    }

    /**
     * Every write goes to one background thread, in the order it was asked for: the queue is turned
     * into text and written to disk there, so the main thread never waits on storage while music plays.
     */
    private val writer = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
        Thread(task, "melo-last-queue").apply { isDaemon = true }
    }

    private fun write(block: () -> Unit) {
        writer.execute { runCatching(block) }
    }

    /** Whether a queue was saved, without reading it. */
    fun hasQueue(context: Context): Boolean =
        context.getSharedPreferences(QUEUE_FILE, Context.MODE_PRIVATE).getString("tracks", null)
            ?.let { it.length > 2 } == true

    fun load(context: Context): Snapshot? = runCatching {
        val queue = context.getSharedPreferences(QUEUE_FILE, Context.MODE_PRIVATE)
        val raw = queue.getString("tracks", null) ?: return null
        val json = JSONArray(raw)
        val entries = (0 until json.length()).mapNotNull { json.optJSONObject(it)?.toEntry() }
        if (entries.isEmpty()) return null
        val index = queue.getInt("index", 0).coerceIn(entries.indices)
        val progress = context.getSharedPreferences(PROGRESS_FILE, Context.MODE_PRIVATE)
        // The position belongs to the track it was taken on; a newer track starts from the top.
        val position = if (progress.getString("track", null) == entries[index].track.id) {
            progress.getLong("position", 0L)
        } else 0L
        Snapshot(entries, index, position, radio = queue.getBoolean("radio", false))
    }.getOrNull()

    fun clear(context: Context) {
        val app = context.applicationContext
        // After any write still waiting, so a cleared queue stays cleared.
        write {
            app.getSharedPreferences(QUEUE_FILE, Context.MODE_PRIVATE).edit().clear().commit()
            app.getSharedPreferences(PROGRESS_FILE, Context.MODE_PRIVATE).edit().clear().commit()
            app.getSharedPreferences(SHUFFLE_FILE, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    /**
     * The list's own order while shuffle is on, so turning shuffle off after a restart puts the list
     * back in order. Written only when that order changes; a list too long to keep is not written.
     */
    fun saveShuffleOrder(context: Context, tracks: List<Music>?) {
        val app = context.applicationContext
        write {
            val editor = app.getSharedPreferences(SHUFFLE_FILE, Context.MODE_PRIVATE).edit()
            if (tracks.isNullOrEmpty() || tracks.size > MAX_SHUFFLE_ORDER) editor.remove("tracks") else editor.putString("tracks", encodeTracks(tracks))
            editor.commit()
        }
    }

    fun loadShuffleOrder(context: Context): List<Music>? = runCatching {
        context.getSharedPreferences(SHUFFLE_FILE, Context.MODE_PRIVATE).getString("tracks", null)
            ?.let(::decodeTracks)?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    internal fun encodeEntries(entries: List<Entry>): String = JSONArray().apply { entries.forEach { put(it.toJson()) } }.toString()

    internal fun decodeEntries(raw: String): List<Entry> {
        val json = JSONArray(raw)
        return (0 until json.length()).mapNotNull { json.optJSONObject(it)?.toEntry() }
    }

    internal fun encodeTracks(tracks: List<Music>): String =
        JSONArray().apply { tracks.forEach { put(Entry(it, false).toJson()) } }.toString()

    internal fun decodeTracks(raw: String): List<Music> {
        val json = JSONArray(raw)
        return (0 until json.length()).mapNotNull { json.optJSONObject(it)?.toEntry()?.track }
    }

    private fun Entry.toJson() = JSONObject().apply {
        put("id", track.id)
        put("title", track.title)
        put("subtitle", track.subtitle)
        track.imageUrl?.let { put("image", it) }
        put("duration", track.durationMs)
        put("artwork", track.artwork)
        put("album", track.album)
        track.mediaUri?.let { put("mediaUri", it) }
        put("quality", track.quality)
        if (track.isVideo) put("isVideo", true)
        if (track.playAsVideo) put("playAsVideo", true)
        track.showId?.let { put("showId", it) }
        if (queued) put("queued", true)
        if (radio) put("radio", true)
    }

    private fun JSONObject.toEntry(): Entry? {
        val id = optString("id").takeIf(String::isNotBlank) ?: return null
        return Entry(
            Music(
                id = id,
                title = optString("title"),
                subtitle = `in`.melo.data.mendSavedSubtitle(optString("subtitle"), MusicKind.Track),
                kind = MusicKind.Track,
                imageUrl = optString("image").takeIf(String::isNotBlank),
                durationMs = optInt("duration"),
                artwork = optInt("artwork"),
                album = optString("album"),
                mediaUri = optString("mediaUri").takeIf(String::isNotBlank),
                quality = optString("quality"),
                isVideo = optBoolean("isVideo"),
                playAsVideo = optBoolean("playAsVideo"),
                showId = optString("showId").takeIf(String::isNotBlank),
            ),
            queued = optBoolean("queued"),
            radio = optBoolean("radio"),
        )
    }
}
