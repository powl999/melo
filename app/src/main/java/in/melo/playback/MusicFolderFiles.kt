/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import org.json.JSONArray
import org.json.JSONObject

/** The kinds of sound file Melo saves to the Music folder: the ending, and the type Android files it under. */
internal enum class SoundFile(val ending: String, val mime: String) {
    M4A("m4a", "audio/mp4"),
    /** WebM is Matroska; under its own ending Android takes it for a video and leaves it out of the music. */
    MATROSKA("mka", "audio/x-matroska"),
    OGG("ogg", "audio/ogg"),
    FLAC("flac", "audio/flac"),
    WAV("wav", "audio/x-wav"),
    MP3("mp3", "audio/mpeg"),
    AAC("aac", "audio/aac-adts");

    companion object {
        /** What a file is by its first bytes, or null for one that is nothing Melo knows. */
        fun of(head: ByteArray): SoundFile? {
            fun at(offset: Int, text: String) = head.size >= offset + text.length && text.indices.all { head[offset + it] == text[it].code.toByte() }
            fun byte(index: Int) = head.getOrElse(index) { 0 }.toInt() and 0xFF
            return when {
                at(4, "ftyp") -> M4A
                byte(0) == 0x1A && byte(1) == 0x45 && byte(2) == 0xDF && byte(3) == 0xA3 -> MATROSKA
                at(0, "OggS") -> OGG
                at(0, "fLaC") -> FLAC
                at(0, "RIFF") && at(8, "WAVE") -> WAV
                at(0, "ID3") -> MP3
                // Both start with the same eleven bits; an AAC frame has no layer.
                byte(0) == 0xFF && byte(1) and 0xF6 == 0xF0 -> AAC
                byte(0) == 0xFF && byte(1) and 0xE0 == 0xE0 -> MP3
                else -> null
            }
        }
    }
}

/**
 * Whether a file of this kind names its song although Melo wrote nothing into it, by its first
 * [head] bytes. In the others the details would have been written, or there is no place for them.
 */
internal fun SoundFile.namesItsSong(head: ByteArray): Boolean = when (this) {
    SoundFile.MP3 -> String(head, 0, minOf(3, head.size), Charsets.ISO_8859_1) == "ID3"
    SoundFile.OGG -> String(head, Charsets.ISO_8859_1).contains("title=", ignoreCase = true)
    else -> false
}

/**
 * "Artist - Title" as a file can be called, without its ending. What a file system refuses and
 * what cannot be seen is taken out; the marks that join letters stay. Kept short enough, in bytes,
 * for a number and an ending to follow.
 */
internal fun soundFileName(title: String, artist: String): String {
    fun clean(value: String) = value
        .replace(REFUSED, " ").replace(UNSEEN, "")
        .replace(Regex("\\s+"), " ").trim().trim('.').trim()
    val whole = listOf(clean(artist), clean(title)).filter(String::isNotEmpty).joinToString(" - ").ifEmpty { "Melo" }
    val out = StringBuilder()
    var bytes = 0
    var at = 0
    while (at < whole.length) {
        val point = whole.codePointAt(at)
        val letters = String(Character.toChars(point))
        bytes += letters.toByteArray().size
        if (bytes > MAX_NAME_BYTES) break
        out.append(letters)
        at += letters.length
    }
    return out.toString().trim().trimEnd('.').trim()
}

private val REFUSED = Regex("[\\\\/:*?\"<>|\\p{Cc}]")
/** Direction marks and the like, but not the two joiners Hindi and Persian words need. */
private val UNSEEN = Regex("[\\p{Cf}&&[^\\u200C\\u200D]]")
private const val MAX_NAME_BYTES = 180

/** A download that also stands in the Music folder. */
internal data class MusicFolderCopy(
    val trackId: String,
    /** The file's name in the folder, ending included. */
    val name: String,
    /** When the download it was made from finished: a download fetched again is another file. */
    val madeOf: Long,
    /** Where it is: a MediaStore address, or a path before Android 10. */
    val place: String,
)

/** What is remembered of the Music folder between starts. */
internal data class MusicFolderMemory(
    val copies: List<MusicFolderCopy> = emptyList(),
    /** Downloads that finish from here on are saved by themselves; 0 while that is off. */
    val since: Long = 0,
    /** The file being written. Found at a start, it is a half file to take away. */
    val writing: String? = null,
    /** How often a download could not be saved by itself, so that one is not tried for ever. */
    val tries: Map<String, Int> = emptyMap(),
) {
    fun copyOf(trackId: String, madeOf: Long): MusicFolderCopy? = copies.lastOrNull { it.trackId == trackId && it.madeOf == madeOf }

    fun encode(): String = JSONObject()
        .put("since", since).put("writing", writing ?: "")
        .put("copies", JSONArray().also { array ->
            copies.forEach { array.put(JSONObject().put("track", it.trackId).put("name", it.name).put("made", it.madeOf).put("place", it.place)) }
        })
        .put("tries", JSONObject().also { all -> tries.forEach { (id, count) -> all.put(id, count) } })
        .toString()

    companion object {
        fun decode(text: String): MusicFolderMemory = runCatching {
            val json = JSONObject(text)
            val copies = json.optJSONArray("copies") ?: JSONArray()
            val tries = json.optJSONObject("tries") ?: JSONObject()
            MusicFolderMemory(
                copies = (0 until copies.length()).mapNotNull { index ->
                    val row = copies.optJSONObject(index) ?: return@mapNotNull null
                    MusicFolderCopy(row.optString("track"), row.optString("name"), row.optLong("made"), row.optString("place"))
                        .takeIf { it.trackId.isNotEmpty() && it.name.isNotEmpty() }
                },
                since = json.optLong("since"),
                writing = json.optString("writing").takeIf(String::isNotEmpty),
                tries = tries.keys().asSequence().associateWith { tries.optInt(it) },
            )
        }.getOrDefault(MusicFolderMemory())
    }
}

/**
 * The downloads to save by themselves: finished since that was switched on, not saved before, and
 * not given up on. One whose copy was deleted from the folder is not brought back.
 */
internal fun waitingForMusicFolder(downloads: Collection<DownloadedTrack>, memory: MusicFolderMemory): List<DownloadedTrack> =
    if (memory.since <= 0) emptyList() else downloads.filter {
        it.isComplete && it.completedAtMs >= memory.since && (memory.tries[it.track.id] ?: 0) < MAX_TRIES &&
            memory.copyOf(it.track.id, it.completedAtMs) == null
    }

internal const val MAX_TRIES = 3

/** From this much on, Melo says how much room a copy takes before it starts. */
internal const val ASK_FIRST_BYTES = 100L * 1024 * 1024

/** Kept free beside what is written, so the phone itself never runs out. */
internal const val SPARE_BYTES = 64L * 1024 * 1024

/** Where an add-on's file is kept: by add-on and track, apart from every YouTube Music file. */
private const val ADDON_FILE_KEY = "addonfile:"
internal fun addonFileKey(addonId: String, trackId: String) = "$ADDON_FILE_KEY$addonId:$trackId"
internal fun isAddonFileKey(key: String?) = key?.startsWith(ADDON_FILE_KEY) == true
/** The add-on that [key], the key of [trackId]'s file, belongs to. */
internal fun addonOf(key: String, trackId: String): String? =
    key.takeIf { isAddonFileKey(it) && it.endsWith(":$trackId") }?.removePrefix(ADDON_FILE_KEY)?.removeSuffix(":$trackId")
        ?.let(PickFiles::withoutRow)?.takeIf(String::isNotEmpty)
