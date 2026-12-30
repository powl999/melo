/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import java.io.File
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/**
 * The sections of a restored backup this version does not know, written by a newer Melo. They are kept
 * in a file and go into the next backup, so passing through an older version loses nothing. When a
 * later version knows a kept section it reads it once and takes it out.
 */
internal class BackupUnknown(private val file: File) {
    val exists: Boolean get() = file.exists()

    fun read(): JSONObject = try {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    } catch (_: JSONException) { JSONObject() } catch (_: IOException) { JSONObject() }

    fun write(sections: JSONObject) {
        if (sections.length() == 0) { file.delete(); return }
        // Written whole beside the file first, so a stop halfway leaves the old one.
        val fresh = File(file.path + ".new")
        fresh.writeText(sections.toString())
        if (!fresh.renameTo(file)) { file.delete(); if (!fresh.renameTo(file)) throw IOException("Could not keep the backup's sections") }
    }

    companion object {
        const val FILE = "backup-unknown.json"
        private const val LIBRARY = "library"

        /** Every section [BackupManager] writes. A new one belongs here too, or it is kept instead of read. */
        val SECTIONS = setOf(
            "format", "version", "settings", "pins", "localPlaylists", "playlistCovers", "searchHistory", "equalizer", LIBRARY,
            "youTubeLikes", "youTubeArtists", "addons", "audiobooks", "listeningHistory", "listeningStats", "lyricsDisplay", "uiSettings",
            "sourcePicks",
        )

        /**
         * [root] as the part this version reads and the part it does not. The Library's section is
         * looked into as well, as newer versions add to it.
         */
        fun split(
            root: JSONObject, sections: Set<String> = SECTIONS, libraryParts: Set<String> = LIBRARY_PARTS,
        ): Pair<JSONObject, JSONObject> {
            val known = JSONObject()
            val unknown = JSONObject()
            root.keys().forEach { name ->
                val value = root.get(name)
                if (name == LIBRARY && name in sections && value is JSONObject) {
                    val read = JSONObject()
                    val left = JSONObject()
                    value.keys().forEach { part -> (if (part in libraryParts) read else left).put(part, value.get(part)) }
                    if (read.length() > 0) known.put(name, read)
                    if (left.length() > 0) unknown.put(name, left)
                } else (if (name in sections) known else unknown).put(name, value)
            }
            return known to unknown
        }

        /** [first] with whatever only [second] has added; the Library's parts are added one by one. */
        fun merge(first: JSONObject, second: JSONObject): JSONObject {
            val out = JSONObject(first.toString())
            second.keys().forEach { name ->
                val own = out.opt(name)
                val other = second.get(name)
                if (own == null) out.put(name, other)
                else if (name == LIBRARY && own is JSONObject && other is JSONObject)
                    other.keys().forEach { part -> if (!own.has(part)) own.put(part, other.get(part)) }
            }
            return out
        }
    }
}
